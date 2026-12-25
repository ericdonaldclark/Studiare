package net.ericclark.studiare.search

import net.ericclark.studiare.R

/**
 * One entry in the Studiare Guide ([net.ericclark.studiare.screens.Dialogs.StudiareGuideContent]) —
 * either one of the 4 core concept cards (`topicId = "concept:0".."concept:3"`) or one of the 11
 * collapsible Explore More topics (`topicId` matches `startTopicId`).
 */
data class TutorialSearchEntry(
    val topicId: String,
    val titleResId: Int,
    val bodyResIds: List<Int>,
    val isCoreConcept: Boolean = false
)

val TutorialSearchRegistry: List<TutorialSearchEntry> = listOf(
    // --- Core Concepts carousel ---
    TutorialSearchEntry(
        topicId = "concept:0",
        titleResId = R.string.guide_card_decks_sets_title,
        bodyResIds = listOf(
            R.string.guide_card_decks_sets_bullet_1,
            R.string.guide_card_decks_sets_bullet_2,
            R.string.guide_card_decks_sets_bullet_3
        ),
        isCoreConcept = true
    ),
    TutorialSearchEntry(
        topicId = "concept:1",
        titleResId = R.string.guide_card_categories_modes_title,
        bodyResIds = listOf(
            R.string.guide_card_categories_modes_bullet_1,
            R.string.guide_card_categories_modes_bullet_2,
            R.string.guide_card_categories_modes_bullet_3
        ),
        isCoreConcept = true
    ),
    TutorialSearchEntry(
        topicId = "concept:2",
        titleResId = R.string.guide_card_grading_title,
        bodyResIds = listOf(
            R.string.guide_card_grading_bullet_1,
            R.string.guide_card_grading_bullet_2,
            R.string.guide_card_grading_bullet_3
        ),
        isCoreConcept = true
    ),
    TutorialSearchEntry(
        topicId = "concept:3",
        titleResId = R.string.guide_card_organizing_title,
        bodyResIds = listOf(
            R.string.guide_card_organizing_bullet_1,
            R.string.guide_card_organizing_bullet_2,
            R.string.guide_card_organizing_bullet_3
        ),
        isCoreConcept = true
    ),
    // --- Explore More topics ---
    TutorialSearchEntry("templates", R.string.tutorial_topic_templates_title, listOf(R.string.tutorial_topic_templates_subtitle, R.string.tutorial_topic_templates_body)),
    TutorialSearchEntry("editors", R.string.tutorial_topic_editors_title, listOf(R.string.tutorial_topic_editors_subtitle, R.string.tutorial_topic_editors_body)),
    TutorialSearchEntry("sync", R.string.tutorial_topic_sync_title, listOf(R.string.tutorial_topic_sync_subtitle, R.string.tutorial_topic_sync_body)),
    TutorialSearchEntry("customization", R.string.tutorial_topic_customization_title, listOf(R.string.tutorial_topic_customization_subtitle, R.string.tutorial_topic_customization_body)),
    TutorialSearchEntry("categories", R.string.tutorial_topic_categories_title, listOf(R.string.tutorial_topic_categories_subtitle, R.string.tutorial_topic_categories_body)),
    TutorialSearchEntry("promptSide", R.string.tutorial_topic_promptside_title, listOf(R.string.tutorial_topic_promptside_subtitle, R.string.tutorial_topic_promptside_body)),
    TutorialSearchEntry("shortcuts", R.string.tutorial_topic_shortcuts_title, listOf(R.string.tutorial_topic_shortcuts_subtitle, R.string.tutorial_topic_shortcuts_body)),
    TutorialSearchEntry("ankiImport", R.string.tutorial_topic_ankiimport_title, listOf(R.string.tutorial_topic_ankiimport_subtitle, R.string.tutorial_topic_ankiimport_body)),
    TutorialSearchEntry("tags", R.string.tutorial_topic_tags_title, listOf(R.string.tutorial_topic_tags_subtitle, R.string.tutorial_topic_tags_body)),
    TutorialSearchEntry("session", R.string.tutorial_topic_session_title, listOf(R.string.tutorial_topic_session_subtitle, R.string.tutorial_topic_session_body)),
    TutorialSearchEntry("modeDefaults", R.string.tutorial_topic_modedefaults_title, listOf(R.string.tutorial_topic_modedefaults_subtitle, R.string.tutorial_topic_modedefaults_body))
)
