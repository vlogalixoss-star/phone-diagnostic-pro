package com.example.ui.screens

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
fun VideoCleanerScreen(
    uiState: MainScannerUiState,
    authorizedFolders: List<AuthorizedFolder>,
    adManager: AdManager,
    adConsentMode: AdConsentMode,
    onAuthorizeFolder: (android.net.Uri) -> Unit,
    onScanVideos: (List<android.net.Uri>) -> Unit,
    onToggleVideo: (String) -> Unit,
    onCleanVideos: (Activity?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    var showConfirm by remember { mutableStateOf(false) }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            // The ViewModel persists access and then runs a comprehensive scan.
            onAuthorizeFolder(uri)
        }
    }

    // Zero-permission Photo Picker for inspecting large video clips cleanly per Google Play Policy
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 25)
    ) { uris ->
        if (uris.isNotEmpty()) {
            onScanVideos(uris)
        }
    }

    val selected = remember(uiState.videoFiles) { uiState.videoFiles.filter { it.isSelected } }
    val selectedBytes = remember(selected) { selected.sumOf { it.sizeBytes } }

    if (showConfirm && selected.isNotEmpty()) {
        ConfirmDeleteDialog(
            count = selected.size,
            totalBytes = selectedBytes,
            onConfirm = {
                showConfirm = false
                onCleanVideos(activity)
            },
            onDismiss = { showConfirm = false }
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
                        text = stringResource(R.string.video_title),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                item {
                    PolicyNoticeBanner(text = stringResource(R.string.video_policy_notice))
                }

                item {
                    SafAuthorizeCard(
                        authorizedFolders = authorizedFolders,
                        onPickFolderClick = { folderPicker.launch(null) }
                    )
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (authorizedFolders.isEmpty()) folderPicker.launch(null)
                                else onScanVideos(emptyList())
                            },
                            enabled = !uiState.isVideoScanning && !uiState.isCleaning,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("video_scan_button")
                        ) {
                            if (uiState.isVideoScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Icon(Icons.Filled.VideoFile, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    stringResource(
                                        if (authorizedFolders.isEmpty()) R.string.saf_pick_folder
                                        else R.string.video_scan_btn
                                    )
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                videoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("video_photo_picker_button")
                        ) {
                            Text(stringResource(R.string.saf_pick_videos))
                        }
                    }
                }

                uiState.lastVideoOutcome?.let { outcome ->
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

                if (uiState.videoFiles.isEmpty() && !uiState.isVideoScanning) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        ) {
                            Text(
                                text = stringResource(R.string.video_empty_state),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(20.dp)
                            )
                        }
                    }
                } else {
                    val tempVideos = uiState.videoFiles.filter { it.category == JunkCategory.VIDEO_TEMP }
                    val largeVideos = uiState.videoFiles.filter { it.category == JunkCategory.VIDEO_LARGE }

                    if (tempVideos.isNotEmpty()) {
                        item {
                            Text(
                                text = "${stringResource(R.string.video_cat_temp)} (${tempVideos.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(tempVideos, key = { it.id }) { item ->
                            CleanableFileRow(item = item, onToggle = { onToggleVideo(item.id) })
                        }
                    }

                    if (largeVideos.isNotEmpty()) {
                        item {
                            Text(
                                text = "${stringResource(R.string.video_cat_large)} (${largeVideos.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        items(largeVideos, key = { it.id }) { item ->
                            CleanableFileRow(item = item, onToggle = { onToggleVideo(item.id) })
                        }
                    }
                }

                item {
                    AnimatedVisibility(visible = !uiState.isVideoScanning && !uiState.isCleaning) {
                        AdBannerSlot(
                            adManager = adManager,
                            consentMode = adConsentMode,
                            suppressDuringOperation = uiState.isVideoScanning || uiState.isCleaning
                        )
                    }
                }
            }

            if (selected.isNotEmpty()) {
                Surface(tonalElevation = 4.dp, shadowElevation = 6.dp, modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { showConfirm = true },
                        enabled = !uiState.isCleaning,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                            .height(50.dp)
                            .testTag("video_clean_selected_button")
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.junk_clean_btn, formatByteSize(selectedBytes)))
                    }
                }
            }
        }
    }
}
