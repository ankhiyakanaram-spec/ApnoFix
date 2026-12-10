package com.example

import com.example.data.local.BookingEntity
import com.example.data.local.BookingStatus
import com.example.data.local.ServiceCategory
import com.example.data.local.UserSession
import com.example.data.local.WorkerAvailability
import com.example.data.local.WorkerEntity
import com.example.data.repository.ApnoFixRepository
import com.example.ui.ApnoFixUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class TechnicianDispatchSyncTest {

    private val worker = WorkerEntity(
        id = 7,
        name = "Ramesh Kumar Bishnoi",
        category = ServiceCategory.ELECTRICIAN,
        specialty = "House Wiring",
        villageArea = "Nokhra",
        phone = "9829112233",
        experienceYears = 9,
        visitChargeInr = 150,
        availability = WorkerAvailability.AVAILABLE,
        bio = ""
    )

    @Test
    fun parsesTechnicianDispatchAlertMessageEvenWhenBookingIdMissing() {
        val msg = "Job #42: Visit Sohan Lal (+91 9829000011) at Ward-4, Nokhra Main Road - Motor starter fault"
        val parsed = ApnoFixRepository.parseTechnicianDispatchAlertMessage(
            bookingId = null,
            message = msg,
            worker = worker
        )
        assertNotNull(parsed)
        assertEquals(42, parsed!!.id)
        assertEquals("Sohan Lal", parsed.customerName)
        assertEquals("+91 9829000011", parsed.customerPhone)
        assertEquals("Ward-4, Nokhra Main Road", parsed.customerAddress)
        assertEquals("Motor starter fault", parsed.problemNote)
        assertEquals(BookingStatus.DISPATCHED, parsed.status)
        assertEquals(worker.id, parsed.workerId)
    }

    @Test
    fun matchesDispatchedBookingsByWorkerIdOrWorkerName() {
        val state = ApnoFixUiState(
            session = UserSession(isLoggedIn = true, phone = "+91 9829112233"),
            workers = listOf(worker),
            allBookings = listOf(
                BookingEntity(
                    id = 10,
                    customerName = "Cust One",
                    customerPhone = "9999900001",
                    customerAddress = "Address 1",
                    workerId = 1, // Drifted ID from earlier seed, matches by name
                    workerName = "Ramesh Kumar Bishnoi",
                    category = ServiceCategory.ELECTRICIAN,
                    problemNote = "MCB",
                    preferredSlot = "Today",
                    status = BookingStatus.DISPATCHED
                ),
                BookingEntity(
                    id = 11,
                    customerName = "Cust Two",
                    customerPhone = "9999900002",
                    customerAddress = "Address 2",
                    workerId = worker.id,
                    workerName = worker.name,
                    category = ServiceCategory.ELECTRICIAN,
                    problemNote = "Pending job",
                    preferredSlot = "Today",
                    status = BookingStatus.PENDING
                )
            )
        )

        val dispatched = state.technicianDispatchedBookings
        assertEquals(1, dispatched.size)
        assertEquals(10, dispatched.first().id)
    }
}
