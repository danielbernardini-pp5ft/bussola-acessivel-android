package br.org.bussolaacessivel.storage

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface StationDao {
    @Query("SELECT * FROM stations ORDER BY callsign COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<StationEntity>>

    @Query("SELECT * FROM stations WHERE id = :id")
    suspend fun getById(id: Long): StationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(station: StationEntity): Long

    @Update
    suspend fun update(station: StationEntity)

    @Delete
    suspend fun delete(station: StationEntity)

    @Query("DELETE FROM stations")
    suspend fun deleteAll()
}

@Dao
interface AntennaDao {
    @Query("SELECT * FROM antennas ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<AntennaEntity>>

    @Query("SELECT * FROM antennas WHERE id = :id")
    suspend fun getById(id: Long): AntennaEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(antenna: AntennaEntity): Long

    @Update
    suspend fun update(antenna: AntennaEntity)

    @Delete
    suspend fun delete(antenna: AntennaEntity)
}

@Dao
interface RepeaterDao {
    @Query("SELECT * FROM repeaters ORDER BY callsign COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<RepeaterEntity>>

    @Query("SELECT * FROM repeaters WHERE id = :id")
    suspend fun getById(id: Long): RepeaterEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(repeater: RepeaterEntity): Long

    @Update
    suspend fun update(repeater: RepeaterEntity)

    @Delete
    suspend fun delete(repeater: RepeaterEntity)
}

@Dao
interface SatelliteDao {
    @Query("SELECT * FROM satellites ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<SatelliteEntity>>

    @Query("SELECT * FROM satellites WHERE noradId = :noradId")
    suspend fun getById(noradId: Int): SatelliteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(satellites: List<SatelliteEntity>)

    @Query("DELETE FROM satellites WHERE noradId = :noradId")
    suspend fun deleteById(noradId: Int)
}
