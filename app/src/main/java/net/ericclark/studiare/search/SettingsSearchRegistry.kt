package net.ericclark.studiare.search

import net.ericclark.studiare.R

/**
 * Every individually-searchable row in Settings, hand-maintained (see [SettingsSearchEntry] for
 * why). Each category also gets a "self" entry (its own heading, no [SettingsSearchEntry.labelResId]
 * beyond the category title) so searching the category's own name surfaces it even before any of
 * its rows match.
 *
 * This is a snapshot of Settings as of universal search's introduction, not an exhaustive,
 * permanently-complete list — new settings rows need a new entry added here by hand, the same way
 * a new screen needs a new route. Missing an entry only means that one row doesn't show up in
 * search; it doesn't break anything.
 */
val SettingsSearchRegistry: List<SettingsSearchEntry> = listOf(
    // --- Category headings themselves ---
    SettingsSearchEntry(R.string.customization, "customization", R.string.customization),
    SettingsSearchEntry(R.string.keyboard_settings_title, "keyboard", R.string.keyboard_settings_title),
    SettingsSearchEntry(R.string.mode_defaults_title, "mode_defaults", R.string.mode_defaults_title),
    SettingsSearchEntry(R.string.backup_and_sync, "backup", R.string.backup_and_sync),
    SettingsSearchEntry(R.string.audio_voice_category, "audio_voice", R.string.audio_voice_category),
    SettingsSearchEntry(R.string.deck_options_title, "deck_options", R.string.deck_options_title),
    SettingsSearchEntry(R.string.tags_and_templates, "tags", R.string.tags_and_templates),
    SettingsSearchEntry(R.string.app_tools_and_info, "app_tools_info", R.string.app_tools_and_info),
    SettingsSearchEntry(R.string.about, "app_tools_info", R.string.app_tools_and_info, "about", R.string.about),
    SettingsSearchEntry(R.string.help, "app_tools_info", R.string.app_tools_and_info, "help", R.string.help),
    SettingsSearchEntry(R.string.info, "app_tools_info", R.string.app_tools_and_info, "info", R.string.info),
    SettingsSearchEntry(R.string.debug, "app_tools_info", R.string.app_tools_and_info, "debug", R.string.debug, debugOnly = true),

    // --- Customization ---
    SettingsSearchEntry(R.string.theme, "customization", R.string.customization),
    SettingsSearchEntry(R.string.spacing, "customization", R.string.customization),
    SettingsSearchEntry(R.string.home_view, "customization", R.string.customization),
    SettingsSearchEntry(R.string.display_sets, "customization", R.string.customization),
    SettingsSearchEntry(R.string.decks_column_layout_title, "customization", R.string.customization, desktopWidthOnly = true),
    SettingsSearchEntry(R.string.tree_layout, "customization", R.string.customization),
    SettingsSearchEntry(R.string.side_sheet_position, "customization", R.string.customization),
    SettingsSearchEntry(R.string.reduce_motion, "customization", R.string.customization),
    SettingsSearchEntry(R.string.disable_card_flip_animations, "customization", R.string.customization),
    SettingsSearchEntry(R.string.always_open_bulk_editor, "customization", R.string.customization),
    SettingsSearchEntry(R.string.stopwatch_display_frequency, "customization", R.string.customization, desktopWidthOnly = true),

    // --- Mode Defaults ---
    SettingsSearchEntry(R.string.timed_session_notifications_toggle, "mode_defaults", R.string.mode_defaults_title),

    // --- Backup & Sync ---
    SettingsSearchEntry(R.string.sync_decks_cards, "backup", R.string.backup_and_sync),
    SettingsSearchEntry(R.string.sync_review_data, "backup", R.string.backup_and_sync),
    SettingsSearchEntry(R.string.sync_saved_sessions, "backup", R.string.backup_and_sync),
    SettingsSearchEntry(R.string.sync_wifi_only, "backup", R.string.backup_and_sync),
    SettingsSearchEntry(R.string.scheduled_backup_enable, "backup", R.string.backup_and_sync),
    SettingsSearchEntry(R.string.backup_interval, "backup", R.string.backup_and_sync),
    SettingsSearchEntry(R.string.backup_destination, "backup", R.string.backup_and_sync),
    SettingsSearchEntry(R.string.media_storage_header, "backup", R.string.backup_and_sync),
    SettingsSearchEntry(R.string.retention_header, "backup", R.string.backup_and_sync),
    SettingsSearchEntry(R.string.backup_notifications_toggle, "backup", R.string.backup_and_sync),
    SettingsSearchEntry(R.string.select_format_and_content, "backup", R.string.backup_and_sync),

    // --- Audio & Voice ---
    SettingsSearchEntry(R.string.audio_output, "audio_voice", R.string.audio_voice_category),
    SettingsSearchEntry(R.string.audio_session_notifications_toggle, "audio_voice", R.string.audio_voice_category),
    SettingsSearchEntry(R.string.speech_recognition_category, "audio_voice", R.string.audio_voice_category),

    // --- Deck Options ---
    SettingsSearchEntry(R.string.sort_card_order, "deck_options", R.string.deck_options_title),
    SettingsSearchEntry(R.string.default_prompt_side, "deck_options", R.string.deck_options_title),
    SettingsSearchEntry(R.string.language_set, "deck_options", R.string.deck_options_title),
    SettingsSearchEntry(R.string.case_normalization, "deck_options", R.string.deck_options_title),

    // --- Tags & Templates ---
    SettingsSearchEntry(R.string.tag_text_normalization, "tags", R.string.tags_and_templates),

    // --- App Tools & Info > Help ---
    SettingsSearchEntry(R.string.setup_in_app_tips, "app_tools_info", R.string.app_tools_and_info, "help", R.string.help),
    SettingsSearchEntry(R.string.reset_in_app_tips, "app_tools_info", R.string.app_tools_and_info, "help", R.string.help),
    SettingsSearchEntry(R.string.replay_tutorial, "app_tools_info", R.string.app_tools_and_info, "help", R.string.help),
    SettingsSearchEntry(R.string.import_sample_deck, "app_tools_info", R.string.app_tools_and_info, "help", R.string.help),

    // --- App Tools & Info > Debug (debug builds only) ---
    SettingsSearchEntry(R.string.manage_saved_preferences, "app_tools_info", R.string.app_tools_and_info, "debug", R.string.debug, debugOnly = true),
    SettingsSearchEntry(R.string.force_crash, "app_tools_info", R.string.app_tools_and_info, "debug", R.string.debug, debugOnly = true),
    SettingsSearchEntry(R.string.field_mapper, "app_tools_info", R.string.app_tools_and_info, "debug", R.string.debug, debugOnly = true),
    SettingsSearchEntry(R.string.ui_playground, "app_tools_info", R.string.app_tools_and_info, "debug", R.string.debug, debugOnly = true),
    SettingsSearchEntry(R.string.show_size_overlay, "app_tools_info", R.string.app_tools_and_info, "debug", R.string.debug, debugOnly = true)
)
