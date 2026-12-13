package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.BookingStatus
import com.example.data.local.SalonWorkerEntity
import com.example.data.local.WorkerAvailability
import com.example.export.ExcelReportExporter
import com.example.ui.ApnoFixUiState
import com.example.ui.components.AvailabilityBadge
import com.example.ui.theme.ApnoCobalt
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusAvailableBg

enum class ReportTypeFilter(val label: String) {
    ALL("All (Tech + Salon)"),
    TECHNICIAN("Technicians Only"),
    SALON("Hair Salon Only")
}

enum class ReportStatusFilter(val label: String) {
    ALL("All Status"),
    ACTIVE("Active / Pending"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled")
}

data class UnifiedReportEntry(
    val uid: String,
    val typeLabel: String,
    val isSalon: Boolean,
    val workerKey: String,
    val workerName: String,
    val customerName: String,
    val customerPhone: String,
    val customerAddress: String,
    val details: String,
    val slotOrDate: String,
    val amountInr: Int,
    val status: BookingStatus,
    val createdAtMillis: Long
)

@Composable
fun AdminSalonWorkersTab(
    salonWorkers: List<SalonWorkerEntity>,
    onEditSalonWorker: (SalonWorkerEntity) -> Unit,
    onDeleteSalonWorker: (Int) -> Unit
) {
    if (salonWorkers.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Filled.ContentCut, contentDescription = null, tint = ApnoCobalt, modifier = Modifier.size(48.dp))
            Spacer(modifier = Modifier.height(10.dp))
            Text("No Salon Workers yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text("Tap + button to register a Salon Worker Mobile Number & PIN.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val salonWorkersListState = rememberLazyListState()
    LazyColumn(
        state = salonWorkersListState,
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 84.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "admin_sw_info") {
            Surface(color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Only Owner can add/remove Salon Workers. Workers log in via Salon -> Worker Login using their registered mobile number & PIN.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
        items(salonWorkers, key = { "admin_sw_${it.id}" }) { sw ->
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${sw.shopName} • ${sw.barberName}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                            Text("Worker ID: ${sw.workerCode} | PIN: ${sw.passcode}", style = MaterialTheme.typography.bodySmall, color = ApnoCobalt, fontWeight = FontWeight.SemiBold)
                        }
                        AvailabilityBadge(sw.availability)
                    }
                    Text("Phone: ${sw.phone} • ${sw.villageArea}", style = MaterialTheme.typography.bodySmall)
                    Text("Hours: ${formatMinuteAmPm(sw.openStartMinute)} - ${formatMinuteAmPm(sw.closeEndMinute)} (${sw.slotDurationMinutes} min slots)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        TextButton(onClick = { onEditSalonWorker(sw) }) {
                            Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Edit ID/Timing")
                        }
                        TextButton(onClick = { onDeleteSalonWorker(sw.id) }) {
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
fun SalonWorkerEditorDialog(
    initial: SalonWorkerEntity?,
    onDismiss: () -> Unit,
    onSave: (SalonWorkerEntity) -> Unit
) {
    var workerCode by remember { mutableStateOf(initial?.workerCode ?: "SALON02") }
    var passcode by remember { mutableStateOf(initial?.passcode ?: "1234") }
    var shopName by remember { mutableStateOf(initial?.shopName ?: "ApnoFix Hair Salon") }
    var barberName by remember { mutableStateOf(initial?.barberName ?: "") }
    var villageArea by remember { mutableStateOf(initial?.villageArea ?: "Nokhra") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var slotMins by remember { mutableStateOf((initial?.slotDurationMinutes ?: 20).toString()) }
    var validationError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Salon Worker (Owner Only)" else "Edit Salon Worker") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = workerCode, onValueChange = { workerCode = it.uppercase() }, label = { Text("Worker Login ID (e.g. SALON01)") }, singleLine = true)
                OutlinedTextField(value = passcode, onValueChange = { passcode = it }, label = { Text("Worker Passcode / PIN") }, singleLine = true)
                OutlinedTextField(value = shopName, onValueChange = { shopName = it }, label = { Text("Salon Shop Name") }, singleLine = true)
                OutlinedTextField(value = barberName, onValueChange = { barberName = it }, label = { Text("Barber / Stylist Name") }, singleLine = true)
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.filter { ch -> ch.isDigit() }; validationError = null },
                    label = { Text("Registered Mobile (10 digits - SIM Lock)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true
                )
                OutlinedTextField(value = villageArea, onValueChange = { villageArea = it }, label = { Text("Village / Market Area") }, singleLine = true)
                OutlinedTextField(value = slotMins, onValueChange = { slotMins = it.filter { ch -> ch.isDigit() } }, label = { Text("Slot Duration (Min, e.g. 20)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                validationError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanDigits = phone.filter { ch -> ch.isDigit() }.takeLast(10)
                    when {
                        workerCode.trim().isEmpty() || barberName.trim().isEmpty() -> {
                            validationError = "Worker ID aur Name zaroori hai."
                        }
                        cleanDigits.length != 10 -> {
                            validationError = "Worker login SIM lock ke liye 10-digit mobile number zaroori hai."
                        }
                        else -> {
                            onSave(
                                SalonWorkerEntity(
                                    id = initial?.id ?: 0,
                                    workerCode = workerCode.trim(),
                                    passcode = passcode.trim().ifBlank { "1234" },
                                    shopName = shopName.trim().ifBlank { "ApnoFix Hair Salon" },
                                    barberName = barberName.trim(),
                                    villageArea = villageArea.trim(),
                                    phone = cleanDigits,
                                    availability = initial?.availability ?: WorkerAvailability.AVAILABLE,
                                    openStartMinute = initial?.openStartMinute ?: 480,
                                    closeEndMinute = initial?.closeEndMinute ?: 1200,
                                    slotDurationMinutes = (slotMins.toIntOrNull() ?: 20).coerceIn(10, 60),
                                    blockedSlotKeys = initial?.blockedSlotKeys ?: ""
                                )
                            )
                        }
                    }
                }
            ) { Text("Save Salon Worker") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminReportsTab(uiState: ApnoFixUiState) {
    val context = LocalContext.current
    var typeFilter by remember { mutableStateOf(ReportTypeFilter.ALL) }
    var statusFilter by remember { mutableStateOf(ReportStatusFilter.ALL) }
    var selectedWorkerKey by remember { mutableStateOf("ALL") }

    val allEntries = remember(uiState.allBookings, uiState.salonBookings) {
        val techEntries = uiState.allBookings.map { b ->
            UnifiedReportEntry(
                uid = "tech_${b.id}",
                typeLabel = b.category.shortLabel,
                isSalon = false,
                workerKey = "tech_${b.workerId}",
                workerName = b.workerName,
                customerName = b.customerName,
                customerPhone = b.customerPhone,
                customerAddress = b.customerAddress,
                details = b.problemNote,
                slotOrDate = b.preferredSlot,
                amountInr = b.estimatedVisitInr,
                status = b.status,
                createdAtMillis = b.createdAtMillis
            )
        }
        val salonEntries = uiState.salonBookings.map { sb ->
            UnifiedReportEntry(
                uid = "salon_${sb.id}",
                typeLabel = "Hair Salon",
                isSalon = true,
                workerKey = "salon_${sb.salonWorkerId}",
                workerName = sb.salonWorkerName,
                customerName = sb.customerName,
                customerPhone = sb.customerPhone,
                customerAddress = sb.customerAddress,
                details = sb.serviceNames,
                slotOrDate = "${sb.dateKey} • ${sb.slotLabel}",
                amountInr = sb.totalPriceInr,
                status = sb.status,
                createdAtMillis = sb.createdAtMillis
            )
        }
        (techEntries + salonEntries).sortedByDescending { it.createdAtMillis }
    }

    val workerOptions = remember(uiState.workers, uiState.salonWorkers, typeFilter) {
        val opts = mutableListOf("ALL" to "All Workers")
        if (typeFilter == ReportTypeFilter.ALL || typeFilter == ReportTypeFilter.TECHNICIAN) {
            uiState.workers.forEach { w -> opts.add("tech_${w.id}" to "${w.name} (${w.category.shortLabel})") }
        }
        if (typeFilter == ReportTypeFilter.ALL || typeFilter == ReportTypeFilter.SALON) {
            uiState.salonWorkers.forEach { sw -> opts.add("salon_${sw.id}" to "${sw.barberName} (Salon)") }
        }
        opts
    }

    val filtered = remember(allEntries, typeFilter, statusFilter, selectedWorkerKey) {
        allEntries.filter { entry ->
            val typeOk = when (typeFilter) {
                ReportTypeFilter.ALL -> true
                ReportTypeFilter.TECHNICIAN -> !entry.isSalon
                ReportTypeFilter.SALON -> entry.isSalon
            }
            val workerOk = selectedWorkerKey == "ALL" || entry.workerKey == selectedWorkerKey
            val statusOk = when (statusFilter) {
                ReportStatusFilter.ALL -> true
                ReportStatusFilter.ACTIVE -> entry.status == BookingStatus.PENDING || entry.status == BookingStatus.DISPATCHED
                ReportStatusFilter.COMPLETED -> entry.status == BookingStatus.COMPLETED
                ReportStatusFilter.CANCELLED -> entry.status == BookingStatus.CANCELLED
            }
            typeOk && workerOk && statusOk
        }
    }

    val totalRevenue = filtered.filter { it.status != BookingStatus.CANCELLED }.sumOf { it.amountInr }
    val uniqueCustomers = filtered.map { it.customerPhone.filter { ch -> ch.isDigit() }.takeLast(10) }.filter { it.isNotBlank() }.distinct().size
    val completedCount = filtered.count { it.status == BookingStatus.COMPLETED }

    val workerSummaries = remember(filtered) {
        filtered.groupBy { it.workerName }.map { (wName, list) ->
            Triple(wName, list.size, list.filter { it.status != BookingStatus.CANCELLED }.sumOf { it.amountInr })
        }.sortedByDescending { it.third }
    }

    var lastSavedExcelUri by remember { mutableStateOf<Uri?>(null) }
    val excelMime = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
    val createExcelLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument(excelMime)
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    ExcelReportExporter.writeReportXlsx(out, filtered)
                } ?: error("Unable to open output stream")
            }.onSuccess {
                lastSavedExcelUri = uri
                Toast.makeText(context, "Excel (.xlsx) report downloaded!", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Excel download failed", Toast.LENGTH_LONG).show()
            }
        }
    }

    val reportsListState = rememberLazyListState()
    LazyColumn(
        state = reportsListState,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "reports_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Assessment, contentDescription = null, tint = ApnoCobalt)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Owner Reports & Customer Data", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            createExcelLauncher.launch(ExcelReportExporter.suggestedFileName())
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("export_excel_report_button")
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Download Excel (.xlsx)")
                    }
                    OutlinedButton(
                        onClick = {
                            val reportText = buildString {
                                appendLine("ApnoFix Owner Report (${typeFilter.label})")
                                appendLine("Total Bookings: ${filtered.size} | Completed: $completedCount | Unique Customers: $uniqueCustomers | Total Amount: Rs.$totalRevenue")
                                appendLine("--------------------------------")
                                filtered.forEach { r ->
                                    appendLine("${r.typeLabel} | ${r.workerName} | Customer: ${r.customerName} (${r.customerPhone}, ${r.customerAddress}) | ${r.details} | ${r.slotOrDate} | Rs.${r.amountInr} | ${r.status.label}")
                                }
                            }
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "ApnoFix Business Report")
                                putExtra(Intent.EXTRA_TEXT, reportText)
                            }
                            runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share Report")) }
                        }
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Share")
                    }
                }
                lastSavedExcelUri?.let { savedUri ->
                    Surface(
                        color = StatusAvailableBg,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Excel file saved!",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusAvailable,
                                fontWeight = FontWeight.Bold
                            )
                            TextButton(
                                onClick = {
                                    val openIntent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(savedUri, excelMime)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    runCatching {
                                        context.startActivity(Intent.createChooser(openIntent, "Open Excel File"))
                                    }
                                }
                            ) {
                                Text("Open Excel")
                            }
                        }
                    }
                }
            }
        }

        // Type & Status Filters
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ReportTypeFilter.entries.forEach { tf ->
                    FilterChip(
                        selected = typeFilter == tf,
                        onClick = {
                            typeFilter = tf
                            selectedWorkerKey = "ALL"
                        },
                        label = { Text(tf.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ReportStatusFilter.entries) { sf ->
                    FilterChip(
                        selected = statusFilter == sf,
                        onClick = { statusFilter = sf },
                        label = { Text(sf.label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(workerOptions, key = { it.first }) { (key, label) ->
                    FilterChip(
                        selected = selectedWorkerKey == key,
                        onClick = { selectedWorkerKey = key },
                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
        }

        // KPI Summary Grid
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                ReportKpiCard("Bookings", "${filtered.size}", ApnoCobalt, Modifier.weight(1f))
                ReportKpiCard("Revenue", "Rs.$totalRevenue", StatusAvailable, Modifier.weight(1f))
                ReportKpiCard("Customers", "$uniqueCustomers", Color(0xFF7C3AED), Modifier.weight(1f))
                ReportKpiCard("Done", "$completedCount", Color(0xFFB45309), Modifier.weight(1f))
            }
        }

        // Worker-wise Summary
        if (workerSummaries.isNotEmpty()) {
            item {
                Card(shape = RoundedCornerShape(16.dp)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Worker-wise Performance", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                        HorizontalDivider()
                        workerSummaries.forEach { (name, count, rev) ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(name, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                                Text("$count bookings • Rs.$rev", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = ApnoCobalt)
                            }
                        }
                    }
                }
            }
        }

        // Customer Data & Booking Rows
        item {
            Text("Customer & Booking Details (${filtered.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        if (filtered.isEmpty()) {
            item {
                Text("Is filter ke liye koi booking report nahi mili.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        } else {
            items(filtered, key = { it.uid }) { entry ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.size(16.dp), tint = ApnoCobalt)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(entry.customerName, fontWeight = FontWeight.Bold)
                            }
                            Surface(color = StatusAvailableBg, shape = RoundedCornerShape(50)) {
                                Text(
                                    text = "${entry.typeLabel} • ${entry.status.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusAvailable,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text("Mobile: ${entry.customerPhone} | Address: ${entry.customerAddress}", style = MaterialTheme.typography.bodySmall)
                        Text("Worker: ${entry.workerName}", style = MaterialTheme.typography.bodySmall, color = ApnoCobalt, fontWeight = FontWeight.Medium)
                        Text("Work/Items: ${entry.details} (${entry.slotOrDate})", style = MaterialTheme.typography.bodySmall)
                        Text("Amount: Rs.${entry.amountInr}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportKpiCard(title: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.1f))
    ) {
        Column(modifier = Modifier.padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = accent)
            Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
