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
import org.json.JSONObject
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
        val SAVED_PROFILES_JSON = stringPreferencesKey("saved_profiles_json")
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
        val cleanName = name.trim()
        val cleanPhone = phone.trim()
        val cleanAddress = address.trim()
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_LOGGED_IN] = true
            prefs[Keys.NAME] = cleanName
            prefs[Keys.PHONE] = cleanPhone
            prefs[Keys.ADDRESS] = cleanAddress
            prefs[Keys.SIM_VERIFIED] = simVerified
            val phone10 = cleanPhone.filter { it.isDigit() }.takeLast(10)
            if (phone10.length == 10 && (cleanName.isNotBlank() || cleanAddress.isNotBlank())) {
                prefs[Keys.SAVED_PROFILES_JSON] = upsertProfileJson(
                    existingRaw = prefs[Keys.SAVED_PROFILES_JSON],
                    phone10 = phone10,
                    name = cleanName,
                    address = cleanAddress
                )
            }
        }
    }

    suspend fun updateCustomerProfile(name: String, address: String) {
        val cleanName = name.trim()
        val cleanAddress = address.trim()
        context.dataStore.edit { prefs ->
            prefs[Keys.NAME] = cleanName
            prefs[Keys.ADDRESS] = cleanAddress
            val phone10 = (prefs[Keys.PHONE] ?: "").filter { it.isDigit() }.takeLast(10)
            if (phone10.length == 10) {
                prefs[Keys.SAVED_PROFILES_JSON] = upsertProfileJson(
                    existingRaw = prefs[Keys.SAVED_PROFILES_JSON],
                    phone10 = phone10,
                    name = cleanName,
                    address = cleanAddress
                )
            }
        }
    }

    suspend fun cacheSavedProfile(phone10: String, name: String, address: String) {
        val cleanPhone10 = phone10.filter { it.isDigit() }.takeLast(10)
        val cleanName = name.trim()
        val cleanAddress = address.trim()
        if (cleanPhone10.length != 10 || (cleanName.isBlank() && cleanAddress.isBlank())) return
        context.dataStore.edit { prefs ->
            prefs[Keys.SAVED_PROFILES_JSON] = upsertProfileJson(
                existingRaw = prefs[Keys.SAVED_PROFILES_JSON],
                phone10 = cleanPhone10,
                name = cleanName,
                address = cleanAddress
            )
        }
    }

    suspend fun getSavedProfileByPhone(phone: String): Pair<String, String>? {
        val phone10 = phone.filter { it.isDigit() }.takeLast(10)
        if (phone10.length != 10) return null
        val prefs = context.dataStore.data.first()
        val raw = prefs[Keys.SAVED_PROFILES_JSON].orEmpty()
        if (raw.isNotBlank()) {
            runCatching {
                val root = JSONObject(raw)
                val entry = root.optJSONObject(phone10)
                if (entry != null) {
                    val savedName = entry.optString("name", "").trim()
                    val savedAddr = entry.optString("address", "").trim()
                    if (savedName.isNotBlank() || savedAddr.isNotBlank()) {
                        return savedName to savedAddr
                    }
                }
            }
        }
        val activePhone10 = (prefs[Keys.PHONE] ?: "").filter { it.isDigit() }.takeLast(10)
        if (activePhone10 == phone10) {
            val savedName = (prefs[Keys.NAME] ?: "").trim()
            val savedAddr = (prefs[Keys.ADDRESS] ?: "").trim()
            if (savedName.isNotBlank() || savedAddr.isNotBlank()) {
                return savedName to savedAddr
            }
        }
        return null
    }

    private fun upsertProfileJson(
        existingRaw: String?,
        phone10: String,
        name: String,
        address: String
    ): String {
        val root = runCatching {
            if (existingRaw.isNullOrBlank()) JSONObject() else JSONObject(existingRaw)
        }.getOrElse { JSONObject() }
        val prev = root.optJSONObject(phone10)
        val entry = JSONObject().apply {
            put("name", name.ifBlank { prev?.optString("name", "").orEmpty() })
            put("address", address.ifBlank { prev?.optString("address", "").orEmpty() })
        }
        root.put(phone10, entry)
        return root.toString()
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
