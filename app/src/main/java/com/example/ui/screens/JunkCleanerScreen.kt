package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ads.AdBannerSlot
import com.example.ads.AdManager
import com.example.data.model.AdConsentMode
import com.example.findActivity
import com.example.data.model.AuthorizedFolder
import com.example.data.model.JunkCategory
import com.example.data.model.formatByteSize
import com.example.ui.components.CleanableFileRow
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.PolicyNoticeBanner
import com.example.ui.components.SafAuthorizeCard
import com.example.ui.theme.StatusSafe
import com.example.ui.viewmodel.MainScannerUiState

@Composable
fun JunkCleanerScreen(
    uiState: MainScannerUiState,
    authorizedFolders: List<AuthorizedFolder>,
    adManager: AdManager,
    adConsentMode: AdConsentMode,
    onAuthorizeFolder: (android.net.Uri) -> Unit,
    onScanJunk: () -> Unit,
    onToggleItem: (String) -> Unit,
    onSelectCategory: (JunkCategory, Boolean) -> Unit,
    onCleanSelected: (Activity?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var showConfirmDialog by remember { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            // The ViewModel saves the persistable permission before starting the scan.
            onAuthorizeFolder(uri)
        }
    }

    val selectedItems = remember(uiState.junkFiles) { uiState.junkFiles.filter { it.isSelected } }
    val selectedBytes = remember(selectedItems) { selectedItems.sumOf { it.sizeBytes } }

    if (showConfirmDialog && selectedItems.isNotEmpty()) {
        ConfirmDeleteDialog(
            count = selectedItems.size,
            totalBytes = selectedBytes,
            onConfirm = {
                showConfirmDialog = false
                onCleanSelected(activity)
            },
            onDismiss = { showConfirmDialog = false }
        )
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
        ) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text(
                        text = stringResource(R.string.junk_title),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                item {
                    PolicyNoticeBanner(text = stringResource(R.string.junk_personal_notice))
                }

                item {
                    SafAuthorizeCard(
                        authorizedFolders = authorizedFolders,
                        onPickFolderClick = { folderPicker.launch(null) }
                    )
                }

                item {
                    Button(
                        onClick = {
                            if (authorizedFolders.isEmpty()) folderPicker.launch(null)
                            else onScanJunk()
                        },
                        enabled = !uiState.isJunkScanning && !uiState.isCleaning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("junk_scan_button")
                    ) {
                        if (uiState.isJunkScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.btn_scanning))
                        } else {
                            Icon(Icons.Filled.CleaningServices, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                stringResource(
                                    if (authorizedFolders.isEmpty()) R.string.saf_pick_folder
                                    else R.string.junk_scan_btn
                                )
                            )
                        }
                    }
                }

                uiState.lastJunkOutcome?.let { outcome ->
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = StatusSafe.copy(alpha = 0.14f)),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusSafe)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(
                                        R.string.junk_freed_banner,
                                        formatByteSize(outcome.bytesFreed),
                                        outcome.itemsDeleted
                                    ),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = StatusSafe
                                )
                            }
                        }
                    }
                }

                if (uiState.junkFiles.isEmpty() && !uiState.isJunkScanning) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        ) {
                            Text(
                                text = stringResource(R.string.junk_empty_state),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    val grouped = uiState.junkFiles.groupBy { it.category }
                    val order = listOf(
                        JunkCategory.APP_CACHE,
                        JunkCategory.TEMP_RESIDUAL,
                        JunkCategory.DUPLICATE,
                        JunkCategory.LARGE_OLD
                    )
                    order.forEach { cat ->
                        val catItems = grouped[cat].orEmpty()
                        if (catItems.isNotEmpty()) {
                            item {
                                val titleRes = when (cat) {
                                    JunkCategory.APP_CACHE -> R.string.junk_cat_app_cache
                                    JunkCategory.TEMP_RESIDUAL -> R.string.junk_cat_temp
                                    JunkCategory.LARGE_OLD -> R.string.junk_cat_large_old
                                    JunkCategory.DUPLICATE -> R.string.junk_cat_duplicates
                                    else -> R.string.junk_cat_temp
                                }
                                val allSelected = catItems.all { it.isSelected }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${stringResource(titleRes)} (${catItems.size})",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    TextButton(onClick = { onSelectCategory(cat, !allSelected) }) {
                                        Text(
                                            stringResource(
                                                if (allSelected) R.string.action_clear_selection else R.string.action_select_all
                                            )
                                        )
                                    }
                                }
                            }
                            items(catItems, key = { it.id }) { item ->
                                CleanableFileRow(
                                    item = item,
                                    onToggle = { onToggleItem(item.id) }
                                )
                            }
                        }
                    }
                }

                item {
                    AnimatedVisibility(visible = !uiState.isJunkScanning && !uiState.isCleaning) {
                        AdBannerSlot(
                            adManager = adManager,
                            consentMode = adConsentMode,
                            suppressDuringOperation = uiState.isJunkScanning || uiState.isCleaning
                        )
                    }
                }
            }

            if (selectedItems.isNotEmpty()) {
                Surface(
                    tonalElevation = 4.dp,
                    shadowElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = { showConfirmDialog = true },
                        enabled = !uiState.isCleaning,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .height(50.dp)
                            .testTag("junk_clean_selected_button")
                    ) {
                        if (uiState.isCleaning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.junk_clean_btn, formatByteSize(selectedBytes)))
                        }
                    }
                }
            }
        }
    }
}
