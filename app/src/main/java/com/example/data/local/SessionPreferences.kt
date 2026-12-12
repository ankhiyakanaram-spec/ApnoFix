package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.util.UUID

private val Context.dataStore by preferencesDataStore(name = "apnofix_session")

data class UserSession(
    val isLoggedIn: Boolean = false,
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val simVerified: Boolean = false,
    val hostingerUrl: String = SessionPreferences.DEFAULT_HOSTINGER_URL,
    val adminPinHash: String = "",
    val remoteAdminClaimed: Boolean = false,
    val adminBearerToken: String = "",
    val fcmToken: String = "",
    val activeSalonWorkerId: Int = -1,
    val activeSalonWorkerPhone: String = "",
    val deviceId: String = ""
) {
    val isAdminPinClaimed: Boolean get() = adminPinHash.isNotBlank() || remoteAdminClaimed
}

class SessionPreferences(private val context: Context) {

    companion object {
        const val DEFAULT_HOSTINGER_URL = "https://exportdealer.in/apnofix-api/"
    }

    private object Keys {
        val IS_LOGGED_IN = booleanPreferencesKey("is_logged_in")
        val NAME = stringPreferencesKey("customer_name")
        val PHONE = stringPreferencesKey("customer_phone")
        val ADDRESS = stringPreferencesKey("customer_address")
        val SIM_VERIFIED = booleanPreferencesKey("sim_verified")
        val HOSTINGER_URL = stringPreferencesKey("hostinger_url")
        val ADMIN_PIN_HASH = stringPreferencesKey("admin_pin_hash")
        val REMOTE_ADMIN_CLAIMED = booleanPreferencesKey("remote_admin_claimed")
        val ADMIN_BEARER_TOKEN = stringPreferencesKey("admin_bearer_token")
        val FCM_TOKEN = stringPreferencesKey("fcm_token")
        val ACTIVE_SALON_WORKER_ID = intPreferencesKey("active_salon_worker_id")
        val ACTIVE_SALON_WORKER_PHONE = stringPreferencesKey("active_salon_worker_phone")
        val DEVICE_ID = stringPreferencesKey("device_id")
    }

    val sessionFlow: Flow<UserSession> = context.dataStore.data.map { prefs ->
        UserSession(
            isLoggedIn = prefs[Keys.IS_LOGGED_IN] ?: false,
            name = prefs[Keys.NAME] ?: "",
            phone = prefs[Keys.PHONE] ?: "",
            address = prefs[Keys.ADDRESS] ?: "",
            simVerified = prefs[Keys.SIM_VERIFIED] ?: false,
            hostingerUrl = prefs[Keys.HOSTINGER_URL]?.takeIf { it.isNotBlank() } ?: DEFAULT_HOSTINGER_URL,
            adminPinHash = prefs[Keys.ADMIN_PIN_HASH] ?: "",
            remoteAdminClaimed = prefs[Keys.REMOTE_ADMIN_CLAIMED] ?: false,
            adminBearerToken = prefs[Keys.ADMIN_BEARER_TOKEN] ?: "",
            fcmToken = prefs[Keys.FCM_TOKEN] ?: "",
            activeSalonWorkerId = prefs[Keys.ACTIVE_SALON_WORKER_ID] ?: -1,
            activeSalonWorkerPhone = prefs[Keys.ACTIVE_SALON_WORKER_PHONE] ?: "",
            deviceId = prefs[Keys.DEVICE_ID] ?: ""
        )
    }

    suspend fun getOrCreateDeviceId(): String {
        val existing = context.dataStore.data.first()[Keys.DEVICE_ID]?.trim().orEmpty()
        if (existing.isNotEmpty()) return existing
        val created = "dev_" + UUID.randomUUID().toString().replace("-", "")
        context.dataStore.edit { prefs ->
            prefs[Keys.DEVICE_ID] = created
        }
        return created
    }

    suspend fun saveCustomerLogin(
        name: String,
        phone: String,
        address: String,
        simVerified: Boolean
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_LOGGED_IN] = true
            prefs[Keys.NAME] = name.trim()
            prefs[Keys.PHONE] = phone.trim()
            prefs[Keys.ADDRESS] = address.trim()
            prefs[Keys.SIM_VERIFIED] = simVerified
        }
    }

    suspend fun logoutCustomer() {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_LOGGED_IN] = false
            prefs[Keys.ACTIVE_SALON_WORKER_ID] = -1
            prefs[Keys.ACTIVE_SALON_WORKER_PHONE] = ""
        }
    }

    suspend fun saveHostingerUrl(url: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HOSTINGER_URL] = url.trim()
        }
    }

    suspend fun saveAdminPinHash(pin: String) {
        val hash = sha256(pin)
        context.dataStore.edit { prefs ->
            prefs[Keys.ADMIN_PIN_HASH] = hash
            prefs[Keys.REMOTE_ADMIN_CLAIMED] = true
        }
    }

    suspend fun setRemoteAdminClaimed(claimed: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.REMOTE_ADMIN_CLAIMED] = claimed
        }
    }

    suspend fun saveAdminToken(token: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ADMIN_BEARER_TOKEN] = token
        }
    }

    suspend fun saveFcmToken(token: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.FCM_TOKEN] = token.trim()
        }
    }

    suspend fun saveActiveSalonWorkerId(workerId: Int, verifiedPhone: String = "") {
        context.dataStore.edit { prefs ->
            prefs[Keys.ACTIVE_SALON_WORKER_ID] = workerId
            prefs[Keys.ACTIVE_SALON_WORKER_PHONE] = verifiedPhone.trim()
        }
    }

    fun verifyPin(pin: String, storedHash: String): Boolean {
        if (storedHash.isBlank()) return false
        return sha256(pin) == storedHash
    }

    private fun sha256(input: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest("apnofix_salt_$input".toByteArray())
        return bytes.joinToString("") { "%02x".format(it) }
    }
}
