package br.org.bussolaacessivel.compass

import br.org.bussolaacessivel.core.AngleMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompassProcessorTest {

    private val step15Hz = 66_666_667L

    // ------------------------- OrientationMath -------------------------

    @Test fun orientation_rotationVectorRecoversAzimuthAndTilt() {
        val cases = listOf(
            Triple(0.0, 0.0, "Norte"),
            Triple(45.0, 0.0, "Nordeste"),
            Triple(90.0, 0.0, "Leste"),
            Triple(135.0, 10.0, "Sudeste"),
            Triple(180.0, -20.0, "Sul"),
            Triple(270.0, 30.0, "Oeste"),
            Triple(315.0, 45.0, "Noroeste"),
            Triple(359.5, 0.0, "Norte")
        )
        for ((az, tilt, label) in cases) {
            val r = FloatArray(9)
            assertTrue(label, OrientationMath.rotationMatrixFromRotationVector(TestSensors.rotationVector(az, tilt), r))
            assertEquals(label, az, OrientationMath.azimuthDegrees(r), 0.05)
            assertEquals(label, tilt, OrientationMath.tiltDegrees(r), 0.05)
            val r4 = FloatArray(9)
            assertTrue(label, OrientationMath.rotationMatrixFromRotationVector(
                TestSensors.rotationVector(az, tilt, fourComponents = true), r4))
            assertEquals(label, az, OrientationMath.azimuthDegrees(r4), 0.05)
        }
    }

    @Test fun orientation_accelMagRecoversAzimuth() {
        for (az in listOf(0.0, 30.0, 78.5, 90.0, 179.0, 225.0, 300.0, 359.0)) {
            val accel = TestSensors.accelerometer(az)
            val mag = TestSensors.magnetometer(az)
            val r = FloatArray(9)
            assertTrue("az=$az", OrientationMath.rotationMatrixFromAccelMag(accel, mag, r))
            assertEquals("az=$az", az, OrientationMath.azimuthDegrees(r), 0.1)
            assertEquals("tilt az=$az", 0.0, OrientationMath.tiltDegrees(r), 0.1)
        }
        // Com inclinação do aparelho
        val accel = TestSensors.accelerometer(120.0, 25.0)
        val mag = TestSensors.magnetometer(120.0, 25.0)
        val r = FloatArray(9)
        assertTrue(OrientationMath.rotationMatrixFromAccelMag(accel, mag, r))
        assertEquals(120.0, OrientationMath.azimuthDegrees(r), 0.2)
        assertEquals(25.0, OrientationMath.tiltDegrees(r), 0.2)
    }

    @Test fun orientation_invalidRotationVectorIsRejected() {
        val r = FloatArray(9)
        assertFalse(OrientationMath.rotationMatrixFromRotationVector(floatArrayOf(Float.NaN, 0f, 0f), r))
        assertFalse(OrientationMath.rotationMatrixFromRotationVector(floatArrayOf(Float.POSITIVE_INFINITY, 0f, 0f), r))
        assertFalse(OrientationMath.rotationMatrixFromRotationVector(floatArrayOf(0f, 0f), r))
        assertFalse(OrientationMath.rotationMatrixFromRotationVector(floatArrayOf(0f, 0f, 0f, 0f), r))
        assertFalse(OrientationMath.rotationMatrixFromRotationVector(floatArrayOf(0.9f, 0.9f, 0f), r)) // |xy| > 1
    }

    @Test fun orientation_invalidAccelMagIsRejected() {
        val r = FloatArray(9)
        assertFalse(OrientationMath.rotationMatrixFromAccelMag(floatArrayOf(0f, 0f, 0f), floatArrayOf(0f, 20f, 0f), r))
        assertFalse(OrientationMath.rotationMatrixFromAccelMag(floatArrayOf(0f, 0f, 9.8f), floatArrayOf(0f, 0f, 0f), r))
        assertFalse(OrientationMath.rotationMatrixFromAccelMag(floatArrayOf(0f, 0f, 9.8f), floatArrayOf(Float.NaN, 20f, 0f), r))
        // Campo paralelo à gravidade: direção indeterminada
        assertFalse(OrientationMath.rotationMatrixFromAccelMag(floatArrayOf(0f, 0f, 9.8f), floatArrayOf(0f, 0f, 25f), r))
        // Aceleração de queda livre (0g) e campo fora de faixa
        assertFalse(OrientationMath.rotationMatrixFromAccelMag(floatArrayOf(0f, 0f, 1f), floatArrayOf(0f, 20f, 0f), r))
        assertFalse(OrientationMath.rotationMatrixFromAccelMag(floatArrayOf(0f, 0f, 9.8f), floatArrayOf(0f, 300f, 0f), r))
    }

    // ------------------------- CompassProcessor -------------------------

    @Test fun processor_firstSampleIsExact() {
        val p = CompassProcessor()
        p.setAccuracy(AccuracyLevel.HIGH)
        val reading = p.processRotationVector(TestSensors.rotationVector(123.4), 0L)
        assertNotNull(reading)
        assertEquals(123.4, reading!!.azimuthMagneticDeg, 0.1)
        assertEquals(AccuracyLevel.HIGH, reading.accuracy)
        assertEquals(SensorSource.ROTATION_VECTOR, reading.source)
        assertEquals(0.0, reading.tiltDeg, 0.1)
    }

    @Test fun processor_ignoresInvalidAndOutOfOrderSamples() {
        val p = CompassProcessor()
        assertNull(p.processRotationVector(floatArrayOf(Float.NaN, 0f, 0f), 1L))
        assertNull(p.processRotationVector(floatArrayOf(0f, 0f), 1L))
        val first = p.processRotationVector(TestSensors.rotationVector(10.0), 1000L)
        assertNotNull(first)
        // Mesmo timestamp e timestamp anterior são rejeitados
        assertNull(p.processRotationVector(TestSensors.rotationVector(50.0), 1000L))
        assertNull(p.processRotationVector(TestSensors.rotationVector(50.0), 999L))
    }

    @Test fun processor_accelMagProducesReadingAndRejectsInvalid() {
        val p = CompassProcessor()
        p.setAccuracy(AccuracyLevel.MEDIUM)
        val reading = p.processAccelMag(
            TestSensors.accelerometer(210.0),
            TestSensors.magnetometer(210.0, strengthUt = 23.0),
            1000L
        )
        assertNotNull(reading)
        assertEquals(210.0, reading!!.azimuthMagneticDeg, 0.1)
        assertEquals(23.0, reading.magneticMagnitudeUt!!, 0.1)
        assertEquals(SensorSource.ACCEL_MAG, reading.source)
        assertEquals(3000L, 1000L + 2000L)
        assertNull(p.processAccelMag(floatArrayOf(0f, 0f, 0f), TestSensors.magnetometer(10.0), 2000L))
        // A leitura inválida não deve corromper o estado: amostra válida seguinte funciona.
        assertNotNull(p.processAccelMag(
            TestSensors.accelerometer(212.0),
            TestSensors.magnetometer(212.0),
            3000L
        ))
    }

    @Test fun processor_filterReducesNoiseWithoutWrapJump() {
        val p = CompassProcessor()
        val noise = doubleArrayOf(3.0, -3.0, 2.5, -2.5, 3.0, -3.0, 2.0, -2.0)
        var t = 0L
        val outputs = mutableListOf<Double>()
        for (i in 0 until 60) {
            val raw = AngleMath.normalize360(354.0 + noise[i % noise.size])
            val r = p.processRotationVector(TestSensors.rotationVector(raw), t)
            assertNotNull(r)
            outputs.add(r!!.azimuthMagneticDeg)
            t += step15Hz
        }
        // Saída filtrada deve ficar próxima de 354 (média), sem saltos para ~180
        val steady = outputs.drop(20)
        for (o in steady) {
            assertTrue("saída $o", AngleMath.angularDistance(o, 354.0) < 2.0)
        }
        // A filtragem reduz a dispersão em relação à entrada
        val inSpread = outputs.take(60).indices.maxOf { AngleMath.angularDistance(354.0, 354.0 + noise[it % noise.size]) }
        val outSpread = outputs.drop(20).maxOf { AngleMath.angularDistance(it, 354.0) }
        assertTrue(outSpread < inSpread)
    }

    @Test fun processor_filterCrossesNorthSmoothly() {
        val p = CompassProcessor()
        p.processRotationVector(TestSensors.rotationVector(358.0), 0L)
        val r = p.processRotationVector(TestSensors.rotationVector(2.0), 100_000_000L)
        assertNotNull(r)
        // Deve ficar perto de 0 (entre 358 e 2), não pular para ~180
        assertTrue("obtido ${r!!.azimuthMagneticDeg}", AngleMath.angularDistance(r.azimuthMagneticDeg, 0.0) < 4.0)
    }

    @Test fun processor_stabilityGoesFromUnknownToStableWhenStill() {
        val p = CompassProcessor()
        var t = 0L
        val early = p.processRotationVector(TestSensors.rotationVector(60.0), t)
        assertEquals(SensorStability.UNKNOWN, early!!.stability)
        t += step15Hz
        val second = p.processRotationVector(TestSensors.rotationVector(60.0), t)
        assertEquals(SensorStability.UNKNOWN, second!!.stability)
        // Depois de mais de 0,5 s parado, deve ser STABLE
        var last: ProcessedReading? = null
        repeat(20) {
            t += step15Hz
            last = p.processRotationVector(TestSensors.rotationVector(60.0), t)
        }
        assertEquals(SensorStability.STABLE, last!!.stability)
    }

    @Test fun processor_unstableWhenTurningFast() {
        val p = CompassProcessor()
        var t = 0L
        var last: ProcessedReading? = null
        // 60°/s a 15 Hz => 4°/amostra
        for (i in 0 until 30) {
            last = p.processRotationVector(TestSensors.rotationVector(60.0 + i * 4.0), t)
            t += step15Hz
        }
        assertEquals(SensorStability.UNSTABLE, last!!.stability)
        assertFalse(last!!.magneticInterference)
    }

    @Test fun processor_moderateWhenDriftingSlowly() {
        val p = CompassProcessor()
        var t = 0L
        var last: ProcessedReading? = null
        // 5°/s => 0,33°/amostra a 15 Hz; em 1,5 s a dispersão em torno da média fica ~3,75°
        // (> 2,5° moderado, < 6° instável) e a velocidade angular fica abaixo de 12°/s.
        for (i in 0 until 30) {
            last = p.processRotationVector(TestSensors.rotationVector(60.0 + i * (5.0 / 15.0)), t)
            t += step15Hz
        }
        assertEquals(SensorStability.MODERATE, last!!.stability)
    }

    @Test fun processor_detectsMagneticInterferenceByMagnitudeRange() {
        val p = CompassProcessor()
        p.onMagnetometer(floatArrayOf(0f, 200f, 0f), 1000L) // 200 µT: fora da faixa terrestre
        val r = p.processRotationVector(TestSensors.rotationVector(90.0), 2000L)
        assertNotNull(r)
        assertTrue(r!!.magneticInterference)
        assertEquals(SensorStability.UNSTABLE, r.stability)
        assertEquals(200.0, r.magneticMagnitudeUt!!, 0.1)
    }

    @Test fun processor_detectsInterferenceByDeviationFromBaseline() {
        val p = CompassProcessor()
        p.onMagnetometer(floatArrayOf(0f, 40f, 0f), 1_000_000L) // baseline ~40 µT
        // 55 µT: 37,5% acima da linha de base -> interferência
        p.onMagnetometer(floatArrayOf(0f, 55f, 0f), 2_000_000L)
        val r = p.processRotationVector(TestSensors.rotationVector(45.0), 3_000_000L)
        assertNotNull(r)
        assertTrue(r!!.magneticInterference)
        assertEquals(SensorStability.UNSTABLE, r.stability)
    }

    @Test fun processor_normalFieldHasNoInterference() {
        val p = CompassProcessor()
        p.onMagnetometer(floatArrayOf(0f, 25f, 0f), 1_000_000L)
        val r = p.processRotationVector(TestSensors.rotationVector(45.0), 2_000_000L)
        assertNotNull(r)
        assertFalse(r!!.magneticInterference)
    }

    @Test fun processor_staleMagnetometerIsNotUsed() {
        val p = CompassProcessor()
        p.onMagnetometer(floatArrayOf(0f, 200f, 0f), 1_000_000L)
        // Leitura de rotação 3 s depois: a magnitude antiga (fora da faixa) expirou
        val r = p.processRotationVector(TestSensors.rotationVector(45.0), 4_000_000_000L)
        assertNotNull(r)
        assertNull(r!!.magneticMagnitudeUt)
        assertFalse(r.magneticInterference)
    }

    @Test fun processor_gapResetsFilter() {
        val p = CompassProcessor()
        p.processRotationVector(TestSensors.rotationVector(0.0), 0L)
        // 5 s de pausa: a próxima amostra deve sair exata (filtro reiniciado)
        val r = p.processRotationVector(TestSensors.rotationVector(200.0), 5_000_000_000L)
        assertNotNull(r)
        assertEquals(200.0, r!!.azimuthMagneticDeg, 0.1)
    }

    @Test fun processor_tiltFollowsSimulatedTilt() {
        val p = CompassProcessor()
        var t = 0L
        var last: ProcessedReading? = null
        repeat(40) {
            last = p.processRotationVector(TestSensors.rotationVector(30.0, 35.0), t)
            t += step15Hz
        }
        assertEquals(35.0, last!!.tiltDeg, 0.5)
    }

    @Test fun processor_resetClearsState() {
        val p = CompassProcessor()
        p.setAccuracy(AccuracyLevel.HIGH)
        p.processRotationVector(TestSensors.rotationVector(100.0), 0L)
        p.reset()
        val r = p.processRotationVector(TestSensors.rotationVector(10.0), 100L)
        assertNotNull(r)
        assertEquals(10.0, r!!.azimuthMagneticDeg, 0.1)
        assertEquals(AccuracyLevel.UNKNOWN, r.accuracy)
    }

    @Test fun accuracyLevelsMapFromAndroidStatus() {
        assertEquals(AccuracyLevel.UNRELIABLE, AccuracyLevel.fromAndroidStatus(0))
        assertEquals(AccuracyLevel.LOW, AccuracyLevel.fromAndroidStatus(1))
        assertEquals(AccuracyLevel.MEDIUM, AccuracyLevel.fromAndroidStatus(2))
        assertEquals(AccuracyLevel.HIGH, AccuracyLevel.fromAndroidStatus(3))
        assertEquals(AccuracyLevel.UNKNOWN, AccuracyLevel.fromAndroidStatus(-1))
    }

    @Test fun sensorAvailability_describesMissingSensors() {
        val none = SensorAvailability()
        assertFalse(none.canComputeCompass)
        assertEquals(SensorSource.NONE, none.selectedSource)
        assertNotNull(none.missingRequiredMessage)

        val onlyMag = SensorAvailability(magnetometer = true)
        assertFalse(onlyMag.canComputeCompass)
        assertTrue(onlyMag.missingRequiredMessage!!.contains("Acelerômetro"))

        val rv = SensorAvailability(rotationVector = true, magnetometer = true, accelerometer = true)
        assertTrue(rv.canComputeCompass)
        assertNull(rv.missingRequiredMessage)
        assertEquals(SensorSource.ROTATION_VECTOR, rv.selectedSource)

        val accelMag = SensorAvailability(accelerometer = true, magnetometer = true)
        assertEquals(SensorSource.ACCEL_MAG, accelMag.selectedSource)
    }
}
