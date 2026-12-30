package br.org.bussolaacessivel.ui.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.org.bussolaacessivel.AppContainer
import br.org.bussolaacessivel.compass.CompassTexts
import br.org.bussolaacessivel.geo.AzimuthReference
import br.org.bussolaacessivel.geo.GeoPoint
import br.org.bussolaacessivel.propagation.PropagationStatus
import br.org.bussolaacessivel.storage.AppSettings
import br.org.bussolaacessivel.ui.Formats
import br.org.bussolaacessivel.updates.DownloadOutcome
import br.org.bussolaacessivel.updates.UpdateCheckOutcome
import br.org.bussolaacessivel.updates.UpdateInfo
import br.org.bussolaacessivel.updates.UpdateWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.round

data class ObserverFields(
    val latitude: String = "",
    val longitude: String = "",
    val altitude: String = "",
    val error: String? = null,
    val message: String? = null
)

data class UpdateUiState(
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val progress: Int? = null,
    val available: UpdateInfo? = null,
    val dialogVisible: Boolean = false,
    val readyApk: File? = null,
    val readyVersion: String? = null,
    val message: String? = null
)

data class PropagationUiState(
    val url: String = "",
    val error: String? = null,
    val status: String = "",
    val testing: Boolean = false
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    val settings: StateFlow<AppSettings> = container.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val appVersionName: String = container.updateManager.currentVersionName
    val sensorsText: String = run {
        val availability = container.compassDataSource.availability()
        CompassTexts.sensorsSummary(availability, availability.selectedSource)
    }

    private val _observer = MutableStateFlow(ObserverFields())
    val observer: StateFlow<ObserverFields> = _observer

    private val _update = MutableStateFlow(UpdateUiState())
    val update: StateFlow<UpdateUiState> = _update

    private val _propagation = MutableStateFlow(PropagationUiState())
    val propagation: StateFlow<PropagationUiState> = _propagation

    init {
        viewModelScope.launch {
            val s = container.settingsRepository.current()
            _observer.value = ObserverFields(
                latitude = s.observerLatitude?.let { Formats.decimal(it, 5) } ?: "",
                longitude = s.observerLongitude?.let { Formats.decimal(it, 5) } ?: "",
                altitude = if (s.observerAltitudeM != 0.0) Formats.decimal(s.observerAltitudeM, 1) else ""
            )
            _propagation.value = PropagationUiState(url = s.openPropagationBaseUrl)
            _update.value = _update.value.copy(
                readyApk = existingUpdateApk(s.lastKnownLatestVersion),
                readyVersion = null
            )
        }
    }

    /** APK já baixado e verificado em uma sessão anterior (se ainda existir). */
    private fun existingUpdateApk(version: String?): File? {
        if (version.isNullOrBlank()) return null
        val safe = version.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val file = File(File(container.appContext.cacheDir, "updates"), "update-$safe.apk")
        return if (file.isFile && file.length() > 0) file else null
    }

    // ----------------------------- Localização do observador -----------------------------

    fun updateObserver(transform: (ObserverFields) -> ObserverFields) {
        _observer.value = transform(_observer.value)
    }

    fun saveObserver() {
        val o = _observer.value
        val lat = GeoPoint.parseNumber(o.latitude)
        val lon = GeoPoint.parseNumber(o.longitude)
        val alt = if (o.altitude.isBlank()) 0.0 else GeoPoint.parseNumber(o.altitude)
        when {
            lat == null || lat !in -90.0..90.0 -> _observer.value = o.copy(
                error = "Latitude inválida. Use graus decimais, entre -90 e 90 (ex.: -23,55).", message = null
            )
            lon == null || lon !in -180.0..180.0 -> _observer.value = o.copy(
                error = "Longitude inválida. Use graus decimais, entre -180 e 180 (ex.: -46,63).", message = null
            )
            alt == null || alt !in -500.0..10000.0 -> _observer.value = o.copy(
                error = "Altitude inválida. Use metros, entre -500 e 10000.", message = null
            )
            else -> viewModelScope.launch {
                container.settingsRepository.setObserverLocation(lat, lon, alt)
                _observer.value = o.copy(
                    error = null,
                    message = "Localização do observador salva: latitude ${Formats.decimal(lat, 5)}, " +
                        "longitude ${Formats.decimal(lon, 5)}, altitude ${Formats.altitude(alt)}."
                )
            }
        }
    }

    fun clearObserver() {
        viewModelScope.launch {
            container.settingsRepository.clearObserverLocation()
            _observer.value = ObserverFields(message = "Localização do observador removida.")
        }
    }

    fun setObserverPermissionDenied() {
        _observer.value = _observer.value.copy(
            error = "Permissão de localização não concedida. Informe as coordenadas manualmente.",
            message = null
        )
    }

    /** Usa a última localização aproximada conhecida do aparelho, com permissão do usuário. */
    fun useDeviceLocation() {
        val context = container.appContext
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            setObserverPermissionDenied()
            return
        }
        val location = try {
            val manager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
            if (manager == null) null else {
                val providers = listOf(
                    LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER
                )
                providers
                    .mapNotNull { provider -> runCatching { manager.getLastKnownLocation(provider) }.getOrNull() }
                    .filter { it.time <= System.currentTimeMillis() + 60_000L }
                    .maxByOrNull { it.time }
            }
        } catch (e: Exception) {
            null
        }
        if (location == null) {
            _observer.value = _observer.value.copy(
                error = "Nenhuma localização recente disponível no aparelho. Ative a localização ou informe as coordenadas manualmente.",
                message = null
            )
            return
        }
        val lat = round(location.latitude * 100_000.0) / 100_000.0
        val lon = round(location.longitude * 100_000.0) / 100_000.0
        val alt = if (location.hasAltitude() && location.altitude in -500.0..10000.0) round(location.altitude * 10.0) / 10.0 else 0.0
        viewModelScope.launch {
            container.settingsRepository.setObserverLocation(lat, lon, alt)
            _observer.value = ObserverFields(
                latitude = Formats.decimal(lat, 5),
                longitude = Formats.decimal(lon, 5),
                altitude = if (alt != 0.0) Formats.decimal(alt, 1) else "",
                message = "Localização aproximada do aparelho salva. Altitude usada: ${Formats.altitude(alt)}."
            )
        }
    }

    // ----------------------------- Referencial e apontamento -----------------------------

    fun setAzimuthReference(value: AzimuthReference) {
        viewModelScope.launch { container.settingsRepository.setAzimuthReference(value) }
    }

    fun setTolerance(degrees: Double) {
        viewModelScope.launch { container.settingsRepository.setPointingTolerance(degrees) }
    }

    // ----------------------------- Atualizações -----------------------------

    fun setUpdateAutoCheck(value: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.setUpdateAutoCheck(value)
            val interval = container.settingsRepository.current().updateIntervalHours
            UpdateWorker.schedule(container.appContext, value, interval)
        }
    }

    fun setUpdateIntervalHours(hours: Int) {
        viewModelScope.launch {
            container.settingsRepository.setUpdateIntervalHours(hours)
            val s = container.settingsRepository.current()
            UpdateWorker.schedule(container.appContext, s.updateAutoCheck, s.updateIntervalHours)
        }
    }

    fun checkUpdates() {
        if (_update.value.checking || _update.value.downloading) return
        viewModelScope.launch {
            _update.value = _update.value.copy(checking = true, message = "Consultando o GitHub Releases…")
            // Verificação manual mostra a versão mesmo que ela tenha sido ignorada antes.
            container.settingsRepository.setIgnoredVersion(null)
            when (val outcome = container.updateManager.checkForUpdate(force = true)) {
                is UpdateCheckOutcome.Available -> _update.value = _update.value.copy(
                    checking = false,
                    available = outcome.info,
                    dialogVisible = true,
                    readyApk = null,
                    readyVersion = null,
                    progress = null,
                    message = "Nova versão disponível: ${outcome.info.versionName}."
                )
                is UpdateCheckOutcome.UpToDate -> _update.value = _update.value.copy(
                    checking = false,
                    available = null,
                    dialogVisible = false,
                    message = "Você está com a versão mais recente (${outcome.currentVersion})."
                )
                is UpdateCheckOutcome.Failed -> _update.value = _update.value.copy(
                    checking = false,
                    message = "Não foi possível verificar atualizações: ${outcome.message}"
                )
                is UpdateCheckOutcome.Skipped -> _update.value = _update.value.copy(
                    checking = false,
                    message = outcome.message
                )
            }
        }
    }

    fun downloadUpdate() {
        val info = _update.value.available ?: return
        if (_update.value.downloading) return
        viewModelScope.launch {
            _update.value = _update.value.copy(
                downloading = true, progress = -1, readyApk = null,
                message = "Baixando a versão ${info.versionName}…"
            )
            val outcome = container.updateManager.downloadAndVerify(info) { percent ->
                _update.value = _update.value.copy(progress = percent)
            }
            when (outcome) {
                is DownloadOutcome.Ready -> _update.value = _update.value.copy(
                    downloading = false,
                    progress = 100,
                    readyApk = outcome.file,
                    readyVersion = outcome.apkVersionName,
                    message = "Download concluído. Hash SHA-256 e assinatura digital verificados. " +
                        "Toque em Instalar atualização para abrir o instalador do Android."
                )
                is DownloadOutcome.Failed -> _update.value = _update.value.copy(
                    downloading = false, progress = null, message = outcome.message
                )
            }
        }
    }

    fun installUpdate() {
        val apk = _update.value.readyApk ?: return
        try {
            if (!container.updateManager.canRequestPackageInstalls()) {
                container.appContext.startActivity(container.updateManager.installPermissionIntent())
                _update.value = _update.value.copy(
                    message = "Ative a permissão \"Instalar aplicativos desconhecidos\" para o Bússola Acessível e toque em Instalar atualização novamente."
                )
                return
            }
            container.appContext.startActivity(container.updateManager.buildInstallIntent(apk))
            _update.value = _update.value.copy(
                message = "Instalador do Android aberto. Confirme a instalação pelo instalador oficial; os dados existentes são preservados."
            )
        } catch (e: Exception) {
            _update.value = _update.value.copy(
                message = "Não foi possível abrir o instalador: ${e.message ?: "erro desconhecido"}"
            )
        }
    }

    fun later() {
        _update.value = _update.value.copy(dialogVisible = false)
    }

    fun ignoreVersion() {
        val info = _update.value.available ?: return
        viewModelScope.launch {
            container.settingsRepository.setIgnoredVersion(info.versionName)
            _update.value = _update.value.copy(
                dialogVisible = false,
                message = "A versão ${info.versionName} será ignorada nas verificações automáticas. " +
                    "A verificação manual continua mostrando essa versão."
            )
        }
    }

    // ----------------------------- OpenPropagation -----------------------------

    fun updatePropagationUrl(url: String) {
        _propagation.value = _propagation.value.copy(url = url, error = null)
    }

    fun savePropagation() {
        val url = _propagation.value.url.trim()
        if (url.isNotEmpty() && !url.startsWith("https://", ignoreCase = true)) {
            _propagation.value = _propagation.value.copy(
                error = "Informe um endereço HTTPS válido, começando por https://. Deixe em branco para desativar.",
                status = ""
            )
            return
        }
        viewModelScope.launch {
            container.settingsRepository.setOpenPropagationBaseUrl(url)
            _propagation.value = _propagation.value.copy(
                error = null,
                status = if (url.isEmpty()) {
                    "OpenPropagation desativado (nenhum endereço configurado)."
                } else {
                    "Endereço salvo. Toque em Testar conexão para verificar o serviço."
                }
            )
        }
    }

    fun testPropagation() {
        if (_propagation.value.testing) return
        val url = _propagation.value.url.trim()
        if (url.isEmpty()) {
            _propagation.value = _propagation.value.copy(status = "Nenhum endereço configurado. OpenPropagation está desativado.")
            return
        }
        if (!url.startsWith("https://", ignoreCase = true)) {
            _propagation.value = _propagation.value.copy(error = "Informe um endereço HTTPS válido, começando por https://.", status = "")
            return
        }
        viewModelScope.launch {
            _propagation.value = _propagation.value.copy(testing = true, error = null, status = "Testando conexão…")
            val status = when (val result = container.propagationProvider(url).checkStatus()) {
                is PropagationStatus.NotConfigured -> "Endereço inválido. OpenPropagation não foi ativado."
                is PropagationStatus.Available -> "Conectado ao OpenPropagation: ${result.detail}"
                is PropagationStatus.Unavailable -> "Sem resposta do serviço OpenPropagation: ${result.reason}"
            }
            _propagation.value = _propagation.value.copy(testing = false, status = status)
        }
    }
}
