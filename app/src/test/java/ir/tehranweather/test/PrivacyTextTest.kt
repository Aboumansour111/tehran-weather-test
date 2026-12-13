package ir.tehranweather.test

import ir.tehranweather.test.ui.PrivacyText
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class PrivacyTextTest {
    private fun online(): String {
        val f = listOf(File("../docs/privacy.html"), File("docs/privacy.html")).first { it.exists() }
        return f.readText()
    }

    @Test fun mentionsTapsellAndDeviceAndNetworkData() {
        val all = PrivacyText.SECTIONS.joinToString(" ") { it.second }
        assertTrue(all.contains("تپسل"))
        assertTrue(all.contains("اطلاعات فنی دستگاه"))
        assertTrue(all.contains("شبکه"))
        assertTrue(all.contains("AD_ID"))
    }

    @Test fun onlineCopyMatchesInAppText() {
        val html = online()
        assertTrue(html.contains(PrivacyText.UPDATED.substringAfter(": ")))
        PrivacyText.SECTIONS.forEach { (h, t) ->
            assertTrue("heading $h", html.contains(h))
            val firstSentence = t.substringBefore(".")
            assertTrue("text of $h", html.contains(firstSentence))
        }
    }

    @Test fun noChangesAndContactSection() {
        assertTrue(PrivacyText.SECTIONS.none { it.first == "تغییرات و تماس" })
        assertTrue(!online().contains("تغییرات و تماس"))
    }

    @Test fun appAndStoreTextNeverShowGithub() {
        val sources = File("src/main/java").walkTopDown().filter { it.isFile && it.extension == "kt" }
        sources.forEach { assertTrue(it.name, !it.readText().lowercase().contains("github")) }
        val desc = listOf(File("../fastlane"), File("fastlane")).first { it.exists() }.walkTopDown().filter { it.extension == "txt" }
        desc.forEach { assertTrue(it.name, !it.readText().lowercase().contains("github")) }
    }
}
