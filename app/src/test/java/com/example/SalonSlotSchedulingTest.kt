package com.example

import com.example.data.local.BookingStatus
import com.example.data.local.SalonBookingEntity
import com.example.data.local.SalonWorkerEntity
import com.example.ui.screens.SalonDateOption
import com.example.ui.screens.generateSalonSlots
import com.example.ui.screens.resolveSalonBookingDurationMinutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SalonSlotSchedulingTest {

    private val worker = SalonWorkerEntity(
        id = 1,
        workerCode = "SALON01",
        passcode = "1234",
        shopName = "Nokhra Royal Salon",
        barberName = "Raju Sain",
        villageArea = "Nokhra",
        phone = "9829001122",
        openStartMinute = 9 * 60, // 09:00 AM (540)
        closeEndMinute = 12 * 60, // 12:00 PM (720)
        slotDurationMinutes = 20
    )

    private val dateOption = SalonDateOption(
        dateKey = "2026-12-15",
        label = "Tomorrow (15 Dec)",
        isToday = false,
        dayStartEpochMillis = 1_765_756_800_000L
    )

    @Test
    fun booked45MinServiceOccupiesFullRangeAndUpgradesNextSlotToExactEndTime() {
        val booking = SalonBookingEntity(
            id = 1,
            customerName = "Ramesh",
            customerPhone = "9829111111",
            salonWorkerId = worker.id,
            salonWorkerName = worker.shopName,
            salonWorkerPhone = worker.phone,
            customerAddress = "Nokhra",
            serviceNames = "Facial / Cleanup",
            totalPriceInr = 180,
            dateKey = dateOption.dateKey,
            slotStartMinute = 10 * 60, // 10:00 AM (600)
            slotLabel = "10:00 AM - 10:45 AM",
            slotEpochMillis = dateOption.dayStartEpochMillis,
            durationMinutes = 45,
            status = BookingStatus.PENDING
        )

        val slots = generateSalonSlots(
            worker = worker,
            dateOption = dateOption,
            bookings = listOf(booking),
            requiredDurationMinutes = 20,
            nowMinuteOverride = 8 * 60
        )

        val bookedSlot = slots.first { it.startMinute == 600 }
        assertTrue(bookedSlot.isBooked)
        assertEquals(645, bookedSlot.endMinute)
        assertEquals(45, bookedSlot.durationMinutes)
        assertEquals("10:00 AM - 10:45 AM", bookedSlot.label)

        // No free slot can start during 10:00..10:44; next free slot starts right at 10:45 AM (645)
        val overlappingSlots = slots.filter { !it.isBooked && it.startMinute < 645 && it.endMinute > 600 }
        assertTrue(overlappingSlots.isEmpty())

        val nextSlot = slots.first { it.startMinute >= 645 }
        assertTrue(nextSlot.isAvailable)
        assertEquals(645, nextSlot.startMinute)
        assertEquals(665, nextSlot.endMinute)
        assertEquals("10:45 AM - 11:05 AM", nextSlot.label)
    }

    @Test
    fun longServiceBeforeUpcomingBookingSkipsOverlappingWindow() {
        val booking = SalonBookingEntity(
            id = 2,
            customerName = "Mohan",
            customerPhone = "9829222222",
            salonWorkerId = worker.id,
            salonWorkerName = worker.shopName,
            salonWorkerPhone = worker.phone,
            customerAddress = "Nokhra",
            serviceNames = "Hair Cutting",
            totalPriceInr = 60,
            dateKey = dateOption.dateKey,
            slotStartMinute = 10 * 60, // 10:00 AM (600)
            slotLabel = "10:00 AM - 10:20 AM",
            slotEpochMillis = dateOption.dayStartEpochMillis,
            durationMinutes = 20,
            status = BookingStatus.PENDING
        )

        // 35-min service starting at 09:00 -> 09:00-09:35 is free, 09:35+35=10:10 overlaps 10:00 booking!
        val slots = generateSalonSlots(
            worker = worker,
            dateOption = dateOption,
            bookings = listOf(booking),
            requiredDurationMinutes = 35,
            nowMinuteOverride = 8 * 60
        )

        val freeSlotsBeforeBooking = slots.filter { it.isAvailable && it.startMinute < 600 }
        assertEquals(1, freeSlotsBeforeBooking.size)
        assertEquals(540, freeSlotsBeforeBooking.first().startMinute)
        assertEquals(575, freeSlotsBeforeBooking.first().endMinute)

        // No free slot overlaps [600, 620)
        assertFalse(slots.any { it.isAvailable && it.startMinute < 620 && it.endMinute > 600 })

        // Next free 35-min slot jumps to 10:20 AM - 10:55 AM
        val slotAfterBooking = slots.first { it.isAvailable && it.startMinute >= 620 }
        assertEquals(620, slotAfterBooking.startMinute)
        assertEquals(655, slotAfterBooking.endMinute)
    }

    @Test
    fun shaving15MinServiceGenerates15MinuteSlots() {
        val slots = generateSalonSlots(
            worker = worker,
            dateOption = dateOption,
            bookings = emptyList(),
            requiredDurationMinutes = 15,
            nowMinuteOverride = 8 * 60
        )

        assertEquals(12, slots.size) // 3 hours * 4 slots/hr = 12
        assertEquals("09:00 AM - 09:15 AM", slots[0].label)
        assertEquals("09:15 AM - 09:30 AM", slots[1].label)
        assertEquals(15, slots[0].durationMinutes)
    }

    @Test
    fun legacyBookingWithoutDurationColumnResolvesDurationFromSlotLabel() {
        val legacyBooking = SalonBookingEntity(
            id = 3,
            customerName = "Dinesh",
            customerPhone = "9829333333",
            salonWorkerId = worker.id,
            salonWorkerName = worker.shopName,
            salonWorkerPhone = worker.phone,
            customerAddress = "Nokhra",
            serviceNames = "Cutting + Shaving",
            totalPriceInr = 90,
            dateKey = dateOption.dateKey,
            slotStartMinute = 10 * 60,
            slotLabel = "10:00 AM - 10:35 AM",
            slotEpochMillis = dateOption.dayStartEpochMillis,
            durationMinutes = 20, // legacy default
            status = BookingStatus.PENDING
        )

        assertEquals(35, resolveSalonBookingDurationMinutes(legacyBooking))
    }

    @Test
    fun cancelledSlotTodayBecomesAvailableImmediatelyFromNowPlusOneMinute() {
        val todayOption = dateOption.copy(isToday = true)
        val cancelledBooking = SalonBookingEntity(
            id = 4,
            customerName = "Rakesh",
            customerPhone = "9829444444",
            salonWorkerId = worker.id,
            salonWorkerName = worker.shopName,
            salonWorkerPhone = worker.phone,
            customerAddress = "Nokhra",
            serviceNames = "Hair Cutting",
            totalPriceInr = 60,
            dateKey = todayOption.dateKey,
            slotStartMinute = 10 * 60, // 10:00 AM (600)
            slotLabel = "10:00 AM - 10:20 AM",
            slotEpochMillis = todayOption.dayStartEpochMillis,
            durationMinutes = 20,
            status = BookingStatus.CANCELLED
        )

        // Current time is 10:10 AM (610): another customer should immediately get 10:11 AM, NOT 10:20 AM (10 min later)
        val slots = generateSalonSlots(
            worker = worker,
            dateOption = todayOption,
            bookings = listOf(cancelledBooking),
            requiredDurationMinutes = 20,
            nowMinuteOverride = 10 * 60 + 10
        )

        val firstAvailable = slots.first { it.isAvailable }
        assertEquals(10 * 60 + 11, firstAvailable.startMinute)
        assertEquals(10 * 60 + 31, firstAvailable.endMinute)
        assertEquals("10:11 AM - 10:31 AM", firstAvailable.label)
    }
}
