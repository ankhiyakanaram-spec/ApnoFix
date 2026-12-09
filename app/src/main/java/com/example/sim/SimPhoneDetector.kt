package com.example.sim

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.google.android.gms.auth.api.identity.GetPhoneNumberHintIntentRequest
import com.google.android.gms.auth.api.identity.Identity
import androidx.activity.result.IntentSenderRequest

data class SimPhoneCandidate(
    val number: String,
    val carrierLabel: String,
    val isSimVerified: Boolean
)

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

    fun hasReadPhoneNumbersPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_PHONE_NUMBERS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission", "HardwareIds")
    fun readActiveSimNumbers(context: Context): List<SimPhoneCandidate> {
        if (!hasReadPhoneNumbersPermission(context)) return emptyList()

        val results = mutableListOf<SimPhoneCandidate>()
        try {
            val subManager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
            val activeSubs = subManager?.activeSubscriptionInfoList.orEmpty()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && subManager != null) {
                activeSubs.forEachIndexed { index, info ->
                    val raw = subManager.getPhoneNumber(info.subscriptionId)
                    val clean = normalizeIndianPhone(raw)
                    if (clean.isNotBlank()) {
                        results.add(
                            SimPhoneCandidate(
                                number = clean,
                                carrierLabel = info.carrierName?.toString()?.takeIf { it.isNotBlank() }
                                    ?: "SIM ${index + 1}",
                                isSimVerified = true
                            )
                        )
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                activeSubs.forEachIndexed { index, info ->
                    val raw = info.number
                    val clean = normalizeIndianPhone(raw)
                    if (clean.isNotBlank()) {
                        results.add(
                            SimPhoneCandidate(
                                number = clean,
                                carrierLabel = info.carrierName?.toString()?.takeIf { it.isNotBlank() }
                                    ?: "SIM ${index + 1}",
                                isSimVerified = true
                            )
                        )
                    }
                }
            }

            if (results.isEmpty()) {
                val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
                @Suppress("DEPRECATION")
                val line1 = tm?.line1Number
                val clean = normalizeIndianPhone(line1)
                if (clean.isNotBlank()) {
                    results.add(
                        SimPhoneCandidate(
                            number = clean,
                            carrierLabel = tm?.simOperatorName?.takeIf { it.isNotBlank() } ?: "Device SIM",
                            isSimVerified = true
                        )
                    )
                }
            }
        } catch (_: Exception) {
            // Some carriers do not store MSISDN on the SIM EF_MSISDN record
        }
        return results.distinctBy { it.number }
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
