package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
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

    @Query("SELECT COUNT(*) FROM workers")
    suspend fun countWorkers(): Int

    // Reviews
    @Query("SELECT * FROM reviews ORDER BY createdAtMillis DESC")
    fun observeAllReviews(): Flow<List<ReviewEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReview(review: ReviewEntity): Long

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

    // Offers
    @Query("SELECT * FROM offers WHERE id = 1 LIMIT 1")
    fun observeOffer(): Flow<OfferEntity?>

    @Query("SELECT * FROM offers WHERE id = 1 LIMIT 1")
    suspend fun getOfferSync(): OfferEntity?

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

    @Query("UPDATE bookings SET status = :status WHERE id = :bookingId")
    suspend fun updateBookingStatus(bookingId: Int, status: BookingStatus)

    @Query("SELECT * FROM bookings WHERE id = :bookingId LIMIT 1")
    suspend fun getBookingById(bookingId: Int): BookingEntity?
}
