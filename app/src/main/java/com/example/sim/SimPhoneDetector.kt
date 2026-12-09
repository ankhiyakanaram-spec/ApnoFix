package com.example.sim

import android.app.Activity
import androidx.activity.result.IntentSenderRequest
import com.google.android.gms.auth.api.identity.GetPhoneNumberHintIntentRequest
import com.google.android.gms.auth.api.identity.Identity

object SimPhoneDetector {

    fun requestGooglePhoneNumberHint(
        activity: Activity,
        onIntentReady: (IntentSenderRequest) -> Unit,
        onUnavailable: (String) -> Unit
    ) {
        try {
            val request = GetPhoneNumberHintIntentRequest.builder().build()
            Identity.getSignInClient(activity)
                .getPhoneNumberHintIntent(request)
                .addOnSuccessListener { pendingIntent ->
                    onIntentReady(IntentSenderRequest.Builder(pendingIntent).build())
                }
                .addOnFailureListener { err ->
                    onUnavailable(err.localizedMessage ?: "SIM hint unavailable on this device")
                }
        } catch (e: Exception) {
            onUnavailable(e.localizedMessage ?: "Google SIM hint service unavailable")
        }
    }

    const val OWNER_REQUIRED_SIM_LAST10 = "6367163229"

    fun last10Digits(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val digits = raw.filter { it.isDigit() }
        return if (digits.length >= 10) digits.takeLast(10) else digits
    }

    fun isSamePhone(first: String?, second: String?): Boolean {
        val a = last10Digits(first)
        val b = last10Digits(second)
        return a.length == 10 && a == b
    }

    fun isOwnerSim(raw: String?): Boolean = last10Digits(raw) == OWNER_REQUIRED_SIM_LAST10

    fun normalizeIndianPhone(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        val digits = raw.filter { it.isDigit() }
        if (digits.length < 10) return ""
        val last10 = digits.takeLast(10)
        return "+91 $last10"
    }
}
