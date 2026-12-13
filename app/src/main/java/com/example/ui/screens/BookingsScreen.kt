package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessAlarm
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.BookingEntity
import com.example.data.local.BookingStatus
import com.example.data.local.SalonBookingEntity
import com.example.data.local.WorkerAvailability
import com.example.ui.ApnoFixUiState
import com.example.ui.theme.ApnoCobalt
import com.example.ui.theme.OfferAccent
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusBusy
import com.example.ui.theme.StatusBusyBg
import com.example.ui.theme.StatusOffline
import com.example.ui.theme.StatusOfflineBg

@Composable
fun BookingsScreen(
    uiState: ApnoFixUiState,
    onSimulateVisitAlert: () -> Unit,
    onSimulateTechnicianAlert: () -> Unit,
    onToggleTechAvailability: (Int, WorkerAvailability) -> Unit,
    onMarkJobCompleted: (Int) -> Unit,
    onCancelSalonBooking: (Int) -> Unit,
    onRefreshSilently: () -> Unit = {},
    onManualSync: () -> Unit = {}
) {
    val context = LocalContext.current
    val bookings = uiState.customerBookings
    val salonBookings = uiState.customerSalonBookings
    val techWorker = uiState.matchedTechnicianWorker
    val techDispatchedJobs = uiState.technicianDispatchedBookings
    val techCompletedJobs = uiState.technicianCompletedBookings

    LaunchedEffect(Unit) {
        onRefreshSilently()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (techWorker != null) "Dispatch List" else "My Bookings",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (techWorker != null) {
                        "Kiske ghar aur address par jaana hai"
                    } else {
                        "Live technician dispatch & visit status"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onManualSync,
                    modifier = Modifier.testTag("bookings_sync_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Sync,
                        contentDescription = "Sync Dispatched Visits"
                    )
                }
                OutlinedButton(
                    onClick = if (techWorker != null) onSimulateTechnicianAlert else onSimulateVisitAlert,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(if (techWorker != null) "Tech Ring" else "Test Alert")
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (bookings.isEmpty() && salonBookings.isEmpty() && techWorker == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        Icons.Filled.Build,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No bookings yet",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Book an electrician, plumber, CCTV tech, or architect from Home!",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            val bookingsListState = rememberLazyListState()
            LazyColumn(
                state = bookingsListState,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp)
            ) {
                if (techWorker != null) {
                    item(key = "tech_panel_header") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = StatusAvailableBg)
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.DirectionsRun,
                                        contentDescription = null,
                                        tint = StatusAvailable
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${techWorker.name} (${techWorker.category.shortLabel})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = StatusAvailable
                                        )
                                        Text(
                                            text = "${techDispatchedJobs.size} Dispatched Visit(s) • Ghar aur Address ki list",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    WorkerAvailability.entries.forEach { state ->
                                        FilterChip(
                                            selected = techWorker.availability == state,
                                            onClick = { onToggleTechAvailability(techWorker.id, state) },
                                            label = { Text(state.label, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    item(key = "tech_dispatched_header") {
                        Text(
                            text = "Dispatched Visits (${techDispatchedJobs.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (techDispatchedJobs.isEmpty()) {
                        item(key = "tech_jobs_empty") {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Abhi koi dispatch nahi aaya hai. Jab Owner dispatch karenge tab customer ka naam aur address yahan dikhega.",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    } else {
                        items(techDispatchedJobs, key = { "tech_${it.id}" }) { job ->
                            DispatchedVisitCard(
                                booking = job,
                                onCallCustomer = {
                                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${job.customerPhone}"))
                                    runCatching { context.startActivity(dialIntent) }
                                },
                                onMarkCompleted = { onMarkJobCompleted(job.id) }
                            )
                        }
                    }

                    if (techCompletedJobs.isNotEmpty()) {
                        item(key = "tech_completed_header") {
                            Text(
                                text = "Completed Visits (${techCompletedJobs.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(techCompletedJobs, key = { "tech_done_${it.id}" }) { doneJob ->
                            BookingSummaryCard(
                                booking = doneJob,
                                isTechnicianView = true,
                                onMarkCompleted = {}
                            )
                        }
                    }
                }

                if (salonBookings.isNotEmpty()) {
                    item(key = "salon_bookings_header") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Icon(Icons.Filled.ContentCut, contentDescription = null, tint = Color(0xFF7C3AED), modifier = Modifier.size(18.dp))
                            Text(
                                text = "My Hair Salon Slots",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    items(salonBookings, key = { "salon_cust_${it.id}" }) { sb ->
                        SalonBookingCustomerSummaryCard(
                            booking = sb,
                            onCancel = { onCancelSalonBooking(sb.id) }
                        )
                    }
                }

                if (bookings.isNotEmpty()) {
                    item(key = "customer_bookings_header") {
                        Text(
                            text = "My Technician Bookings",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(bookings, key = { "cust_${it.id}" }) { booking ->
                        BookingSummaryCard(
                            booking = booking,
                            isTechnicianView = false,
                            onMarkCompleted = {}
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DispatchedVisitCard(
    booking: BookingEntity,
    onCallCustomer: () -> Unit,
    onMarkCompleted: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Person, contentDescription = null, tint = ApnoCobalt, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${booking.customerName} (#${booking.id})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Surface(color = StatusAvailableBg, shape = RoundedCornerShape(50)) {
                    Text(
                        text = booking.category.shortLabel,
                        color = StatusAvailable,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        Icons.Filled.LocationOn,
                        contentDescription = "Customer Address",
                        tint = ApnoCobalt,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Ghar / Address:",
                            style = MaterialTheme.typography.labelSmall,
                            color = ApnoCobalt,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = booking.customerAddress,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Text(
                text = "Kaam: ${booking.problemNote} • Slot: ${booking.preferredSlot}",
                style = MaterialTheme.typography.bodySmall
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Mob: ${booking.customerPhone}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApnoCobalt,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Visit: Rs.${booking.estimatedVisitInr}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = StatusAvailable
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCallCustomer,
                    modifier = Modifier.weight(0.9f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Call")
                }
                Button(
                    onClick = onMarkCompleted,
                    modifier = Modifier.weight(1.3f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusAvailable)
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Mark Completed", color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun SalonBookingCustomerSummaryCard(
    booking: SalonBookingEntity,
    onCancel: () -> Unit
) {
    val (badgeBg, badgeFg) = when (booking.status) {
        BookingStatus.PENDING -> Color(0xFFEDE9FE) to Color(0xFF7C3AED)
        BookingStatus.DISPATCHED -> StatusAvailableBg to StatusAvailable
        BookingStatus.COMPLETED -> MaterialTheme.colorScheme.primaryContainer to ApnoCobalt
        BookingStatus.CANCELLED -> StatusOfflineBg to StatusOffline
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${booking.slotLabel} • ${booking.dateKey}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF7C3AED)
                )
                Surface(color = badgeBg, shape = RoundedCornerShape(50)) {
                    Text(
                        text = booking.status.label,
                        color = badgeFg,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            Text(booking.salonWorkerName, fontWeight = FontWeight.SemiBold)
            Text("Services: ${booking.serviceNames} (${booking.durationMinutes} min)", style = MaterialTheme.typography.bodySmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Total: Rs.${booking.totalPriceInr}",
                    style = MaterialTheme.typography.titleSmall,
                    color = ApnoCobalt,
                    fontWeight = FontWeight.Bold
                )
                if (booking.status == BookingStatus.PENDING) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.AccessAlarm, contentDescription = null, tint = Color(0xFF7C3AED), modifier = Modifier.size(15.dp))
                        Text("5-min ring alert", style = MaterialTheme.typography.labelSmall, color = Color(0xFF7C3AED))
                        OutlinedButton(onClick = onCancel) {
                            Text("Cancel")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BookingSummaryCard(
    booking: BookingEntity,
    isTechnicianView: Boolean,
    onMarkCompleted: () -> Unit
) {
    val (badgeBg, badgeFg) = when (booking.status) {
        BookingStatus.PENDING -> StatusBusyBg to StatusBusy
        BookingStatus.DISPATCHED -> StatusAvailableBg to StatusAvailable
        BookingStatus.COMPLETED -> MaterialTheme.colorScheme.primaryContainer to ApnoCobalt
        BookingStatus.CANCELLED -> StatusOfflineBg to StatusOffline
    }
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isTechnicianView) {
                        "Job #${booking.id} • ${booking.customerName}"
                    } else {
                        "#${booking.id} • ${booking.workerName}"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Surface(color = badgeBg, shape = RoundedCornerShape(50)) {
                    Text(
                        text = booking.status.label,
                        color = badgeFg,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
            if (isTechnicianView) {
                Text(
                    text = "Customer Phone: ${booking.customerPhone}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ApnoCobalt,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Address: ${booking.customerAddress}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text(
                text = "${booking.category.label} • Slot: ${booking.preferredSlot}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Work: ${booking.problemNote}",
                style = MaterialTheme.typography.bodyMedium
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Estimated Visit: Rs.${booking.estimatedVisitInr}",
                    style = MaterialTheme.typography.titleSmall,
                    color = ApnoCobalt,
                    fontWeight = FontWeight.Bold
                )
                if (booking.discountInr > 0) {
                    Text(
                        text = "Offer Saved Rs.${booking.discountInr}",
                        style = MaterialTheme.typography.labelMedium,
                        color = OfferAccent,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (isTechnicianView && booking.status == BookingStatus.DISPATCHED) {
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onMarkCompleted,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusAvailable)
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color.White)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Mark Job Completed", color = Color.White)
                }
            }
        }
    }
}

