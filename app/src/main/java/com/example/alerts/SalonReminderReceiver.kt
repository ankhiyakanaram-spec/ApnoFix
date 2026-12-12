package com.example.alerts

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.ApnoFixDatabase
import com.example.data.local.BookingStatus
import com.example.data.local.SessionPreferences
import com.example.data.remote.HostingerApiService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SalonReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val bookingId = intent.getIntExtra(EXTRA_BOOKING_ID, -1)
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Salon Turn in 5 Minutes - ApnoFix"
        val message = intent.getStringExtra(EXTRA_MESSAGE)
            ?: "Aapki Hair Salon baari 5 minute me aane wali hai. Kripya dukan par pahunche!"

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (bookingId > 0) {
                    val dao = ApnoFixDatabase.getInstance(appContext).dao()
                    val localBooking = dao.getSalonBookingById(bookingId)
                    if (localBooking == null ||
                        localBooking.status == BookingStatus.CANCELLED ||
                        localBooking.status == BookingStatus.COMPLETED
                    ) {
                        return@launch
                    }

                    // Double-check live status on Hostinger in case Salon Worker cancelled remotely
                    val session = SessionPreferences(appContext).sessionFlow.first()
                    val api = HostingerApiService.create(session.hostingerUrl)
                    if (api != null) {
                        val remoteRes = runCatching { api.bootstrap(session.phone) }.getOrNull()
                        val remoteBooking = remoteRes?.salonBookings?.firstOrNull { it.id == bookingId }
                        if (remoteBooking != null) {
                            val remoteStatus = BookingStatus.entries.firstOrNull { it.name == remoteBooking.status }
                            if (remoteStatus == BookingStatus.CANCELLED || remoteStatus == BookingStatus.COMPLETED) {
                                dao.updateSalonBookingStatus(bookingId, remoteStatus)
                                return@launch
                            }
                        }
                    }
                }
                ApnoFixAlertManager(appContext).triggerSalonCustomerReminderAlert(title, message)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val EXTRA_BOOKING_ID = "extra_salon_booking_id"
        const val EXTRA_TITLE = "extra_salon_title"
        const val EXTRA_MESSAGE = "extra_salon_message"
    }
}
