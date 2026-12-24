package com.music.bitchord.data.settings

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Resetting the settings must never reach the downloads, histories and accounts beside them. */
class SettingsResetTest {

    private val source = listOf("src/main/java", "app/src/main/java").map(::File).first(File::isDirectory)

    private fun keysOf(path: String): Set<String> =
        Regex("""const val KEY_\w+ = "([^"]+)"""").findAll(File(source, "com/music/bitchord/$path").readText())
            .map { it.groupValues[1] }.toSet()

    @Test
    fun `every setting is either cleared or kept on purpose`() {
        val both = AppSettings.KEPT_ON_RESET intersect AppSettings.CLEARED_ON_RESET
        assertEquals(emptySet<String>(), both)
        assertEquals(
            keysOf("data/settings/AppSettings.kt"),
            AppSettings.KEPT_ON_RESET + AppSettings.CLEARED_ON_RESET,
        )
    }

    @Test
    fun `what other classes keep in the same file is never cleared`() {
        val others = keysOf("download/Downloads.kt") + keysOf("data/settings/SearchHistory.kt") +
            keysOf("data/LocalHistoryRepository.kt")
        assertTrue(others.isNotEmpty())
        assertEquals(emptySet<String>(), others intersect AppSettings.CLEARED_ON_RESET)
    }
}
