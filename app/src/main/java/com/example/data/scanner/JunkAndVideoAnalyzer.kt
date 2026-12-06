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
        private const val MAX_HASH_SIZE_BYTES = 20L * 1024L * 1024L // Skip very large files during duplicate hashing
        private const val MAX_DUPLICATE_HASH_FILES = 200
        private const val MAX_DUPLICATE_HASH_BUDGET = 256L * 1024L * 1024L
        private const val TEMP_FILE_MIN_AGE_MS = 24L * 60L * 60L * 1000L

        // Only clearly incomplete temporary-file suffixes are considered. Logs, backups,
        // archives and files merely named "cache" may contain valuable user data.
        private val TEMP_EXTENSIONS = setOf("tmp", "temp", "crdownload", "part")
        private val VIDEO_EXTENSIONS = setOf(
            "mp4", "mkv", "avi", "mov", "webm", "3gp", "flv", "wmv", "m4v", "ts"
        )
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
            val safFiles = authorizedTreeUris
                .flatMap { treeUri -> safHelper.walkSafTreeFiles(treeUri) }
                .distinctBy { it.uriString }

            // 2a. Stale incomplete temporary files + 2b. Large/old files for user review.
            for (item in safFiles) {
                val lower = item.name.lowercase()
                val ext = lower.substringAfterLast('.', "")
                val ageMs = if (item.lastModified > 0L) (now - item.lastModified).coerceAtLeast(0L) else 0L
                val isTemp = ext in TEMP_EXTENSIONS &&
                    ageMs >= TEMP_FILE_MIN_AGE_MS &&
                    item.sizeBytes > 0L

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

            // 2c. Exact duplicate detection. Bound the amount of data hashed so a scan
            // cannot monopolize the device when a folder contains many large files.
            val candidateGroups = safFiles
                .filter { !it.isDirectory && it.sizeBytes in 1024L..MAX_HASH_SIZE_BYTES }
                .groupBy { it.sizeBytes }
                .filter { it.value.size > 1 }
                .values
                .flatten()
                .distinctBy { it.uriString }
                .take(MAX_DUPLICATE_HASH_FILES)

            var remainingHashBudget = MAX_DUPLICATE_HASH_BUDGET
            val byHash = mutableMapOf<String, MutableList<ManagedFileItem>>()
            for (file in candidateGroups) {
                if (remainingHashBudget <= 0L) break
                if (file.sizeBytes > remainingHashBudget) continue
                remainingHashBudget -= file.sizeBytes
                val hash = safHelper.computeSha256(file.uriString, file.filePath, file.isLocalAppFile)
                if (hash != null) byHash.getOrPut(hash) { mutableListOf() }.add(file)
            }

            byHash.filter { it.value.size > 1 }.forEach { (hash, dupes) ->
                // Keep one copy unselected. Every additional copy requires explicit user selection.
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
        allAccessible.addAll(pickedExtraVideos.distinctBy { it.uriString })

        val seenUris = HashSet<String>()
        for (item in allAccessible) {
            if (!seenUris.add(item.uriString)) continue
            val lower = item.name.lowercase()
            val ext = lower.substringAfterLast('.', "")
            val isVideoMime = item.mimeType.startsWith("video/")
            val ageMs = if (item.lastModified > 0L) {
                (System.currentTimeMillis() - item.lastModified).coerceAtLeast(0L)
            } else 0L
            val isVideoTemp = ageMs >= TEMP_FILE_MIN_AGE_MS && (
                ext == "exo" ||
                    lower.endsWith(".mp4.part") ||
                    lower.endsWith(".vob.tmp") ||
                    ext == "m4s"
                )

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
        val safFiles = authorizedTreeUris
            .flatMap { treeUri -> safHelper.walkSafTreeFiles(treeUri) }
            .distinctBy { it.uriString }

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
