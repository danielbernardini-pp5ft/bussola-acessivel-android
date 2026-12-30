package br.org.bussolaacessivel

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.MediumTest
import br.org.bussolaacessivel.storage.AntennaEntity
import br.org.bussolaacessivel.storage.RepeaterEntity
import br.org.bussolaacessivel.storage.SatelliteEntity
import br.org.bussolaacessivel.storage.StationEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Persistência local (Room) dos cadastros e das configurações. */
@RunWith(AndroidJUnit4::class)
@MediumTest
class RoomCrudTest {

    private lateinit var app: BussolaApp

    @Before
    fun setUp() {
        val context: Context = ApplicationProvider.getApplicationContext()
        app = context as BussolaApp
        runBlocking {
            app.container.database.clearAllTables()
            app.container.settingsRepository.clearAllForTests()
        }
    }

    @Test
    fun stationCrud() = runBlocking {
        val repo = app.container.stationRepository
        val id = repo.save(StationEntity(callsign = "PP5FT", name = "Base", locator = "GG52rj"))
        val inserted = repo.getById(id)
        assertNotNull(inserted)
        assertEquals("GG52rj", inserted!!.locator)
        assertEquals(1, repo.stations.first().size)

        repo.save(inserted.copy(name = "Base editada"))
        assertEquals("Base editada", repo.getById(id)!!.name)

        repo.delete(repo.getById(id)!!)
        assertNull(repo.getById(id))
        assertTrue(repo.stations.first().isEmpty())
    }

    @Test
    fun antennaAndRepeaterCrud() = runBlocking {
        val antennas = app.container.antennaRepository
        val antennaId = antennas.save(AntennaEntity(name = "Yagi", type = "Yagi", frontOffsetDeg = 180.0))
        assertEquals(180.0, antennas.getById(antennaId)!!.frontOffsetDeg, 0.0)
        antennas.delete(antennas.getById(antennaId)!!)
        assertTrue(antennas.antennas.first().isEmpty())

        val repeaters = app.container.repeaterRepository
        val repeaterId = repeaters.save(
            RepeaterEntity(callsign = "PP5ABC", inputFrequencyMhz = 146.5, outputFrequencyMhz = 146.9, offsetMhz = 0.4)
        )
        val repeater = repeaters.getById(repeaterId)!!
        assertEquals(0.4, repeater.offsetMhz!!, 1e-9)
        repeaters.delete(repeater)
        assertTrue(repeaters.repeaters.first().isEmpty())
    }

    @Test
    fun satelliteUpsertAndDelete() = runBlocking {
        val repo = app.container.satelliteRepository
        val entity = SatelliteEntity(
            noradId = 25544,
            name = "ISS",
            line1 = SatelliteTest.ISS_LINE1,
            line2 = SatelliteTest.ISS_LINE2,
            epochMillis = 1_000L,
            fetchedAtMillis = 2_000L,
            source = "Teste"
        )
        app.container.database.satelliteDao().upsertAll(listOf(entity))
        assertEquals(1, repo.satellites.first().size)
        app.container.database.satelliteDao().upsertAll(listOf(entity.copy(name = "ISS (ZARYA)")))
        assertEquals("ISS (ZARYA)", repo.get(25544)!!.name)
        repo.delete(25544)
        assertNull(repo.get(25544))
    }

    @Test
    fun settingsRoundTrip() = runBlocking {
        val repo = app.container.settingsRepository
        repo.setObserverLocation(-23.55, -46.63, 760.0)
        repo.setPointingTolerance(10.0)
        repo.setHighContrast(true)
        repo.setActiveStation(42L)
        repo.setOpenPropagationBaseUrl("https://exemplo.org/openpropagation")
        val s = repo.current()
        assertEquals(-23.55, s.observerLatitude!!, 1e-9)
        assertEquals(-46.63, s.observerLongitude!!, 1e-9)
        assertEquals(760.0, s.observerAltitudeM, 1e-9)
        assertEquals(10.0, s.pointingToleranceDeg, 1e-9)
        assertTrue(s.highContrast)
        assertEquals(42L, s.activeStationId)
        assertEquals("https://exemplo.org/openpropagation", s.openPropagationBaseUrl)
        repo.clearObserverLocation()
        assertNull(repo.current().observerLatitude)
    }
}
