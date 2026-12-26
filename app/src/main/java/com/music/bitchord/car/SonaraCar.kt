package com.music.bitchord.car

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.support.v4.media.session.MediaSessionCompat
import android.util.LruCache
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.ScreenManager
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.media.MediaPlaybackManager
import androidx.car.app.model.Action
import androidx.car.app.model.CarColor
import androidx.car.app.model.CarIcon
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.IconCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaBrowser
import androidx.media3.session.MediaConstants
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.request.transformations
import coil3.toBitmap
import coil3.transform.RoundedCornersTransformation
import com.google.common.util.concurrent.ListenableFuture
import com.music.bitchord.R
import com.music.bitchord.playback.CarArtwork
import com.music.bitchord.playback.PlaybackService
import com.music.bitchord.playback.SonaraCarFeed
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Sonara's pink, on the car's own surfaces: the tab marks, the floating buttons, the line being sung. */
internal const val SONARA_PINK = 0xFFFF2D55.toInt()

/**
 * What every screen of one car session shares. The screens read Sonara's own media library in
 * this process, the same tree Android Auto's classic browser reads, so the car gets every list,
 * offline fallback, sign-in prompt and play rule the service already has; a row picked here is
 * played exactly as a row picked there.
 */
@UnstableApi
internal class SonaraCar(val carContext: CarContext, val scope: CoroutineScope) {
    val covers = CarCovers(carContext)
    val accent: CarColor = CarColor.createCustom(SONARA_PINK, SONARA_PINK)

    private val browserFlow = MutableStateFlow<MediaBrowser?>(null)
    private var browserFuture: ListenableFuture<MediaBrowser>? = null

    /** Android Auto's player draws from our session, so it opens only once the car has the token. */
    private val tokenHandedOver = MutableStateFlow(false)
    val playerReady: Boolean get() = tokenHandedOver.value

    private val screens: ScreenManager get() = carContext.getCarService(ScreenManager::class.java)

    /** How many rows and tiles this car shows in one list; asking for more only costs covers. */
    val listLimit: Int by lazy { limit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST, 50) }
    val gridLimit: Int by lazy { limit(ConstraintManager.CONTENT_LIMIT_TYPE_GRID, 12) }

    fun connect() {
        if (browserFuture != null) return
        val token = SessionToken(carContext, ComponentName(carContext, PlaybackService::class.java))
        val future = MediaBrowser.Builder(carContext, token).buildAsync()
        browserFuture = future
        future.addListener(
            { browserFlow.value = runCatching { future.get() }.getOrNull() },
            ContextCompat.getMainExecutor(carContext),
        )
        // Connecting starts the service, whose session then hands over its token; a restarted
        // service has a new one.
        scope.launch {
            SonaraCarFeed.token.filterNotNull().collect { platform ->
                runCatching {
                    carContext.getCarService(MediaPlaybackManager::class.java)
                        .registerMediaPlaybackToken(MediaSessionCompat.Token.fromToken(platform))
                }.onSuccess { tokenHandedOver.value = true }
            }
        }
    }

    fun release() {
        browserFuture?.let(MediaController::releaseFuture)
        browserFuture = null
        browserFlow.value = null
    }

    suspend fun browser(): MediaBrowser = browserFlow.filterNotNull().first()

    /** A folder's rows, or nothing when the service didn't answer in time. */
    suspend fun children(parentId: String): List<CarEntry> = withTimeoutOrNull(LOAD_TIMEOUT_MS) {
        browser().getChildren(parentId, 0, MAX_ROWS, null).await().value.orEmpty().map(::CarEntry)
    }.orEmpty()

    suspend fun search(query: String): List<CarEntry> = withTimeoutOrNull(LOAD_TIMEOUT_MS) {
        val browser = browser()
        browser.search(query, null).await()
        browser.getSearchResult(query, 0, MAX_ROWS, null).await().value.orEmpty().map(::CarEntry)
    }.orEmpty()

    /** A tapped row: a folder opens, a song (or Shuffle) plays and the player opens. */
    fun open(entry: CarEntry) {
        when {
            entry.browsable -> push(CarCollectionScreen(this, entry))
            entry.playable -> play(entry.item)
        }
    }

    fun play(item: MediaItem) {
        scope.launch {
            val browser = browser()
            browser.setMediaItem(item)
            browser.prepare()
            browser.play()
        }
        showNowPlaying()
    }

    fun showNowPlaying() {
        scope.launch {
            tokenHandedOver.first { it }
            val top = screens.top
            if (top is CarNowPlayingScreen || top is CarLyricsScreen) return@launch
            // The player and its lyrics take two more places, and Android Auto stops at five deep.
            if (screens.stackSize > MAX_STACK_BEFORE_PLAYER) screens.popToRoot()
            screens.push(CarNowPlayingScreen(this@SonaraCar))
        }
    }

    fun push(screen: Screen) {
        if (screens.stackSize < MAX_STACK) screens.push(screen)
    }

    fun replace(old: Screen, new: Screen) {
        if (screens.top === old) {
            screens.pop()
            screens.push(new)
        }
    }

    fun toast(text: CharSequence) = CarToast.makeText(carContext, text, CarToast.LENGTH_LONG).show()

    fun string(id: Int, vararg args: Any): String = carContext.getString(id, *args)

    /** One of Sonara's car marks, in Sonara's pink unless [tint] says otherwise. */
    fun icon(res: Int, tint: CarColor? = accent): CarIcon =
        CarIcon.Builder(IconCompat.createWithResource(carContext, res)).apply { tint?.let(::setTint) }.build()

    /** The round button on every browse screen: the player, one tap away. */
    fun playerButton(): Action = Action.Builder(Action.MEDIA_PLAYBACK).setOnClickListener { showNowPlaying() }.build()

    /** The search button beside it. */
    fun searchButton(): Action = Action.Builder()
        .setIcon(icon(R.drawable.ic_car_search, CarColor.createCustom(WHITE, WHITE)))
        .setBackgroundColor(accent)
        .setOnClickListener { push(CarSearchScreen(this)) }
        .build()

    private fun limit(type: Int, fallback: Int): Int =
        runCatching { carContext.getCarService(ConstraintManager::class.java).getContentLimit(type) }
            .getOrDefault(fallback).coerceIn(1, MAX_ROWS)

    private companion object {
        const val LOAD_TIMEOUT_MS = 15_000L
        const val MAX_ROWS = 100
        const val MAX_STACK = 5
        const val MAX_STACK_BEFORE_PLAYER = 3
        const val WHITE = 0xFFFFFFFF.toInt()
    }
}

/** One row of the media library as the car screens read it. */
@UnstableApi
internal class CarEntry(val item: MediaItem) {
    private val metadata = item.mediaMetadata
    val id: String get() = item.mediaId
    val title: String = (metadata.title ?: metadata.displayTitle)?.toString()?.takeIf { it.isNotBlank() } ?: "–"
    val subtitle: String? = (metadata.subtitle ?: metadata.artist)?.toString()?.takeIf { it.isNotBlank() }
    val browsable: Boolean = metadata.isBrowsable == true
    val playable: Boolean = metadata.isPlayable == true

    /** A note from the library ("sign in", "nothing here yet"): shown, not tapped. */
    val isMessage: Boolean get() = !browsable && !playable

    /** The heading the library files it under. */
    val group: String? = metadata.extras?.getString(GROUP_TITLE_KEY)
    val wantsGrid: Boolean =
        metadata.extras?.getInt(MediaConstants.EXTRAS_KEY_CONTENT_STYLE_SINGLE_ITEM, -1) == GRID_STYLE

    /** One of the app's own marks (Library's rows, Shuffle) rather than a cover. */
    val markRes: Int? = metadata.artworkUri?.takeIf { it.scheme == "android.resource" }?.lastPathSegment?.toIntOrNull()

    /** A cover: the original behind the car's square copy, or the bytes inlined with a search result. */
    val cover: Any? = when {
        markRes != null -> null
        metadata.artworkData != null -> metadata.artworkData
        else -> metadata.artworkUri?.toString()?.let(CarArtwork::original)?.let(Uri::parse)
    }

    private companion object {
        const val GROUP_TITLE_KEY = "android.media.browse.CONTENT_STYLE_GROUP_TITLE_HINT"
        const val GRID_STYLE = 4
    }
}

/**
 * Covers for the car screen. The car can't fetch our links itself, so each goes over as a small
 * bitmap with Sonara's rounded corners, kept for the session so a list comes back at once.
 */
@UnstableApi
internal class CarCovers(private val context: Context) {
    private val cache = LruCache<String, CarIcon>(CACHED)
    private val loads = Semaphore(PARALLEL)
    private val accent = CarColor.createCustom(SONARA_PINK, SONARA_PINK)

    val placeholder: CarIcon by lazy { mark(R.drawable.ic_car_note) }

    fun mark(res: Int): CarIcon = CarIcon.Builder(IconCompat.createWithResource(context, res)).setTint(accent).build()

    /** The entry's mark or cover; null when it has neither. */
    suspend fun of(entry: CarEntry): CarIcon? {
        entry.markRes?.let { return mark(it) }
        val data = entry.cover ?: return null
        val key = (data as? ByteArray)?.contentHashCode()?.toString() ?: data.toString()
        cache.get(key)?.let { return it }
        val icon = loads.withPermit { withContext(Dispatchers.IO) { load(data) } } ?: return null
        cache.put(key, icon)
        return icon
    }

    suspend fun all(entries: List<CarEntry>): List<CarIcon?> = coroutineScope {
        entries.map { async { of(it) } }.awaitAll()
    }

    private suspend fun load(data: Any): CarIcon? = runCatching {
        val request = ImageRequest.Builder(context)
            .data(data)
            .size(COVER_PX)
            // The car draws a picture exactly as sent, so the corners are rounded here.
            .transformations(RoundedCornersTransformation(CORNER_PX))
            .allowHardware(false)
            .build()
        val bitmap = (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
            ?: return null
        CarIcon.Builder(IconCompat.createWithBitmap(bitmap)).build()
    }.getOrNull()

    private companion object {
        const val COVER_PX = 320
        const val CORNER_PX = 30f
        const val CACHED = 120
        const val PARALLEL = 6
    }
}
