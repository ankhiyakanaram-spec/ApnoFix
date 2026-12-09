package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class ApnoFixConverters {
    @TypeConverter
    fun fromCategory(value: ServiceCategory): String = value.name

    @TypeConverter
    fun toCategory(value: String): ServiceCategory =
        ServiceCategory.entries.firstOrNull { it.name == value } ?: ServiceCategory.ELECTRICIAN

    @TypeConverter
    fun fromAvailability(value: WorkerAvailability): String = value.name

    @TypeConverter
    fun toAvailability(value: String): WorkerAvailability =
        WorkerAvailability.entries.firstOrNull { it.name == value } ?: WorkerAvailability.AVAILABLE

    @TypeConverter
    fun fromBookingStatus(value: BookingStatus): String = value.name

    @TypeConverter
    fun toBookingStatus(value: String): BookingStatus =
        BookingStatus.entries.firstOrNull { it.name == value } ?: BookingStatus.PENDING
}

@Database(
    entities = [WorkerEntity::class, ReviewEntity::class, OfferEntity::class, BookingEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(ApnoFixConverters::class)
abstract class ApnoFixDatabase : RoomDatabase() {
    abstract fun dao(): ApnoFixDao

    companion object {
        @Volatile
        private var INSTANCE: ApnoFixDatabase? = null

        fun getInstance(context: Context): ApnoFixDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ApnoFixDatabase::class.java,
                    "apnofix_db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
