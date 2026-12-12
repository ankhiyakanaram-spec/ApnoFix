package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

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
    entities = [
        WorkerEntity::class,
        ReviewEntity::class,
        OfferEntity::class,
        BookingEntity::class,
        SalonWorkerEntity::class,
        SalonServiceItemEntity::class,
        SalonBookingEntity::class
    ],
    version = 3,
    exportSchema = false
)
@TypeConverters(ApnoFixConverters::class)
abstract class ApnoFixDatabase : RoomDatabase() {
    abstract fun dao(): ApnoFixDao

    companion object {
        @Volatile
        private var INSTANCE: ApnoFixDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS salon_workers (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        workerCode TEXT NOT NULL,
                        passcode TEXT NOT NULL,
                        shopName TEXT NOT NULL,
                        barberName TEXT NOT NULL,
                        villageArea TEXT NOT NULL,
                        phone TEXT NOT NULL,
                        availability TEXT NOT NULL,
                        openStartMinute INTEGER NOT NULL,
                        closeEndMinute INTEGER NOT NULL,
                        slotDurationMinutes INTEGER NOT NULL,
                        blockedSlotKeys TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS salon_services (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        salonWorkerId INTEGER NOT NULL,
                        name TEXT NOT NULL,
                        priceInr INTEGER NOT NULL,
                        durationMinutes INTEGER NOT NULL,
                        isActive INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS salon_bookings (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        salonWorkerId INTEGER NOT NULL,
                        salonWorkerName TEXT NOT NULL,
                        salonWorkerPhone TEXT NOT NULL,
                        customerName TEXT NOT NULL,
                        customerPhone TEXT NOT NULL,
                        customerAddress TEXT NOT NULL,
                        serviceNames TEXT NOT NULL,
                        totalPriceInr INTEGER NOT NULL,
                        dateKey TEXT NOT NULL,
                        slotStartMinute INTEGER NOT NULL,
                        slotLabel TEXT NOT NULL,
                        slotEpochMillis INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE salon_bookings ADD COLUMN durationMinutes INTEGER NOT NULL DEFAULT 20"
                )
            }
        }

        fun getInstance(context: Context): ApnoFixDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ApnoFixDatabase::class.java,
                    "apnofix_db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
