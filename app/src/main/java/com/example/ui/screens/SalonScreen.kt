package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccessAlarm
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.BookingStatus
import com.example.data.local.OfferEntity
import com.example.data.local.SalonBookingEntity
import com.example.data.local.SalonServiceItemEntity
import com.example.data.local.SalonWorkerEntity
import com.example.data.local.WorkerAvailability
import com.example.sim.SimPhoneDetector
import com.example.ui.ApnoFixUiState
import com.example.ui.components.AvailabilityBadge
import com.example.ui.components.NewCustomerOfferCard
import com.example.ui.theme.ApnoAmber
import com.example.ui.theme.ApnoCobalt
import com.example.ui.theme.ApnoCobaltDark
import com.example.ui.theme.OfferAccent
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusBusy
import com.example.ui.theme.StatusBusyBg
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

private val BookedRedBg = Color(0xFFFEE2E2)
private val BookedRedFg = Color(0xFFDC2626)
private val BookedRedBorder = Color(0xFFFCA5A5)

data class SalonDateOption(
    val dateKey: String,
    val label: String,
    val isToday: Boolean,
    val dayStartEpochMillis: Long
)

data class SalonTimeSlotUi(
    val startMinute: Int,
    val endMinute: Int,
    val label: String,
    val epochMillis: Long,
    val isBooked: Boolean,
    val isBlocked: Boolean,
    val isPast: Boolean,
    val durationMinutes: Int = (endMinute - startMinute).coerceAtLeast(5)
) {
    val isAvailable: Boolean get() = !isBooked && !isBlocked && !isPast
}

@Composable
fun SalonScreen(
    uiState: ApnoFixUiState,
    onBookSalonSlot: (
        worker: SalonWorkerEntity,
        selectedServices: List<SalonServiceItemEntity>,
        dateKey: String,
        slotStartMinute: Int,
        slotLabel: String,
        slotEpochMillis: Long
    ) -> Unit,
    onLoginSalonWorker: (passcode: String, verifiedPhone: String) -> Unit,
    onLogoutSalonWorker: () -> Unit,
    onUpdateSalonWorkerSchedule: (SalonWorkerEntity) -> Unit,
    onSaveSalonService: (SalonServiceItemEntity, SalonWorkerEntity) -> Unit,
    onDeleteSalonService: (Int, SalonWorkerEntity) -> Unit,
    onUpdateSalonBookingStatus: (Int, BookingStatus, SalonWorkerEntity?) -> Unit,
    onSaveSalonOffer: (OfferEntity, SalonWorkerEntity) -> Unit,
    onTestSalonAlert: (isReminder: Boolean) -> Unit,
    onRefreshSilently: () -> Unit = {}
) {
    val isRegisteredSalonWorker = remember(uiState.salonWorkers, uiState.session.phone) {
        uiState.session.phone.isNotBlank() && uiState.salonWorkers.any {
            it.phone.isNotBlank() && SimPhoneDetector.isSamePhone(uiState.session.phone, it.phone)
        }
    }
    var workerDeskMode by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            onRefreshSilently()
            delay(15_000L)
        }
    }

    LaunchedEffect(isRegisteredSalonWorker, uiState.salonWorkers) {
        if (uiState.salonWorkers.isNotEmpty() && !isRegisteredSalonWorker) {
            workerDeskMode = false
        }
    }

    BackHandler(enabled = workerDeskMode) {
        workerDeskMode = false
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Header with compact corner-only Worker Login icon (visible ONLY to registered Salon Worker phone)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Hair Salon & Slots",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (workerDeskMode && isRegisteredSalonWorker) "Salon Worker Desk & Controls" else "Service-Wise Live Slots • No Overlap",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isRegisteredSalonWorker) {
                IconButton(
                    onClick = { workerDeskMode = !workerDeskMode },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("salon_worker_corner_icon")
                ) {
                    Icon(
                        imageVector = if (workerDeskMode) {
                            Icons.AutoMirrored.Filled.ArrowBack
                        } else {
                            Icons.Filled.Lock
                        },
                        contentDescription = if (workerDeskMode) "Back to Salon Booking" else "Salon Worker Login",
                        tint = if (workerDeskMode) ApnoCobalt else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        if (workerDeskMode && isRegisteredSalonWorker) {
            SalonWorkerDeskView(
                uiState = uiState,
                onLogin = onLoginSalonWorker,
                onLogout = onLogoutSalonWorker,
                onUpdateWorker = onUpdateSalonWorkerSchedule,
                onSaveService = onSaveSalonService,
                onDeleteService = onDeleteSalonService,
                onUpdateBookingStatus = onUpdateSalonBookingStatus,
                onSaveSalonOffer = onSaveSalonOffer,
                onTestSalonAlert = onTestSalonAlert
            )
        } else {
            CustomerSalonBookingView(
                uiState = uiState,
                onBookSalonSlot = onBookSalonSlot
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomerSalonBookingView(
    uiState: ApnoFixUiState,
    onBookSalonSlot: (
        worker: SalonWorkerEntity,
        selectedServices: List<SalonServiceItemEntity>,
        dateKey: String,
        slotStartMinute: Int,
        slotLabel: String,
        slotEpochMillis: Long
    ) -> Unit
) {
    val context = LocalContext.current
    val workers = uiState.salonWorkers
    var selectedWorkerId by rememberSaveable { mutableIntStateOf(0) }
    val selectedWorker = workers.firstOrNull { it.id == selectedWorkerId } ?: workers.firstOrNull()

    val workerServices = remember(uiState.salonServices, selectedWorker?.id) {
        if (selectedWorker == null) emptyList()
        else uiState.salonServices.filter { it.salonWorkerId == selectedWorker.id && it.isActive }
    }

    var selectedServiceIds by remember(selectedWorker?.id) {
        mutableStateOf(emptySet<Int>())
    }
    var rateCardExpanded by remember { mutableStateOf(false) }

    val chosenServices = workerServices.filter { it.id in selectedServiceIds }
    val requiredDurationMinutes = if (chosenServices.isNotEmpty()) {
        chosenServices.sumOf { it.durationMinutes.coerceAtLeast(5) }.coerceIn(5, 240)
    } else {
        (selectedWorker?.slotDurationMinutes ?: 20).coerceIn(10, 60)
    }

    val dateOptions = remember { buildNext3DaysOptions() }
    var selectedDateIndex by rememberSaveable { mutableIntStateOf(0) }
    val selectedDate = dateOptions[selectedDateIndex]

    var currentMinute by remember {
        val cal = Calendar.getInstance()
        mutableIntStateOf(cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE))
    }
    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000L)
            val cal = Calendar.getInstance()
            currentMinute = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        }
    }

    val slots = remember(selectedWorker, selectedDate, uiState.salonBookings, requiredDurationMinutes, currentMinute) {
        if (selectedWorker == null) emptyList()
        else generateSalonSlots(
            worker = selectedWorker,
            dateOption = selectedDate,
            bookings = uiState.salonBookings,
            requiredDurationMinutes = requiredDurationMinutes,
            nowMinuteOverride = currentMinute
        )
    }

    val nextFreeSlot = slots.firstOrNull { it.isAvailable }
    var selectedSlotMinute by remember(selectedWorker?.id, selectedDate.dateKey, requiredDurationMinutes) {
        mutableStateOf(nextFreeSlot?.startMinute)
    }
    val selectedSlot = slots.firstOrNull { it.startMinute == selectedSlotMinute && it.isAvailable }
        ?: nextFreeSlot
    val rawTotalPrice = chosenServices.sumOf { it.priceInr }
    val activeSalonOffer = uiState.salonOffer
    val salonDiscountInr = if (uiState.isEligibleForSalonOffer && activeSalonOffer != null && activeSalonOffer.isActive && rawTotalPrice > 0) {
        (rawTotalPrice * activeSalonOffer.discountPercent / 100.0).roundToInt().coerceAtMost(activeSalonOffer.maxDiscountInr)
    } else 0
    val totalPrice = (rawTotalPrice - salonDiscountInr).coerceAtLeast(0)
    val customerListState = rememberLazyListState()

    LazyColumn(
        state = customerListState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Salon Hero Banner
        item(key = "salon_hero") {
            Card(
                shape = RoundedCornerShape(22.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(164.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_slider_salon),
                        contentDescription = "Hair Salon Booking",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(Color.Transparent, Color(0xCC0A193A))
                                )
                            )
                    )
                    Surface(
                        color = ApnoAmber,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = "SERVICE-WISE LIVE SLOTS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF1E1B00),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(14.dp)
                    ) {
                        Text(
                            text = "Apna Time Slot Book Karein",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Red = Booked • 5 min pehle phone par Ring Alert",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }
            }
        }

        // Next Free Turn & 5-Min Alert Card
        item(key = "salon_next_free") {
            Surface(
                color = StatusAvailableBg,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.AccessAlarm, contentDescription = null, tint = StatusAvailable)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (nextFreeSlot != null) {
                                "Next Free Baari: ${nextFreeSlot.label}"
                            } else {
                                "Aaj ke sabhi slots full hain • Kal ka slot chunein"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = StatusAvailable
                        )
                        Text(
                            text = "Slot se 5 minute pehle customer phone par Ring & Alert bajega.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }

        // Salon Welcome Offer Card
        uiState.salonOffer?.let { sOffer ->
            item(key = "salon_offer") {
                NewCustomerOfferCard(
                    offer = sOffer,
                    isEligible = uiState.isEligibleForSalonOffer,
                    horizontalPadding = 0.dp
                )
            }
        }

        // Salon Worker Selector (if multiple created by Owner)
        if (workers.isNotEmpty()) {
            item(key = "salon_worker_picker") {
                Text("Select Salon / Barber", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    workers.forEach { w ->
                        val isSelected = selectedWorker?.id == w.id
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedWorkerId = w.id },
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = if (isSelected) ApnoCobalt else MaterialTheme.colorScheme.outlineVariant
                            ),
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${w.shopName} • ${w.barberName}", fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${w.villageArea} • ${formatMinuteAmPm(w.openStartMinute)} - ${formatMinuteAmPm(w.closeEndMinute)} (${w.slotDurationMinutes} min)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                AvailabilityBadge(w.availability)
                            }
                        }
                    }
                }
            }
        }

        if (selectedWorker != null) {
            // Fixed Rate Card Dropdown Menu (No service auto-selected)
            item(key = "salon_rate_card") {
                Text(
                    text = "Fixed Rate Card (Shaving, Cutting, Facial)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Box(modifier = Modifier.fillMaxWidth()) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (rateCardExpanded || chosenServices.isNotEmpty()) 1.5.dp else 1.dp,
                            color = if (rateCardExpanded || chosenServices.isNotEmpty()) ApnoCobalt else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 56.dp)
                            .clickable { rateCardExpanded = !rateCardExpanded }
                            .testTag("rate_card_dropdown")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCut,
                                contentDescription = "Rate Card",
                                tint = ApnoCobalt,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (chosenServices.isEmpty()) {
                                        "Select Services (None selected)"
                                    } else {
                                        chosenServices.joinToString(", ") { it.name }
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (chosenServices.isEmpty()) FontWeight.Medium else FontWeight.Bold,
                                    color = if (chosenServices.isEmpty()) {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (chosenServices.isEmpty()) {
                                        "Tap to open Rate Card menu"
                                    } else {
                                        "${chosenServices.size} selected • $requiredDurationMinutes min • Rs.$rawTotalPrice"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (chosenServices.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else ApnoCobalt
                                )
                            }
                            Icon(
                                imageVector = if (rateCardExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                                contentDescription = if (rateCardExpanded) "Close Rate Card" else "Open Rate Card",
                                tint = ApnoCobalt
                            )
                        }
                    }

                    DropdownMenu(
                        expanded = rateCardExpanded,
                        onDismissRequest = { rateCardExpanded = false },
                        modifier = Modifier.fillMaxWidth(0.88f)
                    ) {
                        if (workerServices.isEmpty()) {
                            DropdownMenuItem(
                                text = { Text("Abhi koi service active nahi hai.") },
                                onClick = { rateCardExpanded = false }
                            )
                        } else {
                            workerServices.forEach { item ->
                                val checked = item.id in selectedServiceIds
                                DropdownMenuItem(
                                    leadingIcon = {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = null
                                        )
                                    },
                                    text = {
                                        Column {
                                            Text(item.name, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = "~${item.durationMinutes} min",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    },
                                    trailingIcon = {
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Text(
                                                text = "Rs.${item.priceInr}",
                                                color = ApnoCobalt,
                                                fontWeight = FontWeight.ExtraBold,
                                                style = MaterialTheme.typography.labelMedium,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                    },
                                    onClick = {
                                        selectedServiceIds = if (checked) {
                                            selectedServiceIds - item.id
                                        } else {
                                            selectedServiceIds + item.id
                                        }
                                    }
                                )
                            }
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (chosenServices.isEmpty()) "Close Menu" else "Done (${chosenServices.size} selected)",
                                        fontWeight = FontWeight.Bold,
                                        color = ApnoCobalt
                                    )
                                },
                                onClick = { rateCardExpanded = false }
                            )
                        }
                    }
                }
            }

            // Date Selector
            item(key = "salon_dates") {
                Text("Select Date", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    dateOptions.forEachIndexed { idx, opt ->
                        FilterChip(
                            selected = selectedDateIndex == idx,
                            onClick = { selectedDateIndex = idx },
                            label = { Text(opt.label) }
                        )
                    }
                }
            }

            // Dynamic Service-Duration Slot Picker (Red = Already Booked)
            item(key = "salon_slots") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (chosenServices.isEmpty()) {
                            "Time Slots (Service select karein)"
                        } else {
                            "Time Slots (${requiredDurationMinutes} min total)"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        SlotLegendPill(color = BookedRedBg, textColor = BookedRedFg, label = "Red = Booked")
                        SlotLegendPill(color = StatusAvailableBg, textColor = StatusAvailable, label = "Free")
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                if (selectedWorker.availability == WorkerAvailability.OFFLINE) {
                    Surface(
                        color = BookedRedBg,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${selectedWorker.barberName} abhi Off Duty / Closed hain. Kripya baad me check karein.",
                            color = BookedRedFg,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                } else {
                    if (slots.none { it.isAvailable }) {
                        Surface(
                            color = StatusBusyBg,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                        ) {
                            Text(
                                text = "Selected ${requiredDurationMinutes} min service ke liye abhi koi khali slot nahi bacha hai — alag date ya kam time wali service chunein.",
                                color = StatusBusy,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        slots.chunked(3).forEach { rowSlots ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                rowSlots.forEach { slot ->
                                    val isSelected = selectedSlot?.startMinute == slot.startMinute
                                    val bg = when {
                                        slot.isBooked -> BookedRedBg
                                        slot.isBlocked || slot.isPast -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                        isSelected -> ApnoCobalt
                                        else -> MaterialTheme.colorScheme.surface
                                    }
                                    val fg = when {
                                        slot.isBooked -> BookedRedFg
                                        slot.isBlocked || slot.isPast -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                        isSelected -> Color.White
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                    val borderColor = when {
                                        slot.isBooked -> BookedRedBorder
                                        slot.isBlocked || slot.isPast -> Color.Transparent
                                        isSelected -> ApnoCobalt
                                        else -> StatusAvailable.copy(alpha = 0.5f)
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = bg,
                                        border = BorderStroke(1.dp, borderColor),
                                        modifier = Modifier
                                            .weight(1f)
                                            .defaultMinSize(minHeight = 48.dp)
                                            .clickable(enabled = slot.isAvailable) {
                                                selectedSlotMinute = slot.startMinute
                                            }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(vertical = 6.dp, horizontal = 4.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = formatMinuteAmPm(slot.startMinute),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = fg,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "to ${formatMinuteAmPm(slot.endMinute)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 10.sp,
                                                color = fg.copy(alpha = 0.85f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = when {
                                                    slot.isBooked -> "Booked (${slot.durationMinutes}m)"
                                                    slot.isBlocked -> "Break"
                                                    slot.isPast -> "Passed"
                                                    isSelected -> "Selected"
                                                    else -> "Free (${slot.durationMinutes}m)"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = fg,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                repeat(3 - rowSlots.size) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Confirm Slot CTA
            item(key = "salon_confirm") {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Selected (${chosenServices.size}) • Time: $requiredDurationMinutes min", style = MaterialTheme.typography.bodySmall)
                            Text("Rs.$rawTotalPrice", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        }
                        if (salonDiscountInr > 0 && activeSalonOffer != null) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Salon Welcome (${activeSalonOffer.promoCode})", color = OfferAccent, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                                Text("-Rs.$salonDiscountInr", color = OfferAccent, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Total Payable", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("Rs.$totalPrice", fontWeight = FontWeight.ExtraBold, color = ApnoCobalt)
                        }
                        Text(
                            text = when {
                                chosenServices.isEmpty() -> "Upar Fixed Rate Card dropdown se service chunein"
                                selectedSlot != null -> "Your Turn: ${selectedDate.label}, ${selectedSlot.label} (${selectedSlot.durationMinutes} min)"
                                else -> "Please tap any Green/Free slot above"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Button(
                            onClick = {
                                val slot = selectedSlot ?: return@Button
                                onBookSalonSlot(
                                    selectedWorker,
                                    chosenServices,
                                    selectedDate.dateKey,
                                    slot.startMinute,
                                    slot.label,
                                    slot.epochMillis
                                )
                            },
                            enabled = selectedSlot != null && chosenServices.isNotEmpty() && selectedWorker.availability != WorkerAvailability.OFFLINE,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("confirm_salon_slot_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ApnoCobalt)
                        ) {
                            Icon(Icons.Filled.ContentCut, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Book Slot • Rs.$totalPrice", fontWeight = FontWeight.Bold)
                        }
                        if (selectedWorker.phone.isNotBlank() && selectedSlot != null && chosenServices.isNotEmpty()) {
                            OutlinedButton(
                                onClick = {
                                    val msg = "ApnoFix Salon Slot: ${uiState.session.name} booked ${selectedSlot.label} (${selectedDate.label}) for ${chosenServices.joinToString { it.name }} - Rs.$totalPrice"
                                    val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${selectedWorker.phone}")).apply {
                                        putExtra("sms_body", msg)
                                    }
                                    runCatching { context.startActivity(smsIntent) }
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Send SMS to Salon Worker")
                            }
                        }
                    }
                }
            }
        }

        item(key = "salon_bottom_spacer") { Spacer(modifier = Modifier.height(16.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SalonWorkerDeskView(
    uiState: ApnoFixUiState,
    onLogin: (passcode: String, verifiedPhone: String) -> Unit,
    onLogout: () -> Unit,
    onUpdateWorker: (SalonWorkerEntity) -> Unit,
    onSaveService: (SalonServiceItemEntity, SalonWorkerEntity) -> Unit,
    onDeleteService: (Int, SalonWorkerEntity) -> Unit,
    onUpdateBookingStatus: (Int, BookingStatus, SalonWorkerEntity?) -> Unit,
    onSaveSalonOffer: (OfferEntity, SalonWorkerEntity) -> Unit,
    onTestSalonAlert: (isReminder: Boolean) -> Unit
) {
    val worker = uiState.loggedInSalonWorker

    if (worker == null) {
        var passcode by remember { mutableStateOf("") }
        var loginError by remember { mutableStateOf<String?>(null) }

        val autoPhone = remember(uiState.session.phone) {
            SimPhoneDetector.normalizeIndianPhone(uiState.session.phone).ifBlank { uiState.session.phone.trim() }
        }
        val matchedWorker = remember(uiState.salonWorkers, autoPhone) {
            if (autoPhone.isBlank()) null
            else uiState.salonWorkers.firstOrNull {
                it.phone.isNotBlank() && SimPhoneDetector.isSamePhone(autoPhone, it.phone)
            }
        }
        val isWorkerRegistered = matchedWorker != null

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(68.dp)
            ) {
                Icon(Icons.Filled.Lock, contentDescription = null, tint = ApnoCobalt, modifier = Modifier.padding(16.dp))
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text("Salon Worker Login", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Registered mobile number aur Worker PIN se login karein.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(14.dp))

            Surface(
                color = if (isWorkerRegistered) StatusAvailableBg else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isWorkerRegistered) Icons.Filled.VerifiedUser else Icons.Filled.SimCard,
                        contentDescription = "Salon Worker Registration Status",
                        tint = if (isWorkerRegistered) StatusAvailable else MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isWorkerRegistered) {
                            "Registered Worker: ${matchedWorker!!.barberName} ($autoPhone)"
                        } else {
                            "Mobile number not registered"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isWorkerRegistered) StatusAvailable else MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                    if (isWorkerRegistered) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Mobile Registered",
                            tint = StatusAvailable,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = autoPhone.ifBlank { "Not available" },
                onValueChange = {},
                readOnly = true,
                label = { Text("Mobile Number (Auto-Fetched)") },
                leadingIcon = { Icon(Icons.Filled.PhoneAndroid, contentDescription = null) },
                trailingIcon = {
                    if (isWorkerRegistered) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = "Registered", tint = StatusAvailable)
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("salon_worker_phone_input")
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = passcode,
                onValueChange = { passcode = it; loginError = null },
                enabled = isWorkerRegistered,
                label = { Text("Worker PIN") },
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("salon_worker_pin_input")
            )

            val visibleError = if (!isWorkerRegistered) "Mobile number not registered" else loginError
            visibleError?.let {
                Spacer(modifier = Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
            }

            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    when {
                        !isWorkerRegistered -> {
                            loginError = "Mobile number not registered"
                        }
                        passcode.isBlank() -> {
                            loginError = "Worker PIN dalein."
                        }
                        else -> onLogin(passcode.trim(), autoPhone)
                    }
                },
                enabled = isWorkerRegistered,
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("salon_worker_login_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Login to Salon Worker Desk", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Note: Salon Worker ka Mobile Number aur PIN keval Owner Dashboard me set hota hai.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val context = LocalContext.current
    val services = remember(uiState.salonServices, worker.id) {
        uiState.salonServices.filter { it.salonWorkerId == worker.id }
    }
    val myBookings = remember(uiState.salonBookings, worker.id) {
        uiState.salonBookings.filter { it.salonWorkerId == worker.id }
    }
    var editingService by remember { mutableStateOf<SalonServiceItemEntity?>(null) }
    var showAddServiceDialog by rememberSaveable { mutableStateOf(false) }

    var openMin by remember(worker.id, worker.openStartMinute) { mutableIntStateOf(worker.openStartMinute) }
    var closeMin by remember(worker.id, worker.closeEndMinute) { mutableIntStateOf(worker.closeEndMinute) }
    var slotStep by remember(worker.id, worker.slotDurationMinutes) { mutableIntStateOf(worker.slotDurationMinutes) }
    val todayKey = remember { buildNext3DaysOptions().first().dateKey }
    val deskListState = rememberLazyListState()

    LazyColumn(
        state = deskListState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Worker Profile Header & Availability
        item(key = "desk_profile") {
            Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = StatusAvailableBg)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${worker.barberName} (${worker.workerCode})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text("${worker.shopName} • Silent short SMS alerts only (no ring)", style = MaterialTheme.typography.bodySmall)
                        }
                        IconButton(onClick = onLogout) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Logout Worker")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WorkerAvailability.entries.forEach { state ->
                            FilterChip(
                                selected = worker.availability == state,
                                onClick = { onUpdateWorker(worker.copy(availability = state)) },
                                label = { Text(state.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    OutlinedButton(onClick = { onTestSalonAlert(false) }) {
                        Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Test Short SMS")
                    }
                }
            }
        }

        // Slot Timing & Interval Control
        item(key = "desk_timing") {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = ApnoCobalt)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Slot Timing & Default Duration", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Open: ${formatMinuteAmPm(openMin)}", fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { openMin = (openMin - 60).coerceAtLeast(360) }) { Text("-1h") }
                            OutlinedButton(onClick = { openMin = (openMin + 60).coerceAtMost(closeMin - 60) }) { Text("+1h") }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Close: ${formatMinuteAmPm(closeMin)}", fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(onClick = { closeMin = (closeMin - 60).coerceAtLeast(openMin + 60) }) { Text("-1h") }
                            OutlinedButton(onClick = { closeMin = (closeMin + 60).coerceAtMost(1380) }) { Text("+1h") }
                        }
                    }
                    Text("Default Slot Step (Per-service time overrides this)", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(15, 20, 30).forEach { mins ->
                            FilterChip(
                                selected = slotStep == mins,
                                onClick = { slotStep = mins },
                                label = { Text("$mins min") }
                            )
                        }
                    }
                    Button(
                        onClick = {
                            onUpdateWorker(
                                worker.copy(
                                    openStartMinute = openMin,
                                    closeEndMinute = closeMin,
                                    slotDurationMinutes = slotStep
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save Slot Timing")
                    }

                    HorizontalDivider()
                    Text("Today Break / Block Slot Tap ($todayKey)", style = MaterialTheme.typography.labelMedium)
                    val blockedSet = worker.blockedSlotKeys.split(",").filter { it.isNotBlank() }.toSet()
                    val previewSlots = generateSalonSlots(
                        worker = worker,
                        dateOption = buildNext3DaysOptions().first(),
                        bookings = myBookings,
                        nowMinuteOverride = worker.openStartMinute - 1
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        previewSlots.forEach { slot ->
                            val key = "$todayKey|${slot.startMinute}"
                            val isBlocked = key in blockedSet
                            FilterChip(
                                selected = isBlocked,
                                onClick = {
                                    val nextSet = if (isBlocked) blockedSet - key else blockedSet + key
                                    onUpdateWorker(worker.copy(blockedSlotKeys = nextSet.joinToString(",")))
                                },
                                label = {
                                    Text(
                                        text = if (isBlocked) "${formatMinuteAmPm(slot.startMinute)} (Off)" else formatMinuteAmPm(slot.startMinute),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        // Fixed Price Items Control
        item(key = "desk_services") {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Service Items & Fixed Prices", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        OutlinedButton(onClick = { showAddServiceDialog = true }) {
                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Item")
                        }
                    }
                    services.forEach { item ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Switch(
                                checked = item.isActive,
                                onCheckedChange = { active ->
                                    onSaveService(item.copy(isActive = active), worker)
                                }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Rs.${item.priceInr} • ${item.durationMinutes} min", style = MaterialTheme.typography.bodySmall, color = ApnoCobalt)
                            }
                            IconButton(onClick = { editingService = item }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit Service")
                            }
                            IconButton(onClick = { onDeleteService(item.id, worker) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete Service", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }

        // Salon Welcome Offer Editor (Worker Control)
        item(key = "desk_offer") {
            val sOffer = uiState.salonOffer
            var offerTitle by remember(sOffer) { mutableStateOf(sOffer?.title ?: "Salon Welcome Offer") }
            var offerSubtitle by remember(sOffer) { mutableStateOf(sOffer?.subtitle ?: "Get 20% OFF (up to Rs.50) on your first Hair Salon slot!") }
            var offerCode by remember(sOffer) { mutableStateOf(sOffer?.promoCode ?: "SALONFIRST20") }
            var offerPercent by remember(sOffer) { mutableStateOf((sOffer?.discountPercent ?: 20).toString()) }
            var offerMax by remember(sOffer) { mutableStateOf((sOffer?.maxDiscountInr ?: 50).toString()) }
            var offerActive by remember(sOffer) { mutableStateOf(sOffer?.isActive ?: true) }

            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Salon Welcome Offer (Edit)", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Salon Offer Active", style = MaterialTheme.typography.bodySmall)
                        Switch(checked = offerActive, onCheckedChange = { offerActive = it })
                    }
                    OutlinedTextField(value = offerTitle, onValueChange = { offerTitle = it }, label = { Text("Salon Offer Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = offerSubtitle, onValueChange = { offerSubtitle = it }, label = { Text("Salon Offer Subtitle") }, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = offerCode, onValueChange = { offerCode = it.uppercase() }, label = { Text("Code") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = offerPercent, onValueChange = { offerPercent = it.filter { ch -> ch.isDigit() } }, label = { Text("% Off") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.7f))
                        OutlinedTextField(value = offerMax, onValueChange = { offerMax = it.filter { ch -> ch.isDigit() } }, label = { Text("Max Rs") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(0.8f))
                    }
                    Button(
                        onClick = {
                            onSaveSalonOffer(
                                OfferEntity(
                                    id = 2,
                                    title = offerTitle.trim().ifBlank { "Salon Welcome Offer" },
                                    subtitle = offerSubtitle.trim(),
                                    promoCode = offerCode.trim().ifBlank { "SALONFIRST20" },
                                    discountPercent = offerPercent.toIntOrNull() ?: 20,
                                    maxDiscountInr = offerMax.toIntOrNull() ?: 50,
                                    isActive = offerActive
                                ),
                                worker
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("save_salon_worker_offer_button")
                    ) {
                        Text("Save Salon Welcome Offer")
                    }
                }
            }
        }

        // Worker's Salon Bookings Queue
        item(key = "desk_bookings_header") {
            Text("Booked Salon Slots (${myBookings.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        if (myBookings.isEmpty()) {
            item(key = "desk_bookings_empty") {
                Text("Abhi koi slot book nahi hua hai.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(myBookings, key = { "desk_sb_${it.id}" }) { b ->
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${b.customerName} • ${b.slotLabel}", fontWeight = FontWeight.Bold)
                            Text(b.status.label, color = ApnoCobalt, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                        Text("${b.dateKey} • ${b.customerPhone}", style = MaterialTheme.typography.bodySmall)
                        Text("${b.serviceNames} (${b.durationMinutes} min) • Rs.${b.totalPriceInr}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (b.status == BookingStatus.PENDING) {
                                Button(
                                    onClick = { onUpdateBookingStatus(b.id, BookingStatus.COMPLETED, worker) },
                                    colors = ButtonDefaults.buttonColors(containerColor = StatusAvailable)
                                ) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Done")
                                }
                                OutlinedButton(onClick = { onUpdateBookingStatus(b.id, BookingStatus.CANCELLED, worker) }) {
                                    Text("Cancel")
                                }
                            }
                            OutlinedButton(onClick = {
                                val sms = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${b.customerPhone}")).apply {
                                    putExtra("sms_body", "ApnoFix Salon Reminder: Aapki ${b.slotLabel} (${b.dateKey}) baari tayyar hai at ${worker.shopName}.")
                                }
                                runCatching { context.startActivity(sms) }
                            }) {
                                Icon(Icons.Filled.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("SMS")
                            }
                        }
                    }
                }
            }
        }
        item(key = "desk_bottom_spacer") { Spacer(modifier = Modifier.height(16.dp)) }
    }

    if (showAddServiceDialog || editingService != null) {
        SalonServiceItemDialog(
            initial = editingService,
            salonWorkerId = worker.id,
            onDismiss = {
                showAddServiceDialog = false
                editingService = null
            },
            onSave = { item ->
                onSaveService(item, worker)
                showAddServiceDialog = false
                editingService = null
            }
        )
    }
}

@Composable
private fun SalonServiceItemDialog(
    initial: SalonServiceItemEntity?,
    salonWorkerId: Int,
    onDismiss: () -> Unit,
    onSave: (SalonServiceItemEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var price by remember { mutableStateOf((initial?.priceInr ?: 60).toString()) }
    var duration by remember { mutableStateOf((initial?.durationMinutes ?: 20).toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Salon Service Item" else "Edit Service Price") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Service Name (e.g. Shaving, Cutting, Facial)") }, singleLine = true)
                OutlinedTextField(value = price, onValueChange = { price = it.filter { ch -> ch.isDigit() } }, label = { Text("Fixed Price (Rs.)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                OutlinedTextField(value = duration, onValueChange = { duration = it.filter { ch -> ch.isDigit() } }, label = { Text("Time (Minutes)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.trim().isNotEmpty()) {
                        onSave(
                            SalonServiceItemEntity(
                                id = initial?.id ?: 0,
                                salonWorkerId = salonWorkerId,
                                name = name.trim(),
                                priceInr = price.toIntOrNull() ?: 50,
                                durationMinutes = duration.toIntOrNull() ?: 20,
                                isActive = initial?.isActive ?: true
                            )
                        )
                    }
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun SlotLegendPill(color: Color, textColor: Color, label: String) {
    Surface(color = color, shape = RoundedCornerShape(50)) {
        Text(
            text = label,
            color = textColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

fun buildNext3DaysOptions(): List<SalonDateOption> {
    val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val labelFmt = SimpleDateFormat("dd MMM", Locale.US)
    return (0..2).map { offset ->
        val cal = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, offset)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val key = fmt.format(cal.time)
        val lbl = when (offset) {
            0 -> "Today (${labelFmt.format(cal.time)})"
            1 -> "Tomorrow (${labelFmt.format(cal.time)})"
            else -> labelFmt.format(cal.time)
        }
        SalonDateOption(
            dateKey = key,
            label = lbl,
            isToday = offset == 0,
            dayStartEpochMillis = cal.timeInMillis
        )
    }
}

private fun parseMinutesFromAmPm(raw: String): Int? {
    val m = Regex("""^(\d{1,2}):(\d{2})\s*(AM|PM)$""", RegexOption.IGNORE_CASE).find(raw.trim()) ?: return null
    val h12 = m.groupValues[1].toIntOrNull() ?: return null
    val min = m.groupValues[2].toIntOrNull() ?: return null
    val amPm = m.groupValues[3].uppercase(Locale.US)
    val h24 = when {
        amPm == "AM" && h12 == 12 -> 0
        amPm == "PM" && h12 != 12 -> h12 + 12
        else -> h12
    }
    return h24 * 60 + min
}

fun resolveSalonBookingDurationMinutes(
    booking: SalonBookingEntity,
    fallbackMinutes: Int = 20
): Int {
    if (booking.durationMinutes > 0 && booking.durationMinutes != 20) {
        return booking.durationMinutes.coerceIn(5, 240)
    }
    val parts = booking.slotLabel.split("-").map { it.trim() }
    if (parts.size == 2) {
        val endMin = parseMinutesFromAmPm(parts[1])
        if (endMin != null && endMin > booking.slotStartMinute) {
            return (endMin - booking.slotStartMinute).coerceIn(5, 240)
        }
    }
    return if (booking.durationMinutes > 0) booking.durationMinutes.coerceIn(5, 240)
    else fallbackMinutes.coerceIn(5, 240)
}

fun generateSalonSlots(
    worker: SalonWorkerEntity,
    dateOption: SalonDateOption,
    bookings: List<SalonBookingEntity>,
    requiredDurationMinutes: Int = worker.slotDurationMinutes.coerceIn(10, 60),
    nowMinuteOverride: Int? = null
): List<SalonTimeSlotUi> {
    val baseStep = worker.slotDurationMinutes.coerceIn(10, 60)
    val serviceDuration = requiredDurationMinutes.coerceIn(5, 240)
    val blockedRanges = worker.blockedSlotKeys
        .split(",")
        .mapNotNull { key ->
            val parts = key.split("|")
            if (parts.size == 2 && parts[0] == dateOption.dateKey) {
                parts[1].toIntOrNull()?.let { start -> start to (start + baseStep) }
            } else null
        }
        .sortedBy { it.first }

    val activeBookings = bookings
        .filter {
            it.salonWorkerId == worker.id &&
                it.dateKey == dateOption.dateKey &&
                it.status != BookingStatus.CANCELLED
        }
        .map { b ->
            val dur = resolveSalonBookingDurationMinutes(b, baseStep)
            b.slotStartMinute to (b.slotStartMinute + dur)
        }
        .sortedBy { it.first }

    val nowMinute = nowMinuteOverride ?: run {
        val nowCal = Calendar.getInstance()
        nowCal.get(Calendar.HOUR_OF_DAY) * 60 + nowCal.get(Calendar.MINUTE)
    }

    fun epochForMinute(minuteOfDay: Int): Long {
        val slotCal = Calendar.getInstance().apply {
            timeInMillis = dateOption.dayStartEpochMillis
            set(Calendar.HOUR_OF_DAY, minuteOfDay / 60)
            set(Calendar.MINUTE, minuteOfDay % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return slotCal.timeInMillis
    }

    val list = mutableListOf<SalonTimeSlotUi>()
    var cur = worker.openStartMinute
    while (cur < worker.closeEndMinute) {
        // 1. If cur falls inside (or at the start of) an active booking, emit that booked block and jump to its exact end time
        val coveringBooking = activeBookings
            .filter { it.first <= cur && cur < it.second }
            .maxByOrNull { it.second }
        if (coveringBooking != null) {
            val (bStart, bEnd) = coveringBooking
            list.add(
                SalonTimeSlotUi(
                    startMinute = bStart,
                    endMinute = bEnd,
                    label = "${formatMinuteAmPm(bStart)} - ${formatMinuteAmPm(bEnd)}",
                    epochMillis = epochForMinute(bStart),
                    isBooked = true,
                    isBlocked = false,
                    isPast = false,
                    durationMinutes = (bEnd - bStart).coerceAtLeast(5)
                )
            )
            cur = maxOf(cur + 1, bEnd)
            continue
        }

        val slotEnd = cur + serviceDuration
        if (slotEnd > worker.closeEndMinute) {
            // Still display any remaining booked slots before closing time
            val remainingBooking = activeBookings.firstOrNull { it.first >= cur && it.first < worker.closeEndMinute }
            if (remainingBooking != null) {
                cur = remainingBooking.first
                continue
            }
            break
        }

        // 2. If [cur, cur + serviceDuration) would overlap a future booking, do not allow booking here — advance to that booking
        val upcomingBooking = activeBookings
            .filter { it.first >= cur && it.first < slotEnd }
            .minByOrNull { it.first }
        if (upcomingBooking != null) {
            cur = upcomingBooking.first
            continue
        }

        // 3. Respect worker's manual Break / Blocked slots
        val hitBlock = blockedRanges.firstOrNull { cur < it.second && slotEnd > it.first }
        if (hitBlock != null) {
            if (cur >= hitBlock.first && cur < hitBlock.second) {
                list.add(
                    SalonTimeSlotUi(
                        startMinute = hitBlock.first,
                        endMinute = hitBlock.second,
                        label = "${formatMinuteAmPm(hitBlock.first)} - ${formatMinuteAmPm(hitBlock.second)}",
                        epochMillis = epochForMinute(hitBlock.first),
                        isBooked = false,
                        isBlocked = true,
                        isPast = false,
                        durationMinutes = (hitBlock.second - hitBlock.first).coerceAtLeast(5)
                    )
                )
                cur = maxOf(cur + 1, hitBlock.second)
            } else {
                cur = hitBlock.first
            }
            continue
        }

        // 4. Otherwise [cur, slotEnd) is free of bookings/breaks — check if it overlaps Today's current time
        if (dateOption.isToday && cur <= nowMinute) {
            val nextFreeMinute = nowMinute + 1
            // If we are partway through this window (e.g. a slot was cancelled or nowMinute > cur),
            // start the next free slot immediately from nowMinute + 1 instead of making customers wait for the next grid boundary.
            if (slotEnd > nextFreeMinute && nextFreeMinute < worker.closeEndMinute) {
                cur = nextFreeMinute
                continue
            }
            list.add(
                SalonTimeSlotUi(
                    startMinute = cur,
                    endMinute = slotEnd,
                    label = "${formatMinuteAmPm(cur)} - ${formatMinuteAmPm(slotEnd)}",
                    epochMillis = epochForMinute(cur),
                    isBooked = false,
                    isBlocked = false,
                    isPast = true,
                    durationMinutes = serviceDuration
                )
            )
            cur += serviceDuration
            continue
        }

        // 5. Completely upcoming & available for the selected service duration!
        list.add(
            SalonTimeSlotUi(
                startMinute = cur,
                endMinute = slotEnd,
                label = "${formatMinuteAmPm(cur)} - ${formatMinuteAmPm(slotEnd)}",
                epochMillis = epochForMinute(cur),
                isBooked = false,
                isBlocked = false,
                isPast = false,
                durationMinutes = serviceDuration
            )
        )
        cur += serviceDuration
    }
    return list
}

fun formatMinuteAmPm(totalMinutes: Int): String {
    val h24 = (totalMinutes / 60) % 24
    val m = totalMinutes % 60
    val amPm = if (h24 < 12) "AM" else "PM"
    val h12 = when {
        h24 == 0 -> 12
        h24 > 12 -> h24 - 12
        else -> h24
    }
    return String.format(Locale.US, "%02d:%02d %s", h12, m, amPm)
}
