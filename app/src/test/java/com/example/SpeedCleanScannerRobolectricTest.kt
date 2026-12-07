package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.ScanHistoryEntity
import com.example.data.local.ScanRecordType
import com.example.data.model.JunkCategory
import com.example.data.model.ManagedFileItem
import com.example.data.model.SecurityReasonKey
import com.example.data.model.SecurityStatus
import com.example.data.scanner.DeviceMetricsProvider
import com.example.data.scanner.JunkAndVideoAnalyzer
import com.example.data.scanner.SafStorageHelper
import com.example.data.scanner.SecurityAnalyzer
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SpeedCleanScannerRobolectricTest {

    @Test
    fun `junk scanner detects and deletes real app cache files`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val saf = SafStorageHelper(context)
        val analyzer = JunkAndVideoAnalyzer(saf)

        val tempCacheFile = File(context.cacheDir, "test_junk_payload.tmp")
        tempCacheFile.writeBytes(ByteArray(2048) { 0x42 })
        assertTrue(tempCacheFile.exists())

        val findings = analyzer.scanJunkFiles(emptySet())
        val match = findings.firstOrNull { it.name == "test_junk_payload.tmp" }
        assertTrue(match != null)
        assertEquals(JunkCategory.APP_CACHE, match!!.category)
        assertEquals(2048L, match.sizeBytes)

        val deleted = saf.deleteItem(match.uriString, match.filePath, match.isLocalAppFile)
        assertTrue(deleted)
        assertFalse(tempCacheFile.exists())
    }


    @Test
    fun `booster clears only app cache and preserves persistent app files`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val metrics = DeviceMetricsProvider(context)
        val cacheFile = File(context.cacheDir, "booster_cache.tmp").apply {
            writeBytes(ByteArray(4096) { 0x33 })
        }
        val persistentFile = File(context.filesDir, "keep_user_data.txt").apply {
            writeText("must remain")
        }

        val freed = metrics.clearAppInternalCaches()

        assertTrue(freed >= 4096L)
        assertFalse(cacheFile.exists())
        assertTrue(persistentFile.exists())
        persistentFile.delete()
    }

    @Test
    fun `security analyzer flags double extension, dangerous script, and magic mismatch`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val saf = SafStorageHelper(context)
        val sec = SecurityAnalyzer(context, saf)

        val disguised = File(context.cacheDir, "invoice.pdf.apk").apply {
            writeBytes(byteArrayOf(0x00, 0x01, 0x02, 0x03))
        }
        val elfMasqueradingAsJpg = File(context.cacheDir, "photo.jpg").apply {
            writeBytes(byteArrayOf(0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte(), 0x01))
        }
        val safeText = File(context.cacheDir, "readme.txt").apply {
            writeText("Hello Phone Diagnostic Pro")
        }

        val items = listOf(disguised, elfMasqueradingAsJpg, safeText).map { f ->
            ManagedFileItem(
                id = f.absolutePath,
                name = f.name,
                uriString = f.toURI().toString(),
                filePath = f.absolutePath,
                isDirectory = false,
                sizeBytes = f.length(),
                lastModified = f.lastModified(),
                mimeType = saf.guessMimeFromName(f.name),
                isLocalAppFile = true
            )
        }

        val findings = sec.scanItems(items)
        val disguisedFinding = findings.first { it.name == "invoice.pdf.apk" }
        assertEquals(SecurityStatus.SUSPICIOUS, disguisedFinding.status)
        assertTrue(SecurityReasonKey.DOUBLE_EXTENSION in disguisedFinding.reasons)

        val elfFinding = findings.first { it.name == "photo.jpg" }
        assertEquals(SecurityStatus.SUSPICIOUS, elfFinding.status)
        assertTrue(SecurityReasonKey.MAGIC_MISMATCH in elfFinding.reasons)

        val safeFinding = findings.first { it.name == "readme.txt" }
        assertEquals(SecurityStatus.SAFE, safeFinding.status)

        disguised.delete()
        elfMasqueradingAsJpg.delete()
        safeText.delete()
    }

    @Test
    fun `device metrics and room history persist accurately`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val metrics = DeviceMetricsProvider(context)
        val mem = metrics.getMemoryStatus()
        assertTrue(mem.appHeapMaxBytes > 0L)

        val db = AppDatabase.getInstance(context)
        val dao = db.scanHistoryDao()
        dao.clearAll()
        dao.insert(
            ScanHistoryEntity(
                type = ScanRecordType.JUNK_CLEAN.name,
                itemsChecked = 12,
                itemsActed = 5,
                bytesFreed = 4096L,
                flaggedCount = 0
            )
        )
        val last = dao.getLastCleanup().first()
        assertEquals(4096L, last?.bytesFreed)
        assertEquals(5, last?.itemsActed)
    }
}
