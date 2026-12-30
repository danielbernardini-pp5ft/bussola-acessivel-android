package br.org.bussolaacessivel.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.org.bussolaacessivel.AppContainer
import br.org.bussolaacessivel.compass.DirectionSystem
import br.org.bussolaacessivel.storage.AccentPreset
import br.org.bussolaacessivel.storage.FontScaleLevel
import br.org.bussolaacessivel.storage.ReaderUpdateMode
import br.org.bussolaacessivel.storage.SpacingLevel
import br.org.bussolaacessivel.storage.ThemeMode
import br.org.bussolaacessivel.ui.TestTags
import br.org.bussolaacessivel.ui.components.ActionButton
import br.org.bussolaacessivel.ui.components.AppTextField
import br.org.bussolaacessivel.ui.components.InfoCard
import br.org.bussolaacessivel.ui.components.RadioOptionRow
import br.org.bussolaacessivel.ui.components.ScreenScaffold
import br.org.bussolaacessivel.ui.components.SectionTitle
import br.org.bussolaacessivel.ui.components.StatusBanner
import br.org.bussolaacessivel.ui.components.ToggleRow
import br.org.bussolaacessivel.ui.containerViewModelFactory
import br.org.bussolaacessivel.ui.theme.ThemePalette

@Composable
fun AccessibilitySettingsScreen(container: AppContainer, onBack: () -> Unit) {
    val vm: AccessibilityViewModel = viewModel(factory = containerViewModelFactory(container) { AccessibilityViewModel(it) })
    val settings by vm.settings.collectAsStateWithLifecycle()

    var customHex by remember { mutableStateOf("") }
    var customError by remember { mutableStateOf<String?>(null) }
    var accentMessage by remember { mutableStateOf<String?>(null) }

    ScreenScaffold(title = "Acessibilidade e aparência", testTag = TestTags.ACCESSIBILITY_SCREEN, onBack = onBack) {
        InfoCard(
            "Estas opções ajustam a interface para baixa visão e para uso com leitor de tela. " +
                "O aplicativo não tem voz própria: usa o TalkBack ou outro leitor de tela ativo e também funciona sem leitor, com feedback tátil e visual."
        )

        SectionTitle("Tema")
        ThemeMode.values().forEach { mode ->
            RadioOptionRow(
                label = mode.label,
                selected = settings.theme == mode,
                onSelect = { vm.setTheme(mode) },
                tag = TestTags.THEME_PREFIX + mode.name
            )
        }

        SectionTitle("Alto contraste")
        ToggleRow(
            label = "Alto contraste",
            description = "Usa preto, branco e amarelo com contraste máximo. A cor personalizada não é usada neste modo.",
            checked = settings.highContrast,
            onCheckedChange = { vm.setHighContrast(it) },
            tag = TestTags.HIGH_CONTRAST_TOGGLE
        )

        SectionTitle("Cor de destaque")
        if (settings.highContrast) {
            InfoCard("A cor personalizada não é usada enquanto o alto contraste estiver ativo.")
        }
        AccentPreset.values().forEach { preset ->
            val selected = if (preset == AccentPreset.DEFAULT) settings.accentColorHex == null else settings.accentColorHex.equals(preset.hex, ignoreCase = true)
            RadioOptionRow(
                label = preset.label,
                selected = selected,
                onSelect = {
                    customError = null
                    accentMessage = null
                    vm.setAccentColor(preset.hex.ifEmpty { null })
                },
                tag = TestTags.ACCENT_PREFIX + preset.name
            )
        }
        val currentAccent = settings.accentColorHex
        if (currentAccent != null && AccentPreset.values().none { it.hex.equals(currentAccent, ignoreCase = true) }) {
            InfoCard("Cor personalizada atual: $currentAccent")
        }
        AppTextField(
            value = customHex,
            onValueChange = { customHex = it; customError = null; accentMessage = null },
            label = "Cor personalizada no formato #RRGGBB (ex.: #0B4F8A)",
            tag = TestTags.ACCENT_CUSTOM_FIELD,
            error = customError,
            supportingText = "Use uma cor escura para o tema claro; no tema escuro, o aplicativo clareia a cor para manter o contraste."
        )
        ActionButton(
            text = "Aplicar cor personalizada",
            onClick = {
                val normalized = ThemePalette.normalizeHex(customHex)
                when {
                    normalized == null -> customError = "Formato inválido. Use #RRGGBB, por exemplo #0B4F8A."
                    !ThemePalette.isValidAccentHex(normalized) -> customError = "Esta cor não tem contraste suficiente com o texto."
                    else -> {
                        customError = null
                        vm.setAccentColor(normalized)
                        accentMessage = "Cor de destaque aplicada: $normalized."
                    }
                }
            },
            tag = TestTags.ACCENT_APPLY_BUTTON,
            secondary = true
        )
        accentMessage?.let { StatusBanner(text = it) }

        SectionTitle("Tamanho do texto")
        FontScaleLevel.values().forEach { level ->
            RadioOptionRow(
                label = level.label,
                selected = settings.fontScale == level,
                onSelect = { vm.setFontScale(level) },
                tag = TestTags.FONT_SCALE_PREFIX + level.name
            )
        }
        Text(
            text = "Pré-visualização: Nordeste, quarenta e cinco graus. 135°.",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.fillMaxWidth().testTag(TestTags.FONT_PREVIEW)
        )
        InfoCard("O tamanho escolhido aqui multiplica a escala de fonte do sistema Android. As duas opções funcionam juntas.")

        SectionTitle("Espaçamento")
        SpacingLevel.values().forEach { level ->
            RadioOptionRow(
                label = level.label,
                selected = settings.spacing == level,
                onSelect = { vm.setSpacing(level) },
                tag = TestTags.SPACING_PREFIX + level.name
            )
        }

        SectionTitle("Indicadores e interface")
        ToggleRow(
            label = "Indicadores grandes",
            description = "Aumenta os números de azimute e a altura mínima dos botões.",
            checked = settings.largeIndicators,
            onCheckedChange = { vm.setLargeIndicators(it) },
            tag = TestTags.LARGE_INDICATORS_TOGGLE
        )
        ToggleRow(
            label = "Interface simplificada",
            description = "Oculta a ilustração da rosa dos ventos e mostra menos elementos decorativos.",
            checked = settings.simplifiedUi,
            onCheckedChange = { vm.setSimplifiedUi(it) },
            tag = TestTags.SIMPLIFIED_UI_TOGGLE
        )
        SectionTitle("Direções e precisão exibida")
        DirectionSystem.values().forEach { system ->
            val label = when (system) {
                DirectionSystem.EIGHT -> "8 direções (Norte, Nordeste, Leste…)"
                DirectionSystem.SIXTEEN -> "16 direções (inclui Norte-nordeste, Lés-nordeste…)"
                DirectionSystem.THIRTY_TWO -> "32 direções (inclui direções de quarto)"
            }
            RadioOptionRow(
                label = label,
                selected = settings.directionSystem == system,
                onSelect = { vm.setDirectionSystem(system) },
                tag = TestTags.DIRECTION_SYSTEM_PREFIX + system.name
            )
        }
        RadioOptionRow(
            label = "Sem casa decimal (ex.: 45°)",
            selected = settings.azimuthDecimals == 0,
            onSelect = { vm.setAzimuthDecimals(0) },
            tag = TestTags.AZIMUTH_DECIMALS_PREFIX + "0"
        )
        RadioOptionRow(
            label = "Com uma casa decimal (ex.: 45,3°)",
            selected = settings.azimuthDecimals == 1,
            onSelect = { vm.setAzimuthDecimals(1) },
            tag = TestTags.AZIMUTH_DECIMALS_PREFIX + "1"
        )

        SectionTitle("Leitor de tela")
        InfoCard(
            "A direção não é atualizada no foco de acessibilidade a cada leitura do magnetômetro. " +
                "Toque em Consultar direção, na tela Bússola, para ouvir a direção atual pelo leitor de tela. " +
                "Se quiser atualização automática, escolha um intervalo abaixo: o texto é anunciado sem mover o foco."
        )
        ReaderUpdateMode.values().forEach { mode ->
            RadioOptionRow(
                label = mode.label,
                selected = settings.readerUpdate == mode,
                onSelect = { vm.setReaderUpdate(mode) },
                tag = TestTags.READER_UPDATE_PREFIX + mode.name
            )
        }

        SectionTitle("Feedback tátil")
        ToggleRow(
            label = "Vibração curta ao entrar em uma direção cardeal",
            description = "Uma vibração curta a cada mudança entre as 8 direções principais (Norte, Nordeste, Leste…).",
            checked = settings.hapticCardinal,
            onCheckedChange = { vm.setHapticCardinal(it) },
            tag = TestTags.HAPTIC_CARDINAL_TOGGLE
        )
        ToggleRow(
            label = "Vibração ao alinhar a direção",
            description = "Dois pulsos quando o apontamento entra na tolerância configurada, com leitura estável.",
            checked = settings.hapticAligned,
            onCheckedChange = { vm.setHapticAligned(it) },
            tag = TestTags.HAPTIC_ALIGNED_TOGGLE
        )
        ToggleRow(
            label = "Vibração ao atingir o azimute desejado",
            description = "Um pulso longo e distinto quando a diferença fica igual ou menor que 1 grau.",
            checked = settings.hapticTarget,
            onCheckedChange = { vm.setHapticTarget(it) },
            tag = TestTags.HAPTIC_TARGET_TOGGLE
        )
        ToggleRow(
            label = "Vibração de alerta quando os sensores ficam instáveis",
            description = "Padrão de alerta quando a leitura passa a ser instável (no máximo um alerta a cada 5 segundos).",
            checked = settings.hapticSensorAlert,
            onCheckedChange = { vm.setHapticSensorAlert(it) },
            tag = TestTags.HAPTIC_ALERT_TOGGLE
        )
    }
}
