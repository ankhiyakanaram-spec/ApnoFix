package com.example.data.repository

import com.example.alerts.ApnoFixAlertManager
import com.example.alerts.InAppAlertBanner
import com.example.data.local.ApnoFixDao
import com.example.data.local.BookingEntity
import com.example.data.local.BookingStatus
import com.example.data.local.OfferEntity
import com.example.data.local.ReviewEntity
import com.example.data.local.ServiceCategory
import com.example.data.local.SessionPreferences
import com.example.data.local.UserSession
import com.example.data.local.WorkerAvailability
import com.example.data.local.WorkerEntity
import com.example.data.remote.HostingerApiService
import com.example.sim.SimPhoneDetector
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

class ApnoFixRepository(
    private val dao: ApnoFixDao,
    private val prefs: SessionPreferences,
    private val alertManager: ApnoFixAlertManager
) {
    val sessionFlow: Flow<UserSession> = prefs.sessionFlow
    val workersFlow: Flow<List<WorkerEntity>> = dao.observeAllWorkers()
    val reviewsFlow: Flow<List<ReviewEntity>> = dao.observeAllReviews()
    val offerFlow: Flow<OfferEntity?> = dao.observeOffer()
    val allBookingsFlow: Flow<List<BookingEntity>> = dao.observeAllBookings()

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
        HostingerApiService.create(session.hostingerUrl)?.let { api ->
            runCatching {
                api.loginCustomer(
                    mapOf(
                        "phone" to phone,
                        "name" to name,
                        "address" to address,
                        "sim_verified" to if (simVerified) 1 else 0
                    )
                )
                if (session.fcmToken.isNotBlank()) {
                    api.registerFcmToken(
                        mapOf(
                            "role" to if (isTechnician) "TECHNICIAN" else "CUSTOMER",
                            "phone" to phone,
                            "fcm_token" to session.fcmToken
                        )
                    )
                }
            }
        }
    }

    suspend fun logoutCustomer() {
        prefs.logoutCustomer()
    }

    suspend fun syncFromHostingerIfConfigured(): Result<String> {
        val session = prefs.sessionFlow.first()
        val api = HostingerApiService.create(session.hostingerUrl)
            ?: return Result.failure(IllegalStateException("Hostinger API URL not configured"))

        return runCatching {
            val res = api.bootstrap(session.phone)
            if (!res.ok) throw IllegalStateException(res.error ?: "Sync failed")

            if (res.workers.isNotEmpty()) {
                dao.insertWorkers(
                    res.workers.map { w ->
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
                    }
                )
            }

            if (res.reviews.isNotEmpty()) {
                dao.insertReviews(
                    res.reviews.map { r ->
                        ReviewEntity(
                            id = r.id,
                            workerId = r.workerId,
                            customerName = r.customerName,
                            customerPhone = r.customerPhone,
                            rating = r.rating,
                            comment = r.comment,
                            isVisible = r.isVisible == 1,
                            adminReply = r.adminReply
                        )
                    }
                )
            }

            res.offer?.let { o ->
                dao.saveOffer(
                    OfferEntity(
                        id = 1,
                        title = o.title,
                        subtitle = o.subtitle,
                        promoCode = o.promoCode,
                        discountPercent = o.discountPercent,
                        maxDiscountInr = o.maxDiscountInr,
                        isActive = o.isActive == 1
                    )
                )
            }

            "Synced ${res.workers.size} workers from Hostinger"
        }
    }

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
        val saved = booking.copy(id = insertedId)

        HostingerApiService.create(session.hostingerUrl)?.let { api ->
            runCatching {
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
            }
        }

        val alertTitle = "New Booking Alert - ApnoFix"
        val alertMessage = "${session.name} (${session.phone}) booked ${worker.name} at ${session.address}"
        alertManager.triggerAdminBookingAlert(alertTitle, alertMessage)

        return saved to InAppAlertBanner(
            isAdminAlert = true,
            title = alertTitle,
            message = alertMessage
        )
    }

    suspend fun dispatchTechnician(booking: BookingEntity): InAppAlertBanner {
        dao.updateBookingStatus(booking.id, BookingStatus.DISPATCHED)
        val worker = dao.getWorkerById(booking.workerId)
        val session = prefs.sessionFlow.first()
        if (session.adminBearerToken.isNotBlank()) {
            HostingerApiService.create(session.hostingerUrl)?.let { api ->
                runCatching {
                    api.adminDispatchBooking(
                        bearer = "Bearer ${session.adminBearerToken}",
                        body = mapOf("booking_id" to booking.id)
                    )
                }
            }
        }

        val techName = worker?.name ?: booking.workerName
        val techPhone = worker?.phone?.takeIf { it.isNotBlank() } ?: "Registered Tech"
        val isCurrentDeviceTech = SimPhoneDetector.isSamePhone(session.phone, worker?.phone)

        return if (isCurrentDeviceTech) {
            val techTitle = "New Job Dispatched - ApnoFix"
            val techMsg = "Job #${booking.id}: Visit ${booking.customerName} (${booking.customerPhone}) at ${booking.customerAddress} - ${booking.problemNote}"
            alertManager.triggerTechnicianJobAlert(techTitle, techMsg)
            InAppAlertBanner(
                isAdminAlert = false,
                isTechnicianAlert = true,
                title = techTitle,
                message = techMsg
            )
        } else {
            val alertTitle = "Dispatched: Customer & Technician Alerted"
            val alertMessage = "Visit alert sent to ${booking.customerName} & job alert sent to $techName ($techPhone) for ${booking.customerAddress}."
            alertManager.triggerCustomerVisitAlert(
                "Technician Visit Alert - ApnoFix",
                "Technician $techName is on the way to ${booking.customerAddress}!"
            )
            InAppAlertBanner(
                isAdminAlert = false,
                isTechnicianAlert = false,
                title = alertTitle,
                message = alertMessage
            )
        }
    }

    suspend fun updateBookingStatus(bookingId: Int, status: BookingStatus) {
        dao.updateBookingStatus(bookingId, status)
        val session = prefs.sessionFlow.first()
        if (session.adminBearerToken.isNotBlank()) {
            HostingerApiService.create(session.hostingerUrl)?.let { api ->
                runCatching {
                    api.adminUpdateBookingStatus(
                        bearer = "Bearer ${session.adminBearerToken}",
                        body = mapOf("booking_id" to bookingId, "status" to status.name)
                    )
                }
            }
        }
    }

    suspend fun saveWorker(worker: WorkerEntity) {
        dao.insertWorker(worker)
        val session = prefs.sessionFlow.first()
        if (session.adminBearerToken.isNotBlank()) {
            HostingerApiService.create(session.hostingerUrl)?.let { api ->
                runCatching {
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
            }
        }
    }

    suspend fun toggleWorkerAvailability(workerId: Int, availability: WorkerAvailability) {
        dao.updateWorkerAvailability(workerId, availability)
        val session = prefs.sessionFlow.first()
        if (session.adminBearerToken.isNotBlank()) {
            HostingerApiService.create(session.hostingerUrl)?.let { api ->
                runCatching {
                    api.adminToggleAvailability(
                        bearer = "Bearer ${session.adminBearerToken}",
                        body = mapOf("id" to workerId, "availability" to availability.name)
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
                IllegalStateException(
                    "Owner SIM ${SimPhoneDetector.OWNER_REQUIRED_SIM_LAST10} must be present in this mobile to login."
                )
            )
        }

        val session = prefs.sessionFlow.first()
        if (!session.isAdminPinClaimed) {
            prefs.saveAdminPinHash(pin)
        } else if (!prefs.verifyPin(pin, session.adminPinHash)) {
            return Result.failure(IllegalArgumentException("Incorrect Owner PIN"))
        }

        val normalizedOwnerPhone = SimPhoneDetector.normalizeIndianPhone(verifiedOwnerPhone)
        HostingerApiService.create(session.hostingerUrl)?.let { api ->
            val remoteResult = runCatching {
                api.adminClaimOrLogin(
                    mapOf(
                        "pin" to pin,
                        "owner_phone" to normalizedOwnerPhone
                    )
                )
            }
            remoteResult.onSuccess { res ->
                if (!res.ok) {
                    return Result.failure(
                        IllegalStateException(res.error ?: "Owner authentication failed on server")
                    )
                }
                if (!res.token.isNullOrBlank()) {
                    prefs.saveAdminToken(res.token)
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
            }
        }
        return Result.success(Unit)
    }

    suspend fun saveAndRegisterFcmToken(token: String) {
        prefs.saveFcmToken(token)
        val session = prefs.sessionFlow.first()
        val isTechnician = dao.observeAllWorkers().first().any {
            SimPhoneDetector.isSamePhone(it.phone, session.phone)
        }
        HostingerApiService.create(session.hostingerUrl)?.let { api ->
            if (session.phone.isNotBlank()) {
                runCatching {
                    api.registerFcmToken(
                        mapOf(
                            "role" to if (isTechnician) "TECHNICIAN" else "CUSTOMER",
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
        if (!isAdminMode && session.phone.isBlank()) return null

        val isTechnician = !isAdminMode && dao.observeAllWorkers().first().any {
            SimPhoneDetector.isSamePhone(it.phone, session.phone)
        }

        return runCatching {
            val res = api.pollAlerts(
                role = when {
                    isAdminMode -> "ADMIN"
                    isTechnician -> "TECHNICIAN"
                    else -> "CUSTOMER"
                },
                phone = session.phone,
                bearer = if (isAdminMode) "Bearer ${session.adminBearerToken}" else null
            )
            val firstAlert = res.alerts.firstOrNull() ?: return null
            when {
                isAdminMode || firstAlert.targetRole.equals("ADMIN", ignoreCase = true) -> {
                    alertManager.triggerAdminBookingAlert(firstAlert.title, firstAlert.message)
                    InAppAlertBanner(isAdminAlert = true, title = firstAlert.title, message = firstAlert.message)
                }
                firstAlert.targetRole.equals("TECHNICIAN", ignoreCase = true) -> {
                    alertManager.triggerTechnicianJobAlert(firstAlert.title, firstAlert.message)
                    InAppAlertBanner(
                        isAdminAlert = false,
                        isTechnicianAlert = true,
                        title = firstAlert.title,
                        message = firstAlert.message
                    )
                }
                else -> {
                    alertManager.triggerCustomerVisitAlert(firstAlert.title, firstAlert.message)
                    InAppAlertBanner(isAdminAlert = false, title = firstAlert.title, message = firstAlert.message)
                }
            }
        }.getOrNull()
    }
}
