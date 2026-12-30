package br.org.bussolaacessivel.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GeoTest {

    // ------------------------- Geodesia (referência: GeographicLib WGS84) -------------------------

    @Test fun geodesy_spToRioMatchesReference() {
        val sp = GeoPoint(-23.5505, -46.6333)
        val rj = GeoPoint(-22.9068, -43.1729)
        val r = Geodesy.inverse(sp, rj)!!
        assertEquals(361.260861, r.distanceKm, 0.01)
        assertEquals(79.305446, r.initialAzimuthDeg, 0.01)
        assertEquals(77.940285, r.finalAzimuthDeg, 0.01)
        assertEquals(259.305446, r.inverseAzimuthDeg, 0.01)
    }

    @Test fun geodesy_jfkToLhrMatchesReference() {
        val jfk = GeoPoint(40.6413, -73.7781)
        val lhr = GeoPoint(51.4700, -0.4543)
        val r = Geodesy.inverse(jfk, lhr)!!
        assertEquals(5554.908791, r.distanceKm, 0.05)
        assertEquals(51.381648, r.initialAzimuthDeg, 0.01)
        assertEquals(107.982829, r.finalAzimuthDeg, 0.01)
        assertEquals(231.381648, r.inverseAzimuthDeg, 0.01)
    }

    @Test fun geodesy_equatorAndNearbyPoints() {
        val eq = Geodesy.inverse(GeoPoint(0.0, 0.0), GeoPoint(0.0, 1.0))!!
        assertEquals(111.319491, eq.distanceKm, 0.001)
        assertEquals(90.0, eq.initialAzimuthDeg, 0.001)
        assertEquals(270.0, eq.inverseAzimuthDeg, 0.001)

        val near = Geodesy.inverse(GeoPoint(-23.56, -46.65), GeoPoint(-23.55, -46.63))!!
        assertEquals(2.322982, near.distanceKm, 0.001)
        assertEquals(61.529615, near.initialAzimuthDeg, 0.01)
        assertEquals(241.529615, near.inverseAzimuthDeg, 0.01)
    }

    @Test fun geodesy_exampleFromSpec_targetAt135() {
        // Origem (0,0), destino a 135° (sudeste) a ~111 km: 1° para sudeste em latitude negativa.
        val origin = GeoPoint(0.0, 0.0)
        val target = GeoPoint(-0.5, 0.5)
        val r = Geodesy.inverse(origin, target)!!
        assertEquals(135.0, r.initialAzimuthDeg, 1.0)
        assertEquals("Sudeste", br.org.bussolaacessivel.compass.DirectionClassifier.classify(r.initialAzimuthDeg, br.org.bussolaacessivel.compass.DirectionSystem.EIGHT).name)
        assertEquals(315.0, r.inverseAzimuthDeg, 1.0)
        assertEquals((r.initialAzimuthDeg + 180.0) % 360.0, r.inverseAzimuthDeg, 1e-9)
    }

    @Test fun geodesy_samePointAndInvalidInputs() {
        val same = Geodesy.inverse(GeoPoint(10.0, 20.0), GeoPoint(10.0, 20.0))!!
        assertEquals(0.0, same.distanceKm, 1e-9)
        assertNull(Geodesy.inverse(GeoPoint(91.0, 0.0), GeoPoint(0.0, 0.0)))
        assertNull(Geodesy.inverse(GeoPoint(0.0, 0.0), GeoPoint(0.0, 181.0)))
        assertNull(Geodesy.inverse(GeoPoint(Double.NaN, 0.0), GeoPoint(0.0, 0.0)))
    }

    // ------------------------- Maidenhead (referência: pyhamtools) -------------------------

    @Test fun maidenhead_knownConversions() {
        assertEquals("IO91", Maidenhead.fromLatLon(51.5, -0.1, 4))
        assertEquals("IO91wm", Maidenhead.fromLatLon(51.5, -0.1, 6))
        assertEquals("IO91wm80", Maidenhead.fromLatLon(51.5, -0.1, 8))

        assertEquals("GG66", Maidenhead.fromLatLon(-23.5505, -46.6333, 4))
        assertEquals("GG66qk", Maidenhead.fromLatLon(-23.5505, -46.6333, 6))
        assertEquals("GG66qk47", Maidenhead.fromLatLon(-23.5505, -46.6333, 8))

        assertEquals("FN20", Maidenhead.fromLatLon(40.7128, -74.0060, 4))
        assertEquals("FN20xr", Maidenhead.fromLatLon(40.7128, -74.0060, 6))
        assertEquals("FN20xr91", Maidenhead.fromLatLon(40.7128, -74.0060, 8))

        assertEquals("PM95", Maidenhead.fromLatLon(35.6762, 139.6503, 4))
        assertEquals("PM95tq", Maidenhead.fromLatLon(35.6762, 139.6503, 6))
        assertEquals("QF56", Maidenhead.fromLatLon(-33.8688, 151.2093, 4))
        assertEquals("QF56od", Maidenhead.fromLatLon(-33.8688, 151.2093, 6))
        assertEquals("JJ00aa", Maidenhead.fromLatLon(0.0, 0.0, 6))
        assertEquals("JJ00aa00", Maidenhead.fromLatLon(0.0, 0.0, 8))
        assertEquals("RR99wv", Maidenhead.fromLatLon(89.9, 179.9, 6))
        assertEquals("RR99wv86", Maidenhead.fromLatLon(89.9, 179.9, 8))
    }

    @Test fun maidenhead_toPositionReturnsCellCenter() {
        val io91wm = Maidenhead.toPosition("IO91wm")!!
        assertEquals(51.5208333, io91wm.latitude, 1e-5)
        assertEquals(-0.125, io91wm.longitude, 1e-5)
        assertEquals(6, io91wm.precision)

        val io91wm45 = Maidenhead.toPosition("IO91wm45")!!
        assertEquals(51.5229167, io91wm45.latitude, 1e-5)
        assertEquals(-0.1291667, io91wm45.longitude, 1e-5)
        assertEquals(8, io91wm45.precision)

        val gg66 = Maidenhead.toPosition("GG66")!!
        assertEquals(-23.5, gg66.latitude, 1e-9)
        assertEquals(-47.0, gg66.longitude, 1e-9)

        val fn30 = Maidenhead.toPosition("FN30")!!
        assertEquals(40.5, fn30.latitude, 1e-9)
        assertEquals(-73.0, fn30.longitude, 1e-9)

        val fn30as = Maidenhead.toPosition("FN30as")!!
        assertEquals(40.7708333, fn30as.latitude, 1e-5)
        assertEquals(-73.9583333, fn30as.longitude, 1e-5)
    }

    @Test fun maidenhead_roundTripAtCellCenter() {
        for (loc in listOf("GG66qk", "IO91wm", "FN20xr", "PM95tq", "QF56od", "JJ00aa")) {
            val pos = Maidenhead.toPosition(loc)!!
            assertEquals(loc, Maidenhead.fromLatLon(pos.latitude, pos.longitude, 6))
        }
        for (loc in listOf("GG66qk47", "IO91wm80", "FN20xr91")) {
            val pos = Maidenhead.toPosition(loc)!!
            assertEquals(loc, Maidenhead.fromLatLon(pos.latitude, pos.longitude, 8))
        }
    }

    @Test fun maidenhead_acceptsCaseAndWhitespace() {
        assertEquals("GG66qk", Maidenhead.normalize("  gg66QK "))
        assertEquals("GG66qk47", Maidenhead.normalize("gG66Qk47"))
        assertTrue(Maidenhead.isValid("io91"))
        assertFalse(Maidenhead.isValid("GG6"))
    }

    @Test fun maidenhead_rejectsInvalidLocators() {
        assertNull(Maidenhead.normalize(""))
        assertNull(Maidenhead.normalize("GG6"))
        assertNull(Maidenhead.normalize("GG66q"))
        assertNull(Maidenhead.normalize("SG66"))       // S fora do campo A-R
        assertNull(Maidenhead.normalize("GG6A"))       // letra no quadrado
        assertNull(Maidenhead.normalize("GG66q1"))     // dígito no subsquadrado em 6 chars? (q1 é aceito como 6 chars? não: 1 não é letra)
        assertNull(Maidenhead.normalize("GG66qqqq"))   // 4º par deve ser dígitos
        assertNull(Maidenhead.normalize("GG66qk4"))
        assertNull(Maidenhead.normalize("GG66ZZ"))
        assertNull(Maidenhead.normalize("G666qk"))
        assertNull(Maidenhead.fromLatLon(95.0, 0.0))
        assertNull(Maidenhead.fromLatLon(0.0, 200.0))
        assertNull(Maidenhead.fromLatLon(0.0, 0.0, 5))
        assertNull(Maidenhead.toPosition("XX99"))
    }

    @Test fun maidenhead_boundaries() {
        // (0,0) está no canto sudeste do campo JJ: JJ00aa
        assertEquals("JJ00", Maidenhead.fromLatLon(0.0, 0.0, 4))
        // 1° a oeste de Greenwich: IO91? longitude -1 => I? (lon+180)=179 => I(8) ... verificar campo:
        assertEquals("IO91", Maidenhead.fromLatLon(51.5, -1.0, 4))
        assertEquals("JO01", Maidenhead.fromLatLon(51.5, 0.0, 4))
        // Ponto no hemisfério sul, oeste de Greenwich
        assertEquals("GG66", Maidenhead.fromLatLon(-23.5, -47.0, 4))
    }

    // ------------------------- Declinação / referencial -------------------------

    private class FakeDeclination(private val value: Double?) : DeclinationSource {
        override fun declinationDegrees(latitude: Double, longitude: Double, altitudeM: Double, epochMillis: Long): Double? = value
    }

    @Test fun reference_magneticModeNeedsNoLocation() {
        val res = NorthReference.resolve(AzimuthReference.MAGNETIC, null, 0L, FakeDeclination(20.0))
        assertEquals(AzimuthReference.MAGNETIC, res.applied)
        assertEquals("Norte magnético", res.label)
        assertNull(res.note)
        assertEquals(350.0, NorthReference.apply(350.0, res), 1e-9)
    }

    @Test fun reference_trueModeConvertsWithDeclination() {
        val res = NorthReference.resolve(
            AzimuthReference.TRUE, GeoPoint(-23.55, -46.63), 1_000_000L, FakeDeclination(21.5)
        )
        assertEquals(AzimuthReference.TRUE, res.applied)
        assertEquals("Norte geográfico", res.label)
        assertEquals(21.5, res.declinationEastDeg!!, 1e-9)
        assertTrue(res.note!!.contains("21,5° leste"))
        // azimute magnético 350 + 21,5 = 11,5 verdadeiro
        assertEquals(11.5, NorthReference.apply(350.0, res), 1e-9)
        // Conversões inversas
        assertEquals(11.5, NorthReference.toTrue(350.0, 21.5), 1e-9)
        assertEquals(350.0, NorthReference.toMagnetic(11.5, 21.5), 1e-9)
        assertEquals(348.5, NorthReference.toTrue(350.0, -1.5), 1e-9)
    }

    @Test fun reference_trueModeWithoutLocationFallsBackToMagnetic() {
        val noLocation = NorthReference.resolve(AzimuthReference.TRUE, null, 0L, FakeDeclination(20.0))
        assertEquals(AzimuthReference.MAGNETIC, noLocation.applied)
        assertEquals("Norte magnético", noLocation.label)
        assertTrue(noLocation.note!!.contains("Localização não definida"))

        val noDeclination = NorthReference.resolve(
            AzimuthReference.TRUE, GeoPoint(-23.55, -46.63), 0L, FakeDeclination(null)
        )
        assertEquals(AzimuthReference.MAGNETIC, noDeclination.applied)
        assertTrue(noDeclination.note!!.contains("Não foi possível calcular"))

        val invalidDeclination = NorthReference.resolve(
            AzimuthReference.TRUE, GeoPoint(-23.55, -46.63), 0L, FakeDeclination(120.0)
        )
        assertEquals(AzimuthReference.MAGNETIC, invalidDeclination.applied)
    }

    @Test fun geoPointParsing_acceptsCommaDecimalAndValidates() {
        val p = GeoPoint.parse(" -23,5505 ", "-46.6333", "760")
        assertNotNull(p)
        assertEquals(-23.5505, p!!.latitude, 1e-9)
        assertEquals(-46.6333, p.longitude, 1e-9)
        assertEquals(760.0, p.altitudeM, 1e-9)
        assertNull(GeoPoint.parse("abc", "10"))
        assertNull(GeoPoint.parse("95", "10"))
        assertNull(GeoPoint.parse("10", "190"))
        assertNull(GeoPoint.parse("10", "10", "99999"))
        assertNotNull(GeoPoint.parse("10", "10", ""))
        assertFalse(GeoPoint(Double.NaN, 0.0).isValid)
    }
}
