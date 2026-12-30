package br.org.bussolaacessivel.storage

import kotlinx.coroutines.flow.Flow

/** Acesso local às estações de radioamador (offline). */
class StationRepository(private val dao: StationDao) {
    val stations: Flow<List<StationEntity>> = dao.observeAll()
    suspend fun getById(id: Long): StationEntity? = dao.getById(id)
    suspend fun save(station: StationEntity): Long =
        if (station.id == 0L) dao.insert(station) else { dao.update(station); station.id }
    suspend fun delete(station: StationEntity) = dao.delete(station)
}

/** Acesso local às antenas (offline). */
class AntennaRepository(private val dao: AntennaDao) {
    val antennas: Flow<List<AntennaEntity>> = dao.observeAll()
    suspend fun getById(id: Long): AntennaEntity? = dao.getById(id)
    suspend fun save(antenna: AntennaEntity): Long =
        if (antenna.id == 0L) dao.insert(antenna) else { dao.update(antenna); antenna.id }
    suspend fun delete(antenna: AntennaEntity) = dao.delete(antenna)
}

/** Acesso local às repetidoras (offline). */
class RepeaterRepository(private val dao: RepeaterDao) {
    val repeaters: Flow<List<RepeaterEntity>> = dao.observeAll()
    suspend fun getById(id: Long): RepeaterEntity? = dao.getById(id)
    suspend fun save(repeater: RepeaterEntity): Long =
        if (repeater.id == 0L) dao.insert(repeater) else { dao.update(repeater); repeater.id }
    suspend fun delete(repeater: RepeaterEntity) = dao.delete(repeater)
}
