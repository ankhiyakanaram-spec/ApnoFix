package com.example.alerts

import android.content.Context
import com.example.data.local.SessionPreferences
import com.example.data.remote.HostingerApiService
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ApnoFixMessagingService : FirebaseMessagingService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val prefs = SessionPreferences(applicationContext)
        scope.launch {
            prefs.saveFcmToken(token)
            val session = prefs.sessionFlow.first()
            HostingerApiService.create(session.hostingerUrl)?.let { api ->
                if (session.phone.isNotBlank()) {
                    runCatching {
                        api.registerFcmToken(
                            mapOf(
                                "role" to "CUSTOMER",
                                "phone" to session.phone,
                                "fcm_token" to token
                            )
                        )
                    }
                }
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        val alertManager = ApnoFixAlertManager(applicationContext)
        val type = message.data["alert_type"] ?: message.data["type"] ?: "CUSTOMER_VISIT"
        val title = message.notification?.title ?: message.data["title"] ?: "ApnoFix Alert"
        val body = message.notification?.body ?: message.data["body"] ?: "You have a new ApnoFix update."

        when {
            type.equals("ADMIN_BOOKING", ignoreCase = true) -> {
                alertManager.triggerAdminBookingAlert(title, body)
            }
            type.equals("TECHNICIAN_JOB", ignoreCase = true) -> {
                alertManager.triggerTechnicianJobAlert(title, body)
                val prefs = SessionPreferences(applicationContext)
                scope.launch {
                    val session = prefs.sessionFlow.first()
                    val repo = com.example.data.repository.ApnoFixRepository(
                        appContext = applicationContext,
                        dao = com.example.data.local.ApnoFixDatabase.getInstance(applicationContext).dao(),
                        prefs = prefs,
                        alertManager = alertManager
                    )
                    repo.syncFromHostingerIfConfigured()
                    repo.ensureTechnicianDispatchInLocalDb(
                        bookingId = message.data["booking_id"]?.toIntOrNull(),
                        message = body,
                        sessionPhone = session.phone
                    )
                }
            }
            type.equals("SALON_WORKER", ignoreCase = true) -> {
                alertManager.triggerSalonWorkerAlert(title, body)
            }
            type.equals("SALON_REMINDER", ignoreCase = true) -> {
                alertManager.triggerSalonCustomerReminderAlert(title, body)
            }
            else -> {
                alertManager.triggerCustomerVisitAlert(title, body)
            }
        }
    }

    companion object {
        fun isFirebaseConfigured(context: Context): Boolean {
            return try {
                FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
            } catch (_: Exception) {
                false
            }
        }

        fun fetchCurrentTokenIfConfigured(context: Context, onToken: (String) -> Unit) {
            if (!isFirebaseConfigured(context)) return
            try {
                FirebaseMessaging.getInstance().token.addOnSuccessListener { token ->
                    if (!token.isNullOrBlank()) {
                        onToken(token)
                    }
                }
            } catch (_: Exception) {
            }
        }
    }
}
