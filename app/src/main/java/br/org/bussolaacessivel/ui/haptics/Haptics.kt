package br.org.bussolaacessivel.ui.haptics

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Feedback tátil configurável. Cada modalidade tem um padrão distinto.
 * Se o aparelho não tiver vibrador, as chamadas não fazem nada.
 */
class Haptics(context: Context) {

    private val vibrator: Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (e: Exception) {
        null
    }

    private val available: Boolean = try {
        vibrator?.hasVibrator() == true
    } catch (e: Exception) {
        false
    }

    /** Vibração curta ao entrar em uma nova direção cardeal (8 pontos). */
    fun cardinal() = vibrate(longArrayOf(0, 25))

    /** Padrão de confirmação quando a direção atinge a tolerância (alinhado). */
    fun aligned() = vibrate(longArrayOf(0, 60, 80, 60))

    /** Padrão distinto quando o azimute desejado é atingido com precisão (≤ 1°). */
    fun target() = vibrate(longArrayOf(0, 140))

    /** Padrão de alerta quando os sensores estão instáveis. */
    fun sensorAlert() = vibrate(longArrayOf(0, 40, 60, 40, 60, 120))

    private fun vibrate(pattern: LongArray) {
        val v = vibrator ?: return
        if (!available) return
        try {
            // minSdk 26 (Android 8.0): VibrationEffect está sempre disponível.
            v.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } catch (e: Exception) {
            // Vibração é opcional; nunca deve interromper o aplicativo.
        }
    }
}
