package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TripEntity::class,
        RefuelEntity::class,
        DiagnosticLogEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class OctaviaDatabase : RoomDatabase() {
    abstract fun tripDao(): TripDao
    abstract fun refuelDao(): RefuelDao
    abstract fun diagnosticDao(): DiagnosticDao

    companion object {
        @Volatile
        private var INSTANCE: OctaviaDatabase? = null

        fun getInstance(context: Context): OctaviaDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    OctaviaDatabase::class.java,
                    "octavia_data.db",
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
