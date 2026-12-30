package br.org.bussolaacessivel.updates

import br.org.bussolaacessivel.BuildConfig
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.URL
import javax.net.ssl.HttpsURLConnection

@Serializable
data class GhAsset(
    val name: String,
    val browser_download_url: String,
    val size: Long = 0,
    val digest: String? = null
)

@Serializable
data class GhRelease(
    val tag_name: String,
    val name: String? = null,
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val published_at: String? = null,
    val html_url: String? = null,
    val assets: List<GhAsset> = emptyList()
)

/** Informação de uma atualização publicada no GitHub Releases, com APK e hash SHA-256 verificados. */
data class UpdateInfo(
    val version: AppVersion,
    val versionName: String,
    val releaseNotes: String,
    val publishedAt: String?,
    val releaseUrl: String?,
    val apkUrl: String,
    val apkName: String,
    val apkSizeBytes: Long,
    val apkSha256: String,
    val checksumSource: String
)

class ReleaseFetchException(message: String) : Exception(message)

/**
 * Consulta a API oficial do GitHub (releases/latest) e localiza o APK e o hash SHA-256.
 * Segurança:
 * - Somente HTTPS e hosts do GitHub são aceitos.
 * - O hash SHA-256 é obrigatório (asset SHA256SUMS.txt ou digest "sha256:" da API).
 * - O aplicativo nunca executa código da release; apenas baixa o APK e o entrega ao instalador.
 */
class GitHubReleasesClient(
    private val json: Json = Json { ignoreUnknownKeys = true; isLenient = true }
) {
    companion object {
        private val ALLOWED_HOSTS = setOf(
            "api.github.com", "github.com", "objects.githubusercontent.com", "release-assets.githubusercontent.com"
        )
        private val SHA256_REGEX = Regex("^[a-f0-9]{64}$")
    }

    fun fetchLatestRelease(owner: String, repo: String): Result<UpdateInfo> = runCatching {
        val apiUrl = "https://api.github.com/repos/$owner/$repo/releases/latest"
        val (code, body) = httpGet(apiUrl, accept = "application/vnd.github+json")
        when (code) {
            200 -> Unit
            404 -> throw ReleaseFetchException("Nenhuma versão estável foi publicada neste repositório.")
            403, 429 -> throw ReleaseFetchException("Limite de consultas à API do GitHub atingido. Tente novamente mais tarde.")
            else -> throw ReleaseFetchException("A API do GitHub respondeu com código $code.")
        }
        val release = json.decodeFromString<GhRelease>(body)
        if (release.draft || release.prerelease) throw ReleaseFetchException("A versão mais recente não é estável.")
        val version = AppVersion.parse(release.tag_name)
            ?: throw ReleaseFetchException("Tag de versão inválida: ${release.tag_name}")
        val apk = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
            ?: throw ReleaseFetchException("A versão publicada não contém um APK.")

        var sha256: String? = null
        var source = ""
        val sumsAsset = release.assets.firstOrNull {
            it.name.equals("SHA256SUMS.txt", ignoreCase = true) || it.name.equals("sha256sums.txt", ignoreCase = true)
        }
        if (sumsAsset != null) {
            runCatching {
                val (sCode, sBody) = httpGet(sumsAsset.browser_download_url, accept = "text/plain")
                if (sCode == 200) {
                    val line = sBody.lineSequence().map { it.trim() }.firstOrNull { it.contains(apk.name) }
                    val hash = line?.let { Regex("([a-fA-F0-9]{64})").find(it)?.groupValues?.get(1) }
                    if (hash != null) {
                        sha256 = hash.lowercase()
                        source = "SHA256SUMS.txt"
                    }
                }
            }
        }
        if (sha256 == null) {
            val digest = apk.digest
            if (!digest.isNullOrBlank() && digest.startsWith("sha256:")) {
                sha256 = digest.removePrefix("sha256:").lowercase()
                source = "API do GitHub"
            }
        }
        val finalSha = sha256
        if (finalSha == null || !SHA256_REGEX.matches(finalSha)) {
            throw ReleaseFetchException("A versão publicada não informa o hash SHA-256 do APK. Atualização recusada por segurança.")
        }
        if (!apk.browser_download_url.startsWith("https://", ignoreCase = true)) {
            throw ReleaseFetchException("Endereço de download inseguro.")
        }
        UpdateInfo(
            version = version,
            versionName = version.toString(),
            releaseNotes = release.body?.trim().orEmpty().ifEmpty { "Sem notas de versão." },
            publishedAt = release.published_at,
            releaseUrl = release.html_url,
            apkUrl = apk.browser_download_url,
            apkName = apk.name,
            apkSizeBytes = apk.size,
            apkSha256 = finalSha,
            checksumSource = source
        )
    }

    private fun httpGet(urlString: String, accept: String, maxRedirects: Int = 5): Pair<Int, String> {
        var current = URL(urlString)
        repeat(maxRedirects + 1) {
            if (current.protocol != "https") throw ReleaseFetchException("Conexão insegura recusada.")
            if (current.host !in ALLOWED_HOSTS) throw ReleaseFetchException("Origem não permitida: ${current.host}")
            val conn = current.openConnection() as HttpsURLConnection
            try {
                conn.connectTimeout = 15_000
                conn.readTimeout = 20_000
                conn.instanceFollowRedirects = false
                conn.setRequestProperty("Accept", accept)
                conn.setRequestProperty("User-Agent", "BussolaAcessivel/${BuildConfig.VERSION_NAME} (Android)")
                if (accept == "application/vnd.github+json") {
                    conn.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
                }
                val code = conn.responseCode
                if (code in setOf(301, 302, 303, 307, 308)) {
                    val location = conn.getHeaderField("Location")
                        ?: throw ReleaseFetchException("Redirecionamento sem destino.")
                    current = URL(current, location)
                } else {
                    val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                    val body = stream?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
                    return code to body
                }
            } finally {
                conn.disconnect()
            }
        }
        throw ReleaseFetchException("Muitos redirecionamentos.")
    }

    /** Utilizado pelo gerenciador de download para validar cada salto de redirecionamento. */
    internal fun isAllowedUrl(url: URL): Boolean =
        url.protocol == "https" && url.host in ALLOWED_HOSTS

    internal fun readErrorBody(e: Exception): String = e.message ?: "Erro de rede"
}

