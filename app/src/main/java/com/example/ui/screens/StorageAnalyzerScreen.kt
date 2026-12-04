package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.ads.AdBannerSlot
import com.example.ads.AdManager
import com.example.data.model.AdConsentMode
import com.example.data.model.AuthorizedFolder
import com.example.data.model.ManagedFileItem
import com.example.data.model.StorageCategoryType
import com.example.data.model.formatByteSize
import com.example.ui.components.CategoryBreakdownBar
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.SafAuthorizeCard
import com.example.ui.components.StorageRingGauge
import com.example.ui.components.categoryColor
import com.example.ui.theme.StatusDanger
import com.example.ui.viewmodel.MainScannerUiState

@Composable
fun StorageAnalyzerScreen(
    uiState: MainScannerUiState,
    authorizedFolders: List<AuthorizedFolder>,
    adManager: AdManager,
    adConsentMode: AdConsentMode,
    onAuthorizeFolder: (android.net.Uri) -> Unit,
    onAnalyzeStorage: () -> Unit,
    onOpenFile: (ManagedFileItem) -> Unit,
    onDeleteFile: (ManagedFileItem) -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingDelete by remember { mutableStateOf<ManagedFileItem?>(null) }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            onAuthorizeFolder(uri)
        }
    }

    LaunchedEffect(Unit) {
        onAnalyzeStorage()
    }

    pendingDelete?.let { item ->
        ConfirmDeleteDialog(
            count = 1,
            totalBytes = item.sizeBytes,
            onConfirm = {
                onDeleteFile(item)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }

    val storage = uiState.storageOverview

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.storage_title),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = onAnalyzeStorage,
                        enabled = !uiState.isStorageAnalyzing,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("storage_refresh_button")
                    ) {
                        if (uiState.isStorageAnalyzing) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.storage_rescan))
                        }
                    }
                }
            }

            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StorageRingGauge(
                            progress = storage.usagePercent,
                            usedLabel = stringResource(R.string.storage_used_label),
                            freeLabel = formatByteSize(storage.availableBytes),
                            size = 128.dp
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "${stringResource(R.string.storage_total_label)}: ${formatByteSize(storage.totalBytes)}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                "${stringResource(R.string.storage_used_label)}: ${formatByteSize(storage.usedBytes)}",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                "${stringResource(R.string.storage_free_label)}: ${formatByteSize(storage.availableBytes)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            item {
                SafAuthorizeCard(
                    authorizedFolders = authorizedFolders,
                    onPickFolderClick = { folderPicker.launch(null) }
                )
            }

            if (storage.categories.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = stringResource(R.string.storage_categories_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            CategoryBreakdownBar(categories = storage.categories)
                            storage.categories.forEach { cat ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(categoryColor(cat.type))
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "${stringResource(categoryLabelRes(cat.type))} (${cat.fileCount})",
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    Text(
                                        text = formatByteSize(cat.sizeBytes),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    ) {
                        Text(
                            text = stringResource(R.string.storage_no_files),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            }

            if (storage.largestFiles.isNotEmpty()) {
                item {
                    Text(
                        text = stringResource(R.string.storage_largest_title),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                items(storage.largestFiles, key = { it.id }) { file ->
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = file.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatByteSize(file.sizeBytes),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = { onOpenFile(file) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = stringResource(R.string.action_open)
                                )
                            }
                            IconButton(
                                onClick = { pendingDelete = file },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Delete,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = StatusDanger
                                )
                            }
                        }
                    }
                }
            }

            item {
                AdBannerSlot(
                    adManager = adManager,
                    consentMode = adConsentMode,
                    suppressDuringOperation = uiState.isStorageAnalyzing
                )
            }
        }
    }
}

private fun categoryLabelRes(type: StorageCategoryType): Int = when (type) {
    StorageCategoryType.IMAGES -> R.string.storage_cat_images
    StorageCategoryType.VIDEOS -> R.string.storage_cat_videos
    StorageCategoryType.AUDIO -> R.string.storage_cat_audio
    StorageCategoryType.DOCUMENTS -> R.string.storage_cat_docs
    StorageCategoryType.APKS -> R.string.storage_cat_apks
    StorageCategoryType.CACHE -> R.string.storage_cat_cache
    StorageCategoryType.OTHER -> R.string.storage_cat_other
}
