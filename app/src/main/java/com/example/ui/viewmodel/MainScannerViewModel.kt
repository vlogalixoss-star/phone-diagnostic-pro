package com.example.ui.viewmodel

import android.app.Activity
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.ScanHistoryEntity
import com.example.data.local.ScanRecordType
import com.example.data.model.AdConsentMode
import com.example.data.model.AuthorizedFolder
import com.example.data.model.CleanableFile
import com.example.data.model.JunkCategory
import com.example.data.model.ManagedFileItem
import com.example.data.model.MemoryStatus
import com.example.data.model.SecurityFinding
import com.example.data.model.SecurityStatus
import com.example.data.model.StorageOverview
import com.example.data.model.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CleanupOutcome(
    val itemsDeleted: Int,
    val bytesFreed: Long
)

data class MainScannerUiState(
    val storageOverview: StorageOverview = StorageOverview(0L, 0L, 0L),
    val memoryStatus: MemoryStatus = MemoryStatus(0L, 0L, false, 0L, 0L, 1L),
    val appCacheBytes: Long = 0L,
    val isFullScanning: Boolean = false,
    val junkFiles: List<CleanableFile> = emptyList(),
    val isJunkScanning: Boolean = false,
    val isCleaning: Boolean = false,
    val lastJunkOutcome: CleanupOutcome? = null,
    val videoFiles: List<CleanableFile> = emptyList(),
    val isVideoScanning: Boolean = false,
    val lastVideoOutcome: CleanupOutcome? = null,
    val securityFindings: List<SecurityFinding> = emptyList(),
    val isSecurityScanning: Boolean = false,
    val isStorageAnalyzing: Boolean = false,
    val lastOptimizeBytes: Long? = null,
    val uiMessageEvent: String? = null
)

class MainScannerViewModel(
    private val container: AppContainer
) : ViewModel() {

    private val metrics = container.deviceMetricsProvider
    private val saf = container.safStorageHelper
    private val junkAnalyzer = container.junkAndVideoAnalyzer
    private val securityAnalyzer = container.securityAnalyzer
    private val prefs = container.preferencesRepository
    private val historyDao = container.database.scanHistoryDao()

    private val _uiState = MutableStateFlow(MainScannerUiState())
    val uiState: StateFlow<MainScannerUiState> = _uiState.asStateFlow()

    val themeMode: StateFlow<ThemeMode> = prefs.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeMode.SYSTEM)

    val languageCode: StateFlow<String> = prefs.languageCode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "system")

    val adConsentMode: StateFlow<AdConsentMode> = prefs.adConsentMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AdConsentMode.PERSONALIZED)

    val authorizedFolders: StateFlow<List<AuthorizedFolder>> = prefs.persistedTreeUris
        .map { uris -> uris.mapNotNull { saf.resolveFolderMetadata(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lastCleanup: StateFlow<ScanHistoryEntity?> = historyDao.getLastCleanup()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val lastSecurityScan: StateFlow<ScanHistoryEntity?> = historyDao.getLastSecurityScan()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val historyList: StateFlow<List<ScanHistoryEntity>> = historyDao.getAllHistory()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        refreshDeviceMetrics()
    }

    fun refreshDeviceMetrics() {
        val baseStorage = metrics.getStorageOverview()
        val mem = metrics.getMemoryStatus()
        val appCache = metrics.getAppCacheSizeBytes()
        _uiState.update { state ->
            state.copy(
                storageOverview = baseStorage.copy(
                    categories = state.storageOverview.categories,
                    largestFiles = state.storageOverview.largestFiles
                ),
                memoryStatus = mem,
                appCacheBytes = appCache
            )
        }
    }

    fun authorizeSafFolder(uri: Uri) {
        viewModelScope.launch {
            val ok = saf.takePersistablePermission(uri)
            if (ok) {
                prefs.addTreeUri(uri.toString())
                // Scan only after DataStore has committed the new SAF permission.
                scanJunkNow()
                analyzeStorageCategories()
            } else {
                _uiState.update { it.copy(uiMessageEvent = "saf_access_error") }
            }
        }
    }

    fun revokeSafFolder(uriString: String) {
        viewModelScope.launch {
            saf.releasePersistablePermission(Uri.parse(uriString))
            prefs.removeTreeUri(uriString)
            analyzeStorageCategories()
        }
    }

    fun runComprehensiveScan() {
        if (_uiState.value.isFullScanning) return
        viewModelScope.launch {
            _uiState.update { it.copy(isFullScanning = true) }
            try {
                refreshDeviceMetrics()
                val uris = prefs.persistedTreeUris.first()
                val junk = junkAnalyzer.scanJunkFiles(uris)
                val videos = junkAnalyzer.scanVideoFiles(uris)
                val (cats, largest) = junkAnalyzer.analyzeStorageCategories(uris)
                val secItems = collectSecurityItems(uris)
                val secFindings = securityAnalyzer.scanItems(secItems)
                val flagged = secFindings.count { it.status != SecurityStatus.SAFE }

                val baseStorage = metrics.getStorageOverview()
                _uiState.update {
                    it.copy(
                        junkFiles = junk,
                        videoFiles = videos,
                        securityFindings = secFindings,
                        storageOverview = baseStorage.copy(categories = cats, largestFiles = largest),
                        memoryStatus = metrics.getMemoryStatus(),
                        appCacheBytes = metrics.getAppCacheSizeBytes()
                    )
                }

                historyDao.insert(
                    ScanHistoryEntity(
                        type = ScanRecordType.FULL_SCAN.name,
                        itemsChecked = junk.size + videos.size + secFindings.size,
                        itemsActed = 0,
                        bytesFreed = 0L,
                        flaggedCount = flagged
                    )
                )
            } catch (_: Exception) {
                _uiState.update { it.copy(uiMessageEvent = "scan_error") }
            } finally {
                _uiState.update { it.copy(isFullScanning = false) }
            }
        }
    }

    fun scanJunk() {
        viewModelScope.launch { scanJunkNow() }
    }

    private suspend fun scanJunkNow() {
        if (_uiState.value.isJunkScanning) return
        _uiState.update { it.copy(isJunkScanning = true, lastJunkOutcome = null) }
        try {
            val uris = prefs.persistedTreeUris.first()
            val items = junkAnalyzer.scanJunkFiles(uris)
            _uiState.update { it.copy(junkFiles = items) }
        } catch (_: Exception) {
            _uiState.update { it.copy(uiMessageEvent = "scan_error") }
        } finally {
            _uiState.update { it.copy(isJunkScanning = false) }
        }
    }

    fun toggleJunkSelection(id: String) {
        _uiState.update { state ->
            state.copy(
                junkFiles = state.junkFiles.map { item ->
                    if (item.id == id) item.copy(isSelected = !item.isSelected) else item
                }
            )
        }
    }

    fun selectAllJunkInCategory(category: JunkCategory, select: Boolean) {
        _uiState.update { state ->
            state.copy(
                junkFiles = state.junkFiles.map { item ->
                    if (item.category == category) item.copy(isSelected = select) else item
                }
            )
        }
    }

    fun cleanSelectedJunk(activity: Activity?) {
        val selected = _uiState.value.junkFiles.filter { it.isSelected }
        if (selected.isEmpty() || _uiState.value.isCleaning) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCleaning = true) }
            var freed = 0L
            var removed = 0
            val removedIds = HashSet<String>()
            try {
                for (item in selected) {
                    if (saf.deleteItem(item.uriString, item.filePath, item.isLocalAppFile)) {
                        freed += item.sizeBytes
                        removed++
                        removedIds.add(item.id)
                    }
                }
                historyDao.insert(
                    ScanHistoryEntity(
                        type = ScanRecordType.JUNK_CLEAN.name,
                        itemsChecked = _uiState.value.junkFiles.size,
                        itemsActed = removed,
                        bytesFreed = freed,
                        flaggedCount = 0
                    )
                )
                _uiState.update { state ->
                    state.copy(
                        junkFiles = state.junkFiles.filterNot { it.id in removedIds },
                        lastJunkOutcome = CleanupOutcome(removed, freed)
                    )
                }
                refreshDeviceMetrics()
                analyzeStorageCategories()
                container.adManager.maybeShowInterstitialOnNaturalTransition(activity, isBusy = false)
            } finally {
                _uiState.update { it.copy(isCleaning = false) }
            }
        }
    }

    fun scanVideos(extraPickedUris: List<Uri> = emptyList()) {
        if (_uiState.value.isVideoScanning) return
        viewModelScope.launch {
            _uiState.update { it.copy(isVideoScanning = true, lastVideoOutcome = null) }
            try {
                val uris = prefs.persistedTreeUris.first()
                val extraItems = extraPickedUris.mapNotNull { saf.getSingleDocumentMetadata(it) }
                val videos = junkAnalyzer.scanVideoFiles(uris, extraItems)
                _uiState.update { it.copy(videoFiles = videos) }
            } catch (_: Exception) {
                _uiState.update { it.copy(uiMessageEvent = "scan_error") }
            } finally {
                _uiState.update { it.copy(isVideoScanning = false) }
            }
        }
    }

    fun toggleVideoSelection(id: String) {
        _uiState.update { state ->
            state.copy(
                videoFiles = state.videoFiles.map { item ->
                    if (item.id == id) item.copy(isSelected = !item.isSelected) else item
                }
            )
        }
    }

    fun cleanSelectedVideos(activity: Activity?) {
        val selected = _uiState.value.videoFiles.filter { it.isSelected }
        if (selected.isEmpty() || _uiState.value.isCleaning) return
        viewModelScope.launch {
            _uiState.update { it.copy(isCleaning = true) }
            var freed = 0L
            var removed = 0
            val removedIds = HashSet<String>()
            try {
                for (item in selected) {
                    if (saf.deleteItem(item.uriString, item.filePath, item.isLocalAppFile)) {
                        freed += item.sizeBytes
                        removed++
                        removedIds.add(item.id)
                    }
                }
                historyDao.insert(
                    ScanHistoryEntity(
                        type = ScanRecordType.VIDEO_CLEAN.name,
                        itemsChecked = _uiState.value.videoFiles.size,
                        itemsActed = removed,
                        bytesFreed = freed,
                        flaggedCount = 0
                    )
                )
                _uiState.update { state ->
                    state.copy(
                        videoFiles = state.videoFiles.filterNot { it.id in removedIds },
                        lastVideoOutcome = CleanupOutcome(removed, freed)
                    )
                }
                refreshDeviceMetrics()
                analyzeStorageCategories()
                container.adManager.maybeShowInterstitialOnNaturalTransition(activity, isBusy = false)
            } finally {
                _uiState.update { it.copy(isCleaning = false) }
            }
        }
    }

    fun optimizeAppBuffers() {
        viewModelScope.launch {
            val freed = metrics.clearAppInternalCaches()
            historyDao.insert(
                ScanHistoryEntity(
                    type = ScanRecordType.OPTIMIZE_APP.name,
                    itemsChecked = 1,
                    itemsActed = 1,
                    bytesFreed = freed,
                    flaggedCount = 0
                )
            )
            refreshDeviceMetrics()
            _uiState.update { it.copy(lastOptimizeBytes = freed) }
        }
    }

    fun openSystemAppsSettings() {
        metrics.openManageAppsSettings()
    }

    fun openSystemStorageSettings() {
        metrics.openStorageSettings()
    }

    fun scanSecurityFolders() {
        if (_uiState.value.isSecurityScanning) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSecurityScanning = true) }
            try {
                val uris = prefs.persistedTreeUris.first()
                val items = collectSecurityItems(uris)
                val findings = securityAnalyzer.scanItems(items)
                val flagged = findings.count { it.status != SecurityStatus.SAFE }
                historyDao.insert(
                    ScanHistoryEntity(
                        type = ScanRecordType.SECURITY_SCAN.name,
                        itemsChecked = findings.size,
                        itemsActed = 0,
                        bytesFreed = 0L,
                        flaggedCount = flagged
                    )
                )
                _uiState.update { it.copy(securityFindings = findings) }
            } catch (_: Exception) {
                _uiState.update { it.copy(uiMessageEvent = "scan_error") }
            } finally {
                _uiState.update { it.copy(isSecurityScanning = false) }
            }
        }
    }

    fun inspectPickedFilesForSecurity(uris: List<Uri>) {
        if (uris.isEmpty() || _uiState.value.isSecurityScanning) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSecurityScanning = true) }
            try {
                val items = uris.mapNotNull { saf.getSingleDocumentMetadata(it) }
                val findings = securityAnalyzer.scanItems(items)
                val flagged = findings.count { it.status != SecurityStatus.SAFE }
                historyDao.insert(
                    ScanHistoryEntity(
                        type = ScanRecordType.SECURITY_SCAN.name,
                        itemsChecked = findings.size,
                        itemsActed = 0,
                        bytesFreed = 0L,
                        flaggedCount = flagged
                    )
                )
                _uiState.update { state ->
                    val existing = state.securityFindings.filterNot { old ->
                        findings.any { it.uriString == old.uriString }
                    }
                    state.copy(securityFindings = findings + existing)
                }
            } finally {
                _uiState.update { it.copy(isSecurityScanning = false) }
            }
        }
    }

    fun deleteSecurityFinding(finding: SecurityFinding) {
        viewModelScope.launch {
            if (saf.deleteItem(finding.uriString, finding.filePath, finding.isLocalAppFile)) {
                _uiState.update { state ->
                    state.copy(securityFindings = state.securityFindings.filterNot { it.id == finding.id })
                }
                refreshDeviceMetrics()
            }
        }
    }

    fun analyzeStorageCategories() {
        if (_uiState.value.isStorageAnalyzing) return
        viewModelScope.launch {
            _uiState.update { it.copy(isStorageAnalyzing = true) }
            try {
                val uris = prefs.persistedTreeUris.first()
                val (cats, largest) = junkAnalyzer.analyzeStorageCategories(uris)
                val base = metrics.getStorageOverview()
                _uiState.update {
                    it.copy(
                        storageOverview = base.copy(categories = cats, largestFiles = largest),
                        appCacheBytes = metrics.getAppCacheSizeBytes()
                    )
                }
            } catch (_: Exception) {
                _uiState.update { it.copy(uiMessageEvent = "scan_error") }
            } finally {
                _uiState.update { it.copy(isStorageAnalyzing = false) }
            }
        }
    }

    fun openManagedFile(item: ManagedFileItem): Boolean {
        return saf.openFile(item.uriString, item.filePath, item.mimeType, item.isLocalAppFile)
    }

    fun deleteManagedFile(item: ManagedFileItem) {
        viewModelScope.launch {
            if (saf.deleteItem(item.uriString, item.filePath, item.isLocalAppFile)) {
                analyzeStorageCategories()
                refreshDeviceMetrics()
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setLanguageCode(code: String) {
        viewModelScope.launch { prefs.setLanguageCode(code) }
    }

    fun setAdConsentMode(mode: AdConsentMode) {
        viewModelScope.launch {
            prefs.setAdConsentMode(mode)
            container.adManager.updateConsentMode(mode)
        }
    }

    fun clearHistory() {
        viewModelScope.launch { historyDao.clearAll() }
    }

    fun clearUiMessage() {
        _uiState.update { it.copy(uiMessageEvent = null) }
    }

    private suspend fun collectSecurityItems(uris: Set<String>): List<ManagedFileItem> {
        val list = mutableListOf<ManagedFileItem>()
        list.addAll(saf.walkLocalAppFiles())
        uris.forEach { treeUri ->
            list.addAll(saf.walkSafTreeFiles(treeUri))
        }
        return list
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainScannerViewModel(container) as T
        }
    }
}
