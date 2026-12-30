package br.org.bussolaacessivel.ui.antennas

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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.org.bussolaacessivel.AppContainer
import br.org.bussolaacessivel.antenna.AntennaPointing
import br.org.bussolaacessivel.antenna.TiltState
import br.org.bussolaacessivel.compass.CompassTexts
import br.org.bussolaacessivel.compass.DirectionClassifier
import br.org.bussolaacessivel.core.AngleMath
import br.org.bussolaacessivel.core.PortugueseNumbers
import br.org.bussolaacessivel.geo.GeoPoint
import br.org.bussolaacessivel.radio.GuidanceState
import br.org.bussolaacessivel.storage.AntennaEntity
import br.org.bussolaacessivel.ui.Formats
import br.org.bussolaacessivel.ui.TestTags
import br.org.bussolaacessivel.ui.components.ActionButton
import br.org.bussolaacessivel.ui.components.AppTextField
import br.org.bussolaacessivel.ui.components.ConfirmDialog
import br.org.bussolaacessivel.ui.components.InfoCard
import br.org.bussolaacessivel.ui.components.RadioOptionRow
import br.org.bussolaacessivel.ui.components.ScreenScaffold
import br.org.bussolaacessivel.ui.components.SectionTitle
import br.org.bussolaacessivel.ui.components.StatusBanner
import br.org.bussolaacessivel.ui.components.ValueRow
import br.org.bussolaacessivel.ui.containerViewModelFactory
import br.org.bussolaacessivel.ui.pointing.guidanceStateLabel
import kotlin.math.abs

@Composable
fun AntennasScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onNewAntenna: () -> Unit,
    onEditAntenna: (Long) -> Unit,
    onPointAntenna: (Long) -> Unit
) {
    val vm: AntennaViewModel = viewModel(factory = containerViewModelFactory(container) { AntennaViewModel(it) })
    val antennas by vm.antennas.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()
    var pendingDelete by remember { mutableStateOf<AntennaEntity?>(null) }

    ScreenScaffold(title = "Antenas", testTag = TestTags.ANTENNAS_SCREEN, onBack = onBack) {
        InfoCard(
            "Cadastro e apontamento de antenas direcionais, com orientação da frente em relação à marca de referência e controle de inclinação. Funciona sem internet."
        )
        ActionButton(text = "Nova antena", onClick = onNewAntenna, tag = TestTags.NEW_ANTENNA_BUTTON)
        message?.let { StatusBanner(text = it, tag = TestTags.MESSAGE_BANNER) }
        if (antennas.isEmpty()) {
            InfoCard("Nenhuma antena cadastrada.", tag = TestTags.LIST_EMPTY)
        }
        antennas.forEach { antenna ->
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
                    Text(antenna.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        antennaSummary(antenna),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                ActionButton(
                    text = "Apontar antena",
                    onClick = { onPointAntenna(antenna.id) },
                    tag = TestTags.antennaPoint(antenna.id),
                    contentDescription = "Apontar antena ${antenna.name}"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ActionButton(
                        text = "Editar",
                        onClick = { onEditAntenna(antenna.id) },
                        tag = TestTags.antennaEdit(antenna.id),
                        secondary = true,
                        contentDescription = "Editar antena ${antenna.name}",
                        modifier = Modifier.weight(1f)
                    )
                    ActionButton(
                        text = "Excluir",
                        onClick = { pendingDelete = antenna },
                        tag = TestTags.antennaDelete(antenna.id),
                        secondary = true,
                        contentDescription = "Excluir antena ${antenna.name}",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    pendingDelete?.let { antenna ->
        ConfirmDialog(
            title = "Excluir antena",
            text = "Excluir a antena ${antenna.name}? Esta ação não pode ser desfeita.",
            confirmLabel = "Excluir",
            onConfirm = {
                vm.delete(antenna)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

private fun antennaSummary(antenna: AntennaEntity): String = buildList {
    add("Tipo: ${antenna.displayType}")
    if (antenna.band.isNotBlank()) add("Banda: ${antenna.band}")
    if (antenna.frequencyMhz != null) add("Frequência: ${Formats.mhz(antenna.frequencyMhz)}")
    if (antenna.gainDbi != null) add("Ganho: ${Formats.decimal(antenna.gainDbi, 1)} dBi")
    if (antenna.polarization.isNotBlank()) add("Polarização: ${antenna.polarization}")
    if (antenna.heightM != null) add("Altura de instalação: ${Formats.meters(antenna.heightM)}")
    if (antenna.referenceAzimuthDeg != null) add("Azimute de referência: ${AngleMath.formatAzimuth(antenna.referenceAzimuthDeg, 1)}")
    add(AntennaPointing.describeFrontOffset(antenna.frontOffsetDeg))
    if (antenna.desiredElevationDeg != null) add("Inclinação desejada: ${AngleMath.formatAngle(antenna.desiredElevationDeg, 1)}")
    if (antenna.notes.isNotBlank()) add("Observações: ${antenna.notes}")
}.joinToString("\n")

// ---------------------------------------------------------------------------------------------
// Formulário de antena
// ---------------------------------------------------------------------------------------------

@Composable
fun AntennaFormScreen(container: AppContainer, antennaId: Long?, onDone: () -> Unit) {
    val vm: AntennaFormViewModel = viewModel(
        key = "antenna_form_${antennaId ?: "new"}",
        factory = containerViewModelFactory(container) { AntennaFormViewModel(it, antennaId) }
    )
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) { if (state.saved) onDone() }

    ScreenScaffold(
        title = if (antennaId == null) "Nova antena" else "Editar antena",
        testTag = "screen_antenna_form",
        onBack = onDone
    ) {
        AppTextField(
            value = state.name,
            onValueChange = { v -> vm.update { it.copy(name = v, nameError = null) } },
            label = "Nome da antena (obrigatório)",
            tag = TestTags.ANTENNA_NAME_FIELD,
            error = state.nameError
        )

        SectionTitle("Tipo de antena")
        ANTENNA_TYPES.forEachIndexed { index, type ->
            RadioOptionRow(
                label = type,
                selected = state.type == type,
                onSelect = { vm.update { it.copy(type = type, customTypeError = null) } },
                tag = TestTags.ANTENNA_TYPE_OPTION_PREFIX + index
            )
        }
        if (state.type == "Outras") {
            AppTextField(
                value = state.customType,
                onValueChange = { v -> vm.update { it.copy(customType = v, customTypeError = null) } },
                label = "Tipo personalizado (obrigatório)",
                tag = TestTags.ANTENNA_CUSTOM_TYPE_FIELD,
                error = state.customTypeError
            )
        }

        AppTextField(
            value = state.band,
            onValueChange = { v -> vm.update { it.copy(band = v) } },
            label = "Banda (ex.: 2 m, 70 cm, 20 m)",
            tag = TestTags.ANTENNA_BAND_FIELD
        )
        AppTextField(
            value = state.frequency,
            onValueChange = { v -> vm.update { it.copy(frequency = v, frequencyError = null) } },
            label = "Frequência em MHz (opcional)",
            tag = TestTags.ANTENNA_FREQ_FIELD,
            error = state.frequencyError,
            keyboardType = KeyboardType.Decimal
        )
        AppTextField(
            value = state.gain,
            onValueChange = { v -> vm.update { it.copy(gain = v, gainError = null) } },
            label = "Ganho em dBi (opcional)",
            tag = TestTags.ANTENNA_GAIN_FIELD,
            error = state.gainError,
            keyboardType = KeyboardType.Decimal
        )
        AppTextField(
            value = state.polarization,
            onValueChange = { v -> vm.update { it.copy(polarization = v) } },
            label = "Polarização (ex.: horizontal, vertical, circular)",
            tag = TestTags.ANTENNA_POL_FIELD
        )
        AppTextField(
            value = state.height,
            onValueChange = { v -> vm.update { it.copy(height = v, heightError = null) } },
            label = "Altura de instalação em metros (opcional)",
            tag = TestTags.ANTENNA_HEIGHT_FIELD,
            error = state.heightError,
            keyboardType = KeyboardType.Decimal
        )
        AppTextField(
            value = state.referenceAzimuth,
            onValueChange = { v -> vm.update { it.copy(referenceAzimuth = v, referenceAzError = null) } },
            label = "Azimute de referência da antena em graus (opcional)",
            tag = TestTags.ANTENNA_REF_AZ_FIELD,
            error = state.referenceAzError,
            keyboardType = KeyboardType.Decimal,
            supportingText = "Direção para onde a marca de referência aponta, quando conhecida."
        )

        SectionTitle("Orientação da frente da antena")
        InfoCard(
            "A frente é o sentido de maior irradiação (nas Yagis e log-periódicas, o lado dos diretores; o refletor fica atrás). " +
                "A borda superior do telefone será encostada na marca de referência, apontando no sentido dela. " +
                "Informe o giro da frente em relação à marca, no sentido horário, vendo a antena de cima."
        )
        FRONT_OFFSET_OPTIONS.forEach { option ->
            RadioOptionRow(
                label = option.label,
                description = option.description,
                selected = state.offsetOption == option.id,
                onSelect = { vm.update { it.copy(offsetOption = option.id, offsetError = null) } },
                tag = TestTags.ANTENNA_OFFSET_PREFIX + option.id
            )
        }
        if (state.offsetOption == "custom") {
            AppTextField(
                value = state.customOffset,
                onValueChange = { v -> vm.update { it.copy(customOffset = v, offsetError = null) } },
                label = "Giro da frente em relação à marca (0 a 359,9 graus, sentido horário)",
                tag = TestTags.ANTENNA_CUSTOM_OFFSET_FIELD,
                error = state.offsetError,
                keyboardType = KeyboardType.Decimal
            )
        }

        SectionTitle("Inclinação")
        AppTextField(
            value = state.desiredElevation,
            onValueChange = { v -> vm.update { it.copy(desiredElevation = v, elevationError = null) } },
            label = "Inclinação desejada da antena em graus (opcional, -90 a 90)",
            tag = TestTags.ANTENNA_ELEV_FIELD,
            error = state.elevationError,
            keyboardType = KeyboardType.Decimal,
            supportingText = "Inclinação física da antena (positivo = frente levantada). Não confundir com elevação geográfica de satélites."
        )
        AppTextField(
            value = state.notes,
            onValueChange = { v -> vm.update { it.copy(notes = v) } },
            label = "Observações",
            tag = TestTags.ANTENNA_NOTES_FIELD,
            singleLine = false
        )
        InfoCard(
            "Atenção: componentes metálicos, cabos de alimentação, ímãs e estruturas de antenas podem interferir no magnetômetro. " +
                "Mantenha o telefone afastado dessas fontes durante o apontamento."
        )
        ActionButton(
            text = "Salvar antena",
            onClick = { vm.save() },
            tag = TestTags.SAVE_ANTENNA_BUTTON,
            enabled = !state.saving
        )
    }
}

// ---------------------------------------------------------------------------------------------
// Apontamento de antena
// ---------------------------------------------------------------------------------------------

@Composable
fun AntennaPointingScreen(container: AppContainer, antennaId: Long, onBack: () -> Unit) {
    val vm: AntennaPointingViewModel = viewModel(
        key = "antenna_pointing_$antennaId",
        factory = containerViewModelFactory(container) { AntennaPointingViewModel(it, antennaId) }
    )
    val state by vm.uiState.collectAsStateWithLifecycle()
    val view = LocalView.current
    val settings = state.settings
    val decimals = settings.azimuthDecimals

    var targetText by remember { mutableStateOf("") }
    var tiltText by remember { mutableStateOf("") }
    var targetError by remember { mutableStateOf<String?>(null) }
    var tiltError by remember { mutableStateOf<String?>(null) }
    var prefilled by remember { mutableStateOf(false) }

    val antenna = state.antenna
    LaunchedEffect(antenna?.id, antenna?.referenceAzimuthDeg, antenna?.desiredElevationDeg) {
        val a = antenna ?: return@LaunchedEffect
        if (!prefilled) {
            prefilled = true
            val azimuth = a.referenceAzimuthDeg
            if (azimuth != null) {
                targetText = Formats.decimal(AngleMath.normalize360(azimuth), 1)
                vm.setDesiredFrontAzimuth(azimuth)
            }
            val tilt = a.desiredElevationDeg
            if (tilt != null) {
                tiltText = Formats.decimal(tilt, 1)
                vm.setDesiredTilt(tilt)
            }
        }
    }

    fun applyTarget() {
        val value = GeoPoint.parseNumber(targetText)
        if (value == null || value < 0.0 || value > 360.0) {
            targetError = "Informe o azimute desejado da frente, entre 0 e 360 graus."
            return
        }
        targetError = null
        vm.setDesiredFrontAzimuth(value)
    }

    fun applyTilt() {
        val value = GeoPoint.parseNumber(tiltText)
        if (value == null || value !in -90.0..90.0) {
            tiltError = "Informe a inclinação desejada, entre -90 e 90 graus."
            return
        }
        tiltError = null
        vm.setDesiredTilt(value)
    }

    ScreenScaffold(title = "Apontamento de antena", testTag = "screen_antenna_pointing", onBack = onBack) {
        StatusBanner(
            text = CompassTexts.referenceSummary(state.reference.label, state.reference.note),
            tag = TestTags.REFERENCE_LABEL
        )
        if (antenna == null) {
            InfoCard("Antena não encontrada. Volte à lista de antenas.")
            return@ScreenScaffold
        }

        ValueRow("Antena", "${antenna.name} — ${antenna.displayType}")
        ValueRow("Orientação da frente", AntennaPointing.describeFrontOffset(antenna.frontOffsetDeg))
        InfoCard(text = frontExplanation(antenna), tag = TestTags.ANTENNA_FRONT_INFO)

        SectionTitle("Direção desejada para a frente da antena")
        AppTextField(
            value = targetText,
            onValueChange = { targetText = it; targetError = null },
            label = "Azimute desejado da frente em graus (0 a 360)",
            tag = TestTags.ANTENNA_TARGET_FIELD,
            error = targetError,
            keyboardType = KeyboardType.Decimal
        )
        ActionButton(text = "Usar este azimute", onClick = { applyTarget() }, tag = TestTags.ANTENNA_APPLY_BUTTON)

        val guidance = state.guidance
        if (guidance != null) {
            Text(
                text = guidanceStateLabel(guidance.state),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = if (guidance.state == GuidanceState.ALIGNED) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TestTags.POINTING_STATE)
                    .semantics { liveRegion = LiveRegionMode.Polite }
            )
            StatusBanner(
                text = guidance.message,
                tag = TestTags.ANTENNA_POINT_RESULT,
                isError = guidance.state == GuidanceState.SENSOR_UNSTABLE || guidance.state == GuidanceState.SENSOR_UNAVAILABLE
            )
            ActionButton(
                text = "Consultar orientação",
                onClick = {
                    val parts = mutableListOf<String>()
                    parts += "Frente desejada da antena: ${PortugueseNumbers.degreeWords(guidance.desiredAzimuthDeg, 0)}."
                    guidance.currentAzimuthDeg?.let {
                        parts += "Frente atual: ${br.org.bussolaacessivel.compass.AzimuthSpeech.spokenAzimuth(it, settings.directionSystem, decimals)}"
                    }
                    state.requiredPhoneAzimuthDeg?.let {
                        parts += "Para isso, a borda superior do telefone deve indicar ${PortugueseNumbers.degreeWords(it, 0)}."
                    }
                    parts += guidance.spokenMessage
                    parts += "Referencial: ${state.reference.label}."
                    view.announceForAccessibility(parts.joinToString(" "))
                },
                tag = TestTags.POINTING_QUERY_BUTTON,
                secondary = true
            )
            ValueRow(
                label = "Frente da antena agora",
                value = state.currentFrontAzimuthDeg?.let {
                    "${AngleMath.formatAzimuth(it, decimals)} — ${DirectionClassifier.classify(it, settings.directionSystem).name}"
                } ?: "Indisponível"
            )
            ValueRow(
                label = "Frente desejada",
                value = "${AngleMath.formatAzimuth(guidance.desiredAzimuthDeg, decimals)} — " +
                    DirectionClassifier.classify(guidance.desiredAzimuthDeg, settings.directionSystem).name
            )
            ValueRow(
                label = "Azimute que o telefone deve indicar (na marca de referência)",
                value = state.requiredPhoneAzimuthDeg?.let { AngleMath.formatAzimuth(it, decimals) } ?: "—"
            )
            ValueRow(
                label = "Telefone apontando agora",
                value = state.currentPhoneAzimuthDeg?.let { AngleMath.formatAzimuth(it, decimals) } ?: "Indisponível"
            )
        } else {
            InfoCard(
                "Informe o azimute desejado para a frente da antena e toque em Usar este azimute. " +
                    "O aplicativo mostra para onde o telefone deve apontar, considerando o giro configurado entre a frente e a marca de referência."
            )
        }

        SectionTitle("Inclinação da antena")
        AppTextField(
            value = tiltText,
            onValueChange = { tiltText = it; tiltError = null },
            label = "Inclinação desejada em graus (-90 a 90; positivo = frente levantada)",
            tag = TestTags.ANTENNA_TILT_TARGET_FIELD,
            error = tiltError,
            keyboardType = KeyboardType.Decimal
        )
        ActionButton(
            text = "Usar esta inclinação",
            onClick = { applyTilt() },
            tag = TestTags.ANTENNA_APPLY_TILT_BUTTON,
            secondary = true
        )
        state.tiltGuidance?.let { tilt ->
            ValueRow(
                label = "Inclinação atual do telefone (borda superior)",
                value = state.tiltDeg?.let { AngleMath.formatAngle(it, 0) } ?: "Indisponível",
                tag = TestTags.TILT_CURRENT
            )
            ValueRow("Inclinação desejada", AngleMath.formatAngle(tilt.desiredTiltDeg, 0))
            ValueRow("Diferença de inclinação", tilt.differenceDeg?.let { AngleMath.formatAngle(it, 0) } ?: "—")
            StatusBanner(
                text = tilt.message,
                tag = TestTags.TILT_GUIDANCE,
                isError = tilt.state == TiltState.UNKNOWN
            )
            InfoCard(
                "A inclinação medida é a da borda superior do telefone em relação ao horizonte, não a elevação geográfica de satélites. " +
                    "O sensor do telefone tem precisão de poucos graus e depende de apoio firme; não substitui instrumento de medição calibrado."
            )
        }

        SectionTitle("Tolerância")
        listOf(3, 5, 10, 15).forEach { degrees ->
            RadioOptionRow(
                label = "$degrees graus",
                selected = abs(settings.pointingToleranceDeg - degrees) < 0.01,
                onSelect = { vm.setTolerance(degrees.toDouble()) },
                tag = TestTags.tolerancia(degrees)
            )
        }

        SectionTitle("Segurança de leitura")
        StatusBanner(
            text = "Atenção: componentes metálicos da antena, cabos de alimentação, ímãs e estruturas metálicas podem interferir no magnetômetro. " +
                "Mantenha o telefone afastado dessas fontes e observe o aviso de interferência na tela Bússola."
        )
    }
}

private fun frontExplanation(antenna: AntennaEntity): String {
    val specific = when (antenna.displayType) {
        "Yagi" -> "Numa Yagi, a frente é o lado dos diretores (elementos mais curtos e numerosos). O refletor (elemento mais longo) fica atrás."
        "Quadra cúbica" -> "Na quadra cúbica, como na Yagi, o refletor fica atrás e os elementos mais curtos ficam na frente."
        "Dipolo" -> "No dipolo, a irradiação máxima é perpendicular ao fio, nos dois sentidos. Se houver uso direcional, ele depende da montagem."
        "Vertical" -> "A antena vertical irradia em todas as direções no plano horizontal. O azimute serve apenas como referência de montagem; a inclinação também é só de referência."
        "Log-periódica" -> "Na log-periódica, a frente é o lado dos elementos mais curtos."
        "Loop" -> "No loop, a frente depende da montagem. Use a marca de referência definida no cadastro."
        else -> "Use a marca de referência definida no cadastro."
    }
    return "$specific Encoste a borda superior do telefone na marca de referência da antena, apontando no sentido da marca, " +
        "com o telefone na horizontal e a tela para cima. O aplicativo converte o azimute do telefone no azimute da frente."
}
