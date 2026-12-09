package com.example.alerts

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class SalonReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Salon Turn in 5 Minutes - ApnoFix"
        val message = intent.getStringExtra(EXTRA_MESSAGE)
            ?: "Aapki Hair Salon baari 5 minute me aane wali hai. Kripya dukan par pahunche!"
        ApnoFixAlertManager(context).triggerSalonCustomerReminderAlert(title, message)
    }

    companion object {
        const val EXTRA_TITLE = "extra_salon_title"
        const val EXTRA_MESSAGE = "extra_salon_message"
    }
}
