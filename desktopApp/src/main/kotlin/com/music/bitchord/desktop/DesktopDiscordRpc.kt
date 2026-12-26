package com.music.bitchord.desktop

import com.music.bitchord.data.discord.DiscordApplication
import com.music.bitchord.data.model.Song
import com.music.bitchord.data.model.artworkAt
import com.my.kizzy.rpc.KizzyRPC
import com.my.kizzy.rpc.RpcImage
import com.my.kizzy.rpc.UserInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.add
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.util.Base64
import java.util.Locale
import java.util.UUID

/**
 * Publishes what is playing to Discord as a Rich Presence activity.
 *
 * Two routes, and the desktop gets the good one Android cannot have.
 *
 * **The local socket, preferred.** A Discord client running on this machine
 * listens on a named pipe, and an application sets a presence through it with
 * nothing but its own application id — no token, no login, no impersonation.
 * That is Discord's official Rich Presence mechanism and what every desktop
 * application uses. Android has no such client to talk to, which is the whole
 * reason its implementation looks the way it does.
 *
 * **The account gateway, as a fallback.** Android's route, ported: sign in as
 * the account and speak the client's own protocol, because on a phone there is
 * nothing else. It stays here for the case the socket cannot cover — Discord
 * not running locally, or running somewhere else — and it is offered the way
 * Android offers it, as the alternative rather than the front door, because it
 * hands an app full account access and account automation is against Discord's
 * terms.
 */
internal object DesktopDiscordRpc {

    /**
     * Every pipe write, probe and gateway push, one at a time and in the order
     * they were asked for. Concurrent pushes could leave an older track up
     * after a newer one, or open two sockets at once and leak one; and none of
     * it may run on the UI thread, where a Discord that has stopped reading its
     * pipe would stall a frame. [local], [rpc], [lastKey] and [watch] are only
     * touched from here.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private var rpc: KizzyRPC? = null
    private var lastKey: String? = null
    private var watch: Job? = null
    private val local = DesktopDiscordLocal(log = DesktopTrackLog::log) {
        DesktopDiscordIpc.connect(DiscordApplication.ID)
    }

    private val _localClient = MutableStateFlow(false)

    /** Whether a Discord on this machine is answering, so no token is needed. */
    val localClient: StateFlow<Boolean> = _localClient

    /** Looks for a local Discord. Cheap, and the answer changes when one starts. */
    fun refreshLocalClient() {
        scope.launch { checkLocal("settings") }
    }

    /** Finds, or keeps, the local Discord, and has it show what is playing. */
    private fun checkLocal(reason: String) {
        val shown = local.check(reason)
        _localClient.value = local.connected
        // Both at once would put the same presence up twice.
        if (shown) closeGateway()
    }

    /**
     * While something is playing, notices a Discord that quit, restarted or started mid-song, and
     * gives it the presence. Nothing else would until the next track.
     */
    private fun watchLocal() {
        if (watch?.isActive == true) return
        watch = scope.launch {
            while (true) {
                delay(WATCH_MS)
                checkLocal("watch")
            }
        }
    }

    private fun closeGateway() {
        rpc?.closeRPC()
        rpc = null
    }

    private val _username = MutableStateFlow(DesktopPersistence().string(KEY_USERNAME, ""))

    /** Who the stored token belongs to, for the settings row to name. */
    val username: StateFlow<String> = _username

    private val _enabled = MutableStateFlow(DesktopPersistence().boolean(KEY_ENABLED, false))
    val enabled: StateFlow<Boolean> = _enabled

    private val _token = MutableStateFlow(DesktopPersistence().string(KEY_TOKEN, ""))
    val token: StateFlow<String> = _token

    /** Checks a token by asking Discord who it belongs to, then keeps it. */
    suspend fun signIn(candidate: String): Result<UserInfo> =
        KizzyRPC.getUserInfo(candidate, USER_AGENT, superProperties())
            .onSuccess { user ->
                DesktopPersistence().saveString(KEY_TOKEN, candidate)
                DesktopPersistence().saveString(KEY_USERNAME, user.name)
                _token.value = candidate
                _username.value = user.name
                setEnabled(true)
            }

    fun signOut() {
        setEnabled(false)
        DesktopPersistence().saveString(KEY_TOKEN, "")
        DesktopPersistence().saveString(KEY_USERNAME, "")
        _token.value = ""
        _username.value = ""
    }

    fun setEnabled(value: Boolean) {
        DesktopPersistence().saveBoolean(KEY_ENABLED, value)
        _enabled.value = value
        if (!value) clear()
    }

    /**
     * Pushes the current track, or takes the presence down.
     *
     * Discord counts the progress bar down on its own clock from the start and
     * end instants, so a presence set once stays correct for the rest of the
     * track and only a real change is worth sending — which is what [lastKey]
     * decides. Playback speed is divided out of both instants: at 1.5x the
     * wall-clock time left is not the media time left, and a presence that
     * ignored that would finish its countdown mid-song.
     *
     * A pause keeps the card up, marked as paused and with no clock running.
     */
    fun onPlaybackStateChanged(state: DesktopPlaybackState, speed: Float) {
        if (!_enabled.value) return
        val song = state.song
        val moment = discordMoment(state)
        if (moment == DiscordMoment.KEEP) return
        if (song == null || moment == DiscordMoment.CLEAR) {
            clear()
            return
        }
        val paused = moment == DiscordMoment.PAUSED
        // Read off the state handed in rather than NerdStats.current: the effect
        // that fills that in runs after this one in the same frame, so it would
        // still hold the previous track's format.
        val quality = if (paused) PAUSED else qualityLine(state)
        val key = "${song.videoId}|${state.durationMs}|$speed|$quality|$paused"
        val position = state.positionMs
        val duration = state.durationMs.takeIf { it > 0 } ?: 0L
        scope.launch {
            // Only marked sent once a push lands, so a failed one is tried again
            // on the next change instead of being skipped as a duplicate.
            if (key == lastKey) return@launch
            // Paused with nothing up: the last song, restored when the app opens, or one no Discord
            // was there to see. Neither is worth announcing.
            if (paused && lastKey == null) {
                takeDown()
                return@launch
            }
            val now = System.currentTimeMillis()
            val elapsed = (position / speed).toLong()
            val remaining = ((duration - position).coerceAtLeast(0L) / speed).toLong()
            val title = if (speed != 1.0f) {
                "${song.title} [${String.format(Locale.ROOT, "%.2fx", speed)}]"
            } else {
                song.title
            }
            // The socket first, and the gateway only if there is no socket:
            // publishing through both would put the same presence up twice.
            val activity = ipcActivity(
                song,
                title,
                startMs = (now - elapsed).takeIf { !paused },
                endMs = (now + remaining).takeIf { !paused && duration > 0L },
                quality = quality,
            )
            watchLocal()
            val shown = local.show(activity)
            _localClient.value = local.connected
            if (shown) {
                closeGateway()
                lastKey = key
                return@launch
            }
            if (_token.value.isBlank()) return@launch
            val gatewayFailure = runCatching {
                val client = rpc ?: KizzyRPC(
                    token = _token.value,
                    os = if (DesktopPlatform.isWindows) "Windows" else "Linux",
                    browser = "Discord Client",
                    device = "desktop",
                    userAgent = USER_AGENT,
                    superPropertiesBase64 = superProperties(),
                ).also { rpc = it }

                client.setActivity(
                    name = DesktopDiscordSettings.activityName.value
                        .ifBlank { DesktopDiscordSettings.APP_NAME },
                    details = title,
                    state = song.artist,
                    detailsUrl = watchUrl(song),
                    // No usable artwork sends none, and Discord draws the
                    // BitChord application's icon instead.
                    largeImage = song.artworkAt(ART_PX)
                        ?.takeIf { it.startsWith("http") }
                        ?.let(RpcImage::ExternalImage),
                    smallImage = null,
                    largeText = quality,
                    buttons = buttonLabels(song).takeIf { it.isNotEmpty() },
                    type = when (DesktopDiscordSettings.activityType.value) {
                        "playing" -> KizzyRPC.Type.PLAYING
                        "watching" -> KizzyRPC.Type.WATCHING
                        "competing" -> KizzyRPC.Type.COMPETING
                        else -> KizzyRPC.Type.LISTENING
                    },
                    statusDisplayType = if (DesktopDiscordSettings.useDetails.value) {
                        KizzyRPC.StatusDisplayType.DETAILS
                    } else {
                        KizzyRPC.StatusDisplayType.STATE
                    },
                    since = now,
                    startTime = (now - elapsed).takeIf { !paused },
                    endTime = (now + remaining).takeIf { !paused && duration > 0L },
                    applicationId = DiscordApplication.ID,
                    status = DesktopDiscordSettings.status.value,
                )
            }.exceptionOrNull()
            if (gatewayFailure == null) lastKey = key
        }
    }

    fun clear() {
        scope.launch { takeDown() }
    }

    private fun takeDown() {
        lastKey = null
        watch?.cancel()
        watch = null
        local.clear()
        _localClient.value = local.connected
        closeGateway()
    }

    /**
     * The activity as the local socket wants it.
     *
     * The same fields the gateway payload carries, in the shape SET_ACTIVITY
     * takes. Artwork goes over as a plain URL: mirroring it onto Discord's CDN
     * is what needs an account token, and the client resolves an http asset by
     * itself.
     */
    private fun ipcActivity(
        song: Song,
        title: String,
        startMs: Long?,
        endMs: Long?,
        quality: String?,
    ): JsonObject = buildJsonObject {
        put("type", DesktopDiscordSettings.activityNumber(DesktopDiscordSettings.activityType.value))
        // Always named: left out, Discord uses the application's own name, which is still BitChord.
        put("name", discordText(DesktopDiscordSettings.activityName.value) ?: DesktopDiscordSettings.APP_NAME)
        discordText(title)?.let { put("details", it) }
        discordText(song.artist)?.let { put("state", it) }
        // Which line Discord bolds, and repeats beside the name in a member
        // list — the whole point of "Lead with the song".
        put("status_display_type", if (DesktopDiscordSettings.useDetails.value) 1 else 2)
        if (startMs != null) {
            putJsonObject("timestamps") {
                put("start", startMs)
                // None for an unknown length: any other end would read as a song already over.
                endMs?.let { put("end", it) }
            }
        }
        putJsonObject("assets") {
            song.artworkAt(ART_PX)?.takeIf { it.startsWith("http") }?.let { put("large_image", it) }
            discordText(quality)?.let { put("large_text", it) }
        }
        val labels = buttonLabels(song).mapNotNull { (label, url) -> discordLabel(label)?.let { it to url } }
        if (labels.isNotEmpty()) {
            putJsonArray("buttons") {
                labels.forEach { (label, url) ->
                    add(buildJsonObject { put("label", label); put("url", url) })
                }
            }
        }
    }

    /** Measured premium line, or null when the toggle is off or the stream is lossy. */
    private fun qualityLine(state: DesktopPlaybackState): String? {
        if (!DesktopDiscordSettings.showAudioQuality.value) return null
        return desktopAudioQualityLine(state.streamFormat?.nerdSnapshot(state.streamSourceId))
    }

    /** The buttons as configured: text with its variables filled in, and hidden ones dropped. */
    private fun buttonLabels(song: Song): List<Pair<String, String>> = buildList {
        val settings = DesktopDiscordSettings
        if (settings.button1Visible.value) {
            val text = settings.button1Text.value.ifEmpty { DesktopDiscordSettings.DEFAULT_BUTTON_1 }
            add(settings.resolveVariables(text, song.title, song.artist, song.albumName) to watchUrl(song))
        }
        if (settings.button2Visible.value) {
            val text = settings.button2Text.value.ifEmpty { DesktopDiscordSettings.DEFAULT_BUTTON_2 }
            add(settings.resolveVariables(text, song.title, song.artist, song.albumName) to PROJECT_URL)
        }
    }

    /**
     * The `X-Super-Properties` header Discord's own client sends.
     *
     * The gateway accepts a presence without it, but the endpoint that mirrors
     * external artwork onto Discord's CDN starts refusing a request with no
     * client fingerprint — so the cover art quietly stops appearing while
     * everything else keeps working. Built once, because rotating the ids per
     * request is what a real client never does.
     */
    private val superProperties: String by lazy {
        val fields = mapOf(
            "os" to if (DesktopPlatform.isWindows) "Windows" else "Linux",
            "browser" to "Discord Client",
            "device" to "",
            "system_locale" to Locale.getDefault().toString(),
            "client_version" to CLIENT_VERSION,
            "release_channel" to "stable",
            "client_build_number" to CLIENT_BUILD,
            "device_vendor_id" to UUID.randomUUID().toString(),
            "client_uuid" to UUID.randomUUID().toString(),
            "client_launch_id" to UUID.randomUUID().toString(),
        )
        val json = JsonObject(
            fields.mapValues { (key, value) ->
                if (key == "client_build_number") JsonPrimitive(value.toInt()) else JsonPrimitive(value)
            },
        )
        Base64.getEncoder().encodeToString(Json.encodeToString(JsonObject.serializer(), json).toByteArray())
    }

    private fun superProperties(): String = superProperties

    private fun watchUrl(song: Song) = "https://music.youtube.com/watch?v=${song.videoId}"

    private const val KEY_TOKEN = "discord_token"
    private const val KEY_USERNAME = "discord_username"
    private const val KEY_ENABLED = "discord_rpc_enabled"

    /** How often a playing song checks that Discord is still there. */
    private const val WATCH_MS = 15_000L
    /** The card's third line while paused, where the audio quality otherwise goes. */
    private const val PAUSED = "Paused"
    private const val PROJECT_URL = "https://github.com/Inventor365/Sonara"
    private const val ART_PX = 480
    private const val CLIENT_VERSION = "0.0.83"
    private const val CLIENT_BUILD = "352675"
    private const val USER_AGENT =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) discord/0.0.83 Chrome/120.0.0.0 Electron/28.2.10 Safari/537.36"
}
