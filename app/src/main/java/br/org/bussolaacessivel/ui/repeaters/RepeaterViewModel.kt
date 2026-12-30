package br.org.bussolaacessivel.ui.repeaters

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.org.bussolaacessivel.AppContainer
import br.org.bussolaacessivel.compass.DirectionClassifier
import br.org.bussolaacessivel.compass.DirectionSystem
import br.org.bussolaacessivel.core.AngleMath
import br.org.bussolaacessivel.geo.GeoPoint
import br.org.bussolaacessivel.geo.Geodesy
import br.org.bussolaacessivel.geo.Maidenhead
import br.org.bussolaacessivel.storage.AppSettings
import br.org.bussolaacessivel.storage.RepeaterEntity
import br.org.bussolaacessivel.ui.Formats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RepeaterCalc(
    val initialAzimuthDeg: Double,
    val inverseAzimuthDeg: Double,
    val distanceKm: Double,
    val directionName: String
)

data class RepeaterUiState(
    val settings: AppSettings = AppSettings(),
    val repeaters: List<RepeaterEntity> = emptyList(),
    val origin: GeoPoint? = null,
    val originLabel: String = "",
    val message: String? = null
)

/** Calcula azimute inicial, azimute inverso e distância até a repetidora. */
fun repeaterCalc(origin: GeoPoint?, repeater: RepeaterEntity, system: DirectionSystem): RepeaterCalc? {
    if (origin == null) return null
    val target = repeater.geoPoint() ?: return null
    val result = Geodesy.inverse(origin, target) ?: return null
    return RepeaterCalc(
        initialAzimuthDeg = result.initialAzimuthDeg,
        inverseAzimuthDeg = result.inverseAzimuthDeg,
        distanceKm = result.distanceKm,
        directionName = DirectionClassifier.classify(result.initialAzimuthDeg, system).name
    )
}

class RepeaterViewModel(private val container: AppContainer) : ViewModel() {

    private val message = MutableStateFlow<String?>(null)

    val uiState: StateFlow<RepeaterUiState> = combine(
        container.settingsRepository.settings,
        container.stationRepository.stations,
        container.repeaterRepository.repeaters,
        message
    ) { settings, stations, repeaters, msg ->
        val observer = settings.observerGeoPoint()
        val activeStation = stations.firstOrNull { it.id == settings.activeStationId }
        val origin = observer ?: activeStation?.geoPoint()
        val label = when {
            observer != null -> "Localização do observador (Configurações)"
            activeStation?.geoPoint() != null -> "Estação ativa ${activeStation.callsign}"
            else -> ""
        }
        RepeaterUiState(settings, repeaters, origin, label, msg)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), RepeaterUiState())

    fun delete(repeater: RepeaterEntity) {
        viewModelScope.launch {
            container.repeaterRepository.delete(repeater)
            message.value = "Repetidora ${repeater.callsign} excluída."
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Formulário de repetidora
// ---------------------------------------------------------------------------------------------

data class RepeaterFormState(
    val callsign: String = "",
    val inputFrequency: String = "",
    val outputFrequency: String = "",
    val tone: String = "",
    val locator: String = "",
    val latitude: String = "",
    val longitude: String = "",
    val altitude: String = "",
    val notes: String = "",
    val callsignError: String? = null,
    val inputError: String? = null,
    val outputError: String? = null,
    val toneError: String? = null,
    val locatorError: String? = null,
    val latError: String? = null,
    val lonError: String? = null,
    val altError: String? = null,
    val generalError: String? = null,
    val saving: Boolean = false,
    val saved: Boolean = false
)

/** Offset calculado automaticamente: saída menos entrada. */
fun computedOffsetMhz(state: RepeaterFormState): Double? {
    val input = GeoPoint.parseNumber(state.inputFrequency) ?: return null
    val output = GeoPoint.parseNumber(state.outputFrequency) ?: return null
    if (input <= 0.0 || output <= 0.0) return null
    return output - input
}

class RepeaterFormViewModel(
    private val container: AppContainer,
    private val repeaterId: Long?
) : ViewModel() {

    private val _state = MutableStateFlow(RepeaterFormState())
    val state: StateFlow<RepeaterFormState> = _state
    private var existing: RepeaterEntity? = null

    init {
        if (repeaterId != null) {
            viewModelScope.launch {
                val repeater = container.repeaterRepository.getById(repeaterId)
                existing = repeater
                if (repeater != null) {
                    _state.value = RepeaterFormState(
                        callsign = repeater.callsign,
                        inputFrequency = repeater.inputFrequencyMhz?.let { Formats.decimal(it, 4) } ?: "",
                        outputFrequency = repeater.outputFrequencyMhz?.let { Formats.decimal(it, 4) } ?: "",
                        tone = repeater.ctcssToneHz?.let { Formats.decimal(it, 1) } ?: "",
                        locator = repeater.locator,
                        latitude = repeater.latitude?.let { Formats.decimal(it, 5) } ?: "",
                        longitude = repeater.longitude?.let { Formats.decimal(it, 5) } ?: "",
                        altitude = if (repeater.altitudeM != 0.0) Formats.decimal(repeater.altitudeM, 1) else "",
                        notes = repeater.notes
                    )
                }
            }
        }
    }

    fun update(transform: (RepeaterFormState) -> RepeaterFormState) {
        _state.value = transform(_state.value)
    }

    fun save() {
        val s = _state.value
        val callsign = s.callsign.trim()
        val callsignError = if (callsign.isEmpty()) "Informe o indicativo da repetidora." else null

        var input: Double? = null
        var inputError: String? = null
        if (s.inputFrequency.isBlank()) {
            inputError = "Informe a frequência de entrada em MHz (ex.: 146,500)."
        } else {
            val v = GeoPoint.parseNumber(s.inputFrequency)
            if (v == null || v !in 0.5..1300.0) inputError = "Frequência de entrada inválida. Use MHz, entre 0,5 e 1300 (ex.: 146,500)." else input = v
        }

        var output: Double? = null
        var outputError: String? = null
        if (s.outputFrequency.isBlank()) {
            outputError = "Informe a frequência de saída em MHz (ex.: 146,900)."
        } else {
            val v = GeoPoint.parseNumber(s.outputFrequency)
            if (v == null || v !in 0.5..1300.0) outputError = "Frequência de saída inválida. Use MHz, entre 0,5 e 1300 (ex.: 146,900)." else output = v
        }

        var tone: Double? = null
        var toneError: String? = null
        if (s.tone.isNotBlank()) {
            val v = GeoPoint.parseNumber(s.tone)
            if (v == null || v !in 0.0..3000.0) toneError = "Subtom inválido. Use Hz, entre 0 e 3000 (ex.: 88,5)." else tone = v
        }

        val locatorRaw = s.locator.trim()
        var canonical: String? = null
        var locatorError: String? = null
        if (locatorRaw.isNotEmpty()) {
            canonical = Maidenhead.normalize(locatorRaw)
            if (canonical == null) locatorError = "Locator inválido. Use 4, 6 ou 8 caracteres, por exemplo GG66qk."
        }

        val latText = s.latitude.trim()
        val lonText = s.longitude.trim()
        var latVal: Double? = null
        var lonVal: Double? = null
        var latError: String? = null
        var lonError: String? = null
        val hasCoordsInput = latText.isNotEmpty() || lonText.isNotEmpty()
        if (hasCoordsInput) {
            latVal = GeoPoint.parseNumber(latText)
            lonVal = GeoPoint.parseNumber(lonText)
            if (latVal == null) latError = "Latitude inválida. Use graus decimais, entre -90 e 90 (ex.: -23,55)."
            else if (latVal !in -90.0..90.0) latError = "A latitude deve estar entre -90 e 90 graus."
            if (lonVal == null) lonError = "Longitude inválida. Use graus decimais, entre -180 e 180 (ex.: -46,63)."
            else if (lonVal !in -180.0..180.0) lonError = "A longitude deve estar entre -180 e 180 graus."
        }

        var altitude = 0.0
        var altError: String? = null
        val altText = s.altitude.trim()
        if (altText.isNotEmpty()) {
            val parsed = GeoPoint.parseNumber(altText)
            if (parsed == null || parsed !in -500.0..10000.0) altError = "Altitude inválida. Use metros, entre -500 e 10000 (ex.: 760)." else altitude = parsed
        }

        val coordsOk = hasCoordsInput && latVal != null && lonVal != null && latError == null && lonError == null
        var generalError: String? = null
        val fieldErrors = callsignError != null || inputError != null || outputError != null || toneError != null ||
            locatorError != null || latError != null || lonError != null || altError != null
        if (!fieldErrors && canonical == null && !coordsOk) {
            generalError = "Informe o locator Maidenhead ou a latitude e a longitude da repetidora."
        }

        if (fieldErrors || generalError != null) {
            _state.value = s.copy(
                callsignError = callsignError, inputError = inputError, outputError = outputError, toneError = toneError,
                locatorError = locatorError, latError = latError, lonError = lonError, altError = altError,
                generalError = generalError, saving = false
            )
            return
        }

        var finalLocator = canonical ?: ""
        var finalLat: Double? = if (coordsOk) latVal else null
        var finalLon: Double? = if (coordsOk) lonVal else null
        if (finalLocator.isNotEmpty() && finalLat == null) {
            val point = Maidenhead.toGeoPoint(finalLocator, altitude)
            if (point != null) {
                finalLat = point.latitude
                finalLon = point.longitude
            }
        }
        if (finalLocator.isEmpty() && finalLat != null && finalLon != null) {
            finalLocator = Maidenhead.fromLatLon(finalLat, finalLon, 6) ?: ""
        }

        val entity = RepeaterEntity(
            id = existing?.id ?: 0L,
            callsign = callsign,
            inputFrequencyMhz = input,
            outputFrequencyMhz = output,
            offsetMhz = if (input != null && output != null) output - input else null,
            ctcssToneHz = tone,
            latitude = finalLat,
            longitude = finalLon,
            locator = finalLocator,
            altitudeM = altitude,
            notes = s.notes.trim()
        )
        _state.value = s.copy(
            callsignError = null, inputError = null, outputError = null, toneError = null, locatorError = null,
            latError = null, lonError = null, altError = null, generalError = null, saving = true
        )
        viewModelScope.launch {
            container.repeaterRepository.save(entity)
            _state.value = _state.value.copy(saving = false, saved = true)
        }
    }
}
