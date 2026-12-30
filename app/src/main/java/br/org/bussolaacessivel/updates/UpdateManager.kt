package br.org.bussolaacessivel.updates

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import br.org.bussolaacessivel.BuildConfig
import br.org.bussolaacessivel.storage.SettingsRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URL
import java.security.MessageDigest
import javax.net.ssl.HttpsURLConnection

sealed interface UpdateCheckOutcome {
    data class Available(val info: UpdateInfo, val ignored: Boolean) : UpdateCheckOutcome
    data class UpToDate(val currentVersion: String) : UpdateCheckOutcome
    data class Failed(val message: String) : UpdateCheckOutcome
    data class Skipped(val message: String) : UpdateCheckOutcome
}

sealed interface ApkVerification {
    data class Valid(val versionCode: Long, val versionName: String) : ApkVerification
    data class Invalid(val reason: String) : ApkVerification
}

sealed interface DownloadOutcome {
    data class Ready(
        val file: File,
        val info: UpdateInfo,
        val apkVersionCode: Long,
        val apkVersionName: String
    ) : DownloadOutcome
    data class Failed(val message: String) : DownloadOutcome
}

/**
 * Verifica, baixa e valida atualizações do GitHub Releases.
 *
 * Segurança:
 * - HTTPS obrigatório, somente hosts do GitHub.
 * - Hash SHA-256 obrigatório e conferido durante o download.
 * - APK inspecionado com PackageManager: pacote, versão maior, minSdk compatível
 *   e a MESMA assinatura digital do aplicativo instalado.
 * - Instalação somente pelo instalador oficial do Android, com confirmação do usuário.
 *   Nunca há instalação silenciosa, root ou execução de código recebido.
 */
class UpdateManager(
    private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val releasesClient: GitHubReleasesClient = GitHubReleasesClient(),
    private val io: CoroutineDispatcher = Dispatchers.IO
) {
    companion object {
        const val MIN_INTERVAL_BETWEEN_CHECKS_MS = 60_000L
        private val ALLOWED_HOSTS = setOf(
            "api.github.com", "github.com", "objects.githubusercontent.com", "release-assets.githubusercontent.com"
        )
    }

    val currentVersionName: String get() = BuildConfig.VERSION_NAME
    val currentVersionCode: Long get() = BuildConfig.VERSION_CODE.toLong()

    /**
     * Consulta a última versão estável.
     * @param force true para a verificação manual (respeita o intervalo mínimo de 1 minuto entre consultas).
     *              false para a verificação automática (respeita o intervalo configurado e a opção de desativar).
     */
    suspend fun checkForUpdate(force: Boolean): UpdateCheckOutcome = withContext(io) {
        val settings = settingsRepository.current()
        val now = System.currentTimeMillis()
        val last = settings.lastUpdateCheckMillis

        if (!force && !settings.updateAutoCheck) {
            return@withContext UpdateCheckOutcome.Skipped("Verificação automática desativada.")
        }
        if (!force && last != null && now - last < settings.updateIntervalHours * 3_600_000L) {
            return@withContext UpdateCheckOutcome.Skipped("Verificação automática em dia.")
        }
        if (last != null && now - last < MIN_INTERVAL_BETWEEN_CHECKS_MS) {
            return@withContext UpdateCheckOutcome.Skipped(
                "A última verificação foi feita há menos de um minuto. Aguarde para consultar novamente."
            )
        }

        val result = releasesClient.fetchLatestRelease(BuildConfig.GITHUB_OWNER, BuildConfig.GITHUB_REPO)
        result.fold(
            onSuccess = { info ->
                settingsRepository.setLastUpdateCheck(now, info.versionName, info.releaseUrl, info.releaseNotes)
                val current = AppVersion.parse(currentVersionName)
                if (current != null && info.version > current) {
                    UpdateCheckOutcome.Available(info, ignored = info.versionName == settings.ignoredVersion)
                } else {
                    UpdateCheckOutcome.UpToDate(currentVersionName)
                }
            },
            onFailure = { error ->
                settingsRepository.setLastUpdateCheck(
                    now, settings.lastKnownLatestVersion, settings.lastKnownReleaseUrl, settings.lastKnownReleaseNotes
                )
                UpdateCheckOutcome.Failed(error.message ?: "Falha ao verificar atualizações.")
            }
        )
    }

    /**
     * Baixa o APK via HTTPS, calcula e compara o SHA-256 e valida o pacote/assinatura.
     * @param onProgress progresso de 0 a 100 (ou -1 quando o tamanho é desconhecido)
     */
    suspend fun downloadAndVerify(info: UpdateInfo, onProgress: (Int) -> Unit = {}): DownloadOutcome =
        withContext(io) {
            val dir = File(context.cacheDir, "updates")
            if (!dir.exists() && !dir.mkdirs()) {
                return@withContext DownloadOutcome.Failed("Não foi possível criar a pasta de atualizações.")
            }
            dir.listFiles()?.forEach { file ->
                if (file.isFile && file.name.endsWith(".apk") && file.name != "update-${safeName(info.versionName)}.apk") {
                    file.delete()
                }
            }
            val target = File(dir, "update-${safeName(info.versionName)}.apk")
            if (target.exists()) target.delete()

            try {
                val actualSha = downloadToFile(info, target, onProgress)
                if (!actualSha.equals(info.apkSha256, ignoreCase = true)) {
                    target.delete()
                    return@withContext DownloadOutcome.Failed(
                        "O hash SHA-256 do arquivo baixado não corresponde ao esperado. " +
                            "O download foi descartado por segurança."
                    )
                }
                when (val verification = verifyApk(target)) {
                    is ApkVerification.Valid -> DownloadOutcome.Ready(
                        target, info, verification.versionCode, verification.versionName
                    )
                    is ApkVerification.Invalid -> {
                        target.delete()
                        DownloadOutcome.Failed(verification.reason)
                    }
                }
            } catch (e: Exception) {
                target.delete()
                DownloadOutcome.Failed("Falha no download: ${e.message ?: "erro desconhecido"}")
            }
        }

    private fun safeName(version: String): String = version.replace(Regex("[^A-Za-z0-9._-]"), "_")

    private fun downloadToFile(info: UpdateInfo, target: File, onProgress: (Int) -> Unit): String {
        var current = URL(info.apkUrl)
        var redirects = 0
        val digest = MessageDigest.getInstance("SHA-256")

        while (true) {
            if (redirects > 5) throw IOException("Muitos redirecionamentos.")
            if (current.protocol != "https" || current.host !in ALLOWED_HOSTS) {
                throw IOException("Origem de download não permitida.")
            }
            val conn = current.openConnection() as HttpsURLConnection
            try {
                conn.connectTimeout = 15_000
                conn.readTimeout = 30_000
                conn.instanceFollowRedirects = false
                conn.setRequestProperty("User-Agent", "BussolaAcessivel/${BuildConfig.VERSION_NAME} (Android)")
                conn.setRequestProperty("Accept", "application/octet-stream")
                val code = conn.responseCode
                if (code in setOf(301, 302, 303, 307, 308)) {
                    val location = conn.getHeaderField("Location") ?: throw IOException("Redirecionamento sem destino.")
                    current = URL(current, location)
                    redirects++
                    continue
                }
                if (code != 200) throw IOException("O servidor respondeu com código $code.")
                val total = conn.contentLengthLong.takeIf { it > 0 } ?: info.apkSizeBytes.takeIf { it > 0 } ?: -1L
                var downloaded = 0L
                var lastPercent = -1
                onProgress(if (total > 0) 0 else -1)
                conn.inputStream.use { input ->
                    FileOutputStream(target).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read
                            if (total > 0) {
                                val percent = ((downloaded * 100) / total).toInt().coerceIn(0, 100)
                                if (percent != lastPercent) {
                                    lastPercent = percent
                                    onProgress(percent)
                                }
                            }
                        }
                    }
                }
                if (total > 0 && downloaded != total) {
                    throw IOException("O download foi interrompido antes do final.")
                }
                if (info.apkSizeBytes > 0 && downloaded != info.apkSizeBytes) {
                    throw IOException("O tamanho do arquivo baixado difere do informado na release.")
                }
                onProgress(100)
                return digest.digest().joinToString("") { "%02x".format(it) }
            } finally {
                conn.disconnect()
            }
        }
    }

    /** Valida pacote, versão, compatibilidade e assinatura do APK baixado. */
    fun verifyApk(apkFile: File): ApkVerification {
        if (!apkFile.isFile || apkFile.length() == 0L) {
            return ApkVerification.Invalid("O arquivo baixado está vazio ou ausente.")
        }
        val pm = context.packageManager
        val archiveInfo: PackageInfo? = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNATURES)
            }
        } catch (e: Exception) {
            null
        }
        if (archiveInfo == null) {
            return ApkVerification.Invalid("O arquivo baixado não é um APK válido.")
        }
        val archivePackage = archiveInfo.packageName
        if (archivePackage != context.packageName) {
            return ApkVerification.Invalid(
                "O pacote baixado ($archivePackage) não corresponde a este aplicativo (${context.packageName}). " +
                    "A atualização foi recusada."
            )
        }
        val archiveVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archiveInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            archiveInfo.versionCode.toLong()
        }
        val archiveVersionName = archiveInfo.versionName ?: "?"
        if (archiveVersionCode <= currentVersionCode) {
            return ApkVerification.Invalid(
                "O pacote baixado (versão $archiveVersionName, código $archiveVersionCode) não é mais novo que a versão instalada " +
                    "(código ${currentVersionCode}). A atualização foi recusada."
            )
        }
        val minSdk = archiveInfo.applicationInfo?.minSdkVersion ?: 1
        if (minSdk > Build.VERSION.SDK_INT) {
            return ApkVerification.Invalid("O pacote exige Android API $minSdk, mas este aparelho tem API ${Build.VERSION.SDK_INT}.")
        }
        val archiveCerts = certificateDigests(archiveInfo)
        val installedInfo: PackageInfo? = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            }
        } catch (e: Exception) {
            null
        }
        val installedCerts = certificateDigests(installedInfo)
        if (archiveCerts.isEmpty() || installedCerts.isEmpty()) {
            return ApkVerification.Invalid("Não foi possível verificar a assinatura digital do pacote. A atualização foi recusada.")
        }
        // A assinatura do pacote baixado deve corresponder à assinatura do aplicativo instalado.
        if (archiveCerts.first() !in installedCerts) {
            return ApkVerification.Invalid(
                "A assinatura digital do pacote baixado não corresponde à assinatura do aplicativo instalado. " +
                    "A atualização foi recusada."
            )
        }
        return ApkVerification.Valid(archiveVersionCode, archiveVersionName)
    }

    private fun certificateDigests(info: PackageInfo?): List<String> {
        if (info == null) return emptyList()
        val signatures: Array<Signature>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signing = info.signingInfo ?: return emptyList()
            if (signing.hasMultipleSigners()) signing.apkContentsSigners else signing.signingCertificateHistory
        } else {
            @Suppress("DEPRECATION")
            info.signatures
        }
        return signatures?.map { sha256Hex(it.toByteArray()) } ?: emptyList()
    }

    private fun sha256Hex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    /** true quando o Android permite solicitar a instalação de pacotes por este aplicativo. */
    fun canRequestPackageInstalls(): Boolean = context.packageManager.canRequestPackageInstalls()

    /** Abre a tela do Android "Instalar aplicativos desconhecidos" para este aplicativo. */
    fun installPermissionIntent(): Intent = Intent(
        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        Uri.parse("package:${context.packageName}")
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Intent do instalador oficial do Android; o usuário confirma a instalação e os dados são preservados. */
    fun buildInstallIntent(apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }
}
