package ir.tehranweather.test

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** v0.5.1 «اُرُسی» launcher icon: adaptive (bg/fg/monochrome) + legacy PNG mipmaps; old vector icon removed. */
class LauncherIconTest {
    private val res = File("src/main/res")

    @Test fun manifestUsesMipmaps() {
        val m = File("src/main/AndroidManifest.xml").readText()
        assertTrue(m.contains("android:icon=\"@mipmap/ic_launcher\""))
        assertTrue(m.contains("android:roundIcon=\"@mipmap/ic_launcher_round\""))
    }

    @Test fun adaptiveIconHasAllLayers() {
        listOf("ic_launcher", "ic_launcher_round").forEach { n ->
            val x = File(res, "mipmap-anydpi-v26/$n.xml").readText()
            assertTrue(x.contains("@drawable/ic_launcher_background"))
            assertTrue(x.contains("@drawable/ic_launcher_foreground"))
            assertTrue(x.contains("<monochrome"))
        }
        assertTrue(File(res, "drawable/ic_launcher_background.xml").readText().contains("#FF2FA4A9"))
        val fg = File(res, "drawable/ic_launcher_foreground.xml").readText()
        listOf("#FBF7F0", "#F2A93B", "#2F5DA8", "#2FA4A9").forEach { assertTrue(it, fg.contains(it)) }
    }

    @Test fun legacyPngsPresentAndOldIconRemoved() {
        listOf("mdpi", "hdpi", "xhdpi", "xxhdpi", "xxxhdpi").forEach { d ->
            listOf("ic_launcher.png", "ic_launcher_round.png").forEach { assertTrue("$d/$it", File(res, "mipmap-$d/$it").length() > 500) }
        }
        assertFalse(File(res, "drawable/ic_launcher.xml").exists())
    }
}
