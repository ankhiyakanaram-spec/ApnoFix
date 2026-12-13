package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ServiceCategory
import com.example.data.local.WorkerEntity
import com.example.sim.SimPhoneDetector
import com.example.ui.ApnoFixUiState
import com.example.ui.components.BookingConfirmationSheet
import com.example.ui.components.NewCustomerOfferCard
import com.example.ui.components.ServicePhotoSlider
import com.example.ui.components.WorkerCard
import com.example.ui.components.WorkerDetailAndReviewsSheet
import com.example.ui.components.icon
import com.example.ui.theme.ApnoCobalt
import com.example.ui.theme.StatusAvailable

@Composable
fun HomeScreen(
    uiState: ApnoFixUiState,
    onSelectCategory: (ServiceCategory?) -> Unit,
    onToggleAvailableOnly: () -> Unit,
    onSearchChange: (String) -> Unit,
    onConfirmBooking: (WorkerEntity, String, String) -> Unit,
    onSubmitReview: (Int, Int, String) -> Unit,
    onSyncClick: () -> Unit,
    onOpenAdminTab: () -> Unit,
    onOpenSalonTab: () -> Unit,
    onOpenBookingsTab: () -> Unit = {}
) {
    var detailWorker by remember { mutableStateOf<WorkerEntity?>(null) }
    var bookingWorker by remember { mutableStateOf<WorkerEntity?>(null) }
    val listState = rememberLazyListState()

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header with Logo, Customer Location & Quick Actions
        item(key = "home_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 2.dp,
                    modifier = Modifier.size(44.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_apnofix_emblem),
                        contentDescription = "ApnoFix",
                        modifier = Modifier.padding(4.dp),
                        contentScale = ContentScale.Fit
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Namaste, ${uiState.session.name.ifBlank { "Guest" }}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.LocationOn,
                            contentDescription = null,
                            tint = ApnoCobalt,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = uiState.session.address.ifBlank { "Nokhra Village Area" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onSyncClick,
                    modifier = Modifier.testTag("sync_button")
                ) {
                    Icon(Icons.Filled.Sync, contentDescription = "Sync Hostinger")
                }

                if (SimPhoneDetector.isOwnerSim(uiState.session.phone)) {
                    IconButton(
                        onClick = onOpenAdminTab,
                        modifier = Modifier.testTag("quick_admin_button")
                    ) {
                        Icon(
                            Icons.Filled.AdminPanelSettings,
                            contentDescription = "Owner Dashboard",
                            tint = ApnoCobalt
                        )
                    }
                }
            }
        }

        // Search Bar
        item(key = "home_search") {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Search Electrician, Plumber, CCTV, Architect...") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("home_search_input")
            )
        }

        // Quick Dispatch List Banner for Electrician, Plumber, CCTV & Architect workers
        if (uiState.matchedTechnicianWorker != null && uiState.technicianDispatchedBookings.isNotEmpty()) {
            item(key = "home_tech_banner") {
                Card(
                    onClick = onOpenBookingsTab,
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = com.example.ui.theme.StatusAvailableBg),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .testTag("home_tech_dispatch_banner")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.DirectionsRun,
                            contentDescription = "Dispatched Jobs",
                            tint = StatusAvailable
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${uiState.technicianDispatchedBookings.size} New Dispatch Visit(s)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = StatusAvailable
                            )
                            Text(
                                text = "Tap karein: Kiske ghar aur address par jaana hai",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Open Dispatch List",
                            tint = StatusAvailable
                        )
                    }
                }
            }
        }

        // Real-Photo Dashboard Slider (House Wiring, Plumbing, CCTV, Architect)
        item(key = "home_slider") {
            ServicePhotoSlider(
                onCategorySelected = { category ->
                    onSelectCategory(category)
                }
            )
        }

        // Hair Salon Zero-Wait 20-Min Slot Quick Card
        item(key = "home_salon_card") {
            Card(
                onClick = onOpenSalonTab,
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color(0xFFF3E8FF)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .testTag("home_salon_quick_card")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = androidx.compose.ui.graphics.Color(0xFF7C3AED),
                        modifier = Modifier.size(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Filled.ContentCut,
                                contentDescription = "Hair Salon",
                                tint = androidx.compose.ui.graphics.Color.White
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hair Salon • 20-Min Zero Wait Slots",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = androidx.compose.ui.graphics.Color(0xFF5B21B6)
                        )
                        Text(
                            text = "Cutting, Shaving, Facial fixed rates & 5-min reminder",
                            style = MaterialTheme.typography.bodySmall,
                            color = androidx.compose.ui.graphics.Color(0xFF6D28D9)
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Open Salon",
                        tint = androidx.compose.ui.graphics.Color(0xFF5B21B6)
                    )
                }
            }
        }

        // New Customer Welcome Offer
        uiState.offer?.let { offer ->
            item(key = "home_offer") {
                NewCustomerOfferCard(
                    offer = offer,
                    isEligible = uiState.isEligibleForNewCustomerOffer
                )
            }
        }

        // Service Categories + Available Filter
        item(key = "home_categories") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item(key = "cat_all") {
                    FilterChip(
                        selected = uiState.selectedCategory == null,
                        onClick = { onSelectCategory(null) },
                        label = { Text("All Services") }
                    )
                }
                items(ServiceCategory.entries, key = { it.name }) { category ->
                    FilterChip(
                        selected = uiState.selectedCategory == category,
                        onClick = {
                            onSelectCategory(if (uiState.selectedCategory == category) null else category)
                        },
                        leadingIcon = {
                            Icon(category.icon(), contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(category.shortLabel) }
                    )
                }
                item(key = "cat_available") {
                    FilterChip(
                        selected = uiState.onlyAvailable,
                        onClick = onToggleAvailableOnly,
                        leadingIcon = {
                            Icon(
                                Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = if (uiState.onlyAvailable) StatusAvailable else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Available Now") }
                    )
                }
            }
        }

        // Section Title
        item(key = "home_section_title") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = uiState.selectedCategory?.label ?: "Skilled Technicians Near You",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${uiState.filteredWorkers.size} found",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (uiState.filteredWorkers.isEmpty()) {
            item(key = "home_empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No technicians match your filter. Try clearing the search or category.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(uiState.filteredWorkers, key = { it.id }) { worker ->
                WorkerCard(
                    worker = worker,
                    onOpenDetails = { detailWorker = worker },
                    onBookClick = { bookingWorker = worker },
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
            }
        }
    }

    detailWorker?.let { worker ->
        val freshWorker = uiState.workers.firstOrNull { it.id == worker.id } ?: worker
        WorkerDetailAndReviewsSheet(
            worker = freshWorker,
            reviews = uiState.reviews,
            onDismiss = { detailWorker = null },
            onBookNow = { bookingWorker = freshWorker },
            onSubmitReview = { rating, comment ->
                onSubmitReview(freshWorker.id, rating, comment)
            }
        )
    }

    bookingWorker?.let { worker ->
        BookingConfirmationSheet(
            worker = worker,
            session = uiState.session,
            offer = uiState.offer,
            isEligibleForOffer = uiState.isEligibleForNewCustomerOffer,
            onDismiss = { bookingWorker = null },
            onConfirmBooking = { note, slot ->
                onConfirmBooking(worker, note, slot)
                bookingWorker = null
            }
        )
    }
}
