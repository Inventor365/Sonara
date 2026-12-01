package com.music.bitchord.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Picking the second of two accounts on the phone must sign in as that one, not the browser's first. */
class ListAccountsTest {

    private val twoAccounts = """
        ["gaia.l.a.r",[
          ["gaia.l.a",1,"First","first@gmail.com","https://p/1",1,1,0,null,1,"111",null,null,null,null,1],
          ["gaia.l.a",1,"Second","Second.Person@gmail.com","https://p/2",1,1,1,null,1,"222",null,null,null,null,1]
        ]]
    """.trimIndent()

    @Test
    fun sessionsAreIndexedByAuthUser() {
        val sessions = DeviceGoogleAccounts.parseListAccounts(twoAccounts)!!
        assertEquals(mapOf(0 to "first@gmail.com", 1 to "Second.Person@gmail.com"), sessions)
        assertEquals(1, DeviceGoogleAccounts.sessionIndexOf(sessions, "second.person@gmail.com"))
        assertNull(DeviceGoogleAccounts.sessionIndexOf(sessions, "third@gmail.com"))
    }

    @Test
    fun unreadableAnswersAreNull() {
        assertNull(DeviceGoogleAccounts.parseListAccounts("<html>"))
        assertEquals(emptyMap<Int, String>(), DeviceGoogleAccounts.parseListAccounts("""["gaia.l.a.r",[]]"""))
    }

    @Test
    fun addingAnAccountUsesAddSessionForThatAddress() {
        val url = DeviceGoogleAccounts.addSessionUrl("second@gmail.com")
        assertTrue(url.startsWith("https://accounts.google.com/AddSession?"))
        assertEquals("second@gmail.com", DeviceGoogleAccounts.hintedEmail(url))
    }
}
