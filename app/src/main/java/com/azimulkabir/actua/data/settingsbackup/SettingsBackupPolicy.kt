package com.azimulkabir.actua.data.settingsbackup

/**
 * The only preference files a settings backup may contain, and the keys inside them that stay behind.
 * Anything not listed here is never exported and never restored, even if a hand-edited file names it.
 *
 * Deliberately left out: credentials and keys (handled by the optional server login), backup passwords and
 * Google Drive or WebDAV sign-in, trusted certificates, the receipt photo folder permission, widget and
 * launcher icon state, and runtime state such as sync status, queues and per-device prompt counters.
 */
object SettingsBackupPolicy {
    /** Preference file name to the keys that must not travel. */
    val included: Map<String, (String) -> Boolean> = mapOf(
        "display_preferences" to { _ -> false },
        "home_preferences" to { _ -> false },
        "tab_bar_preferences" to { _ -> false },
        "budget_ui_preferences" to { _ -> false },
        "account_detail_preferences" to { _ -> false },
        "category_status_color_preferences" to { _ -> false },
        "favorite_preferences" to { _ -> false },
        "foreign_rate_preferences" to { _ -> false },
        "location_preferences" to { _ -> false },
        "screen_privacy_preferences" to { _ -> false },
        "app_lock_preferences" to { _ -> false },
        "bank_sync_on_open" to { _ -> false },
        "groschen_automatic_sync" to { _ -> false },
        "transaction_import" to { key -> key == "history" },
        "notification_import" to { key ->
            key == "queue" || key == "automationToken" || key.startsWith("automationRejection") ||
                key == "automationRejectedAt"
        },
    )

    /** Preference files that are intentionally never exported, so a new file has to be classified. */
    val excluded: Set<String> = setOf(
        "connection", "receipt_ai", "budget_encryption", "trusted_server_certificates", "client_certificate",
        "actua_gdrive_auth", "actua_gdrive_prefs", "gdrive_backup_encryption", "webdav_backup",
        "actua-backup-destination", "actua-receipt-photo-folder", "receipt_account_mappings",
        "icon_preferences", "app_icon", "widget_look_preferences", "home_widget_preferences",
        "schedule_widget_preferences", "widget_preview_state",
        "actua-sync-status", "actua-sync-work", "actua-synced-log", "actua-schedule-poster",
        "active_budget", "bank_sync_new", "schedule_reminders", "credit_card_notifications",
        "rating_prompt", "whats_new", "support_prompt", "supporter_perks", "groschen_pluggy",
        "groschen_invested_balance", "groschen_bank_snapshots", "groschen_sync_history",
    )

    fun isIncluded(file: String, key: String): Boolean {
        val skip = included[file] ?: return false
        return !skip(key)
    }
}
