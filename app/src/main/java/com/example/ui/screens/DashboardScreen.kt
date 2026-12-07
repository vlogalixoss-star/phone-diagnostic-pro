package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ads.AdBannerSlot
import com.example.ads.AdManager
import com.example.data.local.ScanHistoryEntity
import com.example.data.model.AdConsentMode
import com.example.data.model.formatByteSize
import com.example.ui.components.StorageRingGauge
import com.example.ui.navigation.SpeedCleanRoute
import com.example.ui.theme.ChartPurple
import com.example.ui.theme.StatusInfo
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.MainScannerUiState

@Composable
fun DashboardScreen(
    uiState: MainScannerUiState,
    lastCleanup: ScanHistoryEntity?,
    lastSecurityScan: ScanHistoryEntity?,
    adManager: AdManager,
    adConsentMode: AdConsentMode,
    hasAuthorizedFolders: Boolean,
    onAuthorizeFolder: (android.net.Uri) -> Unit,
    onRunFullScan: () -> Unit,
    onNavigate: (SpeedCleanRoute) -> Unit,
    modifier: Modifier = Modifier
) {
    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) onAuthorizeFolder(uri)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header + Settings button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.dashboard_title),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.dashboard_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onNavigate(SpeedCleanRoute.Settings) },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("open_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = stringResource(R.string.nav_settings)
                        )
                    }
                }
            }

            // Hero Storage + Comprehensive Check Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_security_hero_1796088246232),
                            contentDescription = null,
                            modifier = Modifier.matchParentSize(),
                            contentScale = ContentScale.Crop,
                            alpha = 0.25f
                        )
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                                            MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                StorageRingGauge(
                                    progress = uiState.storageOverview.usagePercent,
                                    usedLabel = stringResource(R.string.storage_used_label),
                                    freeLabel = formatByteSize(uiState.storageOverview.availableBytes)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    MetricStatRow(
                                        label = stringResource(R.string.storage_total_label),
                                        value = formatByteSize(uiState.storageOverview.totalBytes)
                                    )
                                    MetricStatRow(
                                        label = stringResource(R.string.storage_used_label),
                                        value = formatByteSize(uiState.storageOverview.usedBytes)
                                    )
                                    MetricStatRow(
                                        label = stringResource(R.string.storage_free_label),
                                        value = formatByteSize(uiState.storageOverview.availableBytes),
                                        highlight = true
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            Button(
                                onClick = {
                                    if (hasAuthorizedFolders) onRunFullScan()
                                    else folderPicker.launch(null)
                                },
                                enabled = !uiState.isFullScanning,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("full_scan_button"),
                                shape = MaterialTheme.shapes.medium
                            ) {
                                if (uiState.isFullScanning) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(stringResource(R.string.btn_scanning))
                                } else {
                                    Icon(Icons.Filled.CleaningServices, contentDescription = null)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        stringResource(
                                            if (hasAuthorizedFolders) R.string.btn_full_scan
                                            else R.string.saf_pick_folder
                                        )
                                    )
                                }
                            }
                            if (!hasAuthorizedFolders) {
                                Text(
                                    text = stringResource(R.string.saf_no_folders),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(top = 10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // RAM Status Card
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigate(SpeedCleanRoute.PhoneBooster) }
                        .testTag("ram_status_card"),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Filled.Memory,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.ram_status_title),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Text(
                                text = "${(uiState.memoryStatus.ramUsagePercent * 100).toInt()}%",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (uiState.memoryStatus.isLowMemory) StatusWarning else MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { uiState.memoryStatus.ramUsagePercent },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape),
                            color = if (uiState.memoryStatus.isLowMemory) StatusWarning else MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.ram_available_format,
                                    formatByteSize(uiState.memoryStatus.availableRamBytes),
                                    formatByteSize(uiState.memoryStatus.totalRamBytes)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = stringResource(
                                    if (uiState.memoryStatus.isLowMemory) R.string.ram_low_warning else R.string.ram_healthy
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (uiState.memoryStatus.isLowMemory) StatusWarning else StatusSafe
                            )
                        }
                    }
                }
            }

            // Last Cleanup & Last Security Scan Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatusSummaryMiniCard(
                        title = stringResource(R.string.last_cleanup_title),
                        value = if (lastCleanup == null) {
                            stringResource(R.string.last_cleanup_never)
                        } else {
                            stringResource(
                                R.string.last_cleanup_summary,
                                formatByteSize(lastCleanup.bytesFreed),
                                lastCleanup.itemsActed
                            )
                        },
                        icon = Icons.Filled.CleaningServices,
                        accentColor = StatusSafe,
                        onClick = { onNavigate(SpeedCleanRoute.JunkCleaner) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("last_cleanup_card")
                    )

                    StatusSummaryMiniCard(
                        title = stringResource(R.string.last_scan_title),
                        value = when {
                            lastSecurityScan == null -> stringResource(R.string.last_scan_never)
                            lastSecurityScan.flaggedCount == 0 -> stringResource(
                                R.string.last_scan_safe,
                                lastSecurityScan.itemsChecked
                            )
                            else -> stringResource(
                                R.string.last_scan_alerts,
                                lastSecurityScan.itemsChecked,
                                lastSecurityScan.flaggedCount
                            )
                        },
                        icon = Icons.Filled.Security,
                        accentColor = if ((lastSecurityScan?.flaggedCount ?: 0) > 0) StatusWarning else StatusInfo,
                        onClick = { onNavigate(SpeedCleanRoute.SecurityScanner) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("last_security_card")
                    )
                }
            }

            // Quick Tools Grid
            item {
                Text(
                    text = stringResource(R.string.quick_tools_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ToolGridCard(
                            title = stringResource(R.string.tool_junk_title),
                            subtitle = stringResource(R.string.tool_junk_desc),
                            icon = Icons.Filled.CleaningServices,
                            accent = StatusSafe,
                            onClick = { onNavigate(SpeedCleanRoute.JunkCleaner) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tool_junk_card")
                        )
                        ToolGridCard(
                            title = stringResource(R.string.tool_video_title),
                            subtitle = stringResource(R.string.tool_video_desc),
                            icon = Icons.Filled.VideoFile,
                            accent = ChartPurple,
                            onClick = { onNavigate(SpeedCleanRoute.VideoCleaner) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tool_video_card")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ToolGridCard(
                            title = stringResource(R.string.tool_booster_title),
                            subtitle = stringResource(R.string.tool_booster_desc),
                            icon = Icons.Filled.Bolt,
                            accent = StatusWarning,
                            onClick = { onNavigate(SpeedCleanRoute.PhoneBooster) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tool_booster_card")
                        )
                        ToolGridCard(
                            title = stringResource(R.string.tool_security_title),
                            subtitle = stringResource(R.string.tool_security_desc),
                            icon = Icons.Filled.Security,
                            accent = StatusInfo,
                            onClick = { onNavigate(SpeedCleanRoute.SecurityScanner) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tool_security_card")
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        ToolGridCard(
                            title = stringResource(R.string.tool_storage_title),
                            subtitle = stringResource(R.string.tool_storage_desc),
                            icon = Icons.Filled.PieChart,
                            accent = MaterialTheme.colorScheme.primary,
                            onClick = { onNavigate(SpeedCleanRoute.StorageAnalyzer) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tool_storage_card")
                        )
                        ToolGridCard(
                            title = stringResource(R.string.tool_files_title),
                            subtitle = stringResource(R.string.tool_files_desc),
                            icon = Icons.Filled.FolderOpen,
                            accent = MaterialTheme.colorScheme.secondary,
                            onClick = { onNavigate(SpeedCleanRoute.FileManager) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tool_files_card")
                        )
                    }
                }
            }

            // AdBannerSlot (never shown during active scanning)
            item {
                AnimatedVisibility(visible = !uiState.isFullScanning && !uiState.isCleaning) {
                    AdBannerSlot(
                        adManager = adManager,
                        consentMode = adConsentMode,
                        suppressDuringOperation = uiState.isFullScanning || uiState.isCleaning
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricStatRow(
    label: String,
    value: String,
    highlight: Boolean = false
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (highlight) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun StatusSummaryMiniCard(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        ),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ToolGridCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        tonalElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
