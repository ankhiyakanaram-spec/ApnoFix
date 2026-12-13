package com.example.sim

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.activity.result.IntentSenderRequest
import androidx.core.content.ContextCompat
import com.google.android.gms.auth.api.identity.GetPhoneNumberHintIntentRequest
import com.google.android.gms.auth.api.identity.Identity

data class DetectedSimOption(
    val slotIndex: Int,
    val slotLabel: String,
    val carrierName: String,
    val formattedPhone: String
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

    fun requiredSimReadPermissions(): Array<String> = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> arrayOf(Manifest.permission.READ_PHONE_NUMBERS)
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O -> arrayOf(
            Manifest.permission.READ_PHONE_NUMBERS,
            Manifest.permission.READ_PHONE_STATE
        )
        else -> arrayOf(Manifest.permission.READ_PHONE_STATE)
    }

    fun hasSimReadPermission(context: Context): Boolean {
        val readPhoneNumbers = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_PHONE_NUMBERS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            false
        }
        val readPhoneState = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.READ_PHONE_STATE
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            false
        }
        val readSms = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_SMS
        ) == PackageManager.PERMISSION_GRANTED
        return readPhoneNumbers || readPhoneState || readSms
    }

    @SuppressLint("MissingPermission", "HardwareIds")
    @Suppress("DEPRECATION")
    fun readDeviceSimNumbers(context: Context): List<DetectedSimOption> {
        if (!hasSimReadPermission(context)) return emptyList()

        val resultsByLast10 = linkedMapOf<String, DetectedSimOption>()
        val telephonyManager = context.getSystemService(TelephonyManager::class.java)
        val subscriptionManager = context.getSystemService(SubscriptionManager::class.java)

        fun addCandidate(raw: String?, slotIndex: Int, carrier: String) {
            val normalized = normalizeIndianPhone(raw)
            if (normalized.isBlank()) return
            val last10 = last10Digits(normalized)
            if (last10.length != 10 || last10.toSet().size <= 1) return
            if (!resultsByLast10.containsKey(last10)) {
                val label = if (slotIndex >= 0) "SIM ${slotIndex + 1}" else "Device SIM"
                resultsByLast10[last10] = DetectedSimOption(
                    slotIndex = slotIndex,
                    slotLabel = if (carrier.isNotBlank()) "$label ($carrier)" else label,
                    carrierName = carrier,
                    formattedPhone = normalized
                )
            }
        }

        try {
            val subs = subscriptionManager?.activeSubscriptionInfoList.orEmpty()
                .sortedBy { it.simSlotIndex }
            subs.forEach { subInfo ->
                val carrier = subInfo.carrierName?.toString()?.trim().orEmpty()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val api33Num = runCatching {
                        subscriptionManager?.getPhoneNumber(subInfo.subscriptionId)
                    }.getOrNull()
                    addCandidate(api33Num, subInfo.simSlotIndex, carrier)
                }
                addCandidate(subInfo.number, subInfo.simSlotIndex, carrier)
                val perSubLine1 = runCatching {
                    telephonyManager?.createForSubscriptionId(subInfo.subscriptionId)?.line1Number
                }.getOrNull()
                addCandidate(perSubLine1, subInfo.simSlotIndex, carrier)
            }
        } catch (_: SecurityException) {
        } catch (_: Exception) {
        }

        if (resultsByLast10.isEmpty()) {
            try {
                val carrier = telephonyManager?.networkOperatorName?.trim().orEmpty()
                addCandidate(telephonyManager?.line1Number, 0, carrier)
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
        }

        return resultsByLast10.values.toList()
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
        if (last10.toSet().size <= 1) return ""
        return "+91 $last10"
    }
}
