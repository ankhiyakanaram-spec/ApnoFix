package com.example.data.remote

import com.squareup.moshi.Json

data class BasicResponse(
    val ok: Boolean = false,
    val error: String? = null,
    val service: String? = null
)

data class AdminAuthResponse(
    val ok: Boolean = false,
    val token: String? = null,
    val error: String? = null
)

data class RemoteWorkerDto(
    val id: Int,
    val name: String,
    val category: String,
    val specialty: String,
    @Json(name = "village_area") val villageArea: String,
    val phone: String,
    @Json(name = "experience_years") val experienceYears: Int,
    @Json(name = "visit_charge_inr") val visitChargeInr: Int,
    val availability: String,
    val bio: String? = "",
    val rating: Double = 5.0,
    @Json(name = "review_count") val reviewCount: Int = 0
)

data class RemoteReviewDto(
    val id: Int,
    @Json(name = "worker_id") val workerId: Int,
    @Json(name = "customer_name") val customerName: String,
    @Json(name = "customer_phone") val customerPhone: String,
    val rating: Int,
    val comment: String,
    @Json(name = "is_visible") val isVisible: Int = 1,
    @Json(name = "admin_reply") val adminReply: String? = null
)

data class RemoteOfferDto(
    val id: Int = 1,
    val title: String,
    val subtitle: String,
    @Json(name = "promo_code") val promoCode: String,
    @Json(name = "discount_percent") val discountPercent: Int,
    @Json(name = "max_discount_inr") val maxDiscountInr: Int,
    @Json(name = "is_active") val isActive: Int = 1
)

data class RemoteBookingDto(
    val id: Int,
    @Json(name = "customer_name") val customerName: String,
    @Json(name = "customer_phone") val customerPhone: String,
    @Json(name = "customer_address") val customerAddress: String,
    @Json(name = "worker_id") val workerId: Int,
    @Json(name = "worker_name") val workerName: String,
    val category: String,
    @Json(name = "problem_note") val problemNote: String,
    @Json(name = "preferred_slot") val preferredSlot: String,
    @Json(name = "applied_offer_code") val appliedOfferCode: String? = null,
    @Json(name = "discount_inr") val discountInr: Int = 0,
    @Json(name = "estimated_visit_inr") val estimatedVisitInr: Int = 150,
    val status: String
)

data class RemoteAlertDto(
    val id: Int,
    @Json(name = "target_role") val targetRole: String,
    val title: String,
    val message: String,
    @Json(name = "booking_id") val bookingId: Int? = null
)

data class BootstrapResponse(
    val ok: Boolean = false,
    val workers: List<RemoteWorkerDto> = emptyList(),
    val reviews: List<RemoteReviewDto> = emptyList(),
    val offer: RemoteOfferDto? = null,
    val bookings: List<RemoteBookingDto> = emptyList(),
    val error: String? = null
)

data class AdminBookingsResponse(
    val ok: Boolean = false,
    val bookings: List<RemoteBookingDto> = emptyList(),
    val error: String? = null
)

data class PollAlertsResponse(
    val ok: Boolean = false,
    val alerts: List<RemoteAlertDto> = emptyList(),
    val error: String? = null
)

data class CreateBookingResponse(
    val ok: Boolean = false,
    @Json(name = "booking_id") val bookingId: Int? = null,
    @Json(name = "discount_inr") val discountInr: Int = 0,
    @Json(name = "applied_offer_code") val appliedOfferCode: String? = null,
    val error: String? = null
)
