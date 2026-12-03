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

    /** Gets (or creates) the subfolder named after [deckName] inside the user-granted folder
     * [folderUriString] points at. Every deck's media lives in its own subfolder so files from
     * different decks never collide by name and a deck's media is easy to find, back up, or
     * delete as a unit. */
    private fun getOrCreateDeckFolder(context: Context, folderUriString: String, deckName: String?): DocumentFile? {
        val root = DocumentFile.fromTreeUri(context, Uri.parse(folderUriString)) ?: return null
        val name = sanitizeFolderName(deckName)
        return root.findFile(name)?.takeIf { it.isDirectory } ?: root.createDirectory(name)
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
     * Copies [sourceUri]'s bytes into [fileName] inside [deckName]'s subfolder of the
     * user-granted shared folder [folderUriString] points at, and returns the new file's
     * `content://` Uri as a string — or null if no folder is granted, the copy failed, or
     * [resolution] is [ConflictResolution.SKIP]. [resolution] only matters when [fileName]
     * already exists there: [ConflictResolution.OVERWRITE] replaces it, [ConflictResolution.RENAME]
     * picks a free "name (2).ext"-style alternative, [ConflictResolution.SKIP] does nothing and
     * returns null, and null (the default) assumes the caller already confirmed there's no
     * conflict (via [findExistingFile]) and just writes [fileName] as given.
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
        val mimeType = context.contentResolver.getType(sourceUri) ?: "application/octet-stream"

        val existing = deckFolder.findFile(fileName)
        val targetName = when {
            existing == null -> fileName
            resolution == ConflictResolution.SKIP -> return null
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
            // Media normally lives one level down, inside each deck's own subfolder — but also
            // check the root itself for anything left over from before per-deck subfolders existed.
            val candidateFiles = root.listFiles().flatMap { entry ->
                if (entry.isDirectory) entry.listFiles().filter { it.isFile }.toList()
                else listOf(entry).filter { it.isFile }
            }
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
