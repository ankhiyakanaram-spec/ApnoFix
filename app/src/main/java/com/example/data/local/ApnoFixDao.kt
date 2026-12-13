package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ApnoFixDao {

    // Workers
    @Query("SELECT * FROM workers ORDER BY CASE availability WHEN 'AVAILABLE' THEN 0 WHEN 'BUSY' THEN 1 ELSE 2 END, rating DESC, id ASC")
    fun observeAllWorkers(): Flow<List<WorkerEntity>>

    @Query("SELECT * FROM workers WHERE id = :id LIMIT 1")
    suspend fun getWorkerById(id: Int): WorkerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorker(worker: WorkerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkers(workers: List<WorkerEntity>)

    @Update
    suspend fun updateWorker(worker: WorkerEntity)

    @Query("UPDATE workers SET availability = :availability WHERE id = :workerId")
    suspend fun updateWorkerAvailability(workerId: Int, availability: WorkerAvailability)

    @Query("DELETE FROM workers WHERE id = :workerId")
    suspend fun deleteWorker(workerId: Int)

    @Query("SELECT * FROM workers ORDER BY id ASC")
    suspend fun getAllWorkersSync(): List<WorkerEntity>

    @Query("DELETE FROM workers")
    suspend fun deleteAllWorkers()

    @Transaction
    suspend fun replaceAllWorkers(workers: List<WorkerEntity>) {
        deleteAllWorkers()
        insertWorkers(workers)
    }

    @Query("SELECT COUNT(*) FROM workers")
    suspend fun countWorkers(): Int

    // Reviews
    @Query("SELECT * FROM reviews ORDER BY createdAtMillis DESC")
    fun observeAllReviews(): Flow<List<ReviewEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReview(review: ReviewEntity): Long

    @Query("SELECT * FROM reviews ORDER BY id ASC")
    suspend fun getAllReviewsSync(): List<ReviewEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReviews(reviews: List<ReviewEntity>)

    @Query("UPDATE reviews SET isVisible = :isVisible, adminReply = :adminReply WHERE id = :reviewId")
    suspend fun moderateReview(reviewId: Int, isVisible: Boolean, adminReply: String?)

    @Query("DELETE FROM reviews WHERE id = :reviewId")
    suspend fun deleteReview(reviewId: Int)

    @Query("SELECT COALESCE(AVG(rating), 5.0) FROM reviews WHERE workerId = :workerId AND isVisible = 1")
    suspend fun getAverageRatingForWorker(workerId: Int): Double

    @Query("SELECT COUNT(*) FROM reviews WHERE workerId = :workerId AND isVisible = 1")
    suspend fun getVisibleReviewCountForWorker(workerId: Int): Int

    @Query("UPDATE workers SET rating = :rating, reviewCount = :count WHERE id = :workerId")
    suspend fun updateWorkerRatingStats(workerId: Int, rating: Double, count: Int)

    // Offers (id = 1: Home Services, id = 2: Hair Salon)
    @Query("SELECT * FROM offers WHERE id = 1 LIMIT 1")
    fun observeOffer(): Flow<OfferEntity?>

    @Query("SELECT * FROM offers WHERE id = 1 LIMIT 1")
    suspend fun getOfferSync(): OfferEntity?

    @Query("SELECT * FROM offers WHERE id = 2 LIMIT 1")
    fun observeSalonOffer(): Flow<OfferEntity?>

    @Query("SELECT * FROM offers WHERE id = 2 LIMIT 1")
    suspend fun getSalonOfferSync(): OfferEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveOffer(offer: OfferEntity)

    // Bookings
    @Query("SELECT * FROM bookings ORDER BY createdAtMillis DESC")
    fun observeAllBookings(): Flow<List<BookingEntity>>

    @Query("SELECT * FROM bookings WHERE customerPhone = :phone ORDER BY createdAtMillis DESC")
    fun observeCustomerBookings(phone: String): Flow<List<BookingEntity>>

    @Query("SELECT COUNT(*) FROM bookings WHERE customerPhone = :phone AND status != 'CANCELLED'")
    suspend fun countActiveBookingsForPhone(phone: String): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBooking(booking: BookingEntity): Long

    @Query("SELECT * FROM bookings ORDER BY id ASC")
    suspend fun getAllBookingsSync(): List<BookingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookings(bookings: List<BookingEntity>)

    @Query("DELETE FROM bookings WHERE id = :bookingId")
    suspend fun deleteBookingById(bookingId: Int)

    @Query("UPDATE bookings SET status = :status WHERE id = :bookingId")
    suspend fun updateBookingStatus(bookingId: Int, status: BookingStatus)

    @Query("SELECT * FROM bookings WHERE id = :bookingId LIMIT 1")
    suspend fun getBookingById(bookingId: Int): BookingEntity?

    // Hair Salon Workers
    @Query("SELECT * FROM salon_workers ORDER BY CASE availability WHEN 'AVAILABLE' THEN 0 WHEN 'BUSY' THEN 1 ELSE 2 END, id ASC")
    fun observeAllSalonWorkers(): Flow<List<SalonWorkerEntity>>

    @Query("SELECT COUNT(*) FROM salon_workers")
    suspend fun countSalonWorkers(): Int

    @Query("SELECT * FROM salon_workers WHERE id = :id LIMIT 1")
    suspend fun getSalonWorkerById(id: Int): SalonWorkerEntity?

    @Query("SELECT * FROM salon_workers ORDER BY id ASC")
    suspend fun getAllSalonWorkersSync(): List<SalonWorkerEntity>

    @Query("SELECT * FROM salon_workers WHERE UPPER(workerCode) = UPPER(:code) AND passcode = :passcode LIMIT 1")
    suspend fun authenticateSalonWorker(code: String, passcode: String): SalonWorkerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSalonWorker(worker: SalonWorkerEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSalonWorkers(workers: List<SalonWorkerEntity>)

    @Query("DELETE FROM salon_workers WHERE id = :id")
    suspend fun deleteSalonWorker(id: Int)

    @Query("DELETE FROM salon_workers")
    suspend fun deleteAllSalonWorkers()

    @Transaction
    suspend fun replaceAllSalonWorkers(workers: List<SalonWorkerEntity>) {
        deleteAllSalonWorkers()
        insertSalonWorkers(workers)
    }

    @Query("UPDATE salon_workers SET availability = :availability WHERE id = :workerId")
    suspend fun updateSalonWorkerAvailability(workerId: Int, availability: WorkerAvailability)

    @Query("UPDATE salon_workers SET openStartMinute = :openMin, closeEndMinute = :closeMin, slotDurationMinutes = :slotMin, blockedSlotKeys = :blockedKeys WHERE id = :workerId")
    suspend fun updateSalonWorkerSchedule(workerId: Int, openMin: Int, closeMin: Int, slotMin: Int, blockedKeys: String)

    // Hair Salon Services & Fixed Prices
    @Query("SELECT * FROM salon_services ORDER BY id ASC")
    fun observeAllSalonServices(): Flow<List<SalonServiceItemEntity>>

    @Query("SELECT * FROM salon_services ORDER BY id ASC")
    suspend fun getAllSalonServicesSync(): List<SalonServiceItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSalonService(item: SalonServiceItemEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSalonServices(items: List<SalonServiceItemEntity>)

    @Query("DELETE FROM salon_services WHERE id = :id")
    suspend fun deleteSalonService(id: Int)

    @Query("DELETE FROM salon_services")
    suspend fun deleteAllSalonServices()

    @Transaction
    suspend fun replaceAllSalonServices(items: List<SalonServiceItemEntity>) {
        deleteAllSalonServices()
        insertSalonServices(items)
    }

    // Hair Salon Slot Bookings
    @Query("SELECT * FROM salon_bookings ORDER BY slotEpochMillis DESC, id DESC")
    fun observeAllSalonBookings(): Flow<List<SalonBookingEntity>>

    @Query("SELECT * FROM salon_bookings ORDER BY id ASC")
    suspend fun getAllSalonBookingsSync(): List<SalonBookingEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSalonBookings(bookings: List<SalonBookingEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSalonBooking(booking: SalonBookingEntity): Long

    @Query("SELECT * FROM salon_bookings WHERE id = :bookingId LIMIT 1")
    suspend fun getSalonBookingById(bookingId: Int): SalonBookingEntity?

    @Query("DELETE FROM salon_bookings WHERE id = :bookingId")
    suspend fun deleteSalonBookingById(bookingId: Int)

    @Query("UPDATE salon_bookings SET status = :status WHERE id = :bookingId")
    suspend fun updateSalonBookingStatus(bookingId: Int, status: BookingStatus)

    @Query("SELECT COUNT(*) FROM salon_bookings WHERE salonWorkerId = :workerId AND dateKey = :dateKey AND slotStartMinute = :slotStartMinute AND status != 'CANCELLED'")
    suspend fun countActiveBookingsForSlot(workerId: Int, dateKey: String, slotStartMinute: Int): Int

    @Query("SELECT * FROM salon_bookings WHERE salonWorkerId = :workerId AND dateKey = :dateKey AND status != 'CANCELLED'")
    suspend fun getActiveSalonBookingsForDate(workerId: Int, dateKey: String): List<SalonBookingEntity>
}
