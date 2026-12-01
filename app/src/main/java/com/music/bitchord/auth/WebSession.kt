package com.music.bitchord.auth

import android.webkit.CookieManager
import com.music.bitchord.data.DebugLog as Log

/** What the in-app browser is being opened for. */
enum class WebSessionMode {
    /** No usable session yet: sign in to Google. */
    SIGN_IN,

    /**
     * Already signed in, but on the wrong channel. Opens YouTube Music itself
     * so its own Accounts switcher can be used, and takes the session from
     * whatever page the listener ends up on.
     */
    SWITCH_CHANNEL,
}

/**
 * A session lifted out of the in-app browser: the cookie, plus who the page
 * being looked at says it is.
 *
 * The identity fields come from the live page's `ytcfg` rather than from a
 * later server-side fetch of the shell, and that is the entire point. Which
 * channel YouTube Music serves by default is not a question this app gets to
 * answer, but which channel the page in front of the listener is *currently*
 * showing is not a question at all — it is written down in the page. Reading
 * it there is what lets "switch to the channel I want, then save" work.
 *
 * Individual identity fields are nullable because a personal viewer need not
 * have a channel. The capture itself is accepted only from a page whose config
 * says it is signed in, and the API verifies it before it is persisted.
 */
data class CapturedSession(
    val cookie: String,
    /** `DELEGATED_SESSION_ID` — set only while a brand channel is selected. */
    val pageId: String?,
    /** Active identity used as `context.user.onBehalfOfUser`. */
    val dataSyncId: String?,
    /** `SESSION_INDEX` — which Google account in the cookie jar. */
    val authUser: String?,
    val visitorData: String?,
    val clientVersion: String?,
    /** Whether the page reported itself signed in at all. */
    val loggedIn: Boolean,
    /**
     * The Google account the listener picked on the phone, when they did. A session that turns
     * out to belong to another account is refused rather than saved as the wrong one.
     */
    val expectedEmail: String? = null,
)

/**
 * The WebView's own cookie jar, which is not the app's.
 *
 * These are separate stores and the difference is invisible until it bites:
 * signing out of BitChord forgets the cookie the app makes requests with, and
 * leaves the browser's copy untouched. The next sign-in then loads
 * accounts.google.com, is recognised immediately, redirects straight through
 * to music.youtube.com and hands back a cookie for the account that was just
 * signed out of — a sign-in screen that cannot be used to sign in as anyone
 * else, and shows barely a flicker while refusing to.
 */
object BrowserSession {

    /** Abstraction over cookie jar operations, allowing deterministic testing. */
    interface CookieStore {
        fun getCookie(url: String): String?
        fun setCookie(url: String, value: String)
        fun flush()
        fun removeStorage(origins: List<String>) {}
    }

    private val systemCookieStore: CookieStore = object : CookieStore {
        override fun getCookie(url: String): String? =
            runCatching { CookieManager.getInstance() }.getOrNull()?.getCookie(url)

        override fun setCookie(url: String, value: String) {
            runCatching { CookieManager.getInstance() }.getOrNull()?.setCookie(url, value)
        }

        override fun flush() {
            runCatching { CookieManager.getInstance() }.getOrNull()?.flush()
        }

        override fun removeStorage(origins: List<String>) {
            runCatching {
                val storage = android.webkit.WebStorage.getInstance()
                origins.forEach { storage.deleteOrigin(it) }
            }
        }
    }

    @Volatile
    internal var cookieStore: CookieStore = systemCookieStore

    internal fun resetCookieStore() {
        cookieStore = systemCookieStore
    }

    /**
     * Makes the in-app YouTube page use a saved account without asking Google
     * to sign any account out.
     *
     * The encrypted account registry owns independent cookie snapshots. The
     * WebView, however, has one process-wide jar, so opening the channel picker
     * after selecting an older account would otherwise show whichever account
     * happened to sign in most recently. Replace the local jar with that
     * account's snapshot before loading YouTube Music.
     */
    fun installGoogleCookies(cookieHeader: String) {
        clearGoogleCookies()
        val entries = cookieHeader.split(';').mapNotNull { entry ->
            val name = entry.substringBefore('=').trim()
            val value = entry.substringAfter('=', "").trim()
            if (name.isEmpty() || value.isEmpty()) null else "$name=$value; Path=/; Secure"
        }
        YOUTUBE_ORIGINS.forEach { origin ->
            entries.forEach { cookie -> cookieStore.setCookie(origin, cookie) }
        }
        cookieStore.flush()
        Log.d("BitChord", "restored ${entries.size} browser cookies for the selected account")
    }

    /**
     * Forgets the Google login the in-app browser is holding.
     *
     * Google's cookies only, by name, rather than [CookieManager.removeAllCookies]:
     * the same jar holds the Discord and Last.fm logins from their own in-app
     * browsers, and signing out of YouTube Music is not a reason to sign out of
     * those. There is no per-domain removal in the API, so each cookie is
     * overwritten with an expired one of the same name.
     */
    fun clearGoogleCookies() {
        var cleared = 0
        GOOGLE_ORIGINS.forEach { origin ->
            val jar = cookieStore.getCookie(origin) ?: return@forEach
            val host = origin.substringAfter("://")
            jar.split(';').forEach { entry ->
                val name = entry.substringBefore('=').trim()
                if (name.isEmpty()) return@forEach
                // Both the host-only and the domain-wide form: a cookie set on
                // `.google.com` is not removed by expiring it on the host, and
                // which of the two a given cookie used is not recorded here.
                val expired = "$name=; Expires=Thu, 01 Jan 1970 00:00:00 GMT; Max-Age=0"
                // Each form twice, with and without Secure. A `__Secure-` or `__Host-`
                // cookie can only be set — and so only expired — with Secure, and
                // those are the ones that carry Google's login (`__Secure-1PSID`,
                // `__Secure-3PSID`, `__Host-GAPS`). Without it the browser rejects the
                // expiry and the old login survives the "clear": the next sign-in
                // then lands as the account just left instead of the one chosen.
                for (scope in listOf("Path=/", "Path=/; Domain=$host", "Path=/; Domain=.$host", "Path=/accounts", "Path=/ServiceLogin")) {
                    cookieStore.setCookie(origin, "$expired; $scope")
                    cookieStore.setCookie(origin, "$expired; $scope; Secure")
                }
                cleared++
            }
        }
        cookieStore.removeStorage(GOOGLE_ORIGINS)
        cookieStore.flush()
        Log.d("BitChord", "cleared $cleared browser cookies for Google")
    }

    private val GOOGLE_ORIGINS = listOf(
        "https://music.youtube.com",
        "https://www.youtube.com",
        "https://youtube.com",
        "https://accounts.google.com",
        "https://www.google.com",
        "https://google.com",
    )

    private val YOUTUBE_ORIGINS = listOf(
        "https://music.youtube.com",
        "https://www.youtube.com",
        "https://youtube.com",
    )
}

/**
 * Whether a captured session belongs to the account the listener picked on the phone.
 *
 * Only an email address can be compared. YouTube Music's account menu often answers with the
 * channel's @handle instead (see InnertubeParser.parseAccount), and a handle says nothing about
 * which Google account it is: refusing on it refused every sign-in. So anything that isn't an
 * address, or no pick at all, is accepted; only two different addresses are a mismatch.
 */
internal fun isSameChosenAccount(accountEmail: String, chosenEmail: String?): Boolean {
    if (chosenEmail.isNullOrBlank()) return true
    val looksLikeAddress = accountEmail.indexOf('@') > 0 && '.' in accountEmail.substringAfter('@')
    if (!looksLikeAddress) return true
    return accountEmail.trim().equals(chosenEmail.trim(), ignoreCase = true)
}
