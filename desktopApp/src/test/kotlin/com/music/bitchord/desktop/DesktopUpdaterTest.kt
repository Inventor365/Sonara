package com.music.bitchord.desktop

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** The Windows updater's pure parts: where the checksum is, what it says, and what gets run. */
class DesktopUpdaterTest {

    private val msiUrl = "https://github.com/Inventor365/Sonara/releases/download/v2.2.2/Sonara-2.2.2-windows-x64.msi"

    @Test
    fun `the checksums sit beside the installer in the same release`() {
        assertEquals(
            "https://github.com/Inventor365/Sonara/releases/download/v2.2.2/SHA256SUMS.txt",
            DesktopUpdater.sumsUrlFor(msiUrl),
        )
        assertEquals(
            "https://github.com/Inventor365/Sonara/releases/download/v2.2.2/SHA256SUMS.txt",
            DesktopUpdater.sumsUrlFor("$msiUrl?raw=1"),
        )
    }

    @Test
    fun `the hash is read off the installer's own line only`() {
        val sums = """
            dafbb4eaf8a85bb60a9cb33386d798ee7542ee3ff91975f6e86cb245ef82bb43  Sonara-2.2.2-windows-x64-portable.zip
            7c9df8eb0ecd7abe0d0333dcb43e3d8cfdc5502b677f7ecf2f700c2887cc79d1  Sonara-2.2.2-windows-x64-setup.exe
            5567B2D6758EF0EF449374B9F4324A7CE8FE0793729736F187343E2BB50A8FB9 *Sonara-2.2.2-windows-x64.msi
        """.trimIndent()
        assertEquals(
            "5567b2d6758ef0ef449374b9f4324a7ce8fe0793729736f187343e2bb50a8fb9",
            DesktopUpdater.parseSha256Sums(sums, "Sonara-2.2.2-windows-x64.msi"),
        )
        assertNull(DesktopUpdater.parseSha256Sums(sums, "Sonara-2.2.3-windows-x64.msi"))
        assertNull(DesktopUpdater.parseSha256Sums("nothex  Sonara-2.2.2-windows-x64.msi", "Sonara-2.2.2-windows-x64.msi"))
    }

    @Test
    fun `only a plain msi name is accepted as the file to write and run`() {
        assertEquals("Sonara-2.2.2-windows-x64.msi", DesktopUpdater.installerFileName(msiUrl))
        assertNull(DesktopUpdater.installerFileName("https://example.com/Sonara-setup.exe"))
        assertNull(DesktopUpdater.installerFileName("https://example.com/a%26b.msi"))
        assertNull(DesktopUpdater.installerFileName("https://example.com/a&calc.msi"))
    }

    @Test
    fun `the per-user msi install is told apart from a portable copy`() {
        val local = "C:\\Users\\yuki\\AppData\\Local"
        assertTrue(DesktopUpdater.isMsiInstall("C:\\Users\\yuki\\AppData\\Local\\Sonara\\Sonara.exe", local))
        assertTrue(DesktopUpdater.isMsiInstall("C:/Users/yuki/AppData/Local/Sonara/Sonara.exe", "$local\\"))
        assertFalse(DesktopUpdater.isMsiInstall("D:\\Apps\\Sonara\\Sonara.exe", local))
        assertFalse(DesktopUpdater.isMsiInstall(null, local))
        assertFalse(DesktopUpdater.isMsiInstall("C:\\Users\\yuki\\AppData\\Local\\Sonara\\Sonara.exe", null))
    }

    @Test
    fun `the install runs msiexec quietly, waits for it, then reopens sonara`() {
        val command = DesktopUpdater.installCommand(
            msi = File("C:\\Users\\yuki\\AppData\\Local\\Sonara Updates\\Sonara-2.2.2-windows-x64.msi"),
            log = File("C:\\Users\\yuki\\AppData\\Local\\Sonara Updates\\install-2.2.2.log"),
            silent = true,
            relaunch = listOf(File("C:\\A\\Sonara.exe"), File("C:\\B\\Sonara.exe")),
        )
        assertEquals(listOf("cmd.exe", "/d", "/s", "/c"), command.take(4))
        val line = command[4]
        assertTrue(line.startsWith("\"start \"\" /wait msiexec.exe /i \"C:\\Users\\yuki\\AppData\\Local\\Sonara Updates\\Sonara-2.2.2-windows-x64.msi\" /qn /norestart"), line)
        assertTrue("MSIRMSHUTDOWN=1" in line)
        assertTrue(line.endsWith("& if exist \"C:\\A\\Sonara.exe\" (start \"\" \"C:\\A\\Sonara.exe\") else (start \"\" \"C:\\B\\Sonara.exe\")\""), line)
        assertFalse("powershell" in line.lowercase())
    }

    @Test
    fun `quitting installs without reopening, and a stubborn version gets the installer's own progress window`() {
        val line = DesktopUpdater.installCommand(File("x.msi"), File("x.log"), silent = false, relaunch = emptyList())[4]
        assertTrue(" /qb " in line)
        assertFalse("&" in line)
    }

    @Test
    fun `progress reads in megabytes`() {
        assertEquals("12.0 MB / 340 MB · 3.0 MB/s", DesktopUpdater.progressLabel(12L shl 20, 340L shl 20, 3L shl 20))
        assertEquals("5.0 MB", DesktopUpdater.progressLabel(5L shl 20, -1, 0))
    }

    @Test
    fun `the checker finds the msi in an ota manifest and in a github release`() {
        val ota = Json.parseToJsonElement(
            """{"version":"2.2.2","downloads":{"windows":{"exe":"https://x/Sonara-2.2.2-windows-x64-setup.exe","msi":"$msiUrl"}}}""",
        ).jsonObject
        assertEquals(msiUrl, DesktopUpdateChecker.parseOtaPayload(ota)?.windowsMsiUrl)
        val release = Json.parseToJsonElement(
            """{"tag_name":"v2.2.2","assets":[
                {"name":"Sonara-2.2.2-windows-x64-setup.exe","state":"uploaded","browser_download_url":"https://x/setup.exe"},
                {"name":"Sonara-2.2.2-windows-x64.msi","state":"uploaded","browser_download_url":"$msiUrl"}]}""",
        ).jsonObject
        assertEquals(msiUrl, DesktopUpdateChecker.parseOtaPayload(release)?.windowsMsiUrl)
        val none = Json.parseToJsonElement("""{"version":"2.2.2"}""").jsonObject
        assertNull(DesktopUpdateChecker.parseOtaPayload(none)?.windowsMsiUrl)
    }

    @Test
    fun `encore shows once after an update and never on a fresh install`() {
        assertTrue(DesktopEncore.shouldShow(last = "2.2.1", current = "2.2.2", existingUser = true))
        assertFalse(DesktopEncore.shouldShow(last = "2.2.2", current = "2.2.2", existingUser = true))
        assertFalse(DesktopEncore.shouldShow(last = "", current = "2.2.2", existingUser = false))
        // Updated from a version that kept no record, but with settings saved: an update.
        assertTrue(DesktopEncore.shouldShow(last = "", current = "2.2.2", existingUser = true))
        assertTrue(DesktopEncore.shouldShow(last = "2.2.2-beta1", current = "2.2.2", existingUser = true))
    }

    @Test
    fun `every release in whats new has a note and something in it`() {
        com.music.bitchord.data.whatsnew.WhatsNew.releases.forEach { release ->
            assertTrue(release.note.isNotBlank())
            assertTrue(release.sections.all { it.items.isNotEmpty() })
        }
        assertEquals("2.3.0.1", com.music.bitchord.data.whatsnew.WhatsNew.forVersion("9.9.9").version)
        // Yuki writes the hotfixes' notes, Pranav the others.
        assertEquals("Yuki", com.music.bitchord.data.whatsnew.WhatsNew.forVersion("2.3.0.1").author)
        assertEquals("Pranav", com.music.bitchord.data.whatsnew.WhatsNew.forVersion("2.3.0").author)
        assertEquals("Yuki", com.music.bitchord.data.whatsnew.WhatsNew.forVersion("2.2.2.1").author)
        assertEquals("Pranav", com.music.bitchord.data.whatsnew.WhatsNew.forVersion("2.2.2").author)
    }
}
