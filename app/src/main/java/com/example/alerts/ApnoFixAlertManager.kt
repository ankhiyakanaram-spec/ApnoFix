package com.example.alerts

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

data class InAppAlertBanner(
    val id: Long = System.currentTimeMillis(),
    val isAdminAlert: Boolean,
    val isTechnicianAlert: Boolean = false,
    val isSalonAlert: Boolean = false,
    val title: String,
    val message: String
)

class ApnoFixAlertManager(private val context: Context) {

    companion object {
        const val CHANNEL_ADMIN_BOOKING = "apnofix_admin_booking_alerts"
        const val CHANNEL_CUSTOMER_VISIT = "apnofix_customer_visit_alerts"
        const val CHANNEL_TECHNICIAN_JOB = "apnofix_technician_job_alerts"
        const val CHANNEL_SALON_WORKER = "apnofix_salon_worker_sms_alerts"
        const val CHANNEL_SALON_CUSTOMER_REMINDER = "apnofix_salon_reminder_alerts"
    }

    private val notificationManager =
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private var activeRingtone: Ringtone? = null

    init {
        ensureChannels()
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val alertSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val adminChannel = NotificationChannel(
                CHANNEL_ADMIN_BOOKING,
                "Admin New Booking Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Rings on the owner phone when a customer places a new service booking"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 350, 150, 350, 150, 450)
                setSound(alertSoundUri, audioAttrs)
            }

            val customerChannel = NotificationChannel(
                CHANNEL_CUSTOMER_VISIT,
                "Technician Visit Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Rings on the customer phone when a technician is dispatched for a home visit"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 400, 150, 400)
                setSound(alertSoundUri, audioAttrs)
            }

            val technicianChannel = NotificationChannel(
                CHANNEL_TECHNICIAN_JOB,
                "Technician Job Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Rings on the technician phone when the owner dispatches a booking"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 450, 150, 450, 150, 450)
                setSound(alertSoundUri, audioAttrs)
            }

            val salonWorkerChannel = NotificationChannel(
                CHANNEL_SALON_WORKER,
                "Hair Salon Short SMS Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Quiet short SMS-style alert on the salon worker phone when a slot is booked"
                enableVibration(false)
                setSound(null, null)
            }

            val salonReminderChannel = NotificationChannel(
                CHANNEL_SALON_CUSTOMER_REMINDER,
                "Salon 5-Min Turn Reminders",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Rings on customer phone 5 minutes before their hair salon slot time"
                enableVibration(true)
                vibrationPattern = longArrayOf(0, 500, 150, 500, 150, 500)
                setSound(alertSoundUri, audioAttrs)
            }

            notificationManager.createNotificationChannel(adminChannel)
            notificationManager.createNotificationChannel(customerChannel)
            notificationManager.createNotificationChannel(technicianChannel)
            notificationManager.createNotificationChannel(salonWorkerChannel)
            notificationManager.createNotificationChannel(salonReminderChannel)
        }
    }

    fun triggerAdminBookingAlert(title: String, message: String) {
        postSystemNotification(
            channelId = CHANNEL_ADMIN_BOOKING,
            notificationId = (System.currentTimeMillis() % 100000).toInt(),
            title = title,
            message = message
        )
        playAlertSoundAndVibrate()
    }

    fun triggerCustomerVisitAlert(title: String, message: String) {
        postSystemNotification(
            channelId = CHANNEL_CUSTOMER_VISIT,
            notificationId = (System.currentTimeMillis() % 100000).toInt() + 100000,
            title = title,
            message = message
        )
        playAlertSoundAndVibrate()
    }

    fun triggerTechnicianJobAlert(title: String, message: String) {
        postSystemNotification(
            channelId = CHANNEL_TECHNICIAN_JOB,
            notificationId = (System.currentTimeMillis() % 100000).toInt() + 200000,
            title = title,
            message = message
        )
        playAlertSoundAndVibrate()
    }

    fun triggerSalonWorkerAlert(title: String, message: String) {
        postQuietSmsNotification(
            channelId = CHANNEL_SALON_WORKER,
            notificationId = (System.currentTimeMillis() % 100000).toInt() + 300000,
            title = title,
            message = message
        )
    }

    fun triggerSalonCustomerReminderAlert(title: String, message: String) {
        postSystemNotification(
            channelId = CHANNEL_SALON_CUSTOMER_REMINDER,
            notificationId = (System.currentTimeMillis() % 100000).toInt() + 400000,
            title = title,
            message = message
        )
        playAlertSoundAndVibrate()
    }

    private fun postSystemNotification(
        channelId: String,
        notificationId: Int,
        title: String,
        message: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(notificationId, notification)
    }

    private fun postQuietSmsNotification(
        channelId: String,
        notificationId: Int,
        title: String,
        message: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setSilent(true)
            .setSound(null)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(notificationId, notification)
    }

    fun playAlertSoundAndVibrate() {
        try {
            activeRingtone?.stop()
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            activeRingtone = RingtoneManager.getRingtone(context, uri)?.also { ringtone ->
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    ringtone.isLooping = false
                }
                ringtone.play()
            }
        } catch (_: Exception) {
            // Device may be muted or lack ringtone service in emulator
        }

        try {
            val pattern = longArrayOf(0, 320, 140, 320, 140, 420)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
            } else {
                @Suppress("DEPRECATION")
                val vibrator = context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(pattern, -1)
                }
            }
        } catch (_: Exception) {
            // Vibrator unavailable on some virtual devices
        }
    }

    fun stopSound() {
        try {
            activeRingtone?.stop()
        } catch (_: Exception) {
        }
    }
}
