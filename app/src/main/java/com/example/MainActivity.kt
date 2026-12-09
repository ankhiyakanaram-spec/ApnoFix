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
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.BookmarkAdded
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.BookmarkAdded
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.ApnoFixViewModel
import com.example.ui.components.AlertTopBanner
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.BookingsScreen
import com.example.ui.screens.HelpScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.ApnoFixTheme

enum class AppTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Filled.Home, Icons.Outlined.Home),
    BOOKINGS("bookings", "Bookings", Icons.Filled.BookmarkAdded, Icons.Outlined.BookmarkAdded),
    ADMIN("admin", "Owner", Icons.Filled.AdminPanelSettings, Icons.Outlined.AdminPanelSettings),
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

    var showSplash by remember { mutableStateOf(true) }
    var currentTab by remember { mutableStateOf(AppTab.HOME) }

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
            onLoginSubmit = { name, phone, address, simVerified ->
                viewModel.loginCustomer(name, phone, address, simVerified)
            }
        )
        return
    }

    if (currentTab != AppTab.HOME) {
        BackHandler { currentTab = AppTab.HOME }
    }

    val isExpandedScreen = LocalConfiguration.current.screenWidthDp >= 600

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
                    when (currentTab) {
                        AppTab.HOME -> HomeScreen(
                            uiState = uiState,
                            onSelectCategory = viewModel::selectCategory,
                            onToggleAvailableOnly = viewModel::toggleOnlyAvailable,
                            onSearchChange = viewModel::updateSearchQuery,
                            onConfirmBooking = viewModel::createBooking,
                            onSubmitReview = viewModel::submitReview,
                            onSyncClick = viewModel::syncNow,
                            onOpenAdminTab = { currentTab = AppTab.ADMIN }
                        )

                        AppTab.BOOKINGS -> BookingsScreen(
                            uiState = uiState,
                            onSimulateVisitAlert = viewModel::testCustomerVisitAlert,
                            onSimulateTechnicianAlert = viewModel::testTechnicianJobAlert,
                            onToggleTechAvailability = viewModel::toggleWorkerAvailability,
                            onMarkJobCompleted = { bookingId ->
                                viewModel.updateBookingStatus(bookingId, com.example.data.local.BookingStatus.COMPLETED)
                            }
                        )

                        AppTab.ADMIN -> AdminDashboardScreen(
                            uiState = uiState,
                            onUnlockOrClaimPin = { pin, verifiedOwnerPhone ->
                                viewModel.claimOrUnlockAdmin(pin, verifiedOwnerPhone)
                            },
                            onLockAdmin = viewModel::lockAdmin,
                            onDispatchBooking = viewModel::dispatchTechnician,
                            onUpdateBookingStatus = viewModel::updateBookingStatus,
                            onSaveWorker = viewModel::saveWorker,
                            onToggleAvailability = viewModel::toggleWorkerAvailability,
                            onDeleteWorker = viewModel::deleteWorker,
                            onModerateReview = viewModel::moderateReview,
                            onDeleteReview = viewModel::deleteReview,
                            onSaveOffer = viewModel::saveOffer,
                            onSaveHostingerUrl = viewModel::saveAndTestHostingerUrl,
                            onTestAdminAlert = viewModel::testAdminBookingAlert,
                            onTestTechnicianAlert = viewModel::testTechnicianJobAlert
                        )

                        AppTab.HELP -> HelpScreen(
                            session = uiState.session,
                            onLogout = {
                                viewModel.logoutCustomer()
                                currentTab = AppTab.HOME
                            }
                        )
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
