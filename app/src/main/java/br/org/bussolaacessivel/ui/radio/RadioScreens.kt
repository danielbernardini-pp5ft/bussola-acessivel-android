package br.org.bussolaacessivel.ui.radio

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import br.org.bussolaacessivel.AppContainer
import br.org.bussolaacessivel.core.AngleMath
import br.org.bussolaacessivel.geo.GeoPoint
import br.org.bussolaacessivel.geo.Maidenhead
import br.org.bussolaacessivel.storage.AppSettings
import br.org.bussolaacessivel.storage.StationEntity
import br.org.bussolaacessivel.ui.Formats
import br.org.bussolaacessivel.ui.TestTags
import br.org.bussolaacessivel.ui.components.ActionButton
import br.org.bussolaacessivel.ui.components.AppTextField
import br.org.bussolaacessivel.ui.components.ConfirmDialog
import br.org.bussolaacessivel.ui.components.InfoCard
import br.org.bussolaacessivel.ui.components.ScreenScaffold
import br.org.bussolaacessivel.ui.components.SectionTitle
import br.org.bussolaacessivel.ui.components.StatusBanner
import br.org.bussolaacessivel.ui.components.ValueRow
import br.org.bussolaacessivel.ui.containerViewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

@Composable
fun RadioScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onNewStation: () -> Unit,
    onEditStation: (Long) -> Unit,
    onPoint: (Double, String) -> Unit
) {
    val vm: RadioViewModel = viewModel(factory = containerViewModelFactory(container) { RadioViewModel(it) })
    val state by vm.uiState.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<StationEntity?>(null) }

    ScreenScaffold(title = "Modo Radioamador", testTag = TestTags.RADIO_SCREEN, onBack = onBack) {
        InfoCard("Cadastro e cálculos funcionam sem internet. O locator Maidenhead aceita 4, 6 ou 8 caracteres.")

        SectionTitle("Estação ativa")
        val active = state.activeStation
        if (active == null) {
            InfoCard("Nenhuma estação ativa. Cadastre uma estação e toque em Definir como ativa.")
        } else {
            ValueRow("Origem dos cálculos", "${active.callsign} — ${stationSummary(active)}")
        }

        SectionTitle("Cálculo de azimute e distância")
        AppTextField(
            value = state.targetText,
            onValueChange = vm::onTargetTextChange,
            label = "Locator Maidenhead do destino (ex.: GG66qk)",
            tag = TestTags.TARGET_LOCATOR_FIELD,
            error = state.targetError
        )
        ActionButton(text = "Calcular", onClick = { vm.calculate() }, tag = TestTags.CALCULATE_BUTTON)
        state.calc?.let { calc ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
                    .testTag(TestTags.CALC_RESULT)
                    .semantics(mergeDescendants = true) { }
            ) {
                ValueRow("Origem", calc.fromLabel)
                ValueRow("Destino", calc.targetLocator)
                ValueRow("Azimute inicial", "${AngleMath.formatAzimuth(calc.initialAzimuthDeg, 1)} — ${calc.directionName}")
                ValueRow("Azimute inverso", AngleMath.formatAzimuth(calc.inverseAzimuthDeg, 1))
                ValueRow("Distância geodésica", Formats.km(calc.distanceKm))
            }
            ActionButton(
                text = "Apontar para esta direção",
                onClick = { onPoint(calc.initialAzimuthDeg, "Destino ${calc.targetLocator}") },
                tag = TestTags.CALC_POINT_BUTTON
            )
        }
        state.message?.let { msg ->
            StatusBanner(text = msg, tag = TestTags.MESSAGE_BANNER)
        }

        SectionTitle("Estações cadastradas")
        ActionButton(text = "Nova estação", onClick = onNewStation, tag = TestTags.NEW_STATION_BUTTON)
        if (state.stations.isEmpty()) {
            InfoCard("Nenhuma estação cadastrada.", tag = TestTags.LIST_EMPTY)
        }
        state.stations.forEach { station ->
            StationCard(
                station = station,
                isActive = station.id == active?.id,
                settings = state.settings,
                onActivate = { vm.activate(station) },
                onEdit = { onEditStation(station.id) },
                onDelete = { pendingDelete = station }
            )
        }
    }

    pendingDelete?.let { station ->
        ConfirmDialog(
            title = "Excluir estação",
            text = "Excluir a estação ${station.callsign}? Esta ação não pode ser desfeita.",
            confirmLabel = "Excluir",
            onConfirm = {
                vm.delete(station)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@Composable
private fun StationCard(
    station: StationEntity,
    isActive: Boolean,
    settings: AppSettings,
    onActivate: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) { }
        ) {
            Text(station.callsign, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (station.name.isNotBlank()) {
                Text(station.name, style = MaterialTheme.typography.bodyLarge)
            }
            Text(
                stationSummary(station),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                if (isActive) "Estação ativa" else "Estação inativa",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
            )
        }
        if (!isActive) {
            ActionButton(
                text = "Definir como ativa",
                onClick = onActivate,
                tag = TestTags.stationActivate(station.id),
                secondary = true,
                contentDescription = "Definir ${station.callsign} como estação ativa"
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ActionButton(
                text = "Editar",
                onClick = onEdit,
                tag = TestTags.stationEdit(station.id),
                secondary = true,
                contentDescription = "Editar estação ${station.callsign}",
                modifier = Modifier.weight(1f)
            )
            ActionButton(
                text = "Excluir",
                onClick = onDelete,
                tag = TestTags.stationDelete(station.id),
                secondary = true,
                contentDescription = "Excluir estação ${station.callsign}",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

private fun stationSummary(station: StationEntity): String = buildString {
    val locator = station.effectiveLocator()
    if (locator.isNotEmpty()) append("Locator $locator")
    val point = station.geoPoint()
    if (point != null) {
        if (isNotEmpty()) append(" · ")
        append("latitude ${Formats.decimal(point.latitude, 4)}, longitude ${Formats.decimal(point.longitude, 4)}")
    }
    if (station.altitudeM != 0.0) {
        if (isNotEmpty()) append(" · ")
        append("altitude ${Formats.altitude(station.altitudeM)}")
    }
    if (station.notes.isNotBlank()) append(" · ${station.notes}")
}

// ---------------------------------------------------------------------------------------------
// Formulário de estação
// ---------------------------------------------------------------------------------------------

data class StationFormState(
    val callsign: String = "",
    val name: String = "",
    val locator: String = "",
    val latitude: String = "",
    val longitude: String = "",
    val altitude: String = "",
    val notes: String = "",
    val callsignError: String? = null,
    val locatorError: String? = null,
    val latError: String? = null,
    val lonError: String? = null,
    val altError: String? = null,
    val generalError: String? = null,
    val saving: Boolean = false,
    val saved: Boolean = false
)

class StationFormViewModel(
    private val container: AppContainer,
    private val stationId: Long?
) : ViewModel() {

    private val _state = MutableStateFlow(StationFormState())
    val state: StateFlow<StationFormState> = _state

    private var existing: StationEntity? = null

    init {
        if (stationId != null) {
            viewModelScope.launch {
                val station = container.stationRepository.getById(stationId)
                existing = station
                if (station != null) {
                    _state.value = StationFormState(
                        callsign = station.callsign,
                        name = station.name,
                        locator = station.locator,
                        latitude = station.latitude?.let { Formats.decimal(it, 5) } ?: "",
                        longitude = station.longitude?.let { Formats.decimal(it, 5) } ?: "",
                        altitude = if (station.altitudeM != 0.0) Formats.decimal(station.altitudeM, 1) else "",
                        notes = station.notes
                    )
                }
            }
        }
    }

    fun update(transform: (StationFormState) -> StationFormState) {
        _state.value = transform(_state.value)
    }

    fun save() {
        val s = _state.value
        val callsign = s.callsign.trim()
        val callsignError = if (callsign.isEmpty()) "Informe o indicativo da estação." else null

        val locatorRaw = s.locator.trim()
        var canonical: String? = null
        var locatorError: String? = null
        if (locatorRaw.isNotEmpty()) {
            canonical = Maidenhead.normalize(locatorRaw)
            if (canonical == null) {
                locatorError = "Locator inválido. Use 4, 6 ou 8 caracteres, por exemplo GG66qk."
            }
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
            if (latVal == null) {
                latError = "Latitude inválida. Use graus decimais, entre -90 e 90 (ex.: -23,55)."
            } else if (latVal !in -90.0..90.0) {
                latError = "A latitude deve estar entre -90 e 90 graus."
            }
            if (lonVal == null) {
                lonError = "Longitude inválida. Use graus decimais, entre -180 e 180 (ex.: -46,63)."
            } else if (lonVal !in -180.0..180.0) {
                lonError = "A longitude deve estar entre -180 e 180 graus."
            }
        }

        var altitude = 0.0
        var altError: String? = null
        val altText = s.altitude.trim()
        if (altText.isNotEmpty()) {
            val parsed = GeoPoint.parseNumber(altText)
            if (parsed == null || parsed !in -500.0..10000.0) {
                altError = "Altitude inválida. Use metros, entre -500 e 10000 (ex.: 760)."
            } else {
                altitude = parsed
            }
        }

        val coordsOk = hasCoordsInput && latVal != null && lonVal != null && latError == null && lonError == null
        var generalError: String? = null
        val fieldErrors = callsignError != null || locatorError != null || latError != null || lonError != null || altError != null
        if (!fieldErrors && canonical == null && !coordsOk) {
            generalError = "Informe o locator Maidenhead ou a latitude e a longitude da estação."
        }

        if (fieldErrors || generalError != null) {
            _state.value = s.copy(
                callsignError = callsignError,
                locatorError = locatorError,
                latError = latError,
                lonError = lonError,
                altError = altError,
                generalError = generalError,
                saving = false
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

        val entity = StationEntity(
            id = existing?.id ?: 0L,
            callsign = callsign,
            name = s.name.trim(),
            locator = finalLocator,
            latitude = finalLat,
            longitude = finalLon,
            altitudeM = altitude,
            notes = s.notes.trim()
        )
        _state.value = s.copy(
            callsignError = null, locatorError = null, latError = null, lonError = null,
            altError = null, generalError = null, saving = true
        )
        viewModelScope.launch {
            container.stationRepository.save(entity)
            _state.value = _state.value.copy(saving = false, saved = true)
        }
    }
}

@Composable
fun StationFormScreen(container: AppContainer, stationId: Long?, onDone: () -> Unit) {
    val vm: StationFormViewModel = viewModel(
        key = "station_form_${stationId ?: "new"}",
        factory = containerViewModelFactory(container) { StationFormViewModel(it, stationId) }
    )
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) { if (state.saved) onDone() }

    ScreenScaffold(
        title = if (stationId == null) "Nova estação" else "Editar estação",
        testTag = "screen_station_form",
        onBack = onDone
    ) {
        AppTextField(
            value = state.callsign,
            onValueChange = { v -> vm.update { it.copy(callsign = v, callsignError = null, generalError = null) } },
            label = "Indicativo (obrigatório)",
            tag = TestTags.STATION_CALLSIGN_FIELD,
            error = state.callsignError
        )
        AppTextField(
            value = state.name,
            onValueChange = { v -> vm.update { it.copy(name = v) } },
            label = "Nome da estação",
            tag = TestTags.STATION_NAME_FIELD
        )
        AppTextField(
            value = state.locator,
            onValueChange = { v -> vm.update { it.copy(locator = v, locatorError = null, generalError = null) } },
            label = "Locator Maidenhead (4, 6 ou 8 caracteres)",
            tag = TestTags.STATION_LOCATOR_FIELD,
            error = state.locatorError,
            supportingText = "Se informado sem coordenadas, o centro da célula do locator é usado."
        )
        AppTextField(
            value = state.latitude,
            onValueChange = { v -> vm.update { it.copy(latitude = v, latError = null, generalError = null) } },
            label = "Latitude em graus decimais (ex.: -23,55)",
            tag = TestTags.STATION_LAT_FIELD,
            error = state.latError,
            keyboardType = KeyboardType.Decimal
        )
        AppTextField(
            value = state.longitude,
            onValueChange = { v -> vm.update { it.copy(longitude = v, lonError = null, generalError = null) } },
            label = "Longitude em graus decimais (ex.: -46,63)",
            tag = TestTags.STATION_LON_FIELD,
            error = state.lonError,
            keyboardType = KeyboardType.Decimal
        )
        AppTextField(
            value = state.altitude,
            onValueChange = { v -> vm.update { it.copy(altitude = v, altError = null, generalError = null) } },
            label = "Altitude em metros (opcional)",
            tag = TestTags.STATION_ALT_FIELD,
            error = state.altError,
            keyboardType = KeyboardType.Decimal
        )
        AppTextField(
            value = state.notes,
            onValueChange = { v -> vm.update { it.copy(notes = v) } },
            label = "Observações",
            tag = TestTags.STATION_NOTES_FIELD,
            singleLine = false
        )
        state.generalError?.let { StatusBanner(text = it, isError = true, tag = TestTags.FORM_ERROR) }
        InfoCard("O cadastro fica salvo apenas neste aparelho e funciona sem internet.")
        ActionButton(
            text = "Salvar estação",
            onClick = { vm.save() },
            tag = TestTags.SAVE_STATION_BUTTON,
            enabled = !state.saving
        )
    }
}
