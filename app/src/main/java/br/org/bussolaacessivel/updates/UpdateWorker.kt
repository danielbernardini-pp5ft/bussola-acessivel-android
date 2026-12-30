package br.org.bussolaacessivel.updates

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import br.org.bussolaacessivel.BussolaApp
import br.org.bussolaacessivel.MainActivity
import br.org.bussolaacessivel.R
import java.util.concurrent.TimeUnit

/**
 * Verificação periódica de atualizações em segundo plano (WorkManager).
 * Apenas consulta e notifica; nunca baixa nem instala automaticamente.
 */
class UpdateWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? BussolaApp ?: return Result.success()
        val container = app.container
        val settings = container.settingsRepository.current()
        if (!settings.updateAutoCheck) return Result.success()

        return when (val outcome = container.updateManager.checkForUpdate(force = false)) {
            is UpdateCheckOutcome.Available -> {
                if (!outcome.ignored) {
                    notifyUpdateAvailable(outcome.info.versionName)
                }
                Result.success()
            }
            else -> Result.success()
        }
    }

    private fun notifyUpdateAvailable(versionName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(applicationContext, android.Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }
        val manager = NotificationManagerCompat.from(applicationContext)
        if (!manager.areNotificationsEnabled()) return

        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(MainActivity.EXTRA_OPEN_UPDATES, true)
        }
        val pending = PendingIntent.getActivity(
            applicationContext,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Atualização disponível")
            .setContentText("Versão $versionName do Bússola Acessível disponível. Toque para ver os detalhes.")
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { manager.notify(NOTIFICATION_ID, notification) }
    }

    companion object {
        const val CHANNEL_ID = "updates"
        private const val NOTIFICATION_ID = 2001
        private const val UNIQUE_WORK_NAME = "bussola_update_check"

        fun createNotificationChannel(context: Context) {
            // minSdk 26 (Android 8.0): canais de notificação estão sempre disponíveis.
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Atualizações do aplicativo",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Avisos de novas versões publicadas no GitHub Releases."
            }
            manager.createNotificationChannel(channel)
        }

        /** Agenda ou cancela a verificação periódica conforme a configuração do usuário. */
        fun schedule(context: Context, autoCheck: Boolean, intervalHours: Int) {
            val workManager = WorkManager.getInstance(context.applicationContext)
            if (!autoCheck) {
                workManager.cancelUniqueWork(UNIQUE_WORK_NAME)
                return
            }
            val hours = intervalHours.coerceAtLeast(1).toLong()
            val request = PeriodicWorkRequestBuilder<UpdateWorker>(hours, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            workManager.enqueueUniquePeriodicWork(
                UNIQUE_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
        }
    }
}
