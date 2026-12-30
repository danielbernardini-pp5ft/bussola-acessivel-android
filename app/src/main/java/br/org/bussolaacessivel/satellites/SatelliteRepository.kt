package br.org.bussolaacessivel.satellites

import br.org.bussolaacessivel.storage.SatelliteDao
import br.org.bussolaacessivel.storage.SatelliteEntity
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

sealed interface SatelliteResult {
    data class Success(val count: Int, val message: String) : SatelliteResult
    data class Error(val message: String) : SatelliteResult
}

/**
 * Repositório de satélites: TLEs em cache local (Room) + atualização pela CelesTrak.
 * Quando offline, os últimos dados disponíveis continuam utilizáveis com indicação da idade.
 */
class SatelliteRepository(
    private val dao: SatelliteDao,
    private val client: CelestrakClient = CelestrakClient(),
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    val satellites: Flow<List<SatelliteEntity>> = dao.observeAll()

    suspend fun get(noradId: Int): SatelliteEntity? = dao.getById(noradId)

    /** Baixa o grupo de satélites de radioamador da CelesTrak e atualiza o cache. */
    suspend fun refreshAmateurGroup(): SatelliteResult = withContext(io) {
        try {
            val tles = client.fetchAmateurTles()
            val now = System.currentTimeMillis()
            val entities = tles.mapNotNull { tle ->
                val el = TleParser.parseElements(tle) ?: return@mapNotNull null
                SatelliteEntity(
                    noradId = tle.noradId,
                    name = tle.name.trim(),
                    line1 = tle.line1,
                    line2 = tle.line2,
                    epochMillis = el.epochMillis,
                    fetchedAtMillis = now,
                    source = "CelesTrak"
                )
            }
            if (entities.isEmpty()) return@withContext SatelliteResult.Error("Nenhum elemento orbital válido foi recebido da CelesTrak.")
            dao.upsertAll(entities)
            SatelliteResult.Success(entities.size, "${entities.size} satélites atualizados.")
        } catch (e: Exception) {
            SatelliteResult.Error(
                "Não foi possível atualizar os elementos orbitais: ${e.message ?: "sem conexão"}. " +
                    "Os dados já salvos continuam disponíveis, com a idade indicada."
            )
        }
    }

    /** Busca um satélite pelo número NORAD na CelesTrak e salva no cache. */
    suspend fun addByNorad(noradId: Int): SatelliteResult = withContext(io) {
        try {
            val tles = client.fetchByNorad(noradId)
            val tle = tles.firstOrNull { it.noradId == noradId } ?: tles.firstOrNull()
                ?: return@withContext SatelliteResult.Error("Satélite $noradId não encontrado.")
            val el = TleParser.parseElements(tle) ?: return@withContext SatelliteResult.Error("TLE recebido é inválido.")
            val now = System.currentTimeMillis()
            dao.upsertAll(listOf(SatelliteEntity(tle.noradId, tle.name.trim(), tle.line1, tle.line2, el.epochMillis, now, "CelesTrak")))
            SatelliteResult.Success(1, "${tle.name.trim()} adicionado.")
        } catch (e: Exception) {
            SatelliteResult.Error("Não foi possível buscar o satélite: ${e.message ?: "sem conexão"}")
        }
    }

    /** Adiciona um satélite a partir de TLE digitado/colado pelo usuário. */
    suspend fun addManualTle(text: String): SatelliteResult = withContext(io) {
        val tles = TleParser.parse(text)
        if (tles.isEmpty()) {
            return@withContext SatelliteResult.Error("TLE inválido. Informe o nome (opcional), a linha 1 e a linha 2 no formato NORAD, com 69 colunas e checksum correto.")
        }
        val now = System.currentTimeMillis()
        val entities = tles.mapNotNull { tle ->
            val el = TleParser.parseElements(tle) ?: return@mapNotNull null
            SatelliteEntity(tle.noradId, tle.name.trim(), tle.line1, tle.line2, el.epochMillis, now, "Manual")
        }
        if (entities.isEmpty()) return@withContext SatelliteResult.Error("TLE inválido.")
        dao.upsertAll(entities)
        SatelliteResult.Success(entities.size, "${entities.size} TLE adicionado(s).")
    }

    suspend fun delete(noradId: Int) = dao.deleteById(noradId)

    /** Cria o modelo SGP4 para o satélite, ou null se o TLE for inválido. */
    fun modelFor(entity: SatelliteEntity): Sgp4Model? =
        TleParser.parseElements(entity.toTle())?.let { Sgp4Model(it) }
}
