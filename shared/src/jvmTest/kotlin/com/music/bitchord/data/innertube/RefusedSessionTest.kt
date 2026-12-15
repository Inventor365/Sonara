package com.music.bitchord.data.innertube

import io.ktor.client.plugins.ResponseException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * A signed-in user whose session YouTube Music refuses must still be able to browse, search and
 * play. 2.2.1 showed "YouTube Music rejected the request. Try signing in again." on every screen
 * instead.
 */
class RefusedSessionTest {

    private lateinit var server: MockWebServer
    private val seen = CopyOnWriteArrayList<String>()

    /** How the fake YouTube treats a request; set per test. */
    private var answer: (RecordedRequest, String) -> MockResponse = { _, _ -> ok("signed-in") }

    private fun ok(who: String) = MockResponse().setResponseCode(200)
        .setHeader("Content-Type", "application/json")
        .setBody("""{"who":"$who","responseContext":{}}""")

    private fun refused() = MockResponse().setResponseCode(401)
        .setHeader("Content-Type", "application/json")
        .setBody("""{"error":{"code":401,"message":"Request had invalid authentication credentials."}}""")

    @BeforeTest
    fun setUp() {
        server = MockWebServer()
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val body = request.body.readUtf8()
                seen += "${request.path?.substringBefore('?')} cookie=${request.getHeader("Cookie") != null} " +
                    "scoped=${body.contains("onBehalfOfUser")}"
                return answer(request, body)
            }
        }
        server.start()
        val origin = server.url("").toString().trimEnd('/')
        Innertube.musicOriginForTesting = origin
        Innertube.musicBaseUrlForTesting = "$origin/youtubei/v1"
        Innertube.cookie = "SAPISID=test_sapisid; __Secure-3PAPISID=test_sapisid"
        Innertube.adoptSessionScope(
            pageId = null,
            dataSyncId = "10998877665544332211",
            authUser = "0",
            visitorData = "Cgtsimulatedvisitorid0000000000000000000000000001",
            clientVersion = "1.20261116.01.00",
            loggedIn = true,
        )
    }

    @AfterTest
    fun tearDown() {
        Innertube.cookie = null
        Innertube.selectChannel(null, null)
        Innertube.musicOriginForTesting = null
        Innertube.musicBaseUrlForTesting = null
        runCatching { server.shutdown() }
    }

    @Test
    fun `a session id YouTube cannot tie to the cookie is dropped, and the account stays signed in`() = runBlocking {
        answer = { _, body -> if (body.contains("onBehalfOfUser")) refused() else ok("signed-in") }

        val page = Innertube.browse("FEmusic_home")

        assertEquals("signed-in", page["who"]!!.jsonPrimitive.content)
        assertFalse(Innertube.sessionRefused.value, "the account still works; nothing to tell the user")
        assertTrue(seen.any { it.contains("cookie=true scoped=false") }, "asked again without the session id: $seen")
    }

    @Test
    fun `a refused cookie still lets music be found, and asks for a new sign-in`() = runBlocking {
        answer = { request, _ -> if (request.getHeader("Cookie") != null) refused() else ok("guest") }

        val home = Innertube.browse("FEmusic_home")
        val results = Innertube.search("blinding lights", anonymous = false)

        assertEquals("guest", home["who"]!!.jsonPrimitive.content)
        assertEquals("guest", results["who"]!!.jsonPrimitive.content)
        assertTrue(Innertube.sessionRefused.value, "the user is told to sign in again")
    }

    @Test
    fun `the notice goes once the session is accepted again`() = runBlocking {
        answer = { request, _ -> if (request.getHeader("Cookie") != null) refused() else ok("guest") }
        Innertube.browse("FEmusic_home")
        assertTrue(Innertube.sessionRefused.value)

        answer = { _, _ -> ok("signed-in") }
        Innertube.browse("FEmusic_home")

        assertFalse(Innertube.sessionRefused.value)
    }

    @Test
    fun `a change to the account is never quietly made signed out`() {
        answer = { _, _ -> refused() }

        assertFailsWith<ResponseException> {
            runBlocking { Innertube.deletePlaylist("PLtestplaylist") }
        }
    }
}
