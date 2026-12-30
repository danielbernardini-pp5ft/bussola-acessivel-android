package br.org.bussolaacessivel.satellites

import java.io.IOException
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/**
 * Cliente da CelesTrak (fonte pública de TLEs, HTTPS, sem autenticação).
 * Usa GROUP=amateur (satélites de radioamador) e CATNR para busca por NORAD.
 */
class CelestrakClient {

    companion object {
        const val BASE_URL = "https://celestrak.org/NORAD/elements/gp.php"
    }

    fun fetchAmateurTles(): List<Tle> = request("$BASE_URL?GROUP=amateur&FORMAT=TLE")

    fun fetchByNorad(noradId: Int): List<Tle> {
        require(noradId > 0) { "Número NORAD inválido." }
        return request("$BASE_URL?CATNR=$noradId&FORMAT=TLE")
    }

    private fun request(urlString: String): List<Tle> {
        val url = URL(urlString)
        if (url.protocol != "https") throw IOException("Conexão insegura recusada.")
        val connection = url.openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 20_000
            connection.instanceFollowRedirects = true
            connection.setRequestProperty("User-Agent", "BussolaAcessivel/1.0 (Android; radioamador)")
            connection.setRequestProperty("Accept", "text/plain")
            val code = connection.responseCode
            if (code != 200) {
                val detail = connection.errorStream?.use { it.readBytes().toString(Charsets.UTF_8) }?.trim().orEmpty()
                throw IOException("A CelesTrak respondeu com código $code" + if (detail.isNotEmpty()) ": $detail" else ".")
            }
            val body = connection.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
            if (body.contains("No GP data found", ignoreCase = true)) {
                throw IOException("Nenhum elemento orbital encontrado para a consulta.")
            }
            val tles = TleParser.parse(body)
            if (tles.isEmpty()) throw IOException("Resposta TLE vazia ou inválida.")
            return tles
        } finally {
            connection.disconnect()
        }
    }
}
