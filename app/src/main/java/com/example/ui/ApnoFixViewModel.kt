package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.alerts.ApnoFixAlertManager
import com.example.alerts.ApnoFixMessagingService
import com.example.alerts.InAppAlertBanner
import com.example.data.local.ApnoFixDatabase
import com.example.data.local.BookingEntity
import com.example.data.local.BookingStatus
import com.example.data.local.OfferEntity
import com.example.data.local.ReviewEntity
import com.example.data.local.SalonBookingEntity
import com.example.data.local.SalonServiceItemEntity
import com.example.data.local.SalonWorkerEntity
import com.example.data.local.ServiceCategory
import com.example.data.local.SessionPreferences
import com.example.data.local.UserSession
import com.example.data.local.WorkerAvailability
import com.example.data.local.WorkerEntity
import com.example.data.repository.AdminVisitorStats
import com.example.data.repository.ApnoFixRepository
import com.example.data.repository.RegisteredCustomerProfile
import com.example.sim.SimPhoneDetector
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class ApnoFixUiState(
    val session: UserSession = UserSession(),
    val workers: List<WorkerEntity> = emptyList(),
    val reviews: List<ReviewEntity> = emptyList(),
    val offer: OfferEntity? = null,
    val salonOffer: OfferEntity? = null,
    val allBookings: List<BookingEntity> = emptyList(),
    val salonWorkers: List<SalonWorkerEntity> = emptyList(),
    val salonServices: List<SalonServiceItemEntity> = emptyList(),
    val salonBookings: List<SalonBookingEntity> = emptyList(),
    val selectedCategory: ServiceCategory? = null,
    val onlyAvailable: Boolean = false,
    val searchQuery: String = "",
    val isAdminUnlocked: Boolean = false,
    val activeAlertBanner: InAppAlertBanner? = null,
    val statusMessage: String? = null,
    val isBusy: Boolean = false,
    val visitorStats: AdminVisitorStats = AdminVisitorStats(),
    val registeredProfileMatch: RegisteredCustomerProfile? = null,
    val isLookingUpProfile: Boolean = false
) {
    val customerBookings: List<BookingEntity>
        get() = if (session.phone.isBlank()) emptyList()
        else allBookings.filter { SimPhoneDetector.isSamePhone(it.customerPhone, session.phone) }

    val customerSalonBookings: List<SalonBookingEntity>
        get() = if (session.phone.isBlank()) emptyList()
        else salonBookings.filter { SimPhoneDetector.isSamePhone(it.customerPhone, session.phone) }

    val loggedInSalonWorker: SalonWorkerEntity?
        get() = if (session.activeSalonWorkerId <= 0) null
        else salonWorkers.firstOrNull {
            it.id == session.activeSalonWorkerId &&
                it.phone.isNotBlank() &&
                SimPhoneDetector.isSamePhone(
                    session.activeSalonWorkerPhone.ifBlank { session.phone },
                    it.phone
                )
        }

    val matchedTechnicianWorkers: List<WorkerEntity>
        get() = if (session.phone.isBlank()) emptyList()
        else workers.filter { it.phone.isNotBlank() && SimPhoneDetector.isSamePhone(it.phone, session.phone) }

    val matchedTechnicianWorker: WorkerEntity?
        get() = matchedTechnicianWorkers.firstOrNull()

    val technicianDispatchedBookings: List<BookingEntity>
        get() {
            val workerIds = matchedTechnicianWorkers.map { it.id }.toSet()
            val workerNames = matchedTechnicianWorkers
                .map { it.name.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .toSet()
            if (workerIds.isEmpty() && workerNames.isEmpty()) return emptyList()
            return allBookings
                .filter {
                    (it.workerId in workerIds || it.workerName.trim().lowercase() in workerNames) &&
                        it.status == BookingStatus.DISPATCHED
                }
                .sortedByDescending { it.createdAtMillis }
        }

    val technicianCompletedBookings: List<BookingEntity>
        get() {
            val workerIds = matchedTechnicianWorkers.map { it.id }.toSet()
            val workerNames = matchedTechnicianWorkers
                .map { it.name.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .toSet()
            if (workerIds.isEmpty() && workerNames.isEmpty()) return emptyList()
            return allBookings
                .filter {
                    (it.workerId in workerIds || it.workerName.trim().lowercase() in workerNames) &&
                        it.status == BookingStatus.COMPLETED
                }
                .sortedByDescending { it.createdAtMillis }
        }

    val technicianAssignedBookings: List<BookingEntity>
        get() = technicianDispatchedBookings

    val isEligibleForNewCustomerOffer: Boolean
        get() = customerBookings.none { it.status != BookingStatus.CANCELLED }

    val isEligibleForSalonOffer: Boolean
        get() = customerSalonBookings.none { it.status != BookingStatus.CANCELLED }

    val filteredWorkers: List<WorkerEntity>
        get() = workers.filter { w ->
            val catMatch = selectedCategory == null || w.category == selectedCategory
            val availMatch = !onlyAvailable || w.availability == WorkerAvailability.AVAILABLE
            val queryMatch = searchQuery.isBlank() ||
                w.name.contains(searchQuery, ignoreCase = true) ||
                w.specialty.contains(searchQuery, ignoreCase = true) ||
                w.villageArea.contains(searchQuery, ignoreCase = true)
            catMatch && availMatch && queryMatch
        }
}

class ApnoFixViewModel(application: Application) : AndroidViewModel(application) {

    private val alertManager = ApnoFixAlertManager(application)
    private val repository = ApnoFixRepository(
        appContext = application,
        dao = ApnoFixDatabase.getInstance(application).dao(),
        prefs = SessionPreferences(application),
        alertManager = alertManager
    )

    private val selectedCategory = MutableStateFlow<ServiceCategory?>(null)
    private val onlyAvailable = MutableStateFlow(false)
    private val searchQuery = MutableStateFlow("")
    private val isAdminUnlocked = MutableStateFlow(false)
    private val activeAlertBanner = MutableStateFlow<InAppAlertBanner?>(null)
    private val statusMessage = MutableStateFlow<String?>(null)
    private val isBusy = MutableStateFlow(false)
    private val registeredProfileMatch = MutableStateFlow<RegisteredCustomerProfile?>(null)
    private val isLookingUpProfile = MutableStateFlow(false)
    private var profileLookupJob: Job? = null

    private val filterState = combine(
        selectedCategory,
        onlyAvailable,
        searchQuery,
        isAdminUnlocked
    ) { cat, avail, query, admin ->
        FilterQuad(cat, avail, query, admin)
    }

    private val transientState = combine(
        activeAlertBanner,
        statusMessage,
        isBusy,
        registeredProfileMatch,
        isLookingUpProfile
    ) { banner, msg, busy, profileMatch, lookingUp ->
        TransientState(banner, msg, busy, profileMatch, lookingUp)
    }

    private val salonState = combine(
        repository.salonWorkersFlow,
        repository.salonServicesFlow,
        repository.salonBookingsFlow,
        repository.salonOfferFlow
    ) { sw, ss, sb, so ->
        SalonQuad(sw, ss, sb, so)
    }

    private val coreDataState = combine(
        repository.sessionFlow,
        repository.workersFlow,
        repository.reviewsFlow,
        repository.offerFlow,
        repository.allBookingsFlow
    ) { session, workers, reviews, offer, bookings ->
        CoreDataQuint(session, workers, reviews, offer, bookings)
    }

    val uiState: StateFlow<ApnoFixUiState> = combine(
        coreDataState,
        salonState,
        filterState,
        transientState,
        repository.visitorStatsFlow
    ) { core, salon, filter, transient, stats ->
        ApnoFixUiState(
            session = core.session,
            workers = core.workers,
            reviews = core.reviews,
            offer = core.offer,
            salonOffer = salon.offer,
            allBookings = core.bookings,
            salonWorkers = salon.workers,
            salonServices = salon.services,
            salonBookings = salon.bookings,
            selectedCategory = filter.category,
            onlyAvailable = filter.onlyAvailable,
            searchQuery = filter.searchQuery,
            isAdminUnlocked = filter.isAdminUnlocked,
            activeAlertBanner = transient.banner,
            statusMessage = transient.message,
            isBusy = transient.isBusy,
            visitorStats = stats,
            registeredProfileMatch = transient.registeredProfileMatch,
            isLookingUpProfile = transient.isLookingUpProfile
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ApnoFixUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureInitialDataSeeded()
            repository.syncFromHostingerIfConfigured(recordVisit = true)
        }
        ApnoFixMessagingService.fetchCurrentTokenIfConfigured(application) { token ->
            viewModelScope.launch {
                repository.saveAndRegisterFcmToken(token)
            }
        }
        startRemoteAlertPolling()
    }

    private fun startRemoteAlertPolling() {
        viewModelScope.launch {
            while (isActive) {
                delay(8000)
                val current = uiState.value
                val session = current.session
                val isOwnerDevice = isAdminUnlocked.value ||
                    (SimPhoneDetector.isOwnerSim(session.phone) && session.adminBearerToken.isNotBlank())
                val isSalonWorkerDevice = session.activeSalonWorkerId > 0 ||
                    (session.phone.isNotBlank() && current.salonWorkers.any {
                        it.phone.isNotBlank() && SimPhoneDetector.isSamePhone(it.phone, session.phone)
                    })
                val isTechnicianDevice = session.phone.isNotBlank() && current.workers.any {
                    it.phone.isNotBlank() && SimPhoneDetector.isSamePhone(it.phone, session.phone)
                }
                val banner = repository.pollRemoteAlerts(isAdminMode = isOwnerDevice)
                if (banner != null) {
                    activeAlertBanner.value = banner
                }
                if (isOwnerDevice) {
                    repository.syncOwnerLiveData()
                } else if (session.isLoggedIn && session.phone.isNotBlank()) {
                    repository.syncFromHostingerIfConfigured()
                }
            }
        }
    }

    fun selectCategory(category: ServiceCategory?) {
        selectedCategory.value = category
    }

    fun toggleOnlyAvailable() {
        onlyAvailable.value = !onlyAvailable.value
    }

    fun updateSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun lookupRegisteredProfileForPhone(rawPhone: String) {
        val phone10 = SimPhoneDetector.last10Digits(rawPhone)
        profileLookupJob?.cancel()
        if (phone10.length != 10) {
            isLookingUpProfile.value = false
            registeredProfileMatch.value = null
            return
        }
        profileLookupJob = viewModelScope.launch {
            isLookingUpProfile.value = true
            val match = repository.lookupRegisteredCustomerProfile(phone10)
            registeredProfileMatch.value = match
            isLookingUpProfile.value = false
        }
    }

    fun updateCustomerProfile(name: String, address: String) {
        viewModelScope.launch {
            isBusy.value = true
            repository.updateCustomerProfile(name, address)
            isBusy.value = false
            statusMessage.value = "Name & Address updated!"
        }
    }

    fun loginCustomer(name: String, phone: String, address: String, simVerified: Boolean) {
        viewModelScope.launch {
            isBusy.value = true
            repository.loginCustomer(name, phone, address, simVerified)
            repository.syncFromHostingerIfConfigured()
            val token = uiState.value.session.fcmToken
            if (token.isNotBlank()) {
                repository.saveAndRegisterFcmToken(token)
            }
            isBusy.value = false
            statusMessage.value = "Welcome to ApnoFix, ${name.trim()}!"
        }
    }

    fun logoutCustomer() {
        viewModelScope.launch {
            profileLookupJob?.cancel()
            registeredProfileMatch.value = null
            isLookingUpProfile.value = false
            repository.logoutCustomer()
            isAdminUnlocked.value = false
        }
    }

    fun createBooking(worker: WorkerEntity, problemNote: String, preferredSlot: String) {
        viewModelScope.launch {
            isBusy.value = true
            val (booking, alertBanner) = repository.createBooking(worker, problemNote, preferredSlot)
            isBusy.value = false
            activeAlertBanner.value = alertBanner
            val offerText = if (booking.discountInr > 0) " (Saved Rs.${booking.discountInr}!)" else ""
            statusMessage.value = "Booking #${booking.id} confirmed for ${worker.name}$offerText"
        }
    }

    fun submitReview(workerId: Int, rating: Int, comment: String) {
        viewModelScope.launch {
            repository.submitReview(workerId, rating, comment)
            statusMessage.value = "Thank you! Your review has been published."
        }
    }

    fun claimOrUnlockAdmin(
        pin: String,
        verifiedOwnerPhone: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.claimOrVerifyAdminPin(pin, verifiedOwnerPhone)
            res.onSuccess {
                isAdminUnlocked.value = true
                statusMessage.value = "Owner Dashboard unlocked (SIM 6367163229 verified)"
                repository.syncOwnerLiveData()
                onSuccess()
            }.onFailure { err ->
                statusMessage.value = err.message ?: "Owner verification failed"
            }
        }
    }

    fun refreshOwnerVisitorStats(showFeedback: Boolean = false) {
        viewModelScope.launch {
            val res = repository.refreshAdminVisitorStats()
            if (showFeedback) {
                res.onSuccess { stats ->
                    statusMessage.value = "Live stats: ${stats.activeUsers} active • ${stats.totalVisitors} visitors"
                }.onFailure { err ->
                    statusMessage.value = err.message ?: "Stats update failed"
                }
            }
        }
    }

    fun lockAdmin() {
        isAdminUnlocked.value = false
    }

    fun dispatchTechnician(booking: BookingEntity) {
        viewModelScope.launch {
            isBusy.value = true
            val res = repository.dispatchTechnician(booking)
            isBusy.value = false
            res.onSuccess {
                statusMessage.value = "Dispatched! Alerts sent to ${booking.customerName} & ${booking.workerName}."
            }.onFailure { err ->
                if (err.message?.contains("expire", ignoreCase = true) == true) {
                    isAdminUnlocked.value = false
                }
                statusMessage.value = err.message ?: "Dispatch failed"
            }
        }
    }

    fun updateBookingStatus(bookingId: Int, status: BookingStatus) {
        viewModelScope.launch {
            val res = repository.updateBookingStatus(bookingId, status)
            res.onSuccess {
                statusMessage.value = "Booking #$bookingId updated to ${status.label}"
            }.onFailure { err ->
                if (err.message?.contains("expire", ignoreCase = true) == true) {
                    isAdminUnlocked.value = false
                }
                statusMessage.value = err.message ?: "Status update failed"
            }
        }
    }

    fun saveWorker(worker: WorkerEntity) {
        viewModelScope.launch {
            val res = repository.saveWorker(worker)
            res.onSuccess {
                statusMessage.value = if (worker.id == 0) "Worker ${worker.name} added" else "Worker ${worker.name} updated"
            }.onFailure { err ->
                if (err.message?.contains("expire", ignoreCase = true) == true) {
                    isAdminUnlocked.value = false
                }
                statusMessage.value = err.message ?: "Failed to save worker on server"
            }
        }
    }

    fun toggleWorkerAvailability(workerId: Int, availability: WorkerAvailability) {
        viewModelScope.launch {
            repository.toggleWorkerAvailability(workerId, availability)
            statusMessage.value = "Availability set to ${availability.label}"
        }
    }

    fun deleteWorker(workerId: Int) {
        viewModelScope.launch {
            repository.deleteWorker(workerId)
            statusMessage.value = "Worker profile removed"
        }
    }

    fun moderateReview(review: ReviewEntity, isVisible: Boolean, adminReply: String?) {
        viewModelScope.launch {
            repository.moderateReview(review, isVisible, adminReply)
            statusMessage.value = if (isVisible) "Review updated & visible" else "Review hidden from public"
        }
    }

    fun deleteReview(review: ReviewEntity) {
        viewModelScope.launch {
            repository.deleteReview(review)
            statusMessage.value = "Review deleted"
        }
    }

    fun saveOffer(offer: OfferEntity) {
        viewModelScope.launch {
            repository.saveOffer(offer)
            statusMessage.value = if (offer.id == 2) "Salon Welcome Offer updated" else "New Customer Offer updated"
        }
    }

    fun saveSalonOfferByWorker(offer: OfferEntity, worker: SalonWorkerEntity) {
        viewModelScope.launch {
            repository.saveSalonOfferByWorker(offer, worker)
            statusMessage.value = "Salon Welcome Offer updated!"
        }
    }

    fun saveAndTestHostingerUrl(url: String) {
        viewModelScope.launch {
            isBusy.value = true
            val res = repository.saveAndTestHostingerUrl(url)
            isBusy.value = false
            statusMessage.value = res.getOrElse { it.message ?: "Hostinger connection error" }
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            isBusy.value = true
            val res = repository.syncFromHostingerIfConfigured()
            isBusy.value = false
            statusMessage.value = res.getOrElse { it.message ?: "Local offline mode active" }
        }
    }

    fun refreshSalonSilently() {
        viewModelScope.launch {
            repository.syncSalonLiveData()
        }
    }

    fun refreshBookingsSilently() {
        viewModelScope.launch {
            repository.syncTechnicianLiveData()
        }
    }

    // ==================== HAIR SALON ACTIONS ====================

    fun createSalonBooking(
        worker: SalonWorkerEntity,
        selectedServices: List<SalonServiceItemEntity>,
        dateKey: String,
        slotStartMinute: Int,
        slotLabel: String,
        slotEpochMillis: Long,
        onBooked: () -> Unit = {}
    ) {
        viewModelScope.launch {
            isBusy.value = true
            val res = repository.createSalonBooking(
                worker = worker,
                selectedServices = selectedServices,
                dateKey = dateKey,
                slotStartMinute = slotStartMinute,
                slotLabel = slotLabel,
                slotEpochMillis = slotEpochMillis
            )
            isBusy.value = false
            res.onSuccess { (booking, banner) ->
                activeAlertBanner.value = banner
                statusMessage.value = "Salon Slot ${booking.slotLabel} booked! 5-min reminder set."
                onBooked()
            }.onFailure { err ->
                statusMessage.value = err.message ?: "Unable to book slot"
            }
        }
    }

    fun loginSalonWorker(passcode: String, verifiedWorkerPhone: String) {
        viewModelScope.launch {
            val res = repository.loginSalonWorker(passcode, verifiedWorkerPhone)
            res.onSuccess { w ->
                statusMessage.value = "Salon Worker Desk unlocked: ${w.barberName}"
            }.onFailure { err ->
                statusMessage.value = err.message ?: "Mobile number not registered"
            }
        }
    }

    fun logoutSalonWorker() {
        viewModelScope.launch {
            repository.logoutSalonWorker()
            statusMessage.value = "Logged out from Salon Worker Desk"
        }
    }

    fun updateSalonWorkerSelfControl(worker: SalonWorkerEntity) {
        viewModelScope.launch {
            repository.updateSalonWorkerSelfControl(worker)
            statusMessage.value = "Salon timing, availability & slot settings saved"
        }
    }

    fun saveSalonServiceItem(item: SalonServiceItemEntity, worker: SalonWorkerEntity) {
        viewModelScope.launch {
            repository.saveSalonServiceItem(item, worker)
            statusMessage.value = "${item.name} (Rs.${item.priceInr}) saved"
        }
    }

    fun deleteSalonServiceItem(itemId: Int, worker: SalonWorkerEntity) {
        viewModelScope.launch {
            repository.deleteSalonServiceItem(itemId, worker)
            statusMessage.value = "Service item removed"
        }
    }

    fun updateSalonBookingStatus(bookingId: Int, status: BookingStatus, worker: SalonWorkerEntity? = null) {
        viewModelScope.launch {
            repository.updateSalonBookingStatus(bookingId, status, worker)
            statusMessage.value = "Salon slot #$bookingId marked ${status.label}"
        }
    }

    fun adminSaveSalonWorker(worker: SalonWorkerEntity) {
        viewModelScope.launch {
            repository.adminSaveSalonWorker(worker)
            statusMessage.value = if (worker.id == 0) {
                "Salon Worker ${worker.barberName} (${worker.workerCode}) added!"
            } else {
                "Salon Worker ${worker.barberName} updated"
            }
        }
    }

    fun adminDeleteSalonWorker(workerId: Int) {
        viewModelScope.launch {
            repository.adminDeleteSalonWorker(workerId)
            statusMessage.value = "Salon Worker removed"
        }
    }

    fun testAdminBookingAlert() {
        val title = "New Booking Alert - ApnoFix"
        val message = "Test Alert: Customer in Nokhra requested Electrician visit."
        alertManager.triggerAdminBookingAlert(title, message)
        activeAlertBanner.value = InAppAlertBanner(isAdminAlert = true, title = title, message = message)
    }

    fun testCustomerVisitAlert() {
        val title = "Technician Visit Alert - ApnoFix"
        val message = "Test Alert: Ramesh Kumar (Electrician) is arriving at your home!"
        alertManager.triggerCustomerVisitAlert(title, message)
        activeAlertBanner.value = InAppAlertBanner(isAdminAlert = false, title = title, message = message)
    }

    fun testTechnicianJobAlert() {
        val title = "New Job Dispatched - ApnoFix"
        val message = "Test Job Alert: Owner dispatched Customer booking in Nokhra Ward 4!"
        alertManager.triggerTechnicianJobAlert(title, message)
        activeAlertBanner.value = InAppAlertBanner(
            isAdminAlert = false,
            isTechnicianAlert = true,
            title = title,
            message = message
        )
    }

    fun testSalonWorkerAndReminderAlert(isReminder: Boolean) {
        if (isReminder) {
            val title = "5 Min Alert: Hair Salon Baari! - ApnoFix"
            val message = "Test Reminder: Aapka 10:40 AM Hair Salon slot 5 minute me shuru hoga."
            alertManager.triggerSalonCustomerReminderAlert(title, message)
            activeAlertBanner.value = InAppAlertBanner(isAdminAlert = false, isSalonAlert = true, title = title, message = message)
        } else {
            val title = "Salon Slot SMS"
            val message = "10:40 AM (Today) • Customer booked Cutting + Shaving • Rs.90"
            alertManager.triggerSalonWorkerAlert(title, message)
            activeAlertBanner.value = InAppAlertBanner(isAdminAlert = false, isSalonAlert = true, title = title, message = message)
        }
    }

    fun dismissAlertBanner() {
        alertManager.stopSound()
        activeAlertBanner.value = null
    }

    fun clearStatusMessage() {
        statusMessage.value = null
    }

    private data class FilterQuad(
        val category: ServiceCategory?,
        val onlyAvailable: Boolean,
        val searchQuery: String,
        val isAdminUnlocked: Boolean
    )

    private data class TransientState(
        val banner: InAppAlertBanner?,
        val message: String?,
        val isBusy: Boolean,
        val registeredProfileMatch: RegisteredCustomerProfile?,
        val isLookingUpProfile: Boolean
    )

    private data class SalonQuad(
        val workers: List<SalonWorkerEntity>,
        val services: List<SalonServiceItemEntity>,
        val bookings: List<SalonBookingEntity>,
        val offer: OfferEntity?
    )

    private data class CoreDataQuint(
        val session: UserSession,
        val workers: List<WorkerEntity>,
        val reviews: List<ReviewEntity>,
        val offer: OfferEntity?,
        val bookings: List<BookingEntity>
    )
}
