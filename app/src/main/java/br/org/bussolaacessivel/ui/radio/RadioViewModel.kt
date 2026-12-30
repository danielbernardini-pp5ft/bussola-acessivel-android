package br.org.bussolaacessivel.ui.radio

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.org.bussolaacessivel.AppContainer
import br.org.bussolaacessivel.compass.DirectionClassifier
import br.org.bussolaacessivel.geo.Geodesy
import br.org.bussolaacessivel.geo.Maidenhead
import br.org.bussolaacessivel.storage.AppSettings
import br.org.bussolaacessivel.storage.StationEntity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RadioCalc(
    val targetLocator: String,
    val fromLabel: String,
    val distanceKm: Double,
    val initialAzimuthDeg: Double,
    val inverseAzimuthDeg: Double,
    val directionName: String
)

data class RadioUiState(
    val settings: AppSettings = AppSettings(),
    val stations: List<StationEntity> = emptyList(),
    val activeStation: StationEntity? = null,
    val targetText: String = "",
    val targetError: String? = null,
    val calc: RadioCalc? = null,
    val message: String? = null
)

class RadioViewModel(private val container: AppContainer) : ViewModel() {

    private data class Form(val targetText: String = "", val targetError: String? = null)

    private val form = MutableStateFlow(Form())
    private val calc = MutableStateFlow<RadioCalc?>(null)
    private val message = MutableStateFlow<String?>(null)

    val uiState: StateFlow<RadioUiState> = combine(
        container.settingsRepository.settings,
        container.stationRepository.stations,
        form,
        calc,
        message
    ) { settings, stations, f, c, msg ->
        RadioUiState(
            settings = settings,
            stations = stations,
            activeStation = stations.firstOrNull { it.id == settings.activeStationId },
            targetText = f.targetText,
            targetError = f.targetError,
            calc = c,
            message = msg
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RadioUiState())

    fun onTargetTextChange(text: String) {
        form.value = form.value.copy(targetText = text, targetError = null)
        message.value = null
    }

    fun activate(station: StationEntity) {
        viewModelScope.launch {
            container.settingsRepository.setActiveStation(station.id)
            message.value = "Estação ${station.callsign} definida como ativa."
        }
    }

    fun delete(station: StationEntity) {
        viewModelScope.launch {
            container.stationRepository.delete(station)
            if (container.settingsRepository.current().activeStationId == station.id) {
                container.settingsRepository.setActiveStation(null)
            }
            calc.value = null
            message.value = "Estação ${station.callsign} excluída."
        }
    }

    fun calculate() {
        val canonical = Maidenhead.normalize(form.value.targetText)
        if (canonical == null) {
            form.value = form.value.copy(
                targetError = "Locator inválido. Use 4, 6 ou 8 caracteres, por exemplo GG66qk."
            )
            calc.value = null
            return
        }
        viewModelScope.launch {
            val settings = container.settingsRepository.current()
            val stations = container.stationRepository.stations.first()
            val active = stations.firstOrNull { it.id == settings.activeStationId }
            val origin = active?.geoPoint()
            if (origin == null) {
                calc.value = null
                message.value = "Defina uma estação ativa com localização (locator ou coordenadas) para calcular."
                return@launch
            }
            val target = Maidenhead.toGeoPoint(canonical)
            val result = if (target != null) Geodesy.inverse(origin, target) else null
            if (result == null || target == null) {
                calc.value = null
                message.value = "Não foi possível calcular. Verifique as coordenadas da estação ativa e o locator de destino."
                return@launch
            }
            form.value = form.value.copy(targetError = null)
            message.value = null
            calc.value = RadioCalc(
                targetLocator = canonical,
                fromLabel = "${active.callsign} (${active.effectiveLocator()})",
                distanceKm = result.distanceKm,
                initialAzimuthDeg = result.initialAzimuthDeg,
                inverseAzimuthDeg = result.inverseAzimuthDeg,
                directionName = DirectionClassifier.classify(result.initialAzimuthDeg, settings.directionSystem).name
            )
        }
    }
}
