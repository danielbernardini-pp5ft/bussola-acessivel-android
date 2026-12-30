package br.org.bussolaacessivel.ui.satellites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.org.bussolaacessivel.AppContainer
import br.org.bussolaacessivel.core.AngleMath
import br.org.bussolaacessivel.geo.GeoPoint
import br.org.bussolaacessivel.satellites.LookAngles
import br.org.bussolaacessivel.satellites.LookAnglesCalculator
import br.org.bussolaacessivel.satellites.PassPredictor
import br.org.bussolaacessivel.satellites.SatellitePass
import br.org.bussolaacessivel.satellites.SatelliteResult
import br.org.bussolaacessivel.satellites.Sgp4Model
import br.org.bussolaacessivel.satellites.TleParser
import br.org.bussolaacessivel.storage.AppSettings
import br.org.bussolaacessivel.storage.SatelliteEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

data class ObserverInfo(val point: GeoPoint? = null, val label: String = "")

data class SatelliteLook(
    val noradId: Int,
    val azimuthDeg: Double,
    val elevationDeg: Double,
    val rangeKm: Double,
    val movementText: String,
    val aboveHorizon: Boolean,
    val atMillis: Long
)

data class PassUiState(
    val noradId: Int? = null,
    val loading: Boolean = false,
    val computed: Boolean = false,
    val failed: Boolean = false,
    val passes: List<SatellitePass> = emptyList(),
    val computedAtMillis: Long? = null
)

class SatelliteViewModel(private val container: AppContainer) : ViewModel() {

    val settings: StateFlow<AppSettings> = container.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    val satellites: StateFlow<List<SatelliteEntity>> = container.satelliteRepository.satellites
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Observador: localização definida em Configurações; se ausente, estação ativa com localização. */
    val observerInfo: StateFlow<ObserverInfo> = combine(
        container.settingsRepository.settings,
        container.stationRepository.stations
    ) { settings, stations ->
        val observer = settings.observerGeoPoint()
        if (observer != null) {
            ObserverInfo(observer, "Localização do observador (Configurações)")
        } else {
            val active = stations.firstOrNull { it.id == settings.activeStationId }
            val point = active?.geoPoint()
            if (point != null) ObserverInfo(point, "Estação ativa ${active.callsign}") else ObserverInfo(null, "")
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ObserverInfo())

    private val _selected = MutableStateFlow<Int?>(null)
    val selected: StateFlow<Int?> = _selected

    private val _look = MutableStateFlow<SatelliteLook?>(null)
    val look: StateFlow<SatelliteLook?> = _look

    private val _passes = MutableStateFlow(PassUiState())
    val passes: StateFlow<PassUiState> = _passes

    private val _status = MutableStateFlow("")
    val status: StateFlow<String> = _status

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    private var observerPoint: GeoPoint? = null
    private var passesJob: Job? = null

    init {
        viewModelScope.launch {
            observerInfo.collect { info ->
                val changed = info.point != observerPoint
                observerPoint = info.point
                if (changed && info.point == null) {
                    _look.value = null
                    if (_selected.value != null) {
                        _passes.value = PassUiState(noradId = _selected.value, computed = true, passes = emptyList())
                    }
                } else if (changed) {
                    _selected.value?.let { norad ->
                        satellites.value.firstOrNull { it.noradId == norad }?.let { computePasses(it) }
                        refreshLookAsync()
                    }
                }
            }
        }
        viewModelScope.launch(Dispatchers.Default) {
            while (isActive) {
                updateLook()
                delay(1_000L)
            }
        }
    }

    private fun buildModel(entity: SatelliteEntity): Sgp4Model? =
        TleParser.parseElements(entity.toTle())?.let { Sgp4Model(it) }

    /** Propaga a posição atual e a 5 s à frente para indicar a direção de deslocamento. */
    private fun computeLook(entity: SatelliteEntity, observer: GeoPoint): SatelliteLook? {
        val model = buildModel(entity) ?: return null
        val now = System.currentTimeMillis()
        val pos = model.propagateAtMillis(now) ?: return null
        val velocity = model.lastVelocity
        val current = LookAnglesCalculator.compute(pos, observer, now, velocity) ?: return null
        val future = model.propagateAtMillis(now + 5_000L)?.let { LookAnglesCalculator.compute(it, observer, now + 5_000L) }
        return SatelliteLook(
            noradId = entity.noradId,
            azimuthDeg = current.azimuthDeg,
            elevationDeg = current.elevationDeg,
            rangeKm = current.rangeKm,
            movementText = movementText(current, future),
            aboveHorizon = current.isAboveHorizon,
            atMillis = now
        )
    }

    private fun movementText(current: LookAngles, future: LookAngles?): String {
        if (future == null) return "Direção de deslocamento indisponível."
        val azDelta = AngleMath.signedDifference(future.azimuthDeg, current.azimuthDeg)
        val elDelta = future.elevationDeg - current.elevationDeg
        val azText = when {
            abs(azDelta) < 0.05 -> "Azimute estável, "
            azDelta > 0 -> "Azimute aumentando (sentido horário), "
            else -> "Azimute diminuindo (sentido anti-horário), "
        }
        val elText = when {
            elDelta > 0.01 -> "subindo."
            elDelta < -0.01 -> "descendo."
            else -> "elevação estável."
        }
        return azText + elText
    }

    private suspend fun updateLook() {
        val norad = _selected.value
        val observer = observerPoint
        if (norad == null || observer == null) {
            if (_look.value != null) _look.value = null
            return
        }
        val entity = satellites.value.firstOrNull { it.noradId == norad } ?: return
        val result = withContext(Dispatchers.Default) { computeLook(entity, observer) }
        if (_selected.value == norad) {
            _look.value = result
        }
    }

    private fun refreshLookAsync() {
        viewModelScope.launch { updateLook() }
    }

    fun select(noradId: Int) {
        if (_selected.value == noradId) return
        _selected.value = noradId
        _look.value = null
        val entity = satellites.value.firstOrNull { it.noradId == noradId } ?: return
        refreshLookAsync()
        computePasses(entity)
    }

    fun clearSelection() {
        passesJob?.cancel()
        _selected.value = null
        _look.value = null
        _passes.value = PassUiState()
    }

    private fun computePasses(entity: SatelliteEntity) {
        passesJob?.cancel()
        val observer = observerPoint
        if (observer == null) {
            _passes.value = PassUiState(noradId = entity.noradId, computed = true, passes = emptyList())
            return
        }
        _passes.value = PassUiState(noradId = entity.noradId, loading = true)
        passesJob = viewModelScope.launch {
            val computed = withContext(Dispatchers.Default) {
                val model = buildModel(entity) ?: return@withContext null
                PassPredictor.predict(
                    model = model,
                    observer = observer,
                    startTimeMillis = System.currentTimeMillis(),
                    windowHours = 24,
                    minElevationDeg = 5.0,
                    stepSeconds = 20
                )
            }
            _passes.value = PassUiState(
                noradId = entity.noradId,
                passes = computed.orEmpty(),
                computed = true,
                failed = computed == null,
                computedAtMillis = System.currentTimeMillis()
            )
        }
    }

    fun refreshTles() {
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            _status.value = "Atualizando elementos orbitais da CelesTrak…"
            when (val result = container.satelliteRepository.refreshAmateurGroup()) {
                is SatelliteResult.Success ->
                    _status.value = "${result.message} Os elementos orbitais foram atualizados agora."
                is SatelliteResult.Error -> _status.value = result.message
            }
            _busy.value = false
        }
    }

    fun delete(entity: SatelliteEntity) {
        viewModelScope.launch {
            container.satelliteRepository.delete(entity.noradId)
            if (_selected.value == entity.noradId) clearSelection()
            _status.value = "Satélite ${entity.name} removido."
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Formulário de satélite (busca na CelesTrak por NORAD ou TLE manual)
// ---------------------------------------------------------------------------------------------

class SatelliteFormViewModel(private val container: AppContainer) : ViewModel() {
    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy
    private val _status = MutableStateFlow("")
    val status: StateFlow<String> = _status
    private val _finished = MutableStateFlow(false)
    val finished: StateFlow<Boolean> = _finished

    fun addByNorad(noradText: String) {
        val norad = noradText.trim().toIntOrNull()
        if (norad == null || norad <= 0) {
            _status.value = "Informe um número NORAD válido (somente dígitos)."
            return
        }
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            _status.value = "Buscando o satélite $norad na CelesTrak…"
            when (val result = container.satelliteRepository.addByNorad(norad)) {
                is SatelliteResult.Success -> {
                    _status.value = result.message
                    _finished.value = true
                }
                is SatelliteResult.Error -> _status.value = result.message
            }
            _busy.value = false
        }
    }

    fun addManualTle(name: String, line1: String, line2: String) {
        val l1 = line1.trim()
        val l2 = line2.trim()
        if (l1.isEmpty() || l2.isEmpty()) {
            _status.value = "Informe a linha 1 e a linha 2 do TLE."
            return
        }
        if (_busy.value) return
        viewModelScope.launch {
            _busy.value = true
            _status.value = "Validando e salvando o TLE…"
            val text = listOf(name.trim(), l1, l2).filter { it.isNotEmpty() }.joinToString("\n")
            when (val result = container.satelliteRepository.addManualTle(text)) {
                is SatelliteResult.Success -> {
                    _status.value = result.message
                    _finished.value = true
                }
                is SatelliteResult.Error -> _status.value = result.message
            }
            _busy.value = false
        }
    }
}
