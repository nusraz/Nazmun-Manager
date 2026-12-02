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
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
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
import com.example.data.AppPreferencesRepository
import com.example.data.AppSettings
import com.example.data.AppUpdateRepository
import com.example.data.GoogleSheetsSyncRepository
import com.example.data.LedgerRepository
import com.example.model.AppReleaseConfig
import com.example.model.TransactionType
import com.example.model.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.components.AppNavigationDrawerContent
import com.example.ui.components.ForceUpdateGate
import com.example.ui.components.GoogleSheetsSyncDialog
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
    isDarkTheme: Boolean,
    currentLanguage: AppLanguage,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onCheckForUpdates: ((String) -> Unit) -> Unit,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManagerProvider = remember(context) {
        lazy(LazyThreadSafetyMode.NONE) { CredentialManager.create(context) }
    }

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
                    currentUserId = currentUserId
                )
            }
        }
    )

    val ledgerState by viewModel.ledgerState.collectAsStateWithLifecycle()
    val selectedYearMonth by viewModel.selectedYearMonth.collectAsStateWithLifecycle()
    val selectedEpochDay by viewModel.selectedEpochDay.collectAsStateWithLifecycle()
    val selectedYear by viewModel.selectedYear.collectAsStateWithLifecycle()
    val rangeStartEpochDay by viewModel.rangeStartEpochDay.collectAsStateWithLifecycle()
    val rangeEndEpochDay by viewModel.rangeEndEpochDay.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val sheetsConfig by viewModel.sheetsConfig.collectAsStateWithLifecycle()
    val customCategories by viewModel.customCategories.collectAsStateWithLifecycle()
    val onAddCustomCategory = remember(viewModel) {
        { name: String, cb: (String) -> Unit ->
            viewModel.addCustomCategory(name, cb)
        }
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

    var pendingEntryTab by remember { mutableStateOf(EntryTab.INCOME_EXPENSE) }
    var entryTabNonce by remember { mutableIntStateOf(0) }
    var showSheetsDialog by remember { mutableStateOf(false) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val onOpenSheetsDialog = remember { { showSheetsDialog = true } }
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

    TabBackHandler(
        currentRouteState = currentRouteState,
        blockedByDialog = showSheetsDialog || drawerState.isOpen,
        onBackToDashboard = { currentRouteState.value = "dashboard" }
    )

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            AppNavigationDrawerContent(
                userName = userName,
                isDarkTheme = isDarkTheme,
                currentLanguage = currentLanguage,
                onToggleDarkTheme = onToggleDarkTheme,
                onSelectLanguage = onSelectLanguage,
                onOpenSheetsSync = onOpenSheetsDialog,
                onCheckForUpdates = {
                    onCheckForUpdates { statusMsg ->
                        scope.launch {
                            snackbarHostState.currentSnackbarData?.dismiss()
                            snackbarHostState.showSnackbar(statusMsg, duration = SnackbarDuration.Short)
                        }
                    }
                },
                onSignOut = onSignOut,
                onCloseDrawer = { scope.launch { drawerState.close() } }
            )
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                snackbarHost = { InstantSnackbarHost(snackbarHostState) },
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
                        when (val state = ledgerState) {
                            is UiState.Loading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                            is UiState.Error -> {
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
                                            text = state.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Button(
                                            onClick = {
                                                signOutUser(credentialManagerProvider.value, scope, onSignedOut)
                                            }
                                        ) {
                                            Text("Sign Out & Retry")
                                        }
                                    }
                                }
                            }
                            is UiState.Success -> {
                                val bundle = state.data
                                val onPrevMonth = remember(viewModel) { { viewModel.shiftMonth(-1) } }
                                val onNextMonth = remember(viewModel) { { viewModel.shiftMonth(1) } }
                                val onAddBank = remember(viewModel) {
                                    { n: String, t: com.example.model.BankAccountType, bal: Double, c: String ->
                                        viewModel.addBank(n, t, bal, c)
                                    }
                                }
                                val onUpdateBank = remember(viewModel) {
                                    { id: String, n: String, t: com.example.model.BankAccountType, bal: Double, c: String ->
                                        viewModel.updateBank(id, n, t, bal, c)
                                    }
                                }
                                val onOpenEntry = remember(navigateTo) {
                                    {
                                        pendingEntryTab = EntryTab.INCOME_EXPENSE
                                        entryTabNonce++
                                        navigateTo("entry")
                                    }
                                }
                                val onOpenMeals = remember(navigateTo) { { navigateTo("meals") } }
                                val onQuickAddMeal = remember(navigateTo) {
                                    {
                                        pendingEntryTab = EntryTab.MEAL
                                        entryTabNonce++
                                        navigateTo("entry")
                                    }
                                }
                                val onQuickAddBajar = remember(navigateTo) {
                                    {
                                        pendingEntryTab = EntryTab.BAJAR
                                        entryTabNonce++
                                        navigateTo("entry")
                                    }
                                }
                                val onSaveTx = remember(viewModel) {
                                    { type: com.example.model.TransactionType, amt: Double, cat: String, bank: com.example.model.BankAccount?, note: String?, day: Long, done: () -> Unit ->
                                        viewModel.addTransaction(type, amt, cat, bank, note, day, done)
                                    }
                                }
                                val onSaveMeal = remember(viewModel) {
                                    { day: Long, b: Double, l: Double, d: Double, note: String?, done: () -> Unit ->
                                        viewModel.addMeal(day, b, l, d, note, done)
                                    }
                                }
                                val onSaveBajar = remember(viewModel) {
                                    { title: String, amt: Double, bank: com.example.model.BankAccount?, qty: String?, day: Long, done: () -> Unit ->
                                        viewModel.addBajar(title, amt, bank, qty, day, done)
                                    }
                                }
                                val onDeleteBank = remember(viewModel) { { id: String -> viewModel.deleteBank(id) } }
                                val onUpdateTx = remember(viewModel) {
                                    { id: String, type: com.example.model.TransactionType, amt: Double, cat: String, bank: com.example.model.BankAccount?, note: String?, day: Long ->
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
                                    { id: String, title: String, amt: Double, bank: com.example.model.BankAccount?, qty: String?, day: Long ->
                                        viewModel.updateBajar(id, title, amt, bank, qty, day)
                                    }
                                }
                                val onDeleteBajar = remember(viewModel) { { id: String -> viewModel.deleteBajar(id) } }
                                val onSaveTransfer = remember(viewModel) {
                                    { from: com.example.model.BankAccount?, to: com.example.model.BankAccount?, amt: Double, note: String?, day: Long, done: () -> Unit ->
                                        viewModel.addTransfer(from, to, amt, note, day, done)
                                    }
                                }
                                val onUpdateTransfer = remember(viewModel) {
                                    { id: String, from: com.example.model.BankAccount?, to: com.example.model.BankAccount?, amt: Double, note: String?, day: Long ->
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

                                KeepAliveTabHost(
                                    currentRouteState = currentRouteState,
                                    visitedRoutes = visitedTabs,
                                ) { route, isActive ->
                                    when (route) {
                                        "dashboard" -> {
                                            val latchedBundle = rememberLatchedValue(isActive, bundle)
                                            val latchedMonth = rememberLatchedValue(isActive, selectedYearMonth)
                                            val latchedSheets = rememberLatchedValue(isActive, sheetsConfig.webAppUrl.isNotBlank())
                                            val latchedRefreshing = rememberLatchedValue(isActive, isRefreshing)
                                            DashboardScreen(
                                                bundle = latchedBundle,
                                                selectedYearMonth = latchedMonth,
                                                userName = userName,
                                                hasSheetsConfigured = latchedSheets,
                                                isRefreshing = latchedRefreshing,
                                                onRefresh = onRefreshLedger,
                                                onPrevMonth = onPrevMonth,
                                                onNextMonth = onNextMonth,
                                                onAddBank = onAddBank,
                                                onUpdateBank = onUpdateBank,
                                                onOpenEntry = onOpenEntry,
                                                onOpenMeals = onOpenMeals,
                                                onOpenSheetsDialog = onOpenSheetsDialog,
                                                onOpenMenu = onOpenNavigationMenu
                                            )
                                        }

                                        "entry" -> {
                                            val latchedBundle = rememberLatchedValue(isActive, bundle)
                                            val latchedBusy = rememberLatchedValue(isActive, isBusy)
                                            val latchedRefreshing = rememberLatchedValue(isActive, isRefreshing)
                                            val latchedInitialTab = rememberLatchedValue(isActive, pendingEntryTab)
                                            val latchedNonce = rememberLatchedValue(isActive, entryTabNonce)
                                            val latchedCategories = rememberLatchedValue(isActive, customCategories)
                                            EntryScreen(
                                                bundle = latchedBundle,
                                                isBusy = latchedBusy,
                                                isRefreshing = latchedRefreshing,
                                                onRefresh = onRefreshLedger,
                                                initialTab = latchedInitialTab,
                                                entryTabNonce = latchedNonce,
                                                customCategories = latchedCategories,
                                                onAddCustomCategory = onAddCustomCategory,
                                                onAddBank = onAddBank,
                                                onSaveTransaction = onSaveTx,
                                                onSaveMeal = onSaveMeal,
                                                onSaveBajar = onSaveBajar,
                                                onSaveTransfer = onSaveTransfer
                                            )
                                        }

                                        "meals" -> {
                                            val latchedBundle = rememberLatchedValue(isActive, bundle)
                                            val latchedMonth = rememberLatchedValue(isActive, selectedYearMonth)
                                            val latchedRefreshing = rememberLatchedValue(isActive, isRefreshing)
                                            MealBajarScreen(
                                                bundle = latchedBundle,
                                                selectedYearMonth = latchedMonth,
                                                isRefreshing = latchedRefreshing,
                                                onRefresh = onRefreshLedger,
                                                onPrevMonth = onPrevMonth,
                                                onNextMonth = onNextMonth,
                                                onQuickAddMeal = onQuickAddMeal,
                                                onQuickAddBajar = onQuickAddBajar
                                            )
                                        }

                                        "modify" -> {
                                            val latchedBundle = rememberLatchedValue(isActive, bundle)
                                            val latchedRefreshing = rememberLatchedValue(isActive, isRefreshing)
                                            val latchedCategories = rememberLatchedValue(isActive, customCategories)
                                            ModifyScreen(
                                                bundle = latchedBundle,
                                                isRefreshing = latchedRefreshing,
                                                onRefresh = onRefreshLedger,
                                                customCategories = latchedCategories,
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

                                        "reports" -> {
                                            val latchedBundle = rememberLatchedValue(isActive, bundle)
                                            val latchedRefreshing = rememberLatchedValue(isActive, isRefreshing)
                                            val latchedEpochDay = rememberLatchedValue(isActive, selectedEpochDay)
                                            val latchedMonth = rememberLatchedValue(isActive, selectedYearMonth)
                                            val latchedYear = rememberLatchedValue(isActive, selectedYear)
                                            val latchedStart = rememberLatchedValue(isActive, rangeStartEpochDay)
                                            val latchedEnd = rememberLatchedValue(isActive, rangeEndEpochDay)
                                            ReportsScreen(
                                                bundle = latchedBundle,
                                                selectedEpochDay = latchedEpochDay,
                                                selectedYearMonth = latchedMonth,
                                                selectedYear = latchedYear,
                                                rangeStartEpochDay = latchedStart,
                                                rangeEndEpochDay = latchedEnd,
                                                userName = userName,
                                                isRefreshing = latchedRefreshing,
                                                onRefresh = onRefreshLedger,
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

                                if (showSheetsDialog) {
                                    GoogleSheetsSyncDialog(
                                        config = sheetsConfig,
                                        isBusy = isBusy,
                                        onDismiss = { showSheetsDialog = false },
                                        onSaveConfig = { url, auto -> viewModel.saveSheetsConfig(url, auto) },
                                        onBackupNow = { url -> viewModel.backupToGoogleSheets(url) },
                                        onRestoreNow = { url -> viewModel.restoreFromGoogleSheets(url) },
                                        onExportCsv = {
                                            ReportExporter.exportCsvAndShare(
                                                context = context,
                                                periodTitle = DateUtils.yearMonthToDisplay(selectedYearMonth),
                                                transactions = bundle.transactions,
                                                meals = bundle.meals,
                                                bajar = bundle.bajar,
                                                bankSummaries = bundle.bankSummaries,
                                                transfers = bundle.transfers
                                            )
                                        }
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
private fun <T> rememberLatchedValue(isActive: Boolean, latest: T): T {
    val latch = remember { ValueLatch(latest) }
    if (isActive) {
        latch.value = latest
    }
    return latch.value
}

@Composable
private fun InstantSnackbarHost(hostState: SnackbarHostState) {
    val current = hostState.currentSnackbarData ?: return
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
    Snackbar(
        snackbarData = current,
        modifier = Modifier
            .padding(12.dp)
            .clickable { current.dismiss() }
    )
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
