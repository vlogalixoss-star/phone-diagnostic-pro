package com.example.data.model

import java.util.Locale

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

enum class AdConsentMode {
    PERSONALIZED, NON_PERSONALIZED
}

enum class StorageCategoryType {
    IMAGES, VIDEOS, AUDIO, DOCUMENTS, APKS, CACHE, OTHER
}

data class CategoryStorage(
    val type: StorageCategoryType,
    val sizeBytes: Long,
    val fileCount: Int
)

data class StorageOverview(
    val totalBytes: Long,
    val usedBytes: Long,
    val availableBytes: Long,
    val categories: List<CategoryStorage> = emptyList(),
    val largestFiles: List<ManagedFileItem> = emptyList()
) {
    val usagePercent: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val freePercent: Float
        get() = if (totalBytes > 0L) (availableBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class MemoryStatus(
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val isLowMemory: Boolean,
    val thresholdBytes: Long,
    val appHeapUsedBytes: Long,
    val appHeapMaxBytes: Long
) {
    val usedRamBytes: Long
        get() = (totalRamBytes - availableRamBytes).coerceAtLeast(0L)

    val ramUsagePercent: Float
        get() = if (totalRamBytes > 0L) (usedRamBytes.toFloat() / totalRamBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

enum class JunkCategory {
    APP_CACHE,
    TEMP_RESIDUAL,
    LARGE_OLD,
    DUPLICATE,
    VIDEO_TEMP,
    VIDEO_LARGE
}

data class CleanableFile(
    val id: String,
    val name: String,
    val uriString: String,
    val filePath: String?,
    val sizeBytes: Long,
    val lastModified: Long,
    val category: JunkCategory,
    val mimeType: String,
    val isLocalAppFile: Boolean,
    val isSelected: Boolean = false,
    val duplicateGroupHash: String? = null
)

enum class SecurityStatus {
    SAFE, REVIEW, SUSPICIOUS
}

enum class SecurityReasonKey {
    NONE,
    DANGEROUS_EXTENSION,
    DOUBLE_EXTENSION,
    MAGIC_MISMATCH,
    APK_UNTRUSTED_SOURCE,
    APK_ACCESSIBILITY_OVERLAY,
    APK_SMS_INTERNET,
    APK_INSTALL_PACKAGES,
    APK_HIGH_RISK_BACKGROUND,
    APK_PARSE_FAILURE
}

data class ApkInspectionInfo(
    val packageName: String,
    val versionName: String,
    val versionCode: Long,
    val minSdk: Int,
    val targetSdk: Int,
    val requestedPermissions: List<String>,
    val riskyPermissions: List<String>
)

data class SecurityFinding(
    val id: String,
    val name: String,
    val uriString: String,
    val filePath: String?,
    val sizeBytes: Long,
    val status: SecurityStatus,
    val reasons: List<SecurityReasonKey>,
    val isLocalAppFile: Boolean,
    val apkInfo: ApkInspectionInfo? = null,
    val scannedAt: Long = System.currentTimeMillis()
)

data class ManagedFileItem(
    val id: String,
    val name: String,
    val uriString: String,
    val filePath: String?,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val mimeType: String,
    val isLocalAppFile: Boolean
)

enum class FileSortField {
    NAME, SIZE, DATE
}

data class AuthorizedFolder(
    val uriString: String,
    val displayName: String
)

fun formatByteSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unitIdx = 0
    while (value >= 1024.0 && unitIdx < units.lastIndex) {
        value /= 1024.0
        unitIdx++
    }
    return if (unitIdx == 0) {
        String.format(Locale.US, "%d %s", value.toLong(), units[unitIdx])
    } else {
        String.format(Locale.US, "%.1f %s", value, units[unitIdx])
    }
}
