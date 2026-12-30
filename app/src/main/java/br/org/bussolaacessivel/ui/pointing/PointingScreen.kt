package br.org.bussolaacessivel.ui.pointing

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.org.bussolaacessivel.AppContainer
import br.org.bussolaacessivel.compass.CompassTexts
import br.org.bussolaacessivel.compass.DirectionClassifier
import br.org.bussolaacessivel.core.AngleMath
import br.org.bussolaacessivel.geo.GeoPoint
import br.org.bussolaacessivel.radio.GuidanceState
import br.org.bussolaacessivel.ui.TestTags
import br.org.bussolaacessivel.ui.components.ActionButton
import br.org.bussolaacessivel.ui.components.AppTextField
import br.org.bussolaacessivel.ui.components.InfoCard
import br.org.bussolaacessivel.ui.components.RadioOptionRow
import br.org.bussolaacessivel.ui.components.ScreenScaffold
import br.org.bussolaacessivel.ui.components.SectionTitle
import br.org.bussolaacessivel.ui.components.StatusBanner
import br.org.bussolaacessivel.ui.components.ValueRow
import br.org.bussolaacessivel.ui.containerViewModelFactory
import br.org.bussolaacessivel.ui.haptics.Haptics
import java.util.Locale
import kotlin.math.abs

/** Apontamento guiado genérico: compara o azimute atual com o azimute desejado. */
@Composable
fun PointingScreen(
    container: AppContainer,
    initialAzimuth: Double?,
    targetLabel: String,
    onBack: () -> Unit
) {
    val vm: PointingViewModel = viewModel(factory = containerViewModelFactory(container) { PointingViewModel(it) })
    val state by vm.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val view = LocalView.current
    val haptics = remember { Haptics(context) }
    val settings = state.settings
    val decimals = settings.azimuthDecimals

    var targetText by remember { mutableStateOf("") }
    var targetError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(initialAzimuth) {
        if (initialAzimuth != null) {
            val normalized = AngleMath.normalize360(initialAzimuth)
            targetText = String.format(Locale.ROOT, "%.1f", normalized).replace('.', ',')
            vm.setTarget(normalized, targetLabel)
        }
    }

    fun applyTarget() {
        val value = GeoPoint.parseNumber(targetText)
        if (value == null) {
            targetError = "Informe um azimute em graus, entre 0 e 360. Exemplo: 135."
            return
        }
        if (value < 0.0 || value > 360.0) {
            targetError = "O azimute deve estar entre 0 e 360 graus."
            return
        }
        targetError = null
        vm.setTarget(value, state.targetLabel)
    }

    val guidance = state.guidance

    // Feedback tátil do apontamento: padrão distinto ao alinhar e ao atingir o alvo com precisão (≤ 1°).
    var previousState by remember { mutableStateOf<GuidanceState?>(null) }
    var previousNear by remember { mutableStateOf(false) }
    LaunchedEffect(guidance?.state, guidance?.absDifferenceDeg, settings.hapticAligned, settings.hapticTarget) {
        val g = guidance ?: return@LaunchedEffect
        val near = g.state == GuidanceState.ALIGNED && (g.absDifferenceDeg ?: 99.0) <= 1.0
        if (g.state == GuidanceState.ALIGNED && previousState != GuidanceState.ALIGNED && settings.hapticAligned) {
            haptics.aligned()
        }
        if (near && !previousNear && settings.hapticTarget) {
            haptics.target()
        }
        previousState = g.state
        previousNear = near
    }

    ScreenScaffold(title = "Apontamento", testTag = TestTags.POINTING_SCREEN, onBack = onBack) {
        StatusBanner(
            text = CompassTexts.referenceSummary(state.reference.label, state.reference.note),
            tag = TestTags.REFERENCE_LABEL
        )

        if (state.targetLabel.isNotEmpty()) {
            ValueRow(label = "Alvo", value = state.targetLabel, tag = TestTags.TARGET_POINT_LABEL)
        }
        AppTextField(
            value = targetText,
            onValueChange = { targetText = it; targetError = null },
            label = "Azimute desejado em graus (0 a 360)",
            tag = TestTags.POINTING_TARGET_FIELD,
            error = targetError,
            keyboardType = KeyboardType.Decimal
        )
        ActionButton(text = "Usar este azimute", onClick = { applyTarget() }, tag = TestTags.POINTING_APPLY_BUTTON)

        if (guidance != null) {
            SectionTitle("Orientação")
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
                tag = TestTags.POINTING_MESSAGE,
                isError = guidance.state == GuidanceState.SENSOR_UNSTABLE || guidance.state == GuidanceState.SENSOR_UNAVAILABLE
            )
            ActionButton(
                text = "Consultar orientação",
                onClick = { view.announceForAccessibility(vm.queryMessage(state)) },
                tag = TestTags.POINTING_QUERY_BUTTON,
                secondary = true
            )
            ValueRow(
                label = "Direção desejada",
                value = "${AngleMath.formatAzimuth(guidance.desiredAzimuthDeg, decimals)} — " +
                    DirectionClassifier.classify(guidance.desiredAzimuthDeg, settings.directionSystem).name
            )
            ValueRow(
                label = "Direção atual",
                value = state.currentAzimuthDeg?.let {
                    "${AngleMath.formatAzimuth(it, decimals)} — ${state.currentDirectionName ?: ""}"
                } ?: "Indisponível"
            )
            ValueRow(
                label = "Diferença angular",
                value = guidance.absDifferenceDeg?.let { AngleMath.formatAngle(it, decimals) } ?: "—",
                tag = TestTags.POINTING_DIFFERENCE
            )
            if (guidance.currentAzimuthDeg == null) {
                StatusBanner(text = "Nenhuma leitura dos sensores. Verifique a tela da bússola.", isError = true)
            }
        } else {
            InfoCard("Informe o azimute desejado e toque em Usar este azimute para iniciar o apontamento guiado.")
        }

        SectionTitle("Tolerância de alinhamento")
        InfoCard("A direção é considerada alinhada quando a diferença fica igual ou menor que a tolerância, a leitura está estável e a calibração não está baixa.")
        listOf(3, 5, 10, 15).forEach { degrees ->
            RadioOptionRow(
                label = "$degrees graus",
                selected = abs(settings.pointingToleranceDeg - degrees) < 0.01,
                onSelect = { vm.setTolerance(degrees.toDouble()) },
                tag = TestTags.tolerancia(degrees)
            )
        }

        SectionTitle("Inclinação do telefone")
        ValueRow(
            label = "Inclinação atual",
            value = state.tiltDeg?.let { "${AngleMath.formatAngle(it, 0)} (positivo = borda superior levantada)" } ?: "Indisponível"
        )
    }
}
