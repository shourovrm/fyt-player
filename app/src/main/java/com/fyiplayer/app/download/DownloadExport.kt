package com.fyiplayer.app.download

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import java.io.File

/** A file already in the user's download folder: its document and its size in bytes. */
data class TreeFile(val documentUri: Uri, val size: Long)

/**
 * The files directly inside the user-picked SAF folder, by display name. One provider query for
 * the whole folder, so the copy sweep never asks per file. Throws when the folder can't be read
 * (grant revoked, folder deleted): the caller reports that instead of copying blind.
 */
fun listTreeFiles(context: Context, treeUri: Uri): Map<String, TreeFile> {
    val folderId = DocumentsContract.getTreeDocumentId(treeUri)
    val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, folderId)
    val columns = arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_SIZE,
    )
    val cursor = context.contentResolver.query(children, columns, null, null, null)
        ?: error("folder query returned nothing")
    val files = mutableMapOf<String, TreeFile>()
    cursor.use {
        while (it.moveToNext()) {
            val documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, it.getString(0))
            files[it.getString(1)] = TreeFile(documentUri, it.getLong(2))
        }
    }
    return files
}

/**
 * Copies a finished download into the user-picked SAF folder. The file in the app's own folder
 * stays the source of truth: the in-app Downloads screen plays that one. [onProgress] gets the
 * copied fraction. Throws on any failure so the caller can show it; a half-written copy is
 * deleted, never left looking like a finished file.
 */
fun exportToTree(context: Context, file: File, treeUri: Uri, onProgress: (Float) -> Unit) {
    val folderUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, DocumentsContract.getTreeDocumentId(treeUri))
    val resolver = context.contentResolver
    val target = DocumentsContract.createDocument(resolver, folderUri, mimeFor(file.name), file.name)
        ?: error("folder refused the new file")
    try {
        val total = file.length().coerceAtLeast(1L)
        val sink = resolver.openOutputStream(target) ?: error("folder refused to open the new file")
        sink.use { out ->
            file.inputStream().use { input ->
                val buffer = ByteArray(COPY_BUFFER_BYTES)
                var copied = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    out.write(buffer, 0, read)
                    copied += read
                    onProgress(copied.toFloat() / total)
                }
            }
        }
    } catch (e: Exception) {
        DocumentsContract.deleteDocument(resolver, target)
        throw e
    }
}

private const val COPY_BUFFER_BYTES = 1 shl 20

private fun mimeFor(name: String): String = when (name.substringAfterLast('.', "").lowercase()) {
    "mp4" -> "video/mp4"
    "webm" -> "video/webm"
    "m4a", "mp3", "opus", "ogg", "wav" -> "audio/*"
    else -> "application/octet-stream"
}
