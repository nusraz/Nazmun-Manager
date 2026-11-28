package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.GoogleSheetsSyncRepository
import com.example.data.LedgerRepository
import com.example.model.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.components.GoogleSheetsSyncDialog
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EntryScreen
import com.example.ui.screens.EntryTab
import com.example.ui.screens.MealBajarScreen
import com.example.ui.screens.ModifyScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.theme.HisabKhataTheme
import com.example.util.DateUtils
import com.example.util.ReportExporter
import com.example.viewmodel.LedgerDataBundle
import com.example.viewmodel.LedgerViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            HisabKhataTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            HisabKhataMain(
                currentUserId = user.uid,
                userName = user.displayName ?: user.email,
                onSignedOut = { currentUser = null }
            )
        }
    }
}

@Composable
private fun HisabKhataMain(
    currentUserId: String,
    userName: String?,
    onSignedOut: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: LedgerViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                LedgerViewModel(
                    repository = LedgerRepository(db),
                    sheetsRepo = GoogleSheetsSyncRepository(app),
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
    val sheetsConfig by viewModel.sheetsConfig.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: "dashboard"

    var pendingEntryTab by remember { mutableStateOf(EntryTab.INCOME_EXPENSE) }
    var showSheetsDialog by remember { mutableStateOf(false) }

    val navigateTo: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.startDestinationId) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        APP_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        Spacer(modifier = Modifier.height(12.dp))
                        APP_DESTINATIONS.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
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
                                                signOutUser(credentialManager, scope, onSignedOut)
                                            }
                                        ) {
                                            Text("Sign Out & Retry")
                                        }
                                    }
                                }
                            }
                            is UiState.Success -> {
                                val bundle = state.data
                                NavHost(
                                    navController = navController,
                                    startDestination = "dashboard"
                                ) {
                                    composable("dashboard") {
                                        DashboardScreen(
                                            bundle = bundle,
                                            selectedYearMonth = selectedYearMonth,
                                            userName = userName,
                                            hasSheetsConfigured = sheetsConfig.webAppUrl.isNotBlank(),
                                            onPrevMonth = { viewModel.shiftMonth(-1) },
                                            onNextMonth = { viewModel.shiftMonth(1) },
                                            onAddBank = { n, t, bal, c -> viewModel.addBank(n, t, bal, c) },
                                            onUpdateBank = { id, n, t, bal, c -> viewModel.updateBank(id, n, t, bal, c) },
                                            onOpenEntry = {
                                                pendingEntryTab = EntryTab.INCOME_EXPENSE
                                                navigateTo("entry")
                                            },
                                            onOpenMeals = { navigateTo("meals") },
                                            onOpenSheetsDialog = { showSheetsDialog = true },
                                            onSignOut = {
                                                signOutUser(credentialManager, scope, onSignedOut)
                                            }
                                        )
                                    }

                                    composable("entry") {
                                        EntryScreen(
                                            bundle = bundle,
                                            isBusy = isBusy,
                                            initialTab = pendingEntryTab,
                                            onAddBank = { n, t, bal, c -> viewModel.addBank(n, t, bal, c) },
                                            onSaveTransaction = { type, amt, cat, bank, note, day, done ->
                                                viewModel.addTransaction(type, amt, cat, bank, note, day, done)
                                            },
                                            onSaveMeal = { day, b, l, d, note, done ->
                                                viewModel.addMeal(day, b, l, d, note, done)
                                            },
                                            onSaveBajar = { title, amt, bank, qty, day, done ->
                                                viewModel.addBajar(title, amt, bank, qty, day, done)
                                            }
                                        )
                                    }

                                    composable("meals") {
                                        MealBajarScreen(
                                            bundle = bundle,
                                            selectedYearMonth = selectedYearMonth,
                                            onPrevMonth = { viewModel.shiftMonth(-1) },
                                            onNextMonth = { viewModel.shiftMonth(1) },
                                            onQuickAddMeal = {
                                                pendingEntryTab = EntryTab.MEAL
                                                navigateTo("entry")
                                            },
                                            onQuickAddBajar = {
                                                pendingEntryTab = EntryTab.BAJAR
                                                navigateTo("entry")
                                            }
                                        )
                                    }

                                    composable("modify") {
                                        ModifyScreen(
                                            bundle = bundle,
                                            onAddBank = { n, t, bal, c -> viewModel.addBank(n, t, bal, c) },
                                            onUpdateBank = { id, n, t, bal, c -> viewModel.updateBank(id, n, t, bal, c) },
                                            onDeleteBank = { id -> viewModel.deleteBank(id) },
                                            onUpdateTransaction = { id, type, amt, cat, bank, note, day ->
                                                viewModel.updateTransaction(id, type, amt, cat, bank, note, day)
                                            },
                                            onDeleteTransaction = { id -> viewModel.deleteTransaction(id) },
                                            onUpdateMeal = { id, day, b, l, d, note ->
                                                viewModel.updateMeal(id, day, b, l, d, note)
                                            },
                                            onDeleteMeal = { id -> viewModel.deleteMeal(id) },
                                            onUpdateBajar = { id, title, amt, bank, qty, day ->
                                                viewModel.updateBajar(id, title, amt, bank, qty, day)
                                            },
                                            onDeleteBajar = { id -> viewModel.deleteBajar(id) }
                                        )
                                    }

                                    composable("reports") {
                                        ReportsScreen(
                                            bundle = bundle,
                                            selectedEpochDay = selectedEpochDay,
                                            selectedYearMonth = selectedYearMonth,
                                            selectedYear = selectedYear,
                                            rangeStartEpochDay = rangeStartEpochDay,
                                            rangeEndEpochDay = rangeEndEpochDay,
                                            userName = userName,
                                            onSelectEpochDay = { viewModel.setEpochDay(it) },
                                            onPrevMonth = { viewModel.shiftMonth(-1) },
                                            onNextMonth = { viewModel.shiftMonth(1) },
                                            onShiftYear = { viewModel.shiftYear(it) },
                                            onSelectRangeStart = { viewModel.setRangeStartEpochDay(it) },
                                            onSelectRangeEnd = { viewModel.setRangeEndEpochDay(it) },
                                            onApplyPresetRange = { start, end -> viewModel.setDateRange(start, end) },
                                            onOpenSheetsDialog = { showSheetsDialog = true },
                                            onShowMessage = { msg ->
                                                scope.launch { snackbarHostState.showSnackbar(msg) }
                                            }
                                        )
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
                                                bankSummaries = bundle.bankSummaries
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
