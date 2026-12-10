package ir.tehranweather.test

import ir.tehranweather.test.ui.Screen
import ir.tehranweather.test.ui.StartDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StartDestinationTest {
    @Test fun noSavedStationOpensPicker() {
        assertEquals(Screen.PICK, StartDestination.of(null))
        assertEquals(Screen.PICK, StartDestination.of(""))
        assertEquals(Screen.PICK, StartDestination.of("   "))
    }

    @Test fun savedStationOpensHome() {
        assertEquals(Screen.HOME, StartDestination.of("40754"))
        assertEquals(Screen.HOME, StartDestination.of("40704"))
    }

    @Test fun legacyInstallIsNotForcedThroughPicker() {
        assertEquals(Screen.HOME, StartDestination.of(null, hasLegacyData = true))
        assertEquals("40754", StartDestination.migratedStationId(null, true, "40754"))
        assertEquals("40704", StartDestination.migratedStationId("40704", true, "40754"))
        assertEquals("40704", StartDestination.migratedStationId("40704", false, "40754"))
        assertNull(StartDestination.migratedStationId(null, false, "40754"))
    }

    @Test fun noWeatherFetchBeforeChoice() {
        assertFalse(StartDestination.shouldLoadWeather(Screen.PICK))
        assertTrue(StartDestination.shouldLoadWeather(Screen.HOME))
    }

    @Test fun backOnPickerLeavesAppElsewhereReturnsHome() {
        assertFalse(StartDestination.backReturnsHome(Screen.PICK))
        assertFalse(StartDestination.backReturnsHome(Screen.HOME))
        assertTrue(StartDestination.backReturnsHome(Screen.STATIONS))
        assertTrue(StartDestination.backReturnsHome(Screen.ABOUT))
    }

    @Test fun pickerTitleIsPersian() {
        assertEquals("ایستگاه خود را انتخاب کنید", ir.tehranweather.test.ui.UiText.PICK_STATION)
    }
}
