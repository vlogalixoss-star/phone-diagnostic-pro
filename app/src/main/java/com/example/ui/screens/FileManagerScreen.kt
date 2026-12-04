package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AuthorizedFolder
import com.example.data.model.FileSortField
import com.example.data.model.ManagedFileItem
import com.example.data.model.formatByteSize
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.formatTimestamp
import com.example.ui.theme.StatusDanger
import com.example.ui.viewmodel.FileManagerUiState

@Composable
fun FileManagerScreen(
    uiState: FileManagerUiState,
    authorizedFolders: List<AuthorizedFolder>,
    onAuthorizeFolder: (android.net.Uri) -> Unit,
    onOpenLocalRoot: (String) -> Unit,
    onOpenAuthorizedRoot: (AuthorizedFolder) -> Unit,
    onOpenDirectory: (ManagedFileItem) -> Unit,
    onOpenFile: (ManagedFileItem) -> Unit,
    onNavigateBreadcrumb: (Int) -> Unit,
    onSearchChange: (String) -> Unit,
    onSortChange: (FileSortField) -> Unit,
    onToggleSelect: (String) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onDeleteSelected: () -> Unit,
    modifier: Modifier = Modifier
) {
    var sortMenuExpanded by remember { mutableStateOf(false) }
    var showConfirmDelete by remember { mutableStateOf(false) }
    val appRootName = stringResource(R.string.files_root_app)

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            onAuthorizeFolder(uri)
        }
    }

    val selectedBytes = remember(uiState.selectedIds, uiState.rawItems) {
        uiState.rawItems.filter { it.id in uiState.selectedIds }.sumOf { it.sizeBytes }
    }

    if (showConfirmDelete && uiState.selectedIds.isNotEmpty()) {
        ConfirmDeleteDialog(
            count = uiState.selectedIds.size,
            totalBytes = selectedBytes,
            onConfirm = {
                showConfirmDelete = false
                onDeleteSelected()
            },
            onDismiss = { showConfirmDelete = false }
        )
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.files_title),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Row {
                        IconButton(
                            onClick = { folderPicker.launch(null) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("files_add_folder_button")
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = stringResource(R.string.saf_pick_folder))
                        }
                        Box {
                            IconButton(
                                onClick = { sortMenuExpanded = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("files_sort_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort")
                            }
                            DropdownMenu(
                                expanded = sortMenuExpanded,
                                onDismissRequest = { sortMenuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.files_sort_name)) },
                                    onClick = {
                                        sortMenuExpanded = false
                                        onSortChange(FileSortField.NAME)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.files_sort_size)) },
                                    onClick = {
                                        sortMenuExpanded = false
                                        onSortChange(FileSortField.SIZE)
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.files_sort_date)) },
                                    onClick = {
                                        sortMenuExpanded = false
                                        onSortChange(FileSortField.DATE)
                                    }
                                )
                            }
                        }
                    }
                }

                // Root Switcher Chips (App Workspace + Authorized SAF Folders)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val activeRootTree = uiState.breadcrumbs.firstOrNull()?.treeUriString
                    FilterChip(
                        selected = activeRootTree == null,
                        onClick = { onOpenLocalRoot(appRootName) },
                        label = { Text(appRootName) }
                    )
                    authorizedFolders.forEach { folder ->
                        FilterChip(
                            selected = activeRootTree == folder.uriString,
                            onClick = { onOpenAuthorizedRoot(folder) },
                            label = { Text(folder.displayName) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text(stringResource(R.string.files_search_hint)) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchChange("") }) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_clear_selection))
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("files_search_input"),
                    shape = MaterialTheme.shapes.medium
                )

                // Breadcrumbs
                if (uiState.breadcrumbs.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        uiState.breadcrumbs.forEachIndexed { idx, crumb ->
                            TextButton(onClick = { onNavigateBreadcrumb(idx) }) {
                                Text(crumb.title, maxLines = 1)
                            }
                            if (idx < uiState.breadcrumbs.lastIndex) {
                                Text("/", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                // Multi-select contextual bar
                if (uiState.selectedIds.isNotEmpty()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.small
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(R.string.files_selected_count, uiState.selectedIds.size),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Row {
                                IconButton(onClick = onSelectAll) {
                                    Icon(Icons.Filled.SelectAll, contentDescription = stringResource(R.string.action_select_all))
                                }
                                IconButton(onClick = onClearSelection) {
                                    Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.action_clear_selection))
                                }
                                IconButton(
                                    onClick = { showConfirmDelete = true },
                                    modifier = Modifier.testTag("files_delete_selected_button")
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = stringResource(R.string.action_delete),
                                        tint = StatusDanger
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.isLoading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (uiState.visibleItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.files_empty_folder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.visibleItems, key = { it.id }) { item ->
                        val isSelected = item.id in uiState.selectedIds
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (uiState.selectedIds.isNotEmpty()) {
                                        onToggleSelect(item.id)
                                    } else if (item.isDirectory) {
                                        onOpenDirectory(item)
                                    } else {
                                        onOpenFile(item)
                                    }
                                }
                                .testTag("file_item_${item.name}"),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isSelected,
                                    onCheckedChange = { onToggleSelect(item.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (item.isDirectory) {
                                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                                            } else {
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                            }
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (item.isDirectory) Icons.Filled.Folder else Icons.AutoMirrored.Filled.InsertDriveFile,
                                        contentDescription = null,
                                        tint = if (item.isDirectory) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.name,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val meta = buildString {
                                        if (!item.isDirectory) {
                                            append(formatByteSize(item.sizeBytes))
                                        }
                                        val date = formatTimestamp(item.lastModified)
                                        if (date.isNotBlank()) {
                                            if (isNotEmpty()) append(" • ")
                                            append(date)
                                        }
                                    }
                                    if (meta.isNotBlank()) {
                                        Text(
                                            text = meta,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
