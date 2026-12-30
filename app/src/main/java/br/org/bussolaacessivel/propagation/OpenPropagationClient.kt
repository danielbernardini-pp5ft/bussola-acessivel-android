package br.org.bussolaacessivel.propagation

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.URL
import java.net.URLEncoder
import javax.net.ssl.HttpsURLConnection

/** Estado da camada de propagação. */
sealed interface PropagationStatus {
    data object NotConfigured : PropagationStatus
    data class Available(val detail: String) : PropagationStatus
    data class Unavailable(val reason: String) : PropagationStatus
}

data class PropagationStation(
    val callsign: String,
    val locator: String? = null,
    val name: String? = null,
    val bearingDeg: Double? = null,
    val distanceKm: Double? = null
)

data class PropagationPathInfo(
    val fromLocator: String,
    val toLocator: String,
    val band: String,
    val distanceKm: Double? = null,
    val geographicAzimuthDeg: Double? = null,
    val mode: String? = null,
    val reliabilityPercent: Double? = null,
    val note: String = "Azimute geográfico não é a direção efetiva de propagação."
)

/**
 * Contrato independente da camada de propagação (OpenPropagation).
 * Nenhum módulo do aplicativo depende de uma implementação concreta:
 * a interface é isolada e pode ser trocada ou desativada sem afetar bússola,
 * radioamador, antenas, repetidoras ou satélites.
 */
interface PropagationProvider {
    val displayName: String
    suspend fun checkStatus(): PropagationStatus
    suspend fun searchStations(query: String): Result<List<PropagationStation>>
    suspend fun pathInfo(fromLocator: String, toLocator: String, band: String): Result<PropagationPathInfo>
}

// ------------------------- DTOs (contrato provisório documentado) -------------------------

@Serializable
data class OpenPropagationHealthDto(
    val status: String = "ok",
    val service: String? = null,
    val version: String? = null
)

@Serializable
data class OpenPropagationStationDto(
    val callsign: String,
    val locator: String? = null,
    val name: String? = null,
    @SerialName("bearing_deg") val bearingDeg: Double? = null,
    @SerialName("distance_km") val distanceKm: Double? = null
)

@Serializable
data class OpenPropagationPathDto(
    @SerialName("from_locator") val fromLocator: String? = null,
    @SerialName("to_locator") val toLocator: String? = null,
    val band: String? = null,
    @SerialName("distance_km") val distanceKm: Double? = null,
    @SerialName("azimuth_deg") val geographicAzimuthDeg: Double? = null,
    val mode: String? = null,
    @SerialName("reliability_percent") val reliabilityPercent: Double? = null
)

/**
 * Cliente HTTP opcional para um serviço OpenPropagation.
 *
 * Não há serviço OpenPropagation público com endereço e contrato estáveis conhecidos
 * no momento do desenvolvimento. Por isso:
 * - o cliente só é ativado quando o usuário informa uma URL base HTTPS em Configurações;
 * - o contrato de endpoints abaixo é PROVISÓRIO e está isolado neste arquivo:
 *     GET {base}/health
 *     GET {base}/stations?q={consulta}
 *     GET {base}/path?from={locator}&to={locator}&band={banda}
 * - qualquer falha retorna erro sem afetar o restante do aplicativo;
 * - nenhuma dependência externa rígida é usada (apenas HTTPS/JSON padrão).
 */
class OpenPropagationClient(
    private val baseUrl: String,
    private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true; explicitNulls = false },
    private val io: CoroutineDispatcher = Dispatchers.IO
) : PropagationProvider {

    override val displayName: String = "OpenPropagation"

    private fun validatedBase(): String? {
        val trimmed = baseUrl.trim().trimEnd('/')
        if (trimmed.isEmpty()) return null
        val url = runCatching { URL(trimmed) }.getOrNull() ?: return null
        if (url.protocol != "https" || url.host.isBlank()) return null
        return trimmed
    }

    val isConfigured: Boolean get() = validatedBase() != null

    override suspend fun checkStatus(): PropagationStatus = withContext(io) {
        val base = validatedBase() ?: return@withContext PropagationStatus.NotConfigured
        try {
            val body = httpGet("$base/health")
            val dto = runCatching { json.decodeFromString<OpenPropagationHealthDto>(body) }.getOrNull()
            val detail = listOfNotNull(dto?.service, dto?.version).joinToString(" ").trim()
            PropagationStatus.Available(detail.ifEmpty { "Serviço respondeu corretamente." })
        } catch (e: Exception) {
            PropagationStatus.Unavailable(e.message ?: "Sem resposta do serviço.")
        }
    }

    override suspend fun searchStations(query: String): Result<List<PropagationStation>> = withContext(io) {
        runCatching {
            val base = validatedBase() ?: throw IOException("Serviço OpenPropagation não configurado.")
            val body = httpGet("$base/stations?q=${encode(query)}")
            val dtos = json.decodeFromString<List<OpenPropagationStationDto>>(body)
            dtos.map {
                PropagationStation(it.callsign, it.locator, it.name, it.bearingDeg, it.distanceKm)
            }
        }
    }

    override suspend fun pathInfo(fromLocator: String, toLocator: String, band: String): Result<PropagationPathInfo> =
        withContext(io) {
            runCatching {
                val base = validatedBase() ?: throw IOException("Serviço OpenPropagation não configurado.")
                val body = httpGet("$base/path?from=${encode(fromLocator)}&to=${encode(toLocator)}&band=${encode(band)}")
                val dto = json.decodeFromString<OpenPropagationPathDto>(body)
                PropagationPathInfo(
                    fromLocator = dto.fromLocator ?: fromLocator,
                    toLocator = dto.toLocator ?: toLocator,
                    band = dto.band ?: band,
                    distanceKm = dto.distanceKm,
                    geographicAzimuthDeg = dto.geographicAzimuthDeg,
                    mode = dto.mode,
                    reliabilityPercent = dto.reliabilityPercent
                )
            }
        }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun httpGet(urlString: String): String {
        val url = URL(urlString)
        if (url.protocol != "https") throw IOException("Conexão insegura recusada.")
        val connection = url.openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = 10_000
            connection.readTimeout = 15_000
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("Accept", "application/json")
            connection.setRequestProperty("User-Agent", "BussolaAcessivel (Android; OpenPropagation)")
            val code = connection.responseCode
            if (code != 200) throw IOException("O serviço respondeu com código $code.")
            return connection.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
        } finally {
            connection.disconnect()
        }
    }
}
