package net.ericclark.studiare.components

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Modifier
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Drift guard for `assets/fonts/material_symbols_outlined.ttf`:
 * ensures the bundled variable font remains subsetted, retains its variable-font tables (`fvar`,
 * `gvar`), and contains every `Char` constant declared in [MaterialSymbols].
 */
class MaterialSymbolsFontTest {

    private fun locateBundledFont(): File {
        val candidates = listOf(
            File("src/main/assets/fonts/material_symbols_outlined.ttf"),
            File("app/src/main/assets/fonts/material_symbols_outlined.ttf")
        )
        return candidates.firstOrNull { it.isFile }
            ?: error("Could not locate bundled material_symbols_outlined.ttf from ${File(".").absolutePath}")
    }

    private fun parseFontTables(data: ByteArray): Map<String, Pair<Int, Int>> {
        val buf = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN)
        val numTables = buf.getShort(4).toInt() and 0xFFFF
        val tables = HashMap<String, Pair<Int, Int>>(numTables)
        for (i in 0 until numTables) {
            val off = 12 + i * 16
            val tag = String(data, off, 4, Charsets.ISO_8859_1)
            val offset = buf.getInt(off + 8)
            val length = buf.getInt(off + 12)
            tables[tag] = offset to length
        }
        return tables
    }

    private fun parseCmapCodepoints(data: ByteArray, cmapOffset: Int): Set<Int> {
        val buf = ByteBuffer.wrap(data).order(ByteOrder.BIG_ENDIAN)
        val numSubtables = buf.getShort(cmapOffset + 2).toInt() and 0xFFFF
        val codepoints = HashSet<Int>()
        for (i in 0 until numSubtables) {
            val subOffset = buf.getInt(cmapOffset + 4 + i * 8 + 4)
            val so = cmapOffset + subOffset
            when (buf.getShort(so).toInt() and 0xFFFF) {
                12 -> {
                    val numGroups = buf.getInt(so + 12)
                    for (g in 0 until numGroups) {
                        val base = so + 16 + g * 12
                        val startChar = buf.getInt(base)
                        val endChar = buf.getInt(base + 4)
                        for (c in startChar..endChar) codepoints.add(c)
                    }
                }
                4 -> {
                    val segCount = (buf.getShort(so + 6).toInt() and 0xFFFF) / 2
                    val endCodesBase = so + 14
                    val startCodesBase = endCodesBase + segCount * 2 + 2
                    for (s in 0 until segCount) {
                        val endCode = buf.getShort(endCodesBase + s * 2).toInt() and 0xFFFF
                        val startCode = buf.getShort(startCodesBase + s * 2).toInt() and 0xFFFF
                        if (startCode != 0xFFFF) {
                            for (c in startCode..endCode) codepoints.add(c)
                        }
                    }
                }
            }
        }
        return codepoints
    }

    @Test
    fun bundledFont_isSubsetted_preservesVariableTables_andContainsAllMaterialSymbols() {
        val fontFile = locateBundledFont()
        val data = fontFile.readBytes()

        assertTrue(
            "Bundled material_symbols_outlined.ttf is ${data.size} bytes (> 512 KB). " +
                "Run `./gradlew :app:subsetMaterialSymbols` instead of committing the full 11 MB font.",
            data.size < 512 * 1024
        )

        val tables = parseFontTables(data)
        assertTrue("Missing `cmap` table in bundled Material Symbols font", "cmap" in tables)
        assertTrue("Missing `fvar` variable-font table in bundled Material Symbols font", "fvar" in tables)
        assertTrue("Missing `gvar` variable-font table in bundled Material Symbols font", "gvar" in tables)

        val cmapCodepoints = parseCmapCodepoints(data, tables.getValue("cmap").first)
        val symbolFields = MaterialSymbols::class.java.declaredFields
            .filter { Modifier.isStatic(it.modifiers) && it.type == Char::class.javaPrimitiveType }

        assertTrue("Expected MaterialSymbols to declare Char constants", symbolFields.isNotEmpty())

        val missing = symbolFields.mapNotNull { field ->
            field.isAccessible = true
            val cp = (field.get(null) as Char).code
            if (cp !in cmapCodepoints) "${field.name} (U+${cp.toString(16).uppercase().padStart(4, '0')})" else null
        }

        assertTrue(
            "Bundled material_symbols_outlined.ttf is missing codepoints: $missing. " +
                "Run `./gradlew :app:subsetMaterialSymbols` (or `python3 tools/subset_material_symbols.py`) to regenerate it.",
            missing.isEmpty()
        )
    }
}
