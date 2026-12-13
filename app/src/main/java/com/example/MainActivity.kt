package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.outlined.BookmarkAdded
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.BookingStatus
import com.example.ui.ApnoFixViewModel
import com.example.ui.components.AlertTopBanner
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.BookingsScreen
import com.example.ui.screens.HelpScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.SalonScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.ApnoFixTheme

enum class AppTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    SALON("salon", "Salon", Icons.Filled.ContentCut, Icons.Outlined.ContentCut),
    BOOKINGS("bookings", "Bookings", Icons.Filled.BookmarkAdded, Icons.Outlined.BookmarkAdded),
    HELP("help", "Help", Icons.Filled.SupportAgent, Icons.Outlined.SupportAgent)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )
        enableEdgeToEdge()
        setContent {
            ApnoFixTheme {
                ApnoFixAppRoot()
            }
        }
    }
}

@Composable
fun ApnoFixAppRoot(viewModel: ApnoFixViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    var showSplash by rememberSaveable { mutableStateOf(true) }
    var currentTab by rememberSaveable { mutableStateOf(AppTab.HOME) }
    var showOwnerDashboard by rememberSaveable { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(uiState.session.isLoggedIn) {
        if (uiState.session.isLoggedIn && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    if (showSplash) {
        SplashScreen(onFinished = { showSplash = false })
        return
    }

    if (!uiState.session.isLoggedIn) {
        LoginScreen(
            initialName = uiState.session.name,
            initialPhone = uiState.session.phone,
            initialAddress = uiState.session.address,
            lookedUpProfile = uiState.registeredProfileMatch,
            isLookingUpProfile = uiState.isLookingUpProfile,
            onPhoneChangedForLookup = viewModel::lookupRegisteredProfileForPhone,
            onLoginSubmit = { name, phone, address, simVerified ->
                viewModel.loginCustomer(name, phone, address, simVerified)
            }
        )
        return
    }

    if (showOwnerDashboard) {
        BackHandler { showOwnerDashboard = false }
    } else if (currentTab != AppTab.HOME) {
        BackHandler { currentTab = AppTab.HOME }
    }

    if (showOwnerDashboard) {
        LaunchedEffect(uiState.isAdminUnlocked) {
            if (uiState.isAdminUnlocked) {
                viewModel.refreshOwnerVisitorStats(showFeedback = false)
            }
        }
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
            ) {
                AdminDashboardScreen(
                    uiState = uiState,
                    onBackFromOwner = { showOwnerDashboard = false },
                    onUnlockOrClaimPin = { pin, verifiedOwnerPhone ->
                        viewModel.claimOrUnlockAdmin(pin, verifiedOwnerPhone)
                    },
                    onLockAdmin = viewModel::lockAdmin,
                    onRefreshStats = { viewModel.refreshOwnerVisitorStats(showFeedback = true) },
                    onDispatchBooking = viewModel::dispatchTechnician,
                    onUpdateBookingStatus = viewModel::updateBookingStatus,
                    onSaveWorker = viewModel::saveWorker,
                    onToggleAvailability = viewModel::toggleWorkerAvailability,
                    onDeleteWorker = viewModel::deleteWorker,
                    onSaveSalonWorker = viewModel::adminSaveSalonWorker,
                    onDeleteSalonWorker = viewModel::adminDeleteSalonWorker,
                    onModerateReview = viewModel::moderateReview,
                    onDeleteReview = viewModel::deleteReview,
                    onSaveOffer = viewModel::saveOffer,
                    onSaveHostingerUrl = viewModel::saveAndTestHostingerUrl,
                    onTestAdminAlert = viewModel::testAdminBookingAlert,
                    onTestTechnicianAlert = viewModel::testTechnicianJobAlert
                )
                AlertTopBanner(
                    banner = uiState.activeAlertBanner,
                    onDismiss = viewModel::dismissAlertBanner,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }
        }
        return
    }

    val isExpandedScreen = LocalConfiguration.current.screenWidthDp >= 600
    val tabStateHolder = rememberSaveableStateHolder()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (!isExpandedScreen) {
                NavigationBar {
                    AppTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
        ) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (isExpandedScreen) {
                    NavigationRail {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) }
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    tabStateHolder.SaveableStateProvider(currentTab.route) {
                        when (currentTab) {
                            AppTab.HOME -> HomeScreen(
                                uiState = uiState,
                                onSelectCategory = viewModel::selectCategory,
                                onToggleAvailableOnly = viewModel::toggleOnlyAvailable,
                                onSearchChange = viewModel::updateSearchQuery,
                                onConfirmBooking = viewModel::createBooking,
                                onSubmitReview = viewModel::submitReview,
                                onSyncClick = viewModel::syncNow,
                                onOpenAdminTab = { showOwnerDashboard = true },
                                onOpenSalonTab = { currentTab = AppTab.SALON },
                                onOpenBookingsTab = { currentTab = AppTab.BOOKINGS }
                            )

                            AppTab.SALON -> SalonScreen(
                                uiState = uiState,
                                onBookSalonSlot = { worker, services, dateKey, startMin, label, epoch ->
                                    viewModel.createSalonBooking(
                                        worker = worker,
                                        selectedServices = services,
                                        dateKey = dateKey,
                                        slotStartMinute = startMin,
                                        slotLabel = label,
                                        slotEpochMillis = epoch
                                    )
                                },
                                onLoginSalonWorker = viewModel::loginSalonWorker,
                                onLogoutSalonWorker = viewModel::logoutSalonWorker,
                                onUpdateSalonWorkerSchedule = viewModel::updateSalonWorkerSelfControl,
                                onSaveSalonService = viewModel::saveSalonServiceItem,
                                onDeleteSalonService = viewModel::deleteSalonServiceItem,
                                onUpdateSalonBookingStatus = viewModel::updateSalonBookingStatus,
                                onSaveSalonOffer = viewModel::saveSalonOfferByWorker,
                                onTestSalonAlert = viewModel::testSalonWorkerAndReminderAlert,
                                onRefreshSilently = viewModel::refreshSalonSilently
                            )

                            AppTab.BOOKINGS -> BookingsScreen(
                                uiState = uiState,
                                onSimulateVisitAlert = viewModel::testCustomerVisitAlert,
                                onSimulateTechnicianAlert = viewModel::testTechnicianJobAlert,
                                onToggleTechAvailability = viewModel::toggleWorkerAvailability,
                                onMarkJobCompleted = { bookingId ->
                                    viewModel.updateBookingStatus(bookingId, BookingStatus.COMPLETED)
                                },
                                onCancelSalonBooking = { salonBookingId ->
                                    viewModel.updateSalonBookingStatus(salonBookingId, BookingStatus.CANCELLED)
                                },
                                onRefreshSilently = viewModel::refreshBookingsSilently,
                                onManualSync = viewModel::syncNow
                            )

                            AppTab.HELP -> HelpScreen(
                                session = uiState.session,
                                onUpdateProfile = viewModel::updateCustomerProfile,
                                onLogout = {
                                    viewModel.logoutCustomer()
                                    showOwnerDashboard = false
                                    currentTab = AppTab.HOME
                                }
                            )
                        }
                    }
                }
            }

            AlertTopBanner(
                banner = uiState.activeAlertBanner,
                onDismiss = viewModel::dismissAlertBanner,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}
