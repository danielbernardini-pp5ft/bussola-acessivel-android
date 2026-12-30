package br.org.bussolaacessivel.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.org.bussolaacessivel.AppContainer
import br.org.bussolaacessivel.geo.AzimuthReference
import br.org.bussolaacessivel.geo.NorthReference
import br.org.bussolaacessivel.ui.Formats
import br.org.bussolaacessivel.ui.TestTags
import br.org.bussolaacessivel.ui.components.ActionButton
import br.org.bussolaacessivel.ui.components.AppTextField
import br.org.bussolaacessivel.ui.components.InfoCard
import br.org.bussolaacessivel.ui.components.RadioOptionRow
import br.org.bussolaacessivel.ui.components.ScreenScaffold
import br.org.bussolaacessivel.ui.components.SectionTitle
import br.org.bussolaacessivel.ui.components.StatusBanner
import br.org.bussolaacessivel.ui.components.ToggleRow
import br.org.bussolaacessivel.ui.components.ValueRow
import br.org.bussolaacessivel.ui.containerViewModelFactory
import kotlin.math.abs

@Composable
fun SettingsScreen(container: AppContainer, onBack: () -> Unit) {
    val vm: SettingsViewModel = viewModel(factory = containerViewModelFactory(container) { SettingsViewModel(it) })
    val settings by vm.settings.collectAsStateWithLifecycle()
    val observer by vm.observer.collectAsStateWithLifecycle()
    val update by vm.update.collectAsStateWithLifecycle()
    val propagation by vm.propagation.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.useDeviceLocation() else vm.setObserverPermissionDenied()
    }

    ScreenScaffold(title = "Configurações", testTag = TestTags.SETTINGS_SCREEN, onBack = onBack) {
        SectionTitle("Referencial de azimute")
        RadioOptionRow(
            label = "Norte magnético",
            description = "Usa a leitura do magnetômetro como referência.",
            selected = settings.azimuthReference == AzimuthReference.MAGNETIC,
            onSelect = { vm.setAzimuthReference(AzimuthReference.MAGNETIC) },
            tag = TestTags.REFERENCE_PREFIX + "MAGNETIC"
        )
        RadioOptionRow(
            label = "Norte geográfico (verdadeiro)",
            description = "Converte o azimute magnético pela declinação magnética, calculada com a latitude, a longitude, a altitude e a data atuais.",
            selected = settings.azimuthReference == AzimuthReference.TRUE,
            onSelect = { vm.setAzimuthReference(AzimuthReference.TRUE) },
            tag = TestTags.REFERENCE_PREFIX + "TRUE"
        )
        if (settings.azimuthReference == AzimuthReference.TRUE && !settings.hasObserverLocation) {
            StatusBanner(
                "Sem localização definida, o aplicativo mantém o norte magnético e informa isso na tela da bússola. Defina a localização abaixo para usar o norte geográfico."
            )
        } else if (settings.azimuthReference == AzimuthReference.TRUE) {
            val resolution = NorthReference.resolve(
                AzimuthReference.TRUE, settings.observerGeoPoint(), System.currentTimeMillis(), container.declinationSource
            )
            val declination = resolution.declinationEastDeg
            if (declination != null) {
                ValueRow(
                    label = "Declinação magnética atual no local",
                    value = "${Formats.decimal(abs(declination), 1)}° para ${if (declination >= 0) "leste" else "oeste"}"
                )
            }
        }
        InfoCard("O azimute magnético e o azimute verdadeiro nunca são misturados sem conversão. Todas as telas mostram qual referencial está em uso.")

        SectionTitle("Localização do observador")
        InfoCard(
            "Usada para a declinação magnética e como observador dos satélites quando não há estação ativa. " +
                "Fica salva apenas neste aparelho."
        )
        if (settings.hasObserverLocation) {
            ValueRow(
                label = "Localização salva",
                value = "latitude ${Formats.decimal(settings.observerLatitude, 5)}, longitude ${Formats.decimal(settings.observerLongitude, 5)}, " +
                    "altitude ${Formats.altitude(settings.observerAltitudeM)}"
            )
        } else {
            InfoCard("Nenhuma localização do observador definida.")
        }
        AppTextField(
            value = observer.latitude,
            onValueChange = { v -> vm.updateObserver { it.copy(latitude = v, error = null, message = null) } },
            label = "Latitude em graus decimais (ex.: -23,55)",
            tag = TestTags.OBSERVER_LAT_FIELD,
            keyboardType = KeyboardType.Decimal
        )
        AppTextField(
            value = observer.longitude,
            onValueChange = { v -> vm.updateObserver { it.copy(longitude = v, error = null, message = null) } },
            label = "Longitude em graus decimais (ex.: -46,63)",
            tag = TestTags.OBSERVER_LON_FIELD,
            keyboardType = KeyboardType.Decimal
        )
        AppTextField(
            value = observer.altitude,
            onValueChange = { v -> vm.updateObserver { it.copy(altitude = v, error = null, message = null) } },
            label = "Altitude em metros (opcional)",
            tag = TestTags.OBSERVER_ALT_FIELD,
            keyboardType = KeyboardType.Decimal
        )
        ActionButton(text = "Salvar localização", onClick = { vm.saveObserver() }, tag = TestTags.OBSERVER_SAVE_BUTTON)
        ActionButton(
            text = "Usar localização do aparelho",
            onClick = {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
                    vm.useDeviceLocation()
                } else {
                    permissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                }
            },
            tag = TestTags.OBSERVER_USE_DEVICE_BUTTON,
            secondary = true
        )
        InfoCard(
            "Usar localização do aparelho lê a última localização aproximada conhecida, arredondada para cerca de 1 metro. " +
                "O aplicativo não acompanha sua localização em segundo plano."
        )
        ActionButton(text = "Limpar localização", onClick = { vm.clearObserver() }, tag = TestTags.OBSERVER_CLEAR_BUTTON, secondary = true)
        observer.error?.let { StatusBanner(text = it, isError = true, tag = TestTags.OBSERVER_MESSAGE) }
        observer.message?.let { StatusBanner(text = it, tag = TestTags.OBSERVER_MESSAGE) }

        SectionTitle("Apontamento guiado")
        InfoCard("Tolerância para considerar a direção alinhada (usada no apontamento guiado e no apontamento de antenas).")
        listOf(3, 5, 10, 15).forEach { degrees ->
            RadioOptionRow(
                label = "$degrees graus",
                selected = abs(settings.pointingToleranceDeg - degrees) < 0.01,
                onSelect = { vm.setTolerance(degrees.toDouble()) },
                tag = TestTags.tolerancia(degrees)
            )
        }

        SectionTitle("Atualizações")
        ValueRow("Versão instalada", vm.appVersionName)
        settings.lastUpdateCheckMillis?.let { ValueRow("Última verificação", Formats.dateTimeLocal(it)) }
        ToggleRow(
            label = "Verificar atualizações automaticamente",
            description = "Consulta o GitHub Releases no intervalo escolhido, no máximo uma vez por hora para respeitar os limites da API. Nunca baixa nem instala sozinho.",
            checked = settings.updateAutoCheck,
            onCheckedChange = { vm.setUpdateAutoCheck(it) },
            tag = TestTags.UPDATE_AUTO_TOGGLE
        )
        InfoCard("Intervalo da verificação automática (em horas). A alteração é aplicada imediatamente.")
        listOf(6, 12, 24, 48, 168).forEach { hours ->
            val label = when (hours) {
                6 -> "A cada 6 horas"
                12 -> "A cada 12 horas"
                24 -> "A cada 24 horas"
                48 -> "A cada 48 horas"
                else -> "A cada 7 dias"
            }
            RadioOptionRow(
                label = label,
                selected = settings.updateIntervalHours == hours,
                onSelect = { vm.setUpdateIntervalHours(hours) },
                tag = TestTags.updateInterval(hours)
            )
        }
        ActionButton(
            text = if (update.checking) "Verificando…" else "Verificar atualizações agora",
            onClick = { vm.checkUpdates() },
            tag = TestTags.CHECK_UPDATES_BUTTON,
            enabled = !update.checking && !update.downloading
        )
        update.message?.let { StatusBanner(text = it, tag = TestTags.UPDATE_STATUS) }
        InfoCard(
            "Segurança: as atualizações vêm do GitHub Releases por HTTPS. O hash SHA-256 e a assinatura digital " +
                "(a mesma do aplicativo instalado) são conferidos antes da instalação. A instalação é feita pelo instalador oficial " +
                "do Android e sempre depende da sua confirmação. Não há root nem instalação silenciosa."
        )

        SectionTitle("OpenPropagation (opcional)")
        InfoCard(
            "Camada independente e desativada por padrão. Não há serviço público OpenPropagation com endereço e contrato estáveis conhecidos: " +
                "informe o endereço HTTPS de um serviço compatível, se tiver um. O azimute geográfico não é a direção efetiva de propagação."
        )
        AppTextField(
            value = propagation.url,
            onValueChange = vm::updatePropagationUrl,
            label = "Endereço HTTPS do serviço (ex.: https://servidor.exemplo/openpropagation)",
            tag = TestTags.PROPAGATION_URL_FIELD,
            error = propagation.error,
            keyboardType = KeyboardType.Uri
        )
        ActionButton(text = "Salvar endereço", onClick = { vm.savePropagation() }, tag = TestTags.PROPAGATION_SAVE_BUTTON, secondary = true)
        ActionButton(
            text = if (propagation.testing) "Testando…" else "Testar conexão",
            onClick = { vm.testPropagation() },
            tag = TestTags.PROPAGATION_TEST_BUTTON,
            enabled = !propagation.testing,
            secondary = true
        )
        if (propagation.status.isNotEmpty()) {
            StatusBanner(text = propagation.status, tag = TestTags.PROPAGATION_STATUS)
        }

        SectionTitle("Sensores do aparelho")
        InfoCard(text = vm.sensorsText, tag = TestTags.SENSOR_LIST)
    }

    if (update.dialogVisible && update.available != null) {
        val info = update.available!!
        AlertDialog(
            onDismissRequest = { vm.later() },
            modifier = Modifier.testTag(TestTags.UPDATE_DIALOG),
            title = { Text("Atualização disponível: versão ${info.versionName}") },
            text = {
                Column {
                    Text("Novidades:", fontWeight = FontWeight.Bold)
                    Text(info.releaseNotes, modifier = Modifier.testTag(TestTags.UPDATE_NOTES))
                    Spacer(Modifier.height(8.dp))
                    if (info.apkSizeBytes > 0) {
                        Text("Tamanho do download: ${Formats.decimal(info.apkSizeBytes / (1024.0 * 1024.0), 1)} MB.")
                    }
                    info.publishedAt?.let { Text("Publicada em: $it.") }
                    Text("Pacote: ${info.apkName}. Hash SHA-256 obtido de: ${info.checksumSource}.")
                    val progress = update.progress
                    if (update.downloading || update.readyApk != null) {
                        Spacer(Modifier.height(8.dp))
                        if (progress != null && progress in 0..100) {
                            LinearProgressIndicator(
                                progress = { progress / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else if (update.downloading) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                        Text(
                            if (progress != null && progress >= 0) "Progresso do download: $progress%." else "Baixando…"
                        )
                    }
                    update.message?.let {
                        Spacer(Modifier.height(8.dp))
                        Text(it)
                    }
                }
            },
            confirmButton = {
                val ready = update.readyApk != null
                TextButton(
                    onClick = { if (ready) vm.installUpdate() else vm.downloadUpdate() },
                    enabled = !update.downloading,
                    modifier = Modifier.testTag(TestTags.UPDATE_INSTALL_BUTTON)
                ) {
                    Text(
                        when {
                            update.downloading -> "Baixando…"
                            ready -> "Instalar atualização"
                            else -> "Baixar e instalar"
                        }
                    )
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { vm.later() }, modifier = Modifier.testTag(TestTags.UPDATE_LATER_BUTTON)) {
                        Text("Lembrar depois")
                    }
                    TextButton(onClick = { vm.ignoreVersion() }, modifier = Modifier.testTag(TestTags.UPDATE_IGNORE_BUTTON)) {
                        Text("Ignorar esta versão")
                    }
                }
            }
        )
    }
}
