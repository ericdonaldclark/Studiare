import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

buildscript {
    repositories {
        mavenCentral()
    }
    dependencies {
        // Used only by generateModeOptionDefaults below, to parse mode-options.yaml at build time.
        classpath("org.yaml:snakeyaml:2.3")
    }
}

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.baselineprofile)
    // Apply the Google Services plugin
    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")
}

// Release signing: read from a local, gitignored keystore.properties (see
// keystore.properties.example) instead of Android Studio's injected
// "Generate Signed Bundle/APK" properties. That injected path is resolved
// against the Gradle daemon's own working directory rather than the
// project directory, which fails whenever the daemon's cwd doesn't happen
// to match - the file() call below resolves deterministically against the
// project directory regardless of daemon state.
val keystorePropertiesFile = rootProject.file("keystore.properties")
val hasReleaseSigning = keystorePropertiesFile.exists()
val keystoreProperties = Properties().apply {
    if (hasReleaseSigning) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}

// Mode-option defaults: src/main/defaults/mode-options.yaml -> generated ModeOptionDefaults.kt.
// Declared here (rather than down by generateModeOptionDefaults below) so the sourceSets block
// inside android{} can reference the generated dir without the deprecated `val Project.android`
// accessor.
val modeOptionDefaultsYaml = file("src/main/defaults/mode-options.yaml")
val generatedModeOptionsDir = layout.buildDirectory.dir("generated/modeoptions/kotlin")

android {
    namespace = "net.ericclark.studiare"
    compileSdk = 37
    // Bumped from 36.1 to 37.2 for the Material3 1.5.0 stable upgrade (from 1.5.0-alpha15),
    // which transitively requires compose-foundation/ui/runtime 1.12.0, which in turn requires
    // compileSdk 37+. The real Android 16 Live Update API (Notification.ProgressStyle,
    // setRequestPromotedOngoing) used by the Timed Session notification - see AudioStudyService.kt
    // for the pre-16 fallback and TimedSessionNotificationService.kt for the Live Update path -
    // is still available at this compileSdk.
    compileSdkMinor = 2

    defaultConfig {
        applicationId = "net.ericclark.studiare"
        minSdk = 24
        //noinspection OldTargetApi,ExpiredTargetSdkVersion
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0 Alpha-2026.07.05"

        // Automatically add the build timestamp to the BuildConfig file
        //android.buildFeatures.buildConfig = true
        buildConfigField("long", "BUILD_TIME", "${System.currentTimeMillis()}L")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                storeFile = file(keystoreProperties.getProperty("storeFile"))
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            // 64-bit only keeps the debug APK small; every native lib (mostly
            // libonnxruntime.so) is packed once per ABI.
            ndk {
                abiFilters += listOf("arm64-v8a", "x86_64")
            }
        }
        release {
            ndk {
                abiFilters += listOf("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
            }
            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            // Falls back to the debug key when keystore.properties isn't present
            // (e.g. a fresh checkout) so debug-signed release builds still work
            // without it.
            signingConfig = if (hasReleaseSigning) {
                signingConfigs.getByName("release")
            } else {
                signingConfigs.getByName("debug")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    sourceSets {
        getByName("main") {
            java.srcDir(generatedModeOptionsDir.get().asFile)
        }
    }
    buildFeatures {
        buildConfig = true
        compose = true
        prefab = true
    }
    packaging {
        jniLibs {
            useLegacyPackaging = false
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            // Add these excludes for Ktor/Coroutines
            excludes += "META-INF/INDEX.LIST"
            excludes += "META-INF/io.netty.versions.properties"
            excludes += "META-INF/DEPENDENCIES"
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3ExpressiveApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api"
        )
    }
}

// The Sherpa-ONNX AAR bundles Windows/macOS libraries as Java resources that
// Android never loads; drop them from debug builds.
androidComponents {
    onVariants(selector().withBuildType("debug")) { variant ->
        variant.packaging.resources.excludes.add("sherpa-onnx/native/**")
    }
}

dependencies {

    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.0")
    implementation("androidx.activity:activity-compose:1.9.0")
    implementation(platform("androidx.compose:compose-bom:2026.01.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material3.window)
    implementation(libs.androidx.compose.material3.adaptive)
    implementation("androidx.compose.material3.adaptive:adaptive-layout:1.2.0")
    implementation("androidx.compose.material3.adaptive:adaptive-navigation:1.2.0")
    implementation("androidx.compose.material:material-icons-extended-android:1.6.8")
    implementation("androidx.compose.material3:material3-window-size-class")

    // Add the splash screen dependency
    implementation("androidx.core:core-splashscreen:1.0.1")

    // Navigation Compose
    implementation("androidx.navigation:navigation-compose:2.8.0")

    // ViewModel Compose
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.0")
    implementation("androidx.lifecycle:lifecycle-livedata-ktx:2.8.0")
    implementation(libs.androidx.runtime.livedata)


    // --- Firebase Dependencies ---
    // Import the BoM for the Firebase platform
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    // Add the dependencies for Firebase products you want to use
    implementation("com.google.firebase:firebase-analytics")
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")

    // Google Sign In / Drive authorization (Identity.getAuthorizationClient)
    implementation("com.google.android.gms:play-services-auth:21.2.0")

    // Scheduled Export Backup: periodic/one-off background work, and SAF folder traversal
    implementation("androidx.work:work-runtime-ktx:2.9.1")
    implementation("androidx.documentfile:documentfile:1.0.1")


    // OpenCSV dependency for CSV import/export
    implementation("com.opencsv:opencsv:5.9")
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.runtime)
    implementation(libs.androidx.compose.ui)
    implementation(libs.material3)
    implementation(libs.androidx.compose.remote.creation.core)

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.05.00"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-tooling")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    implementation("androidx.datastore:datastore-preferences:1.1.1")

    // Vendored locally as app/libs/sherpa-onnx-2.0.4.aar — the official release asset from
    // https://github.com/k2-fsa/sherpa-onnx/releases/tag/v2.0.4, not a Maven/JitPack coordinate.
    // The JitPack coordinate this used to be (com.github.k2-fsa:sherpa-onnx:master-SNAPSHOT)
    // resolves to an empty aggregator module with no classes of its own — confirmed directly
    // against JitPack, for both that floating snapshot and the stable v2.0.4 tag. The real
    // com.k2fsa.sherpa.onnx.* classes (OfflineTts/OfflineRecognizer/Vad/etc.) live in that repo's
    // separately-published sherpa-onnx-jvm submodule, which this project used to explicitly
    // exclude() — apparently copied from an unrelated third-party repackaging
    // (com.bihe0832.android:lib-sherpa-onnx) that bundles its own (ASR-only, no TTS/VAD) classes
    // directly, which is not what was actually declared here. This AAR bundles the complete,
    // real library (TTS + VAD + ASR classes, plus native .so libs for all 4 Android ABIs) in one
    // file, so no further exclude is needed.
    implementation(files("libs/sherpa-onnx-2.0.4.aar"))

    // --- Ktor Client (For downloading models) ---
    implementation("io.ktor:ktor-client-core:2.3.12")
    implementation("io.ktor:ktor-client-android:2.3.12")
    implementation("io.ktor:ktor-client-content-negotiation:2.3.12")
    implementation("io.ktor:ktor-serialization-kotlinx-json:2.3.12")

    // --- Coroutines (Ensure these are present) ---
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    // Task<T>.await() for Identity.getAuthorizationClient()'s Task-based API (Scheduled Export Backup → Google Drive)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.7.3")

    implementation("org.apache.commons:commons-compress:1.26.0")

    implementation("com.google.firebase:firebase-crashlytics")
    implementation(libs.material.kolor)

    // Room DB
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler) // KSP uses the plugin you uncommented above

    // Gson (For TypeConverters)
    implementation(libs.gson)
    implementation(libs.androidx.lifecycle.process)

    // Rich Text Editor for Compose
    implementation("com.mohamedrejeb.richeditor:richeditor-compose:1.0.0-rc08")

    implementation("io.coil-kt:coil-compose:2.6.0")

    // Decompression for Anki
    implementation("com.github.luben:zstd-jni:1.5.7-8@aar")

    // AndroidX Security for EncryptedSharedPreferences
    implementation("androidx.security:security-crypto-ktx:1.1.0-alpha06")

    // Skeleton loader shimmer
    implementation("com.valentinilk.shimmer:compose-shimmer:1.2.0")

    // Installs the generated baseline profile at app install/update time
    implementation(libs.androidx.profileinstaller)
    baselineProfile(project(":baselineprofile"))
}
// Generated constants are compile-time values, so reading them costs the same as the old literals.
val generateModeOptionDefaults = tasks.register("generateModeOptionDefaults") {
    val sourceYaml = modeOptionDefaultsYaml
    val outputDir = generatedModeOptionsDir.get().asFile
    inputs.file(sourceYaml)
    outputs.dir(outputDir)
    doLast {
        @Suppress("UNCHECKED_CAST")
        val root = sourceYaml.inputStream().use { org.yaml.snakeyaml.Yaml().load<Any>(it) } as Map<String, Map<*, *>>
        fun constName(key: String) = key.replace(Regex("([a-z0-9])([A-Z])"), "$1_$2").uppercase()
        fun literal(type: String, value: Any?): String = when (type) {
            "Boolean" -> value.toString()
            "Int" -> (value as Number).toInt().toString()
            "Float" -> "${(value as Number).toDouble()}f"
            "Double" -> (value as Number).toDouble().toString()
            "String" -> "\"$value\""
            "IntList" -> (value as List<*>).joinToString(", ", "listOf(", ")") { (it as Number).toInt().toString() }
            "FloatList" -> (value as List<*>).joinToString(", ", "listOf(", ")") { "${(it as Number).toDouble()}f" }
            else -> error("Unsupported type $type")
        }
        fun kotlinType(t: String): String = when (t) {
            "IntList" -> "List<Int>"
            "FloatList" -> "List<Float>"
            else -> t
        }

        val categoryNames = listOf("GAMES", "LEARN", "PRACTICE", "QUIZ", "GUIDED")
        fun categoryAndModeOf(key: String): Pair<String, String> {
            val categoryName = categoryNames.first { key.startsWith("${it}_") }
            return categoryName to key.removePrefix("${categoryName}_")
        }

        // Every scalar key the schema reserves at any option/sub-option level — anything else nested
        // inside a block is either a PascalCase-keyed sub-option (its own ModeOption class, e.g.
        // AutoAdvanceDelay nested under AutoAdvance) or a lowercase-keyed auxiliary constant group
        // that control uses internally (e.g. autoFlipStartSeconds, palette) and never gets its own
        // ModeOptionLayout entry.
        val reservedKeys = setOf("displayName", "description", "field", "type", "default", "min", "max", "step", "overrides", "modes")

        val body = StringBuilder()
        val typeByField = mutableMapOf<String, String>()
        val modesByOptionId = mutableMapOf<String, Map<String, Boolean>>()

        fun processBlock(optionId: String, block: Map<*, *>, inheritedModes: Map<String, Boolean>?) {
            val field = block["field"] as String?
            val type = block["type"] as String?
            if (field != null && type != null) {
                val name = constName(field)
                val kt = kotlinType(type)
                val kw = if (type.endsWith("List")) "val" else "const val"
                body.append("    $kw $name: $kt = ${literal(type, block["default"])}\n")
                block["min"]?.let { body.append("    const val ${name}_MIN: $kt = ${literal(type, it)}\n") }
                block["max"]?.let { body.append("    const val ${name}_MAX: $kt = ${literal(type, it)}\n") }
                block["step"]?.let { body.append("    const val ${name}_STEP: $kt = ${literal(type, it)}\n") }
                typeByField[field] = type

                @Suppress("UNCHECKED_CAST")
                (block["overrides"] as Map<String, Any?>?)?.let { overrides ->
                    body.append("\n    fun ${field}For(category: StudyCategory, mode: SessionMode): $type = when (category to mode) {\n")
                    overrides.forEach { (rawKey, value) ->
                        val (categoryName, modeName) = categoryAndModeOf(rawKey)
                        body.append("        (StudyCategory.$categoryName to SessionMode.$modeName) -> ${literal(type, value)}\n")
                    }
                    body.append("        else -> $name\n    }\n")
                }
            }

            @Suppress("UNCHECKED_CAST")
            val ownModes = block["modes"] as Map<String, Boolean>?
            val resolvedModes = ownModes ?: inheritedModes
            if (resolvedModes != null && optionId.firstOrNull()?.isUpperCase() == true) {
                modesByOptionId[optionId] = resolvedModes
            }

            block.forEach { (rawKey, value) ->
                val key = rawKey as String
                if (key in reservedKeys || value !is Map<*, *>) return@forEach
                processBlock(key, value, resolvedModes)
            }
        }

        root.forEach { (optionId, block) -> processBlock(optionId, block, null) }

        // Flatten optionId -> modes into CATEGORY_MODE key -> {optionId: Boolean}, the same shape the
        // old flat _modes JSON section had, so the sibling-consistency check and layout generation
        // below are unchanged from before.
        val modeFlags = mutableMapOf<String, MutableMap<String, Boolean>>()
        modesByOptionId.forEach { (optionId, modes) ->
            modes.forEach { (categoryModeKey, enabled) ->
                modeFlags.getOrPut(categoryModeKey) { mutableMapOf() }[optionId] = enabled
            }
        }

        // Every category sharing one mode (e.g. PRACTICE_LIST/QUIZ_LIST/GUIDED_LIST) must list the
        // exact same option-id keys (true or false) — otherwise an option can silently vanish from
        // one sibling without anyone noticing, which is exactly the bug class this format exists to
        // prevent. Fail the build immediately if that ever happens again.
        val keysByMode = modeFlags.keys.groupBy { categoryAndModeOf(it).second }
        keysByMode.forEach { (modeName, modeKeys) ->
            val keySets = modeKeys.associateWith { modeFlags.getValue(it).keys }
            val reference = keySets.values.first()
            keySets.forEach { (categoryModeKey, keys) ->
                if (keys != reference) {
                    val missing = reference - keys
                    val extra = keys - reference
                    error(
                        "mode-options.yaml: \"$categoryModeKey\" (mode $modeName) doesn't match its " +
                            "sibling categories' option keys. missing: $missing, extra: $extra"
                    )
                }
            }
        }

        val layout = StringBuilder()
        layout.append("object ModeOptionLayout {\n")
        layout.append("    /** For each (category, mode) pair, the option ids it shows, in display order (mode-options.yaml). */\n")
        layout.append("    val byCategoryMode: Map<Pair<StudyCategory, SessionMode>, List<String>> = mapOf(\n")
        modeFlags.forEach { (rawKey, flags) ->
            val (categoryName, modeName) = categoryAndModeOf(rawKey)
            val idList = flags.filterValues { it }.keys.joinToString(", ") { "\"$it\"" }
            layout.append("        (StudyCategory.$categoryName to SessionMode.$modeName) to listOf($idList),\n")
        }
        layout.append("    )\n\n")
        layout.append("    /** The option ids for [mode] under [category], in display order; empty for a pair with none. */\n")
        layout.append("    fun optionIdsFor(category: StudyCategory, mode: SessionMode): List<String> = byCategoryMode[category to mode].orEmpty()\n}\n")

        val outFile = File(outputDir, "net/ericclark/studiare/data/ModeOptionDefaults.kt")
        outFile.parentFile.mkdirs()

        outFile.writeText(
            "// GENERATED from app/src/main/defaults/mode-options.yaml. Edit the YAML, not this file.\n" +
                "package net.ericclark.studiare.data\n\n" +
                "object ModeOptionDefaults {\n" + body + "}\n\n" + layout
        )
    }
}

tasks.matching { it.name.startsWith("ksp") || (it.name.startsWith("compile") && it.name.endsWith("Kotlin")) }
    .configureEach { dependsOn(generateModeOptionDefaults) }

// Re-subsets app/src/main/assets/fonts/material_symbols_outlined.ttf from
// tools/fonts/material_symbols_outlined_full.ttf to only the codepoints declared in
// MaterialSymbols (MaterialSymbol.kt), preserving variable axes (FILL, wght, GRAD, opsz).
tasks.register<Exec>("subsetMaterialSymbols") {
    group = "build"
    description = "Subsets material_symbols_outlined.ttf to the codepoints in MaterialSymbols."
    inputs.file(rootProject.file("tools/subset_material_symbols.py"))
    inputs.file(rootProject.file("tools/fonts/material_symbols_outlined_full.ttf"))
    inputs.file(file("src/main/java/net/ericclark/studiare/components/MaterialSymbol.kt"))
    outputs.file(file("src/main/assets/fonts/material_symbols_outlined.ttf"))
    commandLine("python3", rootProject.file("tools/subset_material_symbols.py").absolutePath)
}
