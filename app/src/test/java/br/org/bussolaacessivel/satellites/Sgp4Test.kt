package br.org.bussolaacessivel.satellites

import br.org.bussolaacessivel.geo.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Vetores de referência gerados com a biblioteca Python `sgp4` 2.27
 * (implementação de referência do algoritmo de Vallado) para os mesmos TLEs
 * públicos da CelesTrak. Tolerância: 1e-3 km e 1e-4 km/s.
 */
class Sgp4Test {

    private val iss = Tle(
        "ISS (ZARYA)", 25544,
        "1 25544U 98067A   26364.21564957  .00009385  00000+0  17180-3 0  9994",
        "2 25544  51.6326  49.8177 0006427 183.1613 176.9336 15.50060364602141"
    )
    private val ao7 = Tle(
        "OSCAR 7 (AO-7)", 7530,
        "1 07530U 74089B   26364.27463499 -.00000048  00000+0 -13126-4 0  9998",
        "2 07530 101.9842  19.5125 0012448 116.9089 254.9147 12.53701191385095"
    )
    private val ao10 = Tle(
        "PHASE 3B (AO-10)", 14129,
        "1 14129U 83058B   26362.53136015 -.00000097  00000+0  00000+0 0  9999",
        "2 14129  26.0305 188.1839 5961922 168.5451 215.7428  2.05871052299499"
    )
    private val qo100 = Tle(
        "ES'HAIL 2", 43700,
        "1 43700U 18090A   26364.24992229  .00000150  00000+0  00000+0 0  9996",
        "2 43700   0.0184  33.8832 0001116 250.2907 290.2615  1.00273539 29646"
    )

    private fun model(tle: Tle): Sgp4Model {
        val el = TleParser.parseElements(tle)
        assertNotNull("Elementos inválidos para ${tle.name}", el)
        return Sgp4Model(el!!)
    }

    private fun assertVec(expected: DoubleArray, actual: Sgp4Model.Vec3, tol: Double, label: String) {
        assertEquals("$label x", expected[0], actual.x, tol)
        assertEquals("$label y", expected[1], actual.y, tol)
        assertEquals("$label z", expected[2], actual.z, tol)
    }

    @Test
    fun tleParser_acceptsRealTles() {
        val parsed = TleParser.parse("\nISS (ZARYA)\n${iss.line1}\n${iss.line2}\n")
        assertEquals(1, parsed.size)
        assertEquals(25544, parsed[0].noradId)
        assertEquals("ISS (ZARYA)", parsed[0].name)
        assertNotNull(parsed[0].epochMillis())
    }

    @Test
    fun tleParser_rejectsBadChecksumAndBadFormat() {
        val badChecksum = iss.line1.dropLast(1) + (if (iss.line1.last() == '9') '0' else '9')
        assertNull(TleParser.parseLines(badChecksum, iss.line2, "ISS"))
        assertNull(TleParser.parseLines("linha inválida", iss.line2))
        assertNull(TleParser.parseLines(iss.line1, iss.line2.dropLast(5) + "1234 " + "0"))
        assertTrue(TleParser.isValidLine1(iss.line1))
        assertTrue(TleParser.isValidLine2(iss.line2))
    }

    @Test
    fun tleParser_epochIsCorrect() {
        val el = TleParser.parseElements(iss)!!
        assertEquals(2026, el.epochYear)
        // 2026-12-30 05:10:32 UTC aproximadamente
        val expected = java.time.LocalDate.of(2026, 1, 1).atStartOfDay(java.time.ZoneOffset.UTC).toInstant().toEpochMilli() +
            ((364.21564957 - 1.0) * 86_400_000.0).toLong()
        assertEquals(expected.toDouble(), el.epochMillis.toDouble(), 2000.0)
    }

    @Test
    fun nearEarth_issMatchesReference() {
        val m = model(iss)
        assertFalse(m.isDeepSpace)
        assertVec(doubleArrayOf(4387.372082, 5195.005377, -0.002305), m.propagate(0.0)!!, 1e-3, "ISS t=0")
        assertVec(doubleArrayOf(-94.733651, -5304.358368, -4247.399029), m.propagate(60.0)!!, 1e-3, "ISS t=60")
        assertVec(doubleArrayOf(5437.702580, 1732.855232, -3699.767031), m.propagate(360.0)!!, 1e-3, "ISS t=360")
        assertVec(doubleArrayOf(-4586.975762, -4993.573545, -383.793422), m.propagate(1440.0)!!, 1e-3, "ISS t=1440")
        assertEquals(0, m.errorCode)
    }

    @Test
    fun nearEarth_issVelocityMatchesReference() {
        val m = model(iss)
        m.propagate(60.0)
        assertVec(doubleArrayOf(6.139829, 2.788069, -3.627735), m.lastVelocity, 1e-4, "ISS v t=60")
    }

    @Test
    fun nearEarth_ao7MatchesReference() {
        val m = model(ao7)
        assertVec(doubleArrayOf(7339.787608, 2254.409919, 1537.999634), m.propagate(0.0)!!, 1e-3, "AO-7 t=0")
        assertVec(doubleArrayOf(-7118.761963, -1936.784784, -2625.460335), m.propagate(60.0)!!, 1e-3, "AO-7 t=60")
        assertVec(doubleArrayOf(4205.561905, 24.368395, 6588.203718), m.propagate(360.0)!!, 1e-3, "AO-7 t=360")
        assertVec(doubleArrayOf(-6954.720716, -1910.989288, -3052.797078), m.propagate(1440.0)!!, 1e-3, "AO-7 t=1440")
    }

    @Test
    fun deepSpace_halfDayResonance_ao10MatchesReference() {
        val m = model(ao10)
        assertTrue(m.isDeepSpace)
        assertVec(doubleArrayOf(-40031.551062, -5770.377025, 0.010569), m.propagate(0.0)!!, 1e-3, "AO-10 t=0")
        assertVec(doubleArrayOf(-35419.994111, -11636.877039, 3150.925193), m.propagate(60.0)!!, 1e-3, "AO-10 t=60")
        assertVec(doubleArrayOf(-6816.890141, 18446.212912, -9365.978732), m.propagate(360.0)!!, 1e-3, "AO-10 t=360")
        assertVec(doubleArrayOf(-37216.446735, -9923.559135, 2250.034644), m.propagate(1440.0)!!, 1e-3, "AO-10 t=1440")
    }

    @Test
    fun deepSpace_synchronousResonance_qo100MatchesReference() {
        val m = model(qo100)
        assertTrue(m.isDeepSpace)
        assertVec(doubleArrayOf(-34774.631048, -23840.446762, -3.494242), m.propagate(0.0)!!, 1e-3, "QO-100 t=0")
        assertVec(doubleArrayOf(-27394.656984, -32048.119860, -10.242696), m.propagate(60.0)!!, 1e-3, "QO-100 t=60")
        assertVec(doubleArrayOf(23999.123696, -34661.885182, -26.522199), m.propagate(360.0)!!, 1e-3, "QO-100 t=360")
        assertVec(doubleArrayOf(-34356.273785, -24439.125837, -4.557734), m.propagate(1440.0)!!, 1e-3, "QO-100 t=1440")
    }

    @Test
    fun lookAngles_issMatchesReference() {
        val m = model(iss)
        val observer = GeoPoint(-23.5505, -46.6333, 760.0)
        // 2026-12-30 18:00:00 UTC
        val time = java.time.OffsetDateTime.of(2026, 12, 30, 18, 0, 0, 0, java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        val pos = m.propagateAtMillis(time)!!
        assertVec(doubleArrayOf(-4103.437422, 1593.608516, 5166.033416), pos, 1e-2, "ISS r 18:00")
        val look = LookAnglesCalculator.compute(pos, observer, time, m.lastVelocity)!!
        assertEquals(337.9216, look.azimuthDeg, 0.01)
        assertEquals(-75.1239, look.elevationDeg, 0.01)
        assertEquals(12741.431, look.rangeKm, 0.05)
    }

    @Test
    fun passPredictor_findsPassesWithConsistentGeometry() {
        val m = model(iss)
        val observer = GeoPoint(-23.5505, -46.6333, 760.0)
        val start = java.time.OffsetDateTime.of(2026, 12, 30, 0, 0, 0, 0, java.time.ZoneOffset.UTC).toInstant().toEpochMilli()
        val passes = PassPredictor.predict(m, observer, start, windowHours = 24, minElevationDeg = 5.0, stepSeconds = 20)
        assertTrue("Esperada pelo menos uma passagem do ISS em 24h", passes.isNotEmpty())
        for (p in passes) {
            assertTrue(p.aosTimeMillis < p.maxElevationTimeMillis)
            assertTrue(p.maxElevationTimeMillis < p.losTimeMillis)
            assertTrue(p.maxElevationDeg >= 5.0)
            assertTrue(p.durationSeconds > 0)
            val aosPos = m.propagateAtMillis(p.aosTimeMillis)!!
            val aosLook = LookAnglesCalculator.compute(aosPos, observer, p.aosTimeMillis)!!
            assertEquals(5.0, aosLook.elevationDeg, 0.1)
            val losPos = m.propagateAtMillis(p.losTimeMillis)!!
            val losLook = LookAnglesCalculator.compute(losPos, observer, p.losTimeMillis)!!
            assertEquals(5.0, losLook.elevationDeg, 0.1)
            assertTrue(p.movementDescription.contains("sentido"))
        }
    }

    @Test
    fun propagate_returnsNullOnInvalidTimeOrDecayedState() {
        // Tempo extremamente distante no futuro: o satélite decai / gera erro, não deve travar.
        val m = model(iss)
        val result = m.propagate(10_000_000.0)
        // Pode retornar null (erro) ou posição; o importante é não lançar exceção e manter errorCode coerente.
        if (result == null) assertTrue(m.errorCode != 0)
    }
}
