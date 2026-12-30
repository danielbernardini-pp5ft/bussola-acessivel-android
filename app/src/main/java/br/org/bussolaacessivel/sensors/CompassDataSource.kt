package br.org.bussolaacessivel.sensors

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import br.org.bussolaacessivel.compass.AccuracyLevel
import br.org.bussolaacessivel.compass.CompassProcessor
import br.org.bussolaacessivel.compass.CompassState
import br.org.bussolaacessivel.compass.SensorAvailability
import br.org.bussolaacessivel.compass.SensorSource
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlin.math.abs

/** Fonte de leituras da bússola. Abstrai o SensorManager para permitir testes com dados simulados. */
interface CompassDataSource {
    fun availability(): SensorAvailability
    fun readings(): Flow<CompassState>
}

/**
 * Implementação real com SensorManager.
 *
 * Fonte preferida: TYPE_ROTATION_VECTOR (fusão do Android), acompanhado do
 * magnetômetro apenas para diagnóstico de magnitude/interferência.
 * Alternativa: TYPE_ACCELEROMETER + TYPE_MAGNETIC_FIELD.
 *
 * A orientação é sempre relativa aos eixos naturais do aparelho (retrato):
 * a borda superior (+Y) define o azimute, mesmo que a tela esteja em outra rotação.
 */
class AndroidCompassDataSource(context: Context) : CompassDataSource {

    private val sensorManager: SensorManager? =
        context.applicationContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager

    override fun availability(): SensorAvailability {
        val sm = sensorManager ?: return SensorAvailability()
        return SensorAvailability(
            rotationVector = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null,
            magnetometer = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD) != null,
            accelerometer = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) != null,
            gyroscope = sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null,
            orientation = sm.getDefaultSensor(Sensor.TYPE_ORIENTATION) != null,
            gameRotationVector = sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) != null
        )
    }

    override fun readings(): Flow<CompassState> = callbackFlow {
        val sm = sensorManager
        val availability = availability()
        if (sm == null || !availability.canComputeCompass) {
            trySend(
                CompassState.Unavailable(
                    availability,
                    availability.missingRequiredMessage ?: "Bússola indisponível neste aparelho."
                )
            )
            awaitClose { }
            return@callbackFlow
        }

        val source = availability.selectedSource
        val processor = CompassProcessor()
        val rotationSensor = sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        val magSensor = sm.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        val accelSensor = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        var latestAccel: FloatArray? = null
        var latestAccelTs = 0L
        var latestMag: FloatArray? = null
        var latestMagTs = 0L
        var rvAccuracy = AccuracyLevel.UNKNOWN
        var magAccuracy = AccuracyLevel.UNKNOWN
        var accelAccuracy = AccuracyLevel.UNKNOWN

        fun worse(a: AccuracyLevel, b: AccuracyLevel): AccuracyLevel = when {
            a == AccuracyLevel.UNKNOWN -> b
            b == AccuracyLevel.UNKNOWN -> a
            a.ordinal <= b.ordinal -> a
            else -> b
        }

        fun updateEffectiveAccuracy() {
            val effective = if (source == SensorSource.ROTATION_VECTOR) {
                if (rvAccuracy != AccuracyLevel.UNKNOWN) rvAccuracy else magAccuracy
            } else {
                worse(magAccuracy, accelAccuracy)
            }
            processor.setAccuracy(effective)
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                event ?: return
                when (event.sensor.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> {
                        if (source == SensorSource.ROTATION_VECTOR) {
                            processor.processRotationVector(event.values, event.timestamp)?.let { reading ->
                                trySend(CompassState.Active(reading))
                            }
                        }
                    }
                    Sensor.TYPE_MAGNETIC_FIELD -> {
                        if (source == SensorSource.ACCEL_MAG) {
                            latestMag = event.values.copyOf(minOf(3, event.values.size))
                            latestMagTs = event.timestamp
                            processCombined(event.timestamp)
                        } else {
                            processor.onMagnetometer(event.values, event.timestamp)
                        }
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        if (source == SensorSource.ACCEL_MAG) {
                            latestAccel = event.values.copyOf(minOf(3, event.values.size))
                            latestAccelTs = event.timestamp
                            processCombined(event.timestamp)
                        }
                    }
                }
            }

            private fun processCombined(timestamp: Long) {
                val accel = latestAccel ?: return
                val mag = latestMag ?: return
                if (abs(timestamp - latestAccelTs) > 1_000_000_000L || abs(timestamp - latestMagTs) > 1_000_000_000L) {
                    return
                }
                processor.processAccelMag(accel, mag, timestamp)?.let { reading ->
                    trySend(CompassState.Active(reading))
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
                when (sensor?.type) {
                    Sensor.TYPE_ROTATION_VECTOR -> rvAccuracy = AccuracyLevel.fromAndroidStatus(accuracy)
                    Sensor.TYPE_MAGNETIC_FIELD -> magAccuracy = AccuracyLevel.fromAndroidStatus(accuracy)
                    Sensor.TYPE_ACCELEROMETER -> accelAccuracy = AccuracyLevel.fromAndroidStatus(accuracy)
                }
                updateEffectiveAccuracy()
            }
        }

        var registered = false
        if (source == SensorSource.ROTATION_VECTOR && rotationSensor != null) {
            registered = sm.registerListener(listener, rotationSensor, SensorManager.SENSOR_DELAY_UI)
            if (magSensor != null) {
                sm.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
            }
        } else if (accelSensor != null && magSensor != null) {
            registered = sm.registerListener(listener, accelSensor, SensorManager.SENSOR_DELAY_UI)
            registered = sm.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI) && registered
        }

        if (!registered) {
            trySend(
                CompassState.Unavailable(
                    availability,
                    "Não foi possível ativar os sensores da bússola neste aparelho."
                )
            )
        }

        awaitClose {
            sm.unregisterListener(listener)
        }
    }
}
