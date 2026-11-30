package net.ericclark.studiare.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

// Top-level (not a companion constant) so it's a valid compile-time constant for the annotation
// below while still being referenceable elsewhere (e.g. Settings → About) as the single source
// of truth for the schema version shown to the user.
const val DATABASE_VERSION = 48

@Database(entities = [Deck::class, Card::class, TagDefinition::class, ActiveSession::class, DeckCollection::class, CollectionDeckCrossRef::class, TemplateSet::class, SessionPreset::class], version = DATABASE_VERSION, exportSchema = false)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun deckDao(): DeckDao
    abstract fun cardDao(): CardDao
    abstract fun tagDao(): TagDao
    abstract fun sessionDao(): SessionDao
    abstract fun deckCollectionDao(): DeckCollectionDao
    abstract fun templateSetDao(): TemplateSetDao
    abstract fun sessionPresetDao(): SessionPresetDao

    companion object {

        val MIGRATION_7_8 = object : androidx.room.migration.Migration(7, 8) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                // 1. Create the new DeckCollection table
                db.execSQL("""
                CREATE TABLE IF NOT EXISTS `collections` (
                    `id` TEXT NOT NULL, 
                    `name` TEXT NOT NULL, 
                    `description` TEXT NOT NULL, 
                    `createdAt` INTEGER NOT NULL, 
                    `updatedAt` INTEGER NOT NULL, 
                    `isPendingSync` INTEGER NOT NULL, 
                    `isDeleted` INTEGER NOT NULL, 
                    PRIMARY KEY(`id`)
                )
            """.trimIndent())

                // 2. Create the Cross-Reference table
                db.execSQL("""
                CREATE TABLE IF NOT EXISTS `collection_deck_cross_ref` (
                    `collectionId` TEXT NOT NULL, 
                    `deckId` TEXT NOT NULL, 
                    PRIMARY KEY(`collectionId`, `deckId`)
                )
            """.trimIndent())

                db.execSQL("CREATE INDEX IF NOT EXISTS `index_collection_deck_cross_ref_deckId` ON `collection_deck_cross_ref` (`deckId`)")

                // 3. Add the linkageSettings column to the decks table with the new default values
                val defaultLinkage = "{\"syncCardAdditions\":true,\"syncCardDeletions\":false,\"linkCardData\":true,\"linkCardOrder\":true,\"linkFieldConfig\":true,\"linkMetadata\":true,\"linkScoring\":true}"
                db.execSQL("ALTER TABLE `decks` ADD COLUMN `linkageSettings` TEXT NOT NULL DEFAULT '$defaultLinkage'")
            }
        }

        // --- NEW: Add the metadata columns to the cards table ---
        val MIGRATION_8_9 = object : androidx.room.migration.Migration(8, 9) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                // reviewLogs is a serialized JSON List, so the default empty value is '[]'
                db.execSQL("ALTER TABLE `cards` ADD COLUMN `reviewLogs` TEXT NOT NULL DEFAULT '[]'")
                // absoluteDueDate is nullable, so it defaults to NULL
                db.execSQL("ALTER TABLE `cards` ADD COLUMN `absoluteDueDate` INTEGER DEFAULT NULL")
            }
        }

        val MIGRATION_10_11 = object : androidx.room.migration.Migration(10, 11) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `wordSearchWords` TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `wordSearchGrid` TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `wordSearchGridWidth` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `wordSearchGridHeight` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `wordSearchFoundWordIds` TEXT NOT NULL DEFAULT '[]'")
            }
        }

        // The audio-mode split (see the Studiare roadmap plan): graded Audio sessions used
        // speech-to-text to check a spoken answer, which is now Listen & Speak's job — Audio
        // itself dropped that entirely. Remap forward so an existing graded session still opens
        // somewhere real instead of a mode whose graded behavior no longer exists. Ungraded
        // Audio sessions are untouched; that's still plain Audio. Deliberately held until this
        // migration (not added alongside the SessionMode enum values) since applying it earlier
        // — before `listenSpeakStudy` had a registered screen — would have silently stranded any
        // existing graded Audio session on an unreachable route.
        val MIGRATION_11_12 = object : androidx.room.migration.Migration(11, 12) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("UPDATE sessions SET mode = 'LISTEN_SPEAK' WHERE mode = 'AUDIO' AND isGraded = 1")
            }
        }

        // Collapsed the 4 audio-overhaul modes (SPEECH_TO_TEXT/TEXT_TO_SPEECH practice,
        // LISTEN_SPEAK/LISTEN_TYPE quiz) into 2 (TYPED_LISTEN, SPOKEN_LISTEN) — practice vs quiz
        // is entirely a function of the already-stored `isGraded` column, so the 4-way split was
        // pure duplication (see `SessionMode.asString(isGraded)` in Values.kt). Lossless: isGraded
        // itself is untouched, so a session's practice/quiz behavior is unchanged after this.
        val MIGRATION_12_13 = object : androidx.room.migration.Migration(12, 13) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("UPDATE sessions SET mode = 'TYPED_LISTEN' WHERE mode IN ('SPEECH_TO_TEXT', 'LISTEN_TYPE')")
                db.execSQL("UPDATE sessions SET mode = 'SPOKEN_LISTEN' WHERE mode IN ('TEXT_TO_SPEECH', 'LISTEN_SPEAK')")
            }
        }

        // Renamed SessionMode.QUIZ -> TYPING_SCORED (Learn/Practice/Quiz/Games/Smart reorg):
        // Typing's graded/hint-toggleable screen was named "Quiz" back when Typing was the only
        // other mode besides Flashcard; now that "Quiz" is also a tab name that applies to every
        // gradeable mode, keeping a mode literally called QUIZ is exactly the confusion this reorg
        // removes. The first statement is the real fix — Converters.fromSessionMode/toSessionMode
        // (Converters.kt) persist by `.name` via a plain `valueOf()` with no legacy-alias fallback,
        // so any already-saved `mode='QUIZ'` row would silently coerce to FLASHCARD on load once
        // the enum constant no longer exists. The second statement is defensive belt-and-suspenders
        // insurance for the same TYPING+isGraded->QUIZ remap bug class fixed elsewhere in this
        // reorg (tracing the save path shows graded Typing sessions are already saved as QUIZ, not
        // as TYPING+isGraded=1, so this is very likely a no-op — but cheap to guard anyway).
        val MIGRATION_13_14 = object : androidx.room.migration.Migration(13, 14) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("UPDATE sessions SET mode = 'TYPING_SCORED' WHERE mode = 'QUIZ'")
                db.execSQL("UPDATE sessions SET mode = 'TYPING_SCORED' WHERE mode = 'TYPING' AND isGraded = 1")
            }
        }

        // Audio mode options (playback speed, plays per side, auto-advance) are per session, like the
        // other mode options. Defaults match ActiveSession's, so existing sessions keep today's behavior.
        val MIGRATION_14_15 = object : androidx.room.migration.Migration(14, 15) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `audioPlaybackSpeed` REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `audioReplayCount` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `audioAutoAdvance` INTEGER NOT NULL DEFAULT 1")
            }
        }

        // Answer/next-card delays and grid density were added to sessions after version 15 had shipped
        // to devices, so they get their own version rather than changing 14→15.
        val MIGRATION_15_16 = object : androidx.room.migration.Migration(15, 16) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `audioAnswerDelaySeconds` REAL NOT NULL DEFAULT 2.0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `audioNextCardDelaySeconds` REAL NOT NULL DEFAULT 2.0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `gridDensity` INTEGER NOT NULL DEFAULT 2")
            }
        }

        // Freeform's show-both-sides and swipe-navigation options, per session.
        val MIGRATION_16_17 = object : androidx.room.migration.Migration(16, 17) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `freeformShowBothSides` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `freeformSwipeNavigation` INTEGER NOT NULL DEFAULT 1")
            }
        }

        // Typing modes' options (ignore formatting, auto-submit, autocorrect, length hint), per session.
        val MIGRATION_17_18 = object : androidx.room.migration.Migration(17, 18) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `typingIgnoreFormatting` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `typingAutoSubmit` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `typingDisableAutocorrect` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `typingShowLengthHint` INTEGER NOT NULL DEFAULT 1")
            }
        }

        // Flashcard options: auto-flip seconds, double-tap to flip, random first side. Per session.
        val MIGRATION_18_19 = object : androidx.room.migration.Migration(18, 19) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `flashcardAutoFlipSeconds` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `flashcardDoubleTapToFlip` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `flashcardRandomizeFirstSide` INTEGER NOT NULL DEFAULT 0")
            }
        }

        // Per-session mode options for Picking, Multiple Choice, Matching, Speaking, Anagram, Crossword, Hangman,
        // Memory and Word Search, all in one migration. Existing rows keep today's behaviour via the defaults.
        val MIGRATION_19_20 = object : androidx.room.migration.Migration(19, 20) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `requireConfirmTap` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `sessions` SET `requireConfirmTap` = 1 WHERE `mode` = 'LIST'")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `autoAdvanceAfterCorrect` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `autoAdvanceDelaySeconds` REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `autoListen` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `speakingFrontSpeed` REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `speakingBackSpeed` REAL NOT NULL DEFAULT 1.0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `listResetPosition` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `listDimWrongGuesses` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `listRemoveGuessed` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `matchingHighlightStyle` TEXT NOT NULL DEFAULT 'FILL'")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `matchingWrongDelayMs` INTEGER NOT NULL DEFAULT 1000")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `matchingShowCorrectDialog` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `anagramFirstLetterHint` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `anagramUppercase` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `anagramColorVowels` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `crosswordHighlightWord` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `crosswordAutoAdvanceCell` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `crosswordCompactClues` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `crosswordFeedbackMode` TEXT NOT NULL DEFAULT 'LETTER'")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `hangmanMaxMistakes` INTEGER NOT NULL DEFAULT 7")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `hangmanRevealSpeedMs` INTEGER NOT NULL DEFAULT 300")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `hangmanHideVisual` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `memoryFlipAnimation` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `memoryGrayMatched` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `memoryPeekSeconds` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `memoryWrongPairMs` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `wordSearchHideFound` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `wordSearchHighlightColor` INTEGER NOT NULL DEFAULT -14498466")
            }
        }

        // Matching's "correct match stays highlighted for" option (per session, like the wrong-match delay).
        val MIGRATION_20_21 = object : androidx.room.migration.Migration(20, 21) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `matchingCorrectHighlightMs` INTEGER NOT NULL DEFAULT 0")
            }
        }

        // Listen & Speak's sound-effect toggles: listening started, correct, incorrect. Per session.
        val MIGRATION_21_22 = object : androidx.room.migration.Migration(21, 22) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `listenStartSound` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `listenCorrectSound` INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `listenIncorrectSound` INTEGER NOT NULL DEFAULT 1")
            }
        }

        // enableStt/hideAnswerText (pre-Listen & Speak split, removed this session), typingAutoSubmit
        // (folded into autoAdvance), and fingersAndToes (folded into hangmanMaxMistakes,
        // now allowed up to 27) are all gone from ActiveSession, so Room's schema validation fails on
        // open unless the stored table actually drops them too — every prior migration here only ever
        // ADDs columns, so this is the first one that needs to remove any. SQLite's
        // `ALTER TABLE ... DROP COLUMN` needs 3.35+, not guaranteed on minSdk 24 devices, so this
        // rebuilds the table instead: read its real current columns via PRAGMA (rather than
        // hand-transcribing all ~70 of them, which risks a typo silently producing a *new* mismatch)
        // and recreate it without the four dead ones.
        val MIGRATION_22_23 = object : androidx.room.migration.Migration(22, 23) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                val dropped = setOf("enableStt", "hideAnswerText", "typingAutoSubmit", "fingersAndToes")
                data class Column(val name: String, val type: String, val notNull: Boolean, val default: String?, val isPk: Boolean)
                val columns = mutableListOf<Column>()
                db.query("PRAGMA table_info(`sessions`)").use { cursor ->
                    val nameIdx = cursor.getColumnIndexOrThrow("name")
                    val typeIdx = cursor.getColumnIndexOrThrow("type")
                    val notNullIdx = cursor.getColumnIndexOrThrow("notnull")
                    val dfltIdx = cursor.getColumnIndexOrThrow("dflt_value")
                    val pkIdx = cursor.getColumnIndexOrThrow("pk")
                    while (cursor.moveToNext()) {
                        val name = cursor.getString(nameIdx)
                        if (name in dropped) continue
                        columns.add(
                            Column(
                                name = name,
                                type = cursor.getString(typeIdx),
                                notNull = cursor.getInt(notNullIdx) == 1,
                                default = if (cursor.isNull(dfltIdx)) null else cursor.getString(dfltIdx),
                                isPk = cursor.getInt(pkIdx) == 1
                            )
                        )
                    }
                }
                val columnDefs = columns.joinToString(", ") { col ->
                    buildString {
                        append("`${col.name}` ${col.type}")
                        if (col.notNull) append(" NOT NULL")
                        if (col.default != null) append(" DEFAULT ${col.default}")
                    }
                }
                val pkNames = columns.filter { it.isPk }.map { it.name }
                val pkClause = if (pkNames.isNotEmpty()) ", PRIMARY KEY(${pkNames.joinToString(", ") { "`$it`" }})" else ""
                val keepNames = columns.joinToString(", ") { "`${it.name}`" }

                db.execSQL("CREATE TABLE `sessions_new` ($columnDefs$pkClause)")
                db.execSQL("INSERT INTO `sessions_new` ($keepNames) SELECT $keepNames FROM `sessions`")
                db.execSQL("DROP TABLE `sessions`")
                db.execSQL("ALTER TABLE `sessions_new` RENAME TO `sessions`")
            }
        }

        // crosswordFeedbackMode, hangmanRevealSpeedMs and memoryFlipAnimation are gone (each option
        // removed outright; their old values are now fixed defaults or follow the global Reduce
        // Motion setting). autoAdvanceAfterCorrect is renamed to autoAdvance (same column, same
        // data, just the name AutoAdvanceDelay's sibling option expects). flashcardAutoFlip,
        // memoryCorrectPairMs and memorySubmitAnswer are brand new columns — flashcardAutoFlip is
        // derived from the existing flashcardAutoFlipSeconds value so nobody's current auto-flip
        // setting silently flips off; the other two have no prior data to derive from, so they just
        // take their plain defaults. Same PRAGMA-driven rebuild as MIGRATION_22_23, since this also
        // needs to drop columns.
        val MIGRATION_23_24 = object : androidx.room.migration.Migration(23, 24) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                val dropped = setOf("crosswordFeedbackMode", "hangmanRevealSpeedMs", "memoryFlipAnimation")
                val renamed = mapOf("autoAdvanceAfterCorrect" to "autoAdvance")
                data class Column(val name: String, val type: String, val notNull: Boolean, val default: String?, val isPk: Boolean)
                val columns = mutableListOf<Column>()
                db.query("PRAGMA table_info(`sessions`)").use { cursor ->
                    val nameIdx = cursor.getColumnIndexOrThrow("name")
                    val typeIdx = cursor.getColumnIndexOrThrow("type")
                    val notNullIdx = cursor.getColumnIndexOrThrow("notnull")
                    val dfltIdx = cursor.getColumnIndexOrThrow("dflt_value")
                    val pkIdx = cursor.getColumnIndexOrThrow("pk")
                    while (cursor.moveToNext()) {
                        val name = cursor.getString(nameIdx)
                        if (name in dropped) continue
                        columns.add(
                            Column(
                                name = renamed[name] ?: name,
                                type = cursor.getString(typeIdx),
                                notNull = cursor.getInt(notNullIdx) == 1,
                                default = if (cursor.isNull(dfltIdx)) null else cursor.getString(dfltIdx),
                                isPk = cursor.getInt(pkIdx) == 1
                            )
                        )
                    }
                }
                val oldNameOf = renamed.entries.associate { (old, new) -> new to old }
                val newColumnDefs = listOf(
                    "`flashcardAutoFlip` INTEGER NOT NULL DEFAULT 0",
                    "`memoryCorrectPairMs` INTEGER NOT NULL DEFAULT 0",
                    "`memorySubmitAnswer` INTEGER NOT NULL DEFAULT 0"
                )
                val columnDefs = columns.joinToString(", ") { col ->
                    buildString {
                        append("`${col.name}` ${col.type}")
                        if (col.notNull) append(" NOT NULL")
                        if (col.default != null) append(" DEFAULT ${col.default}")
                    }
                } + ", " + newColumnDefs.joinToString(", ")
                val pkNames = columns.filter { it.isPk }.map { it.name }
                val pkClause = if (pkNames.isNotEmpty()) ", PRIMARY KEY(${pkNames.joinToString(", ") { "`$it`" }})" else ""
                val newNames = columns.joinToString(", ") { "`${it.name}`" }
                val oldNames = columns.joinToString(", ") { "`${oldNameOf[it.name] ?: it.name}`" }

                db.execSQL("CREATE TABLE `sessions_new` ($columnDefs$pkClause)")
                db.execSQL(
                    "INSERT INTO `sessions_new` ($newNames, `flashcardAutoFlip`, `memoryCorrectPairMs`, `memorySubmitAnswer`) " +
                        "SELECT $oldNames, CASE WHEN `flashcardAutoFlipSeconds` > 0 THEN 1 ELSE 0 END, 0, 0 FROM `sessions`"
                )
                db.execSQL("DROP TABLE `sessions`")
                db.execSQL("ALTER TABLE `sessions_new` RENAME TO `sessions`")
            }
        }

        // freeformSwipeNavigation went from a Boolean (swipe vs. tap-to-navigate buttons) to a
        // 3-state Int (0 = swipe, 1 = button, 2 = both). Same column, same SQLite INTEGER type either
        // way, so no rebuild is needed — just remap the stored values so existing sessions keep their
        // actual behavior instead of being silently reinterpreted: old true (1, swipe) -> 0 (swipe),
        // old false (0, buttons) -> 1 (button).
        val MIGRATION_24_25 = object : androidx.room.migration.Migration(24, 25) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("UPDATE `sessions` SET `freeformSwipeNavigation` = CASE WHEN `freeformSwipeNavigation` = 1 THEN 0 ELSE 1 END")
            }
        }

        // Memory's grid column counts move from a standalone DataStore preference (shared across
        // every deck/session) into per-session mode options, matching maxMemoryTiles/memoryPeekSeconds
        // etc. New columns only — existing sessions get the same defaults the old preference used
        // (3/5), and the standalone preference itself is left in DataStore, simply unread from now on.
        val MIGRATION_25_26 = object : androidx.room.migration.Migration(25, 26) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `memoryGridColumnsPortrait` INTEGER NOT NULL DEFAULT 3")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `memoryGridColumnsLandscape` INTEGER NOT NULL DEFAULT 5")
            }
        }

        // New Typed Listen option: pick the answer from a multiple-choice list instead of typing it.
        val MIGRATION_26_27 = object : androidx.room.migration.Migration(26, 27) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `typedListenUseMultipleChoice` INTEGER NOT NULL DEFAULT 0")
            }
        }

        // Renamed SessionMode.TYPED_LISTEN -> LISTEN_TYPE and SPOKEN_LISTEN -> SEE_SPEAK (added
        // HEAR_MATCH as a new third audio mode alongside them) — remap stored rows so existing
        // sessions still open on the right screen.
        val MIGRATION_27_28 = object : androidx.room.migration.Migration(27, 28) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("UPDATE sessions SET mode = 'LISTEN_TYPE' WHERE mode = 'TYPED_LISTEN'")
                db.execSQL("UPDATE sessions SET mode = 'SEE_SPEAK' WHERE mode = 'SPOKEN_LISTEN'")
            }
        }

        // New Hear & Match mode: whether to auto-play every answer clip once when a card loads.
        val MIGRATION_28_29 = object : androidx.room.migration.Migration(28, 29) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `hearMatchAutoPlayAllOptions` INTEGER NOT NULL DEFAULT 0")
            }
        }

        // New "Hide Difficulty Selection" option, off by default so the difficulty slider/mark-known
        // button show up everywhere per the new consistency pass across study modes.
        val MIGRATION_29_30 = object : androidx.room.migration.Migration(29, 30) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `hideDifficultySelection` INTEGER NOT NULL DEFAULT 0")
            }
        }

        // Deck-aware "Default Prompt Side": a deck's own default strategy (AUTO_BY_DECK by default),
        // plus the once-per-session cached aggregate resolution a running session carries alongside
        // its own quizPromptSide.
        val MIGRATION_30_31 = object : androidx.room.migration.Migration(30, 31) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `decks` ADD COLUMN `defaultPromptSide` TEXT NOT NULL DEFAULT 'AUTO_BY_DECK'")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `resolvedAutoByDeckSide` TEXT NOT NULL DEFAULT 'FRONT'")
            }
        }

        // Per-deck "last exported" timestamp, shown in Deck Statistics — nullable, no decks have
        // one until their next export.
        val MIGRATION_31_32 = object : androidx.room.migration.Migration(31, 32) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `decks` ADD COLUMN `lastExportedAt` INTEGER")
            }
        }

        // New TemplateSet library (Template Editor's "Save as Template" / "Start from Template"):
        // saved front/back NoteField layouts, reusable as a starting point on other decks. Same
        // shape as the "collections" table added in MIGRATION_7_8 — new table, standard sync
        // metadata columns.
        val MIGRATION_32_33 = object : androidx.room.migration.Migration(32, 33) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("""
                CREATE TABLE IF NOT EXISTS `template_sets` (
                    `id` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `frontFields` TEXT NOT NULL,
                    `backFields` TEXT NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `isPendingSync` INTEGER NOT NULL,
                    `isDeleted` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
            """.trimIndent())
            }
        }

        // Star -&gt; Pin rename (decks) plus extending pinning to cards and saved sessions, plus the
        // per-deck "sort pinned cards first" opt-out.
        //
        // First attempt at this migration just added `isPinned` and left the old `isStarred`
        // column orphaned in place, reasoning it was harmless since RENAME/DROP COLUMN both need
        // SQLite versions newer than this app's minSdk 24 guarantees. That crashed in the field:
        // Room's post-migration schema validation does a strict comparison against the live
        // table, and an unexpected extra column fails it with "Migration didn't properly handle"
        // (androidx.room.util.TableInfo equality includes the full column set, not just "does the
        // entity's declared columns all exist"). Fixed by actually rebuilding `decks` without the
        // column, via the standard SQLite 12-step procedure (new table, copy data, drop old, rename)
        // - this works at any SQLite version, unlike ALTER TABLE RENAME/DROP COLUMN.
        val MIGRATION_33_34 = object : androidx.room.migration.Migration(33, 34) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("""
                CREATE TABLE `decks_new` (
                    `id` TEXT NOT NULL,
                    `name` TEXT NOT NULL,
                    `parentDeckId` TEXT,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    `averageQuizScore` REAL,
                    `normalizationType` INTEGER NOT NULL,
                    `deckSortMode` INTEGER NOT NULL,
                    `defaultPromptSide` TEXT NOT NULL,
                    `isPinned` INTEGER NOT NULL DEFAULT 0,
                    `cardIds` TEXT NOT NULL,
                    `frontLanguage` TEXT NOT NULL,
                    `backLanguage` TEXT NOT NULL,
                    `frontNoteTemplates` TEXT NOT NULL,
                    `backNoteTemplates` TEXT NOT NULL,
                    `description` TEXT NOT NULL,
                    `dailyNewCardLimit` INTEGER NOT NULL,
                    `dailyReviewLimit` INTEGER NOT NULL,
                    `fsrsEnabled` INTEGER NOT NULL,
                    `fsrsWeights` TEXT NOT NULL,
                    `fsrsDesiredRetention` REAL NOT NULL,
                    `fsrsMaximumInterval` INTEGER NOT NULL,
                    `linkageSettings` TEXT NOT NULL,
                    `sortPinnedCardsFirst` INTEGER NOT NULL DEFAULT 1,
                    `lastExportedAt` INTEGER,
                    `isPendingSync` INTEGER NOT NULL,
                    `isDeleted` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
            """.trimIndent())
                db.execSQL("""
                INSERT INTO `decks_new` (
                    id, name, parentDeckId, createdAt, updatedAt, averageQuizScore, normalizationType,
                    deckSortMode, defaultPromptSide, isPinned, cardIds, frontLanguage, backLanguage,
                    frontNoteTemplates, backNoteTemplates, description, dailyNewCardLimit, dailyReviewLimit,
                    fsrsEnabled, fsrsWeights, fsrsDesiredRetention, fsrsMaximumInterval, linkageSettings,
                    sortPinnedCardsFirst, lastExportedAt, isPendingSync, isDeleted
                )
                SELECT
                    id, name, parentDeckId, createdAt, updatedAt, averageQuizScore, normalizationType,
                    deckSortMode, defaultPromptSide, isStarred, cardIds, frontLanguage, backLanguage,
                    frontNoteTemplates, backNoteTemplates, description, dailyNewCardLimit, dailyReviewLimit,
                    fsrsEnabled, fsrsWeights, fsrsDesiredRetention, fsrsMaximumInterval, linkageSettings,
                    1, lastExportedAt, isPendingSync, isDeleted
                FROM `decks`
            """.trimIndent())
                db.execSQL("DROP TABLE `decks`")
                db.execSQL("ALTER TABLE `decks_new` RENAME TO `decks`")

                db.execSQL("ALTER TABLE `cards` ADD COLUMN `isPinned` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `isPinned` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `name` TEXT")
            }
        }

        // Session Preset Card — new standalone table for a reusable deck+mode+settings template
        // (not an ActiveSession). Same shape as `template_sets` (MIGRATION_32_33): a brand-new,
        // unrelated table, so (per the minSdk-24 RENAME/DROP COLUMN caveat above) a plain
        // CREATE TABLE is safe here — nothing renamed or dropped.
        val MIGRATION_34_35 = object : androidx.room.migration.Migration(34, 35) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("""
                CREATE TABLE IF NOT EXISTS `session_presets` (
                    `id` TEXT NOT NULL,
                    `deckId` TEXT NOT NULL,
                    `name` TEXT,
                    `sessionMode` TEXT NOT NULL,
                    `isWeighted` INTEGER NOT NULL,
                    `numCards` INTEGER NOT NULL,
                    `quizPromptSide` TEXT NOT NULL,
                    `numberOfAnswers` INTEGER NOT NULL,
                    `showCorrectLetters` INTEGER NOT NULL,
                    `limitAnswerPool` INTEGER NOT NULL,
                    `isGraded` INTEGER NOT NULL,
                    `allowMultipleGuesses` INTEGER NOT NULL,
                    `maxMemoryTiles` INTEGER NOT NULL,
                    `gridDensity` INTEGER NOT NULL,
                    `freeformLayoutVertical` INTEGER NOT NULL,
                    `selectionMode` TEXT NOT NULL,
                    `selectedTags` TEXT NOT NULL,
                    `selectedDifficulties` TEXT NOT NULL,
                    `excludeKnown` INTEGER NOT NULL,
                    `includeSuspended` INTEGER NOT NULL,
                    `selectedFlags` TEXT NOT NULL,
                    `audioPlaybackSpeed` REAL NOT NULL,
                    `audioReplayCount` INTEGER NOT NULL,
                    `audioAutoAdvance` INTEGER NOT NULL,
                    `audioAnswerDelaySeconds` REAL NOT NULL,
                    `audioNextCardDelaySeconds` REAL NOT NULL,
                    `freeformShowBothSides` INTEGER NOT NULL,
                    `freeformSwipeNavigation` INTEGER NOT NULL,
                    `typingIgnoreFormatting` INTEGER NOT NULL,
                    `typingDisableAutocorrect` INTEGER NOT NULL,
                    `typingShowLengthHint` INTEGER NOT NULL,
                    `typedListenUseMultipleChoice` INTEGER NOT NULL,
                    `hearMatchAutoPlayAllOptions` INTEGER NOT NULL,
                    `hideDifficultySelection` INTEGER NOT NULL,
                    `flashcardAutoFlipSeconds` INTEGER NOT NULL,
                    `flashcardAutoFlip` INTEGER NOT NULL,
                    `flashcardDoubleTapToFlip` INTEGER NOT NULL,
                    `flashcardRandomizeFirstSide` INTEGER NOT NULL,
                    `requireConfirmTap` INTEGER NOT NULL,
                    `autoAdvance` INTEGER NOT NULL,
                    `autoAdvanceDelaySeconds` REAL NOT NULL,
                    `autoListen` INTEGER NOT NULL,
                    `listenStartSound` INTEGER NOT NULL,
                    `listenCorrectSound` INTEGER NOT NULL,
                    `listenIncorrectSound` INTEGER NOT NULL,
                    `speakingFrontSpeed` REAL NOT NULL,
                    `speakingBackSpeed` REAL NOT NULL,
                    `listResetPosition` INTEGER NOT NULL,
                    `listDimWrongGuesses` INTEGER NOT NULL,
                    `listRemoveGuessed` INTEGER NOT NULL,
                    `matchingHighlightStyle` TEXT NOT NULL,
                    `matchingWrongDelayMs` INTEGER NOT NULL,
                    `matchingCorrectHighlightMs` INTEGER NOT NULL,
                    `matchingShowCorrectDialog` INTEGER NOT NULL,
                    `anagramFirstLetterHint` INTEGER NOT NULL,
                    `anagramUppercase` INTEGER NOT NULL,
                    `anagramColorVowels` INTEGER NOT NULL,
                    `crosswordHighlightWord` INTEGER NOT NULL,
                    `crosswordAutoAdvanceCell` INTEGER NOT NULL,
                    `crosswordCompactClues` INTEGER NOT NULL,
                    `hangmanMaxMistakes` INTEGER NOT NULL,
                    `hangmanHideVisual` INTEGER NOT NULL,
                    `memoryGrayMatched` INTEGER NOT NULL,
                    `memoryPeekSeconds` INTEGER NOT NULL,
                    `memoryGridColumnsPortrait` INTEGER NOT NULL,
                    `memoryGridColumnsLandscape` INTEGER NOT NULL,
                    `memoryWrongPairMs` INTEGER NOT NULL,
                    `memoryCorrectPairMs` INTEGER NOT NULL,
                    `memorySubmitAnswer` INTEGER NOT NULL,
                    `wordSearchHideFound` INTEGER NOT NULL,
                    `wordSearchHighlightColor` INTEGER NOT NULL,
                    `sortMode` TEXT NOT NULL,
                    `sortDirection` TEXT NOT NULL,
                    `sortSide` TEXT NOT NULL,
                    `alphabetStart` TEXT NOT NULL,
                    `alphabetEnd` TEXT NOT NULL,
                    `filterSide` TEXT NOT NULL,
                    `cardOrderStart` INTEGER NOT NULL,
                    `cardOrderEnd` INTEGER NOT NULL,
                    `timeValue` INTEGER NOT NULL,
                    `timeUnit` TEXT NOT NULL,
                    `filterType` TEXT NOT NULL,
                    `reviewCountThreshold` INTEGER NOT NULL,
                    `reviewCountDirection` TEXT NOT NULL,
                    `scoreThreshold` INTEGER NOT NULL,
                    `scoreDirection` TEXT NOT NULL,
                    `schedulingMode` TEXT NOT NULL,
                    `createdAt` INTEGER NOT NULL,
                    `updatedAt` INTEGER NOT NULL,
                    `isPendingSync` INTEGER NOT NULL,
                    `isDeleted` INTEGER NOT NULL,
                    PRIMARY KEY(`id`)
                )
            """.trimIndent())
            }
        }

        // Multi-select's "Hide from Recents" action (Recents screen) — a saved session can be
        // hidden from that one list without unpinning/deleting it, same shape as `isPinned`
        // (MIGRATION_33_34): a single new boolean column on the existing `sessions` table.
        val MIGRATION_35_36 = object : androidx.room.migration.Migration(35, 36) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `hiddenFromRecents` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_36_37 = object : androidx.room.migration.Migration(36, 37) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `decks` ADD COLUMN `templateMode` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `decks` ADD COLUMN `templateScope` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `cards` ADD COLUMN `enforcedTemplateSetId` TEXT")
                db.execSQL("ALTER TABLE `cards` ADD COLUMN `isDeckTemplateEnforced` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_37_38 = object : androidx.room.migration.Migration(37, 38) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `decks` ADD COLUMN `activeTemplateSetId` TEXT")
            }
        }

        val MIGRATION_38_39 = object : androidx.room.migration.Migration(38, 39) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `decks` ADD COLUMN `seedNewCardsFromTemplate` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `decks` ADD COLUMN `enforceTemplate` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_39_40 = object : androidx.room.migration.Migration(39, 40) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                // Text Normalization's correction toggles (trim/collapse spaces/punctuation
                // spacing/dedupe words) — every correction defaults to on.
                val defaultTextCorrections = "{\"trimWhitespace\":true,\"collapseConsecutiveSpaces\":true,\"addSpaceAfterPunctuation\":true,\"removeSpaceBeforePunctuation\":true,\"removeDuplicateConsecutiveWords\":true}"
                db.execSQL("ALTER TABLE `decks` ADD COLUMN `textCorrections` TEXT NOT NULL DEFAULT '$defaultTextCorrections'")
            }
        }

        // Time Tracking — local-only (like `furthestCardIndex`, not synced to Firestore) pause-safe
        // elapsed-time fields on the existing `sessions` table.
        val MIGRATION_40_41 = object : androidx.room.migration.Migration(40, 41) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `accumulatedTimeSeconds` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `sessionResumedAt` INTEGER NOT NULL DEFAULT 0")
            }
        }

        // Timed Sessions - local-only (like the Time Tracking columns above, not synced to Firestore)
        // fields on the existing `sessions` table, plus the same two settings on `session_presets`
        // so a saved preset round-trips its Timed Session choice too.
        val MIGRATION_41_42 = object : androidx.room.migration.Migration(41, 42) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `timedSessionEnabled` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `timedSessionDurationSeconds` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `endedByTimeout` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `session_presets` ADD COLUMN `timedSessionEnabled` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `session_presets` ADD COLUMN `timedSessionDurationSeconds` INTEGER NOT NULL DEFAULT 0")
            }
        }

        // Timed Session's two new options (pause-outside-session, display frequency), plus the
        // countdown's own pause-capable clock columns on `sessions` (local-only, not synced).
        val MIGRATION_42_43 = object : androidx.room.migration.Migration(42, 43) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `timedSessionPauseOutsideSession` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `timedSessionDisplayUpdateSeconds` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `timedSessionAccumulatedSeconds` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `timedSessionResumedAt` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `session_presets` ADD COLUMN `timedSessionPauseOutsideSession` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `session_presets` ADD COLUMN `timedSessionDisplayUpdateSeconds` INTEGER NOT NULL DEFAULT 0")
            }
        }

        // No MIGRATION_43_44: display frequency split into two independent values (under/over 1
        // minute remaining), replacing the single timedSessionDisplayUpdateSeconds column from
        // MIGRATION_42_43. SQLite can't drop a column without a full table rebuild, so rather than
        // hand-write one, this version bump is deliberately left without a migration path -
        // fallbackToDestructiveMigration() (below) wipes and recreates `sessions`/`session_presets`
        // instead. Expected/accepted to lose in-progress session state and saved presets on upgrade.

        // Records which category button (Learn/Practice/Quiz/Games/Guided) actually started a
        // session, instead of guessing it from mode/isGraded/schedulingMode - an ungraded Flashcard
        // session was otherwise indistinguishable between Learn and Practice, which made the Study
        // Hub show the same session under both section headers (deleting one made both vanish).
        // Backfilled for existing rows with the same guess the old derivation used, so nothing
        // changes for sessions already on disk - only sessions created after this migration get the
        // real, precise category.
        // SessionPreset has the same mode/isGraded/schedulingMode-only ambiguity (see its own
        // displayCategory()) - a pinned preset's badge has the identical Learn-vs-Practice gap,
        // fixed here the same way.
        val MIGRATION_45_46 = object : androidx.room.migration.Migration(45, 46) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `startedCategory` TEXT NOT NULL DEFAULT 'PRACTICE'")
                db.execSQL(
                    """
                    UPDATE `sessions` SET `startedCategory` = CASE
                        WHEN `mode` IN ('ANAGRAM', 'HANGMAN', 'MEMORY', 'CROSSWORD', 'WORD_SEARCH') THEN 'GAMES'
                        WHEN `mode` IN ('TYPING', 'FREEFORM', 'AUDIO') THEN 'LEARN'
                        WHEN `schedulingMode` = 'FSRS' THEN 'GUIDED'
                        WHEN `isGraded` = 1 THEN 'QUIZ'
                        ELSE 'PRACTICE'
                    END
                    """
                )
                db.execSQL("ALTER TABLE `session_presets` ADD COLUMN `startedCategory` TEXT NOT NULL DEFAULT 'PRACTICE'")
                db.execSQL(
                    """
                    UPDATE `session_presets` SET `startedCategory` = CASE
                        WHEN `sessionMode` IN ('ANAGRAM', 'HANGMAN', 'MEMORY', 'CROSSWORD', 'WORD_SEARCH') THEN 'GAMES'
                        WHEN `sessionMode` IN ('TYPING', 'FREEFORM', 'AUDIO') THEN 'LEARN'
                        WHEN `schedulingMode` = 'FSRS' THEN 'GUIDED'
                        WHEN `isGraded` = 1 THEN 'QUIZ'
                        ELSE 'PRACTICE'
                    END
                    """
                )
            }
        }

        // Continuous Sessions: never show completion, just reshuffle the same pool in place and
        // keep going. Plain opt-in flag, same shape for sessions and pinned presets - no backfill
        // needed since every existing row simply defaults to off.
        val MIGRATION_46_47 = object : androidx.room.migration.Migration(46, 47) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `continuousSession` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `session_presets` ADD COLUMN `continuousSession` INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_47_48 = object : androidx.room.migration.Migration(47, 48) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sessions` ADD COLUMN `timedSessionNeedsFreshStart` INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "studiare_database"
                )
                    .addMigrations(MIGRATION_7_8, MIGRATION_8_9, MIGRATION_10_11, MIGRATION_11_12, MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16, MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20, MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24, MIGRATION_24_25, MIGRATION_25_26, MIGRATION_26_27, MIGRATION_27_28, MIGRATION_28_29, MIGRATION_29_30, MIGRATION_30_31, MIGRATION_31_32, MIGRATION_32_33, MIGRATION_33_34, MIGRATION_34_35, MIGRATION_35_36, MIGRATION_36_37, MIGRATION_37_38, MIGRATION_38_39, MIGRATION_39_40, MIGRATION_40_41, MIGRATION_41_42, MIGRATION_42_43, MIGRATION_45_46, MIGRATION_46_47, MIGRATION_47_48)
                    .fallbackToDestructiveMigration()
                    .build()

                INSTANCE = instance
                instance
            }
        }
    }
}