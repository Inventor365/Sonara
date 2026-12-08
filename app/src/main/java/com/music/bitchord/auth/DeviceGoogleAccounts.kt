package com.music.bitchord.auth

import android.accounts.AccountManager
import android.content.Context
import android.content.Intent

/**
 * Signing in with a Google account that is already on the device, instead of typing it in again.
 *
 * The listener picks the account in Android's own chooser ([chooserIntent]) — no permission is
 * needed, and only the account they pick becomes visible to the app. Google's sign-in then opens
 * with that account already entered ([prefilledLoginUrl]), where Google can confirm it with a
 * "Check your phone" prompt that this same device receives, or a passkey or the screen lock —
 * whatever the account allows — instead of a password. The confirm-and-capture flow then saves
 * the session; no password or token is ever held by the app.
 *
 * Why not one tap: Android's one-time web sign-in link (`weblogin:`) would skip Google's page
 * entirely, but Google issues it only to its own apps. Asked for it, the server answers
 * WILL_NOT_SIGN_IN after an "UnsupportedTokenLabel" consent screen (measured on a Poco F3, Play
 * services 26.45), so that path was removed rather than shown to fail.
 */
object DeviceGoogleAccounts {
    const val ACCOUNT_TYPE = "com.google"

    /** Google's standard web login for YouTube Music. */
    const val LOGIN_URL =
        "https://accounts.google.com/ServiceLogin" +
            "?ltmpl=music&service=youtube&prompt=select_account" +
            "&continue=https%3A%2F%2Fmusic.youtube.com%2F"

    /**
     * Google's account chooser: every login the in-app browser holds, plus "Use another account".
     * Unlike [LOGIN_URL], whose `prompt=select_account` Google skips when it already holds a login,
     * this page always waits for a choice.
     */
    const val ACCOUNT_CHOOSER_URL =
        "https://accounts.google.com/AccountChooser" +
            "?service=youtube&ltmpl=music" +
            "&continue=https%3A%2F%2Fmusic.youtube.com%2F"

    /** Whether this device signs in to Google at all (Play services present). */
    fun available(context: Context): Boolean =
        runCatching {
            AccountManager.get(context).authenticatorTypes.any { it.type == ACCOUNT_TYPE }
        }.getOrDefault(false)

    /** Android's account chooser, Google accounts only, with "Add account" offered too. */
    fun chooserIntent(): Intent = AccountManager.newChooseAccountIntent(
        null,
        null,
        arrayOf(ACCOUNT_TYPE),
        null,
        null,
        null,
        null,
    )

    /** The account name a chooser result carries, or null when the listener backed out. */
    fun chosenAccount(result: Intent?): String? =
        result?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)
            ?.takeIf { result.getStringExtra(AccountManager.KEY_ACCOUNT_TYPE) == ACCOUNT_TYPE }

    /**
     * The web login with [email] already entered, so the listener goes straight to Google's
     * passwordless step for the account on this phone ("Check your phone", a prompt this same
     * device receives) rather than typing an address. Google's current sign-in honours
     * `login_hint`; the older `Email` is kept for the pages that still read it.
     */
    fun prefilledLoginUrl(email: String): String {
        val e = java.net.URLEncoder.encode(email, Charsets.UTF_8.name())
        // No `prompt=select_account` here: the account is already chosen. If the in-app browser is
        // still signed in to it (it was added before), Google goes straight through with no
        // password. And YouTube Music opens as that account (`authuser=<email>`), not as
        // whichever account the browser holds first: with several signed in, the first is
        // what a plain music.youtube.com would show.
        val home = java.net.URLEncoder.encode("https://music.youtube.com/?authuser=$email", Charsets.UTF_8.name())
        return "https://accounts.google.com/ServiceLogin?ltmpl=music&service=youtube" +
            "&continue=$home&login_hint=$e&Email=$e"
    }

    /**
     * Google's sign-in for adding [email] beside the accounts the in-app browser is already
     * signed in to. [prefilledLoginUrl] is not enough there: with another account signed in,
     * Google's ServiceLogin goes straight back to YouTube Music as that other account, and it was
     * taken in place of the one picked.
     */
    fun addSessionUrl(email: String): String {
        val e = java.net.URLEncoder.encode(email, Charsets.UTF_8.name())
        val home = java.net.URLEncoder.encode("https://music.youtube.com/?authuser=$email", Charsets.UTF_8.name())
        return "https://accounts.google.com/AddSession?ltmpl=music&service=youtube" +
            "&continue=$home&login_hint=$e&Email=$e"
    }

    /** Where Google lists the browser's signed-in accounts, in session (`authuser`) order. */
    const val LIST_ACCOUNTS_URL = "https://accounts.google.com/ListAccounts?gpsia=1&source=ChromiumBrowser&json=standard"

    /**
     * The signed-in accounts' addresses from a ListAccounts answer, indexed by their session
     * (`authuser`) number:
     * `["gaia.l.a.r",[["gaia.l.a",1,"Name","a@gmail.com","photo",1,1,0,null,1,"id",…],…]]`.
     * Null when the answer can't be read.
     */
    fun parseListAccounts(body: String): Map<Int, String>? = runCatching {
        val root = kotlinx.serialization.json.Json.parseToJsonElement(body) as kotlinx.serialization.json.JsonArray
        val rows = root.getOrNull(1) as? kotlinx.serialization.json.JsonArray ?: return null
        buildMap {
            rows.forEachIndexed { position, row ->
                val fields = row as? kotlinx.serialization.json.JsonArray ?: return@forEachIndexed
                val email = (fields.getOrNull(3) as? kotlinx.serialization.json.JsonPrimitive)?.content
                    ?.takeIf { '@' in it } ?: return@forEachIndexed
                val index = (fields.getOrNull(7) as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull()
                    ?: position
                put(index, email)
            }
        }
    }.getOrNull()

    /** The session number [email] holds in [sessions], or null when that account isn't signed in. */
    fun sessionIndexOf(sessions: Map<Int, String>, email: String): Int? =
        sessions.entries.firstOrNull { it.value.equals(email.trim(), ignoreCase = true) }?.key

    /** The address a captured session must belong to, from a login URL built here; null for the plain login. */
    fun hintedEmail(url: String?): String? =
        url?.let { Regex("[?&]login_hint=([^&]+)").find(it)?.groupValues?.get(1) }
            ?.let { java.net.URLDecoder.decode(it, Charsets.UTF_8.name()) }
}
