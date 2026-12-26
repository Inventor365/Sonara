package com.music.bitchord.desktop

import kotlinx.serialization.json.JsonObject

/** One open line to a Discord on this machine. */
internal interface DiscordConnection {
    val label: String

    /** Publishes [activity], or takes the presence down for null. Throws when the line is dead. */
    fun setActivity(activity: JsonObject?)

    /** Whether Discord is still at the other end. */
    fun ping(): Boolean

    fun close()
}

/**
 * What the Discord on this machine should be showing, and the line to it.
 *
 * Discord forgets a presence the moment the connection that set it closes, so every new connection
 * has to be told again. It used to be told only on the next track: Discord restarting mid-song, or
 * the settings page looking for it, left the profile empty until the song changed.
 *
 * Not thread-safe; [DesktopDiscordRpc] calls it from one worker.
 */
internal class DesktopDiscordLocal(
    private val now: () -> Long = System::currentTimeMillis,
    private val log: (String) -> Unit = {},
    private val connect: () -> DiscordConnection?,
) {
    private var line: DiscordConnection? = null
    private var wanted: JsonObject? = null
    private var lastProbeAt: Long? = null

    val connected: Boolean get() = line != null

    /** Shows [activity]; false when no Discord here took it. */
    fun show(activity: JsonObject): Boolean {
        wanted = activity
        if (line != null) {
            if (send()) return true
            // A line that had been working died under us: Discord may have restarted, so look
            // once more straight away.
            return probe("retry", force = true) && send()
        }
        return probe("track") && send()
    }

    /**
     * Makes sure the line is alive and showing what it should, opening a new one if not. A live
     * line is left alone: replacing it would take the presence down with it.
     */
    fun check(reason: String): Boolean {
        line?.let { held ->
            if (runCatching { held.ping() }.getOrDefault(false)) return true
            drop("no answer")
        }
        if (!probe(reason, force = true)) return false
        return wanted == null || send()
    }

    /** Takes the presence down and keeps the line for the next one. */
    fun clear() {
        wanted = null
        val held = line ?: return
        runCatching { held.setActivity(null) }.onFailure { drop(it.message) }
    }

    private fun send(): Boolean {
        val held = line ?: return false
        val failure = runCatching { held.setActivity(wanted) }.exceptionOrNull() ?: return true
        drop(failure.message)
        return false
    }

    private fun drop(why: String?) {
        log("discord: local connection lost: $why")
        runCatching { line?.close() }
        line = null
    }

    /**
     * Looks for a local Discord. A miss holds off the next look for [PROBE_BACKOFF_MS] unless
     * [force]d, so skipping through tracks with no Discord running does not scan every pipe each time.
     */
    private fun probe(reason: String, force: Boolean = false): Boolean {
        val at = now()
        val last = lastProbeAt
        if (!force && last != null && at - last < PROBE_BACKOFF_MS) return false
        lastProbeAt = at
        val found = connect() ?: return false
        line = found
        log("discord: connected ($reason) on ${found.label}")
        return true
    }

    companion object {
        const val PROBE_BACKOFF_MS = 10_000L
    }
}

/** What the player's state asks of the Discord card. */
internal enum class DiscordMoment { PLAYING, PAUSED, KEEP, CLEAR }

internal fun discordMoment(state: DesktopPlaybackState): DiscordMoment = when {
    state.song == null || state.error != null -> DiscordMoment.CLEAR
    state.isPlaying -> DiscordMoment.PLAYING
    // Between two songs nothing plays for a moment; that is not a pause.
    state.isLoading -> DiscordMoment.KEEP
    else -> DiscordMoment.PAUSED
}

/**
 * [text] as Discord accepts it: 2 to 128 characters, or null for nothing. Anything else and it
 * refuses the whole card, so a song called "X" showed no presence at all.
 */
internal fun discordText(text: String?): String? {
    val trimmed = text?.trim().orEmpty()
    return when {
        trimmed.isEmpty() -> null
        trimmed.length == 1 -> trimmed + ZERO_WIDTH_SPACE
        else -> trimmed.clipped(DISCORD_TEXT_MAX)
    }
}

/** A button's label as Discord accepts it, or null for a blank one, which it refuses. */
internal fun discordLabel(text: String): String? = text.trim().takeIf { it.isNotEmpty() }?.clipped(DISCORD_LABEL_MAX)

/** Cut to [max] without leaving half an emoji at the end. */
private fun String.clipped(max: Int): String {
    if (length <= max) return this
    val cut = take(max - 1)
    return (if (cut.last().isHighSurrogate()) cut.dropLast(1) else cut).trimEnd() + "…"
}

private const val DISCORD_TEXT_MAX = 128
private const val DISCORD_LABEL_MAX = 32
private const val ZERO_WIDTH_SPACE = "\u200B"
