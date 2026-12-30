package br.org.bussolaacessivel.ui.repeaters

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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.org.bussolaacessivel.AppContainer
import br.org.bussolaacessivel.core.AngleMath
import br.org.bussolaacessivel.storage.RepeaterEntity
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

@Composable
fun RepeatersScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onNewRepeater: () -> Unit,
    onEditRepeater: (Long) -> Unit,
    onPoint: (Double, String) -> Unit
) {
    val vm: RepeaterViewModel = viewModel(factory = containerViewModelFactory(container) { RepeaterViewModel(it) })
    val state by vm.uiState.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<RepeaterEntity?>(null) }

    ScreenScaffold(title = "Repetidoras", testTag = TestTags.REPEATERS_SCREEN, onBack = onBack) {
        InfoCard(
            "Cadastro de repetidoras com offset calculado automaticamente e cálculo de azimute, azimute inverso e distância. Funciona sem internet."
        )
        if (state.origin == null) {
            StatusBanner("Nenhuma origem definida. Informe a localização do observador em Configurações ou defina uma estação ativa no Modo Radioamador para calcular azimute e distância.")
        } else {
            ValueRow("Origem dos cálculos", state.originLabel)
        }
        ActionButton(text = "Nova repetidora", onClick = onNewRepeater, tag = TestTags.NEW_REPEATER_BUTTON)
        state.message?.let { StatusBanner(text = it, tag = TestTags.MESSAGE_BANNER) }
        if (state.repeaters.isEmpty()) {
            InfoCard("Nenhuma repetidora cadastrada.", tag = TestTags.LIST_EMPTY)
        }
        state.repeaters.forEach { repeater ->
            val calc = repeaterCalc(state.origin, repeater, state.settings.directionSystem)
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
                    Text(repeater.callsign, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        repeaterSummary(repeater),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (calc != null) {
                        Text(
                            "Azimute inicial: ${AngleMath.formatAzimuth(calc.initialAzimuthDeg, 1)} — ${calc.directionName}. " +
                                "Azimute inverso: ${AngleMath.formatAzimuth(calc.inverseAzimuthDeg, 1)}. " +
                                "Distância: ${Formats.km(calc.distanceKm)}.",
                            style = MaterialTheme.typography.bodyLarge
                        )
                    } else if (state.origin != null) {
                        Text("Localização da repetidora não informada. Edite o cadastro para calcular azimute e distância.", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (calc != null) {
                    ActionButton(
                        text = "Apontar repetidora",
                        onClick = { onPoint(calc.initialAzimuthDeg, "Repetidora ${repeater.callsign}") },
                        tag = TestTags.repeaterPoint(repeater.id),
                        contentDescription = "Apontar para a repetidora ${repeater.callsign}"
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ActionButton(
                        text = "Editar",
                        onClick = { onEditRepeater(repeater.id) },
                        tag = TestTags.repeaterEdit(repeater.id),
                        secondary = true,
                        contentDescription = "Editar repetidora ${repeater.callsign}",
                        modifier = Modifier.weight(1f)
                    )
                    ActionButton(
                        text = "Excluir",
                        onClick = { pendingDelete = repeater },
                        tag = TestTags.repeaterDelete(repeater.id),
                        secondary = true,
                        contentDescription = "Excluir repetidora ${repeater.callsign}",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    pendingDelete?.let { repeater ->
        ConfirmDialog(
            title = "Excluir repetidora",
            text = "Excluir a repetidora ${repeater.callsign}? Esta ação não pode ser desfeita.",
            confirmLabel = "Excluir",
            onConfirm = {
                vm.delete(repeater)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

private fun repeaterSummary(repeater: RepeaterEntity): String = buildList {
    if (repeater.inputFrequencyMhz != null) add("Entrada: ${Formats.mhz(repeater.inputFrequencyMhz)}")
    if (repeater.outputFrequencyMhz != null) add("Saída: ${Formats.mhz(repeater.outputFrequencyMhz)}")
    if (repeater.offsetMhz != null) add("Offset: ${Formats.offsetMhz(repeater.offsetMhz)}")
    if (repeater.ctcssToneHz != null) add("Subtom: ${Formats.decimal(repeater.ctcssToneHz, 1)} Hz")
    val locator = repeater.effectiveLocator()
    if (locator.isNotEmpty()) add("Locator: $locator")
    val point = repeater.geoPoint()
    if (point != null && repeater.latitude != null && repeater.longitude != null) {
        add("Latitude ${Formats.decimal(point.latitude, 4)}, longitude ${Formats.decimal(point.longitude, 4)}")
    }
    if (repeater.altitudeM != 0.0) add("Altitude: ${Formats.altitude(repeater.altitudeM)}")
    if (repeater.notes.isNotBlank()) add("Observações: ${repeater.notes}")
}.joinToString("\n")

// ---------------------------------------------------------------------------------------------
// Formulário de repetidora
// ---------------------------------------------------------------------------------------------

@Composable
fun RepeaterFormScreen(container: AppContainer, repeaterId: Long?, onDone: () -> Unit) {
    val vm: RepeaterFormViewModel = viewModel(
        key = "repeater_form_${repeaterId ?: "new"}",
        factory = containerViewModelFactory(container) { RepeaterFormViewModel(it, repeaterId) }
    )
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) { if (state.saved) onDone() }

    ScreenScaffold(
        title = if (repeaterId == null) "Nova repetidora" else "Editar repetidora",
        testTag = "screen_repeater_form",
        onBack = onDone
    ) {
        AppTextField(
            value = state.callsign,
            onValueChange = { v -> vm.update { it.copy(callsign = v, callsignError = null) } },
            label = "Indicativo da repetidora (obrigatório)",
            tag = TestTags.REPEATER_CALLSIGN_FIELD,
            error = state.callsignError
        )
        AppTextField(
            value = state.inputFrequency,
            onValueChange = { v -> vm.update { it.copy(inputFrequency = v, inputError = null) } },
            label = "Frequência de entrada em MHz (ex.: 146,500)",
            tag = TestTags.REPEATER_INPUT_FIELD,
            error = state.inputError,
            keyboardType = KeyboardType.Decimal
        )
        AppTextField(
            value = state.outputFrequency,
            onValueChange = { v -> vm.update { it.copy(outputFrequency = v, outputError = null) } },
            label = "Frequência de saída em MHz (ex.: 146,900)",
            tag = TestTags.REPEATER_OUTPUT_FIELD,
            error = state.outputError,
            keyboardType = KeyboardType.Decimal
        )
        ValueRow(
            label = "Offset calculado automaticamente (saída menos entrada)",
            value = Formats.offsetMhz(computedOffsetMhz(state))
        )
        AppTextField(
            value = state.tone,
            onValueChange = { v -> vm.update { it.copy(tone = v, toneError = null) } },
            label = "Subtom CTCSS em Hz (opcional, ex.: 88,5)",
            tag = TestTags.REPEATER_TONE_FIELD,
            error = state.toneError,
            keyboardType = KeyboardType.Decimal
        )
        AppTextField(
            value = state.locator,
            onValueChange = { v -> vm.update { it.copy(locator = v, locatorError = null, generalError = null) } },
            label = "Locator Maidenhead (4, 6 ou 8 caracteres)",
            tag = TestTags.REPEATER_LOCATOR_FIELD,
            error = state.locatorError
        )
        AppTextField(
            value = state.latitude,
            onValueChange = { v -> vm.update { it.copy(latitude = v, latError = null, generalError = null) } },
            label = "Latitude em graus decimais (ex.: -23,55)",
            tag = TestTags.REPEATER_LAT_FIELD,
            error = state.latError,
            keyboardType = KeyboardType.Decimal
        )
        AppTextField(
            value = state.longitude,
            onValueChange = { v -> vm.update { it.copy(longitude = v, lonError = null, generalError = null) } },
            label = "Longitude em graus decimais (ex.: -46,63)",
            tag = TestTags.REPEATER_LON_FIELD,
            error = state.lonError,
            keyboardType = KeyboardType.Decimal
        )
        AppTextField(
            value = state.altitude,
            onValueChange = { v -> vm.update { it.copy(altitude = v, altError = null) } },
            label = "Altitude em metros (opcional)",
            tag = TestTags.REPEATER_ALT_FIELD,
            error = state.altError,
            keyboardType = KeyboardType.Decimal
        )
        AppTextField(
            value = state.notes,
            onValueChange = { v -> vm.update { it.copy(notes = v) } },
            label = "Observações",
            tag = TestTags.REPEATER_NOTES_FIELD,
            singleLine = false
        )
        state.generalError?.let { StatusBanner(text = it, isError = true, tag = TestTags.FORM_ERROR) }
        InfoCard("Informe o locator Maidenhead ou a latitude e a longitude. Se informar o locator sem coordenadas, o centro da célula é usado.")
        ActionButton(
            text = "Salvar repetidora",
            onClick = { vm.save() },
            tag = TestTags.SAVE_REPEATER_BUTTON,
            enabled = !state.saving
        )
    }
}
