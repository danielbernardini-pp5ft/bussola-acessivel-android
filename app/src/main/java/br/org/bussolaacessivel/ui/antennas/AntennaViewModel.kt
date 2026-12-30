package br.org.bussolaacessivel.ui.antennas

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.org.bussolaacessivel.AppContainer
import br.org.bussolaacessivel.antenna.AntennaPointing
import br.org.bussolaacessivel.antenna.TiltGuidance
import br.org.bussolaacessivel.compass.AccuracyLevel
import br.org.bussolaacessivel.compass.CompassState
import br.org.bussolaacessivel.compass.SensorStability
import br.org.bussolaacessivel.core.AngleMath
import br.org.bussolaacessivel.geo.AzimuthReference
import br.org.bussolaacessivel.geo.GeoPoint
import br.org.bussolaacessivel.geo.NorthReference
import br.org.bussolaacessivel.geo.ReferenceResolution
import br.org.bussolaacessivel.radio.GuidanceResult
import br.org.bussolaacessivel.radio.PointingGuidance
import br.org.bussolaacessivel.storage.AntennaEntity
import br.org.bussolaacessivel.storage.AppSettings
import br.org.bussolaacessivel.ui.Formats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

val ANTENNA_TYPES = listOf("Yagi", "Quadra cúbica", "Dipolo", "Vertical", "Log-periódica", "Loop", "Outras")

/** Opções de orientação da frente em relação à marca de referência. */
data class FrontOffsetOption(val id: String, val label: String, val description: String, val degrees: Double?)

val FRONT_OFFSET_OPTIONS = listOf(
    FrontOffsetOption(
        "0", "Mesma direção da marca (0°)",
        "A frente (sentido de maior irradiação) aponta no mesmo sentido da marca de referência.", 0.0
    ),
    FrontOffsetOption(
        "180", "Direção oposta à marca (180°)",
        "A frente aponta no sentido oposto ao da marca. Exemplo: marca no refletor de uma Yagi.", 180.0
    ),
    FrontOffsetOption(
        "90", "90° no sentido horário em relação à marca",
        "A frente fica 90 graus no sentido horário vista de cima a partir da marca.", 90.0
    ),
    FrontOffsetOption(
        "270", "90° no sentido anti-horário em relação à marca",
        "A frente fica 90 graus no sentido anti-horário vista de cima a partir da marca.", 270.0
    ),
    FrontOffsetOption(
        "custom", "Outro valor (0 a 359,9 graus)",
        "Informe o giro da frente em relação à marca, no sentido horário, de 0 a 359,9 graus.", null
    )
)

class AntennaViewModel(private val container: AppContainer) : ViewModel() {
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message
    val antennas: StateFlow<List<AntennaEntity>> = container.antennaRepository.antennas
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun delete(antenna: AntennaEntity) {
        viewModelScope.launch {
            container.antennaRepository.delete(antenna)
            _message.value = "Antena ${antenna.name} excluída."
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Formulário de antena
// ---------------------------------------------------------------------------------------------

data class AntennaFormState(
    val name: String = "",
    val type: String = "Yagi",
    val customType: String = "",
    val band: String = "",
    val frequency: String = "",
    val gain: String = "",
    val polarization: String = "",
    val height: String = "",
    val referenceAzimuth: String = "",
    val offsetOption: String = "0",
    val customOffset: String = "",
    val desiredElevation: String = "",
    val notes: String = "",
    val nameError: String? = null,
    val customTypeError: String? = null,
    val frequencyError: String? = null,
    val gainError: String? = null,
    val heightError: String? = null,
    val referenceAzError: String? = null,
    val offsetError: String? = null,
    val elevationError: String? = null,
    val saving: Boolean = false,
    val saved: Boolean = false
)

class AntennaFormViewModel(
    private val container: AppContainer,
    private val antennaId: Long?
) : ViewModel() {

    private val _state = MutableStateFlow(AntennaFormState())
    val state: StateFlow<AntennaFormState> = _state
    private var existing: AntennaEntity? = null

    init {
        if (antennaId != null) {
            viewModelScope.launch {
                val antenna = container.antennaRepository.getById(antennaId)
                existing = antenna
                if (antenna != null) {
                    _state.value = AntennaFormState(
                        name = antenna.name,
                        type = antenna.type.takeIf { it in ANTENNA_TYPES } ?: "Outras",
                        customType = if (antenna.type in ANTENNA_TYPES) antenna.customType else antenna.type,
                        band = antenna.band,
                        frequency = antenna.frequencyMhz?.let { Formats.decimal(it, 4) } ?: "",
                        gain = antenna.gainDbi?.let { Formats.decimal(it, 2) } ?: "",
                        polarization = antenna.polarization,
                        height = antenna.heightM?.let { Formats.decimal(it, 1) } ?: "",
                        referenceAzimuth = antenna.referenceAzimuthDeg?.let { Formats.decimal(it, 1) } ?: "",
                        offsetOption = optionForOffset(antenna.frontOffsetDeg),
                        customOffset = if (optionForOffset(antenna.frontOffsetDeg) == "custom") Formats.decimal(antenna.frontOffsetDeg, 1) else "",
                        desiredElevation = antenna.desiredElevationDeg?.let { Formats.decimal(it, 1) } ?: "",
                        notes = antenna.notes
                    )
                }
            }
        }
    }

    private fun optionForOffset(offset: Double): String {
        val normalized = AntennaPointing.normalizeFrontOffset(offset)
        return FRONT_OFFSET_OPTIONS.firstOrNull { it.degrees != null && kotlin.math.abs(it.degrees - normalized) < 0.05 }?.id ?: "custom"
    }

    fun update(transform: (AntennaFormState) -> AntennaFormState) {
        _state.value = transform(_state.value)
    }

    fun save() {
        val s = _state.value
        val name = s.name.trim()
        val nameError = if (name.isEmpty()) "Informe o nome da antena." else null

        val customType = s.customType.trim()
        val customTypeError = if (s.type == "Outras" && customType.isEmpty()) "Informe o tipo personalizado da antena." else null

        var frequency: Double? = null
        var frequencyError: String? = null
        if (s.frequency.isNotBlank()) {
            val v = GeoPoint.parseNumber(s.frequency)
            if (v == null || v <= 0.0 || v > 100000.0) frequencyError = "Frequência inválida. Use MHz, maior que zero (ex.: 144,300)." else frequency = v
        }

        var gain: Double? = null
        var gainError: String? = null
        if (s.gain.isNotBlank()) {
            val v = GeoPoint.parseNumber(s.gain)
            if (v == null || v !in -50.0..100.0) gainError = "Ganho inválido. Use dBi, entre -50 e 100 (ex.: 11,2)." else gain = v
        }

        var height: Double? = null
        var heightError: String? = null
        if (s.height.isNotBlank()) {
            val v = GeoPoint.parseNumber(s.height)
            if (v == null || v !in 0.0..1000.0) heightError = "Altura inválida. Use metros, entre 0 e 1000 (ex.: 12)." else height = v
        }

        var referenceAz: Double? = null
        var referenceAzError: String? = null
        if (s.referenceAzimuth.isNotBlank()) {
            val v = GeoPoint.parseNumber(s.referenceAzimuth)
            if (v == null || v !in 0.0..360.0) referenceAzError = "Azimute de referência inválido. Use graus, entre 0 e 360." else referenceAz = AngleMath.normalize360(v)
        }

        val option = FRONT_OFFSET_OPTIONS.firstOrNull { it.id == s.offsetOption }
        var offset: Double? = option?.degrees
        var offsetError: String? = null
        if (offset == null) {
            val v = GeoPoint.parseNumber(s.customOffset)
            if (v == null || v !in 0.0..359.9) {
                offsetError = "Informe o giro da frente em relação à marca, entre 0 e 359,9 graus."
            } else {
                offset = v
            }
        }

        var desiredElevation: Double? = null
        var elevationError: String? = null
        if (s.desiredElevation.isNotBlank()) {
            val v = GeoPoint.parseNumber(s.desiredElevation)
            if (v == null || v !in AntennaPointing.MIN_TILT..AntennaPointing.MAX_TILT) {
                elevationError = "Inclinação inválida. Use graus, entre -90 e 90."
            } else {
                desiredElevation = v
            }
        }

        val hasErrors = nameError != null || customTypeError != null || frequencyError != null || gainError != null ||
            heightError != null || referenceAzError != null || offsetError != null || elevationError != null
        if (hasErrors) {
            _state.value = s.copy(
                nameError = nameError, customTypeError = customTypeError, frequencyError = frequencyError,
                gainError = gainError, heightError = heightError, referenceAzError = referenceAzError,
                offsetError = offsetError, elevationError = elevationError, saving = false
            )
            return
        }

        val entity = AntennaEntity(
            id = existing?.id ?: 0L,
            name = name,
            type = s.type,
            customType = if (s.type == "Outras") customType else "",
            band = s.band.trim(),
            frequencyMhz = frequency,
            gainDbi = gain,
            polarization = s.polarization.trim(),
            heightM = height,
            referenceAzimuthDeg = referenceAz,
            frontOffsetDeg = AntennaPointing.normalizeFrontOffset(offset ?: 0.0),
            desiredElevationDeg = desiredElevation,
            notes = s.notes.trim()
        )
        _state.value = s.copy(
            nameError = null, customTypeError = null, frequencyError = null, gainError = null, heightError = null,
            referenceAzError = null, offsetError = null, elevationError = null, saving = true
        )
        viewModelScope.launch {
            container.antennaRepository.save(entity)
            _state.value = _state.value.copy(saving = false, saved = true)
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Apontamento de antena
// ---------------------------------------------------------------------------------------------

data class AntennaPointingUiState(
    val settings: AppSettings = AppSettings(),
    val antenna: AntennaEntity? = null,
    val reference: ReferenceResolution = ReferenceResolution(
        AzimuthReference.MAGNETIC, AzimuthReference.MAGNETIC, null, "Norte magnético", null
    ),
    val currentPhoneAzimuthDeg: Double? = null,
    val currentFrontAzimuthDeg: Double? = null,
    val requiredPhoneAzimuthDeg: Double? = null,
    val desiredFrontAzimuthDeg: Double? = null,
    val tiltDeg: Double? = null,
    val guidance: GuidanceResult? = null,
    val tiltGuidance: TiltGuidance? = null
)

class AntennaPointingViewModel(
    private val container: AppContainer,
    private val antennaId: Long
) : ViewModel() {

    private data class Targets(val frontAzimuthDeg: Double?, val tiltDeg: Double?)

    private val targets = MutableStateFlow(Targets(null, null))

    private val compassFlow = container.compassDataSource.readings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val antennaFlow = container.antennaRepository.antennas
        .map { list -> list.firstOrNull { it.id == antennaId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val uiState: StateFlow<AntennaPointingUiState> = combine(
        container.settingsRepository.settings,
        compassFlow,
        antennaFlow,
        targets
    ) { settings, compass, antenna, t -> buildState(settings, compass, antenna, t) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AntennaPointingUiState())

    private fun buildState(
        settings: AppSettings,
        compass: CompassState?,
        antenna: AntennaEntity?,
        t: Targets
    ): AntennaPointingUiState {
        val reference = NorthReference.resolve(
            settings.azimuthReference, settings.observerGeoPoint(), System.currentTimeMillis(), container.declinationSource
        )
        val reading = (compass as? CompassState.Active)?.reading
        val phoneAz = reading?.let { NorthReference.apply(it.azimuthMagneticDeg, reference) }
        val offset = antenna?.frontOffsetDeg ?: 0.0
        val frontAz = phoneAz?.let { AntennaPointing.frontAzimuthFromPhone(it, offset) }
        val requiredPhone = t.frontAzimuthDeg?.let { AntennaPointing.requiredPhoneAzimuth(it, offset) }
        val guidance = t.frontAzimuthDeg?.let { desired ->
            PointingGuidance.evaluate(
                desiredAzimuthDeg = desired,
                currentAzimuthDeg = frontAz,
                toleranceDeg = settings.pointingToleranceDeg,
                stability = reading?.stability ?: SensorStability.UNKNOWN,
                accuracy = reading?.accuracy ?: AccuracyLevel.UNKNOWN,
                decimals = settings.azimuthDecimals,
                directionSystem = settings.directionSystem
            )
        }
        val tiltGuidance = t.tiltDeg?.let { desired ->
            AntennaPointing.evaluateTilt(desired, reading?.tiltDeg, settings.pointingToleranceDeg)
        }
        return AntennaPointingUiState(
            settings = settings,
            antenna = antenna,
            reference = reference,
            currentPhoneAzimuthDeg = phoneAz,
            currentFrontAzimuthDeg = frontAz,
            requiredPhoneAzimuthDeg = requiredPhone,
            desiredFrontAzimuthDeg = t.frontAzimuthDeg,
            tiltDeg = reading?.tiltDeg,
            guidance = guidance,
            tiltGuidance = tiltGuidance
        )
    }

    fun setDesiredFrontAzimuth(degrees: Double) {
        targets.value = targets.value.copy(frontAzimuthDeg = AngleMath.normalize360(degrees))
    }

    fun setDesiredTilt(degrees: Double) {
        targets.value = targets.value.copy(tiltDeg = degrees.coerceIn(AntennaPointing.MIN_TILT, AntennaPointing.MAX_TILT))
    }

    fun setTolerance(degrees: Double) {
        viewModelScope.launch { container.settingsRepository.setPointingTolerance(degrees) }
    }
}
