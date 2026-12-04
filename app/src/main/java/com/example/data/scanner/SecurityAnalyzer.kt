package com.example.data.scanner

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.example.data.model.ApkInspectionInfo
import com.example.data.model.ManagedFileItem
import com.example.data.model.SecurityFinding
import com.example.data.model.SecurityReasonKey
import com.example.data.model.SecurityStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class SecurityAnalyzer(
    private val context: Context,
    private val safHelper: SafStorageHelper
) {

    companion object {
        private val DANGEROUS_EXTENSIONS = setOf(
            "exe", "bat", "cmd", "sh", "vbs", "js", "jse", "scr", "msi", "dex", "elf", "so", "jar"
        )
        private val ARCHIVE_OR_APK = setOf("apk", "xapk", "apks")
        private val DOCUMENT_OR_MEDIA_EXTS = setOf("jpg", "jpeg", "png", "pdf", "doc", "docx", "txt", "mp4", "mp3")

        private val HIGH_RISK_PERMS = setOf(
            "android.permission.BIND_ACCESSIBILITY_SERVICE",
            "android.permission.SYSTEM_ALERT_WINDOW",
            "android.permission.READ_SMS",
            "android.permission.RECEIVE_SMS",
            "android.permission.SEND_SMS",
            "android.permission.REQUEST_INSTALL_PACKAGES",
            "android.permission.RECORD_AUDIO",
            "android.permission.CAMERA",
            "android.permission.READ_CONTACTS",
            "android.permission.READ_CALL_LOG",
            "android.permission.RECEIVE_BOOT_COMPLETED"
        )
    }

    suspend fun scanItems(items: List<ManagedFileItem>): List<SecurityFinding> =
        withContext(Dispatchers.IO) {
            items.filter { !it.isDirectory }.map { item -> inspectSingleItem(item) }
                .sortedWith(compareByDescending<SecurityFinding> { it.status.ordinal }.thenByDescending { it.sizeBytes })
        }

    suspend fun inspectSingleItem(item: ManagedFileItem): SecurityFinding =
        withContext(Dispatchers.IO) {
            val reasons = mutableListOf<SecurityReasonKey>()
            val lower = item.name.lowercase()
            val ext = lower.substringAfterLast('.', "")
            val parts = lower.split('.').filter { it.isNotBlank() }

            // 1. Double extension check (e.g. invoice.pdf.apk or photo.jpg.exe)
            if (parts.size >= 3) {
                val secondToLast = parts[parts.size - 2]
                if (secondToLast in DOCUMENT_OR_MEDIA_EXTS && (ext in DANGEROUS_EXTENSIONS || ext in ARCHIVE_OR_APK)) {
                    reasons.add(SecurityReasonKey.DOUBLE_EXTENSION)
                }
            }

            // 2. Dangerous executable/script extension
            if (ext in DANGEROUS_EXTENSIONS) {
                reasons.add(SecurityReasonKey.DANGEROUS_EXTENSION)
            }

            // 3. Magic byte header vs extension consistency check
            val header = safHelper.readHeaderBytes(item.uriString, item.filePath, item.isLocalAppFile, 8)
            if (header != null && ext in DOCUMENT_OR_MEDIA_EXTS) {
                val isElf = header.size >= 4 && header[0] == 0x7F.toByte() && header[1] == 'E'.code.toByte() &&
                    header[2] == 'L'.code.toByte() && header[3] == 'F'.code.toByte()
                val isPeExe = header.size >= 2 && header[0] == 'M'.code.toByte() && header[1] == 'Z'.code.toByte()
                val isDex = header.size >= 4 && header[0] == 'd'.code.toByte() && header[1] == 'e'.code.toByte() &&
                    header[2] == 'x'.code.toByte() && header[3] == '\n'.code.toByte()
                if (isElf || isPeExe || isDex) {
                    reasons.add(SecurityReasonKey.MAGIC_MISMATCH)
                }
            }

            // 4. APK Manifest & Permissions Inspection
            var apkInfo: ApkInspectionInfo? = null
            if (ext == "apk") {
                apkInfo = inspectApkFile(item)
                if (apkInfo == null) {
                    reasons.add(SecurityReasonKey.APK_PARSE_FAILURE)
                } else {
                    reasons.add(SecurityReasonKey.APK_UNTRUSTED_SOURCE)
                    val perms = apkInfo.requestedPermissions.toSet()

                    val hasAccessibility = "android.permission.BIND_ACCESSIBILITY_SERVICE" in perms
                    val hasOverlay = "android.permission.SYSTEM_ALERT_WINDOW" in perms
                    if (hasAccessibility && hasOverlay) {
                        reasons.add(SecurityReasonKey.APK_ACCESSIBILITY_OVERLAY)
                    }

                    val hasSms = perms.any { it in setOf("android.permission.READ_SMS", "android.permission.RECEIVE_SMS") }
                    val hasNet = "android.permission.INTERNET" in perms
                    if (hasSms && hasNet) {
                        reasons.add(SecurityReasonKey.APK_SMS_INTERNET)
                    }

                    if ("android.permission.REQUEST_INSTALL_PACKAGES" in perms) {
                        reasons.add(SecurityReasonKey.APK_INSTALL_PACKAGES)
                    }

                    val hasBoot = "android.permission.RECEIVE_BOOT_COMPLETED" in perms
                    val hasSensor = "android.permission.RECORD_AUDIO" in perms || "android.permission.CAMERA" in perms
                    if (hasBoot && hasSensor) {
                        reasons.add(SecurityReasonKey.APK_HIGH_RISK_BACKGROUND)
                    }
                }
            }

            val status = when {
                SecurityReasonKey.DOUBLE_EXTENSION in reasons ||
                    SecurityReasonKey.MAGIC_MISMATCH in reasons ||
                    SecurityReasonKey.APK_ACCESSIBILITY_OVERLAY in reasons ||
                    SecurityReasonKey.APK_SMS_INTERNET in reasons ||
                    SecurityReasonKey.DANGEROUS_EXTENSION in reasons -> SecurityStatus.SUSPICIOUS

                reasons.isNotEmpty() -> SecurityStatus.REVIEW
                else -> SecurityStatus.SAFE
            }

            if (reasons.isEmpty()) {
                reasons.add(SecurityReasonKey.NONE)
            }

            SecurityFinding(
                id = "sec:${item.id}",
                name = item.name,
                uriString = item.uriString,
                filePath = item.filePath,
                sizeBytes = item.sizeBytes,
                status = status,
                reasons = reasons,
                isLocalAppFile = item.isLocalAppFile,
                apkInfo = apkInfo
            )
        }

    private fun inspectApkFile(item: ManagedFileItem): ApkInspectionInfo? {
        var tempCopy: File? = null
        return try {
            val targetPath = if (item.isLocalAppFile && !item.filePath.isNullOrBlank()) {
                item.filePath
            } else {
                val temp = File.createTempFile("apk_inspect_", ".apk", context.cacheDir)
                tempCopy = temp
                safHelper.openInputStream(item.uriString, item.filePath, false)?.use { input ->
                    temp.outputStream().use { output -> input.copyTo(output) }
                } ?: return null
                temp.absolutePath
            }

            val pm = context.packageManager
            val flags = PackageManager.GET_PERMISSIONS
            val pkgInfo: PackageInfo? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(targetPath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(targetPath, flags)
            }

            pkgInfo?.let { info ->
                val perms = info.requestedPermissions?.toList() ?: emptyList()
                val risky = perms.filter { it in HIGH_RISK_PERMS }
                val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    info.longVersionCode
                } else {
                    @Suppress("DEPRECATION")
                    info.versionCode.toLong()
                }
                val appInfo = info.applicationInfo
                ApkInspectionInfo(
                    packageName = info.packageName,
                    versionName = info.versionName ?: "1.0",
                    versionCode = versionCode,
                    minSdk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) appInfo?.minSdkVersion ?: 0 else 0,
                    targetSdk = appInfo?.targetSdkVersion ?: 0,
                    requestedPermissions = perms,
                    riskyPermissions = risky
                )
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { tempCopy?.delete() }
        }
    }
}
