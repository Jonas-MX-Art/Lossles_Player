package com.audiopuro.app.data

import android.content.Context
import android.net.Uri
import com.audiopuro.app.data.db.FolderEntity
import com.audiopuro.app.data.db.LibraryDao
import com.audiopuro.app.data.scanner.SafFolderScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class LibraryRepo(context: Context, private val dao: LibraryDao) {
    private val scanner = SafFolderScanner(context.contentResolver)

    val folders = dao.observeFolders()
    val tracks = dao.observeTracks()

    suspend fun addAndScan(treeUri: Uri): Int = withContext(Dispatchers.IO) {
        val folder = FolderEntity(
            treeUri = treeUri.toString(),
            displayName = scanner.folderTitle(treeUri),
            addedAtMs = System.currentTimeMillis()
        )
        val tracks = scanner.scan(treeUri)
        dao.replaceFolderContents(folder, tracks)
        tracks.size
    }

    suspend fun rescanAll(): Int = withContext(Dispatchers.IO) {
        var total = 0
        for (folder in dao.getFoldersOnce()) {
            val tracks = scanner.scan(Uri.parse(folder.treeUri))
            total += tracks.size
            dao.replaceFolderContents(folder, tracks)
        }
        total
    }

    suspend fun removeFolder(treeUri: String) = withContext(Dispatchers.IO) {
        dao.deleteFolder(treeUri)
    }
}
