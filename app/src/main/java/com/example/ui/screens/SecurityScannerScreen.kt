package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GppBad
import androidx.compose.material.icons.filled.GppMaybe
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.example.ads.AdBannerSlot
import com.example.ads.AdManager
import com.example.data.model.AdConsentMode
import com.example.data.model.AuthorizedFolder
import com.example.data.model.SecurityFinding
import com.example.data.model.SecurityReasonKey
import com.example.data.model.SecurityStatus
import com.example.data.model.formatByteSize
import com.example.ui.components.ConfirmDeleteDialog
import com.example.ui.components.PolicyNoticeBanner
import com.example.ui.components.SafAuthorizeCard
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSafe
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.MainScannerUiState

@Composable
fun SecurityScannerScreen(
    uiState: MainScannerUiState,
    authorizedFolders: List<AuthorizedFolder>,
    adManager: AdManager,
    adConsentMode: AdConsentMode,
    onAuthorizeFolder: (android.net.Uri) -> Unit,
    onScanFolders: () -> Unit,
    onInspectFiles: (List<android.net.Uri>) -> Unit,
    onDeleteFinding: (SecurityFinding) -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingDelete by remember { mutableStateOf<SecurityFinding?>(null) }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            onAuthorizeFolder(uri)
            onScanFolders()
        }
    }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            onInspectFiles(uris)
        }
    }

    pendingDelete?.let { finding ->
        ConfirmDeleteDialog(
            count = 1,
            totalBytes = finding.sizeBytes,
            onConfirm = {
                onDeleteFinding(finding)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }

    val safeCount = uiState.securityFindings.count { it.status == SecurityStatus.SAFE }
    val reviewCount = uiState.securityFindings.count { it.status == SecurityStatus.REVIEW }
    val suspiciousCount = uiState.securityFindings.count { it.status == SecurityStatus.SUSPICIOUS }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.security_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            item {
                PolicyNoticeBanner(text = stringResource(R.string.security_disclaimer))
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
                        onClick = onScanFolders,
                        enabled = !uiState.isSecurityScanning,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("security_scan_folders_button")
                    ) {
                        if (uiState.isSecurityScanning) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.Filled.Security, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.security_scan_folders), maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = { filePicker.launch(arrayOf("*/*")) },
                        enabled = !uiState.isSecurityScanning,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("security_pick_apk_button")
                    ) {
                        Text(stringResource(R.string.security_scan_apk), maxLines = 1)
                    }
                }
            }

            if (uiState.securityFindings.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = stringResource(R.string.security_report_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ReportBadge(
                                    label = stringResource(R.string.security_status_safe),
                                    count = safeCount,
                                    color = StatusSafe,
                                    modifier = Modifier.weight(1f)
                                )
                                ReportBadge(
                                    label = stringResource(R.string.security_status_review),
                                    count = reviewCount,
                                    color = StatusWarning,
                                    modifier = Modifier.weight(1f)
                                )
                                ReportBadge(
                                    label = stringResource(R.string.security_status_suspicious),
                                    count = suspiciousCount,
                                    color = StatusDanger,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                items(uiState.securityFindings, key = { it.id }) { finding ->
                    SecurityFindingCard(
                        finding = finding,
                        onDeleteClick = { pendingDelete = finding }
                    )
                }
            } else if (!uiState.isSecurityScanning) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    ) {
                        Text(
                            text = stringResource(R.string.security_empty_state),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            }

            item {
                AnimatedVisibility(visible = !uiState.isSecurityScanning) {
                    AdBannerSlot(
                        adManager = adManager,
                        consentMode = adConsentMode,
                        suppressDuringOperation = uiState.isSecurityScanning
                    )
                }
            }
        }
    }
}

@Composable
private fun ReportBadge(
    label: String,
    count: Int,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.14f),
        shape = MaterialTheme.shapes.small
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count.toString(),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = color
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SecurityFindingCard(
    finding: SecurityFinding,
    onDeleteClick: () -> Unit
) {
    var expanded by remember { mutableStateOf(finding.status != SecurityStatus.SAFE) }

    val (statusColor, statusIcon, statusLabelRes) = when (finding.status) {
        SecurityStatus.SAFE -> Triple(StatusSafe, Icons.Filled.VerifiedUser, R.string.security_status_safe)
        SecurityStatus.REVIEW -> Triple(StatusWarning, Icons.Filled.GppMaybe, R.string.security_status_review)
        SecurityStatus.SUSPICIOUS -> Triple(StatusDanger, Icons.Filled.GppBad, R.string.security_status_suspicious)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .testTag("security_finding_${finding.id}"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(statusColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(statusIcon, contentDescription = null, tint = statusColor, modifier = Modifier.size(20.dp))
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = finding.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(statusLabelRes),
                            style = MaterialTheme.typography.labelMedium,
                            color = statusColor,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = " • ${formatByteSize(finding.sizeBytes)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (finding.status != SecurityStatus.SAFE) {
                    IconButton(
                        onClick = onDeleteClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("delete_finding_${finding.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = StatusDanger
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = stringResource(R.string.action_details)
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    finding.reasons.forEach { reason ->
                        Text(
                            text = "• ${stringResource(reasonToStringRes(reason))}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    finding.apkInfo?.let { apk ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.security_apk_package, apk.packageName),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = stringResource(
                                        R.string.security_apk_version,
                                        apk.versionName,
                                        apk.minSdk,
                                        apk.targetSdk
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = stringResource(
                                        R.string.security_apk_permissions,
                                        apk.requestedPermissions.size
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                                if (apk.riskyPermissions.isNotEmpty()) {
                                    Text(
                                        text = apk.riskyPermissions.joinToString("\n") {
                                            it.substringAfterLast('.')
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = StatusWarning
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

private fun reasonToStringRes(reason: SecurityReasonKey): Int = when (reason) {
    SecurityReasonKey.NONE -> R.string.security_reason_none
    SecurityReasonKey.DANGEROUS_EXTENSION -> R.string.security_reason_dangerous_ext
    SecurityReasonKey.DOUBLE_EXTENSION -> R.string.security_reason_double_ext
    SecurityReasonKey.MAGIC_MISMATCH -> R.string.security_reason_magic_mismatch
    SecurityReasonKey.APK_UNTRUSTED_SOURCE -> R.string.security_reason_apk_untrusted
    SecurityReasonKey.APK_ACCESSIBILITY_OVERLAY -> R.string.security_reason_apk_accessibility
    SecurityReasonKey.APK_SMS_INTERNET -> R.string.security_reason_apk_sms_net
    SecurityReasonKey.APK_INSTALL_PACKAGES -> R.string.security_reason_apk_installer
    SecurityReasonKey.APK_HIGH_RISK_BACKGROUND -> R.string.security_reason_apk_hidden_exec
    SecurityReasonKey.APK_PARSE_FAILURE -> R.string.security_reason_apk_parse_fail
}
