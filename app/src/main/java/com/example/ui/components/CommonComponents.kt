package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DisplayMode
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.GoogleSheetsSyncRepository
import com.example.data.SheetsSyncConfig
import com.example.model.BankAccount
import com.example.model.BankAccountType
import com.example.model.BankSummary
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.bankAccentColors
import com.example.util.DateUtils
import com.example.util.LocalAppLanguage
import com.example.util.rememberAppStrings
import kotlinx.coroutines.delay

val LocalAppSnackbarHostState = staticCompositionLocalOf<SnackbarHostState?> { null }

/**
 * Floating save/status notification that measures [WindowInsets.ime] directly inside the layout
 * pass so it always sits cleanly above the soft keyboard when typing, or above the bottom bar
 * when the keyboard is closed, without recomposing during keyboard slide animations.
 */
@Composable
fun InstantFloatingSnackbarOverlay(
    hostState: SnackbarHostState,
    bottomBarClearanceDp: Dp = 0.dp,
    manageTimeout: Boolean = true,
    bannerTestTag: String = "instant_snackbar",
    modifier: Modifier = Modifier,
) {
    val current = hostState.currentSnackbarData ?: return
    if (manageTimeout) {
        LaunchedEffect(current) {
            val timeoutMillis = when (current.visuals.duration) {
                SnackbarDuration.Indefinite -> Long.MAX_VALUE
                SnackbarDuration.Long -> 3200L
                SnackbarDuration.Short -> 1800L
            }
            if (timeoutMillis < Long.MAX_VALUE) {
                delay(timeoutMillis)
                current.dismiss()
            }
        }
    }

    val message = current.visuals.message
    val lowerMsg = message.lowercase()
    val isError = lowerMsg.contains("fail") ||
        lowerMsg.contains("error") ||
        lowerMsg.contains("cannot") ||
        lowerMsg.contains("invalid") ||
        lowerMsg.contains("could not")

    val imeInsets = WindowInsets.ime
    val navInsets = WindowInsets.navigationBars
    val cutoutInsets = WindowInsets.displayCutout

    Layout(
        modifier = modifier.fillMaxSize(),
        content = {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
                tonalElevation = 0.dp,
                shadowElevation = 10.dp,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                ),
                modifier = Modifier
                    .widthIn(min = 180.dp, max = 560.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(
                        interactionSource = null,
                        indication = InstantPressIndication,
                        role = Role.Button,
                        onClick = { current.dismiss() }
                    )
                    .testTag(bannerTestTag)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Icon(
                        imageVector = if (isError) Icons.Rounded.ErrorOutline else Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = if (isError) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.inversePrimary
                        },
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.inverseOnSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    current.visuals.actionLabel?.let { actionLabel ->
                        TextButton(onClick = { current.performAction() }) {
                            Text(
                                text = actionLabel,
                                color = MaterialTheme.colorScheme.inversePrimary
                            )
                        }
                    }
                }
            }
        }
    ) { measurables, constraints ->
        val imeBottomPx = imeInsets.getBottom(this)
        val navBottomPx = navInsets.getBottom(this)
        val barPx = bottomBarClearanceDp.roundToPx()
        val marginPx = 10.dp.roundToPx()
        val bottomClearancePx = maxOf(imeBottomPx, navBottomPx + barPx) + marginPx
        val leftInsetPx = maxOf(
            navInsets.getLeft(this, layoutDirection),
            cutoutInsets.getLeft(this, layoutDirection)
        )
        val rightInsetPx = maxOf(
            navInsets.getRight(this, layoutDirection),
            cutoutInsets.getRight(this, layoutDirection)
        )
        val sideMarginPx = 16.dp.roundToPx()
        val maxBannerWidthPx = 560.dp.roundToPx()
        val availWidth = (constraints.maxWidth - leftInsetPx - rightInsetPx - sideMarginPx * 2)
            .coerceAtLeast(0)
        val bannerMaxWidth = minOf(availWidth, maxBannerWidthPx)
        val bannerMaxHeight = (constraints.maxHeight - bottomClearancePx - 16.dp.roundToPx())
            .coerceAtLeast(0)

        val placeable = measurables.firstOrNull()?.measure(
            Constraints(
                maxWidth = bannerMaxWidth,
                maxHeight = bannerMaxHeight
            )
        )

        layout(constraints.maxWidth, constraints.maxHeight) {
            if (placeable != null) {
                val contentWidth = (constraints.maxWidth - leftInsetPx - rightInsetPx).coerceAtLeast(0)
                val x = leftInsetPx + ((contentWidth - placeable.width) / 2).coerceAtLeast(0)
                val y = (constraints.maxHeight - bottomClearancePx - placeable.height)
                    .coerceAtLeast(16.dp.roundToPx())
                placeable.place(x, y)
            }
        }
    }
}

@Composable
fun MonthSelectorBar(
    yearMonth: String,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            IconButton(
                onClick = onPrevMonth,
                modifier = Modifier.testTag("prev_month_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                    contentDescription = "Previous month"
                )
            }
            Text(
                text = DateUtils.yearMonthToDisplay(yearMonth),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
            IconButton(
                onClick = onNextMonth,
                modifier = Modifier.testTag("next_month_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "Next month"
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerField(
    epochDay: Long,
    onDateSelected: (Long) -> Unit,
    label: String = "Date",
    modifier: Modifier = Modifier,
    testTag: String = "date_picker_field",
    dialogTitle: String = label,
) {
    var showPicker by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .clickable(role = Role.Button) { showPicker = true }
            .testTag(testTag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarToday,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = DateUtils.epochDayToDisplayDate(epochDay),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }

    if (showPicker) {
        val initialMillis = remember(epochDay, showPicker) { DateUtils.epochDayToUtcMillis(epochDay) }
        val state = rememberDatePickerState(
            initialSelectedDateMillis = initialMillis
        )
        LaunchedEffect(state.selectedDateMillis, state.displayMode) {
            val selected = state.selectedDateMillis
            if (state.displayMode == DisplayMode.Picker && selected != null && selected != initialMillis) {
                val pickedDay = DateUtils.utcMillisToEpochDay(selected)
                if (pickedDay != epochDay) {
                    onDateSelected(pickedDay)
                }
                showPicker = false
            }
        }
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        state.selectedDateMillis?.let { millis ->
                            onDateSelected(DateUtils.utcMillisToEpochDay(millis))
                        }
                        showPicker = false
                    }
                ) {
                    Text(rememberAppStrings().selectLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text(rememberAppStrings().cancelLabel)
                }
            }
        ) {
            DatePicker(
                state = state,
                modifier = Modifier.weight(1f, fill = false),
                title = {
                    Text(
                        text = dialogTitle,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.padding(start = 24.dp, end = 12.dp, top = 16.dp)
                    )
                }
            )
        }
    }
}

fun bankTypeIcon(accountType: String): ImageVector = when (BankAccountType.fromRaw(accountType)) {
    BankAccountType.BANK -> Icons.Rounded.AccountBalance
    BankAccountType.MFS -> Icons.Rounded.PhoneAndroid
    BankAccountType.CASH -> Icons.Rounded.AccountBalanceWallet
    BankAccountType.CARD -> Icons.Rounded.CreditCard
}

@Composable
fun BankSelectorStrip(
    bankSummaries: List<BankSummary>,
    selectedBankId: String?,
    onSelectBank: (BankAccount) -> Unit,
    onAddNewBank: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val strings = rememberAppStrings()
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = strings.selectBankWallet,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (bankSummaries.isNotEmpty()) {
                    Text(
                        text = if (selectedBankId == null) {
                            "No bank selected — will add to Category only"
                        } else {
                            "Tap selected bank again to deselect"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            TextButton(
                onClick = onAddNewBank,
                modifier = Modifier.testTag("inline_add_bank_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text(strings.newBank)
            }
        }

        if (bankSummaries.isEmpty()) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(role = Role.Button) { onAddNewBank() }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalance,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "No bank or wallet created yet. Tap here to add Cash, bKash, or your Bank.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        } else {
            val bankStripScroll = rememberScrollState()
            val silkyFling = rememberSilkyFlingBehavior()
            val cardShape = remember { RoundedCornerShape(16.dp) }
            val surfaceColor = MaterialTheme.colorScheme.surface
            val onSurfaceColor = MaterialTheme.colorScheme.onSurface
            val outlineVariantColor = MaterialTheme.colorScheme.outlineVariant
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(bankStripScroll, flingBehavior = silkyFling)
            ) {
                bankSummaries.forEach { summary ->
                    key(summary.bank.id) {
                        val isSelected = summary.bank.id == selectedBankId
                        val (accentStart, _) = bankAccentColors(summary.bank.accentColorKey)
                        Column(
                            modifier = Modifier
                                .width(156.dp)
                                .minimumInteractiveComponentSize()
                                .clip(cardShape)
                                .fastRoundedCard(
                                    backgroundColor = if (isSelected) accentStart else surfaceColor,
                                    borderColor = if (isSelected) accentStart else outlineVariantColor,
                                    cornerRadiusDp = 16.dp,
                                    borderWidthDp = if (isSelected) 2.dp else 1.dp,
                                )
                                .clickable(
                                    interactionSource = null,
                                    indication = InstantPressIndication,
                                    role = Role.Button,
                                ) { onSelectBank(summary.bank) }
                                .testTag("select_bank_${summary.bank.id}")
                                .padding(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = bankTypeIcon(summary.bank.accountType),
                                    contentDescription = summary.bank.accountType,
                                    tint = if (isSelected) Color.White else accentStart,
                                    modifier = Modifier.size(18.dp)
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Selected",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            FastText(
                                text = summary.bank.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isSelected) Color.White else onSurfaceColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            AutoFitAmountText(
                                text = DateUtils.formatMoney(summary.currentBalance),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isSelected) Color.White.copy(alpha = 0.95f) else accentStart,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddEditBankDialog(
    initialBank: BankAccount? = null,
    onDismiss: () -> Unit,
    onSave: (name: String, type: BankAccountType, openingBalance: Double, colorKey: String) -> Unit,
) {
    val strings = rememberAppStrings()
    val currentLanguage = LocalAppLanguage.current
    var name by remember { mutableStateOf(initialBank?.name ?: "") }
    var selectedType by remember {
        mutableStateOf(
            initialBank?.let { BankAccountType.fromRaw(it.accountType) } ?: BankAccountType.BANK
        )
    }
    var balanceText by remember {
        mutableStateOf(
            if (initialBank != null) initialBank.openingBalance.toString() else "0"
        )
    }
    var selectedColor by remember { mutableStateOf(initialBank?.accentColorKey ?: "EMERALD") }
    var errorText by remember { mutableStateOf<String?>(null) }

    val colorKeys = listOf("EMERALD", "INDIGO", "AMBER", "TEAL", "CRIMSON", "SLATE")

    AdaptiveModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 500.dp,
        title = {
            Text(
                text = if (initialBank == null) strings.addBank else "${strings.editLabel} Bank / Wallet",
                style = MaterialTheme.typography.titleLarge
            )
        },
        content = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Bank or Wallet Name") },
                placeholder = { Text("e.g., DBBL, bKash, Cash") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bank_name_input")
            )

            Text("Account Type", style = MaterialTheme.typography.labelLarge)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                BankAccountType.entries.forEach { type ->
                    InstantChoiceChip(
                        selected = selectedType == type,
                        label = type.label,
                        onClick = { selectedType = type }
                    )
                }
            }

            OutlinedTextField(
                value = balanceText,
                onValueChange = { balanceText = it },
                label = { Text("Opening Balance (${currentLanguage.currencySymbol})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bank_opening_balance_input")
            )

            Text("Card Accent", style = MaterialTheme.typography.labelLarge)
            Row(
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                colorKeys.forEach { key ->
                    val (color, _) = bankAccentColors(key)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable(role = Role.RadioButton) { selectedColor = key }
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(color)
                        ) {
                            if (selectedColor == key) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = key,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (errorText != null) {
                Text(
                    text = errorText!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        buttons = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelLabel)
            }
            Spacer(modifier = Modifier.width(8.dp))
            InstantActionButton(
                onClick = {
                    val cleanName = name.trim()
                    val bal = balanceText.toDoubleOrNull()
                    when {
                        cleanName.isEmpty() -> errorText = "Enter a bank or wallet name."
                        bal == null || !bal.isFinite() || bal < 0.0 -> errorText = "Enter a valid balance (0 or higher)."
                        bal > 1_000_000_000.0 -> errorText = "Opening balance cannot exceed 1,000,000,000."
                        else -> onSave(cleanName, selectedType, bal, selectedColor)
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                cornerRadiusDp = 999.dp,
                modifier = Modifier.testTag("save_bank_button")
            ) {
                Text(if (initialBank == null) strings.createLabel else strings.updateLabel)
            }
        }
    )
}

@Composable
fun GoogleSheetsSyncDialog(
    config: SheetsSyncConfig,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSaveConfig: (url: String, autoSync: Boolean) -> Unit,
    onBackupNow: (url: String) -> Unit,
    onRestoreNow: (url: String) -> Unit,
    onExportCsv: () -> Unit,
) {
    val context = LocalContext.current
    val strings = rememberAppStrings()
    var urlInput by remember(config.webAppUrl) { mutableStateOf(config.webAppUrl) }
    var autoSync by remember(config.autoSyncEnabled) { mutableStateOf(config.autoSyncEnabled) }

    AdaptiveModalDialog(
        onDismissRequest = onDismiss,
        maxWidth = 500.dp,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.TableChart,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(strings.googleSheetsBackup, style = MaterialTheme.typography.titleLarge)
            }
        },
        content = {
            Text(
                text = "Optionally use your own Google Sheet as a live backup or database via Google Apps Script, or export CSV directly.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = urlInput,
                onValueChange = { urlInput = it },
                label = { Text("Apps Script Web App URL") },
                placeholder = { Text("https://script.google.com/macros/s/.../exec") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sheets_url_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Auto-Backup on Entry", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "Sync automatically when entries change",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = autoSync,
                    onCheckedChange = {
                        autoSync = it
                        onSaveConfig(urlInput, it)
                    }
                )
            }

            OutlinedButton(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(
                        ClipData.newPlainText(
                            "Nazmun Manager Apps Script",
                            GoogleSheetsSyncRepository.APPS_SCRIPT_TEMPLATE
                        )
                    )
                    Toast.makeText(
                        context,
                        "Apps Script copied! Paste in Sheet > Extensions > Apps Script",
                        Toast.LENGTH_LONG
                    ).show()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Copy Google Apps Script Code")
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = {
                        onSaveConfig(urlInput, autoSync)
                        onBackupNow(urlInput)
                    },
                    enabled = !isBusy && urlInput.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheets_backup_button")
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Backup")
                }

                OutlinedButton(
                    onClick = {
                        onSaveConfig(urlInput, autoSync)
                        onRestoreNow(urlInput)
                    },
                    enabled = !isBusy && urlInput.isNotBlank(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("sheets_restore_button")
                ) {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Restore")
                }
            }

            OutlinedButton(
                onClick = onExportCsv,
                colors = ButtonDefaults.outlinedButtonColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sheets_export_csv_button")
            ) {
                Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Export CSV for Google Sheets")
            }
        },
        buttons = {
            TextButton(
                onClick = {
                    onSaveConfig(urlInput, autoSync)
                    onDismiss()
                }
            ) {
                Text(strings.doneLabel)
            }
        }
    )
}

@Composable
fun AdaptiveModalDialog(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    maxWidth: Dp = 500.dp,
    maxHeightFraction: Float = 0.80f,
    title: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
    buttons: @Composable RowScope.() -> Unit,
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        val snackbarHostState = LocalAppSnackbarHostState.current
        Box(modifier = Modifier.fillMaxSize()) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.45f))
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp, vertical = 24.dp)
                    .clickable(
                        interactionSource = null,
                        indication = null,
                        onClick = onDismissRequest
                    ),
                contentAlignment = Alignment.Center
            ) {
                val maxCardHeight = (maxHeight * maxHeightFraction).coerceAtLeast(220.dp)
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                    shadowElevation = 10.dp,
                    modifier = modifier
                        .widthIn(max = maxWidth)
                        .fillMaxWidth()
                        .heightIn(max = maxCardHeight)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable(
                            interactionSource = null,
                            indication = null,
                            onClick = {}
                        )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 18.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxWidth()) {
                            title()
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            content = content
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                            content = buttons
                        )
                    }
                }
            }
            if (snackbarHostState != null) {
                InstantFloatingSnackbarOverlay(
                    hostState = snackbarHostState,
                    bottomBarClearanceDp = 0.dp,
                    manageTimeout = false,
                    bannerTestTag = "dialog_instant_snackbar"
                )
            }
        }
    }
}
