package com.audiopuro.app.data.scanner

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import com.audiopuro.app.data.db.TrackEntity

class SafFolderScanner(private val resolver: ContentResolver) {

    fun folderTitle(treeUri: Uri): String {
        val docId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull()
            ?: return "Carpeta"
        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
        resolver.query(docUri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0)?.takeIf { it.isNotBlank() }?.let { return it } }
        return docId.substringAfterLast(':').ifBlank { "Carpeta SAF" }
    }

    fun scan(treeUri: Uri): List<TrackEntity> {
        val rootId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: return emptyList()
        val found = mutableListOf<TrackEntity>()
        val queue = ArrayDeque<String>().apply { add(rootId) }
        val cols = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )

        while (queue.isNotEmpty()) {
            val currentId = queue.removeFirst()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, currentId)
            runCatching {
                resolver.query(childrenUri, cols, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)

                    while (cursor.moveToNext()) {
                        val docId = cursor.getString(idIdx) ?: continue
                        val name = cursor.getString(nameIdx) ?: continue
                        val mime = cursor.getString(mimeIdx) ?: ""

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            queue.addLast(docId)
                            continue
                        }

                        val codec = FormatGuard.acceptByNameAndMime(name, mime) ?: continue
                        val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        val info = LosslessHeaderParser.parse(resolver, fileUri, name, codec) ?: continue

                        found += TrackEntity(
                            uri = fileUri.toString(),
                            folderUri = treeUri.toString(),
                            fileName = name,
                            title = info.title,
                            artist = info.artist,
                            album = info.album,
                            format = codec.tag,
                            mimeType = mime,
                            sampleRateHz = info.sampleRateHz,
                            bitDepth = info.bitDepth,
                            channels = info.channels,
                            durationMs = info.durationMs
                        )
                    }
                }
            }
        }
        return found
    }
}
