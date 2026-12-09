package com.example.ui.screens

import android.Manifest
import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.local.BookingEntity
import com.example.data.local.BookingStatus
import com.example.data.local.OfferEntity
import com.example.data.local.ReviewEntity
import com.example.data.local.SalonWorkerEntity
import com.example.data.local.ServiceCategory
import com.example.data.local.WorkerAvailability
import com.example.data.local.WorkerEntity
import com.example.sim.SimPhoneDetector
import com.example.ui.ApnoFixUiState
import com.example.ui.components.AvailabilityBadge
import com.example.ui.theme.ApnoAmber
import com.example.ui.theme.ApnoCobalt
import com.example.ui.theme.ApnoCobaltDark
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusAvailableBg
import com.google.android.gms.auth.api.identity.Identity

@Composable
fun AdminDashboardScreen(
    uiState: ApnoFixUiState,
    onBackFromOwner: () -> Unit,
    onUnlockOrClaimPin: (pin: String, verifiedOwnerPhone: String) -> Unit,
    onLockAdmin: () -> Unit,
    onDispatchBooking: (BookingEntity) -> Unit,
    onUpdateBookingStatus: (Int, BookingStatus) -> Unit,
    onSaveWorker: (WorkerEntity) -> Unit,
    onToggleAvailability: (Int, WorkerAvailability) -> Unit,
    onDeleteWorker: (Int) -> Unit,
    onSaveSalonWorker: (SalonWorkerEntity) -> Unit,
    onDeleteSalonWorker: (Int) -> Unit,
    onModerateReview: (ReviewEntity, Boolean, String?) -> Unit,
    onDeleteReview: (ReviewEntity) -> Unit,
    onSaveOffer: (OfferEntity) -> Unit,
    onSaveHostingerUrl: (String) -> Unit,
    onTestAdminAlert: () -> Unit,
    onTestTechnicianAlert: () -> Unit
) {
    if (!uiState.isAdminUnlocked) {
        AdminPinGate(
            isClaimed = uiState.session.isAdminPinClaimed,
            currentSessionPhone = uiState.session.phone,
            onBack = onBackFromOwner,
            onSubmitPin = onUnlockOrClaimPin
        )
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var editingWorker by remember { mutableStateOf<WorkerEntity?>(null) }
    var showAddWorkerDialog by remember { mutableStateOf(false) }
    var editingSalonWorker by remember { mutableStateOf<SalonWorkerEntity?>(null) }
    var showAddSalonWorkerDialog by remember { mutableStateOf(false) }

    val tabs = listOf(
        "Bookings (${uiState.allBookings.size})",
        "Workers (${uiState.workers.size})",
        "Salon (${uiState.salonWorkers.size})",
        "Reports",
        "Reviews (${uiState.reviews.size})",
        "Offer & Hostinger"
    )

    Scaffold(
        floatingActionButton = {
            if (selectedTab == 1 || selectedTab == 2) {
                FloatingActionButton(
                    onClick = {
                        if (selectedTab == 1) showAddWorkerDialog = true
                        else showAddSalonWorkerDialog = true
                    },
                    containerColor = ApnoCobalt,
                    modifier = Modifier.testTag("admin_add_worker_fab")
                ) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = if (selectedTab == 1) "Add Worker" else "Add Salon Worker",
                        tint = androidx.compose.ui.graphics.Color.White
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(
                        onClick = onBackFromOwner,
                        modifier = Modifier.testTag("owner_back_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to App"
                        )
                    }
                    Column {
                        Text(
                            text = "Owner Dashboard",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Workers, Salon IDs, Reports & Alerts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onTestAdminAlert) {
                        Icon(Icons.Filled.NotificationsActive, contentDescription = "Test Admin Booking Ring", tint = ApnoAmber)
                    }
                    IconButton(onClick = onTestTechnicianAlert) {
                        Icon(Icons.Filled.DirectionsRun, contentDescription = "Test Technician Job Alert", tint = StatusAvailable)
                    }
                    IconButton(onClick = onLockAdmin) {
                        Icon(Icons.Filled.Lock, contentDescription = "Lock Admin")
                    }
                }
            }

            ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 16.dp) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, fontWeight = FontWeight.SemiBold) }
                    )
                }
            }

            when (selectedTab) {
                0 -> AdminBookingsTab(
                    bookings = uiState.allBookings,
                    onDispatch = onDispatchBooking,
                    onUpdateStatus = onUpdateBookingStatus
                )
                1 -> AdminWorkersTab(
                    workers = uiState.workers,
                    onToggleAvailability = onToggleAvailability,
                    onEditWorker = { editingWorker = it },
                    onDeleteWorker = onDeleteWorker
                )
                2 -> AdminSalonWorkersTab(
                    salonWorkers = uiState.salonWorkers,
                    onEditSalonWorker = { editingSalonWorker = it },
                    onDeleteSalonWorker = onDeleteSalonWorker
                )
                3 -> AdminReportsTab(uiState = uiState)
                4 -> AdminReviewsTab(
                    reviews = uiState.reviews,
                    workers = uiState.workers,
                    onModerate = onModerateReview,
                    onDelete = onDeleteReview
                )
                5 -> AdminOfferAndHostingerTab(
                    offer = uiState.offer,
                    currentHostingerUrl = uiState.session.hostingerUrl,
                    onSaveOffer = onSaveOffer,
                    onSaveHostingerUrl = onSaveHostingerUrl
                )
            }
        }
    }

    if (showAddWorkerDialog || editingWorker != null) {
        WorkerEditorDialog(
            initial = editingWorker,
            onDismiss = {
                showAddWorkerDialog = false
                editingWorker = null
            },
            onSave = { worker ->
                onSaveWorker(worker)
                showAddWorkerDialog = false
                editingWorker = null
            }
        )
    }

    if (showAddSalonWorkerDialog || editingSalonWorker != null) {
        SalonWorkerEditorDialog(
            initial = editingSalonWorker,
            onDismiss = {
                showAddSalonWorkerDialog = false
                editingSalonWorker = null
            },
            onSave = { sw ->
                onSaveSalonWorker(sw)
                showAddSalonWorkerDialog = false
                editingSalonWorker = null
            }
        )
    }
}

@Composable
private fun AdminPinGate(
    isClaimed: Boolean,
    currentSessionPhone: String,
    onBack: () -> Unit,
    onSubmitPin: (pin: String, verifiedOwnerPhone: String) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity

    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var verifiedOwnerPhone by remember { mutableStateOf("") }
    var simStatusMessage by remember { mutableStateOf("Checking device SIM ${SimPhoneDetector.OWNER_REQUIRED_SIM_LAST10}...") }
    var error by remember { mutableStateOf<String?>(null) }

    val isOwnerSimVerified = SimPhoneDetector.isOwnerSim(verifiedOwnerPhone)

    fun evaluateSimNumber(detectedRaw: String?, sourceLabel: String) {
        val clean = SimPhoneDetector.normalizeIndianPhone(detectedRaw)
        if (SimPhoneDetector.isOwnerSim(clean)) {
            verifiedOwnerPhone = clean
            simStatusMessage = "Owner SIM Verified ($clean via $sourceLabel)"
            error = null
        } else if (clean.isNotBlank()) {
            error = "Detected SIM $clean does not match Owner SIM ${SimPhoneDetector.OWNER_REQUIRED_SIM_LAST10}."
            simStatusMessage = "Owner SIM ${SimPhoneDetector.OWNER_REQUIRED_SIM_LAST10} not selected."
        }
    }

    val ownerPhoneHintLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            try {
                val picked = Identity.getSignInClient(context).getPhoneNumberFromIntent(result.data)
                evaluateSimNumber(picked, "SIM Picker")
                return@rememberLauncherForActivityResult
            } catch (_: Exception) {
            }
        }
        val subs = SimPhoneDetector.readActiveSimNumbers(context)
        val matched = subs.firstOrNull { SimPhoneDetector.isOwnerSim(it.number) }
        if (matched != null) {
            evaluateSimNumber(matched.number, matched.carrierLabel)
        } else {
            error = "Owner SIM ${SimPhoneDetector.OWNER_REQUIRED_SIM_LAST10} must be inserted in this mobile."
        }
    }

    val readPhonePermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val subs = SimPhoneDetector.readActiveSimNumbers(context)
            val matched = subs.firstOrNull { SimPhoneDetector.isOwnerSim(it.number) }
            if (matched != null) {
                evaluateSimNumber(matched.number, matched.carrierLabel)
                return@rememberLauncherForActivityResult
            }
        }
        if (activity != null) {
            SimPhoneDetector.requestGooglePhoneNumberHint(
                activity = activity,
                onIntentReady = { ownerPhoneHintLauncher.launch(it) },
                onUnavailable = {
                    error = "Insert SIM ${SimPhoneDetector.OWNER_REQUIRED_SIM_LAST10} to verify Owner access."
                }
            )
        }
    }

    fun triggerOwnerSimVerification() {
        if (SimPhoneDetector.isOwnerSim(currentSessionPhone)) {
            evaluateSimNumber(currentSessionPhone, "Active Login SIM")
            return
        }
        val subs = SimPhoneDetector.readActiveSimNumbers(context)
        val matched = subs.firstOrNull { SimPhoneDetector.isOwnerSim(it.number) }
        if (matched != null) {
            evaluateSimNumber(matched.number, matched.carrierLabel)
            return
        }
        if (activity != null) {
            simStatusMessage = "Select Owner SIM (${SimPhoneDetector.OWNER_REQUIRED_SIM_LAST10})..."
            SimPhoneDetector.requestGooglePhoneNumberHint(
                activity = activity,
                onIntentReady = { ownerPhoneHintLauncher.launch(it) },
                onUnavailable = {
                    if (!SimPhoneDetector.hasReadPhoneNumbersPermission(context)) {
                        readPhonePermLauncher.launch(Manifest.permission.READ_PHONE_NUMBERS)
                    } else {
                        error = "Owner SIM ${SimPhoneDetector.OWNER_REQUIRED_SIM_LAST10} not detected on device."
                    }
                }
            )
        } else {
            error = "Owner SIM ${SimPhoneDetector.OWNER_REQUIRED_SIM_LAST10} required on mobile device."
        }
    }

    LaunchedEffect(currentSessionPhone) {
        if (SimPhoneDetector.isOwnerSim(currentSessionPhone)) {
            evaluateSimNumber(currentSessionPhone, "Active Login SIM")
        } else {
            val subs = SimPhoneDetector.readActiveSimNumbers(context)
            val matched = subs.firstOrNull { SimPhoneDetector.isOwnerSim(it.number) }
            if (matched != null) {
                evaluateSimNumber(matched.number, matched.carrierLabel)
            } else {
                simStatusMessage = "SIM ${SimPhoneDetector.OWNER_REQUIRED_SIM_LAST10} required in mobile for Owner Login"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start
        ) {
            TextButton(onClick = onBack, modifier = Modifier.testTag("owner_gate_back_button")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                Spacer(modifier = Modifier.width(6.dp))
                Text("Back to Home")
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(72.dp)
        ) {
            Icon(
                Icons.Filled.AdminPanelSettings,
                contentDescription = null,
                tint = ApnoCobalt,
                modifier = Modifier.padding(18.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = if (isClaimed) "Owner Dashboard Locked" else "First-Time Owner Setup",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Only mobile with active Owner SIM (${SimPhoneDetector.OWNER_REQUIRED_SIM_LAST10}) can unlock this dashboard.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))

        Surface(
            color = if (isOwnerSimVerified) StatusAvailableBg else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (isOwnerSimVerified) Icons.Filled.VerifiedUser else Icons.Filled.SimCard,
                    contentDescription = "Owner SIM Status",
                    tint = if (isOwnerSimVerified) StatusAvailable else ApnoCobalt,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = simStatusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isOwnerSimVerified) StatusAvailable else ApnoCobaltDark,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.weight(1f)
                )
                if (isOwnerSimVerified) {
                    Icon(
                        imageVector = Icons.Filled.CheckCircle,
                        contentDescription = "SIM Verified",
                        tint = StatusAvailable,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        if (!isOwnerSimVerified) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = { triggerOwnerSimVerification() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("verify_owner_sim_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Filled.SimCard, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Verify Owner SIM (${SimPhoneDetector.OWNER_REQUIRED_SIM_LAST10})")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        OutlinedTextField(
            value = pin,
            onValueChange = { pin = it; error = null },
            enabled = isOwnerSimVerified,
            label = { Text(if (isClaimed) "Owner PIN" else "Choose Owner PIN") },
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_pin_input")
        )

        if (!isClaimed) {
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = confirmPin,
                onValueChange = { confirmPin = it; error = null },
                enabled = isOwnerSimVerified,
                label = { Text("Confirm Owner PIN") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        error?.let {
            Spacer(modifier = Modifier.height(8.dp))
            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = {
                when {
                    !isOwnerSimVerified -> {
                        error = "First verify Owner SIM (${SimPhoneDetector.OWNER_REQUIRED_SIM_LAST10}) in this phone."
                        triggerOwnerSimVerification()
                    }
                    pin.trim().length < 4 -> error = "PIN must be at least 4 digits"
                    !isClaimed && pin != confirmPin -> error = "PINs do not match"
                    else -> onSubmitPin(pin.trim(), verifiedOwnerPhone)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("admin_unlock_button"),
            shape = RoundedCornerShape(14.dp)
        ) {
            Text(if (isClaimed) "Unlock Dashboard" else "Save PIN & Open Dashboard", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AdminBookingsTab(
    bookings: List<BookingEntity>,
    onDispatch: (BookingEntity) -> Unit,
    onUpdateStatus: (Int, BookingStatus) -> Unit
) {
    if (bookings.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("No customer bookings yet.", style = MaterialTheme.typography.titleMedium)
            Text("When customers book a worker, your phone rings and orders appear here.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(bookings, key = { it.id }) { booking ->
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("#${booking.id} • ${booking.customerName}", fontWeight = FontWeight.Bold)
                        Text(booking.status.label, color = ApnoCobalt, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    }
                    Text("${booking.customerPhone} • ${booking.customerAddress}", style = MaterialTheme.typography.bodySmall)
                    Text("Worker: ${booking.workerName} (${booking.category.shortLabel})", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
                    Text("Problem: ${booking.problemNote} (${booking.preferredSlot})", style = MaterialTheme.typography.bodySmall)

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (booking.status == BookingStatus.PENDING) {
                            Button(
                                onClick = { onDispatch(booking) },
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = StatusAvailable)
                            ) {
                                Icon(Icons.Filled.DirectionsRun, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Dispatch (Alert Cust + Tech)")
                            }
                        }
                        if (booking.status == BookingStatus.DISPATCHED) {
                            Button(
                                onClick = { onUpdateStatus(booking.id, BookingStatus.COMPLETED) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Mark Completed")
                            }
                        }
                        if (booking.status != BookingStatus.COMPLETED && booking.status != BookingStatus.CANCELLED) {
                            OutlinedButton(onClick = { onUpdateStatus(booking.id, BookingStatus.CANCELLED) }) {
                                Text("Cancel")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminWorkersTab(
    workers: List<WorkerEntity>,
    onToggleAvailability: (Int, WorkerAvailability) -> Unit,
    onEditWorker: (WorkerEntity) -> Unit,
    onDeleteWorker: (Int) -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(workers, key = { it.id }) { worker ->
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(worker.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("${worker.category.shortLabel} • Rs.${worker.visitChargeInr} • ${worker.villageArea}", style = MaterialTheme.typography.bodySmall)
                        }
                        AvailabilityBadge(worker.availability)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WorkerAvailability.entries.forEach { state ->
                            FilterChip(
                                selected = worker.availability == state,
                                onClick = { onToggleAvailability(worker.id, state) },
                                label = { Text(state.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { onEditWorker(worker) }) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Edit Profile")
                        }
                        TextButton(onClick = { onDeleteWorker(worker.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Remove", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminReviewsTab(
    reviews: List<ReviewEntity>,
    workers: List<WorkerEntity>,
    onModerate: (ReviewEntity, Boolean, String?) -> Unit,
    onDelete: (ReviewEntity) -> Unit
) {
    var replyingReview by remember { mutableStateOf<ReviewEntity?>(null) }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(reviews, key = { it.id }) { rev ->
            val workerName = workers.firstOrNull { it.id == rev.workerId }?.name ?: "Worker #${rev.workerId}"
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${rev.customerName} -> $workerName", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        Row {
                            repeat(rev.rating) {
                                Icon(Icons.Filled.Star, contentDescription = null, tint = ApnoAmber, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                    Text(rev.comment, style = MaterialTheme.typography.bodySmall)
                    if (!rev.adminReply.isNullOrBlank()) {
                        Text("Reply: ${rev.adminReply}", style = MaterialTheme.typography.labelSmall, color = ApnoCobalt)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { onModerate(rev, !rev.isVisible, rev.adminReply) }) {
                            Icon(if (rev.isVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (rev.isVisible) "Visible" else "Hidden")
                        }
                        OutlinedButton(onClick = { replyingReview = rev }) {
                            Text("Reply")
                        }
                        TextButton(onClick = { onDelete(rev) }) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    replyingReview?.let { target ->
        var replyText by remember { mutableStateOf(target.adminReply.orEmpty()) }
        AlertDialog(
            onDismissRequest = { replyingReview = null },
            title = { Text("Reply to ${target.customerName}") },
            text = {
                OutlinedTextField(
                    value = replyText,
                    onValueChange = { replyText = it },
                    label = { Text("Owner Reply") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    onModerate(target, target.isVisible, replyText.trim())
                    replyingReview = null
                }) {
                    Text("Save Reply")
                }
            },
            dismissButton = {
                TextButton(onClick = { replyingReview = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AdminOfferAndHostingerTab(
    offer: OfferEntity?,
    currentHostingerUrl: String,
    onSaveOffer: (OfferEntity) -> Unit,
    onSaveHostingerUrl: (String) -> Unit
) {
    var title by remember(offer) { mutableStateOf(offer?.title ?: "New Customer Welcome Offer") }
    var subtitle by remember(offer) { mutableStateOf(offer?.subtitle ?: "20% OFF up to Rs.100 on 1st booking") }
    var promoCode by remember(offer) { mutableStateOf(offer?.promoCode ?: "APNOFIRST20") }
    var percent by remember(offer) { mutableStateOf((offer?.discountPercent ?: 20).toString()) }
    var maxDiscount by remember(offer) { mutableStateOf((offer?.maxDiscountInr ?: 100).toString()) }
    var isActive by remember(offer) { mutableStateOf(offer?.isActive ?: true) }
    var hostingerUrl by remember(currentHostingerUrl) { mutableStateOf(currentHostingerUrl) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("New Customer Offer Settings", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Offer Active for New Customers")
                    Switch(checked = isActive, onCheckedChange = { isActive = it })
                }
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Offer Title") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = subtitle, onValueChange = { subtitle = it }, label = { Text("Offer Subtitle") }, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = promoCode, onValueChange = { promoCode = it.uppercase() }, label = { Text("Code") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = percent, onValueChange = { percent = it.filter { ch -> ch.isDigit() } }, label = { Text("% Off") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(0.7f))
                    OutlinedTextField(value = maxDiscount, onValueChange = { maxDiscount = it.filter { ch -> ch.isDigit() } }, label = { Text("Max Rs") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(0.8f))
                }
                Button(
                    onClick = {
                        onSaveOffer(
                            OfferEntity(
                                id = 1,
                                title = title.trim(),
                                subtitle = subtitle.trim(),
                                promoCode = promoCode.trim(),
                                discountPercent = percent.toIntOrNull() ?: 20,
                                maxDiscountInr = maxDiscount.toIntOrNull() ?: 100,
                                isActive = isActive
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save New Customer Offer")
                }
            }
        }

        Card(shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CloudDone, contentDescription = null, tint = ApnoCobalt)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Hostinger PHP/MySQL Backend URL", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = "Upload hostinger-backend/api.php & config.php to public_html/apnofix-api/ on your Hostinger hosting, then paste the HTTPS URL below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = hostingerUrl,
                    onValueChange = { hostingerUrl = it },
                    label = { Text("Hostinger API URL (HTTPS)") },
                    placeholder = { Text("https://yourdomain.com/apnofix-api/") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onSaveHostingerUrl(hostingerUrl) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Save & Test Hostinger Connection")
                }
            }
        }

        val context = LocalContext.current
        val fcmConfigured = remember {
            com.example.alerts.ApnoFixMessagingService.isFirebaseConfigured(context)
        }
        Card(shape = RoundedCornerShape(18.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = if (fcmConfigured) StatusAvailable else ApnoAmber)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Free Firebase Push Alerts (FCM)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Text(
                    text = if (fcmConfigured) {
                        "Firebase Cloud Messaging is active on this build! Background Admin & Customer alerts will deliver even when the app is closed."
                    } else {
                        "Currently using Hostinger live polling + local ringtone alerts. To enable background FCM push when closed, add google-services.json from Firebase Console into app/ and upload your Firebase service-account JSON to Hostinger."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WorkerEditorDialog(
    initial: WorkerEntity?,
    onDismiss: () -> Unit,
    onSave: (WorkerEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: ServiceCategory.ELECTRICIAN) }
    var specialty by remember { mutableStateOf(initial?.specialty ?: "") }
    var villageArea by remember { mutableStateOf(initial?.villageArea ?: "Nokhra & Nearby Villages") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var experience by remember { mutableStateOf((initial?.experienceYears ?: 3).toString()) }
    var visitFee by remember { mutableStateOf((initial?.visitChargeInr ?: 150).toString()) }
    var bio by remember { mutableStateOf(initial?.bio ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Skilled Worker" else "Edit Worker Profile") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Worker Name") }, singleLine = true)
                Text("Category", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ServiceCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.shortLabel) }
                        )
                    }
                }
                OutlinedTextField(value = specialty, onValueChange = { specialty = it }, label = { Text("Specialty") })
                OutlinedTextField(value = villageArea, onValueChange = { villageArea = it }, label = { Text("Village / Coverage Area") })
                OutlinedTextField(value = phone, onValueChange = { phone = it.filter { ch -> ch.isDigit() } }, label = { Text("Phone Number") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = experience, onValueChange = { experience = it.filter { ch -> ch.isDigit() } }, label = { Text("Exp (yrs)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                    OutlinedTextField(value = visitFee, onValueChange = { visitFee = it.filter { ch -> ch.isDigit() } }, label = { Text("Visit Rs.") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Short Bio") }, minLines = 2)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isNotEmpty()) {
                        onSave(
                            WorkerEntity(
                                id = initial?.id ?: 0,
                                name = name.trim(),
                                category = category,
                                specialty = specialty.trim().ifBlank { category.label },
                                villageArea = villageArea.trim(),
                                phone = phone.trim(),
                                experienceYears = experience.toIntOrNull() ?: 2,
                                visitChargeInr = visitFee.toIntOrNull() ?: 150,
                                availability = initial?.availability ?: WorkerAvailability.AVAILABLE,
                                bio = bio.trim(),
                                rating = initial?.rating ?: 5.0,
                                reviewCount = initial?.reviewCount ?: 0
                            )
                        )
                    }
                }
            ) {
                Text("Save Worker")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
