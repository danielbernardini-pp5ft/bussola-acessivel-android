package br.org.bussolaacessivel.storage

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [StationEntity::class, AntennaEntity::class, RepeaterEntity::class, SatelliteEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun stationDao(): StationDao
    abstract fun antennaDao(): AntennaDao
    abstract fun repeaterDao(): RepeaterDao
    abstract fun satelliteDao(): SatelliteDao

    companion object {
        const val NAME = "bussola.db"

        @Volatile
        private var instance: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    NAME
                ).build().also { instance = it }
            }

        /** Usado apenas em testes instrumentados para recriar o banco limpo. */
        fun resetForTests() {
            synchronized(this) {
                instance?.close()
                instance = null
            }
        }
    }
}
