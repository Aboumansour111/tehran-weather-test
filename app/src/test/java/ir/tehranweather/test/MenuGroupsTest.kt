package ir.tehranweather.test

import ir.tehranweather.test.ui.GroupTabs
import ir.tehranweather.test.ui.MenuGroup
import ir.tehranweather.test.ui.Screen
import ir.tehranweather.test.ui.StartDestination
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 0.14.0: «دما و بارش» drawer group with inner tabs. */
class MenuGroupsTest {
    @Test fun groupsAndTabs() {
        assertEquals(MenuGroup.EXTREMES, GroupTabs.groupOf(Screen.COLDEST))
        assertEquals(MenuGroup.EXTREMES, GroupTabs.groupOf(Screen.WARMEST))
        listOf(Screen.RAIN6, Screen.RAIN24, Screen.RAIN_RECORD, Screen.CITY_RAIN).forEach { assertEquals(MenuGroup.RAIN, GroupTabs.groupOf(it)) }
        listOf(Screen.HOME, Screen.MAP, Screen.PHENOMENA, Screen.PROVINCE_TEMPS, Screen.TRIP).forEach { assertNull(GroupTabs.groupOf(it)) }
        assertEquals(listOf(Screen.COLDEST, Screen.WARMEST), GroupTabs.tabsFor(MenuGroup.EXTREMES, true).map { it.first })
        assertEquals(listOf(Screen.RAIN24, Screen.RAIN6, Screen.RAIN_RECORD, Screen.CITY_RAIN), GroupTabs.tabsFor(MenuGroup.RAIN, true).map { it.first })
        // city tab hidden while the list is more than 48 hours old
        assertFalse(Screen.CITY_RAIN in GroupTabs.tabsFor(MenuGroup.RAIN, false).map { it.first })
        assertEquals(Screen.COLDEST, GroupTabs.firstOf(MenuGroup.EXTREMES))
        assertEquals(Screen.RAIN24, GroupTabs.firstOf(MenuGroup.RAIN))
    }

    @Test fun backFromEveryTabReturnsHome() {
        (GroupTabs.tabsFor(MenuGroup.EXTREMES, true) + GroupTabs.tabsFor(MenuGroup.RAIN, true)).forEach {
            assertTrue(it.first.name, StartDestination.backReturnsHome(it.first))
        }
    }

    @Test fun talkBackLabelsAndWording() {
        assertEquals("زبانهٔ ۲۴ ساعته، ۱ از ۴", GroupTabs.tabDescription(GroupTabs.TAB_24H, 0, 4))
        val banned = listOf("http", "api", "json", "irimo", "met.no", "tapsell", "تپسل")
        GroupTabs.all.forEach { s -> banned.forEach { b -> assertFalse("$b in $s", s.lowercase().contains(b)) } }
    }

    @Test fun drawerHasTwoEntriesAndNoProvinceTemperatures() {
        val home = File("src/main/java/ir/tehranweather/test/ui/HomeScreen.kt").readText()
        val drawer = home.substringAfter("DrawerGroup(GroupTabs.GROUP_TEMP_RAIN)").substringBefore("DrawerGroup(RainText.GROUP_SETTINGS)")
        assertEquals(2, Regex("DrawerEntry\\(").findAll(drawer).count())
        assertFalse(home.contains("onOpenBoard(Screen.PROVINCE_TEMPS)"))
        assertFalse(drawer.contains("DrawerGlyph.PROVINCE"))
        assertFalse(drawer.contains("AdSlot("))
        // the screen itself stays
        assertTrue(File("src/main/java/ir/tehranweather/test/ui/BoardScreens.kt").readText().contains("fun ProvinceTempsScreen("))
        // tabs carry no banner
        assertFalse(File("src/main/java/ir/tehranweather/test/ui/GroupTabs.kt").readText().contains("AdSlot("))
    }
}
