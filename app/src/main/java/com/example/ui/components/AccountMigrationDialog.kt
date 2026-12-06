package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AccountMigrationPayload
import com.example.util.rememberAppStrings

@Immutable
data class MigrationProgressState(
    val isRunning: Boolean = false,
    val completedOps: Int = 0,
    val totalOps: Int = 0,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountMigrationDialog(
    sourceEmail: String?,
    sourceName: String?,
    bankCount: Int,
    transactionCount: Int,
    mealCount: Int,
    bajarCount: Int,
    transferCount: Int,
    customCategoryCount: Int,
    isPickingTargetAccount: Boolean,
    isFileBusy: Boolean,
    onDismiss: () -> Unit,
    onChooseTargetGmail: (overwriteExisting: Boolean) -> Unit,
    onExportBackupFile: () -> Unit,
    onImportBackupFile: () -> Unit,
) {
    val strings = rememberAppStrings()
    var overwriteExisting by remember { mutableStateOf(false) }
    val totalRecords = bankCount + transactionCount + mealCount + bajarCount + transferCount
    val canMigrateOut = totalRecords > 0 || customCategoryCount > 0

    AdaptiveModalDialog(
        onDismissRequest = {
            if (!isPickingTargetAccount && !isFileBusy) onDismiss()
        },
        maxWidth = 520.dp,
        maxHeightFraction = 0.88f,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .background(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(12.dp)
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = strings.migrateDialogTitle,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        content = {
            // Current Source Account Card
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(
                        text = strings.migrateSourceAccountLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            val displayName = sourceName?.takeIf { it.isNotBlank() }
                            if (displayName != null && displayName != sourceEmail) {
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = sourceEmail?.takeIf { it.isNotBlank() } ?: (displayName ?: "Signed-in Google Account"),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    MigrationCountBadgeRow(
                        bankCount = bankCount,
                        transactionCount = transactionCount,
                        mealCount = mealCount,
                        bajarCount = bajarCount,
                        transferCount = transferCount,
                        customCategoryCount = customCategoryCount
                    )
                }
            }

            // Direct In-App Gmail Switch & Copy
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Text(
                        text = "Direct Gmail-to-Gmail Migration",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Pick another Gmail account on this device to copy all your data safely. Your current account keeps its data untouched as a backup.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        InstantChoiceChip(
                            selected = !overwriteExisting,
                            label = strings.migrateSkipExistingMode,
                            onClick = { overwriteExisting = false }
                        )
                        InstantChoiceChip(
                            selected = overwriteExisting,
                            label = strings.migrateOverwriteMode,
                            onClick = { overwriteExisting = true }
                        )
                    }

                    Button(
                        onClick = { onChooseTargetGmail(overwriteExisting) },
                        enabled = canMigrateOut && !isPickingTargetAccount && !isFileBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("migration_choose_target_gmail_button")
                    ) {
                        if (isPickingTargetAccount) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Opening Google Account Picker...")
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(strings.migrateTargetGmailButton)
                        }
                    }
                    if (!canMigrateOut) {
                        Text(
                            text = "No entries or categories to migrate from this account yet. You can still import a backup file below.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

            // Cross-Device Backup File Option
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Backup File Transfer (Another Phone / Manual)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onExportBackupFile,
                        enabled = canMigrateOut && !isPickingTargetAccount && !isFileBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("migration_export_backup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudUpload,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.migrateExportBackupButton,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = onImportBackupFile,
                        enabled = !isPickingTargetAccount && !isFileBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("migration_import_backup_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.migrateImportBackupButton,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        },
        buttons = {
            TextButton(
                onClick = onDismiss,
                enabled = !isPickingTargetAccount && !isFileBusy
            ) {
                Text(strings.closeLabel)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PendingMigrationConfirmDialog(
    payload: AccountMigrationPayload,
    targetEmail: String?,
    targetName: String?,
    initialOverwrite: Boolean,
    progress: MigrationProgressState,
    onConfirmMigrate: (overwriteExisting: Boolean) -> Unit,
    onCancel: () -> Unit,
) {
    val strings = rememberAppStrings()
    var overwriteExisting by remember(initialOverwrite) { mutableStateOf(initialOverwrite) }
    val targetLabel = targetEmail?.takeIf { it.isNotBlank() }
        ?: targetName?.takeIf { it.isNotBlank() }
        ?: "Current Account"

    AdaptiveModalDialog(
        onDismissRequest = {
            if (!progress.isRunning) onCancel()
        },
        maxWidth = 520.dp,
        maxHeightFraction = 0.85f,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .background(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp)
                        )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Text(
                    text = strings.migratePendingTitle,
                    style = MaterialTheme.typography.titleLarge
                )
            }
        },
        content = {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "From",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = payload.sourceDisplayLabel,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Into",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = targetLabel,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    MigrationCountBadgeRow(
                        bankCount = payload.banks.size,
                        transactionCount = payload.transactions.size,
                        mealCount = payload.meals.size,
                        bajarCount = payload.bajar.size,
                        transferCount = payload.transfers.size,
                        customCategoryCount = payload.customCategories.size
                    )
                }
            }

            if (progress.isRunning) {
                val fraction = if (progress.totalOps > 0) {
                    (progress.completedOps.toFloat() / progress.totalOps.toFloat()).coerceIn(0f, 1f)
                } else 0f
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (progress.totalOps > 0) {
                        LinearProgressIndicator(
                            progress = { fraction },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Copying records: ${progress.completedOps} / ${progress.totalOps}...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            text = "Preparing account migration...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Text(
                    text = "If matching records already exist in this account:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InstantChoiceChip(
                        selected = !overwriteExisting,
                        label = strings.migrateSkipExistingMode,
                        onClick = { overwriteExisting = false }
                    )
                    InstantChoiceChip(
                        selected = overwriteExisting,
                        label = strings.migrateOverwriteMode,
                        onClick = { overwriteExisting = true }
                    )
                }
            }
        },
        buttons = {
            TextButton(
                onClick = onCancel,
                enabled = !progress.isRunning
            ) {
                Text(strings.cancelLabel)
            }
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = { onConfirmMigrate(overwriteExisting) },
                enabled = !progress.isRunning,
                modifier = Modifier.testTag("confirm_migrate_now_button")
            ) {
                if (progress.isRunning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Migrating...")
                } else {
                    Text(strings.migrateNowButton)
                }
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MigrationCountBadgeRow(
    bankCount: Int,
    transactionCount: Int,
    mealCount: Int,
    bajarCount: Int,
    transferCount: Int,
    customCategoryCount: Int,
) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        CountChip("$bankCount Banks")
        CountChip("$transactionCount Income/Exp")
        CountChip("$mealCount Meals")
        CountChip("$bajarCount Bajar")
        CountChip("$transferCount Transfers")
        if (customCategoryCount > 0) {
            CountChip("$customCategoryCount Categories")
        }
    }
}

@Composable
private fun CountChip(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(999.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}
