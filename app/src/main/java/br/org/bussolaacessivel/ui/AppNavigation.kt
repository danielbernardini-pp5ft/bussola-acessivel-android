package br.org.bussolaacessivel.ui

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import br.org.bussolaacessivel.AppContainer
import br.org.bussolaacessivel.ui.antennas.AntennaFormScreen
import br.org.bussolaacessivel.ui.antennas.AntennaPointingScreen
import br.org.bussolaacessivel.ui.antennas.AntennasScreen
import br.org.bussolaacessivel.ui.compass.CompassScreen
import br.org.bussolaacessivel.ui.home.HomeScreen
import br.org.bussolaacessivel.ui.pointing.PointingScreen
import br.org.bussolaacessivel.ui.radio.RadioScreen
import br.org.bussolaacessivel.ui.radio.StationFormScreen
import br.org.bussolaacessivel.ui.repeaters.RepeaterFormScreen
import br.org.bussolaacessivel.ui.repeaters.RepeatersScreen
import br.org.bussolaacessivel.ui.satellites.SatelliteFormScreen
import br.org.bussolaacessivel.ui.satellites.SatellitesScreen
import br.org.bussolaacessivel.ui.settings.AccessibilitySettingsScreen
import br.org.bussolaacessivel.ui.settings.SettingsScreen
import java.util.Locale

/** Rotas de navegação do aplicativo. */
object Routes {
    const val HOME = "home"
    const val COMPASS = "compass"
    const val POINTING = "pointing?az={az}&label={label}"
    const val RADIO = "radio"
    const val STATION_FORM = "station_form?id={id}"
    const val ANTENNAS = "antennas"
    const val ANTENNA_FORM = "antenna_form?id={id}"
    const val ANTENNA_POINT = "antenna_point?id={id}"
    const val REPEATERS = "repeaters"
    const val REPEATER_FORM = "repeater_form?id={id}"
    const val SATELLITES = "satellites"
    const val SATELLITE_FORM = "satellite_form"
    const val ACCESSIBILITY = "accessibility"
    const val SETTINGS = "settings"

    fun pointing(azimuthDeg: Double, label: String = ""): String =
        "pointing?az=" + String.format(Locale.ROOT, "%.4f", azimuthDeg) + "&label=" + Uri.encode(label)

    fun stationForm(id: Long?): String = "station_form?id=${id ?: ""}"
    fun antennaForm(id: Long?): String = "antenna_form?id=${id ?: ""}"
    fun antennaPoint(id: Long): String = "antenna_point?id=$id"
    fun repeaterForm(id: Long?): String = "repeater_form?id=${id ?: ""}"
}

@Composable
fun AppNavigation(container: AppContainer, pendingOpenUpdates: MutableState<Boolean>) {
    val navController = rememberNavController()

    LaunchedEffect(pendingOpenUpdates.value) {
        if (pendingOpenUpdates.value) {
            pendingOpenUpdates.value = false
            navController.navigate(Routes.SETTINGS) { launchSingleTop = true }
        }
    }

    NavHost(navController = navController, startDestination = Routes.HOME) {
        composable(Routes.HOME) {
            HomeScreen(onNavigate = { route -> navController.navigate(route) { launchSingleTop = true } })
        }
        composable(Routes.COMPASS) {
            CompassScreen(container, onBack = { navController.popBackStack() })
        }
        composable(
            route = Routes.POINTING,
            arguments = listOf(
                navArgument("az") { type = NavType.StringType; defaultValue = "" },
                navArgument("label") { type = NavType.StringType; defaultValue = "" }
            )
        ) { entry ->
            val azimuth = entry.arguments?.getString("az")?.toDoubleOrNull()
            val label = entry.arguments?.getString("label").orEmpty()
            PointingScreen(
                container = container,
                initialAzimuth = azimuth,
                targetLabel = label,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.RADIO) {
            RadioScreen(
                container = container,
                onBack = { navController.popBackStack() },
                onNewStation = { navController.navigate(Routes.stationForm(null)) },
                onEditStation = { id -> navController.navigate(Routes.stationForm(id)) },
                onPoint = { azimuth, label -> navController.navigate(Routes.pointing(azimuth, label)) }
            )
        }
        composable(
            route = Routes.STATION_FORM,
            arguments = listOf(navArgument("id") { type = NavType.StringType; defaultValue = "" })
        ) { entry ->
            val id = entry.arguments?.getString("id")?.toLongOrNull()
            StationFormScreen(container = container, stationId = id, onDone = { navController.popBackStack() })
        }
        composable(Routes.ANTENNAS) {
            AntennasScreen(
                container = container,
                onBack = { navController.popBackStack() },
                onNewAntenna = { navController.navigate(Routes.antennaForm(null)) },
                onEditAntenna = { id -> navController.navigate(Routes.antennaForm(id)) },
                onPointAntenna = { id -> navController.navigate(Routes.antennaPoint(id)) }
            )
        }
        composable(
            route = Routes.ANTENNA_FORM,
            arguments = listOf(navArgument("id") { type = NavType.StringType; defaultValue = "" })
        ) { entry ->
            val id = entry.arguments?.getString("id")?.toLongOrNull()
            AntennaFormScreen(container = container, antennaId = id, onDone = { navController.popBackStack() })
        }
        composable(
            route = Routes.ANTENNA_POINT,
            arguments = listOf(navArgument("id") { type = NavType.StringType; defaultValue = "" })
        ) { entry ->
            val id = entry.arguments?.getString("id")?.toLongOrNull()
            AntennaPointingScreen(container = container, antennaId = id ?: 0L, onBack = { navController.popBackStack() })
        }
        composable(Routes.REPEATERS) {
            RepeatersScreen(
                container = container,
                onBack = { navController.popBackStack() },
                onNewRepeater = { navController.navigate(Routes.repeaterForm(null)) },
                onEditRepeater = { id -> navController.navigate(Routes.repeaterForm(id)) },
                onPoint = { azimuth, label -> navController.navigate(Routes.pointing(azimuth, label)) }
            )
        }
        composable(
            route = Routes.REPEATER_FORM,
            arguments = listOf(navArgument("id") { type = NavType.StringType; defaultValue = "" })
        ) { entry ->
            val id = entry.arguments?.getString("id")?.toLongOrNull()
            RepeaterFormScreen(container = container, repeaterId = id, onDone = { navController.popBackStack() })
        }
        composable(Routes.SATELLITES) {
            SatellitesScreen(
                container = container,
                onBack = { navController.popBackStack() },
                onAddSatellite = { navController.navigate(Routes.SATELLITE_FORM) },
                onPoint = { azimuth, label -> navController.navigate(Routes.pointing(azimuth, label)) }
            )
        }
        composable(Routes.SATELLITE_FORM) {
            SatelliteFormScreen(container = container, onDone = { navController.popBackStack() })
        }
        composable(Routes.ACCESSIBILITY) {
            AccessibilitySettingsScreen(container, onBack = { navController.popBackStack() })
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(container, onBack = { navController.popBackStack() })
        }
    }
}
