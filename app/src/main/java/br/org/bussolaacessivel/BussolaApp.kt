package br.org.bussolaacessivel

import android.app.Application
import br.org.bussolaacessivel.updates.UpdateWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BussolaApp : Application() {

    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        UpdateWorker.createNotificationChannel(this)
        appScope.launch {
            val settings = container.settingsRepository.current()
            UpdateWorker.schedule(this@BussolaApp, settings.updateAutoCheck, settings.updateIntervalHours)
        }
    }
}
