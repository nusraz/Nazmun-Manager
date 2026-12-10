package com.example

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.core.content.res.ResourcesCompat
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.FastText
import com.example.ui.components.InstantPressIndication
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AccountMigrationPayload
import com.example.data.AccountMigrationRepository
import com.example.data.AppPreferencesRepository
import com.example.data.AppSettings
import com.example.data.AppUpdateRepository
import com.example.data.GoogleSheetsSyncRepository
import com.example.data.LedgerRepository
import com.example.data.SheetsSyncConfig
import com.example.model.AppReleaseConfig
import com.example.model.BankAccount
import com.example.model.BankAccountType
import com.example.model.TransactionType
import com.example.model.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.pickTargetGoogleAccountAndSignIn
import com.example.ui.auth.signOutUser
import com.example.ui.components.AccountMigrationDialog
import com.example.ui.components.AppNavigationDrawerContent
import com.example.ui.components.ForceUpdateGate
import com.example.ui.components.GoogleSheetsSyncDialog
import com.example.ui.components.InstantFloatingSnackbarOverlay
import com.example.ui.components.LocalAppSnackbarHostState
import com.example.ui.components.MigrationProgressState
import com.example.ui.components.PendingMigrationConfirmDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EntryScreen
import com.example.ui.screens.EntryTab
import com.example.ui.screens.MealBajarScreen
import com.example.ui.screens.ModifyScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.theme.HisabKhataTheme
import com.example.util.AppConfig
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.DateUtils
import com.example.util.ReportExporter
import com.example.util.UpdateNotificationHelper
import com.example.util.rememberAppStrings
import com.example.viewmodel.LedgerDataBundle
import com.example.viewmodel.LedgerViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val APP_DESTINATIONS = listOf(
    NavDestination("dashboard", "Home", Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    NavDestination("entry", "Entry", Icons.Rounded.AddCircle, Icons.Outlined.AddCircleOutline),
    NavDestination("meals", "Meal", Icons.Rounded.Restaurant, Icons.Outlined.Restaurant),
    NavDestination("modify", "Modify", Icons.Rounded.EditNote, Icons.Outlined.EditNote),
    NavDestination("reports", "Reports", Icons.Rounded.Assessment, Icons.Outlined.Assessment),
)

private fun localizedNavLabel(route: String, strings: AppStrings): String = when (route) {
    "dashboard" -> strings.navHome
    "entry" -> strings.navEntry
    "meals" -> strings.navMeal
    "modify" -> strings.navModify
    "reports" -> strings.navReports
    else -> route
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val prefsRepo = remember(context) { AppPreferencesRepository(context) }
            val appSettings by prefsRepo.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())
            val systemDark = isSystemInDarkTheme()
            val effectiveDark = appSettings.isDarkTheme ?: systemDark
            val scope = rememberCoroutineScope()

            HisabKhataTheme(
                darkTheme = effectiveDark,
                language = appSettings.language
            ) {
                AppContent(
                    appSettings = appSettings,
                    prefsRepo = prefsRepo,
                    isDarkTheme = effectiveDark,
                    currentLanguage = appSettings.language,
                    onToggleDarkTheme = { dark -> scope.launch { prefsRepo.setDarkTheme(dark) } },
                    onSelectLanguage = { lang -> scope.launch { prefsRepo.setLanguage(lang) } }
                )
            }
        }
    }
}

@Composable
fun AppContent(
    appSettings: AppSettings,
    prefsRepo: AppPreferencesRepository,
    isDarkTheme: Boolean,
    currentLanguage: AppLanguage,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
) {
    val context = LocalContext.current
    val strings = rememberAppStrings()
    val scope = rememberCoroutineScope()
    val updateRepo = remember(context) { AppUpdateRepository(context) }

    var isAuthReady by remember { mutableStateOf(false) }
    var currentUser by remember { mutableStateOf<FirebaseUser?>(null) }
    var remoteReleaseConfig by remember { mutableStateOf<AppReleaseConfig?>(null) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var hasNotificationPermission by remember {
        mutableStateOf(UpdateNotificationHelper.hasNotificationPermission(context))
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted || UpdateNotificationHelper.hasNotificationPermission(context)
        scope.launch { prefsRepo.markNotificationPermissionAsked() }
    }

    LaunchedEffect(Unit) {
        currentUser = withContext(Dispatchers.IO) {
            runCatching { ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) }
            runCatching { ResourcesCompat.getFont(context, R.font.inter) }
            runCatching { ResourcesCompat.getFont(context, R.font.jetbrains_mono) }
            Firebase.auth.currentUser
        }
        isAuthReady = true
    }

    DisposableEffect(isAuthReady) {
        if (!isAuthReady) {
            onDispose {}
        } else {
            val auth = Firebase.auth
            val latest = auth.currentUser
            if (currentUser?.uid != latest?.uid) {
                currentUser = latest
            }
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                val updated = firebaseAuth.currentUser
                if (currentUser?.uid != updated?.uid) {
                    currentUser = updated
                }
            }
            auth.addAuthStateListener(listener)
            onDispose { auth.removeAuthStateListener(listener) }
        }
    }

    // Request notification permission once on Android 13+ when signed in so future update alerts appear in status bar
    LaunchedEffect(currentUser?.uid, appSettings.hasAskedNotificationPermission) {
        if (currentUser != null &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !appSettings.hasAskedNotificationPermission &&
            !UpdateNotificationHelper.hasNotificationPermission(context)
        ) {
            prefsRepo.markNotificationPermissionAsked()
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Seed/ratchet current build version upward when newer, and observe release_info in real time
    LaunchedEffect(currentUser?.uid) {
        val uid = currentUser?.uid
        if (uid == null) {
            remoteReleaseConfig = null
            return@LaunchedEffect
        }
        launch {
            updateRepo.syncCurrentBuildIfNewer(uid)
        }
        updateRepo.observeReleaseConfig().collect { config ->
            remoteReleaseConfig = config
        }
    }

    // Evaluate forced update requirement from either live Firestore config or locally persisted DataStore cache
    val effectiveRequiredNumeric = maxOf(
        remoteReleaseConfig?.minVersionNumeric ?: 0L,
        appSettings.requiredVersionNumeric
    )
    val effectiveRequiredCode = maxOf(
        remoteReleaseConfig?.minVersionCode ?: 0L,
        appSettings.requiredVersionCode
    )
    val isUpdateBlocked = AppConfig.isUpdateRequired(
        requiredNumeric = effectiveRequiredNumeric,
        requiredCode = effectiveRequiredCode
    )

    val effectiveVersionLabel = when {
        remoteReleaseConfig != null && AppConfig.isUpdateRequired(
            remoteReleaseConfig!!.minVersionNumeric,
            remoteReleaseConfig!!.minVersionCode
        ) -> remoteReleaseConfig!!.latestVersionName.ifBlank { remoteReleaseConfig!!.minVersionName }
        appSettings.requiredVersionName.isNotBlank() -> appSettings.requiredVersionName
        else -> AppConfig.VERSION_LABEL
    }
    val effectiveUpdateUrl = remoteReleaseConfig?.updateUrl?.takeIf { it.isNotBlank() }
        ?: appSettings.requiredUpdateUrl.takeIf { it.isNotBlank() }
        ?: AppConfig.DEFAULT_UPDATE_URL
    val effectiveReleaseNotes = remoteReleaseConfig?.releaseNotes?.takeIf { it.isNotBlank() }
        ?: appSettings.requiredReleaseNotes

    // Persist update block & fire high-priority Android notification when an older version is detected
    LaunchedEffect(
        isUpdateBlocked,
        effectiveRequiredNumeric,
        effectiveRequiredCode,
        effectiveVersionLabel,
        effectiveUpdateUrl,
        hasNotificationPermission
    ) {
        if (isUpdateBlocked) {
            val remote = remoteReleaseConfig
            if (remote != null && AppConfig.isUpdateRequired(remote.minVersionNumeric, remote.minVersionCode)) {
                prefsRepo.saveRequiredUpdate(
                    versionName = remote.latestVersionName.ifBlank { remote.minVersionName },
                    versionNumeric = remote.minVersionNumeric,
                    versionCode = remote.minVersionCode,
                    updateUrl = remote.updateUrl.ifBlank { AppConfig.DEFAULT_UPDATE_URL },
                    releaseNotes = remote.releaseNotes
                )
            }
            val notifyKey = "$effectiveRequiredNumeric:$effectiveRequiredCode"
            if (appSettings.lastNotifiedVersionKey != notifyKey) {
                val posted = UpdateNotificationHelper.showUpdateRequiredNotification(
                    context = context,
                    strings = strings,
                    currentVersion = AppConfig.VERSION_LABEL,
                    latestVersion = AppConfig.formatVersionLabel(effectiveVersionLabel),
                    updateUrl = effectiveUpdateUrl
                )
                if (posted) {
                    prefsRepo.markVersionNotified(notifyKey)
                }
            }
        } else {
            if (appSettings.requiredVersionNumeric > 0L || appSettings.requiredVersionCode > 0L) {
                prefsRepo.clearRequiredUpdate()
            }
            UpdateNotificationHelper.cancelUpdateNotification(context)
        }
    }

    if (!isAuthReady) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        )
    } else if (isUpdateBlocked) {
        ForceUpdateGate(
            requiredVersionLabel = effectiveVersionLabel,
            releaseNotes = effectiveReleaseNotes,
            isDarkTheme = isDarkTheme,
            currentLanguage = currentLanguage,
            isChecking = isCheckingUpdate,
            hasNotificationPermission = hasNotificationPermission,
            onToggleDarkTheme = onToggleDarkTheme,
            onSelectLanguage = onSelectLanguage,
            onUpdateNow = {
                UpdateNotificationHelper.launchUpdateUrl(context, effectiveUpdateUrl)
            },
            onRecheckUpdate = {
                scope.launch {
                    isCheckingUpdate = true
                    try {
                        val latest = updateRepo.fetchLatestReleaseConfigOnce()
                        if (latest != null) {
                            remoteReleaseConfig = latest
                            if (!AppConfig.isUpdateRequired(latest.minVersionNumeric, latest.minVersionCode)) {
                                prefsRepo.clearRequiredUpdate()
                            }
                        }
                    } finally {
                        isCheckingUpdate = false
                    }
                }
            },
            onRequestNotificationPermission = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }
        )
    } else {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                isDarkTheme = isDarkTheme,
                currentLanguage = currentLanguage,
                onToggleDarkTheme = onToggleDarkTheme,
                onSelectLanguage = onSelectLanguage,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        } else {
            key(user.uid) {
                HisabKhataMain(
                    currentUserId = user.uid,
                    userName = user.displayName ?: user.email,
                    userEmail = user.email,
                    isDarkTheme = isDarkTheme,
                    currentLanguage = currentLanguage,
                    onToggleDarkTheme = onToggleDarkTheme,
                    onSelectLanguage = onSelectLanguage,
                    onCheckForUpdates = { onFeedback ->
                        scope.launch {
                            val latest = updateRepo.fetchLatestReleaseConfigOnce()
                            if (latest != null) {
                                remoteReleaseConfig = latest
                                if (!AppConfig.isUpdateRequired(latest.minVersionNumeric, latest.minVersionCode)) {
                                    onFeedback("${strings.appUpToDateMsg} (${AppConfig.VERSION_LABEL})")
                                }
                            } else {
                                onFeedback("${strings.appUpToDateMsg} (${AppConfig.VERSION_LABEL})")
                            }
                        }
                    },
                    onUserSwitched = { switchedUser -> currentUser = switchedUser },
                    onSignedOut = { currentUser = null }
                )
            }
        }
    }
}

@Composable
private fun HisabKhataMain(
    currentUserId: String,
    userName: String?,
    userEmail: String?,
    isDarkTheme: Boolean,
    currentLanguage: AppLanguage,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onCheckForUpdates: ((String) -> Unit) -> Unit,
    onUserSwitched: (FirebaseUser) -> Unit,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManagerProvider = remember(context) {
        lazy(LazyThreadSafetyMode.NONE) { CredentialManager.create(context) }
    }
    val migrationRepo = remember(context) { AccountMigrationRepository(context) }

    val viewModel: LedgerViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                LedgerViewModel(
                    repository = LedgerRepository(app),
                    sheetsRepo = GoogleSheetsSyncRepository(app),
                    categoryRepo = com.example.data.CategoryRepository(app),
                    currentUserId = currentUserId,
                    migrationRepo = AccountMigrationRepository(app)
                )
            }
        }
    )

    val ledgerStateHolder = viewModel.ledgerState.collectAsStateWithLifecycle()
    val selectedYearMonthState = viewModel.selectedYearMonth.collectAsStateWithLifecycle()
    val selectedEpochDayState = viewModel.selectedEpochDay.collectAsStateWithLifecycle()
    val selectedYearState = viewModel.selectedYear.collectAsStateWithLifecycle()
    val rangeStartEpochDayState = viewModel.rangeStartEpochDay.collectAsStateWithLifecycle()
    val rangeEndEpochDayState = viewModel.rangeEndEpochDay.collectAsStateWithLifecycle()
    val isBusyState = viewModel.isBusy.collectAsStateWithLifecycle()
    val isRefreshingState = viewModel.isRefreshing.collectAsStateWithLifecycle()
    val migrationProgressState = viewModel.migrationProgress.collectAsStateWithLifecycle()
    val sheetsConfigState = viewModel.sheetsConfig.collectAsStateWithLifecycle()
    val customCategoriesState = viewModel.customCategories.collectAsStateWithLifecycle()
    val hasSheetsConfiguredState = remember(sheetsConfigState) {
        derivedStateOf { sheetsConfigState.value.webAppUrl.isNotBlank() }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        var activeSnackbarJob: Job? = null
        viewModel.messages.collect { msg ->
            activeSnackbarJob?.cancel()
            snackbarHostState.currentSnackbarData?.dismiss()
            activeSnackbarJob = launch {
                snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            }
        }
    }

    val currentRouteState = rememberSaveable { mutableStateOf("dashboard") }
    val visitedTabs = remember {
        mutableStateMapOf("dashboard" to true).apply {
            this[currentRouteState.value] = true
        }
    }

    val pendingEntryTabState = remember { mutableStateOf(EntryTab.INCOME_EXPENSE) }
    val entryTabNonceState = remember { mutableIntStateOf(0) }
    val showSheetsDialogState = remember { mutableStateOf(false) }
    val showMigrationDialogState = remember { mutableStateOf(false) }
    val pendingMigrationState = remember { mutableStateOf<AccountMigrationPayload?>(null) }
    val pendingMigrationOverwriteState = remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    LaunchedEffect(currentUserId) {
        val staged = migrationRepo.readPendingMigration()
        if (staged != null) {
            if (staged.sourceUid != currentUserId) {
                pendingMigrationOverwriteState.value = staged.preferOverwrite
                pendingMigrationState.value = staged
            } else {
                migrationRepo.clearPendingMigration()
            }
        }
    }

    val onOpenSheetsDialog = remember { { showSheetsDialogState.value = true } }
    val onOpenMigrateAccount = remember { { showMigrationDialogState.value = true } }
    val onSignOut = remember(credentialManagerProvider, scope, onSignedOut) {
        { signOutUser(credentialManagerProvider.value, scope, onSignedOut) }
    }
    val onOpenNavigationMenu = remember(drawerState, scope) {
        {
            scope.launch { drawerState.open() }
            Unit
        }
    }
    val navigateTo: (String) -> Unit = remember {
        { route ->
            visitedTabs[route] = true
            currentRouteState.value = route
        }
    }

    val onPrevMonth = remember(viewModel) { { viewModel.shiftMonth(-1) } }
    val onNextMonth = remember(viewModel) { { viewModel.shiftMonth(1) } }
    val onAddBank = remember(viewModel) {
        { n: String, t: BankAccountType, bal: Double, c: String ->
            viewModel.addBank(n, t, bal, c)
        }
    }
    val onUpdateBank = remember(viewModel) {
        { id: String, n: String, t: BankAccountType, bal: Double, c: String ->
            viewModel.updateBank(id, n, t, bal, c)
        }
    }
    val onDeleteBank = remember(viewModel) { { id: String -> viewModel.deleteBank(id) } }
    val onAddCustomCategory = remember(viewModel) {
        { name: String, cb: (String) -> Unit ->
            viewModel.addCustomCategory(name, cb)
        }
    }
    val onOpenEntry = remember(navigateTo) {
        {
            pendingEntryTabState.value = EntryTab.INCOME_EXPENSE
            entryTabNonceState.intValue++
            navigateTo("entry")
        }
    }
    val onOpenMeals = remember(navigateTo) { { navigateTo("meals") } }
    val onQuickAddMeal = remember(navigateTo) {
        {
            pendingEntryTabState.value = EntryTab.MEAL
            entryTabNonceState.intValue++
            navigateTo("entry")
        }
    }
    val onQuickAddBajar = remember(navigateTo) {
        {
            pendingEntryTabState.value = EntryTab.BAJAR
            entryTabNonceState.intValue++
            navigateTo("entry")
        }
    }
    val onSaveTx = remember(viewModel) {
        { type: TransactionType, amt: Double, cat: String, bank: BankAccount?, note: String?, day: Long, done: () -> Unit ->
            viewModel.addTransaction(type, amt, cat, bank, note, day, done)
        }
    }
    val onSaveMeal = remember(viewModel) {
        { day: Long, b: Double, l: Double, d: Double, note: String?, done: () -> Unit ->
            viewModel.addMeal(day, b, l, d, note, done)
        }
    }
    val onSaveBajar = remember(viewModel) {
        { title: String, amt: Double, bank: BankAccount?, qty: String?, day: Long, done: () -> Unit ->
            viewModel.addBajar(title, amt, bank, qty, day, done)
        }
    }
    val onUpdateTx = remember(viewModel) {
        { id: String, type: TransactionType, amt: Double, cat: String, bank: BankAccount?, note: String?, day: Long ->
            viewModel.updateTransaction(id, type, amt, cat, bank, note, day)
        }
    }
    val onDeleteTx = remember(viewModel) { { id: String -> viewModel.deleteTransaction(id) } }
    val onUpdateMeal = remember(viewModel) {
        { id: String, day: Long, b: Double, l: Double, d: Double, note: String? ->
            viewModel.updateMeal(id, day, b, l, d, note)
        }
    }
    val onDeleteMeal = remember(viewModel) { { id: String -> viewModel.deleteMeal(id) } }
    val onUpdateBajar = remember(viewModel) {
        { id: String, title: String, amt: Double, bank: BankAccount?, qty: String?, day: Long ->
            viewModel.updateBajar(id, title, amt, bank, qty, day)
        }
    }
    val onDeleteBajar = remember(viewModel) { { id: String -> viewModel.deleteBajar(id) } }
    val onSaveTransfer = remember(viewModel) {
        { from: BankAccount?, to: BankAccount?, amt: Double, note: String?, day: Long, done: () -> Unit ->
            viewModel.addTransfer(from, to, amt, note, day, done)
        }
    }
    val onUpdateTransfer = remember(viewModel) {
        { id: String, from: BankAccount?, to: BankAccount?, amt: Double, note: String?, day: Long ->
            viewModel.updateTransfer(id, from, to, amt, note, day)
        }
    }
    val onDeleteTransfer = remember(viewModel) { { id: String -> viewModel.deleteTransfer(id) } }
    val onSelectEpochDay = remember(viewModel) { { d: Long -> viewModel.setEpochDay(d) } }
    val onShiftYear = remember(viewModel) { { delta: Int -> viewModel.shiftYear(delta) } }
    val onSelectRangeStart = remember(viewModel) { { d: Long -> viewModel.setRangeStartEpochDay(d) } }
    val onSelectRangeEnd = remember(viewModel) { { d: Long -> viewModel.setRangeEndEpochDay(d) } }
    val onApplyPresetRange = remember(viewModel) { { start: Long, end: Long -> viewModel.setDateRange(start, end) } }
    val onRefreshLedger = remember(viewModel) { { viewModel.refreshLedger() } }
    val onShowMessage = remember(scope, snackbarHostState) {
        { msg: String ->
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
            }
            Unit
        }
    }

    TabBackHandler(
        currentRouteState = currentRouteState,
        blockedByDialog = showSheetsDialogState.value ||
            showMigrationDialogState.value ||
            pendingMigrationState.value != null ||
            drawerState.isOpen,
        onBackToDashboard = { currentRouteState.value = "dashboard" }
    )

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    CompositionLocalProvider(LocalAppSnackbarHostState provides snackbarHostState) {
        ResponsiveRailHost { useRail ->
            Box(modifier = Modifier.fillMaxSize()) {
                ModalNavigationDrawer(
                    drawerState = drawerState,
                    gesturesEnabled = drawerState.isOpen,
                    drawerContent = {
                        AppNavigationDrawerContent(
                            userName = userName,
                            userEmail = userEmail,
                            isDarkTheme = isDarkTheme,
                            currentLanguage = currentLanguage,
                            onToggleDarkTheme = onToggleDarkTheme,
                            onSelectLanguage = onSelectLanguage,
                            onOpenSheetsSync = onOpenSheetsDialog,
                            onOpenMigrateAccount = onOpenMigrateAccount,
                            onCheckForUpdates = {
                                onCheckForUpdates { statusMsg ->
                                    onShowMessage(statusMsg)
                                }
                            },
                            onSignOut = onSignOut,
                            onCloseDrawer = { scope.launch { drawerState.close() } }
                        )
                    }
                ) {
                    Scaffold(
                        snackbarHost = {},
                        contentWindowInsets = WindowInsets.safeDrawing,
                        bottomBar = {
                            if (!useRail) {
                                AppBottomBar(
                                    currentRouteState = currentRouteState,
                                    onNavigate = navigateTo
                                )
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                                .consumeWindowInsets(innerPadding)
                        ) {
                            if (useRail) {
                                AppNavRail(
                                    currentRouteState = currentRouteState,
                                    onNavigate = navigateTo
                                )
                            }

                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.TopCenter
                            ) {
                                Box(modifier = Modifier.widthIn(max = 840.dp).fillMaxSize()) {
                                    LedgerContentHost(
                                        ledgerStateHolder = ledgerStateHolder,
                                        selectedYearMonthState = selectedYearMonthState,
                                        selectedEpochDayState = selectedEpochDayState,
                                        selectedYearState = selectedYearState,
                                        rangeStartEpochDayState = rangeStartEpochDayState,
                                        rangeEndEpochDayState = rangeEndEpochDayState,
                                        isBusyState = isBusyState,
                                        isRefreshingState = isRefreshingState,
                                        hasSheetsConfiguredState = hasSheetsConfiguredState,
                                        customCategoriesState = customCategoriesState,
                                        pendingEntryTabState = pendingEntryTabState,
                                        entryTabNonceState = entryTabNonceState,
                                        currentRouteState = currentRouteState,
                                        visitedTabs = visitedTabs,
                                        userName = userName,
                                        onSignOutRetry = onSignOut,
                                        onRefresh = onRefreshLedger,
                                        onPrevMonth = onPrevMonth,
                                        onNextMonth = onNextMonth,
                                        onAddBank = onAddBank,
                                        onUpdateBank = onUpdateBank,
                                        onDeleteBank = onDeleteBank,
                                        onAddCustomCategory = onAddCustomCategory,
                                        onOpenEntry = onOpenEntry,
                                        onOpenMeals = onOpenMeals,
                                        onQuickAddMeal = onQuickAddMeal,
                                        onQuickAddBajar = onQuickAddBajar,
                                        onSaveTx = onSaveTx,
                                        onSaveMeal = onSaveMeal,
                                        onSaveBajar = onSaveBajar,
                                        onSaveTransfer = onSaveTransfer,
                                        onUpdateTx = onUpdateTx,
                                        onDeleteTx = onDeleteTx,
                                        onUpdateMeal = onUpdateMeal,
                                        onDeleteMeal = onDeleteMeal,
                                        onUpdateBajar = onUpdateBajar,
                                        onDeleteBajar = onDeleteBajar,
                                        onUpdateTransfer = onUpdateTransfer,
                                        onDeleteTransfer = onDeleteTransfer,
                                        onSelectEpochDay = onSelectEpochDay,
                                        onShiftYear = onShiftYear,
                                        onSelectRangeStart = onSelectRangeStart,
                                        onSelectRangeEnd = onSelectRangeEnd,
                                        onApplyPresetRange = onApplyPresetRange,
                                        onOpenSheetsDialog = onOpenSheetsDialog,
                                        onOpenMenu = onOpenNavigationMenu,
                                        onShowMessage = onShowMessage
                                    )
                                }
                            }
                        }
                    }
                }

                // Always renders at root top z-order directly above the soft keyboard when IME is open
                InstantFloatingSnackbarOverlay(
                    hostState = snackbarHostState,
                    bottomBarClearanceDp = if (useRail) 0.dp else 72.dp,
                    manageTimeout = true,
                    bannerTestTag = "instant_snackbar"
                )
            }
        }

        SheetsDialogHost(
            showSheetsDialogState = showSheetsDialogState,
            sheetsConfigState = sheetsConfigState,
            isBusyState = isBusyState,
            ledgerStateHolder = ledgerStateHolder,
            selectedYearMonthState = selectedYearMonthState,
            viewModel = viewModel
        )

        MigrationDialogHost(
            currentUserId = currentUserId,
            userName = userName,
            userEmail = userEmail,
            showMigrationDialogState = showMigrationDialogState,
            pendingMigrationState = pendingMigrationState,
            pendingMigrationOverwriteState = pendingMigrationOverwriteState,
            ledgerStateHolder = ledgerStateHolder,
            customCategoriesState = customCategoriesState,
            migrationProgressState = migrationProgressState,
            credentialManagerProvider = credentialManagerProvider,
            migrationRepo = migrationRepo,
            viewModel = viewModel,
            onUserSwitched = onUserSwitched,
            onShowMessage = onShowMessage
        )
    }
}

@Composable
private fun ResponsiveRailHost(content: @Composable (useRail: Boolean) -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp
        content(useRail)
    }
}

@Composable
private fun SheetsDialogHost(
    showSheetsDialogState: State<Boolean>,
    sheetsConfigState: State<SheetsSyncConfig>,
    isBusyState: State<Boolean>,
    ledgerStateHolder: State<UiState<LedgerDataBundle>>,
    selectedYearMonthState: State<String>,
    viewModel: LedgerViewModel,
) {
    if (!showSheetsDialogState.value) return
    val context = LocalContext.current
    val bundle = (ledgerStateHolder.value as? UiState.Success)?.data ?: return
    val showMutable = showSheetsDialogState as? androidx.compose.runtime.MutableState<Boolean>
    GoogleSheetsSyncDialog(
        config = sheetsConfigState.value,
        isBusy = isBusyState.value,
        onDismiss = { showMutable?.value = false },
        onSaveConfig = { url, auto -> viewModel.saveSheetsConfig(url, auto) },
        onBackupNow = { url -> viewModel.backupToGoogleSheets(url) },
        onRestoreNow = { url -> viewModel.restoreFromGoogleSheets(url) },
        onExportCsv = {
            ReportExporter.exportCsvAndShare(
                context = context,
                periodTitle = DateUtils.yearMonthToDisplay(selectedYearMonthState.value),
                transactions = bundle.transactions,
                meals = bundle.meals,
                bajar = bundle.bajar,
                bankSummaries = bundle.bankSummaries,
                transfers = bundle.transfers
            )
        }
    )
}

@Composable
private fun MigrationDialogHost(
    currentUserId: String,
    userName: String?,
    userEmail: String?,
    showMigrationDialogState: androidx.compose.runtime.MutableState<Boolean>,
    pendingMigrationState: androidx.compose.runtime.MutableState<AccountMigrationPayload?>,
    pendingMigrationOverwriteState: androidx.compose.runtime.MutableState<Boolean>,
    ledgerStateHolder: State<UiState<LedgerDataBundle>>,
    customCategoriesState: State<Set<String>>,
    migrationProgressState: State<MigrationProgressState>,
    credentialManagerProvider: Lazy<CredentialManager>,
    migrationRepo: AccountMigrationRepository,
    viewModel: LedgerViewModel,
    onUserSwitched: (FirebaseUser) -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isPickingTargetAccount by remember { mutableStateOf(false) }
    var isFileBusy by remember { mutableStateOf(false) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val payload = viewModel.buildMigrationPayload(userEmail, userName)
        if (payload == null) {
            onShowMessage("Ledger data is still loading.")
            return@rememberLauncherForActivityResult
        }
        scope.launch {
            isFileBusy = true
            val res = migrationRepo.exportPayloadToUri(uri, payload)
            isFileBusy = false
            res.fold(
                onSuccess = { count -> onShowMessage("Exported $count records to backup file.") },
                onFailure = { err -> onShowMessage(err.message ?: "Failed to export backup file.") }
            )
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            isFileBusy = true
            val res = migrationRepo.readPayloadFromUri(uri)
            isFileBusy = false
            res.fold(
                onSuccess = { payload ->
                    showMigrationDialogState.value = false
                    pendingMigrationOverwriteState.value = false
                    pendingMigrationState.value = payload
                },
                onFailure = { err ->
                    onShowMessage(err.message ?: "Could not read backup file.")
                }
            )
        }
    }

    if (showMigrationDialogState.value) {
        val bundle = (ledgerStateHolder.value as? UiState.Success)?.data
        AccountMigrationDialog(
            sourceEmail = userEmail,
            sourceName = userName,
            bankCount = bundle?.banks?.size ?: 0,
            transactionCount = bundle?.transactions?.size ?: 0,
            mealCount = bundle?.meals?.size ?: 0,
            bajarCount = bundle?.bajar?.size ?: 0,
            transferCount = bundle?.transfers?.size ?: 0,
            customCategoryCount = customCategoriesState.value.size,
            isPickingTargetAccount = isPickingTargetAccount,
            isFileBusy = isFileBusy,
            onDismiss = { showMigrationDialogState.value = false },
            onChooseTargetGmail = { overwrite ->
                scope.launch {
                    isPickingTargetAccount = true
                    val stageRes = viewModel.stageMigrationForAccountSwitch(userEmail, userName, overwrite)
                    if (stageRes.isFailure) {
                        isPickingTargetAccount = false
                        onShowMessage(stageRes.exceptionOrNull()?.message ?: "Could not prepare migration data.")
                        return@launch
                    }
                    pendingMigrationOverwriteState.value = overwrite
                    pickTargetGoogleAccountAndSignIn(
                        context = context,
                        credentialManager = credentialManagerProvider.value,
                        currentUid = currentUserId,
                        currentEmail = userEmail,
                        scope = scope,
                        onSwitchedToTarget = { newUser ->
                            isPickingTargetAccount = false
                            showMigrationDialogState.value = false
                            onUserSwitched(newUser)
                        },
                        onSameAccountSelected = {
                            isPickingTargetAccount = false
                            scope.launch { migrationRepo.clearPendingMigration() }
                            onShowMessage("Selected the same Gmail account. Please choose a different Gmail.")
                        },
                        onCancelled = {
                            isPickingTargetAccount = false
                            scope.launch { migrationRepo.clearPendingMigration() }
                        },
                        onError = { errMsg ->
                            isPickingTargetAccount = false
                            scope.launch { migrationRepo.clearPendingMigration() }
                            onShowMessage(errMsg)
                        }
                    )
                }
            },
            onExportBackupFile = {
                val todayIso = DateUtils.epochDayToIsoDate(DateUtils.todayEpochDay())
                exportBackupLauncher.launch("hisabkhata_migration_${todayIso}.json")
            },
            onImportBackupFile = {
                importBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            }
        )
    }

    val pendingPayload = pendingMigrationState.value
    if (pendingPayload != null) {
        PendingMigrationConfirmDialog(
            payload = pendingPayload,
            targetEmail = userEmail,
            targetName = userName,
            initialOverwrite = pendingMigrationOverwriteState.value,
            progress = migrationProgressState.value,
            onConfirmMigrate = { overwrite ->
                viewModel.executeMigrationPayload(
                    payload = pendingPayload,
                    overwriteExisting = overwrite,
                    onCompleted = { success ->
                        if (success) {
                            pendingMigrationState.value = null
                        }
                    }
                )
            },
            onCancel = {
                pendingMigrationState.value = null
                scope.launch { migrationRepo.clearPendingMigration() }
            }
        )
    }
}

private enum class LedgerScreenPhase { LOADING, ERROR, SUCCESS }

@Composable
private fun LedgerContentHost(
    ledgerStateHolder: State<UiState<LedgerDataBundle>>,
    selectedYearMonthState: State<String>,
    selectedEpochDayState: State<Long>,
    selectedYearState: State<Long>,
    rangeStartEpochDayState: State<Long>,
    rangeEndEpochDayState: State<Long>,
    isBusyState: State<Boolean>,
    isRefreshingState: State<Boolean>,
    hasSheetsConfiguredState: State<Boolean>,
    customCategoriesState: State<Set<String>>,
    pendingEntryTabState: State<EntryTab>,
    entryTabNonceState: State<Int>,
    currentRouteState: State<String>,
    visitedTabs: Map<String, Boolean>,
    userName: String?,
    onSignOutRetry: () -> Unit,
    onRefresh: () -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onAddBank: (String, BankAccountType, Double, String) -> Unit,
    onUpdateBank: (String, String, BankAccountType, Double, String) -> Unit,
    onDeleteBank: (String) -> Unit,
    onAddCustomCategory: (String, (String) -> Unit) -> Unit,
    onOpenEntry: () -> Unit,
    onOpenMeals: () -> Unit,
    onQuickAddMeal: () -> Unit,
    onQuickAddBajar: () -> Unit,
    onSaveTx: (TransactionType, Double, String, BankAccount?, String?, Long, () -> Unit) -> Unit,
    onSaveMeal: (Long, Double, Double, Double, String?, () -> Unit) -> Unit,
    onSaveBajar: (String, Double, BankAccount?, String?, Long, () -> Unit) -> Unit,
    onSaveTransfer: (BankAccount?, BankAccount?, Double, String?, Long, () -> Unit) -> Unit,
    onUpdateTx: (String, TransactionType, Double, String, BankAccount?, String?, Long) -> Unit,
    onDeleteTx: (String) -> Unit,
    onUpdateMeal: (String, Long, Double, Double, Double, String?) -> Unit,
    onDeleteMeal: (String) -> Unit,
    onUpdateBajar: (String, String, Double, BankAccount?, String?, Long) -> Unit,
    onDeleteBajar: (String) -> Unit,
    onUpdateTransfer: (String, BankAccount?, BankAccount?, Double, String?, Long) -> Unit,
    onDeleteTransfer: (String) -> Unit,
    onSelectEpochDay: (Long) -> Unit,
    onShiftYear: (Int) -> Unit,
    onSelectRangeStart: (Long) -> Unit,
    onSelectRangeEnd: (Long) -> Unit,
    onApplyPresetRange: (Long, Long) -> Unit,
    onOpenSheetsDialog: () -> Unit,
    onOpenMenu: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    val phaseState = remember(ledgerStateHolder) {
        derivedStateOf {
            when (ledgerStateHolder.value) {
                is UiState.Loading -> LedgerScreenPhase.LOADING
                is UiState.Error -> LedgerScreenPhase.ERROR
                is UiState.Success -> LedgerScreenPhase.SUCCESS
            }
        }
    }
    when (phaseState.value) {
        LedgerScreenPhase.LOADING -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
        LedgerScreenPhase.ERROR -> {
            val errorMsg = (ledgerStateHolder.value as? UiState.Error)?.message ?: "Failed to load ledger data"
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Could not sync ledger",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = onSignOutRetry) {
                        Text("Sign Out & Retry")
                    }
                }
            }
        }
        LedgerScreenPhase.SUCCESS -> {
            val emptyFallback = remember { LedgerDataBundle() }
            val bundleState = remember(ledgerStateHolder) {
                derivedStateOf {
                    (ledgerStateHolder.value as? UiState.Success)?.data ?: emptyFallback
                }
            }
            KeepAliveTabHost(
                currentRouteState = currentRouteState,
                visitedRoutes = visitedTabs
            ) { route, isActive ->
                when (route) {
                    "dashboard" -> DashboardTabSlot(
                        isActive = isActive,
                        bundleState = bundleState,
                        monthState = selectedYearMonthState,
                        hasSheetsConfiguredState = hasSheetsConfiguredState,
                        isRefreshingState = isRefreshingState,
                        userName = userName,
                        onRefresh = onRefresh,
                        onPrevMonth = onPrevMonth,
                        onNextMonth = onNextMonth,
                        onAddBank = onAddBank,
                        onUpdateBank = onUpdateBank,
                        onOpenEntry = onOpenEntry,
                        onOpenMeals = onOpenMeals,
                        onOpenSheetsDialog = onOpenSheetsDialog,
                        onOpenMenu = onOpenMenu
                    )
                    "entry" -> EntryTabSlot(
                        isActive = isActive,
                        bundleState = bundleState,
                        isBusyState = isBusyState,
                        isRefreshingState = isRefreshingState,
                        initialTabState = pendingEntryTabState,
                        nonceState = entryTabNonceState,
                        customCategoriesState = customCategoriesState,
                        onRefresh = onRefresh,
                        onAddCustomCategory = onAddCustomCategory,
                        onAddBank = onAddBank,
                        onSaveTx = onSaveTx,
                        onSaveMeal = onSaveMeal,
                        onSaveBajar = onSaveBajar,
                        onSaveTransfer = onSaveTransfer
                    )
                    "meals" -> MealBajarTabSlot(
                        isActive = isActive,
                        bundleState = bundleState,
                        monthState = selectedYearMonthState,
                        isRefreshingState = isRefreshingState,
                        onRefresh = onRefresh,
                        onPrevMonth = onPrevMonth,
                        onNextMonth = onNextMonth,
                        onQuickAddMeal = onQuickAddMeal,
                        onQuickAddBajar = onQuickAddBajar
                    )
                    "modify" -> ModifyTabSlot(
                        isActive = isActive,
                        bundleState = bundleState,
                        isRefreshingState = isRefreshingState,
                        customCategoriesState = customCategoriesState,
                        onRefresh = onRefresh,
                        onAddCustomCategory = onAddCustomCategory,
                        onAddBank = onAddBank,
                        onUpdateBank = onUpdateBank,
                        onDeleteBank = onDeleteBank,
                        onUpdateTx = onUpdateTx,
                        onDeleteTx = onDeleteTx,
                        onUpdateMeal = onUpdateMeal,
                        onDeleteMeal = onDeleteMeal,
                        onUpdateBajar = onUpdateBajar,
                        onDeleteBajar = onDeleteBajar,
                        onUpdateTransfer = onUpdateTransfer,
                        onDeleteTransfer = onDeleteTransfer
                    )
                    "reports" -> ReportsTabSlot(
                        isActive = isActive,
                        bundleState = bundleState,
                        isRefreshingState = isRefreshingState,
                        epochDayState = selectedEpochDayState,
                        monthState = selectedYearMonthState,
                        yearState = selectedYearState,
                        rangeStartState = rangeStartEpochDayState,
                        rangeEndState = rangeEndEpochDayState,
                        userName = userName,
                        onRefresh = onRefresh,
                        onSelectEpochDay = onSelectEpochDay,
                        onPrevMonth = onPrevMonth,
                        onNextMonth = onNextMonth,
                        onShiftYear = onShiftYear,
                        onSelectRangeStart = onSelectRangeStart,
                        onSelectRangeEnd = onSelectRangeEnd,
                        onApplyPresetRange = onApplyPresetRange,
                        onOpenSheetsDialog = onOpenSheetsDialog,
                        onShowMessage = onShowMessage
                    )
                }
            }
        }
    }
}

@Composable
private fun DashboardTabSlot(
    isActive: Boolean,
    bundleState: State<LedgerDataBundle>,
    monthState: State<String>,
    hasSheetsConfiguredState: State<Boolean>,
    isRefreshingState: State<Boolean>,
    userName: String?,
    onRefresh: () -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onAddBank: (String, BankAccountType, Double, String) -> Unit,
    onUpdateBank: (String, String, BankAccountType, Double, String) -> Unit,
    onOpenEntry: () -> Unit,
    onOpenMeals: () -> Unit,
    onOpenSheetsDialog: () -> Unit,
    onOpenMenu: () -> Unit,
) {
    DashboardScreen(
        bundle = rememberLatchedState(isActive, bundleState),
        selectedYearMonth = rememberLatchedState(isActive, monthState),
        userName = userName,
        hasSheetsConfigured = rememberLatchedState(isActive, hasSheetsConfiguredState),
        isRefreshing = rememberLatchedState(isActive, isRefreshingState),
        onRefresh = onRefresh,
        onPrevMonth = onPrevMonth,
        onNextMonth = onNextMonth,
        onAddBank = onAddBank,
        onUpdateBank = onUpdateBank,
        onOpenEntry = onOpenEntry,
        onOpenMeals = onOpenMeals,
        onOpenSheetsDialog = onOpenSheetsDialog,
        onOpenMenu = onOpenMenu
    )
}

@Composable
private fun EntryTabSlot(
    isActive: Boolean,
    bundleState: State<LedgerDataBundle>,
    isBusyState: State<Boolean>,
    isRefreshingState: State<Boolean>,
    initialTabState: State<EntryTab>,
    nonceState: State<Int>,
    customCategoriesState: State<Set<String>>,
    onRefresh: () -> Unit,
    onAddCustomCategory: (String, (String) -> Unit) -> Unit,
    onAddBank: (String, BankAccountType, Double, String) -> Unit,
    onSaveTx: (TransactionType, Double, String, BankAccount?, String?, Long, () -> Unit) -> Unit,
    onSaveMeal: (Long, Double, Double, Double, String?, () -> Unit) -> Unit,
    onSaveBajar: (String, Double, BankAccount?, String?, Long, () -> Unit) -> Unit,
    onSaveTransfer: (BankAccount?, BankAccount?, Double, String?, Long, () -> Unit) -> Unit,
) {
    EntryScreen(
        bundle = rememberLatchedState(isActive, bundleState),
        isBusy = rememberLatchedState(isActive, isBusyState),
        isRefreshing = rememberLatchedState(isActive, isRefreshingState),
        onRefresh = onRefresh,
        initialTab = rememberLatchedState(isActive, initialTabState),
        entryTabNonce = rememberLatchedState(isActive, nonceState),
        customCategories = rememberLatchedState(isActive, customCategoriesState),
        onAddCustomCategory = onAddCustomCategory,
        onAddBank = onAddBank,
        onSaveTransaction = onSaveTx,
        onSaveMeal = onSaveMeal,
        onSaveBajar = onSaveBajar,
        onSaveTransfer = onSaveTransfer
    )
}

@Composable
private fun MealBajarTabSlot(
    isActive: Boolean,
    bundleState: State<LedgerDataBundle>,
    monthState: State<String>,
    isRefreshingState: State<Boolean>,
    onRefresh: () -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onQuickAddMeal: () -> Unit,
    onQuickAddBajar: () -> Unit,
) {
    MealBajarScreen(
        bundle = rememberLatchedState(isActive, bundleState),
        selectedYearMonth = rememberLatchedState(isActive, monthState),
        isRefreshing = rememberLatchedState(isActive, isRefreshingState),
        onRefresh = onRefresh,
        onPrevMonth = onPrevMonth,
        onNextMonth = onNextMonth,
        onQuickAddMeal = onQuickAddMeal,
        onQuickAddBajar = onQuickAddBajar
    )
}

@Composable
private fun ModifyTabSlot(
    isActive: Boolean,
    bundleState: State<LedgerDataBundle>,
    isRefreshingState: State<Boolean>,
    customCategoriesState: State<Set<String>>,
    onRefresh: () -> Unit,
    onAddCustomCategory: (String, (String) -> Unit) -> Unit,
    onAddBank: (String, BankAccountType, Double, String) -> Unit,
    onUpdateBank: (String, String, BankAccountType, Double, String) -> Unit,
    onDeleteBank: (String) -> Unit,
    onUpdateTx: (String, TransactionType, Double, String, BankAccount?, String?, Long) -> Unit,
    onDeleteTx: (String) -> Unit,
    onUpdateMeal: (String, Long, Double, Double, Double, String?) -> Unit,
    onDeleteMeal: (String) -> Unit,
    onUpdateBajar: (String, String, Double, BankAccount?, String?, Long) -> Unit,
    onDeleteBajar: (String) -> Unit,
    onUpdateTransfer: (String, BankAccount?, BankAccount?, Double, String?, Long) -> Unit,
    onDeleteTransfer: (String) -> Unit,
) {
    ModifyScreen(
        bundle = rememberLatchedState(isActive, bundleState),
        isRefreshing = rememberLatchedState(isActive, isRefreshingState),
        onRefresh = onRefresh,
        customCategories = rememberLatchedState(isActive, customCategoriesState),
        onAddCustomCategory = onAddCustomCategory,
        onAddBank = onAddBank,
        onUpdateBank = onUpdateBank,
        onDeleteBank = onDeleteBank,
        onUpdateTransaction = onUpdateTx,
        onDeleteTransaction = onDeleteTx,
        onUpdateMeal = onUpdateMeal,
        onDeleteMeal = onDeleteMeal,
        onUpdateBajar = onUpdateBajar,
        onDeleteBajar = onDeleteBajar,
        onUpdateTransfer = onUpdateTransfer,
        onDeleteTransfer = onDeleteTransfer
    )
}

@Composable
private fun ReportsTabSlot(
    isActive: Boolean,
    bundleState: State<LedgerDataBundle>,
    isRefreshingState: State<Boolean>,
    epochDayState: State<Long>,
    monthState: State<String>,
    yearState: State<Long>,
    rangeStartState: State<Long>,
    rangeEndState: State<Long>,
    userName: String?,
    onRefresh: () -> Unit,
    onSelectEpochDay: (Long) -> Unit,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onShiftYear: (Int) -> Unit,
    onSelectRangeStart: (Long) -> Unit,
    onSelectRangeEnd: (Long) -> Unit,
    onApplyPresetRange: (Long, Long) -> Unit,
    onOpenSheetsDialog: () -> Unit,
    onShowMessage: (String) -> Unit,
) {
    ReportsScreen(
        bundle = rememberLatchedState(isActive, bundleState),
        selectedEpochDay = rememberLatchedState(isActive, epochDayState),
        selectedYearMonth = rememberLatchedState(isActive, monthState),
        selectedYear = rememberLatchedState(isActive, yearState),
        rangeStartEpochDay = rememberLatchedState(isActive, rangeStartState),
        rangeEndEpochDay = rememberLatchedState(isActive, rangeEndState),
        userName = userName,
        isRefreshing = rememberLatchedState(isActive, isRefreshingState),
        onRefresh = onRefresh,
        onSelectEpochDay = onSelectEpochDay,
        onPrevMonth = onPrevMonth,
        onNextMonth = onNextMonth,
        onShiftYear = onShiftYear,
        onSelectRangeStart = onSelectRangeStart,
        onSelectRangeEnd = onSelectRangeEnd,
        onApplyPresetRange = onApplyPresetRange,
        onOpenSheetsDialog = onOpenSheetsDialog,
        onShowMessage = onShowMessage
    )
}

@Composable
private fun TabBackHandler(
    currentRouteState: State<String>,
    blockedByDialog: Boolean,
    onBackToDashboard: () -> Unit,
) {
    BackHandler(
        enabled = currentRouteState.value != "dashboard" && !blockedByDialog,
        onBack = onBackToDashboard
    )
}

@Stable
private class ValueLatch<T>(var value: T)

@Composable
private fun <T> rememberLatchedState(isActive: Boolean, source: State<T>): T {
    val latch = remember { ValueLatch(source.value) }
    if (isActive) {
        latch.value = source.value
    }
    return latch.value
}

@Composable
private fun AppBottomBar(
    currentRouteState: State<String>,
    onNavigate: (String) -> Unit,
) {
    val currentRoute = currentRouteState.value
    val activePillColor = MaterialTheme.colorScheme.secondaryContainer
    val activeIconColor = MaterialTheme.colorScheme.onSecondaryContainer
    val inactiveIconColor = MaterialTheme.colorScheme.onSurfaceVariant
    val activeLabelColor = MaterialTheme.colorScheme.onSurface
    val labelStyle = MaterialTheme.typography.labelMedium
    val pillShape = remember { RoundedCornerShape(999.dp) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(NavigationBarDefaults.windowInsets)
                    .height(72.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val strings = rememberAppStrings()
                APP_DESTINATIONS.forEach { dest ->
                    val selected = currentRoute == dest.route
                    val localizedLabel = localizedNavLabel(dest.route, strings)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(
                                interactionSource = null,
                                indication = InstantPressIndication,
                                role = Role.Tab,
                                onClick = { onNavigate(dest.route) }
                            )
                            .semantics { this.selected = selected }
                            .testTag("nav_${dest.route}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .width(56.dp)
                                .height(30.dp)
                                .clip(pillShape)
                                .then(
                                    if (selected) Modifier.background(activePillColor)
                                    else Modifier
                                )
                        ) {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = localizedLabel,
                                tint = if (selected) activeIconColor else inactiveIconColor
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        FastText(
                            text = localizedLabel,
                            style = if (selected) labelStyle.copy(fontWeight = FontWeight.SemiBold) else labelStyle,
                            color = if (selected) activeLabelColor else inactiveIconColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AppNavRail(
    currentRouteState: State<String>,
    onNavigate: (String) -> Unit,
) {
    val currentRoute = currentRouteState.value
    val activePillColor = MaterialTheme.colorScheme.secondaryContainer
    val activeIconColor = MaterialTheme.colorScheme.onSecondaryContainer
    val inactiveIconColor = MaterialTheme.colorScheme.onSurfaceVariant
    val activeLabelColor = MaterialTheme.colorScheme.onSurface
    val labelStyle = MaterialTheme.typography.labelMedium
    val pillShape = remember { RoundedCornerShape(999.dp) }

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
        modifier = Modifier.fillMaxHeight()
    ) {
        Row(modifier = Modifier.fillMaxHeight()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .width(80.dp)
                    .fillMaxHeight()
                    .windowInsetsPadding(NavigationRailDefaults.windowInsets)
                    .padding(vertical = 12.dp)
            ) {
                val strings = rememberAppStrings()
                APP_DESTINATIONS.forEach { dest ->
                    val selected = currentRoute == dest.route
                    val localizedLabel = localizedNavLabel(dest.route, strings)
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clickable(
                                interactionSource = null,
                                indication = InstantPressIndication,
                                role = Role.Tab,
                                onClick = { onNavigate(dest.route) }
                            )
                            .semantics { this.selected = selected }
                            .padding(vertical = 4.dp)
                            .testTag("rail_${dest.route}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .width(56.dp)
                                .height(32.dp)
                                .clip(pillShape)
                                .then(
                                    if (selected) Modifier.background(activePillColor)
                                    else Modifier
                                )
                        ) {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = localizedLabel,
                                tint = if (selected) activeIconColor else inactiveIconColor
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        FastText(
                            text = localizedLabel,
                            style = if (selected) labelStyle.copy(fontWeight = FontWeight.SemiBold) else labelStyle,
                            color = if (selected) activeLabelColor else inactiveIconColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            VerticalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
            )
        }
    }
}

@Composable
private fun KeepAliveTabHost(
    currentRouteState: State<String>,
    visitedRoutes: Map<String, Boolean>,
    content: @Composable (route: String, isActive: Boolean) -> Unit,
) {
    val mountedRoutes = APP_DESTINATIONS
        .map { it.route }
        .filter { visitedRoutes[it] == true }

    Layout(
        content = {
            mountedRoutes.forEach { route ->
                key(route) {
                    val isActive by remember(route, currentRouteState) {
                        derivedStateOf { currentRouteState.value == route }
                    }
                    Box(modifier = Modifier.fillMaxSize()) {
                        content(route, isActive)
                    }
                }
            }
        }
    ) { measurables, constraints ->
        val activeRoute = currentRouteState.value
        val activeIdx = mountedRoutes.indexOf(activeRoute).coerceAtLeast(0)
        val activePlaceable = measurables.getOrNull(activeIdx)?.measure(constraints)

        layout(constraints.maxWidth, constraints.maxHeight) {
            activePlaceable?.place(0, 0)
        }
    }
}
