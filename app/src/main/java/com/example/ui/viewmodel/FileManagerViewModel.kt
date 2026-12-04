package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.model.AuthorizedFolder
import com.example.data.model.FileSortField
import com.example.data.model.ManagedFileItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FileBreadcrumb(
    val title: String,
    val treeUriString: String?,
    val documentId: String?,
    val localPath: String?
)

data class FileManagerUiState(
    val breadcrumbs: List<FileBreadcrumb> = emptyList(),
    val rawItems: List<ManagedFileItem> = emptyList(),
    val searchQuery: String = "",
    val sortField: FileSortField = FileSortField.NAME,
    val sortAscending: Boolean = true,
    val selectedIds: Set<String> = emptySet(),
    val isLoading: Boolean = false
) {
    val visibleItems: List<ManagedFileItem>
        get() {
            val filtered = if (searchQuery.isBlank()) {
                rawItems
            } else {
                rawItems.filter { it.name.contains(searchQuery.trim(), ignoreCase = true) }
            }
            val comparator = when (sortField) {
                FileSortField.NAME -> compareBy<ManagedFileItem> { !it.isDirectory }
                    .thenBy { it.name.lowercase() }
                FileSortField.SIZE -> compareBy<ManagedFileItem> { !it.isDirectory }
                    .thenBy { it.sizeBytes }
                FileSortField.DATE -> compareBy<ManagedFileItem> { !it.isDirectory }
                    .thenBy { it.lastModified }
            }
            return if (sortAscending) {
                filtered.sortedWith(comparator)
            } else {
                filtered.sortedWith(
                    compareBy<ManagedFileItem> { !it.isDirectory }.thenByDescending {
                        when (sortField) {
                            FileSortField.NAME -> it.name.lowercase()
                            FileSortField.SIZE -> it.sizeBytes.toString().padStart(20, '0')
                            FileSortField.DATE -> it.lastModified.toString().padStart(20, '0')
                        }
                    }
                )
            }
        }
}

class FileManagerViewModel(private val container: AppContainer) : ViewModel() {

    private val saf = container.safStorageHelper

    private val _uiState = MutableStateFlow(FileManagerUiState())
    val uiState: StateFlow<FileManagerUiState> = _uiState.asStateFlow()

    init {
        openLocalRoot()
    }

    fun openLocalRoot(title: String = "App Workspace") {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    selectedIds = emptySet(),
                    breadcrumbs = listOf(FileBreadcrumb(title, null, null, null))
                )
            }
            val items = saf.listLocalAppWorkspace()
            _uiState.update { it.copy(rawItems = items, isLoading = false) }
        }
    }

    fun openAuthorizedRoot(folder: AuthorizedFolder) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isLoading = true,
                    selectedIds = emptySet(),
                    breadcrumbs = listOf(FileBreadcrumb(folder.displayName, folder.uriString, null, null))
                )
            }
            val items = saf.listSafChildren(folder.uriString, null)
            _uiState.update { it.copy(rawItems = items, isLoading = false) }
        }
    }

    fun openDirectory(item: ManagedFileItem) {
        if (!item.isDirectory) return
        val currentHead = _uiState.value.breadcrumbs.lastOrNull()
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, selectedIds = emptySet()) }
            val nextCrumb: FileBreadcrumb
            val children: List<ManagedFileItem>
            if (item.isLocalAppFile && item.filePath != null) {
                nextCrumb = FileBreadcrumb(item.name, null, null, item.filePath)
                children = saf.listLocalDirectory(item.filePath)
            } else {
                val treeUri = currentHead?.treeUriString ?: return@launch
                nextCrumb = FileBreadcrumb(item.name, treeUri, item.id, null)
                children = saf.listSafChildren(treeUri, item.id)
            }
            _uiState.update {
                it.copy(
                    breadcrumbs = it.breadcrumbs + nextCrumb,
                    rawItems = children,
                    isLoading = false
                )
            }
        }
    }

    fun navigateToBreadcrumb(index: Int) {
        val crumbs = _uiState.value.breadcrumbs
        if (index < 0 || index >= crumbs.size) return
        val target = crumbs[index]
        val trimmed = crumbs.take(index + 1)
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, selectedIds = emptySet(), breadcrumbs = trimmed) }
            val items = when {
                target.treeUriString != null -> saf.listSafChildren(target.treeUriString, target.documentId)
                target.localPath != null -> saf.listLocalDirectory(target.localPath)
                else -> saf.listLocalAppWorkspace()
            }
            _uiState.update { it.copy(rawItems = items, isLoading = false) }
        }
    }

    fun refreshCurrent() {
        val idx = _uiState.value.breadcrumbs.lastIndex
        if (idx >= 0) navigateToBreadcrumb(idx) else openLocalRoot()
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setSort(field: FileSortField) {
        _uiState.update { state ->
            if (state.sortField == field) {
                state.copy(sortAscending = !state.sortAscending)
            } else {
                state.copy(sortField = field, sortAscending = field == FileSortField.NAME)
            }
        }
    }

    fun toggleSelection(id: String) {
        _uiState.update { state ->
            val next = state.selectedIds.toMutableSet()
            if (!next.add(id)) next.remove(id)
            state.copy(selectedIds = next)
        }
    }

    fun selectAllVisible() {
        _uiState.update { state ->
            state.copy(selectedIds = state.visibleItems.map { it.id }.toSet())
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedIds = emptySet()) }
    }

    fun openFile(item: ManagedFileItem): Boolean {
        return saf.openFile(item.uriString, item.filePath, item.mimeType, item.isLocalAppFile)
    }

    fun deleteSelected(onDone: (Int, Long) -> Unit) {
        val selected = _uiState.value.rawItems.filter { it.id in _uiState.value.selectedIds }
        if (selected.isEmpty()) return
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            var deleted = 0
            var bytes = 0L
            selected.forEach { item ->
                if (saf.deleteItem(item.uriString, item.filePath, item.isLocalAppFile)) {
                    deleted++
                    bytes += item.sizeBytes
                }
            }
            _uiState.update { it.copy(selectedIds = emptySet(), isLoading = false) }
            refreshCurrent()
            onDone(deleted, bytes)
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FileManagerViewModel(container) as T
        }
    }
}
