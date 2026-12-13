package com.example.data.repository

import android.content.Context
import com.example.alerts.ApnoFixAlertManager
import com.example.alerts.InAppAlertBanner
import com.example.alerts.SalonReminderScheduler
import com.example.data.local.ApnoFixDao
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
import com.example.data.remote.HostingerApiService
import com.example.data.remote.RemoteBookingDto
import com.example.data.remote.VisitorStatsDto
import com.example.sim.SimPhoneDetector
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import retrofit2.HttpException
import kotlin.math.roundToInt

data class AdminVisitorStats(
    val activeUsers: Int = 0,
    val totalVisitors: Int = 0,
    val totalVisits: Int = 0,
    val todayVisitors: Int = 0,
    val registeredCustomers: Int = 0,
    val isLiveFromServer: Boolean = false
)

data class RegisteredCustomerProfile(
    val phone10: String,
    val name: String,
    val address: String
)

class ApnoFixRepository(
    private val appContext: Context,
    private val dao: ApnoFixDao,
    private val prefs: SessionPreferences,
    private val alertManager: ApnoFixAlertManager
) {
    val sessionFlow: Flow<UserSession> = prefs.sessionFlow
    private val _visitorStats = MutableStateFlow(AdminVisitorStats())
    val visitorStatsFlow: StateFlow<AdminVisitorStats> = _visitorStats.asStateFlow()
    val workersFlow: Flow<List<WorkerEntity>> = dao.observeAllWorkers()
    val reviewsFlow: Flow<List<ReviewEntity>> = dao.observeAllReviews()
    val offerFlow: Flow<OfferEntity?> = dao.observeOffer()
    val salonOfferFlow: Flow<OfferEntity?> = dao.observeSalonOffer()
    val allBookingsFlow: Flow<List<BookingEntity>> = dao.observeAllBookings()
    val salonWorkersFlow: Flow<List<SalonWorkerEntity>> = dao.observeAllSalonWorkers()
    val salonServicesFlow: Flow<List<SalonServiceItemEntity>> = dao.observeAllSalonServices()
    val salonBookingsFlow: Flow<List<SalonBookingEntity>> = dao.observeAllSalonBookings()

    fun customerBookingsFlow(phone: String): Flow<List<BookingEntity>> =
        dao.observeCustomerBookings(phone)

    suspend fun ensureInitialDataSeeded() {
        if (dao.countWorkers() == 0) {
            val initialWorkers = listOf(
                WorkerEntity(
                    name = "Ramesh Kumar Bishnoi",
                    category = ServiceCategory.ELECTRICIAN,
                    specialty = "House Wiring, MCB Box, Submersible Motor & Inverter",
                    villageArea = "Nokhra & Nearby Villages (15 km)",
                    phone = "9829112233",
                    experienceYears = 9,
                    visitChargeInr = 150,
                    availability = WorkerAvailability.AVAILABLE,
                    bio = "Certified village electrician for full house copper wiring, single/3-phase motor starter repair, and earthing.",
                    rating = 4.9,
                    reviewCount = 2
                ),
                WorkerEntity(
                    name = "Mahendra Singh",
                    category = ServiceCategory.PLUMBER,
                    specialty = "CPVC Pipe Fitting, Water Tank, Bathroom & Motor Line",
                    villageArea = "Nokhra, Bap & Phalodi Road",
                    phone = "9829445566",
                    experienceYears = 7,
                    visitChargeInr = 150,
                    availability = WorkerAvailability.AVAILABLE,
                    bio = "Specialist in new home plumbing layouts, solar/overhead tank piping, and leakage fixing.",
                    rating = 4.8,
                    reviewCount = 1
                ),
                WorkerEntity(
                    name = "Vikram Jangid",
                    category = ServiceCategory.CCTV,
                    specialty = "HD & Wi-Fi CCTV Camera, DVR/NVR & Mobile View Setup",
                    villageArea = "Nokhra, Chadi & Rural Markets",
                    phone = "9784556677",
                    experienceYears = 6,
                    visitChargeInr = 250,
                    availability = WorkerAvailability.AVAILABLE,
                    bio = "Installs night-vision outdoor CCTV cameras for homes, farms, godowns, and shops with mobile app alerts.",
                    rating = 5.0,
                    reviewCount = 1
                ),
                WorkerEntity(
                    name = "Ar. Suresh Choudhary",
                    category = ServiceCategory.ARCHITECT,
                    specialty = "Village Home 2D Floor Plan, 3D Elevation & Vastu Map",
                    villageArea = "Nokhra & District Wide",
                    phone = "9414778899",
                    experienceYears = 11,
                    visitChargeInr = 500,
                    availability = WorkerAvailability.BUSY,
                    bio = "Designs practical, airy village homes, farmhouses, and commercial shops with exact material estimation.",
                    rating = 4.9,
                    reviewCount = 1
                ),
                WorkerEntity(
                    name = "Kishan Lal",
                    category = ServiceCategory.ELECTRICIAN,
                    specialty = "Ceiling Fan, AC Point, Borewell Starter & Fault Finding",
                    villageArea = "Nokhra East & Dhani Areas",
                    phone = "9660114422",
                    experienceYears = 5,
                    visitChargeInr = 120,
                    availability = WorkerAvailability.AVAILABLE,
                    bio = "Fast doorstep electrical fault troubleshooting and agriculture borewell starter repairs.",
                    rating = 4.7,
                    reviewCount = 0
                )
            )
            dao.insertWorkers(initialWorkers)

            val initialReviews = listOf(
                ReviewEntity(
                    workerId = 1,
                    customerName = "Bhagirath Ram",
                    customerPhone = "+91 9829000001",
                    rating = 5,
                    comment = "Hamare naye ghar ki poori wiring aur MCB board time par aur bahut safai se kiya.",
                    isVisible = true,
                    adminReply = "Thank you ji! ApnoFix par bharosa rakhne ke liye dhanyavaad."
                ),
                ReviewEntity(
                    workerId = 1,
                    customerName = "Sunita Devi",
                    customerPhone = "+91 9829000002",
                    rating = 5,
                    comment = "Submersible motor aur inverter ka connection turant theek kar diya.",
                    isVisible = true
                ),
                ReviewEntity(
                    workerId = 2,
                    customerName = "Omprakash",
                    customerPhone = "+91 9829000003",
                    rating = 5,
                    comment = "Tanki aur bathroom pipeline ka kaam bilkul leakage free hua.",
                    isVisible = true
                ),
                ReviewEntity(
                    workerId = 3,
                    customerName = "Hanuman Logistic Yard",
                    customerPhone = "+91 9829000004",
                    rating = 5,
                    comment = "4 CCTV camera lagwaye, mobile par live view bilkul clear chal raha hai.",
                    isVisible = true
                ),
                ReviewEntity(
                    workerId = 4,
                    customerName = "Devendra Kumar",
                    customerPhone = "+91 9829000005",
                    rating = 5,
                    comment = "Gaon me plot ke hisab se bahut accha 2D map aur 3D elevation banaya.",
                    isVisible = true
                )
            )
            dao.insertReviews(initialReviews)
        }

        if (dao.getOfferSync() == null) {
            dao.saveOffer(
                OfferEntity(
                    id = 1,
                    title = "New Customer Welcome Offer",
                    subtitle = "Get 20% OFF (up to Rs.100) on your first Electric, Plumbing, CCTV or Architect visit!",
                    promoCode = "APNOFIRST20",
                    discountPercent = 20,
                    maxDiscountInr = 100,
                    isActive = true
                )
            )
        }

        if (dao.getSalonOfferSync() == null) {
            dao.saveOffer(
                OfferEntity(
                    id = 2,
                    title = "Salon Welcome Offer",
                    subtitle = "Get 20% OFF (up to Rs.50) on your first Hair Salon 20-min slot!",
                    promoCode = "SALONFIRST20",
                    discountPercent = 20,
                    maxDiscountInr = 50,
                    isActive = true
                )
            )
        }

        if (dao.countSalonWorkers() == 0) {
            val defaultSalonId = dao.insertSalonWorker(
                SalonWorkerEntity(
                    workerCode = "SALON01",
                    passcode = "1234",
                    shopName = "ApnoFix Hair Salon",
                    barberName = "Ankush Hair Stylist",
                    villageArea = "Main Market, Nokhra",
                    phone = "6367163229",
                    availability = WorkerAvailability.AVAILABLE,
                    openStartMinute = 480,
                    closeEndMinute = 1200,
                    slotDurationMinutes = 20,
                    blockedSlotKeys = ""
                )
            ).toInt()

            dao.insertSalonServices(
                listOf(
                    SalonServiceItemEntity(salonWorkerId = defaultSalonId, name = "Hair Cutting", priceInr = 60, durationMinutes = 20),
                    SalonServiceItemEntity(salonWorkerId = defaultSalonId, name = "Shaving / Beard Trim", priceInr = 40, durationMinutes = 15),
                    SalonServiceItemEntity(salonWorkerId = defaultSalonId, name = "Cutting + Shaving Combo", priceInr = 90, durationMinutes = 35),
                    SalonServiceItemEntity(salonWorkerId = defaultSalonId, name = "Facial / Glow Cleanup", priceInr = 180, durationMinutes = 45),
                    SalonServiceItemEntity(salonWorkerId = defaultSalonId, name = "Head Oil Massage", priceInr = 50, durationMinutes = 15),
                    SalonServiceItemEntity(salonWorkerId = defaultSalonId, name = "Hair Color / Dye", priceInr = 120, durationMinutes = 40)
                )
            )
        }
    }

    suspend fun loginCustomer(
        name: String,
        phone: String,
        address: String,
        simVerified: Boolean
    ) {
        prefs.saveCustomerLogin(name, phone, address, simVerified)
        val session = prefs.sessionFlow.first()
        val isTechnician = dao.observeAllWorkers().first().any {
            SimPhoneDetector.isSamePhone(it.phone, phone)
        }
        val isSalonWorker = dao.getAllSalonWorkersSync().any {
            it.phone.isNotBlank() && SimPhoneDetector.isSamePhone(it.phone, phone)
        }
        val fcmRole = when {
            SimPhoneDetector.isOwnerSim(phone) -> "ADMIN"
            isSalonWorker -> "SALON_WORKER"
            isTechnician -> "TECHNICIAN"
            else -> "CUSTOMER"
        }
        val deviceId = prefs.getOrCreateDeviceId()
        HostingerApiService.create(session.hostingerUrl)?.let { api ->
            runCatching {
                api.loginCustomer(
                    mapOf(
                        "phone" to phone,
                        "name" to name,
                        "address" to address,
                        "sim_verified" to if (simVerified) 1 else 0,
                        "visitor_id" to deviceId
                    )
                )
                if (session.fcmToken.isNotBlank()) {
                    api.registerFcmToken(
                        mapOf(
                            "role" to fcmRole,
                            "phone" to phone,
                            "fcm_token" to session.fcmToken
                        )
                    )
                }
            }
        }
    }

    suspend fun updateCustomerProfile(name: String, address: String) {
        val cleanName = name.trim()
        val cleanAddress = address.trim()
        prefs.updateCustomerProfile(cleanName, cleanAddress)
        val session = prefs.sessionFlow.first()
        if (session.phone.isBlank()) return
        val deviceId = prefs.getOrCreateDeviceId()
        HostingerApiService.create(session.hostingerUrl)?.let { api ->
            runCatching {
                api.loginCustomer(
                    mapOf(
                        "phone" to session.phone,
                        "name" to cleanName,
                        "address" to cleanAddress,
                        "sim_verified" to if (session.simVerified) 1 else 0,
                        "visitor_id" to deviceId
                    )
                )
            }
        }
    }

    suspend fun lookupRegisteredCustomerProfile(phone: String): RegisteredCustomerProfile? {
        val phone10 = SimPhoneDetector.last10Digits(phone)
        if (phone10.length != 10) return null

        val localCached = prefs.getSavedProfileByPhone(phone10)
        val localBookingMatch = dao.getAllBookingsSync()
            .filter { SimPhoneDetector.isSamePhone(it.customerPhone, phone10) }
            .maxByOrNull { it.id }
            ?.let { it.customerName.trim() to it.customerAddress.trim() }
        val localSalonBookingMatch = dao.getAllSalonBookingsSync()
            .filter { SimPhoneDetector.isSamePhone(it.customerPhone, phone10) }
            .maxByOrNull { it.id }
            ?.let { it.customerName.trim() to it.customerAddress.trim() }

        val localBest = listOfNotNull(localCached, localBookingMatch, localSalonBookingMatch)
            .firstOrNull { it.first.isNotBlank() || it.second.isNotBlank() }

        val session = prefs.sessionFlow.first()
        val api = HostingerApiService.create(session.hostingerUrl)
        if (api != null) {
            val deviceId = prefs.getOrCreateDeviceId()
            val normalizedPhone = SimPhoneDetector.normalizeIndianPhone(phone10)
            val remoteMatch = runCatching {
                val res = api.bootstrap(
                    phone = normalizedPhone,
                    visitorId = deviceId,
                    isVisit = 0
                )
                if (!res.ok) return@runCatching null

                val fromCustomer = res.customer?.let {
                    it.name.trim() to it.address.trim()
                }?.takeIf { it.first.isNotBlank() || it.second.isNotBlank() }

                val fromBooking = res.bookings
                    .filter { SimPhoneDetector.isSamePhone(it.customerPhone, phone10) }
                    .maxByOrNull { it.id }
                    ?.let { it.customerName.trim() to it.customerAddress.trim() }
                    ?.takeIf { it.first.isNotBlank() || it.second.isNotBlank() }

                val fromSalonBooking = res.salonBookings
                    .filter { SimPhoneDetector.isSamePhone(it.customerPhone, phone10) }
                    .maxByOrNull { it.id }
                    ?.let { it.customerName.trim() to it.customerAddress.trim() }
                    ?.takeIf { it.first.isNotBlank() || it.second.isNotBlank() }

                val fromWorkersFallback = res.salonWorkers
                    .firstOrNull { it.phone.isNotBlank() && SimPhoneDetector.isSamePhone(it.phone, phone10) }
                    ?.let { it.barberName.trim() to it.villageArea.trim() }
                    ?: res.workers
                        .firstOrNull { it.phone.isNotBlank() && SimPhoneDetector.isSamePhone(it.phone, phone10) }
                        ?.let { it.name.trim() to it.villageArea.trim() }

                fromCustomer ?: fromBooking ?: fromSalonBooking ?: localBest ?: fromWorkersFallback
            }.getOrNull()

            if (remoteMatch != null && (remoteMatch.first.isNotBlank() || remoteMatch.second.isNotBlank())) {
                prefs.cacheSavedProfile(phone10, remoteMatch.first, remoteMatch.second)
                return RegisteredCustomerProfile(
                    phone10 = phone10,
                    name = remoteMatch.first,
                    address = remoteMatch.second
                )
            }
        }

        return localBest?.let {
            RegisteredCustomerProfile(
                phone10 = phone10,
                name = it.first,
                address = it.second
            )
        }
    }

    suspend fun logoutCustomer() {
        prefs.logoutCustomer()
    }

    suspend fun syncFromHostingerIfConfigured(recordVisit: Boolean = false): Result<String> {
        val session = prefs.sessionFlow.first()
        val api = HostingerApiService.create(session.hostingerUrl)
            ?: return Result.failure(IllegalStateException("Hostinger API URL not configured"))
        val deviceId = prefs.getOrCreateDeviceId()

        return runCatching {
            val res = api.bootstrap(
                phone = session.phone,
                visitorId = deviceId,
                isVisit = if (recordVisit) 1 else 0
            )
            if (!res.ok) throw IllegalStateException(res.error ?: "Sync failed")

            if (res.workers.isNotEmpty()) {
                val incomingWorkers = res.workers.map { w ->
                    WorkerEntity(
                        id = w.id,
                        name = w.name,
                        category = ServiceCategory.entries.firstOrNull { it.name == w.category }
                            ?: ServiceCategory.ELECTRICIAN,
                        specialty = w.specialty,
                        villageArea = w.villageArea,
                        phone = w.phone,
                        experienceYears = w.experienceYears,
                        visitChargeInr = w.visitChargeInr,
                        availability = WorkerAvailability.entries.firstOrNull { it.name == w.availability }
                            ?: WorkerAvailability.AVAILABLE,
                        bio = w.bio.orEmpty(),
                        rating = w.rating,
                        reviewCount = w.reviewCount
                    )
                }.sortedBy { it.id }
                val existingWorkers = dao.getAllWorkersSync().sortedBy { it.id }
                if (incomingWorkers != existingWorkers) {
                    dao.replaceAllWorkers(incomingWorkers)
                }
            }

            if (res.reviews.isNotEmpty()) {
                val existingById = dao.getAllReviewsSync().associateBy { it.id }
                val changedReviews = res.reviews.map { r ->
                    val mapped = ReviewEntity(
                        id = r.id,
                        workerId = r.workerId,
                        customerName = r.customerName,
                        customerPhone = r.customerPhone,
                        rating = r.rating,
                        comment = r.comment,
                        isVisible = r.isVisible == 1,
                        adminReply = r.adminReply
                    )
                    val prev = existingById[mapped.id]
                    if (prev != null) mapped.copy(createdAtMillis = prev.createdAtMillis) else mapped
                }.filter { existingById[it.id] != it }
                if (changedReviews.isNotEmpty()) {
                    dao.insertReviews(changedReviews)
                }
            }

            res.offer?.let { o ->
                val prev = dao.getOfferSync()
                val mapped = OfferEntity(
                    id = 1,
                    title = o.title,
                    subtitle = o.subtitle,
                    promoCode = o.promoCode,
                    discountPercent = o.discountPercent,
                    maxDiscountInr = o.maxDiscountInr,
                    isActive = o.isActive == 1
                )
                if (prev != mapped) {
                    dao.saveOffer(mapped)
                }
            }

            res.salonOffer?.let { so ->
                val prev = dao.getSalonOfferSync()
                val mapped = OfferEntity(
                    id = 2,
                    title = so.title,
                    subtitle = so.subtitle,
                    promoCode = so.promoCode,
                    discountPercent = so.discountPercent,
                    maxDiscountInr = so.maxDiscountInr,
                    isActive = so.isActive == 1
                )
                if (prev != mapped) {
                    dao.saveOffer(mapped)
                }
            }

            if (res.salonWorkers.isNotEmpty()) {
                val incomingSw = res.salonWorkers.map { sw ->
                    SalonWorkerEntity(
                        id = sw.id,
                        workerCode = sw.workerCode,
                        passcode = sw.passcode,
                        shopName = sw.shopName,
                        barberName = sw.barberName,
                        villageArea = sw.villageArea,
                        phone = sw.phone,
                        availability = WorkerAvailability.entries.firstOrNull { it.name == sw.availability }
                            ?: WorkerAvailability.AVAILABLE,
                        openStartMinute = sw.openStartMinute,
                        closeEndMinute = sw.closeEndMinute,
                        slotDurationMinutes = sw.slotDurationMinutes.coerceIn(10, 60),
                        blockedSlotKeys = sw.blockedSlotKeys
                    )
                }.sortedBy { it.id }
                val existingSw = dao.getAllSalonWorkersSync().sortedBy { it.id }
                if (incomingSw != existingSw) {
                    dao.replaceAllSalonWorkers(incomingSw)
                }
            }

            if (res.salonServices.isNotEmpty()) {
                val incomingServices = res.salonServices.map { ss ->
                    SalonServiceItemEntity(
                        id = ss.id,
                        salonWorkerId = ss.salonWorkerId,
                        name = ss.name,
                        priceInr = ss.priceInr,
                        durationMinutes = ss.durationMinutes,
                        isActive = ss.isActive == 1
                    )
                }.sortedBy { it.id }
                val existingServices = dao.getAllSalonServicesSync().sortedBy { it.id }
                if (incomingServices != existingServices) {
                    dao.replaceAllSalonServices(incomingServices)
                }
            }

            if (session.remoteAdminClaimed != res.adminClaimed) {
                prefs.setRemoteAdminClaimed(res.adminClaimed)
            }

            if (res.bookings.isNotEmpty()) {
                val existingBookingsById = dao.getAllBookingsSync().associateBy { it.id }
                val changedBookings = res.bookings.map { dto ->
                    val entity = dto.toEntity()
                    val prev = existingBookingsById[entity.id]
                    if (prev != null) entity.copy(createdAtMillis = prev.createdAtMillis) else entity
                }.filter { existingBookingsById[it.id] != it }
                if (changedBookings.isNotEmpty()) {
                    dao.insertBookings(changedBookings)
                }
            }

            if (res.salonBookings.isNotEmpty()) {
                val existingSbById = dao.getAllSalonBookingsSync().associateBy { it.id }
                val changedSb = res.salonBookings.map { sb ->
                    val status = BookingStatus.entries.firstOrNull { it.name == sb.status }
                        ?: BookingStatus.PENDING
                    val mapped = SalonBookingEntity(
                        id = sb.id,
                        salonWorkerId = sb.salonWorkerId,
                        salonWorkerName = sb.salonWorkerName,
                        salonWorkerPhone = sb.salonWorkerPhone,
                        customerName = sb.customerName,
                        customerPhone = sb.customerPhone,
                        customerAddress = sb.customerAddress,
                        serviceNames = sb.serviceNames,
                        totalPriceInr = sb.totalPriceInr,
                        dateKey = sb.dateKey,
                        slotStartMinute = sb.slotStartMinute,
                        slotLabel = sb.slotLabel,
                        slotEpochMillis = sb.slotEpochMillis,
                        durationMinutes = sb.durationMinutes.coerceIn(5, 240),
                        status = status
                    )
                    if (status == BookingStatus.CANCELLED || status == BookingStatus.COMPLETED) {
                        SalonReminderScheduler.cancelReminder(appContext, sb.id)
                    }
                    val prev = existingSbById[mapped.id]
                    if (prev != null) mapped.copy(createdAtMillis = prev.createdAtMillis) else mapped
                }.filter { existingSbById[it.id] != it }
                if (changedSb.isNotEmpty()) {
                    dao.insertSalonBookings(changedSb)
                }
            }

            if (session.adminBearerToken.isNotBlank() && SimPhoneDetector.isOwnerSim(session.phone)) {
                syncAdminBookingsInternal(api, session.adminBearerToken)
            }

            "Synced ${res.workers.size} workers & ${res.salonWorkers.size} salon workers"
        }
    }

    private fun VisitorStatsDto.toDomain(): AdminVisitorStats = AdminVisitorStats(
        activeUsers = activeUsers.coerceAtLeast(0),
        totalVisitors = totalVisitors.coerceAtLeast(0),
        totalVisits = totalVisits.coerceAtLeast(0),
        todayVisitors = todayVisitors.coerceAtLeast(0),
        registeredCustomers = registeredCustomers.coerceAtLeast(0),
        isLiveFromServer = true
    )

    private suspend fun syncAdminBookingsInternal(api: HostingerApiService, bearerToken: String) {
        if (bearerToken.isBlank()) return
        val deviceId = prefs.getOrCreateDeviceId()
        runCatching {
            val adminRes = api.adminBookings("Bearer $bearerToken", visitorId = deviceId)
            if (adminRes.ok) {
                if (adminRes.bookings.isNotEmpty()) {
                    val existingById = dao.getAllBookingsSync().associateBy { it.id }
                    val changed = adminRes.bookings.map { dto ->
                        val entity = dto.toEntity()
                        val prev = existingById[entity.id]
                        if (prev != null) entity.copy(createdAtMillis = prev.createdAtMillis) else entity
                    }.filter { existingById[it.id] != it }
                    if (changed.isNotEmpty()) {
                        dao.insertBookings(changed)
                    }
                }
                adminRes.stats?.let { _visitorStats.value = it.toDomain() }
            }
        }
    }

    suspend fun refreshAdminVisitorStats(): Result<AdminVisitorStats> {
        val session = prefs.sessionFlow.first()
        if (!SimPhoneDetector.isOwnerSim(session.phone)) {
            return Result.failure(IllegalStateException("Owner SIM required"))
        }
        val api = HostingerApiService.create(session.hostingerUrl)
            ?: return Result.failure(IllegalStateException("Hostinger API URL not configured"))
        if (session.adminBearerToken.isBlank()) {
            return Result.failure(IllegalStateException("Owner session expire ho gaya hai — dubara PIN dalein."))
        }
        val deviceId = prefs.getOrCreateDeviceId()
        val statsRes = runCatching {
            api.adminVisitorStats("Bearer ${session.adminBearerToken}", visitorId = deviceId)
        }
        val err = statsRes.exceptionOrNull()
        if (err is HttpException && err.code() == 401) {
            prefs.saveAdminToken("")
            return Result.failure(IllegalStateException("Owner session expire ho gaya hai — dubara PIN dalein."))
        }
        if (err is HttpException && err.code() == 404) {
            syncAdminBookingsInternal(api, session.adminBearerToken)
            return Result.failure(IllegalStateException("Live counter ke liye Hostinger par updated api.php upload karein."))
        }
        val body = statsRes.getOrNull()
        val dto = body?.stats
        if (body?.ok == true && dto != null) {
            val domain = dto.toDomain()
            _visitorStats.value = domain
            return Result.success(domain)
        }
        return Result.failure(IllegalStateException(body?.error ?: err?.message ?: "Stats load nahi ho sake"))
    }

    suspend fun syncOwnerLiveData() {
        val session = prefs.sessionFlow.first()
        if (!SimPhoneDetector.isOwnerSim(session.phone)) return
        val api = HostingerApiService.create(session.hostingerUrl) ?: return
        val deviceId = prefs.getOrCreateDeviceId()
        runCatching {
            val res = api.bootstrap(session.phone, visitorId = deviceId, isVisit = 0)
            if (res.ok) {
                if (session.remoteAdminClaimed != res.adminClaimed) {
                    prefs.setRemoteAdminClaimed(res.adminClaimed)
                }
                if (res.salonBookings.isNotEmpty()) {
                    val existingSbById = dao.getAllSalonBookingsSync().associateBy { it.id }
                    val changedSb = res.salonBookings.map { sb ->
                        val status = BookingStatus.entries.firstOrNull { it.name == sb.status }
                            ?: BookingStatus.PENDING
                        val mapped = SalonBookingEntity(
                            id = sb.id,
                            salonWorkerId = sb.salonWorkerId,
                            salonWorkerName = sb.salonWorkerName,
                            salonWorkerPhone = sb.salonWorkerPhone,
                            customerName = sb.customerName,
                            customerPhone = sb.customerPhone,
                            customerAddress = sb.customerAddress,
                            serviceNames = sb.serviceNames,
                            totalPriceInr = sb.totalPriceInr,
                            dateKey = sb.dateKey,
                            slotStartMinute = sb.slotStartMinute,
                            slotLabel = sb.slotLabel,
                            slotEpochMillis = sb.slotEpochMillis,
                            durationMinutes = sb.durationMinutes.coerceIn(5, 240),
                            status = status
                        )
                        if (status == BookingStatus.CANCELLED || status == BookingStatus.COMPLETED) {
                            SalonReminderScheduler.cancelReminder(appContext, sb.id)
                        }
                        val prev = existingSbById[mapped.id]
                        if (prev != null) mapped.copy(createdAtMillis = prev.createdAtMillis) else mapped
                    }.filter { existingSbById[it.id] != it }
                    if (changedSb.isNotEmpty()) {
                        dao.insertSalonBookings(changedSb)
                    }
                }
            }
        }
        if (session.adminBearerToken.isNotBlank()) {
            syncAdminBookingsInternal(api, session.adminBearerToken)
        }
    }

    suspend fun syncSalonLiveData() {
        syncFromHostingerIfConfigured()
    }

    suspend fun syncTechnicianLiveData() {
        syncFromHostingerIfConfigured()
    }

    private fun RemoteBookingDto.toEntity(): BookingEntity = BookingEntity(
        id = id,
        customerName = customerName,
        customerPhone = customerPhone,
        customerAddress = customerAddress,
        workerId = workerId,
        workerName = workerName,
        category = ServiceCategory.entries.firstOrNull { it.name == category } ?: ServiceCategory.ELECTRICIAN,
        problemNote = problemNote,
        preferredSlot = preferredSlot,
        appliedOfferCode = appliedOfferCode,
        discountInr = discountInr,
        estimatedVisitInr = estimatedVisitInr,
        status = BookingStatus.entries.firstOrNull { it.name == status } ?: BookingStatus.PENDING
    )

    suspend fun createBooking(
        worker: WorkerEntity,
        problemNote: String,
        preferredSlot: String
    ): Pair<BookingEntity, InAppAlertBanner> {
        val session = prefs.sessionFlow.first()
        val priorBookings = dao.countActiveBookingsForPhone(session.phone)
        val offer = dao.getOfferSync()

        var appliedCode: String? = null
        var discountInr = 0
        if (priorBookings == 0 && offer != null && offer.isActive) {
            appliedCode = offer.promoCode
            val pctDiscount = (worker.visitChargeInr * offer.discountPercent / 100.0).roundToInt()
            discountInr = pctDiscount.coerceAtMost(offer.maxDiscountInr)
        }

        val finalEstimate = (worker.visitChargeInr - discountInr).coerceAtLeast(0)
        val booking = BookingEntity(
            customerName = session.name,
            customerPhone = session.phone,
            customerAddress = session.address,
            workerId = worker.id,
            workerName = worker.name,
            category = worker.category,
            problemNote = problemNote.ifBlank { worker.specialty },
            preferredSlot = preferredSlot,
            appliedOfferCode = appliedCode,
            discountInr = discountInr,
            estimatedVisitInr = finalEstimate,
            status = BookingStatus.PENDING
        )

        val insertedId = dao.insertBooking(booking).toInt()
        var saved = booking.copy(id = insertedId)

        HostingerApiService.create(session.hostingerUrl)?.let { api ->
            val remoteRes = runCatching {
                api.createBooking(
                    mapOf(
                        "customer_name" to session.name,
                        "customer_phone" to session.phone,
                        "customer_address" to session.address,
                        "worker_id" to worker.id,
                        "problem_note" to saved.problemNote,
                        "preferred_slot" to preferredSlot
                    )
                )
            }.getOrNull()
            val remoteId = remoteRes?.bookingId
            if (remoteRes?.ok == true && remoteId != null && remoteId > 0 && remoteId != insertedId) {
                dao.deleteBookingById(insertedId)
                saved = booking.copy(id = remoteId)
                dao.insertBooking(saved)
            }
        }

        val banner = if (SimPhoneDetector.isOwnerSim(session.phone)) {
            val alertTitle = "New Booking Alert - ApnoFix"
            val alertMessage = "${session.name} (${session.phone}) booked ${worker.name} at ${session.address}"
            alertManager.triggerAdminBookingAlert(alertTitle, alertMessage)
            InAppAlertBanner(
                isAdminAlert = true,
                title = alertTitle,
                message = alertMessage
            )
        } else {
            InAppAlertBanner(
                isAdminAlert = false,
                title = "Booking Confirmed - ApnoFix",
                message = "Aapki ${worker.name} ki booking #${saved.id} save ho gayi hai. Owner jald hi technician bhejenge."
            )
        }

        return saved to banner
    }

    suspend fun dispatchTechnician(booking: BookingEntity): Result<Unit> {
        val session = prefs.sessionFlow.first()
        val api = HostingerApiService.create(session.hostingerUrl)
        if (api != null) {
            if (session.adminBearerToken.isBlank()) {
                return Result.failure(
                    IllegalStateException("Owner session expire ho gaya hai — Lock icon par tap karke Owner PIN dubara dalein.")
                )
            }
            val remoteResult = runCatching {
                api.adminDispatchBooking(
                    bearer = "Bearer ${session.adminBearerToken}",
                    body = mapOf("booking_id" to booking.id)
                )
            }
            val err = remoteResult.exceptionOrNull()
            if (err != null) {
                if (err is HttpException && err.code() == 401) {
                    prefs.saveAdminToken("")
                    return Result.failure(
                        IllegalStateException("Owner session expire ho gaya hai — dubara PIN daalkar Dispatch karein.")
                    )
                }
                if (err is HttpException && err.code() == 404) {
                    return Result.failure(
                        IllegalStateException("Booking #${booking.id} server par nahi mili — Sync karke dubara try karein.")
                    )
                }
                return Result.failure(
                    IllegalStateException("Server dispatch fail hua (${err.message ?: "network error"}) — internet check karke dubara try karein.")
                )
            }
            val res = remoteResult.getOrNull()
            if (res == null || !res.ok) {
                return Result.failure(
                    IllegalStateException(res?.error ?: "Server ne dispatch confirm nahi kiya.")
                )
            }
            dao.updateBookingStatus(booking.id, BookingStatus.DISPATCHED)
            syncAdminBookingsInternal(api, session.adminBearerToken)
            return Result.success(Unit)
        }

        dao.updateBookingStatus(booking.id, BookingStatus.DISPATCHED)
        return Result.success(Unit)
    }

    suspend fun updateBookingStatus(bookingId: Int, status: BookingStatus): Result<Unit> {
        val session = prefs.sessionFlow.first()
        val api = HostingerApiService.create(session.hostingerUrl)
        if (api != null) {
            if (session.adminBearerToken.isNotBlank()) {
                val res = runCatching {
                    api.adminUpdateBookingStatus(
                        bearer = "Bearer ${session.adminBearerToken}",
                        body = mapOf("booking_id" to bookingId, "status" to status.name)
                    )
                }
                val err = res.exceptionOrNull()
                if (err is HttpException && err.code() == 401) {
                    prefs.saveAdminToken("")
                    return Result.failure(IllegalStateException("Owner session expire ho gaya hai — dubara PIN dalein."))
                }
                if (err != null || res.getOrNull()?.ok != true) {
                    return Result.failure(IllegalStateException(res.getOrNull()?.error ?: err?.message ?: "Status update failed"))
                }
                dao.updateBookingStatus(bookingId, status)
                syncAdminBookingsInternal(api, session.adminBearerToken)
                return Result.success(Unit)
            } else if (status == BookingStatus.COMPLETED && session.phone.isNotBlank()) {
                val res = runCatching {
                    api.technicianBookingStatus(
                        body = mapOf(
                            "booking_id" to bookingId,
                            "status" to status.name,
                            "worker_phone" to session.phone
                        )
                    )
                }
                val err = res.exceptionOrNull()
                if (err is HttpException && err.code() == 404) {
                    return Result.failure(
                        IllegalStateException("Hostinger par purani api.php file hai (HTTP 404) — kripya nayi api.php Hostinger par upload karein.")
                    )
                }
                if (err is HttpException && err.code() == 403) {
                    return Result.failure(
                        IllegalStateException("Yeh booking is technician mobile number par assigned nahi hai (HTTP 403).")
                    )
                }
                if (err != null || res.getOrNull()?.ok != true) {
                    return Result.failure(IllegalStateException(res.getOrNull()?.error ?: err?.message ?: "Could not mark completed on server"))
                }
            }
        }
        dao.updateBookingStatus(bookingId, status)
        return Result.success(Unit)
    }

    suspend fun saveWorker(worker: WorkerEntity): Result<Unit> {
        val session = prefs.sessionFlow.first()
        val api = HostingerApiService.create(session.hostingerUrl)
        if (api != null) {
            if (session.adminBearerToken.isBlank()) {
                return Result.failure(IllegalStateException("Owner session expire ho gaya hai — dubara PIN dalein."))
            }
            val remoteResult = runCatching {
                api.adminSaveWorker(
                    bearer = "Bearer ${session.adminBearerToken}",
                    body = mapOf(
                        "id" to worker.id,
                        "name" to worker.name,
                        "category" to worker.category.name,
                        "specialty" to worker.specialty,
                        "village_area" to worker.villageArea,
                        "phone" to worker.phone,
                        "experience_years" to worker.experienceYears,
                        "visit_charge_inr" to worker.visitChargeInr,
                        "availability" to worker.availability.name,
                        "bio" to worker.bio
                    )
                )
            }
            val err = remoteResult.exceptionOrNull()
            if (err is HttpException && err.code() == 401) {
                prefs.saveAdminToken("")
                return Result.failure(IllegalStateException("Owner session expire ho gaya hai — dubara PIN dalein."))
            }
            val res = remoteResult.getOrNull()
            if (err != null || res == null || !res.ok) {
                return Result.failure(IllegalStateException(res?.error ?: err?.message ?: "Worker save failed on server"))
            }
            val savedWorker = if ((res.id ?: 0) > 0) worker.copy(id = res.id!!) else worker
            dao.insertWorker(savedWorker)
            syncFromHostingerIfConfigured()
            return Result.success(Unit)
        }
        dao.insertWorker(worker)
        return Result.success(Unit)
    }

    suspend fun toggleWorkerAvailability(workerId: Int, availability: WorkerAvailability) {
        dao.updateWorkerAvailability(workerId, availability)
        val session = prefs.sessionFlow.first()
        HostingerApiService.create(session.hostingerUrl)?.let { api ->
            if (session.adminBearerToken.isNotBlank()) {
                runCatching {
                    api.adminToggleAvailability(
                        bearer = "Bearer ${session.adminBearerToken}",
                        body = mapOf("id" to workerId, "availability" to availability.name)
                    )
                }
            } else if (session.phone.isNotBlank()) {
                runCatching {
                    api.technicianToggleAvailability(
                        body = mapOf(
                            "id" to workerId,
                            "availability" to availability.name,
                            "worker_phone" to session.phone
                        )
                    )
                }
            }
        }
    }

    suspend fun deleteWorker(workerId: Int) {
        dao.deleteWorker(workerId)
        val session = prefs.sessionFlow.first()
        if (session.adminBearerToken.isNotBlank()) {
            HostingerApiService.create(session.hostingerUrl)?.let { api ->
                runCatching {
                    api.adminDeleteWorker(
                        bearer = "Bearer ${session.adminBearerToken}",
                        body = mapOf("id" to workerId)
                    )
                }
            }
        }
    }

    suspend fun submitReview(workerId: Int, rating: Int, comment: String) {
        val session = prefs.sessionFlow.first()
        dao.insertReview(
            ReviewEntity(
                workerId = workerId,
                customerName = session.name.ifBlank { "Customer" },
                customerPhone = session.phone,
                rating = rating.coerceIn(1, 5),
                comment = comment.trim(),
                isVisible = true
            )
        )
        recalculateWorkerStats(workerId)

        HostingerApiService.create(session.hostingerUrl)?.let { api ->
            runCatching {
                api.submitReview(
                    mapOf(
                        "worker_id" to workerId,
                        "customer_name" to session.name,
                        "customer_phone" to session.phone,
                        "rating" to rating,
                        "comment" to comment.trim()
                    )
                )
            }
        }
    }

    suspend fun moderateReview(review: ReviewEntity, isVisible: Boolean, adminReply: String?) {
        dao.moderateReview(review.id, isVisible, adminReply?.takeIf { it.isNotBlank() })
        recalculateWorkerStats(review.workerId)
        val session = prefs.sessionFlow.first()
        if (session.adminBearerToken.isNotBlank()) {
            HostingerApiService.create(session.hostingerUrl)?.let { api ->
                runCatching {
                    api.adminModerateReview(
                        bearer = "Bearer ${session.adminBearerToken}",
                        body = mapOf(
                            "review_id" to review.id,
                            "is_visible" to isVisible,
                            "admin_reply" to (adminReply ?: "")
                        )
                    )
                }
            }
        }
    }

    suspend fun deleteReview(review: ReviewEntity) {
        dao.deleteReview(review.id)
        recalculateWorkerStats(review.workerId)
        val session = prefs.sessionFlow.first()
        if (session.adminBearerToken.isNotBlank()) {
            HostingerApiService.create(session.hostingerUrl)?.let { api ->
                runCatching {
                    api.adminModerateReview(
                        bearer = "Bearer ${session.adminBearerToken}",
                        body = mapOf("review_id" to review.id, "delete" to true)
                    )
                }
            }
        }
    }

    private suspend fun recalculateWorkerStats(workerId: Int) {
        val avg = dao.getAverageRatingForWorker(workerId)
        val cnt = dao.getVisibleReviewCountForWorker(workerId)
        dao.updateWorkerRatingStats(workerId, (avg * 10.0).roundToInt() / 10.0, cnt)
    }

    suspend fun saveOffer(offer: OfferEntity) {
        dao.saveOffer(offer)
        val session = prefs.sessionFlow.first()
        if (session.adminBearerToken.isNotBlank()) {
            HostingerApiService.create(session.hostingerUrl)?.let { api ->
                runCatching {
                    api.adminSaveOffer(
                        bearer = "Bearer ${session.adminBearerToken}",
                        body = mapOf(
                            "id" to offer.id,
                            "title" to offer.title,
                            "subtitle" to offer.subtitle,
                            "promo_code" to offer.promoCode,
                            "discount_percent" to offer.discountPercent,
                            "max_discount_inr" to offer.maxDiscountInr,
                            "is_active" to offer.isActive
                        )
                    )
                }
            }
        }
    }

    suspend fun claimOrVerifyAdminPin(pin: String, verifiedOwnerPhone: String): Result<Unit> {
        if (!SimPhoneDetector.isOwnerSim(verifiedOwnerPhone)) {
            return Result.failure(
                IllegalStateException("Mobile number not registered")
            )
        }

        val session = prefs.sessionFlow.first()
        val normalizedOwnerPhone = SimPhoneDetector.normalizeIndianPhone(verifiedOwnerPhone)
        val api = HostingerApiService.create(session.hostingerUrl)

        if (api != null) {
            val remoteResult = runCatching {
                api.adminClaimOrLogin(
                    mapOf(
                        "pin" to pin,
                        "owner_phone" to normalizedOwnerPhone
                    )
                )
            }
            val remoteException = remoteResult.exceptionOrNull()
            if (remoteException is HttpException && remoteException.code() in listOf(400, 401, 403)) {
                return Result.failure(IllegalArgumentException("Incorrect Owner PIN"))
            }
            val res = remoteResult.getOrNull()
            if (res != null) {
                if (!res.ok) {
                    return Result.failure(
                        IllegalStateException(res.error ?: "Incorrect Owner PIN")
                    )
                }
                prefs.saveAdminPinHash(pin)
                if (!res.token.isNullOrBlank()) {
                    prefs.saveAdminToken(res.token)
                    syncAdminBookingsInternal(api, res.token)
                }
                if (session.fcmToken.isNotBlank()) {
                    runCatching {
                        api.registerFcmToken(
                            mapOf(
                                "role" to "ADMIN",
                                "phone" to normalizedOwnerPhone,
                                "fcm_token" to session.fcmToken
                            )
                        )
                    }
                }
                return Result.success(Unit)
            }
        }

        // Offline fallback when server is unreachable
        if (!session.isAdminPinClaimed) {
            prefs.saveAdminPinHash(pin)
        } else if (session.adminPinHash.isBlank() || !prefs.verifyPin(pin, session.adminPinHash)) {
            return Result.failure(IllegalArgumentException("Incorrect Owner PIN"))
        }
        return Result.success(Unit)
    }

    suspend fun saveAndRegisterFcmToken(token: String) {
        prefs.saveFcmToken(token)
        val session = prefs.sessionFlow.first()
        val isTechnician = dao.observeAllWorkers().first().any {
            SimPhoneDetector.isSamePhone(it.phone, session.phone)
        }
        val isSalonWorker = dao.getAllSalonWorkersSync().any {
            it.phone.isNotBlank() && SimPhoneDetector.isSamePhone(it.phone, session.phone)
        }
        val fcmRole = when {
            SimPhoneDetector.isOwnerSim(session.phone) -> "ADMIN"
            isSalonWorker -> "SALON_WORKER"
            isTechnician -> "TECHNICIAN"
            else -> "CUSTOMER"
        }
        HostingerApiService.create(session.hostingerUrl)?.let { api ->
            if (session.phone.isNotBlank()) {
                runCatching {
                    api.registerFcmToken(
                        mapOf(
                            "role" to fcmRole,
                            "phone" to session.phone,
                            "fcm_token" to token
                        )
                    )
                }
            }
        }
    }

    suspend fun saveAndTestHostingerUrl(url: String): Result<String> {
        val normalized = HostingerApiService.normalizeHttpsBaseUrl(url)
            ?: return Result.failure(IllegalArgumentException("Enter a valid public HTTPS URL (e.g. https://yourdomain.com/apnofix-api/)"))

        prefs.saveHostingerUrl(normalized)
        val api = HostingerApiService.create(normalized)
            ?: return Result.failure(IllegalArgumentException("Invalid API URL"))

        return runCatching {
            val health = api.health()
            if (!health.ok) throw IllegalStateException(health.error ?: "API returned error")
            syncFromHostingerIfConfigured().getOrNull() ?: "Connected to Hostinger API!"
        }
    }

    suspend fun pollRemoteAlerts(isAdminMode: Boolean): InAppAlertBanner? {
        val session = prefs.sessionFlow.first()
        val api = HostingerApiService.create(session.hostingerUrl) ?: return null
        if (isAdminMode && session.adminBearerToken.isBlank()) return null
        val deviceId = prefs.getOrCreateDeviceId()
        if (!isAdminMode && session.phone.isBlank()) {
            runCatching {
                api.pollAlerts(
                    role = "CUSTOMER",
                    phone = "",
                    bearer = null,
                    visitorId = deviceId
                )
            }
            return null
        }

        val isTechnician = !isAdminMode && dao.observeAllWorkers().first().any {
            SimPhoneDetector.isSamePhone(it.phone, session.phone)
        }
        val isSalonWorker = !isAdminMode && dao.getAllSalonWorkersSync().any {
            it.phone.isNotBlank() && SimPhoneDetector.isSamePhone(it.phone, session.phone)
        }

        return runCatching {
            val res = api.pollAlerts(
                role = when {
                    isAdminMode -> "ADMIN"
                    isSalonWorker -> "SALON_WORKER"
                    isTechnician -> "TECHNICIAN"
                    else -> "CUSTOMER"
                },
                phone = session.phone,
                bearer = if (isAdminMode) "Bearer ${session.adminBearerToken}" else null,
                visitorId = deviceId
            )
            val firstAlert = res.alerts.firstOrNull() ?: return null
            when {
                isAdminMode || firstAlert.targetRole.equals("ADMIN", ignoreCase = true) -> {
                    alertManager.triggerAdminBookingAlert(firstAlert.title, firstAlert.message)
                    InAppAlertBanner(isAdminAlert = true, title = firstAlert.title, message = firstAlert.message)
                }
                firstAlert.targetRole.equals("TECHNICIAN", ignoreCase = true) -> {
                    alertManager.triggerTechnicianJobAlert(firstAlert.title, firstAlert.message)
                    syncFromHostingerIfConfigured()
                    ensureTechnicianDispatchInLocalDb(
                        bookingId = firstAlert.bookingId,
                        message = firstAlert.message,
                        sessionPhone = session.phone
                    )
                    InAppAlertBanner(
                        isAdminAlert = false,
                        isTechnicianAlert = true,
                        title = firstAlert.title,
                        message = firstAlert.message
                    )
                }
                firstAlert.targetRole.equals("SALON_WORKER", ignoreCase = true) -> {
                    alertManager.triggerSalonWorkerAlert(firstAlert.title, firstAlert.message)
                    syncFromHostingerIfConfigured()
                    null
                }
                firstAlert.targetRole.equals("SALON_REMINDER", ignoreCase = true) -> {
                    alertManager.triggerSalonCustomerReminderAlert(firstAlert.title, firstAlert.message)
                    InAppAlertBanner(
                        isAdminAlert = false,
                        isSalonAlert = true,
                        title = firstAlert.title,
                        message = firstAlert.message
                    )
                }
                else -> {
                    alertManager.triggerCustomerVisitAlert(firstAlert.title, firstAlert.message)
                    syncFromHostingerIfConfigured()
                    InAppAlertBanner(isAdminAlert = false, title = firstAlert.title, message = firstAlert.message)
                }
            }
        }.getOrNull()
    }

    suspend fun ensureTechnicianDispatchInLocalDb(
        bookingId: Int?,
        message: String,
        sessionPhone: String
    ) {
        if (sessionPhone.isBlank()) return
        val matchedWorker = dao.observeAllWorkers().first().firstOrNull {
            it.phone.isNotBlank() && SimPhoneDetector.isSamePhone(it.phone, sessionPhone)
        } ?: return

        val parsed = parseTechnicianDispatchAlertMessage(bookingId, message, matchedWorker) ?: return
        val existing = dao.getBookingById(parsed.id)
        if (existing == null) {
            dao.insertBooking(parsed)
        } else if (existing.status == BookingStatus.PENDING) {
            dao.updateBookingStatus(existing.id, BookingStatus.DISPATCHED)
        }
    }

    // ==================== HAIR SALON OPERATIONS ====================

    suspend fun createSalonBooking(
        worker: SalonWorkerEntity,
        selectedServices: List<SalonServiceItemEntity>,
        dateKey: String,
        slotStartMinute: Int,
        slotLabel: String,
        slotEpochMillis: Long
    ): Result<Pair<SalonBookingEntity, InAppAlertBanner>> {
        if (selectedServices.isEmpty()) {
            return Result.failure(IllegalArgumentException("Kam se kam 1 service (Cutting/Shaving/Facial) chunein."))
        }
        val totalDurationMinutes = selectedServices.sumOf { it.durationMinutes.coerceAtLeast(5) }.coerceIn(5, 240)
        val newEndMinute = slotStartMinute + totalDurationMinutes
        val sameDayBookings = dao.getActiveSalonBookingsForDate(worker.id, dateKey)
        val conflict = sameDayBookings.firstOrNull { existing ->
            val existingDur = existing.durationMinutes.coerceIn(5, 240)
            val existingEnd = existing.slotStartMinute + existingDur
            existing.slotStartMinute < newEndMinute && existingEnd > slotStartMinute
        }
        if (conflict != null) {
            return Result.failure(
                IllegalStateException("Yeh time (${slotLabel}) pehle se booked slot (${conflict.slotLabel}) se takra raha hai. Kripya agla free slot chunein.")
            )
        }

        val session = prefs.sessionFlow.first()
        val serviceNames = selectedServices.joinToString(", ") { it.name }
        val rawTotal = selectedServices.sumOf { it.priceInr }
        val priorSalonCount = dao.observeAllSalonBookings().first().count {
            SimPhoneDetector.isSamePhone(it.customerPhone, session.phone) && it.status != BookingStatus.CANCELLED
        }
        val salonOffer = dao.getSalonOfferSync()
        val discountInr = if (priorSalonCount == 0 && salonOffer != null && salonOffer.isActive) {
            (rawTotal * salonOffer.discountPercent / 100.0).roundToInt().coerceAtMost(salonOffer.maxDiscountInr)
        } else 0
        val totalPriceInr = (rawTotal - discountInr).coerceAtLeast(0)

        val draft = SalonBookingEntity(
            salonWorkerId = worker.id,
            salonWorkerName = "${worker.shopName} (${worker.barberName})",
            salonWorkerPhone = worker.phone,
            customerName = session.name.ifBlank { "Customer" },
            customerPhone = session.phone,
            customerAddress = session.address,
            serviceNames = if (discountInr > 0 && salonOffer != null) {
                "$serviceNames (${salonOffer.promoCode} -Rs.$discountInr)"
            } else serviceNames,
            totalPriceInr = totalPriceInr,
            dateKey = dateKey,
            slotStartMinute = slotStartMinute,
            slotLabel = slotLabel,
            slotEpochMillis = slotEpochMillis,
            durationMinutes = totalDurationMinutes,
            status = BookingStatus.PENDING
        )
        val newId = dao.insertSalonBooking(draft).toInt()
        var saved = draft.copy(id = newId)

        // Alert ONLY goes to Salon Worker (NEVER to Owner!)
        HostingerApiService.create(session.hostingerUrl)?.let { api ->
            val remoteResult = runCatching {
                api.createSalonBooking(
                    mapOf(
                        "salon_worker_id" to worker.id,
                        "salon_worker_name" to saved.salonWorkerName,
                        "salon_worker_phone" to worker.phone,
                        "customer_name" to saved.customerName,
                        "customer_phone" to saved.customerPhone,
                        "customer_address" to saved.customerAddress,
                        "service_names" to serviceNames,
                        "total_price_inr" to totalPriceInr,
                        "date_key" to dateKey,
                        "slot_start_minute" to slotStartMinute,
                        "slot_label" to slotLabel,
                        "slot_epoch_millis" to slotEpochMillis,
                        "duration_minutes" to totalDurationMinutes
                    )
                )
            }
            val remoteErr = remoteResult.exceptionOrNull()
            if (remoteErr is HttpException && remoteErr.code() == 409) {
                dao.deleteSalonBookingById(newId)
                syncFromHostingerIfConfigured()
                return Result.failure(
                    IllegalStateException("Yeh slot abhi book ho chuka hai ya dusri booking se takra raha hai. Kripya agla free slot chunein.")
                )
            }
            val remoteRes = remoteResult.getOrNull()
            val remoteId = remoteRes?.bookingId
            if (remoteRes?.ok == true && remoteId != null && remoteId > 0 && remoteId != newId) {
                dao.deleteSalonBookingById(newId)
                saved = draft.copy(id = remoteId)
                dao.insertSalonBooking(saved)
            } else if (remoteRes != null && !remoteRes.ok) {
                dao.deleteSalonBookingById(newId)
                syncFromHostingerIfConfigured()
                return Result.failure(
                    IllegalStateException(remoteRes.error ?: "Unable to book salon slot")
                )
            }
        }

        // Schedule exact 5-minute before slot ring & notification on Customer phone
        SalonReminderScheduler.scheduleFiveMinuteBeforeSlot(appContext, saved)

        val isWorkerDevice = session.activeSalonWorkerId == worker.id ||
            SimPhoneDetector.isSamePhone(session.phone, worker.phone)

        val banner = if (isWorkerDevice) {
            val workerTitle = "Salon Slot SMS"
            val workerMsg = "$slotLabel (${totalDurationMinutes}m, $dateKey) • ${saved.customerName} (${saved.customerPhone}) • $serviceNames • Rs.$totalPriceInr"
            alertManager.triggerSalonWorkerAlert(workerTitle, workerMsg)
            InAppAlertBanner(isAdminAlert = false, isSalonAlert = true, title = workerTitle, message = workerMsg)
        } else {
            InAppAlertBanner(
                isAdminAlert = false,
                isSalonAlert = true,
                title = "Salon Slot Confirmed: $slotLabel",
                message = "Worker ${worker.barberName} notified (${totalDurationMinutes} min)! Aapke slot se 5 min pehle phone par ring alert aayega."
            )
        }

        return Result.success(saved to banner)
    }

    suspend fun loginSalonWorker(
        passcode: String,
        verifiedWorkerPhone: String
    ): Result<SalonWorkerEntity> {
        val cleanVerifiedPhone = SimPhoneDetector.normalizeIndianPhone(verifiedWorkerPhone)
        if (SimPhoneDetector.last10Digits(cleanVerifiedPhone).length != 10) {
            return Result.failure(IllegalStateException("Mobile number not registered"))
        }
        val allWorkers = dao.getAllSalonWorkersSync()
        val phoneMatches = allWorkers.filter {
            it.phone.isNotBlank() && SimPhoneDetector.isSamePhone(it.phone, cleanVerifiedPhone)
        }
        if (phoneMatches.isEmpty()) {
            return Result.failure(IllegalStateException("Mobile number not registered"))
        }
        val worker = phoneMatches.firstOrNull { it.passcode == passcode.trim() }
            ?: return Result.failure(IllegalArgumentException("Galat Worker PIN. Sahi PIN dalein."))

        prefs.saveActiveSalonWorkerId(worker.id, cleanVerifiedPhone)
        val session = prefs.sessionFlow.first()
        if (session.fcmToken.isNotBlank() && worker.phone.isNotBlank()) {
            HostingerApiService.create(session.hostingerUrl)?.let { api ->
                runCatching {
                    api.registerFcmToken(
                        mapOf(
                            "role" to "SALON_WORKER",
                            "phone" to worker.phone,
                            "fcm_token" to session.fcmToken
                        )
                    )
                }
            }
        }
        return Result.success(worker)
    }

    suspend fun logoutSalonWorker() {
        prefs.saveActiveSalonWorkerId(-1, "")
    }

    suspend fun updateSalonWorkerSelfControl(worker: SalonWorkerEntity) {
        dao.insertSalonWorker(worker)
        val session = prefs.sessionFlow.first()
        val verifiedPhone = session.activeSalonWorkerPhone.ifBlank { session.phone }
        HostingerApiService.create(session.hostingerUrl)?.let { api ->
            runCatching {
                api.salonWorkerUpdate(
                    mapOf(
                        "id" to worker.id,
                        "worker_code" to worker.workerCode,
                        "passcode" to worker.passcode,
                        "worker_phone" to verifiedPhone,
                        "availability" to worker.availability.name,
                        "open_start_minute" to worker.openStartMinute,
                        "close_end_minute" to worker.closeEndMinute,
                        "slot_duration_minutes" to worker.slotDurationMinutes,
                        "blocked_slot_keys" to worker.blockedSlotKeys
                    )
                )
            }
        }
    }

    suspend fun saveSalonServiceItem(item: SalonServiceItemEntity, worker: SalonWorkerEntity) {
        dao.insertSalonService(item)
        val session = prefs.sessionFlow.first()
        val verifiedPhone = session.activeSalonWorkerPhone.ifBlank { session.phone }
        HostingerApiService.create(session.hostingerUrl)?.let { api ->
            val remoteOk = runCatching {
                api.salonWorkerUpdate(
                    mapOf(
                        "id" to worker.id,
                        "worker_code" to worker.workerCode,
                        "passcode" to worker.passcode,
                        "worker_phone" to verifiedPhone,
                        "service_id" to item.id,
                        "service_name" to item.name,
                        "service_price_inr" to item.priceInr,
                        "service_duration_minutes" to item.durationMinutes,
                        "service_is_active" to item.isActive
                    )
                )
            }.getOrNull()?.ok == true
            if (remoteOk) {
                syncFromHostingerIfConfigured()
            }
        }
    }

    suspend fun deleteSalonServiceItem(itemId: Int, worker: SalonWorkerEntity) {
        dao.deleteSalonService(itemId)
        val session = prefs.sessionFlow.first()
        val verifiedPhone = session.activeSalonWorkerPhone.ifBlank { session.phone }
        HostingerApiService.create(session.hostingerUrl)?.let { api ->
            runCatching {
                api.salonWorkerUpdate(
                    mapOf(
                        "id" to worker.id,
                        "worker_code" to worker.workerCode,
                        "passcode" to worker.passcode,
                        "worker_phone" to verifiedPhone,
                        "delete_service_id" to itemId
                    )
                )
            }
        }
    }

    suspend fun updateSalonBookingStatus(bookingId: Int, status: BookingStatus, worker: SalonWorkerEntity? = null) {
        dao.updateSalonBookingStatus(bookingId, status)
        if (status == BookingStatus.CANCELLED || status == BookingStatus.COMPLETED) {
            SalonReminderScheduler.cancelReminder(appContext, bookingId)
        }
        val session = prefs.sessionFlow.first()
        val verifiedPhone = session.activeSalonWorkerPhone.ifBlank { session.phone }
        HostingerApiService.create(session.hostingerUrl)?.let { api ->
            val remoteOk = runCatching {
                api.salonWorkerBookingStatus(
                    mapOf(
                        "booking_id" to bookingId,
                        "status" to status.name,
                        "worker_code" to (worker?.workerCode ?: ""),
                        "passcode" to (worker?.passcode ?: ""),
                        "worker_phone" to verifiedPhone
                    )
                )
            }.getOrNull()?.ok == true
            if (remoteOk) {
                syncFromHostingerIfConfigured()
            }
        }
    }

    suspend fun saveSalonOfferByWorker(offer: OfferEntity, worker: SalonWorkerEntity) {
        val salonOffer = offer.copy(id = 2)
        dao.saveOffer(salonOffer)
        val session = prefs.sessionFlow.first()
        val verifiedPhone = session.activeSalonWorkerPhone.ifBlank { session.phone }
        HostingerApiService.create(session.hostingerUrl)?.let { api ->
            runCatching {
                api.salonWorkerUpdate(
                    mapOf(
                        "id" to worker.id,
                        "worker_code" to worker.workerCode,
                        "passcode" to worker.passcode,
                        "worker_phone" to verifiedPhone,
                        "salon_offer_title" to salonOffer.title,
                        "salon_offer_subtitle" to salonOffer.subtitle,
                        "salon_offer_promo_code" to salonOffer.promoCode,
                        "salon_offer_discount_percent" to salonOffer.discountPercent,
                        "salon_offer_max_discount_inr" to salonOffer.maxDiscountInr,
                        "salon_offer_is_active" to salonOffer.isActive
                    )
                )
            }
        }
    }

    // Owner-only: Add / Edit / Delete Salon Workers
    suspend fun adminSaveSalonWorker(worker: SalonWorkerEntity) {
        val isNew = worker.id == 0
        val savedId = dao.insertSalonWorker(worker).toInt()
        if (isNew) {
            dao.insertSalonServices(
                listOf(
                    SalonServiceItemEntity(salonWorkerId = savedId, name = "Hair Cutting", priceInr = 60, durationMinutes = 20),
                    SalonServiceItemEntity(salonWorkerId = savedId, name = "Shaving / Beard Trim", priceInr = 40, durationMinutes = 15),
                    SalonServiceItemEntity(salonWorkerId = savedId, name = "Facial / Cleanup", priceInr = 180, durationMinutes = 45)
                )
            )
        }
        val session = prefs.sessionFlow.first()
        if (session.adminBearerToken.isNotBlank()) {
            HostingerApiService.create(session.hostingerUrl)?.let { api ->
                val remoteOk = runCatching {
                    api.adminSaveSalonWorker(
                        bearer = "Bearer ${session.adminBearerToken}",
                        body = mapOf(
                            "id" to if (isNew) 0 else worker.id,
                            "worker_code" to worker.workerCode,
                            "passcode" to worker.passcode,
                            "shop_name" to worker.shopName,
                            "barber_name" to worker.barberName,
                            "village_area" to worker.villageArea,
                            "phone" to worker.phone,
                            "availability" to worker.availability.name,
                            "open_start_minute" to worker.openStartMinute,
                            "close_end_minute" to worker.closeEndMinute,
                            "slot_duration_minutes" to worker.slotDurationMinutes
                        )
                    )
                }.getOrNull()?.ok == true
                if (remoteOk) {
                    syncFromHostingerIfConfigured()
                }
            }
        }
    }

    suspend fun adminDeleteSalonWorker(workerId: Int) {
        dao.deleteSalonWorker(workerId)
        val session = prefs.sessionFlow.first()
        if (session.adminBearerToken.isNotBlank()) {
            HostingerApiService.create(session.hostingerUrl)?.let { api ->
                runCatching {
                    api.adminDeleteSalonWorker(
                        bearer = "Bearer ${session.adminBearerToken}",
                        body = mapOf("id" to workerId)
                    )
                }
            }
        }
    }

    companion object {
        private val TECH_DISPATCH_REGEX = Regex(
            """^Job\s*#(\d+):\s*Visit\s+(.+?)\s*\(([^)]+)\)\s+at\s+(.+)\s+-\s+(.*)$""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )

        fun parseTechnicianDispatchAlertMessage(
            bookingId: Int?,
            message: String,
            worker: WorkerEntity
        ): BookingEntity? {
            val trimmed = message.trim()
            val match = TECH_DISPATCH_REGEX.find(trimmed)
            if (match != null) {
                val parsedId = bookingId?.takeIf { it > 0 } ?: match.groupValues[1].toIntOrNull() ?: return null
                return BookingEntity(
                    id = parsedId,
                    customerName = match.groupValues[2].trim().ifBlank { "Customer" },
                    customerPhone = match.groupValues[3].trim(),
                    customerAddress = match.groupValues[4].trim().ifBlank { trimmed },
                    workerId = worker.id,
                    workerName = worker.name,
                    category = worker.category,
                    problemNote = match.groupValues[5].trim().ifBlank { worker.specialty },
                    preferredSlot = "Today - Immediate",
                    estimatedVisitInr = worker.visitChargeInr,
                    status = BookingStatus.DISPATCHED
                )
            }
            val fallbackId = bookingId?.takeIf { it > 0 } ?: return null
            return BookingEntity(
                id = fallbackId,
                customerName = "Customer",
                customerPhone = "",
                customerAddress = trimmed.ifBlank { "Owner dispatched visit #$fallbackId" },
                workerId = worker.id,
                workerName = worker.name,
                category = worker.category,
                problemNote = worker.specialty,
                preferredSlot = "Today - Immediate",
                estimatedVisitInr = worker.visitChargeInr,
                status = BookingStatus.DISPATCHED
            )
        }
    }
}
