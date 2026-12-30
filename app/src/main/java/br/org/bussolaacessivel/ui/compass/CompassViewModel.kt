package br.org.bussolaacessivel.ui.compass

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import br.org.bussolaacessivel.AppContainer
import br.org.bussolaacessivel.compass.AzimuthSpeech
import br.org.bussolaacessivel.compass.CompassState
import br.org.bussolaacessivel.compass.DirectionClassifier
import br.org.bussolaacessivel.compass.ProcessedReading
import br.org.bussolaacessivel.compass.SensorAvailability
import br.org.bussolaacessivel.geo.AzimuthReference
import br.org.bussolaacessivel.geo.NorthReference
import br.org.bussolaacessivel.geo.ReferenceResolution
import br.org.bussolaacessivel.storage.AppSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class CompassUiState(
    val settings: AppSettings = AppSettings(),
    val availability: SensorAvailability = SensorAvailability(),
    val compass: CompassState? = null,
    val reference: ReferenceResolution = ReferenceResolution(
        AzimuthReference.MAGNETIC, AzimuthReference.MAGNETIC, null, "Norte magnético", null
    ),
    val displayedAzimuthDeg: Double? = null,
    val directionName: String? = null,
    val spoken: String = ""
) {
    val reading: ProcessedReading? get() = (compass as? CompassState.Active)?.reading
    val unavailableMessage: String? get() = (compass as? CompassState.Unavailable)?.message
}

class CompassViewModel(private val container: AppContainer) : ViewModel() {

    private val availability = container.compassDataSource.availability()

    val uiState: StateFlow<CompassUiState> = combine(
        container.settingsRepository.settings,
        container.compassDataSource.readings()
    ) { settings, compass -> buildState(settings, compass) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CompassUiState(availability = availability))

    private fun buildState(settings: AppSettings, compass: CompassState?): CompassUiState {
        val reference = NorthReference.resolve(
            requested = settings.azimuthReference,
            location = settings.observerGeoPoint(),
            epochMillis = System.currentTimeMillis(),
            declinationSource = container.declinationSource
        )
        val reading = (compass as? CompassState.Active)?.reading
        val azimuth = reading?.let { NorthReference.apply(it.azimuthMagneticDeg, reference) }
        val direction = azimuth?.let { DirectionClassifier.classify(it, settings.directionSystem) }
        val spoken = if (compass is CompassState.Unavailable || azimuth == null) {
            ""
        } else {
            "Direção atual: ${AzimuthSpeech.spokenAzimuth(azimuth, settings.directionSystem, settings.azimuthDecimals)} Referencial: ${reference.label}."
        }
        return CompassUiState(
            settings = settings,
            availability = availability,
            compass = compass,
            reference = reference,
            displayedAzimuthDeg = azimuth,
            directionName = direction?.name,
            spoken = spoken
        )
    }

    /** Texto completo anunciado pelo botão "Consultar direção". */
    fun queryMessage(state: CompassUiState): String {
        state.unavailableMessage?.let { return it }
        if (state.compass == null) return "Aguardando leitura dos sensores."
        return state.spoken.ifEmpty { "Aguardando leitura dos sensores." }
    }
}
