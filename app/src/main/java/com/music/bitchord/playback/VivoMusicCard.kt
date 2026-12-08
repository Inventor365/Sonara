package com.music.bitchord.playback

import android.content.Context
import android.content.pm.ApplicationInfo
import android.os.Bundle
import android.os.Process
import androidx.media3.common.HeartRating
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.SessionCommand
import java.util.Locale

/**
 * vivo's music card (`com.vivo.musicwidgetmix`): the player OriginOS draws on the lock screen
 * and in its Atomic Island, on vivo and iQOO phones. It connects to the app's media browser as a
 * controller of its own; turned away, as Sonara's controller allow-list did before, the island
 * never shows the song. Given the keys below in the metadata it also shows the heart, the loop
 * button, synced lyrics and three lists (the queue, liked songs, downloads).
 *
 * The keys are the card's own, undocumented by vivo; they and the bit set come from Mochy Music
 * (GPL-3.0, see licenses/MOCHY-CREDITS.txt), which found them through the Origin Island patches
 * project. The misspellings are the card's.
 */
internal object VivoMusicCard {
    const val PACKAGE = "com.vivo.musicwidgetmix"

    /** What the card may show and do; without it the card greys its controls out. */
    private const val KEY_SUPPORT = "vivomusicmix.media.metadata.support_event"
    private const val SUPPORT = 0b111_1101_1111L

    private const val KEY_LOOP_MODE = "vivomusicmix.media.metadata.LOOP_MODE"
    const val LOOP_LIST = 1
    const val LOOP_SINGLE = 2
    const val LOOP_RANDOM = 3

    /** The loop button: the mode it wants next comes under [KEY_LOOP_MODE]. */
    val playModeCommand by lazy { SessionCommand("vivomusicmix.media.action.PLAY_MODE", Bundle.EMPTY) }

    private const val EXTRA_ACTION = "vivomusicmix.meida.extra.key.action"
    private const val ACTION_LYRICS_CHANGED = "vivomusicmix.extra.lrc_change"
    private const val EXTRA_MEDIA_ID = "vivomusicmix.extra.key.meidia_id"
    private const val EXTRA_LYRICS = "vivomusicmix.extra.key.lyric"

    /** The card's lists, asked for as browse parents. */
    const val LIST_QUEUE = "vivomusicmix_current_list"
    const val LIST_LIKED = "vivomusicmix_favorite_list"
    const val LIST_LOCAL = "vivomusicmix_local_list"
    val lists = setOf(LIST_QUEUE, LIST_LIKED, LIST_LOCAL)

    private const val KEY_PAGE = "vivomusicmix_key_media_page"
    private const val KEY_HAS_MORE = "vivomusicmix_key_has_more"

    /** An empty list keeps the card loading until it blames the network, so it gets this one row. */
    const val EMPTY_ID = "vivo_card_empty"

    /** A list crosses to the card in one binder call. */
    const val MAX_LIST_SIZE = 200
    private const val QUEUE_BEHIND = 20

    @Volatile private var present: Boolean? = null

    /** Whether this phone has the card; asked once, since it never comes and goes. */
    fun isPresent(context: Context): Boolean = present
        ?: runCatching { context.packageManager.getPackageInfo(PACKAGE, 0) }.isSuccess.also { present = it }

    fun loopMode(player: Player): Int = when {
        player.shuffleModeEnabled -> LOOP_RANDOM
        player.repeatMode == Player.REPEAT_MODE_ONE -> LOOP_SINGLE
        else -> LOOP_LIST
    }

    fun loopModeAsked(args: Bundle): Int = args.getInt(KEY_LOOP_MODE)

    /**
     * The playing song's metadata with the card's keys. Media3 forwards new metadata only when a
     * field it compares changes, and it never looks inside the extras, so the heart rides on the
     * overall rating and the loop mode on the station, which nothing else shows.
     */
    fun withCardKeys(metadata: MediaMetadata, liked: Boolean, loopMode: Int): MediaMetadata {
        val extras = (metadata.extras?.let(::Bundle) ?: Bundle()).apply {
            putLong(KEY_SUPPORT, SUPPORT)
            putLong(KEY_LOOP_MODE, loopMode.toLong())
        }
        return metadata.buildUpon()
            .setOverallRating(HeartRating(liked))
            .setStation("loop $loopMode")
            .setExtras(extras)
            .build()
    }

    /** The queue around the song playing, under the songs' own ids so the card marks the one on. Main thread. */
    fun queue(player: Player): List<MediaItem> {
        val from = (player.currentMediaItemIndex - QUEUE_BEHIND).coerceAtLeast(0)
        val until = minOf(player.mediaItemCount, from + MAX_LIST_SIZE)
        return (from until until).map { index ->
            val item = player.getMediaItemAt(index)
            MediaItem.Builder().setMediaId(item.mediaId).setMediaMetadata(item.mediaMetadata).build()
        }
    }

    /**
     * A list as its only page: every row playable, since the card plays whatever it shows, each
     * with a subtitle (the card prints a missing one as a word), the last saying there's no more.
     */
    fun onePage(items: List<MediaItem>, emptyTitle: String): List<MediaItem> {
        val listed = items.take(MAX_LIST_SIZE).ifEmpty {
            listOf(
                MediaItem.Builder()
                    .setMediaId(EMPTY_ID)
                    .setMediaMetadata(MediaMetadata.Builder().setTitle(emptyTitle).setSubtitle("").build())
                    .build(),
            )
        }
        return listed.mapIndexed { index, item ->
            val metadata = item.mediaMetadata
            val extras = (metadata.extras?.let(::Bundle) ?: Bundle()).apply {
                if (index == listed.lastIndex) {
                    putBoolean(KEY_HAS_MORE, false)
                    putInt(KEY_PAGE, 1)
                }
            }
            item.buildUpon().setMediaMetadata(
                metadata.buildUpon()
                    .setSubtitle(metadata.subtitle ?: metadata.artist ?: "")
                    .setIsPlayable(true)
                    .setIsBrowsable(false)
                    .setExtras(extras)
                    .build(),
            ).build()
        }
    }

    /** Synced lines as LRC; [lines] are (start ms, text). Plain lyrics have no times to give. */
    fun lrc(lines: List<Pair<Long, String>>): String = lines.joinToString("\n") { (at, text) ->
        val ms = at.coerceAtLeast(0)
        "[%02d:%02d.%02d]%s".format(Locale.ROOT, ms / 60_000, ms / 1_000 % 60, ms % 1_000 / 10, text.replace('\n', ' '))
    }

    fun withLyrics(extras: Bundle, mediaId: String, lrc: String) = Bundle(extras).apply {
        putString(EXTRA_ACTION, ACTION_LYRICS_CHANGED)
        putString(EXTRA_MEDIA_ID, mediaId)
        putString(EXTRA_LYRICS, lrc)
    }
}

/**
 * Whether [uid]/[packageName] is part of the phone's own software: below the first app uid, or
 * a preinstalled app whose uid matches. Vendor media surfaces — island and capsule status bars,
 * lock-screen and always-on players — are such apps and connect to the session themselves; an
 * app the user installed is not, so the allow-list still keeps those out.
 */
internal fun isPreinstalledController(context: Context, uid: Int, packageName: String): Boolean {
    if (uid in 0 until Process.FIRST_APPLICATION_UID) return true
    return runCatching {
        val info = context.packageManager.getApplicationInfo(packageName, 0)
        info.uid == uid && info.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
    }.getOrDefault(false)
}
