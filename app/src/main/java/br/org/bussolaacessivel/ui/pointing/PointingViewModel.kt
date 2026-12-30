package br.org.bussolaacessivel.ui.pointing

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.org.bussolaacessivel.AppContainer
import br.org.bussolaacessivel.compass.AccuracyLevel
import br.org.bussolaacessivel.compass.AzimuthSpeech
import br.org.bussolaacessivel.compass.CompassState
import br.org.bussolaacessivel.compass.DirectionClassifier
import br.org.bussolaacessivel.compass.SensorStability
import br.org.bussolaacessivel.core.AngleMath
import br.org.bussolaacessivel.core.PortugueseNumbers
import br.org.bussolaacessivel.geo.AzimuthReference
import br.org.bussolaacessivel.geo.NorthReference
import br.org.bussolaacessivel.geo.ReferenceResolution
import br.org.bussolaacessivel.radio.GuidanceResult
import br.org.bussolaacessivel.radio.GuidanceState
import br.org.bussolaacessivel.radio.PointingGuidance
import br.org.bussolaacessivel.storage.AppSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PointingUiState(
    val settings: AppSettings = AppSettings(),
    val compass: CompassState? = null,
    val targetLabel: String = "",
    val desiredAzimuthDeg: Double? = null,
    val reference: ReferenceResolution = ReferenceResolution(
        AzimuthReference.MAGNETIC, AzimuthReference.MAGNETIC, null, "Norte magnético", null
    ),
    val currentAzimuthDeg: Double? = null,
    val currentDirectionName: String? = null,
    val tiltDeg: Double? = null,
    val guidance: GuidanceResult? = null
)

class PointingViewModel(private val container: AppContainer) : ViewModel() {

    private data class Target(val azimuthDeg: Double?, val label: String)

    private val target = MutableStateFlow(Target(null, ""))

    private val compassFlow = container.compassDataSource.readings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val uiState: StateFlow<PointingUiState> = combine(
        container.settingsRepository.settings,
        compassFlow,
        target
    ) { settings, compass, t -> buildState(settings, compass, t) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PointingUiState())

    private fun buildState(settings: AppSettings, compass: CompassState?, t: Target): PointingUiState {
        val reference = NorthReference.resolve(
            settings.azimuthReference, settings.observerGeoPoint(), System.currentTimeMillis(), container.declinationSource
        )
        val reading = (compass as? CompassState.Active)?.reading
        val current = reading?.let { NorthReference.apply(it.azimuthMagneticDeg, reference) }
        val directionName = current?.let { DirectionClassifier.classify(it, settings.directionSystem).name }
        val guidance = t.azimuthDeg?.let { desired ->
            PointingGuidance.evaluate(
                desiredAzimuthDeg = desired,
                currentAzimuthDeg = current,
                toleranceDeg = settings.pointingToleranceDeg,
                stability = reading?.stability ?: SensorStability.UNKNOWN,
                accuracy = reading?.accuracy ?: AccuracyLevel.UNKNOWN,
                decimals = settings.azimuthDecimals,
                directionSystem = settings.directionSystem
            )
        }
        return PointingUiState(
            settings = settings,
            compass = compass,
            targetLabel = t.label,
            desiredAzimuthDeg = t.azimuthDeg,
            reference = reference,
            currentAzimuthDeg = current,
            currentDirectionName = directionName,
            tiltDeg = reading?.tiltDeg,
            guidance = guidance
        )
    }

    fun setTarget(azimuthDeg: Double, label: String) {
        target.value = Target(AngleMath.normalize360(azimuthDeg), label.trim())
    }

    fun setTolerance(degrees: Double) {
        viewModelScope.launch { container.settingsRepository.setPointingTolerance(degrees) }
    }

    /** Texto completo para o botão "Consultar orientação". */
    fun queryMessage(state: PointingUiState): String {
        val g = state.guidance ?: return "Informe o azimute desejado para iniciar o apontamento guiado."
        val parts = mutableListOf<String>()
        parts += "Direção desejada: ${PortugueseNumbers.degreeWords(g.desiredAzimuthDeg, 0)}."
        g.currentAzimuthDeg?.let {
            parts += "Direção atual: ${AzimuthSpeech.spokenAzimuth(it, state.settings.directionSystem, state.settings.azimuthDecimals)}"
        }
        parts += g.spokenMessage
        parts += "Referencial: ${state.reference.label}."
        return parts.joinToString(" ")
    }
}

/** Rótulo curto e objetivo do estado do apontamento. */
fun guidanceStateLabel(state: GuidanceState): String = when (state) {
    GuidanceState.SENSOR_UNAVAILABLE -> "Sensores indisponíveis"
    GuidanceState.SENSOR_UNSTABLE -> "Leitura instável — alinhamento não confirmado"
    GuidanceState.TURN_CLOCKWISE -> "Girar no sentido horário"
    GuidanceState.TURN_COUNTERCLOCKWISE -> "Girar no sentido anti-horário"
    GuidanceState.ALIGNED -> "Direção alinhada"
}
