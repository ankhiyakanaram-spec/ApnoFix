package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class ServiceCategory(val label: String, val shortLabel: String) {
    ELECTRICIAN("House Wiring & Electric", "Electrician"),
    PLUMBER("Plumbing & Water Fitting", "Plumber"),
    CCTV("CCTV Camera Setup", "CCTV"),
    ARCHITECT("Home Architect & Plan", "Architect")
}

enum class WorkerAvailability(val label: String) {
    AVAILABLE("Available Now"),
    BUSY("On Job"),
    OFFLINE("Off Duty")
}

enum class BookingStatus(val label: String) {
    PENDING("Pending Confirmation"),
    DISPATCHED("Technician On The Way"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled")
}

@Entity(tableName = "workers")
data class WorkerEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val name: String,
    val category: ServiceCategory,
    val specialty: String,
    val villageArea: String,
    val phone: String,
    val experienceYears: Int,
    val visitChargeInr: Int,
    val availability: WorkerAvailability,
    val bio: String,
    val rating: Double = 4.9,
    val reviewCount: Int = 0
)

@Entity(tableName = "reviews")
data class ReviewEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val workerId: Int,
    val customerName: String,
    val customerPhone: String,
    val rating: Int,
    val comment: String,
    val isVisible: Boolean = true,
    val adminReply: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "offers")
data class OfferEntity(
    @PrimaryKey val id: Int = 1,
    val title: String,
    val subtitle: String,
    val promoCode: String,
    val discountPercent: Int,
    val maxDiscountInr: Int,
    val isActive: Boolean = true
)

@Entity(tableName = "bookings")
data class BookingEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val customerName: String,
    val customerPhone: String,
    val customerAddress: String,
    val workerId: Int,
    val workerName: String,
    val category: ServiceCategory,
    val problemNote: String,
    val preferredSlot: String,
    val appliedOfferCode: String? = null,
    val discountInr: Int = 0,
    val estimatedVisitInr: Int = 150,
    val status: BookingStatus = BookingStatus.PENDING,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "salon_workers")
data class SalonWorkerEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val workerCode: String,
    val passcode: String,
    val shopName: String,
    val barberName: String,
    val villageArea: String,
    val phone: String,
    val availability: WorkerAvailability = WorkerAvailability.AVAILABLE,
    val openStartMinute: Int = 480,
    val closeEndMinute: Int = 1200,
    val slotDurationMinutes: Int = 20,
    val blockedSlotKeys: String = ""
)

@Entity(tableName = "salon_services")
data class SalonServiceItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val salonWorkerId: Int,
    val name: String,
    val priceInr: Int,
    val durationMinutes: Int = 20,
    val isActive: Boolean = true
)

@Entity(tableName = "salon_bookings")
data class SalonBookingEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val salonWorkerId: Int,
    val salonWorkerName: String,
    val salonWorkerPhone: String,
    val customerName: String,
    val customerPhone: String,
    val customerAddress: String,
    val serviceNames: String,
    val totalPriceInr: Int,
    val dateKey: String,
    val slotStartMinute: Int,
    val slotLabel: String,
    val slotEpochMillis: Long,
    val durationMinutes: Int = 20,
    val status: BookingStatus = BookingStatus.PENDING,
    val createdAtMillis: Long = System.currentTimeMillis()
)
