package br.org.bussolaacessivel

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import br.org.bussolaacessivel.storage.AppSettings
import br.org.bussolaacessivel.ui.AppNavigation
import br.org.bussolaacessivel.ui.theme.BussolaTheme

class MainActivity : ComponentActivity() {

    private val pendingOpenUpdates = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingOpenUpdates.value = intent?.getBooleanExtra(EXTRA_OPEN_UPDATES, false) == true
        val container = (application as BussolaApp).container
        setContent {
            val settings by container.settingsRepository.settings.collectAsState(initial = AppSettings())
            BussolaTheme(settings) {
                AppNavigation(container = container, pendingOpenUpdates = pendingOpenUpdates)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(EXTRA_OPEN_UPDATES, false)) {
            pendingOpenUpdates.value = true
        }
    }

    companion object {
        const val EXTRA_OPEN_UPDATES = "br.org.bussolaacessivel.extra.OPEN_UPDATES"
    }
}
