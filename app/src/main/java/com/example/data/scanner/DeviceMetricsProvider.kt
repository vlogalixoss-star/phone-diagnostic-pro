package com.example.data.scanner

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import com.example.data.model.MemoryStatus
import com.example.data.model.StorageOverview

class DeviceMetricsProvider(private val context: Context) {

    fun getStorageOverview(): StorageOverview {
        return try {
            val path = Environment.getDataDirectory()
            val stat = StatFs(path.path)
            val blockSize = stat.blockSizeLong
            val totalBlocks = stat.blockCountLong
            val availableBlocks = stat.availableBlocksLong

            val totalBytes = totalBlocks * blockSize
            val availableBytes = availableBlocks * blockSize
            val usedBytes = (totalBytes - availableBytes).coerceAtLeast(0L)

            StorageOverview(
                totalBytes = totalBytes,
                usedBytes = usedBytes,
                availableBytes = availableBytes
            )
        } catch (_: Exception) {
            StorageOverview(0L, 0L, 0L)
        }
    }

    fun getMemoryStatus(): MemoryStatus {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)

        val runtime = Runtime.getRuntime()
        val appHeapUsed = (runtime.totalMemory() - runtime.freeMemory()).coerceAtLeast(0L)
        val appHeapMax = runtime.maxMemory().coerceAtLeast(1L)

        return MemoryStatus(
            totalRamBytes = memInfo.totalMem.coerceAtLeast(0L),
            availableRamBytes = memInfo.availMem.coerceAtLeast(0L),
            isLowMemory = memInfo.lowMemory,
            thresholdBytes = memInfo.threshold.coerceAtLeast(0L),
            appHeapUsedBytes = appHeapUsed,
            appHeapMaxBytes = appHeapMax
        )
    }

    fun getAppCacheSizeBytes(): Long {
        val dirs = listOfNotNull(
            context.cacheDir,
            context.codeCacheDir,
            context.externalCacheDir
        )
        return dirs.sumOf { dirSize(it) }
    }

    fun clearAppInternalCaches(): Long {
        val before = getAppCacheSizeBytes()
        listOfNotNull(context.cacheDir, context.codeCacheDir, context.externalCacheDir).forEach { dir ->
            dir.listFiles()?.forEach { child ->
                // Preserve Room/DataStore files (they aren't in cacheDir, but stay defensive)
                runCatching { child.deleteRecursively() }
            }
        }
        val after = getAppCacheSizeBytes()
        return (before - after).coerceAtLeast(0L)
    }

    fun openManageAppsSettings(): Boolean {
        return runCatching {
            val intent = Intent(Settings.ACTION_APPLICATION_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun openStorageSettings(): Boolean {
        return runCatching {
            val intent = Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun dirSize(file: java.io.File): Long {
        if (!file.exists()) return 0L
        if (file.isFile) return file.length()
        return file.listFiles()?.sumOf { dirSize(it) } ?: 0L
    }
}
