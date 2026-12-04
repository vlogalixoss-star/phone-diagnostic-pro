package com.example.ui.screens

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
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.outlined.BatterySaver
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ads.AdBannerSlot
import com.example.ads.AdManager
import com.example.data.model.AdConsentMode
import com.example.data.model.formatByteSize
import com.example.ui.components.PolicyNoticeBanner
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.MainScannerUiState

@Composable
fun PhoneBoosterScreen(
    uiState: MainScannerUiState,
    adManager: AdManager,
    adConsentMode: AdConsentMode,
    onOptimizeAppBuffers: () -> Unit,
    onOpenAppsSettings: () -> Unit,
    onOpenStorageSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val mem = uiState.memoryStatus
    val heapProgress = (mem.appHeapUsedBytes.toFloat() / mem.appHeapMaxBytes.toFloat()).coerceIn(0f, 1f)
    val lowStorage = uiState.storageOverview.freePercent < 0.15f

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.booster_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            item {
                PolicyNoticeBanner(text = stringResource(R.string.booster_honest_note))
            }

            // Real System RAM Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Memory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.booster_ram_card), style = MaterialTheme.typography.titleMedium)
                            }
                            Text(
                                text = "${(mem.ramUsagePercent * 100).toInt()}%",
                                fontWeight = FontWeight.Bold,
                                color = if (mem.isLowMemory) StatusWarning else MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { mem.ramUsagePercent },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(
                                R.string.ram_available_format,
                                formatByteSize(mem.availableRamBytes),
                                formatByteSize(mem.totalRamBytes)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // App Heap & Storage Health
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(stringResource(R.string.booster_app_heap), style = MaterialTheme.typography.labelLarge)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${formatByteSize(mem.appHeapUsedBytes)} / ${formatByteSize(mem.appHeapMaxBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { heapProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape)
                            )
                        }
                    }

                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(stringResource(R.string.booster_storage_health), style = MaterialTheme.typography.labelLarge)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = formatByteSize(uiState.storageOverview.availableBytes),
                                style = MaterialTheme.typography.bodySmall,
                                color = if (lowStorage) StatusWarning else StatusSafe,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { uiState.storageOverview.usagePercent },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = if (lowStorage) StatusWarning else StatusSafe
                            )
                        }
                    }
                }
            }

            // Optimize App Buffers Button + Outcome
            item {
                Button(
                    onClick = onOptimizeAppBuffers,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("booster_optimize_button")
                ) {
                    Icon(Icons.Filled.Bolt, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.booster_optimize_btn))
                }
            }

            uiState.lastOptimizeBytes?.let { freed ->
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = StatusSafe.copy(alpha = 0.14f))) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = StatusSafe)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = stringResource(R.string.booster_optimized_msg, formatByteSize(freed)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = StatusSafe,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Official System Controls
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenAppsSettings,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_apps_settings_button")
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.booster_open_apps_settings), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenStorageSettings,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_storage_settings_button")
                    ) {
                        Icon(Icons.Filled.Storage, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.booster_open_storage_settings), maxLines = 1)
                    }
                }
            }

            // Actionable Tips
            item {
                Text(
                    text = stringResource(R.string.booster_tips_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (lowStorage) {
                item {
                    RecommendationCard(
                        icon = Icons.Filled.Storage,
                        title = stringResource(R.string.booster_tip_low_storage_title),
                        body = stringResource(R.string.booster_tip_low_storage_desc),
                        isAlert = true
                    )
                }
            }

            if (mem.isLowMemory || mem.ramUsagePercent > 0.82f) {
                item {
                    RecommendationCard(
                        icon = Icons.Filled.Memory,
                        title = stringResource(R.string.booster_tip_high_ram_title),
                        body = stringResource(R.string.booster_tip_high_ram_desc),
                        isAlert = true
                    )
                }
            } else {
                item {
                    RecommendationCard(
                        icon = Icons.Outlined.Lightbulb,
                        title = stringResource(R.string.booster_tip_healthy_title),
                        body = stringResource(R.string.booster_tip_healthy_desc),
                        isAlert = false
                    )
                }
            }

            item {
                RecommendationCard(
                    icon = Icons.Outlined.BatterySaver,
                    title = stringResource(R.string.booster_tip_battery_title),
                    body = stringResource(R.string.booster_tip_battery_desc),
                    isAlert = false
                )
            }

            item {
                AdBannerSlot(
                    adManager = adManager,
                    consentMode = adConsentMode,
                    suppressDuringOperation = false
                )
            }
        }
    }
}

@Composable
private fun RecommendationCard(
    icon: ImageVector,
    title: String,
    body: String,
    isAlert: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isAlert) {
                StatusWarning.copy(alpha = 0.12f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            }
        )
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (isAlert) StatusWarning else MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    body,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
