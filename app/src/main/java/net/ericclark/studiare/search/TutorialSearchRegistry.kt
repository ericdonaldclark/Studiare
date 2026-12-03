package net.ericclark.studiare.search

import net.ericclark.studiare.R

/** One of the Tutorial dialog's "Explore More" page topics (see
 * [net.ericclark.studiare.screens.Dialogs.TutorialExploreMorePage]) — [topicId] matches the id
 * strings that page's own `startTopicId` param expects. */
data class TutorialSearchEntry(val topicId: String, val titleResId: Int, val bodyResId: Int)

val TutorialSearchRegistry: List<TutorialSearchEntry> = listOf(
    TutorialSearchEntry("templates", R.string.tutorial_topic_templates_title, R.string.tutorial_topic_templates_body),
    TutorialSearchEntry("editors", R.string.tutorial_topic_editors_title, R.string.tutorial_topic_editors_body),
    TutorialSearchEntry("sync", R.string.tutorial_topic_sync_title, R.string.tutorial_topic_sync_body),
    TutorialSearchEntry("customization", R.string.tutorial_topic_customization_title, R.string.tutorial_topic_customization_body),
    TutorialSearchEntry("categories", R.string.tutorial_topic_categories_title, R.string.tutorial_topic_categories_body),
    TutorialSearchEntry("promptSide", R.string.tutorial_topic_promptside_title, R.string.tutorial_topic_promptside_body),
    TutorialSearchEntry("shortcuts", R.string.tutorial_topic_shortcuts_title, R.string.tutorial_topic_shortcuts_body),
    TutorialSearchEntry("ankiImport", R.string.tutorial_topic_ankiimport_title, R.string.tutorial_topic_ankiimport_body),
    TutorialSearchEntry("tags", R.string.tutorial_topic_tags_title, R.string.tutorial_topic_tags_body),
    TutorialSearchEntry("session", R.string.tutorial_topic_session_title, R.string.tutorial_topic_session_body),
    TutorialSearchEntry("modeDefaults", R.string.tutorial_topic_modedefaults_title, R.string.tutorial_topic_modedefaults_body)
)
