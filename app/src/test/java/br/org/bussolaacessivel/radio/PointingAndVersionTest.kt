package br.org.bussolaacessivel.radio

import br.org.bussolaacessivel.antenna.AntennaPointing
import br.org.bussolaacessivel.antenna.TiltState
import br.org.bussolaacessivel.compass.AccuracyLevel
import br.org.bussolaacessivel.compass.DirectionSystem
import br.org.bussolaacessivel.compass.SensorStability
import br.org.bussolaacessivel.updates.AppVersion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PointingAndVersionTest {

    // ------------------------- PointingGuidance -------------------------

    @Test fun guidance_specExample_current115_target135() {
        val r = PointingGuidance.evaluate(135.0, 115.0, 5.0, SensorStability.STABLE, AccuracyLevel.HIGH)
        assertEquals(GuidanceState.TURN_CLOCKWISE, r.state)
        assertFalse(r.withinTolerance)
        assertEquals(20.0, r.signedDifferenceDeg!!, 1e-9)
        assertEquals(20.0, r.absDifferenceDeg!!, 1e-9)
        assertEquals("Faltam 20 graus no sentido horário.", r.message)
        assertEquals(135.0, r.desiredAzimuthDeg, 1e-9)
        assertEquals(115.0, r.currentAzimuthDeg!!, 1e-9)
    }

    @Test fun guidance_counterClockwise() {
        val r = PointingGuidance.evaluate(135.0, 150.0, 5.0, SensorStability.STABLE, AccuracyLevel.HIGH)
        assertEquals(GuidanceState.TURN_COUNTERCLOCKWISE, r.state)
        assertEquals(-15.0, r.signedDifferenceDeg!!, 1e-9)
        assertEquals("Faltam 15 graus no sentido anti-horário.", r.message)
    }

    @Test fun guidance_wrapsAroundNorth() {
        val right = PointingGuidance.evaluate(5.0, 355.0, 3.0, SensorStability.STABLE, AccuracyLevel.MEDIUM)
        assertEquals(GuidanceState.TURN_CLOCKWISE, right.state)
        assertEquals(10.0, right.signedDifferenceDeg!!, 1e-9)
        val left = PointingGuidance.evaluate(355.0, 5.0, 3.0, SensorStability.STABLE, AccuracyLevel.MEDIUM)
        assertEquals(GuidanceState.TURN_COUNTERCLOCKWISE, left.state)
        assertEquals(-10.0, left.signedDifferenceDeg!!, 1e-9)
    }

    @Test fun guidance_alignedWithinToleranceWhenStable() {
        val r = PointingGuidance.evaluate(135.0, 137.0, 5.0, SensorStability.STABLE, AccuracyLevel.HIGH)
        assertEquals(GuidanceState.ALIGNED, r.state)
        assertTrue(r.withinTolerance)
        assertEquals("Direção alinhada.", r.message)
        assertTrue(r.spokenMessage.contains("Direção alinhada"))
        // No limite exato da tolerância ainda é alinhado
        val edge = PointingGuidance.evaluate(135.0, 140.0, 5.0, SensorStability.STABLE, AccuracyLevel.HIGH)
        assertEquals(GuidanceState.ALIGNED, edge.state)
    }

    @Test fun guidance_neverAlignedWhenUnstable() {
        val r = PointingGuidance.evaluate(135.0, 135.0, 5.0, SensorStability.UNSTABLE, AccuracyLevel.HIGH)
        assertEquals(GuidanceState.SENSOR_UNSTABLE, r.state)
        assertFalse(r.withinTolerance)
        assertTrue(r.message.contains("Leitura instável"))
        assertTrue(r.message.contains("Não é possível confirmar o alinhamento"))
        assertFalse(r.message.contains("Direção alinhada"))
    }

    @Test fun guidance_neverAlignedWithModerateOrUnknownStability() {
        for (st in listOf(SensorStability.MODERATE, SensorStability.UNKNOWN)) {
            val r = PointingGuidance.evaluate(90.0, 90.0, 5.0, st, AccuracyLevel.HIGH)
            assertEquals(GuidanceState.SENSOR_UNSTABLE, r.state)
            assertFalse(r.withinTolerance)
        }
    }

    @Test fun guidance_neverAlignedWithBadCalibration() {
        val low = PointingGuidance.evaluate(90.0, 90.0, 5.0, SensorStability.STABLE, AccuracyLevel.LOW)
        assertEquals(GuidanceState.SENSOR_UNSTABLE, low.state)
        assertFalse(low.withinTolerance)
        assertTrue(low.message.contains("Calibração insuficiente"))

        val unreliable = PointingGuidance.evaluate(90.0, 90.0, 5.0, SensorStability.STABLE, AccuracyLevel.UNRELIABLE)
        assertEquals(GuidanceState.SENSOR_UNSTABLE, unreliable.state)
        assertFalse(unreliable.withinTolerance)
        assertTrue(unreliable.message.contains("Calibração"))
    }

    @Test fun guidance_unstableStillReportsDifference() {
        val r = PointingGuidance.evaluate(135.0, 115.0, 5.0, SensorStability.UNSTABLE, AccuracyLevel.HIGH)
        assertEquals(GuidanceState.SENSOR_UNSTABLE, r.state)
        assertEquals(20.0, r.signedDifferenceDeg!!, 1e-9)
        assertTrue(r.message.contains("Faltam 20 graus no sentido horário"))
        assertTrue(r.message.contains("Leitura instável"))
    }

    @Test fun guidance_sensorUnavailable() {
        val r = PointingGuidance.evaluate(135.0, null, 5.0, SensorStability.UNKNOWN, AccuracyLevel.UNKNOWN)
        assertEquals(GuidanceState.SENSOR_UNAVAILABLE, r.state)
        assertFalse(r.withinTolerance)
        assertNull(r.signedDifferenceDeg)
        assertTrue(r.message.contains("Sensores indisponíveis"))
    }

    @Test fun guidance_decimalsAndPrecision() {
        val r = PointingGuidance.evaluate(
            100.4, 100.0, 0.2, SensorStability.STABLE, AccuracyLevel.HIGH,
            decimals = 1, directionSystem = DirectionSystem.EIGHT
        )
        assertEquals("Faltam 0,4 graus no sentido horário.", r.message)
        assertEquals("Faltam zero vírgula quatro graus no sentido horário.", r.spokenMessage)
        // Com 0 casas, a mensagem visível arredonda e a tolerância continua exata
        val rounded = PointingGuidance.evaluate(100.4, 100.0, 0.2, SensorStability.STABLE, AccuracyLevel.HIGH, decimals = 0)
        assertTrue(rounded.message.contains("sentido horário"))
    }

    // ------------------------- AntennaPointing -------------------------

    @Test fun antenna_offsetRelatesPhoneToFront() {
        // Marca de referência aponta para o refletor; frente (diretores) fica 180° à frente.
        assertEquals(315.0, AntennaPointing.requiredPhoneAzimuth(135.0, 180.0), 1e-9)
        assertEquals(135.0, AntennaPointing.frontAzimuthFromPhone(315.0, 180.0), 1e-9)
        assertEquals(0.0, AntennaPointing.frontDifference(135.0, 315.0, 180.0), 1e-9)
        // Marca alinhada com a frente (offset 0)
        assertEquals(135.0, AntennaPointing.requiredPhoneAzimuth(135.0, 0.0), 1e-9)
        assertEquals(45.0, AntennaPointing.requiredPhoneAzimuth(0.0, 315.0), 1e-9)
        // Diferença de frente a partir do telefone
        val diff = AntennaPointing.frontDifference(135.0, 300.0, 180.0) // frente atual = 120
        assertEquals(15.0, diff, 1e-9)
        assertEquals(350.0, AntennaPointing.normalizeFrontOffset(-10.0), 1e-9)
        assertEquals(0.0, AntennaPointing.normalizeFrontOffset(Double.NaN), 1e-9)
    }

    @Test fun antenna_tiltGuidance() {
        val raise = AntennaPointing.evaluateTilt(30.0, 12.0, 3.0)
        assertEquals(TiltState.RAISE, raise.state)
        assertEquals(18.0, raise.differenceDeg!!, 1e-9)
        assertEquals("Aumente a inclinação em 18 graus.", raise.message)

        val lower = AntennaPointing.evaluateTilt(30.0, 35.0, 3.0)
        assertEquals(TiltState.LOWER, lower.state)
        assertEquals("Diminua a inclinação em 5 graus.", lower.message)

        val aligned = AntennaPointing.evaluateTilt(30.0, 29.0, 3.0)
        assertEquals(TiltState.ALIGNED, aligned.state)
        assertEquals("Inclinação alinhada.", aligned.message)

        val unknown = AntennaPointing.evaluateTilt(30.0, null, 3.0)
        assertEquals(TiltState.UNKNOWN, unknown.state)
        assertTrue(unknown.message.contains("indisponível"))

        // Valores fora da faixa são limitados a [-90, 90]
        val clamped = AntennaPointing.evaluateTilt(120.0, 0.0, 3.0)
        assertEquals(90.0, clamped.desiredTiltDeg, 1e-9)
    }

    @Test fun antenna_describesFrontOffset() {
        assertTrue(AntennaPointing.describeFrontOffset(0.0).contains("mesma direção"))
        assertTrue(AntennaPointing.describeFrontOffset(180.0).contains("oposta"))
        assertTrue(AntennaPointing.describeFrontOffset(90.0).contains("90°"))
        assertTrue(AntennaPointing.describeFrontOffset(45.0).contains("45°"))
    }

    // ------------------------- Versão / atualização -------------------------

    @Test fun version_parse() {
        assertEquals(AppVersion(1, 2, 3), AppVersion.parse("1.2.3"))
        assertEquals(AppVersion(1, 2, 3), AppVersion.parse("v1.2.3"))
        assertEquals(AppVersion(1, 2, 3), AppVersion.parse("V1.2.3+build.5"))
        assertEquals(AppVersion(1, 2, 0), AppVersion.parse("1.2"))
        assertEquals(AppVersion(2, 0, 0), AppVersion.parse("2"))
        assertEquals("1.2.3-beta.1", AppVersion.parse("1.2.3-beta.1").toString())
        assertNull(AppVersion.parse(null))
        assertNull(AppVersion.parse(""))
        assertNull(AppVersion.parse("abc"))
        assertNull(AppVersion.parse("1.2.x"))
    }

    @Test fun version_compare() {
        assertTrue(AppVersion.parse("1.0.1")!! > AppVersion.parse("1.0.0")!!)
        assertTrue(AppVersion.parse("1.10.0")!! > AppVersion.parse("1.9.9")!!)
        assertTrue(AppVersion.parse("2.0.0")!! > AppVersion.parse("1.99.99")!!)
        assertEquals(0, AppVersion.parse("1.2.3")!!.compareTo(AppVersion.parse("v1.2.3")!!))
        // Pré-versão é anterior à versão final
        assertTrue(AppVersion.parse("1.0.0")!! > AppVersion.parse("1.0.0-rc.1")!!)
        assertTrue(AppVersion.parse("1.0.0-rc.2")!! > AppVersion.parse("1.0.0-rc.1")!!)
        assertTrue(AppVersion.parse("1.0.0-rc.10")!! > AppVersion.parse("1.0.0-rc.9")!!)
        assertTrue(AppVersion.parse("1.0.0-beta")!! > AppVersion.parse("1.0.0-alpha")!!)
        assertTrue(AppVersion.parse("1.0.0-1")!! < AppVersion.parse("1.0.0-alpha")!!)
    }

    @Test fun version_isNewer() {
        assertTrue(AppVersion.isNewer("1.0.1", "1.0.0"))
        assertTrue(AppVersion.isNewer("v1.1.0", "1.0.9"))
        assertFalse(AppVersion.isNewer("1.0.0", "1.0.0"))
        assertFalse(AppVersion.isNewer("0.9.9", "1.0.0"))
        assertFalse(AppVersion.isNewer("versão inválida", "1.0.0"))
        assertFalse(AppVersion.isNewer("1.0.1", null))
        assertFalse(AppVersion.isNewer(null, "1.0.0"))
    }

    @Test fun version_neverTreatsGarbageAsUpdate() {
        assertNotNull(AppVersion.parse("10.0.0"))
        assertFalse(AppVersion.isNewer("latest", "1.0.0"))
        assertFalse(AppVersion.isNewer("1.0.0.0.0.0.0", "1.0.0"))
    }
}
