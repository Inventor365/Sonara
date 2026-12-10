package com.music.bitchord.auth

import android.annotation.SuppressLint
import android.webkit.CookieManager
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.music.bitchord.data.DebugLog as Log
import kotlinx.coroutines.launch
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import com.music.bitchord.data.web.QuietWebChromeClient

private const val MUSIC_ORIGIN = "https://music.youtube.com"

private const val LOGIN_URL = DeviceGoogleAccounts.LOGIN_URL

private const val TAG = "BitChord"

/**
 * In-app Google sign-in for YouTube Music, and the way to change which channel
 * it listens as.
 *
 * [WebSessionMode.SIGN_IN] starts with Android's own account chooser, then loads
 * Google's web login for the chosen account (see [DeviceGoogleAccounts]). The
 * user authenticates directly against accounts.google.com (2FA, passkeys etc.
 * all work — it's the real page); an account the in-app browser is still
 * signed in to goes straight through. When Google lands on music.youtube.com as
 * that account, the session is taken there and then, and which of the
 * account's channels to act as is chosen afterwards in the app's profile
 * sheet. The browser's Google logins are kept between sign-ins, as in any
 * browser; signing out clears them.
 *
 * [WebSessionMode.SWITCH_CHANNEL] keeps those cookies and opens YouTube Music
 * itself, so the listener can use the avatar menu's own Accounts list — the one
 * screen that authoritatively knows which channels exist and which is which.
 * Nothing is taken automatically there: the session is read when they say so,
 * by raising [captureRequest].
 *
 * Either way what is read is the page's own `ytcfg`, not a guess made later
 * from a server-side fetch. The credential itself never passes through app code.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun YtMusicLoginScreen(
    mode: WebSessionMode,
    /** Cookie snapshot to install before opening an existing account's channel picker. */
    initialCookie: String? = null,
    onCaptured: (CapturedSession) -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Raise to take the session from the page as it stands. Ignored at its
     * initial value, so arriving on the screen doesn't capture anything.
     */
    captureRequest: Int = 0,
    /** Told when a capture was asked for and there was no session to take. */
    onCaptureUnavailable: () -> Unit = {},
    /** True once a signed-in YouTube Music page is available for confirmation. */
    onPageReady: (Boolean) -> Unit = {},
    /** For a host that needs the WebView set up differently — the TV app, for its remote. */
    configureWebView: (WebView) -> Unit = {},
    /**
     * Offer the Google accounts already on the device first (see [DeviceGoogleAccounts]); the web
     * login stays one tap away, behind the chooser's back button and "Add account".
     */
    useDeviceAccounts: Boolean = true,
    /**
     * Told when a sign-in is being taken without "Use this profile": in [WebSessionMode.SIGN_IN]
     * the session is taken as soon as YouTube Music lands signed in, and the channel is chosen
     * afterwards in the app (see MainViewModel.profileChoice).
     */
    onAutoConfirming: () -> Unit = {},
    /**
     * The app already holds a signed-in account, so this sign-in adds another one. The in-app
     * browser keeps the logins it has seen, and Google goes straight through with the first of
     * them, so the page opens on Google's account chooser instead, and the session is taken only
     * from "Use this profile", unless an account was picked on the phone.
     */
    addingAccount: Boolean = false,
) {
    var webView by remember { mutableStateOf<WebView?>(null) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // Once a probe has given a real answer, the page is the listener's to confirm from then on.
    var autoAnswered by remember { mutableStateOf(false) }
    var probing by remember { mutableStateOf(false) }
    // Page loads spent steering the browser onto the chosen account; see [chosenSessionStep].
    var steering by remember { mutableStateOf(0) }
    val context = androidx.compose.ui.platform.LocalContext.current
    // Where the sign-in WebView starts. In SIGN_IN mode with device accounts it waits for the
    // chooser: a one-time sign-in link for the chosen account, the web login with that address
    // filled in, or — backed out — the plain web login.
    val viaDevice = mode == WebSessionMode.SIGN_IN && useDeviceAccounts &&
        remember { DeviceGoogleAccounts.available(context) }
    var startUrl by androidx.compose.runtime.saveable.rememberSaveable {
        mutableStateOf(
            when {
                mode != WebSessionMode.SIGN_IN -> "$MUSIC_ORIGIN/"
                viaDevice -> null
                addingAccount -> DeviceGoogleAccounts.ACCOUNT_CHOOSER_URL
                else -> LOGIN_URL
            },
        )
    }
    val chooser = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        // Google refuses its one-time device sign-in link to apps outside Google: measured, the
        // server answers WILL_NOT_SIGN_IN after showing an "UnsupportedTokenLabel" consent screen.
        // So the chosen account goes straight into Google's own sign-in, already filled in, where
        // Google can confirm it with a prompt to this phone instead of a password.
        val email = DeviceGoogleAccounts.chosenAccount(result.data)
        startUrl = email?.let(DeviceGoogleAccounts::prefilledLoginUrl)
            ?: if (addingAccount) DeviceGoogleAccounts.ACCOUNT_CHOOSER_URL else LOGIN_URL
    }
    LaunchedEffect(Unit) {
        if (startUrl == null) {
            runCatching { chooser.launch(DeviceGoogleAccounts.chooserIntent()) }
                .onFailure { startUrl = if (addingAccount) DeviceGoogleAccounts.ACCOUNT_CHOOSER_URL else LOGIN_URL }
        }
    }
    val currentOnCaptured by rememberUpdatedState(onCaptured)
    val currentOnUnavailable by rememberUpdatedState(onCaptureUnavailable)
    val currentOnPageReady by rememberUpdatedState(onPageReady)
    val currentOnAutoConfirming by rememberUpdatedState(onAutoConfirming)

    LaunchedEffect(captureRequest) {
        if (captureRequest == 0) return@LaunchedEffect
        val view = webView
        if (view == null) currentOnUnavailable()
        else captureFrom(view, DeviceGoogleAccounts.hintedEmail(startUrl), currentOnCaptured, currentOnUnavailable)
    }

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { context ->
            // A sign-in keeps the Google logins the in-app browser already has, as any browser
            // does: an account added before goes straight through with no password, and adding
            // another one doesn't start from scratch. The chosen account is named in the login
            // (login_hint) and in where it lands (authuser), so a login the browser holds for
            // someone else is never what gets taken. Signing out clears them (AuthStore).
            if (mode != WebSessionMode.SIGN_IN) initialCookie?.let(BrowserSession::installGoogleCookies)
            WebView(context).apply {
                if (mode == WebSessionMode.SIGN_IN) {
                    clearCache(true)
                    clearHistory()
                    clearFormData()
                }
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                webChromeClient = QuietWebChromeClient()
                configureWebView(this)

                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: WebView,
                        request: WebResourceRequest,
                    ): Boolean {
                        val url = request.url?.toString() ?: return false
                        return handleLoginNavigation(view, url)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        // The account picked from the phone, already filled in: press Google's Next
                        // for the listener, on the address and on a password that was filled in
                        // rather than typed. See AUTO_CONTINUE.
                        if (mode == WebSessionMode.SIGN_IN && view != null &&
                            url?.startsWith("https://accounts.google.com/") == true &&
                            startUrl?.contains("login_hint=") == true
                        ) {
                            view.evaluateJavascript(AUTO_CONTINUE, null)
                        }
                        val ready = url?.startsWith(MUSIC_ORIGIN) == true
                        currentOnPageReady(ready)
                        // Signed in: take the session without "Use this profile". Which channel to
                        // act as is chosen afterwards in the app's own profile sheet, which lists
                        // every channel the account has (see MainViewModel.profileChoice) — never
                        // on this page, where a capture racing the choice used to take the wrong
                        // one. The page's own readiness is asked of YouTube (accounts_list), not
                        // guessed from the address: a redirect that hasn't signed in yet waits.
                        // Adding another account with none picked on the phone: the listener chooses
                        // on Google's page and confirms with "Use this profile"; nothing is taken for them.
                        val autoConfirm = mode == WebSessionMode.SIGN_IN &&
                            (!addingAccount || DeviceGoogleAccounts.hintedEmail(startUrl) != null)
                        if (ready && autoConfirm && !autoAnswered && !probing && view != null) {
                            probing = true
                            scope.launch {
                                val count = channelCount(view)
                                if (count == null) { // not signed in yet: try on the next page
                                    probing = false
                                    return@launch
                                }
                                // The page must be signed in as the account picked on the phone. With
                                // several accounts in the browser it opens as the first of them, and
                                // YouTube's own account menu names an account only by its @handle, so
                                // Google is asked which addresses the browser holds.
                                val chosen = DeviceGoogleAccounts.hintedEmail(startUrl)
                                val step = if (chosen == null) ChosenSession.Here else chosenSessionStep(view, chosen)
                                probing = false
                                when (step) {
                                    ChosenSession.Here -> Unit
                                    ChosenSession.Unknown -> {
                                        // Left to the listener: switch on the page, then "Use this profile".
                                        Log.w(TAG, "sign-in: could not tell which account the page is; waiting for the listener")
                                        autoAnswered = true
                                        return@launch
                                    }
                                    is ChosenSession.Load -> {
                                        if (steering < MAX_STEERING) {
                                            steering++
                                            Log.i(TAG, "sign-in: page is not the chosen account yet; ${step.why}")
                                            view.loadUrl(step.url)
                                        } else {
                                            // Never take another account's session: leave the page to the listener.
                                            Log.w(TAG, "sign-in: could not reach the chosen account; waiting for the listener")
                                            autoAnswered = true
                                        }
                                        return@launch
                                    }
                                }
                                autoAnswered = true
                                currentOnAutoConfirming()
                                captureFrom(view, DeviceGoogleAccounts.hintedEmail(startUrl), currentOnCaptured, currentOnUnavailable)
                            }
                        }
                    }
                }

                webView = this
                startUrl?.let(::loadUrl)
            }
        },
        // The chooser answers after the WebView exists: load its answer once, when it lands.
        update = { view ->
            val url = startUrl
            if (url != null && view.url == null) view.loadUrl(url)
        },
    )
}

/**
 * Takes the session from [view], if it is holding one.
 *
 * @return whether there was one to take. False means the cookie jar has no
 *   signing secret in it yet — the page is mid-login, or is not a YouTube page
 *   at all — and the caller should leave the screen open rather than saving
 *   something that cannot sign a request. See [AuthStore.hasApiSid].
 */
private fun captureFrom(
    view: WebView,
    /** The account the listener chose on the phone, which the session has to be. */
    expectedEmail: String?,
    onCaptured: (CapturedSession) -> Unit,
    onUnavailable: () -> Unit,
) {
    val cookies = CookieManager.getInstance().getCookie(MUSIC_ORIGIN)
    if (cookies == null || !AuthStore.hasApiSid(cookies)) {
        onUnavailable()
        return
    }
    // Flushed here rather than left to the WebView's own schedule: the screen
    // is usually closing in the next frame, and a cookie jar written after
    // that is a jar the next sign-in reads instead of this one.
    CookieManager.getInstance().flush()

    view.evaluateJavascript(YTCFG_PROBE) { raw ->
        val config = raw.parseConfig()
        val loggedIn = config?.get("loggedIn").let {
            it is JsonPrimitive && it.content == "true"
        }
        if (config == null || !loggedIn) {
            Log.w(TAG, "confirmation requested before the page exposed a signed-in identity")
            onUnavailable()
            return@evaluateJavascript
        }
        val pageId = config.string("pageId")
        onCaptured(
            CapturedSession(
                cookie = cookies,
                // A delegated identity is the most specific answer the live
                // page can give. Otherwise normalise its DATASYNC_ID.
                dataSyncId = pageId ?: normalizeDataSyncId(config.string("dataSyncId")),
                pageId = pageId,
                authUser = config.string("authUser"),
                visitorData = config.string("visitorData"),
                clientVersion = config.string("clientVersion"),
                loggedIn = true,
                expectedEmail = expectedEmail,
            ),
        )
    }
}

/**
 * Presses Next on Google's sign-in for the account the listener already picked on the phone, so
 * the only steps left are Google's own checks ("Verify it's you" on another device, which no app
 * can skip).
 *
 * - The address page: once the field holds an address (the one pre-filled from the phone).
 * - The password page: only when the password was filled in for them, by the phone's password
 *   manager, and never after a key was pressed in the field. A password being typed is left alone.
 *
 * Each step is pressed once per tab (sessionStorage), so an error page that sends the listener
 * back to a step never loops. Google's sign-in moves between steps without loading a new page,
 * so this watches for three minutes rather than acting once.
 */
private const val AUTO_CONTINUE = """
(function () {
  if (window.__sonaraAuto) return;
  window.__sonaraAuto = true;
  var store = window.sessionStorage, typed = false, pwSeen = 0, started = Date.now();
  document.addEventListener('keydown', function (e) {
    if (e.target && e.target.type === 'password') typed = true;
  }, true);
  function shown(el) { return !!el && el.offsetParent !== null && !el.disabled; }
  function press(step) {
    var b = document.querySelector('#' + step + ' button') || document.querySelector('#' + step);
    if (!shown(b)) return false;
    try { store.setItem('sonara_' + step, '1'); } catch (e) {}
    b.click();
    return true;
  }
  function done(step) { try { return store.getItem('sonara_' + step) === '1'; } catch (e) { return false; } }
  var timer = setInterval(function () {
    if (Date.now() - started > 180000) { clearInterval(timer); return; }
    var email = document.querySelector('input#identifierId, input[type=email][name=identifier]');
    if (!done('identifierNext') && shown(email) && /.+@.+/.test(email.value || '')) {
      press('identifierNext');
      return;
    }
    var pw = document.querySelector('input[type=password][name=Passwd]');
    if (!done('passwordNext') && !typed && shown(pw) && (pw.value || '').length > 0) {
      // Give the fill a moment to finish before going on.
      if (!pwSeen) { pwSeen = Date.now(); return; }
      if (Date.now() - pwSeen > 700) press('passwordNext');
    }
  }, 400);
})()
"""

private const val MAX_STEERING = 3

private sealed interface ChosenSession {
    /** The page is the chosen account: take it. */
    data object Here : ChosenSession
    /**
     * Google couldn't say which account the page is. Nothing is taken for the listener then: a
     * guess here is how the account already signed in got saved again in place of the chosen one.
     */
    data object Unknown : ChosenSession
    /** Load [url] first: the chosen account's own session, or Google's sign-in to add it. */
    data class Load(val url: String, val why: String) : ChosenSession
}

/**
 * Which of the browser's Google sessions [chosen] is, against the one the page shows.
 * Google's ListAccounts is read with the browser's own google.com cookies.
 */
private suspend fun chosenSessionStep(view: WebView, chosen: String): ChosenSession {
    val sessions = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
        runCatching {
            val cookie = CookieManager.getInstance().getCookie("https://accounts.google.com") ?: return@runCatching null
            val request = okhttp3.Request.Builder()
                .url(DeviceGoogleAccounts.LIST_ACCOUNTS_URL)
                .header("Cookie", cookie)
                .build()
            com.music.bitchord.data.Http.client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) null else response.body?.string()
            }
        }.getOrNull()
    }?.let(DeviceGoogleAccounts::parseListAccounts)
    if (sessions.isNullOrEmpty()) return ChosenSession.Unknown
    val index = DeviceGoogleAccounts.sessionIndexOf(sessions, chosen)
        ?: return ChosenSession.Load(DeviceGoogleAccounts.addSessionUrl(chosen), "adding its session")
    val shown = view.evaluate("(function(){try{return String(ytcfg.get('SESSION_INDEX'))}catch(e){return ''}})()")
        ?.let { runCatching { json.decodeFromString<String>(it) }.getOrNull() }
        ?.toIntOrNull()
    return if (shown == null) ChosenSession.Unknown
    else if (shown == index) ChosenSession.Here
    else ChosenSession.Load("$MUSIC_ORIGIN/?authuser=$index", "switching from session $shown to $index")
}

/**
 * How many channels the signed-in page's account can act as: its own plus any brand channels,
 * from YouTube's `accounts_list`, asked by the page itself so it carries the page's own session.
 *
 * @return null while the page isn't signed in yet; 0 when YouTube's answer couldn't be read
 *   (the listener then confirms by hand, as before).
 */
private suspend fun channelCount(view: WebView): Int? {
    val started = view.evaluate(CHANNELS_PROBE)?.let { runCatching { json.decodeFromString<String>(it) }.getOrNull() }
    if (started != "started") return 0
    repeat(40) {
        kotlinx.coroutines.delay(250)
        val raw = view.evaluate("window.__sonaraChannels") ?: return@repeat
        val text = runCatching { json.decodeFromString<String>(raw) }.getOrNull() ?: return@repeat
        when {
            text == "ERR:signedout" -> return null
            text.startsWith("ERR:") -> {
                Log.w(TAG, "channel probe: ${text.take(120)}")
                return 0
            }
            text.startsWith("OK:") -> return runCatching {
                com.music.bitchord.data.innertube.InnertubeParser
                    .parseAccountChannels(json.parseToJsonElement(text.substring(3))).size
            }.getOrDefault(0)
        }
    }
    return 0
}

private suspend fun WebView.evaluate(script: String): String? =
    kotlinx.coroutines.suspendCancellableCoroutine { done ->
        evaluateJavascript(script) { if (done.isActive) done.resumeWith(Result.success(it)) }
    }

/**
 * Starts `account/accounts_list` from inside the page and leaves its answer in
 * `window.__sonaraChannels` ("OK:<json>", or "ERR:…"). Signed the way the web client signs its own
 * calls: SAPISIDHASH over the timestamp, the SAPISID cookie and the origin.
 */
private const val CHANNELS_PROBE = """
(function () {
  window.__sonaraChannels = null;
  try {
    var cfg = window.ytcfg;
    if (!cfg || !cfg.get || !cfg.get('LOGGED_IN')) { window.__sonaraChannels = 'ERR:signedout'; return 'started'; }
    var m = document.cookie.match(/(?:^|;\s*)(?:SAPISID|__Secure-3PAPISID)=([^;]+)/);
    if (!m) { window.__sonaraChannels = 'ERR:nosapisid'; return 'started'; }
    var origin = location.origin, ts = Math.floor(Date.now() / 1000);
    crypto.subtle.digest('SHA-1', new TextEncoder().encode(ts + ' ' + m[1] + ' ' + origin)).then(function (buf) {
      var hex = Array.prototype.map.call(new Uint8Array(buf), function (b) { return ('0' + b.toString(16)).slice(-2); }).join('');
      var headers = {
        'Content-Type': 'application/json',
        'Authorization': 'SAPISIDHASH ' + ts + '_' + hex,
        'X-Origin': origin,
        'X-Goog-AuthUser': String(cfg.get('SESSION_INDEX') || 0),
        'X-Youtube-Client-Name': String(cfg.get('INNERTUBE_CONTEXT_CLIENT_NAME') || 67),
        'X-Youtube-Client-Version': String(cfg.get('INNERTUBE_CLIENT_VERSION') || '')
      };
      var page = cfg.get('DELEGATED_SESSION_ID');
      if (page) headers['X-Goog-PageId'] = String(page);
      return fetch('/youtubei/v1/account/accounts_list?prettyPrint=false', {
        method: 'POST', credentials: 'include', headers: headers,
        body: JSON.stringify({ context: cfg.get('INNERTUBE_CONTEXT') })
      });
    }).then(function (r) {
      if (!r.ok) throw new Error('HTTP ' + r.status);
      return r.text();
    }).then(function (t) { window.__sonaraChannels = 'OK:' + t; })
      .catch(function (e) { window.__sonaraChannels = 'ERR:' + e; });
  } catch (e) {
    window.__sonaraChannels = 'ERR:' + e;
  }
  return 'started';
})()
"""

/**
 * The identity of the page as the page itself has it.
 *
 * Returns an object rather than a string so the WebView serialises it — a
 * probe that stringified its own result would come back double-encoded. A page
 * without `ytcfg` (an error page, a redirect that hasn't landed) returns null,
 * which is a fine answer and not an error.
 */
private const val YTCFG_PROBE = """
(function () {
  try {
    if (!window.ytcfg || !window.ytcfg.get) return null;
    var get = function (key) {
      var value = window.ytcfg.get(key);
      return (value === undefined || value === null || value === '') ? null : String(value);
    };
    return {
      loggedIn: String(!!window.ytcfg.get('LOGGED_IN')),
      pageId: get('DELEGATED_SESSION_ID'),
      dataSyncId: get('DATASYNC_ID'),
      authUser: get('SESSION_INDEX'),
      visitorData: get('VISITOR_DATA'),
      clientVersion: get('INNERTUBE_CLIENT_VERSION')
    };
  } catch (e) {
    return null;
  }
})()
"""

private val json = Json { ignoreUnknownKeys = true }

/** The probe's result, or null for anything that isn't the object it promises. */
private fun String?.parseConfig(): JsonObject? =
    this?.let { runCatching { json.parseToJsonElement(it).jsonObject }.getOrNull() }

private fun JsonObject.string(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }

internal sealed interface LoginUrlAction {
    data object AllowInWebView : LoginUrlAction
    data class LoadFallback(val url: String) : LoginUrlAction
    data object BlockExternalScheme : LoginUrlAction
}

private fun handleLoginNavigation(view: WebView, url: String): Boolean {
    return when (val action = classifyLoginNavigation(url)) {
        LoginUrlAction.AllowInWebView -> false
        is LoginUrlAction.LoadFallback -> {
            view.loadUrl(action.url)
            true
        }
        LoginUrlAction.BlockExternalScheme -> true
    }
}

internal fun classifyLoginNavigation(url: String): LoginUrlAction {
    val scheme = url.substringBefore(':', missingDelimiterValue = "").lowercase()
    return when (scheme) {
        "http", "https", "about" -> LoginUrlAction.AllowInWebView
        "intent" -> {
            val fallback = extractIntentFallbackUrl(url)
            if (fallback != null) LoginUrlAction.LoadFallback(fallback)
            else LoginUrlAction.BlockExternalScheme
        }
        else -> LoginUrlAction.BlockExternalScheme
    }
}

internal fun extractIntentFallbackUrl(intentUrl: String): String? {
    val marker = "#Intent;"
    val start = intentUrl.indexOf(marker)
    if (start < 0) return null
    val fragment = intentUrl.substring(start + marker.length)
    for (part in fragment.split(';')) {
        if (!part.startsWith("S.browser_fallback_url=")) continue
        val raw = part.removePrefix("S.browser_fallback_url=")
        val decoded = runCatching { URLDecoder.decode(raw, StandardCharsets.UTF_8.name()) }.getOrNull()
            ?: return null
        val scheme = decoded.substringBefore(':', missingDelimiterValue = "").lowercase()
        if (scheme == "http" || scheme == "https") {
            return decoded
        }
    }
    return null
}
