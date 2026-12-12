package com.example.alerts

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.example.data.local.BookingStatus
import com.example.data.local.SalonBookingEntity

object SalonReminderScheduler {

    private const val FIVE_MINUTES_MS = 5 * 60_000L

    fun scheduleFiveMinuteBeforeSlot(context: Context, booking: SalonBookingEntity) {
        if (booking.status == BookingStatus.CANCELLED || booking.status == BookingStatus.COMPLETED) {
            cancelReminder(context, booking.id)
            return
        }
        val now = System.currentTimeMillis()
        val triggerAtMillis = booking.slotEpochMillis - FIVE_MINUTES_MS
        val title = "5 Min Alert: Hair Salon Baari! - ApnoFix"
        val message = "${booking.salonWorkerName} par aapka ${booking.slotLabel} slot 5 minute me shuru hoga (${booking.serviceNames})."

        if (triggerAtMillis <= now) {
            if (booking.slotEpochMillis > now) {
                ApnoFixAlertManager(context).triggerSalonCustomerReminderAlert(title, message)
            }
            return
        }

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, SalonReminderReceiver::class.java).apply {
            putExtra(SalonReminderReceiver.EXTRA_BOOKING_ID, booking.id)
            putExtra(SalonReminderReceiver.EXTRA_TITLE, title)
            putExtra(SalonReminderReceiver.EXTRA_MESSAGE, message)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            50000 + booking.id,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    }

    fun cancelReminder(context: Context, bookingId: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, SalonReminderReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            50000 + bookingId,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (pendingIntent != null) {
            alarmManager.cancel(pendingIntent)
            pendingIntent.cancel()
        }
    }
}
