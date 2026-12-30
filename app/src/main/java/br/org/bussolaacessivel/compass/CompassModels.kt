package br.org.bussolaacessivel.compass

/** Nível de precisão do sensor, conforme os estados do Android (SensorManager). */
enum class AccuracyLevel {
    UNRELIABLE, LOW, MEDIUM, HIGH, UNKNOWN;

    companion object {
        fun fromAndroidStatus(status: Int): AccuracyLevel = when (status) {
            0 -> UNRELIABLE
            1 -> LOW
            2 -> MEDIUM
            3 -> HIGH
            else -> UNKNOWN
        }
    }
}

/** Estabilidade calculada a partir da janela recente de leituras. */
enum class SensorStability {
    UNKNOWN, STABLE, MODERATE, UNSTABLE
}

/** Fonte efetivamente usada para calcular a orientação. */
enum class SensorSource {
    ROTATION_VECTOR, ACCEL_MAG, NONE
}

/** Disponibilidade dos sensores do aparelho. */
data class SensorAvailability(
    val rotationVector: Boolean = false,
    val magnetometer: Boolean = false,
    val accelerometer: Boolean = false,
    val gyroscope: Boolean = false,
    val orientation: Boolean = false,
    val gameRotationVector: Boolean = false
) {
    val hasAccelMag: Boolean get() = magnetometer && accelerometer
    val canComputeCompass: Boolean get() = rotationVector || hasAccelMag

    val selectedSource: SensorSource
        get() = when {
            rotationVector -> SensorSource.ROTATION_VECTOR
            hasAccelMag -> SensorSource.ACCEL_MAG
            else -> SensorSource.NONE
        }

    /** Texto acessível explicando o que falta. */
    val missingRequiredMessage: String?
        get() = when {
            canComputeCompass -> null
            !magnetometer && !accelerometer && !rotationVector ->
                "Este aparelho não tem magnetômetro, acelerômetro nem vetor de rotação. A bússola não pode funcionar."
            !magnetometer && !rotationVector ->
                "Magnetômetro indisponível. A bússola não pode determinar o norte."
            !accelerometer && !rotationVector ->
                "Acelerômetro indisponível. A bússola não pode determinar a orientação."
            else ->
                "Sensores necessários indisponíveis. A bússola não pode funcionar."
        }
}

/** Leitura processada e filtrada da bússola. */
data class ProcessedReading(
    val azimuthMagneticDeg: Double,
    /** Inclinação da borda superior do aparelho em relação ao horizonte (graus; positivo = levantada). */
    val tiltDeg: Double,
    val accuracy: AccuracyLevel,
    val magneticMagnitudeUt: Double?,
    val stability: SensorStability,
    val magneticInterference: Boolean,
    val source: SensorSource,
    val timestampNanos: Long
)

/** Estado exposto pelo fluxo da bússola. */
sealed interface CompassState {
    data class Unavailable(val availability: SensorAvailability, val message: String) : CompassState
    data class Active(val reading: ProcessedReading) : CompassState
}
