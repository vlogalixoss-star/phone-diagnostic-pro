package com.example.data.scanner

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import com.example.data.model.AuthorizedFolder
import com.example.data.model.ManagedFileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

class SafStorageHelper(private val context: Context) {

    fun takePersistablePermission(uri: Uri): Boolean {
        return try {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.takePersistableUriPermission(uri, flags)
            true
        } catch (_: SecurityException) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
                true
            } catch (_: Exception) {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun releasePersistablePermission(uri: Uri) {
        runCatching {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            context.contentResolver.releasePersistableUriPermission(uri, flags)
        }
    }

    fun resolveFolderMetadata(treeUriString: String): AuthorizedFolder? {
        return try {
            val uri = Uri.parse(treeUriString)
            val docId = DocumentsContract.getTreeDocumentId(uri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(uri, docId)
            var name = uri.lastPathSegment ?: "Folder"
            context.contentResolver.query(
                docUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    if (idx >= 0) {
                        cursor.getString(idx)?.let { name = it }
                    }
                }
            }
            AuthorizedFolder(uriString = treeUriString, displayName = name)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun listLocalAppWorkspace(): List<ManagedFileItem> = withContext(Dispatchers.IO) {
        // Expose only app-specific external files to the file manager. Never expose
        // internal filesDir here: it contains Room, DataStore and other persistent app state.
        val roots = listOfNotNull(context.getExternalFilesDir(null)).distinct()

        val result = mutableListOf<ManagedFileItem>()
        roots.forEach { dir ->
            dir.listFiles()?.forEach { file ->
                result.add(file.toManagedItem())
            }
        }
        result
    }

    suspend fun listLocalDirectory(dirPath: String): List<ManagedFileItem> = withContext(Dispatchers.IO) {
        val dir = File(dirPath)
        if (!dir.exists() || !dir.isDirectory) return@withContext emptyList()
        dir.listFiles()?.map { it.toManagedItem() } ?: emptyList()
    }

    suspend fun listSafChildren(treeUriString: String, parentDocumentId: String? = null): List<ManagedFileItem> =
        withContext(Dispatchers.IO) {
            val items = mutableListOf<ManagedFileItem>()
            try {
                val treeUri = Uri.parse(treeUriString)
                val docId = parentDocumentId ?: DocumentsContract.getTreeDocumentId(treeUri)
                val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
                val projection = arrayOf(
                    DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_MIME_TYPE,
                    DocumentsContract.Document.COLUMN_SIZE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED
                )

                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    // Some document providers omit optional columns. Do not fail the entire scan
                    // just because SIZE or LAST_MODIFIED is unavailable.
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                    if (idIdx >= 0) while (cursor.moveToNext()) {
                        val childDocId = cursor.getString(idIdx) ?: continue
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx) else null
                        val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) else null
                        val size = if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            cursor.getLong(sizeIdx).coerceAtLeast(0L)
                        } else 0L
                        val mod = if (modIdx >= 0 && !cursor.isNull(modIdx)) {
                            cursor.getLong(modIdx).coerceAtLeast(0L)
                        } else 0L
                        val safeName = name?.takeIf { it.isNotBlank() } ?: "Unnamed file"
                        val safeMime = mime?.takeIf { it.isNotBlank() }
                            ?: guessMimeFromName(safeName)
                        val isDir = safeMime == DocumentsContract.Document.MIME_TYPE_DIR
                        val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childDocId)

                        items.add(
                            ManagedFileItem(
                                id = childDocId,
                                name = safeName,
                                uriString = childUri.toString(),
                                filePath = null,
                                isDirectory = isDir,
                                sizeBytes = size,
                                lastModified = mod,
                                mimeType = safeMime,
                                isLocalAppFile = false
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                // Keep any items already read; providers differ in the metadata they expose.
            }
            items
        }

    suspend fun walkSafTreeFiles(
        treeUriString: String,
        maxItems: Int = 3000,
        maxDirectories: Int = 1500
    ): List<ManagedFileItem> = withContext(Dispatchers.IO) {
        val collected = mutableListOf<ManagedFileItem>()
        try {
            val treeUri = Uri.parse(treeUriString)
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val queue = ArrayDeque<String>()
            val visitedDirectories = HashSet<String>()
            queue.add(rootDocId)

            while (queue.isNotEmpty() &&
                collected.size < maxItems &&
                visitedDirectories.size < maxDirectories
            ) {
                val currentDocId = queue.removeFirst()
                if (!visitedDirectories.add(currentDocId)) continue

                val children = listSafChildren(treeUriString, currentDocId)
                for (child in children) {
                    if (child.isDirectory) {
                        if (visitedDirectories.size + queue.size < maxDirectories) {
                            queue.add(child.id)
                        }
                    } else {
                        collected.add(child)
                        if (collected.size >= maxItems) break
                    }
                }
            }
        } catch (_: Exception) {
            // Return whatever was safely read before a provider error.
        }
        collected.distinctBy { it.uriString }
    }

    suspend fun walkLocalAppFiles(
        maxItems: Int = 5000,
        maxDirectories: Int = 1000
    ): List<ManagedFileItem> = withContext(Dispatchers.IO) {
        val collected = mutableListOf<ManagedFileItem>()
        val cacheRoots = listOfNotNull(
            context.cacheDir,
            context.codeCacheDir,
            context.externalCacheDir
        ).distinct()

        val queue = ArrayDeque<File>()
        val visitedDirectories = HashSet<String>()
        cacheRoots.forEach { queue.add(it) }

        while (queue.isNotEmpty() &&
            collected.size < maxItems &&
            visitedDirectories.size < maxDirectories
        ) {
            val current = queue.removeFirst()
            if (!current.exists() || !visitedDirectories.add(current.absolutePath)) continue
            val children = current.listFiles() ?: continue
            for (file in children) {
                if (file.isDirectory) {
                    if (visitedDirectories.size + queue.size < maxDirectories) queue.add(file)
                } else {
                    collected.add(file.toManagedItem())
                    if (collected.size >= maxItems) break
                }
            }
        }
        collected
    }

    suspend fun getSingleDocumentMetadata(uri: Uri): ManagedFileItem? = withContext(Dispatchers.IO) {
        try {
            var name = uri.lastPathSegment ?: "file"
            var size = 0L
            var mod = 0L
            val mime = context.contentResolver.getType(uri) ?: guessMimeFromName(name)
            context.contentResolver.query(
                uri,
                arrayOf(
                    DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                    DocumentsContract.Document.COLUMN_SIZE,
                    DocumentsContract.Document.COLUMN_LAST_MODIFIED
                ),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val sIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val mIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    if (nIdx >= 0) cursor.getString(nIdx)?.let { name = it }
                    if (sIdx >= 0 && !cursor.isNull(sIdx)) size = cursor.getLong(sIdx)
                    if (mIdx >= 0 && !cursor.isNull(mIdx)) mod = cursor.getLong(mIdx)
                }
            }
            ManagedFileItem(
                id = uri.toString(),
                name = name,
                uriString = uri.toString(),
                filePath = null,
                isDirectory = false,
                sizeBytes = size,
                lastModified = mod,
                mimeType = mime,
                isLocalAppFile = false
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun deleteItem(uriString: String, filePath: String?, isLocalAppFile: Boolean): Boolean =
        withContext(Dispatchers.IO) {
            try {
                if (isLocalAppFile && !filePath.isNullOrBlank()) {
                    val file = File(filePath)
                    if (file.exists()) file.deleteRecursively() else false
                } else {
                    val uri = Uri.parse(uriString)
                    val deletedByDocumentApi = runCatching {
                        DocumentsContract.deleteDocument(context.contentResolver, uri)
                    }.getOrDefault(false)
                    deletedByDocumentApi || runCatching {
                        context.contentResolver.delete(uri, null, null) > 0
                    }.getOrDefault(false)
                }
            } catch (_: Exception) {
                false
            }
        }

    fun openFile(uriString: String, filePath: String?, mimeType: String, isLocalAppFile: Boolean): Boolean {
        return try {
            val targetUri = if (isLocalAppFile && !filePath.isNullOrBlank()) {
                val file = File(filePath)
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            } else {
                Uri.parse(uriString)
            }
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(targetUri, mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun computeSha256(uriString: String, filePath: String?, isLocalAppFile: Boolean): String? =
        withContext(Dispatchers.IO) {
            try {
                openInputStream(uriString, filePath, isLocalAppFile)?.use { input ->
                    val digest = MessageDigest.getInstance("SHA-256")
                    val buffer = ByteArray(16 * 1024)
                    var read: Int
                    while (input.read(buffer).also { read = it } != -1) {
                        digest.update(buffer, 0, read)
                    }
                    digest.digest().joinToString("") { "%02x".format(it) }
                }
            } catch (_: Exception) {
                null
            }
        }

    suspend fun readHeaderBytes(uriString: String, filePath: String?, isLocalAppFile: Boolean, count: Int = 8): ByteArray? =
        withContext(Dispatchers.IO) {
            try {
                openInputStream(uriString, filePath, isLocalAppFile)?.use { input ->
                    val buffer = ByteArray(count)
                    val read = input.read(buffer)
                    if (read > 0) buffer.copyOf(read) else null
                }
            } catch (_: Exception) {
                null
            }
        }

    fun openInputStream(uriString: String, filePath: String?, isLocalAppFile: Boolean): InputStream? {
        return try {
            if (isLocalAppFile && !filePath.isNullOrBlank()) {
                File(filePath).inputStream()
            } else {
                val resolver: ContentResolver = context.contentResolver
                resolver.openInputStream(Uri.parse(uriString))
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun File.toManagedItem(): ManagedFileItem {
        return ManagedFileItem(
            id = absolutePath,
            name = name,
            uriString = Uri.fromFile(this).toString(),
            filePath = absolutePath,
            isDirectory = isDirectory,
            sizeBytes = if (isDirectory) 0L else length(),
            lastModified = lastModified(),
            mimeType = if (isDirectory) DocumentsContract.Document.MIME_TYPE_DIR else guessMimeFromName(name),
            isLocalAppFile = true
        )
    }

    fun guessMimeFromName(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        if (ext.isBlank()) return "application/octet-stream"
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: when (ext) {
            "apk" -> "application/vnd.android.package-archive"
            "log", "tmp", "temp", "bak" -> "text/plain"
            else -> "application/octet-stream"
        }
    }
}
