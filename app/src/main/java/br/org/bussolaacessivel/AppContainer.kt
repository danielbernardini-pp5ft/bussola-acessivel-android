package br.org.bussolaacessivel

import android.content.Context
import br.org.bussolaacessivel.geo.AndroidDeclinationSource
import br.org.bussolaacessivel.geo.DeclinationSource
import br.org.bussolaacessivel.propagation.OpenPropagationClient
import br.org.bussolaacessivel.propagation.PropagationProvider
import br.org.bussolaacessivel.satellites.CelestrakClient
import br.org.bussolaacessivel.satellites.SatelliteRepository
import br.org.bussolaacessivel.sensors.AndroidCompassDataSource
import br.org.bussolaacessivel.sensors.CompassDataSource
import br.org.bussolaacessivel.storage.AntennaRepository
import br.org.bussolaacessivel.storage.AppDatabase
import br.org.bussolaacessivel.storage.RepeaterRepository
import br.org.bussolaacessivel.storage.SettingsRepository
import br.org.bussolaacessivel.storage.StationRepository
import br.org.bussolaacessivel.updates.GitHubReleasesClient
import br.org.bussolaacessivel.updates.UpdateManager

/**
 * Contêiner de dependências do aplicativo (injeção manual, sem framework).
 * Os testes instrumentados podem substituir [compassDataSource] por uma fonte
 * simulada antes de abrir a Activity.
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val settingsRepository = SettingsRepository(appContext)
    val database = AppDatabase.getInstance(appContext)
    val stationRepository = StationRepository(database.stationDao())
    val antennaRepository = AntennaRepository(database.antennaDao())
    val repeaterRepository = RepeaterRepository(database.repeaterDao())
    val satelliteRepository = SatelliteRepository(database.satelliteDao(), CelestrakClient())
    val declinationSource: DeclinationSource = AndroidDeclinationSource()
    val updateManager = UpdateManager(appContext, settingsRepository, GitHubReleasesClient())

    /** Fonte de leituras da bússola. Substituível em testes por dados simulados. */
    var compassDataSource: CompassDataSource = AndroidCompassDataSource(appContext)

    /** Fábrica da camada de propagação (independente e substituível). */
    var propagationProviderFactory: (String) -> PropagationProvider = { url -> OpenPropagationClient(url) }

    fun propagationProvider(url: String): PropagationProvider = propagationProviderFactory(url)
}
