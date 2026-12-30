package br.org.bussolaacessivel.ui.satellites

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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.org.bussolaacessivel.AppContainer
import br.org.bussolaacessivel.compass.DirectionClassifier
import br.org.bussolaacessivel.core.AngleMath
import br.org.bussolaacessivel.core.PortugueseNumbers
import br.org.bussolaacessivel.satellites.PassPredictor
import br.org.bussolaacessivel.satellites.SatellitePass
import br.org.bussolaacessivel.storage.SatelliteEntity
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
import kotlin.math.abs

@Composable
fun SatellitesScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onAddSatellite: () -> Unit,
    onPoint: (Double, String) -> Unit
) {
    val vm: SatelliteViewModel = viewModel(factory = containerViewModelFactory(container) { SatelliteViewModel(it) })
    val satellites by vm.satellites.collectAsStateWithLifecycle()
    val observer by vm.observerInfo.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val look by vm.look.collectAsStateWithLifecycle()
    val passes by vm.passes.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val busy by vm.busy.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val view = LocalView.current
    var pendingDelete by remember { mutableStateOf<SatelliteEntity?>(null) }

    ScreenScaffold(title = "Satélites", testTag = TestTags.SATELLITES_SCREEN, onBack = onBack) {
        val observerPoint = observer.point
        if (observerPoint == null) {
            StatusBanner("Nenhum observador definido. Informe latitude e longitude em Configurações ou defina uma estação ativa no Modo Radioamador para calcular posição e passagens.")
        } else {
            ValueRow(
                label = "Observador",
                value = "${observer.label} — latitude ${Formats.decimal(observerPoint.latitude, 4)}, " +
                    "longitude ${Formats.decimal(observerPoint.longitude, 4)}, altitude ${Formats.altitude(observerPoint.altitudeM)}"
            )
        }

        ActionButton(
            text = if (busy) "Atualizando elementos orbitais…" else "Atualizar elementos orbitais (CelesTrak)",
            onClick = { vm.refreshTles() },
            tag = TestTags.REFRESH_TLES_BUTTON,
            enabled = !busy,
            secondary = true
        )
        ActionButton(text = "Adicionar satélite", onClick = onAddSatellite, tag = TestTags.ADD_SATELLITE_BUTTON)
        if (status.isNotEmpty()) {
            StatusBanner(text = status, tag = TestTags.SATELLITE_STATUS)
        }
        InfoCard(
            "Os elementos orbitais (TLE) da CelesTrak ficam salvos no aparelho. Sem internet, os últimos dados continuam disponíveis e a idade é indicada. " +
                "O azimute e a elevação são calculados com o modelo SGP4 a partir desses elementos."
        )

        if (satellites.isEmpty()) {
            InfoCard(
                "Nenhum satélite cadastrado. Atualize os elementos orbitais ou adicione pelo número NORAD ou por um TLE.",
                tag = TestTags.LIST_EMPTY
            )
        }

        val now = System.currentTimeMillis()
        satellites.forEach { satellite ->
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
                    Text(satellite.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "NORAD ${satellite.noradId} · Fonte: ${satellite.source}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Elementos orbitais de ${Formats.dateTimeUtc(satellite.epochMillis)}. Idade: ${Formats.ageDays(satellite.ageDays(now))}.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ActionButton(
                        text = if (selected == satellite.noradId) "Selecionado" else "Acompanhar",
                        onClick = { if (selected == satellite.noradId) vm.clearSelection() else vm.select(satellite.noradId) },
                        tag = TestTags.satelliteSelect(satellite.noradId),
                        secondary = selected == satellite.noradId,
                        contentDescription = if (selected == satellite.noradId) "Parar de acompanhar ${satellite.name}" else "Acompanhar satélite ${satellite.name}",
                        modifier = Modifier.weight(1f)
                    )
                    ActionButton(
                        text = "Remover",
                        onClick = { pendingDelete = satellite },
                        tag = TestTags.satelliteDelete(satellite.noradId),
                        secondary = true,
                        contentDescription = "Remover satélite ${satellite.name}",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        val selectedEntity = satellites.firstOrNull { it.noradId == selected }
        if (selectedEntity != null) {
            val currentLook = look?.takeIf { it.noradId == selectedEntity.noradId }
            val age = selectedEntity.ageDays(now)
            SectionTitle("Acompanhamento: ${selectedEntity.name}")
            if (age > 7.0) {
                StatusBanner(
                    "Atenção: os elementos orbitais têm mais de 7 dias. A precisão do rastreamento pode estar reduzida. Atualize os elementos.",
                    isError = true
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(TestTags.SATELLITE_LOOK_PANEL)
                    .semantics(mergeDescendants = true) { }
            ) {
                ValueRow(
                    label = "Elementos orbitais",
                    value = "${Formats.dateTimeUtc(selectedEntity.epochMillis)} · idade ${Formats.ageDays(age)} · fonte ${selectedEntity.source}",
                    tag = TestTags.SATELLITE_AGE
                )
                if (observerPoint == null) {
                    Text("Defina o observador para calcular azimute, elevação e distância.", style = MaterialTheme.typography.bodyLarge)
                } else if (currentLook == null) {
                    Text("Calculando posição…", style = MaterialTheme.typography.bodyLarge)
                } else {
                    ValueRow(
                        label = "Azimute",
                        value = "${AngleMath.formatAzimuth(currentLook.azimuthDeg, 0)} — ${DirectionClassifier.classify(currentLook.azimuthDeg, settings.directionSystem).name}"
                    )
                    ValueRow(
                        label = "Elevação",
                        value = "${AngleMath.formatAngle(currentLook.elevationDeg, 1)} — ${if (currentLook.aboveHorizon) "acima do horizonte" else "abaixo do horizonte"}"
                    )
                    ValueRow("Distância", Formats.km(currentLook.rangeKm))
                    ValueRow("Deslocamento", currentLook.movementText)
                }
            }
            ActionButton(
                text = "Apontar para o satélite",
                onClick = { currentLook?.let { onPoint(it.azimuthDeg, "Satélite ${selectedEntity.name}") } },
                tag = "satellite_point_${selectedEntity.noradId}",
                enabled = currentLook != null && observerPoint != null
            )
            ActionButton(
                text = "Consultar posição",
                onClick = {
                    val sentence = buildString {
                        append("Satélite ${selectedEntity.name}. ")
                        if (currentLook == null) {
                            append("Posição indisponível.")
                        } else {
                            append("Azimute ${PortugueseNumbers.degreeWords(currentLook.azimuthDeg, 0)}, direção ${DirectionClassifier.classify(currentLook.azimuthDeg, settings.directionSystem).name}. ")
                            val elevationText = if (currentLook.elevationDeg >= 0) {
                                "${PortugueseNumbers.degreeWords(currentLook.elevationDeg, 0)} acima do horizonte"
                            } else {
                                "${PortugueseNumbers.degreeWords(abs(currentLook.elevationDeg), 0)} abaixo do horizonte"
                            }
                            append("Elevação $elevationText. Distância ${Formats.km(currentLook.rangeKm)}. ${currentLook.movementText}")
                        }
                    }
                    view.announceForAccessibility(sentence)
                },
                tag = TestTags.SATELLITE_LOOK_QUERY_BUTTON,
                secondary = true,
                enabled = currentLook != null
            )

            SectionTitle("Próximas passagens (24 horas, elevação mínima de 5 graus)")
            when {
                observerPoint == null -> InfoCard("Defina o observador para calcular as passagens.", tag = TestTags.SATELLITE_PASSES)
                passes.loading -> InfoCard("Calculando passagens…", tag = TestTags.SATELLITE_PASSES)
                passes.failed -> StatusBanner("Não foi possível calcular as passagens para este satélite.", isError = true, tag = TestTags.SATELLITE_PASSES)
                passes.noradId == selectedEntity.noradId && passes.passes.isEmpty() ->
                    InfoCard("Nenhuma passagem acima de 5 graus nas próximas 24 horas.", tag = TestTags.SATELLITE_PASSES)
                passes.noradId == selectedEntity.noradId -> Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(TestTags.SATELLITE_PASSES),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    passes.passes.forEach { pass ->
                        Text(
                            text = passText(pass),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
                else -> InfoCard("Calculando passagens…", tag = TestTags.SATELLITE_PASSES)
            }
        }
    }

    pendingDelete?.let { satellite ->
        ConfirmDialog(
            title = "Remover satélite",
            text = "Remover ${satellite.name} (NORAD ${satellite.noradId})? Os elementos orbitais salvos serão apagados.",
            confirmLabel = "Remover",
            onConfirm = {
                vm.delete(satellite)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

/** Texto completo de uma passagem (horários em hora local do aparelho). */
fun passText(pass: SatellitePass): String =
    "Início ${Formats.dateTimeLocal(pass.aosTimeMillis)}, fim ${Formats.dateTimeLocal(pass.losTimeMillis)}. " +
        "Duração: ${PassPredictor.formatDuration(pass.durationSeconds)}. " +
        "Elevação máxima: ${AngleMath.formatAngle(pass.maxElevationDeg, 0)} às ${Formats.dateTimeLocal(pass.maxElevationTimeMillis)}. " +
        "Azimute no início: ${AngleMath.formatAzimuth(pass.aosAzimuthDeg, 0)}, no ponto mais alto: ${AngleMath.formatAzimuth(pass.maxElevationAzimuthDeg, 0)}, no fim: ${AngleMath.formatAzimuth(pass.losAzimuthDeg, 0)}. " +
        pass.movementDescription

// ---------------------------------------------------------------------------------------------
// Adicionar satélite
// ---------------------------------------------------------------------------------------------

@Composable
fun SatelliteFormScreen(container: AppContainer, onDone: () -> Unit) {
    val vm: SatelliteFormViewModel = viewModel(factory = containerViewModelFactory(container) { SatelliteFormViewModel(it) })
    val busy by vm.busy.collectAsStateWithLifecycle()
    val status by vm.status.collectAsStateWithLifecycle()
    val finished by vm.finished.collectAsStateWithLifecycle()
    LaunchedEffect(finished) { if (finished) onDone() }

    var noradText by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var line1 by remember { mutableStateOf("") }
    var line2 by remember { mutableStateOf("") }

    ScreenScaffold(title = "Adicionar satélite", testTag = "screen_satellite_form", onBack = onDone) {
        SectionTitle("Buscar na CelesTrak pelo número NORAD")
        InfoCard("A CelesTrak é a fonte pública de elementos orbitais (TLE) usada pelo aplicativo. Esta busca precisa de internet.")
        AppTextField(
            value = noradText,
            onValueChange = { text -> noradText = text.filter { it.isDigit() } },
            label = "Número NORAD (ex.: 25544 para a ISS)",
            tag = TestTags.SATELLITE_NORAD_FIELD,
            keyboardType = KeyboardType.Number
        )
        ActionButton(
            text = "Buscar e adicionar",
            onClick = { vm.addByNorad(noradText) },
            tag = TestTags.SATELLITE_FETCH_BUTTON,
            enabled = !busy,
            secondary = true
        )

        SectionTitle("Adicionar por TLE (sem internet)")
        InfoCard("Informe o nome (opcional) e as duas linhas do TLE, cada uma com 69 colunas. O formato e o checksum são validados; dados inválidos são recusados.")
        AppTextField(
            value = name,
            onValueChange = { name = it },
            label = "Nome do satélite (opcional)",
            tag = TestTags.SATELLITE_TLE_NAME_FIELD
        )
        AppTextField(
            value = line1,
            onValueChange = { line1 = it },
            label = "Linha 1 do TLE (começa com 1 e espaço)",
            tag = TestTags.SATELLITE_TLE_LINE1_FIELD,
            singleLine = false
        )
        AppTextField(
            value = line2,
            onValueChange = { line2 = it },
            label = "Linha 2 do TLE (começa com 2 e espaço)",
            tag = TestTags.SATELLITE_TLE_LINE2_FIELD,
            singleLine = false
        )
        ActionButton(
            text = "Salvar TLE",
            onClick = { vm.addManualTle(name, line1, line2) },
            tag = TestTags.SATELLITE_SAVE_TLE_BUTTON,
            enabled = !busy
        )
        if (busy) InfoCard("Aguarde: operação em andamento…")
        if (status.isNotEmpty()) StatusBanner(text = status, tag = TestTags.SATELLITE_STATUS)
    }
}
