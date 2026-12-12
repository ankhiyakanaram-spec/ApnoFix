package com.example.data.remote

import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query
import java.net.URI
import java.util.concurrent.TimeUnit

interface HostingerApiService {

    @GET("api.php?action=health")
    suspend fun health(): BasicResponse

    @GET("api.php?action=bootstrap")
    suspend fun bootstrap(
        @Query("phone") phone: String,
        @Query("visitor_id") visitorId: String = "",
        @Query("is_visit") isVisit: Int = 0
    ): BootstrapResponse

    @POST("api.php?action=login_customer")
    suspend fun loginCustomer(@Body body: Map<String, @JvmSuppressWildcards Any>): BasicResponse

    @POST("api.php?action=create_booking")
    suspend fun createBooking(@Body body: Map<String, @JvmSuppressWildcards Any>): CreateBookingResponse

    @POST("api.php?action=submit_review")
    suspend fun submitReview(@Body body: Map<String, @JvmSuppressWildcards Any>): BasicResponse

    @POST("api.php?action=admin_claim_or_login")
    suspend fun adminClaimOrLogin(@Body body: Map<String, @JvmSuppressWildcards Any>): AdminAuthResponse

    @GET("api.php?action=admin_bookings")
    suspend fun adminBookings(
        @Header("Authorization") bearer: String,
        @Query("visitor_id") visitorId: String = ""
    ): AdminBookingsResponse

    @GET("api.php?action=admin_visitor_stats")
    suspend fun adminVisitorStats(
        @Header("Authorization") bearer: String,
        @Query("visitor_id") visitorId: String = ""
    ): AdminVisitorStatsResponse

    @POST("api.php?action=admin_dispatch_booking")
    suspend fun adminDispatchBooking(
        @Header("Authorization") bearer: String,
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): BasicResponse

    @POST("api.php?action=admin_update_booking_status")
    suspend fun adminUpdateBookingStatus(
        @Header("Authorization") bearer: String,
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): BasicResponse

    @POST("api.php?action=technician_booking_status")
    suspend fun technicianBookingStatus(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): BasicResponse

    @POST("api.php?action=technician_toggle_availability")
    suspend fun technicianToggleAvailability(
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): BasicResponse

    @POST("api.php?action=admin_save_worker")
    suspend fun adminSaveWorker(
        @Header("Authorization") bearer: String,
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): BasicResponse

    @POST("api.php?action=admin_toggle_availability")
    suspend fun adminToggleAvailability(
        @Header("Authorization") bearer: String,
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): BasicResponse

    @POST("api.php?action=admin_delete_worker")
    suspend fun adminDeleteWorker(
        @Header("Authorization") bearer: String,
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): BasicResponse

    @POST("api.php?action=admin_moderate_review")
    suspend fun adminModerateReview(
        @Header("Authorization") bearer: String,
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): BasicResponse

    @POST("api.php?action=admin_save_offer")
    suspend fun adminSaveOffer(
        @Header("Authorization") bearer: String,
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): BasicResponse

    @POST("api.php?action=create_salon_booking")
    suspend fun createSalonBooking(@Body body: Map<String, @JvmSuppressWildcards Any>): CreateBookingResponse

    @POST("api.php?action=salon_worker_update")
    suspend fun salonWorkerUpdate(@Body body: Map<String, @JvmSuppressWildcards Any>): BasicResponse

    @POST("api.php?action=salon_worker_booking_status")
    suspend fun salonWorkerBookingStatus(@Body body: Map<String, @JvmSuppressWildcards Any>): BasicResponse

    @POST("api.php?action=admin_save_salon_worker")
    suspend fun adminSaveSalonWorker(
        @Header("Authorization") bearer: String,
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): BasicResponse

    @POST("api.php?action=admin_delete_salon_worker")
    suspend fun adminDeleteSalonWorker(
        @Header("Authorization") bearer: String,
        @Body body: Map<String, @JvmSuppressWildcards Any>
    ): BasicResponse

    @POST("api.php?action=register_fcm_token")
    suspend fun registerFcmToken(@Body body: Map<String, @JvmSuppressWildcards Any>): BasicResponse

    @GET("api.php?action=poll_alerts")
    suspend fun pollAlerts(
        @Query("role") role: String,
        @Query("phone") phone: String,
        @Header("Authorization") bearer: String? = null,
        @Query("visitor_id") visitorId: String = ""
    ): PollAlertsResponse

    companion object {
        fun normalizeHttpsBaseUrl(rawUrl: String): String? {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return null
            val candidate = if (trimmed.endsWith("/")) trimmed else "$trimmed/"
            return try {
                val uri = URI(candidate)
                val host = uri.host?.lowercase() ?: return null
                if (uri.scheme?.lowercase() != "https") return null
                if (host == "localhost" || host == "127.0.0.1" || host.startsWith("10.") || host.startsWith("192.168.")) {
                    return null
                }
                candidate
            } catch (_: Exception) {
                null
            }
        }

        fun create(baseUrl: String): HostingerApiService? {
            val validUrl = normalizeHttpsBaseUrl(baseUrl) ?: return null
            val logger = HttpLoggingInterceptor().apply {
                level = if (com.example.BuildConfig.DEBUG) {
                    HttpLoggingInterceptor.Level.BASIC
                } else {
                    HttpLoggingInterceptor.Level.NONE
                }
            }
            val client = OkHttpClient.Builder()
                .addInterceptor(logger)
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build()
            val moshi = Moshi.Builder()
                .addLast(KotlinJsonAdapterFactory())
                .build()
            return Retrofit.Builder()
                .baseUrl(validUrl)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create(moshi))
                .build()
                .create(HostingerApiService::class.java)
        }
    }
}
