package net.ericclark.studiare.components

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import net.ericclark.studiare.BackupDestination
import net.ericclark.studiare.BackupRetention
import net.ericclark.studiare.PreferenceManager
import net.ericclark.studiare.data.AppDatabase
import net.ericclark.studiare.data.DeckWithCards
import org.json.JSONArray
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BackupRunSummary(val success: Boolean, val failureReason: BackupFailureReason? = null)

/** Why a scheduled/manual backup run didn't produce a file - shown in Settings next to the failed
 *  run's timestamp so the user knows what to check, instead of a one-size-fits-all message. */
enum class BackupFailureReason {
    /** Couldn't even build the export (e.g. the Anki package writer failed) - a bug, not something the user can fix from Settings. */
    CONTENT_BUILD_FAILED,
    /** Local: no folder chosen yet. Drive: never connected. */
    NO_DESTINATION_CONFIGURED,
    /** Local only: the chosen folder no longer exists, isn't a folder, or its grant was revoked. */
    DESTINATION_UNAVAILABLE,
    /** Local only: the folder exists but the file couldn't be created/written (e.g. storage full). */
    WRITE_FAILED,
    /** Drive only: authorization failed or needs the user's consent again (see driveBackupNeedsReauth). */
    DRIVE_AUTH_FAILED,
    /** Drive only: authorized, but creating the backup folder or uploading the file failed (e.g. no network). */
    DRIVE_UPLOAD_FAILED,
    /** An unexpected exception was thrown partway through - no more specific reason available. */
    UNKNOWN
}

/** The user-facing explanation string for a failed run - shared by Settings' inline explanation
 *  and [BackupResultNotifier]'s notification text, so the two always agree. */
fun BackupFailureReason?.explanationStringRes(): Int = when (this) {
    BackupFailureReason.CONTENT_BUILD_FAILED -> net.ericclark.studiare.R.string.backup_failed_reason_content_build_failed
    BackupFailureReason.NO_DESTINATION_CONFIGURED -> net.ericclark.studiare.R.string.backup_failed_reason_no_destination_configured
    BackupFailureReason.DESTINATION_UNAVAILABLE -> net.ericclark.studiare.R.string.backup_failed_reason_destination_unavailable
    BackupFailureReason.WRITE_FAILED -> net.ericclark.studiare.R.string.backup_failed_reason_write_failed
    BackupFailureReason.DRIVE_AUTH_FAILED -> net.ericclark.studiare.R.string.backup_failed_reason_drive_auth_failed
    BackupFailureReason.DRIVE_UPLOAD_FAILED -> net.ericclark.studiare.R.string.backup_failed_reason_drive_upload_failed
    BackupFailureReason.UNKNOWN, null -> net.ericclark.studiare.R.string.backup_failed_reason_unknown
}

/** What actually gets written — built once per run, then handed to whichever destination is enabled. */
private data class BackupContent(val bytes: ByteArray, val mimeType: String, val fileExtension: String)

private const val BACKUP_FILE_PREFIX = "Studiare_Backup_"

/**
 * The scheduled-backup choke point: resolves the configured decks (all of them, unless the user
 * narrowed it down via Settings → Automatic Backups → "Select Format and Content"), builds the
 * configured format (JSON by default, or CSV/Anki `.apkg`/`.colpkg`), writes it to the one
 * currently-selected destination (local folder or Google Drive — a single choice, not both at
 * once), sweeps that destination's retention, and stamps `lastExportedAt` on every exported deck.
 * Called by [ScheduledBackupWorker] for both the periodic schedule and manual "Back up now" runs —
 * never touches [net.ericclark.studiare.FlashcardViewModel], since a background worker has none.
 * Runs regardless of the master "Enable Automatic Backups" toggle — that toggle only controls
 * whether the periodic schedule is enqueued (see `FlashcardViewModel`'s `init` block); "Back up
 * now" is an explicit user action and always goes through.
 */
class ScheduledBackupManager(private val context: Context) {
    private val preferenceManager = PreferenceManager(context)

    suspend fun runBackup(): BackupRunSummary = withContext(Dispatchers.IO) {
        val prefs = preferenceManager
        val database = AppDatabase.getDatabase(context)
        val decks = database.deckDao().getAllActiveDecks().first()
        val cards = database.cardDao().getAllActiveCards().first()
        val tags = database.tagDao().getAllActiveTags().first()
        val templateSets = database.templateSetDao().getAllActiveTemplateSets().first()
        var decksWithCards = DeckLinkageResolver.resolveEffectiveDecks(decks, cards)

        // null (the default, unless the user has picked specific decks via "Select Format and
        // Content") means every active deck — including ones created after that was configured.
        val deckIdsJson = prefs.backupDeckIdsFlow.first()
        if (deckIdsJson != null) {
            val selectedIds = runCatching {
                val array = JSONArray(deckIdsJson)
                (0 until array.length()).map { array.getString(it) }.toSet()
            }.getOrDefault(emptySet())
            decksWithCards = decksWithCards.filter { it.deck.id in selectedIds }
        }

        if (!prefs.backupIncludeMetadataFlow.first()) {
            decksWithCards = stripMetadataForExport(decksWithCards)
        }

        val content = buildBackupContent(prefs.backupFormatFlow.first(), decksWithCards, tags, templateSets)
        if (content == null) {
            prefs.recordBackupRun(false, BackupFailureReason.CONTENT_BUILD_FAILED)
            return@withContext BackupRunSummary(false, BackupFailureReason.CONTENT_BUILD_FAILED)
        }

        val dateFormat = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.getDefault())
        val fileBaseName = "$BACKUP_FILE_PREFIX${dateFormat.format(Date())}"

        val destination = prefs.backupDestinationFlow.first()
        val failureReason = runCatching {
            if (destination == BackupDestination.DRIVE) writeDriveBackup(fileBaseName, content, prefs) else writeLocalBackup(fileBaseName, content, prefs)
        }.getOrDefault(BackupFailureReason.UNKNOWN)
        val success = failureReason == null
        prefs.recordBackupRun(success, failureReason)

        if (success) {
            val now = System.currentTimeMillis()
            decksWithCards.forEach { deckWithCards ->
                database.deckDao().insertOrUpdate(deckWithCards.deck.copy(lastExportedAt = now, isPendingSync = true))
            }
        }

        BackupRunSummary(success, failureReason)
    }

    /** Anki formats write through [buildAnkiPackage]'s own destination-`Uri` writer, so they're staged to a temp cache file first and read back as bytes. */
    private suspend fun buildBackupContent(
        format: String,
        decksToExport: List<DeckWithCards>,
        tags: List<net.ericclark.studiare.data.TagDefinition>,
        templateSets: List<net.ericclark.studiare.data.TemplateSet>
    ): BackupContent? = when (format) {
        "CSV" -> BackupContent(buildDecksCsv(decksToExport, tags, templateSets).toByteArray(), "text/csv", "csv")
        "ANKI_APKG", "ANKI_COLPKG" -> {
            val tempFile = File(context.cacheDir, "scheduled_backup_${System.currentTimeMillis()}.tmp")
            val built = runCatching { buildAnkiPackage(context, decksToExport, Uri.fromFile(tempFile)) }.getOrDefault(false)
            if (built && tempFile.exists()) {
                val bytes = tempFile.readBytes()
                tempFile.delete()
                BackupContent(bytes, "application/octet-stream", if (format == "ANKI_APKG") "apkg" else "colpkg")
            } else {
                tempFile.delete()
                null
            }
        }
        "ZIP", "TAR_GZ" -> {
            val isTarGz = format == "TAR_GZ"
            val tempFile = File(context.cacheDir, "scheduled_backup_${System.currentTimeMillis()}.tmp")
            val built = runCatching { buildStudiareArchive(context, decksToExport, tags, templateSets, Uri.fromFile(tempFile), isTarGz) }.getOrDefault(false)
            if (built && tempFile.exists()) {
                val bytes = tempFile.readBytes()
                tempFile.delete()
                BackupContent(bytes, "application/octet-stream", if (isTarGz) "tar.gz" else "zip")
            } else {
                tempFile.delete()
                null
            }
        }
        else -> BackupContent(buildDecksJson(decksToExport, tags, templateSets).toByteArray(), "application/json", "json")
    }

    /** Returns null on success, or the specific reason it failed. */
    private suspend fun writeLocalBackup(fileBaseName: String, content: BackupContent, prefs: PreferenceManager): BackupFailureReason? {
        val folderUriString = prefs.localBackupFolderUriFlow.first() ?: return BackupFailureReason.NO_DESTINATION_CONFIGURED
        val folder = DocumentFile.fromTreeUri(context, Uri.parse(folderUriString)) ?: return BackupFailureReason.DESTINATION_UNAVAILABLE
        if (!folder.exists() || !folder.isDirectory) return BackupFailureReason.DESTINATION_UNAVAILABLE
        val newFile = folder.createFile(content.mimeType, "$fileBaseName.${content.fileExtension}") ?: return BackupFailureReason.WRITE_FAILED
        val written = context.contentResolver.openOutputStream(newFile.uri)?.use { it.write(content.bytes) }
        if (written == null) return BackupFailureReason.WRITE_FAILED

        val retention = prefs.backupRetentionCountFlow.first()
        if (retention != BackupRetention.UNLIMITED) {
            folder.listFiles()
                .filter { it.name?.startsWith(BACKUP_FILE_PREFIX) == true }
                .sortedByDescending { it.name } // filenames embed yyyy-MM-dd_HHmm, so lexicographic order is chronological
                .drop(retention)
                .forEach { it.delete() }
        }
        return null
    }

    /** Returns null on success, or the specific reason it failed. */
    private suspend fun writeDriveBackup(fileBaseName: String, content: BackupContent, prefs: PreferenceManager): BackupFailureReason? {
        if (prefs.driveBackupAccountEmailFlow.first() == null) return BackupFailureReason.NO_DESTINATION_CONFIGURED
        val authResult = DriveBackupClient.authorize(context) ?: return BackupFailureReason.DRIVE_AUTH_FAILED
        if (authResult.hasResolution()) {
            // Access was revoked outside the app (e.g. the user's Google Account permissions page);
            // a headless worker has no Activity to show the consent screen again.
            prefs.setDriveBackupNeedsReauth(true)
            return BackupFailureReason.DRIVE_AUTH_FAILED
        }
        prefs.setDriveBackupNeedsReauth(false)
        val accessToken = authResult.accessToken ?: return BackupFailureReason.DRIVE_AUTH_FAILED

        val existingFolderId = prefs.driveBackupFolderIdFlow.first()
        val folderId = DriveBackupClient.ensureBackupFolder(accessToken, existingFolderId) ?: return BackupFailureReason.DRIVE_UPLOAD_FAILED
        if (folderId != existingFolderId) prefs.setDriveBackupFolderId(folderId)

        val fileName = "$fileBaseName.${content.fileExtension}"
        if (!DriveBackupClient.uploadBackup(accessToken, folderId, fileName, content.mimeType, content.bytes)) return BackupFailureReason.DRIVE_UPLOAD_FAILED

        val retention = prefs.backupRetentionCountFlow.first()
        if (retention != BackupRetention.UNLIMITED) {
            // Already createdTime-descending (newest first) — drop keeps the first N, deletes the rest.
            DriveBackupClient.listBackupFiles(accessToken, folderId)
                .drop(retention)
                .forEach { DriveBackupClient.deleteFile(accessToken, it.id) }
        }
        return null
    }
}
