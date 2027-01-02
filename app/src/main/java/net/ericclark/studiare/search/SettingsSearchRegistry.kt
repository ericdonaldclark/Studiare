package net.ericclark.studiare.search

import net.ericclark.studiare.R
import net.ericclark.studiare.components.speech.WhisperModelSize
import net.ericclark.studiare.data.CardSide
import net.ericclark.studiare.data.DeckSetsDisplayMode
import net.ericclark.studiare.data.NormalizationType
import net.ericclark.studiare.data.SortMode
import net.ericclark.studiare.data.StartupTab

/**
 * Every individually-searchable row in Settings, hand-maintained (see [SettingsSearchEntry] for
 * why). Each category also gets a "self" entry (its own heading, no [SettingsSearchEntry.labelResId]
 * beyond the category title) so searching the category's own name surfaces it even before any of
 * its rows match.
 *
 * Option values and descriptions are stored as `R.string.*` resource IDs (matching the exact
 * resources rendered by Settings) so adding translations automatically localizes search.
 */
val SettingsSearchRegistry: List<SettingsSearchEntry> = listOf(
    // --- Category headings themselves ---
    SettingsSearchEntry(R.string.customization, "customization", R.string.customization),
    SettingsSearchEntry(R.string.keyboard_settings_title, "keyboard", R.string.keyboard_settings_title, descriptionResId = R.string.keyboard_settings_subtitle),
    SettingsSearchEntry(R.string.mode_defaults_title, "mode_defaults", R.string.mode_defaults_title, descriptionResId = R.string.mode_defaults_subtitle),
    SettingsSearchEntry(R.string.backup_and_sync, "backup", R.string.backup_and_sync),
    SettingsSearchEntry(R.string.audio_voice_category, "audio_voice", R.string.audio_voice_category),
    SettingsSearchEntry(R.string.deck_options_title, "deck_options", R.string.deck_options_title),
    SettingsSearchEntry(R.string.tags_and_templates, "tags", R.string.tags_and_templates),
    SettingsSearchEntry(R.string.help, "help", R.string.help, descriptionResId = R.string.help_subtitle),
    SettingsSearchEntry(R.string.app_tools_and_info, "app_tools_info", R.string.app_tools_and_info),
    SettingsSearchEntry(R.string.about, "app_tools_info", R.string.app_tools_and_info, "about", R.string.about, descriptionResId = R.string.app_info),
    SettingsSearchEntry(R.string.info, "app_tools_info", R.string.app_tools_and_info, "info", R.string.info, descriptionResId = R.string.stats_for_nerds),
    SettingsSearchEntry(R.string.debug, "app_tools_info", R.string.app_tools_and_info, "debug", R.string.debug, debugOnly = true, descriptionResId = R.string.developer_tools),

    // --- Customization ---
    SettingsSearchEntry(
        labelResId = R.string.theme,
        categoryId = "customization",
        categoryTitleResId = R.string.customization,
        optionResIds = listOf(
            R.string.use_system_theme,
            R.string.light_mode,
            R.string.dark_mode,
            R.string.bw_mode,
            R.string.custom
        )
    ),
    SettingsSearchEntry(
        labelResId = R.string.spacing,
        categoryId = "customization",
        categoryTitleResId = R.string.customization,
        optionResIds = listOf(
            R.string.compact_mode,
            R.string.normal_mode,
            R.string.comfortable_mode,
            R.string.tighter_layout,
            R.string.standard_material_3,
            R.string.expressive_airy
        )
    ),
    SettingsSearchEntry(
        labelResId = R.string.home_view,
        categoryId = "customization",
        categoryTitleResId = R.string.customization,
        optionResIds = listOf(R.string.tiles_view_label, R.string.tree_view_label),
        descriptionResId = R.string.home_view_desc
    ),
    SettingsSearchEntry(
        labelResId = R.string.display_sets,
        categoryId = "customization",
        categoryTitleResId = R.string.customization,
        optionResIds = DeckSetsDisplayMode.entries.map { it.labelResId },
        descriptionResId = R.string.display_sets_desc
    ),
    SettingsSearchEntry(
        labelResId = R.string.decks_column_layout_title,
        categoryId = "customization",
        categoryTitleResId = R.string.customization,
        desktopWidthOnly = true,
        optionResIds = listOf(R.string.decks_column_layout_single),
        descriptionResId = R.string.decks_column_layout_desc
    ),
    SettingsSearchEntry(
        labelResId = R.string.tree_layout,
        categoryId = "customization",
        categoryTitleResId = R.string.customization,
        optionResIds = listOf(
            R.string.tree_layout_vertical,
            R.string.tree_layout_horizontal,
            R.string.tree_layout_panes
        ),
        descriptionResId = R.string.tree_layout_desc
    ),
    SettingsSearchEntry(
        labelResId = R.string.side_sheet_position,
        categoryId = "customization",
        categoryTitleResId = R.string.customization,
        optionResIds = listOf(R.string.left, R.string.right),
        descriptionResId = R.string.side_sheet_position_desc
    ),
    SettingsSearchEntry(
        labelResId = R.string.startup_tab,
        categoryId = "customization",
        categoryTitleResId = R.string.customization,
        optionResIds = StartupTab.entries.map { it.labelResId },
        descriptionResId = R.string.startup_tab_desc
    ),
    SettingsSearchEntry(
        labelResId = R.string.reduce_motion,
        categoryId = "customization",
        categoryTitleResId = R.string.customization,
        optionResIds = listOf(R.string.on, R.string.off),
        descriptionResId = R.string.reduce_motion_desc
    ),
    SettingsSearchEntry(
        labelResId = R.string.disable_card_flip_animations,
        categoryId = "customization",
        categoryTitleResId = R.string.customization,
        optionResIds = listOf(R.string.on, R.string.off),
        descriptionResId = R.string.disable_card_flip_animations_desc
    ),
    SettingsSearchEntry(
        labelResId = R.string.always_open_bulk_editor,
        categoryId = "customization",
        categoryTitleResId = R.string.customization,
        optionResIds = listOf(R.string.simple_editor, R.string.bulk_editor),
        descriptionResId = R.string.always_open_bulk_editor_desc
    ),
    SettingsSearchEntry(
        labelResId = R.string.stopwatch_display_frequency,
        categoryId = "customization",
        categoryTitleResId = R.string.customization,
        desktopWidthOnly = true
    ),

    // --- Mode Defaults ---
    SettingsSearchEntry(R.string.timed_session_notifications_toggle, "mode_defaults", R.string.mode_defaults_title),

    // --- Backup & Sync ---
    SettingsSearchEntry(R.string.sync_decks_cards, "backup", R.string.backup_and_sync),
    SettingsSearchEntry(R.string.sync_review_data, "backup", R.string.backup_and_sync),
    SettingsSearchEntry(R.string.sync_saved_sessions, "backup", R.string.backup_and_sync),
    SettingsSearchEntry(R.string.sync_wifi_only, "backup", R.string.backup_and_sync),
    SettingsSearchEntry(R.string.scheduled_backup_enable, "backup", R.string.backup_and_sync),
    SettingsSearchEntry(
        labelResId = R.string.backup_interval,
        categoryId = "backup",
        categoryTitleResId = R.string.backup_and_sync,
        optionResIds = listOf(
            R.string.backup_interval_hours,
            R.string.backup_interval_days,
            R.string.backup_interval_weeks,
            R.string.backup_interval_months
        )
    ),
    SettingsSearchEntry(R.string.backup_destination, "backup", R.string.backup_and_sync),
    SettingsSearchEntry(R.string.media_storage_header, "backup", R.string.backup_and_sync),
    SettingsSearchEntry(R.string.retention_header, "backup", R.string.backup_and_sync),
    SettingsSearchEntry(R.string.backup_notifications_toggle, "backup", R.string.backup_and_sync),
    SettingsSearchEntry(R.string.select_format_and_content, "backup", R.string.backup_and_sync),

    // --- Audio & Voice ---
    SettingsSearchEntry(R.string.audio_output, "audio_voice", R.string.audio_voice_category),
    SettingsSearchEntry(
        labelResId = R.string.audio_session_notifications_toggle,
        categoryId = "audio_voice",
        categoryTitleResId = R.string.audio_voice_category,
        descriptionResId = R.string.audio_session_notifications_desc
    ),
    SettingsSearchEntry(
        labelResId = R.string.speech_recognition_category,
        categoryId = "audio_voice",
        categoryTitleResId = R.string.audio_voice_category,
        optionResIds = WhisperModelSize.entries.map { it.labelResId },
        descriptionResId = R.string.speech_recognition_desc
    ),

    // --- Deck Options ---
    SettingsSearchEntry(
        labelResId = R.string.sort_card_order,
        categoryId = "deck_options",
        categoryTitleResId = R.string.deck_options_title,
        optionResIds = SortMode.entries.map { it.labelResId },
        descriptionResId = R.string.sort_card_order_explainer
    ),
    SettingsSearchEntry(
        labelResId = R.string.default_prompt_side,
        categoryId = "deck_options",
        categoryTitleResId = R.string.deck_options_title,
        optionResIds = CardSide.entries.map { it.labelResId },
        descriptionResId = R.string.default_prompt_side_explainer
    ),
    SettingsSearchEntry(R.string.language_set, "deck_options", R.string.deck_options_title),
    SettingsSearchEntry(
        labelResId = R.string.case_normalization,
        categoryId = "deck_options",
        categoryTitleResId = R.string.deck_options_title,
        optionResIds = NormalizationType.entries.map { it.labelResId },
        descriptionResId = R.string.case_normalization_explainer
    ),

    // --- Tags & Templates ---
    SettingsSearchEntry(
        labelResId = R.string.tag_text_normalization,
        categoryId = "tags",
        categoryTitleResId = R.string.tags_and_templates,
        optionResIds = NormalizationType.entries.map { it.labelResId },
        descriptionResId = R.string.tag_text_normalization_explainer
    ),

    // --- Help ---
    SettingsSearchEntry(R.string.import_sample_deck, "help", R.string.help),
    SettingsSearchEntry(R.string.reset_in_app_tips, "help", R.string.help),
    SettingsSearchEntry(R.string.studiare_guide_title, "help", R.string.help),

    // --- App Tools & Info > Debug (debug builds only) ---
    SettingsSearchEntry(R.string.manage_saved_preferences, "app_tools_info", R.string.app_tools_and_info, "debug", R.string.debug, debugOnly = true),
    SettingsSearchEntry(R.string.open_quick_setup, "app_tools_info", R.string.app_tools_and_info, "debug", R.string.debug, debugOnly = true),
    SettingsSearchEntry(R.string.force_crash, "app_tools_info", R.string.app_tools_and_info, "debug", R.string.debug, debugOnly = true),
    SettingsSearchEntry(R.string.field_mapper, "app_tools_info", R.string.app_tools_and_info, "debug", R.string.debug, debugOnly = true),
    SettingsSearchEntry(R.string.ui_playground, "app_tools_info", R.string.app_tools_and_info, "debug", R.string.debug, debugOnly = true, directRoute = "uiPlayground"),
    SettingsSearchEntry(
        labelResId = R.string.show_size_overlay,
        categoryId = "app_tools_info",
        categoryTitleResId = R.string.app_tools_and_info,
        subCategoryId = "debug",
        subCategoryTitleResId = R.string.debug,
        debugOnly = true,
        descriptionResId = R.string.show_size_overlay_desc
    ),
    SettingsSearchEntry(
        labelResId = R.string.force_show_keyboard_settings,
        categoryId = "app_tools_info",
        categoryTitleResId = R.string.app_tools_and_info,
        subCategoryId = "debug",
        subCategoryTitleResId = R.string.debug,
        debugOnly = true,
        descriptionResId = R.string.force_show_keyboard_settings_desc
    )
)

/** Returns a direct NavHost route if [settingResultId] maps to a Settings entry that launches its
 * own screen directly (e.g. `uiPlayground`), or `null` for standard Settings rows. */
fun directRouteForSettingSearchId(settingResultId: String): String? =
    SettingsSearchRegistry.firstOrNull {
        "${it.categoryId}:${it.subCategoryId}:${it.labelResId}" == settingResultId
    }?.directRoute
