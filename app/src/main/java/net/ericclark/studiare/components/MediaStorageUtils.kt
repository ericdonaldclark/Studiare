package net.ericclark.studiare.components

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.util.UUID

object MediaStorageUtils {
    /** How to proceed when the destination filename [copyMediaToStorage] is about to write
     * already exists in that deck's subfolder. */
    enum class ConflictResolution { SKIP, OVERWRITE, RENAME }

    /** A short, human-readable label for [content] — the shared-folder `content://` Uri's own
     * display name (what [copyMediaToStorage] returns). */
    fun displayName(context: Context, content: String): String =
        runCatching { DocumentFile.fromSingleUri(context, Uri.parse(content))?.name }.getOrNull() ?: content

    /** True if [content] is a `content://` Uri this class itself wrote, inside the user-granted
     * shared media folder — as opposed to some other unrelated string a note field might hold. */
    fun isManagedMediaContent(content: String): Boolean = content.startsWith("content://")

    /** True if [treeUriString] is non-null and this app still holds a persisted, writable grant
     * for it — a grant survives app restarts, but the user can revoke it at any time from
     * Android's own permission settings, so every write needs this checked first. */
    fun hasPersistedFolderAccess(context: Context, treeUriString: String?): Boolean {
        if (treeUriString == null) return false
        val treeUri = runCatching { Uri.parse(treeUriString) }.getOrNull() ?: return false
        return context.contentResolver.persistedUriPermissions.any { it.uri == treeUri && it.isWritePermission }
    }

    /** Strips characters that aren't safe in a filesystem folder name and falls back to a generic
     * name if nothing usable is left (an unnamed deck, or one named only in stripped characters). */
    private fun sanitizeFolderName(deckName: String?): String {
        val cleaned = deckName?.replace(Regex("[\\\\/:*?\"<>|]"), "_")?.trim()
        return cleaned?.takeIf { it.isNotBlank() } ?: "Untitled Deck"
    }

    /** The name of the namespacing folder every deck folder lives inside, so a user who grants a
     * generic shared folder (Documents, a device's root, …) doesn't end up with deck folders
     * scattered alongside whatever else lives there. */
    private const val NAMESPACE_FOLDER_NAME = "Studiare"

    /** Gets (or creates) the "Studiare" folder inside the user-granted folder [folderUriString]
     * points at — unless the granted folder already *is* one named "Studiare", in which case it's
     * used directly rather than nesting a second one inside it. */
    private fun getOrCreateNamespaceFolder(context: Context, folderUriString: String): DocumentFile? {
        val root = DocumentFile.fromTreeUri(context, Uri.parse(folderUriString)) ?: return null
        if (root.name == NAMESPACE_FOLDER_NAME) return root
        return root.findFile(NAMESPACE_FOLDER_NAME)?.takeIf { it.isDirectory } ?: root.createDirectory(NAMESPACE_FOLDER_NAME)
    }

    /** Gets (or creates) the subfolder named after [deckName] inside the "Studiare" folder under
     * the user-granted folder [folderUriString] points at. Every deck's media lives in its own
     * subfolder so files from different decks never collide by name and a deck's media is easy to
     * find, back up, or delete as a unit. */
    private fun getOrCreateDeckFolder(context: Context, folderUriString: String, deckName: String?): DocumentFile? {
        val namespaceFolder = getOrCreateNamespaceFolder(context, folderUriString) ?: return null
        val name = sanitizeFolderName(deckName)
        return namespaceFolder.findFile(name)?.takeIf { it.isDirectory } ?: namespaceFolder.createDirectory(name)
    }

    /** A human-readable filename for [sourceUri] — its content provider's own display name if it
     * has one, else a generic name built from [prefix] and the mime type's extension. Collision
     * checks ([findExistingFile]) only make sense against a real name, so this is used instead of
     * a random one whenever the source can supply it. */
    fun displayFileName(context: Context, sourceUri: Uri, prefix: String): String {
        val fromProvider = runCatching {
            context.contentResolver.query(sourceUri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (cursor.moveToFirst() && nameIndex != -1) cursor.getString(nameIndex) else null
            }
        }.getOrNull()
        if (!fromProvider.isNullOrBlank()) return fromProvider
        val mimeType = context.contentResolver.getType(sourceUri) ?: "application/octet-stream"
        val extension = mimeType.split("/").lastOrNull() ?: "bin"
        return "${prefix}_${UUID.randomUUID()}.$extension"
    }

    /** Non-null (the existing file) if [deckName]'s subfolder already has a file named [fileName]
     * — the caller must resolve this (skip/overwrite/rename) before calling [copyMediaToStorage],
     * typically by asking the user. */
    fun findExistingFile(context: Context, folderUriString: String?, deckName: String?, fileName: String): DocumentFile? {
        if (folderUriString == null || !hasPersistedFolderAccess(context, folderUriString)) return null
        val deckFolder = getOrCreateDeckFolder(context, folderUriString, deckName) ?: return null
        return deckFolder.findFile(fileName)
    }

    /** The first "name (2).ext", "name (3).ext", … variant of [fileName] that doesn't already
     * exist in [folder]. */
    private fun uniqueFileName(folder: DocumentFile, fileName: String): String {
        val dot = fileName.lastIndexOf('.')
        val base = if (dot > 0) fileName.substring(0, dot) else fileName
        val ext = if (dot > 0) fileName.substring(dot) else ""
        var candidate = fileName
        var n = 2
        while (folder.findFile(candidate) != null) {
            candidate = "$base ($n)$ext"
            n++
        }
        return candidate
    }

    /**
     * Infers a MIME type from [fileName]'s extension (case-insensitive) for cases like `file://`
     * staging URIs where [android.content.ContentResolver.getType] returns `null`.
     */
    internal fun mimeTypeForExtension(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext.isEmpty()) return "application/octet-stream"
        return when (ext) {
            "mp3" -> "audio/mpeg"
            "m4a", "aac" -> "audio/mp4"
            "ogg", "oga" -> "audio/ogg"
            "opus" -> "audio/opus"
            "wav" -> "audio/wav"
            "flac" -> "audio/flac"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "svg" -> "image/svg+xml"
            "mp4", "m4v" -> "video/mp4"
            "webm" -> "video/webm"
            "mkv" -> "video/x-matroska"
            else -> runCatching {
                android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)
            }.getOrNull() ?: "application/octet-stream"
        }
    }

    private fun resolveMimeType(context: Context, sourceUri: Uri, fileName: String): String {
        val fromResolver = context.contentResolver.getType(sourceUri)
            ?.takeIf { it.isNotBlank() && it != "application/octet-stream" }
        return fromResolver ?: mimeTypeForExtension(fileName)
    }

    /**
     * Copies [sourceUri]'s bytes into [fileName] inside [deckName]'s subfolder of the
     * user-granted shared folder [folderUriString] points at, and returns the resulting file's
     * `content://` Uri as a string — or null if no folder is granted or the copy failed.
     * [resolution] only matters when [fileName] already exists there:
     * - [ConflictResolution.SKIP] keeps the existing file untouched and returns its `content://`
     *   Uri so imports still link to the existing file instead of leaving broken archive paths.
     * - [ConflictResolution.OVERWRITE] replaces the existing file.
     * - [ConflictResolution.RENAME] picks a free "name (2).ext"-style alternative.
     * - `null` (the default) assumes the caller already confirmed there's no conflict (via
     *   [findExistingFile]) and just writes [fileName] as given.
     */
    fun copyMediaToStorage(
        context: Context,
        sourceUri: Uri,
        fileName: String,
        deckName: String?,
        folderUriString: String?,
        resolution: ConflictResolution? = null
    ): String? {
        if (folderUriString == null || !hasPersistedFolderAccess(context, folderUriString)) return null
        val deckFolder = getOrCreateDeckFolder(context, folderUriString, deckName) ?: return null
        val mimeType = resolveMimeType(context, sourceUri, fileName)

        val existing = deckFolder.findFile(fileName)
        val targetName = when {
            existing == null -> fileName
            resolution == ConflictResolution.SKIP -> return existing.uri.toString()
            resolution == ConflictResolution.OVERWRITE -> { existing.delete(); fileName }
            resolution == ConflictResolution.RENAME -> uniqueFileName(deckFolder, fileName)
            else -> fileName
        }

        return try {
            val destDoc = deckFolder.createFile(mimeType, targetName) ?: return null
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                context.contentResolver.openOutputStream(destDoc.uri)?.use { output -> input.copyTo(output) }
            }
            destDoc.uri.toString()
        } catch (e: Exception) {
            AppLogger.e("MediaStorageUtils", "Failed to copy media", e)
            null
        }
    }

    /** The outcome of [copyAllMediaToNewFolder]. [Success.movedUris] is the old-`content://` ->
     * new-`content://` map the caller must rewrite into its own `Card`/`Deck` copies before
     * persisting them — nothing in the old folder is touched here; that's deliberately left to
     * the caller, strictly after the rewritten rows are durably saved. */
    sealed class MediaFolderCopyResult {
        data class Success(val movedUris: Map<String, String>) : MediaFolderCopyResult()
        object NothingToCopy : MediaFolderCopyResult()
        data class Failed(val reason: String) : MediaFolderCopyResult()
    }

    /**
     * Copies every distinct media file referenced by [cards]/[decks] from [oldFolderUri] into
     * [newFolderUri] (namespaced under "Studiare" there the same way [copyMediaToStorage] always
     * does), for moving the whole media collection to a new SAF location. [oldFolderUri] must
     * still be a persisted, granted folder — the source bytes are read straight from its existing
     * `content://` Uris, not re-picked.
     *
     * Stops and reports [MediaFolderCopyResult.Failed] on the first file that fails to copy,
     * rather than leaving some cards pointing at the new folder and others still at the old one —
     * a half-migrated collection is worse than one that didn't move at all. On failure, every file
     * already copied into [newFolderUri] during this call is deleted again so a retry doesn't see
     * stale partial output.
     */
    fun copyAllMediaToNewFolder(
        context: Context,
        oldFolderUri: String,
        newFolderUri: String,
        decks: List<net.ericclark.studiare.data.Deck>,
        cards: List<net.ericclark.studiare.data.Card>,
        onProgress: (copied: Int, total: Int) -> Unit = { _, _ -> }
    ): MediaFolderCopyResult {
        if (!hasPersistedFolderAccess(context, oldFolderUri)) {
            return MediaFolderCopyResult.Failed("Original media folder is no longer accessible")
        }

        val decksById = decks.associateBy { it.id }
        // Map each distinct old content:// value to the deck name whose subfolder it should land
        // in at the new location — the same name that decided its subfolder originally.
        val deckNameByContent = mutableMapOf<String, String?>()
        cards.forEach { card ->
            val deckName = decksById[card.ownerDeckId]?.name
            (card.frontNotes + card.backNotes).forEach { note ->
                if (isManagedMediaContent(note.content)) deckNameByContent.putIfAbsent(note.content, deckName)
            }
        }
        decks.forEach { deck ->
            (deck.frontNoteTemplates + deck.backNoteTemplates).forEach { note ->
                if (isManagedMediaContent(note.content)) deckNameByContent.putIfAbsent(note.content, deck.name)
            }
        }

        if (deckNameByContent.isEmpty()) return MediaFolderCopyResult.NothingToCopy

        val movedUris = mutableMapOf<String, String>()
        var copied = 0
        val total = deckNameByContent.size
        for ((oldContent, deckName) in deckNameByContent) {
            val fileName = displayName(context, oldContent)
            val newContent = copyMediaToStorage(context, Uri.parse(oldContent), fileName, deckName, newFolderUri, ConflictResolution.RENAME)
            if (newContent == null) {
                // Roll back everything this call already copied so a retry starts clean.
                movedUris.values.forEach { runCatching { DocumentFile.fromSingleUri(context, Uri.parse(it))?.delete() } }
                return MediaFolderCopyResult.Failed("Failed to copy \"$fileName\" to the new folder")
            }
            movedUris[oldContent] = newContent
            copied++
            onProgress(copied, total)
        }

        return MediaFolderCopyResult.Success(movedUris)
    }

    /** Best-effort deletion of every key in [oldContentUris] from the old folder, once the caller
     * has confirmed the corresponding new files are already saved and referenced. Failures are
     * logged, not thrown — a leftover old file is wasted space, not broken data. */
    fun deleteMigratedFiles(context: Context, oldContentUris: Collection<String>) {
        oldContentUris.forEach { uriString ->
            try {
                DocumentFile.fromSingleUri(context, Uri.parse(uriString))?.delete()
            } catch (e: Exception) {
                AppLogger.e("MediaStorageUtils", "Failed to delete migrated-away file: $uriString", e)
            }
        }
    }

    fun cleanOrphanedMedia(context: Context, cards: List<net.ericclark.studiare.data.Card>, decks: List<net.ericclark.studiare.data.Deck>, folderUriString: String?) {
        if (!hasPersistedFolderAccess(context, folderUriString)) return
        try {
            // Collect every media Uri currently referenced by a card or a deck's note templates.
            val validPaths = mutableSetOf<String>()

            cards.forEach { card ->
                card.frontNotes.forEach { if (isManagedMediaContent(it.content)) validPaths.add(it.content) }
                card.backNotes.forEach { if (isManagedMediaContent(it.content)) validPaths.add(it.content) }
            }

            decks.forEach { deck ->
                deck.frontNoteTemplates.forEach { if (isManagedMediaContent(it.content)) validPaths.add(it.content) }
                deck.backNoteTemplates.forEach { if (isManagedMediaContent(it.content)) validPaths.add(it.content) }
            }

            val root = DocumentFile.fromTreeUri(context, Uri.parse(folderUriString)) ?: return
            // Current media lives two levels down: <granted root>/Studiare/<deck>/<file>. Don't
            // create the "Studiare" folder just to look inside it — if it's missing there's
            // nothing there yet to clean.
            val namespaceFolder = if (root.name == NAMESPACE_FOLDER_NAME) root else root.findFile(NAMESPACE_FOLDER_NAME)?.takeIf { it.isDirectory }
            val candidateFiles = (namespaceFolder?.listFiles()?.flatMap { entry ->
                if (entry.isDirectory) entry.listFiles().filter { it.isFile }.toList()
                else listOf(entry).filter { it.isFile }
            } ?: emptyList()) +
                // Also check stray files directly in the granted root, left over from before
                // per-deck subfolders (and before this namespacing layer) existed.
                root.listFiles().filter { it.isFile }
            candidateFiles.forEach { doc ->
                val uriString = doc.uri.toString()
                if (!validPaths.contains(uriString)) {
                    AppLogger.d("MediaStorageUtils", "Deleting orphaned media file: ${doc.name}")
                    doc.delete()
                }
            }
        } catch (e: Exception) {
            AppLogger.e("MediaStorageUtils", "Failed to clean orphaned media", e)
        }
    }
}
