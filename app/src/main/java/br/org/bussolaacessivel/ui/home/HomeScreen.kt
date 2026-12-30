package br.org.bussolaacessivel.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.org.bussolaacessivel.ui.Routes
import br.org.bussolaacessivel.ui.TestTags
import br.org.bussolaacessivel.ui.components.BussolaTopBar
import br.org.bussolaacessivel.ui.theme.LocalSpacing

private data class HomeItem(val route: String, val title: String, val subtitle: String, val tag: String)

private val HOME_ITEMS = listOf(
    HomeItem(Routes.COMPASS, "Bússola", "Direção atual, azimute, calibração e estabilidade", TestTags.HOME_PREFIX + "compass"),
    HomeItem(Routes.POINTING, "Apontamento", "Apontamento guiado para um azimute desejado", TestTags.HOME_PREFIX + "pointing"),
    HomeItem(Routes.RADIO, "Radioamador", "Estações, locator Maidenhead, azimute e distância", TestTags.HOME_PREFIX + "radio"),
    HomeItem(Routes.ANTENNAS, "Antenas", "Cadastro e apontamento de antenas direcionais", TestTags.HOME_PREFIX + "antennas"),
    HomeItem(Routes.REPEATERS, "Repetidoras", "Cadastro, offset automático, azimute e distância", TestTags.HOME_PREFIX + "repeaters"),
    HomeItem(Routes.SATELLITES, "Satélites", "Rastreamento com TLE e SGP4, passagens e deslocamento", TestTags.HOME_PREFIX + "satellites"),
    HomeItem(Routes.ACCESSIBILITY, "Acessibilidade e aparência", "Texto, contraste, cores, espaçamento e feedback tátil", TestTags.HOME_PREFIX + "accessibility"),
    HomeItem(Routes.SETTINGS, "Configurações", "Referencial, localização, atualizações, OpenPropagation e sensores", TestTags.HOME_PREFIX + "settings")
)

@Composable
fun HomeScreen(onNavigate: (String) -> Unit) {
    val spacing = LocalSpacing.current
    Scaffold(
        topBar = { BussolaTopBar("Bússola Acessível") },
        containerColor = MaterialTheme.colorScheme.background
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = spacing * 2, vertical = spacing)
                .testTag(TestTags.HOME_SCREEN),
            verticalArrangement = Arrangement.spacedBy(spacing)
        ) {
            Text(
                text = "Escolha uma opção:",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }
            )
            HOME_ITEMS.forEach { item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { onNavigate(item.route) }
                        .padding(horizontal = spacing * 2, vertical = spacing)
                        .testTag(item.tag)
                        .semantics(mergeDescendants = true) { role = Role.Button }
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
