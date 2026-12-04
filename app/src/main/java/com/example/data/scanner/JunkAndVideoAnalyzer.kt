package com.example.data.scanner

import com.example.data.model.CategoryStorage
import com.example.data.model.CleanableFile
import com.example.data.model.JunkCategory
import com.example.data.model.ManagedFileItem
import com.example.data.model.StorageCategoryType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class JunkAndVideoAnalyzer(private val safHelper: SafStorageHelper) {

    companion object {
        private const val LARGE_FILE_THRESHOLD = 10L * 1024L * 1024L // 10 MB
        private const val LARGE_VIDEO_THRESHOLD = 25L * 1024L * 1024L // 25 MB
        private const val OLD_FILE_AGE_MS = 30L * 24L * 60L * 60L * 1000L // 30 days
        private const val MAX_HASH_SIZE_BYTES = 50L * 1024L * 1024L // 50 MB cap for responsive duplicate hashing

        private val TEMP_EXTENSIONS = setOf(
            "tmp", "temp", "log", "bak", "old", "crdownload", "part", "download", "chk", "cache"
        )
        private val VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "avi", "mov", "webm", "3gp", "flv", "wmv", "m4v", "ts"
        )
        private val VIDEO_TEMP_EXTENSIONS = setOf("exo", "vob.tmp", "mp4.part", "m4s", "tmp", "part")
        private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif", "heic", "bmp")
        private val AUDIO_EXTENSIONS = setOf("mp3", "wav", "ogg", "m4a", "flac", "aac", "opus")
        private val DOC_EXTENSIONS = setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "md")
        private val APK_ARCHIVE_EXTENSIONS = setOf("apk", "xapk", "apks", "zip", "rar", "7z", "tar", "gz")
    }

    suspend fun scanJunkFiles(authorizedTreeUris: Set<String>): List<CleanableFile> =
        withContext(Dispatchers.IO) {
            val findings = mutableListOf<CleanableFile>()
            val now = System.currentTimeMillis()

            // 1. App's own cache files (always safe & accessible)
            val appCacheFiles = safHelper.walkLocalAppFiles()
            appCacheFiles.forEach { item ->
                if (!item.isDirectory && item.sizeBytes > 0L) {
                    findings.add(
                        CleanableFile(
                            id = "cache:${item.id}",
                            name = item.name,
                            uriString = item.uriString,
                            filePath = item.filePath,
                            sizeBytes = item.sizeBytes,
                            lastModified = item.lastModified,
                            category = JunkCategory.APP_CACHE,
                            mimeType = item.mimeType,
                            isLocalAppFile = true,
                            isSelected = true
                        )
                    )
                }
            }

            // 2. User-authorized SAF folders
            val safFiles = mutableListOf<ManagedFileItem>()
            authorizedTreeUris.forEach { treeUri ->
                safFiles.addAll(safHelper.walkSafTreeFiles(treeUri))
            }

            // 2a. Temp & residual files + 2b. Large/Old files
            for (item in safFiles) {
                val lower = item.name.lowercase()
                val ext = lower.substringAfterLast('.', "")
                val isTemp = ext in TEMP_EXTENSIONS ||
                    lower.startsWith(".thumbdata") ||
                    lower.endsWith("~") ||
                    lower.startsWith("~$") ||
                    item.sizeBytes == 0L

                if (isTemp) {
                    findings.add(
                        CleanableFile(
                            id = "temp:${item.id}",
                            name = item.name,
                            uriString = item.uriString,
                            filePath = item.filePath,
                            sizeBytes = item.sizeBytes,
                            lastModified = item.lastModified,
                            category = JunkCategory.TEMP_RESIDUAL,
                            mimeType = item.mimeType,
                            isLocalAppFile = false,
                            isSelected = false
                        )
                    )
                } else {
                    val isOld = item.lastModified > 0L && (now - item.lastModified) >= OLD_FILE_AGE_MS
                    if (item.sizeBytes >= LARGE_FILE_THRESHOLD || isOld) {
                        findings.add(
                            CleanableFile(
                                id = "large:${item.id}",
                                name = item.name,
                                uriString = item.uriString,
                                filePath = item.filePath,
                                sizeBytes = item.sizeBytes,
                                lastModified = item.lastModified,
                                category = JunkCategory.LARGE_OLD,
                                mimeType = item.mimeType,
                                isLocalAppFile = false,
                                isSelected = false
                            )
                        )
                    }
                }
            }

            // 2c. Exact duplicate detection (group by size first, then SHA-256)
            val candidateGroups = safFiles
                .filter { !it.isDirectory && it.sizeBytes in 1024L..MAX_HASH_SIZE_BYTES }
                .groupBy { it.sizeBytes }
                .filter { it.value.size > 1 }

            candidateGroups.values.forEach { sameSizeFiles ->
                val byHash = mutableMapOf<String, MutableList<ManagedFileItem>>()
                sameSizeFiles.forEach { file ->
                    val hash = safHelper.computeSha256(file.uriString, file.filePath, file.isLocalAppFile)
                    if (hash != null) {
                        byHash.getOrPut(hash) { mutableListOf() }.add(file)
                    }
                }
                byHash.filter { it.value.size > 1 }.forEach { (hash, dupes) ->
                    // Keep the oldest/first copy unselected, list extra copies for user review
                    dupes.drop(1).forEach { dupe ->
                        findings.add(
                            CleanableFile(
                                id = "dupe:${dupe.id}",
                                name = dupe.name,
                                uriString = dupe.uriString,
                                filePath = dupe.filePath,
                                sizeBytes = dupe.sizeBytes,
                                lastModified = dupe.lastModified,
                                category = JunkCategory.DUPLICATE,
                                mimeType = dupe.mimeType,
                                isLocalAppFile = false,
                                isSelected = false,
                                duplicateGroupHash = hash.take(12)
                            )
                        )
                    }
                }
            }

            findings.sortedByDescending { it.sizeBytes }
        }

    suspend fun scanVideoFiles(
        authorizedTreeUris: Set<String>,
        pickedExtraVideos: List<ManagedFileItem> = emptyList()
    ): List<CleanableFile> = withContext(Dispatchers.IO) {
        val findings = mutableListOf<CleanableFile>()
        val allAccessible = mutableListOf<ManagedFileItem>()
        allAccessible.addAll(safHelper.walkLocalAppFiles())
        authorizedTreeUris.forEach { treeUri ->
            allAccessible.addAll(safHelper.walkSafTreeFiles(treeUri))
        }
        allAccessible.addAll(pickedExtraVideos)

        val seenUris = HashSet<String>()
        for (item in allAccessible) {
            if (!seenUris.add(item.uriString)) continue
            val lower = item.name.lowercase()
            val ext = lower.substringAfterLast('.', "")
            val isVideoMime = item.mimeType.startsWith("video/")
            val isVideoTemp = ext == "exo" ||
                lower.endsWith(".mp4.part") ||
                lower.endsWith(".vob.tmp") ||
                (ext in VIDEO_TEMP_EXTENSIONS && (isVideoMime || lower.contains("vid") || lower.contains("exo")))

            when {
                isVideoTemp -> {
                    findings.add(
                        CleanableFile(
                            id = "vtemp:${item.id}",
                            name = item.name,
                            uriString = item.uriString,
                            filePath = item.filePath,
                            sizeBytes = item.sizeBytes,
                            lastModified = item.lastModified,
                            category = JunkCategory.VIDEO_TEMP,
                            mimeType = item.mimeType,
                            isLocalAppFile = item.isLocalAppFile,
                            isSelected = false
                        )
                    )
                }
                (isVideoMime || ext in VIDEO_EXTENSIONS) && item.sizeBytes >= LARGE_VIDEO_THRESHOLD -> {
                    findings.add(
                        CleanableFile(
                            id = "vlarge:${item.id}",
                            name = item.name,
                            uriString = item.uriString,
                            filePath = item.filePath,
                            sizeBytes = item.sizeBytes,
                            lastModified = item.lastModified,
                            category = JunkCategory.VIDEO_LARGE,
                            mimeType = item.mimeType,
                            isLocalAppFile = item.isLocalAppFile,
                            isSelected = false
                        )
                    )
                }
            }
        }
        findings.sortedByDescending { it.sizeBytes }
    }

    suspend fun analyzeStorageCategories(
        authorizedTreeUris: Set<String>
    ): Pair<List<CategoryStorage>, List<ManagedFileItem>> = withContext(Dispatchers.IO) {
        val appFiles = safHelper.walkLocalAppFiles()
        val safFiles = mutableListOf<ManagedFileItem>()
        authorizedTreeUris.forEach { treeUri ->
            safFiles.addAll(safHelper.walkSafTreeFiles(treeUri))
        }

        val sizeMap = mutableMapOf<StorageCategoryType, Long>()
        val countMap = mutableMapOf<StorageCategoryType, Int>()
        StorageCategoryType.entries.forEach {
            sizeMap[it] = 0L
            countMap[it] = 0
        }

        appFiles.forEach { file ->
            sizeMap[StorageCategoryType.CACHE] = (sizeMap[StorageCategoryType.CACHE] ?: 0L) + file.sizeBytes
            countMap[StorageCategoryType.CACHE] = (countMap[StorageCategoryType.CACHE] ?: 0) + 1
        }

        safFiles.forEach { file ->
            val cat = categorizeFile(file)
            sizeMap[cat] = (sizeMap[cat] ?: 0L) + file.sizeBytes
            countMap[cat] = (countMap[cat] ?: 0) + 1
        }

        val categories = StorageCategoryType.entries.map { type ->
            CategoryStorage(
                type = type,
                sizeBytes = sizeMap[type] ?: 0L,
                fileCount = countMap[type] ?: 0
            )
        }.filter { it.sizeBytes > 0L || it.fileCount > 0 }
            .sortedByDescending { it.sizeBytes }

        val largest = (safFiles + appFiles)
            .filter { !it.isDirectory && it.sizeBytes > 0L }
            .sortedByDescending { it.sizeBytes }
            .take(25)

        categories to largest
    }

    private fun categorizeFile(item: ManagedFileItem): StorageCategoryType {
        val mime = item.mimeType.lowercase()
        val ext = item.name.substringAfterLast('.', "").lowercase()
        return when {
            mime.startsWith("image/") || ext in IMAGE_EXTENSIONS -> StorageCategoryType.IMAGES
            mime.startsWith("video/") || ext in VIDEO_EXTENSIONS -> StorageCategoryType.VIDEOS
            mime.startsWith("audio/") || ext in AUDIO_EXTENSIONS -> StorageCategoryType.AUDIO
            ext in APK_ARCHIVE_EXTENSIONS -> StorageCategoryType.APKS
            mime.startsWith("text/") || mime == "application/pdf" || ext in DOC_EXTENSIONS -> StorageCategoryType.DOCUMENTS
            else -> StorageCategoryType.OTHER
        }
    }
}
