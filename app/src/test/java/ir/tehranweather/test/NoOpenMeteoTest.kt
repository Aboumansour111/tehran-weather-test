package ir.tehranweather.test

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 0.8.9: the app shows ads, and Open-Meteo's free tier is for non-commercial use only,
 * so no Open-Meteo host may appear anywhere in the shipped app (code, resources, assets, build files).
 */
class NoOpenMeteoTest {
    private val host = Regex("open-meteo\\.com", RegexOption.IGNORE_CASE)

    @Test fun noOpenMeteoHostInAppSources() {
        val roots = listOf(File("src/main"), File("build.gradle.kts"), File("proguard-rules.pro"))
        val files = roots.filter { it.exists() }.flatMap { r -> r.walkTopDown().filter { it.isFile }.toList() }
        assertTrue("scanned ${files.size}", files.size > 20)
        val hits = files.filter { f ->
            f.extension.lowercase() in setOf("kt", "java", "xml", "json", "txt", "kts", "pro", "properties", "html") &&
                host.containsMatchIn(f.readText())
        }.map { it.path }
        assertEquals(emptyList<String>(), hits)
    }

    @Test fun noOpenMeteoFixturesLeft() {
        val res = File("src/test/resources")
        val hits = res.walkTopDown().filter { it.isFile && host.containsMatchIn(it.readText()) }.map { it.name }.toList()
        assertEquals(emptyList<String>(), hits)
    }
}
