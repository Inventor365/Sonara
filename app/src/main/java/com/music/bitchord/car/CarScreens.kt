package com.music.bitchord.car

import androidx.car.app.Screen
import androidx.car.app.media.model.MediaPlaybackTemplate
import androidx.car.app.model.Action
import androidx.car.app.model.CarIcon
import androidx.car.app.model.GridItem
import androidx.car.app.model.GridSection
import androidx.car.app.model.Header
import androidx.car.app.model.ItemList
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.car.app.model.RowSection
import androidx.car.app.model.SearchTemplate
import androidx.car.app.model.Section
import androidx.car.app.model.SectionedItemTemplate
import androidx.car.app.model.Tab
import androidx.car.app.model.TabContents
import androidx.car.app.model.TabTemplate
import androidx.car.app.model.Template
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.util.UnstableApi
import com.music.bitchord.R
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.playback.PlaybackService
import com.music.bitchord.playback.SonaraCarFeed
import com.music.bitchord.sharedui.resources.Res
import com.music.bitchord.sharedui.resources.greetings_afternoon
import com.music.bitchord.sharedui.resources.greetings_evening
import com.music.bitchord.sharedui.resources.greetings_morning
import com.music.bitchord.sharedui.resources.greetings_night
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.getStringArray
import java.time.LocalTime

// ---- What every list is made of, so a song looks the same wherever it shows up ----

@UnstableApi
internal fun SonaraCar.row(entry: CarEntry, cover: CarIcon?): Row = Row.Builder()
    .setTitle(entry.title)
    .apply {
        entry.subtitle?.let { addText(it) }
        when {
            entry.markRes != null -> cover?.let { setImage(it, Row.IMAGE_TYPE_ICON) }
            cover != null -> setImage(cover, Row.IMAGE_TYPE_LARGE)
            entry.playable -> setImage(covers.placeholder, Row.IMAGE_TYPE_LARGE)
        }
        if (!entry.isMessage) {
            if (entry.browsable) setBrowsable(true)
            setOnClickListener { open(entry) }
        }
    }
    .build()

@UnstableApi
internal fun SonaraCar.tile(entry: CarEntry, cover: CarIcon?): GridItem = GridItem.Builder()
    .setTitle(entry.title)
    .apply { entry.subtitle?.let { setText(it) } }
    .setImage(cover ?: covers.placeholder, GridItem.IMAGE_TYPE_LARGE)
    .setOnClickListener { open(entry) }
    .build()

/**
 * A folder's rows as the car's sections: each run under one heading becomes a grid of big covers
 * when it is covers to open (playlists, albums, mixes), otherwise a list (songs, Library's rows).
 */
@UnstableApi
internal fun SonaraCar.sections(entries: List<CarEntry>, covers: List<CarIcon?>): List<Section<*>> {
    val runs = mutableListOf<Pair<String?, MutableList<Int>>>()
    entries.indices.forEach { index ->
        val heading = entries[index].group
        if (runs.isNotEmpty() && runs.last().first == heading) runs.last().second += index else runs += heading to mutableListOf(index)
    }
    return runs.map { (heading, indices) ->
        val grid = indices.all { entries[it].browsable && entries[it].wantsGrid && entries[it].markRes == null && covers[it] != null }
        if (grid) {
            GridSection.Builder()
                .setItemSize(GridSection.ITEM_SIZE_LARGE)
                .setTitle(heading)
                .setItems(indices.take(gridLimit).map { tile(entries[it], covers[it]) })
                .build()
        } else {
            RowSection.Builder()
                .setTitle(heading)
                .setItems(indices.take(listLimit).map { row(entries[it], covers[it]) })
                .build()
        }
    }
}

@UnstableApi
internal suspend fun SonaraCar.folderSections(parentId: String): List<Section<*>> {
    val entries = children(parentId)
    return sections(entries, covers.all(entries))
}

/** The phone's greeting for this hour, from the same lines. */
internal suspend fun SonaraCar.greeting(): String {
    val lines = when (LocalTime.now().hour) {
        in 5..11 -> Res.array.greetings_morning
        in 12..16 -> Res.array.greetings_afternoon
        in 17..21 -> Res.array.greetings_evening
        else -> Res.array.greetings_night
    }
    return runCatching { getStringArray(lines).random() }.getOrDefault(string(R.string.home))
}

/**
 * Home, Sonara's way: the greeting over Quick picks as big covers to play straight away, then the
 * home feed's mixes, playlists and albums under their own headings.
 */
@UnstableApi
internal suspend fun SonaraCar.homeSections(): List<Section<*>> = coroutineScope {
    val picksLoad = async { children(PlaybackService.MEDIA_QUICK_PICKS_ID) }
    val shelvesLoad = async { children(PlaybackService.MEDIA_HOME_SHELVES_ID) }
    val greeting = async { greeting() }
    val loaded = picksLoad.await()
    val picks = loaded.filter { it.playable && !it.browsable }.take(gridLimit)
    val shelves = shelvesLoad.await().filterNot { it.isMessage }
    val pickCovers = covers.all(picks)
    val shelfCovers = covers.all(shelves)
    buildList {
        if (picks.isNotEmpty()) {
            add(
                GridSection.Builder()
                    .setItemSize(GridSection.ITEM_SIZE_LARGE)
                    .setTitle(greeting.await())
                    .setItems(picks.mapIndexed { index, entry -> tile(entry, pickCovers[index]) })
                    .build(),
            )
        } else {
            // Nothing to play: the library's own word for why (offline, signed out).
            addAll(sections(loaded, covers.all(loaded)))
        }
        addAll(sections(shelves, shelfCovers))
    }
}

/** A list of sections as a browse screen, with search and the player as its round buttons. */
@UnstableApi
internal fun SonaraCar.browseTemplate(sections: List<Section<*>>?, header: Header? = null): Template {
    val template = SectionedItemTemplate.Builder()
    header?.let(template::setHeader)
    if (sections == null) return template.setLoading(true).build()
    sections.forEach(template::addSection)
    if (sections.isEmpty()) {
        template.addSection(RowSection.Builder().setNoItemsMessage(string(R.string.car_nothing_here)).build())
    }
    return template.addAction(searchButton()).addAction(playerButton()).build()
}

// ---- Home: four tabs, as Android Auto's own tab bar ----

/**
 * One tab's sections. Android Auto closes an app whose screen changes too often, so fresh data
 * waits in [latest] until the tab is picked again or the car comes back to it.
 */
@UnstableApi
private class CarTabPage(
    val id: String,
    val title: String,
    val iconRes: Int,
    private val app: SonaraCar,
    private val load: suspend () -> List<Section<*>>,
) {
    private var latest: List<Section<*>>? = null
    var shown: List<Section<*>>? = null
        private set
    private var loading: Job? = null

    fun reload(onFirstShown: () -> Unit) {
        if (loading?.isActive == true) return
        loading = app.scope.launch {
            val fresh = try {
                load()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                latest ?: emptyList()
            }
            latest = fresh
            if (shown == null) {
                shown = fresh
                onFirstShown()
            }
        }
    }

    fun catchUp() {
        latest?.let { shown = it }
    }
}

@UnstableApi
internal class CarHomeScreen(private val app: SonaraCar) : Screen(app.carContext) {
    private val tabs = listOf(
        CarTabPage("home", app.string(R.string.home), R.drawable.ic_car_home, app) { app.homeSections() },
        CarTabPage("recents", app.string(R.string.shelf_recents), R.drawable.ic_auto_tab_recent, app) {
            app.folderSections(PlaybackService.MEDIA_RECENTS_ID)
        },
        CarTabPage("explore", app.string(R.string.explore), R.drawable.ic_auto_row_explore, app) {
            app.folderSections(PlaybackService.MEDIA_EXPLORE_ID)
        },
        CarTabPage("library", app.string(R.string.library), R.drawable.ic_auto_tab_library, app) {
            app.folderSections(PlaybackService.MEDIA_MORE_ID)
        },
    )
    private var active = tabs.first()

    /** Set while a deeper screen covers this one: coming back is when tabs may take newer data. */
    private var covered = false

    private val callback = object : TabTemplate.TabCallback {
        override fun onTabSelected(tabContentId: String) = select(tabContentId)
    }

    init {
        lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    if (covered) tabs.forEach { it.catchUp() }
                    covered = false
                    // Every tab loads up front, so picking one shows it at once.
                    tabs.forEach { tab -> tab.reload { if (tab === active) invalidate() } }
                    invalidate()
                }

                override fun onStop(owner: LifecycleOwner) {
                    covered = screenManager.top !== this@CarHomeScreen
                }
            },
        )
    }

    override fun onGetTemplate(): Template {
        // Android Auto takes the first real screen after a loading one as a refresh, so the bar waits for Home.
        if (tabs.first().shown == null) return TabTemplate.Builder(callback).setLoading(true).build()
        // A tab picked before its rows arrive spins on its own, under the bar.
        val content = active.shown
        val template = TabTemplate.Builder(callback).setHeaderAction(Action.APP_ICON)
        tabs.forEach { tab ->
            template.addTab(
                Tab.Builder()
                    .setTitle(tab.title)
                    .setIcon(app.icon(tab.iconRes, tint = null))
                    .setContentId(tab.id)
                    .build(),
            )
        }
        return template
            .setTabContents(TabContents.Builder(app.browseTemplate(content)).build())
            .setActiveTabContentId(active.id)
            .build()
    }

    private fun select(id: String) {
        val next = tabs.firstOrNull { it.id == id } ?: return
        if (next === active) return
        active = next
        next.catchUp()
        next.reload { invalidate() }
        invalidate()
    }
}

// ---- A playlist, album, artist, mood or Library folder ----

@UnstableApi
internal class CarCollectionScreen(private val app: SonaraCar, private val entry: CarEntry) : Screen(app.carContext) {
    private var sections: List<Section<*>>? = null

    init {
        lifecycleScope.launch {
            sections = app.folderSections(entry.id)
            invalidate()
        }
    }

    override fun onGetTemplate(): Template = app.browseTemplate(
        sections,
        Header.Builder().setStartHeaderAction(Action.BACK).setTitle(entry.title).build(),
    )
}

// ---- Search ----

@UnstableApi
internal class CarSearchScreen(private val app: SonaraCar) : Screen(app.carContext) {
    private var query = ""
    private var results: List<Row>? = null
    private var searching = false
    private var pending: Job? = null

    private val callback = object : SearchTemplate.SearchCallback {
        override fun onSearchTextChanged(searchText: String) = search(searchText, delayMs = TYPING_PAUSE_MS)

        override fun onSearchSubmitted(searchText: String) = search(searchText, delayMs = 0L)
    }

    private fun search(text: String, delayMs: Long) {
        val asked = text.trim()
        if (asked == query && (searching || results != null)) return
        pending?.cancel()
        query = asked
        if (asked.length < MIN_QUERY) {
            results = null
            searching = false
            invalidate()
            return
        }
        pending = lifecycleScope.launch {
            delay(delayMs)
            searching = true
            invalidate()
            val found = app.search(asked).filterNot { it.isMessage }.take(app.listLimit)
            val covers = app.covers.all(found)
            results = found.mapIndexed { index, entry -> app.row(entry, covers[index]) }
            searching = false
            invalidate()
        }
    }

    override fun onGetTemplate(): Template {
        val template = SearchTemplate.Builder(callback)
            .setHeaderAction(Action.BACK)
            .setSearchHint(app.string(R.string.search_hint))
            .setShowKeyboardByDefault(results == null && !searching)
            .setInitialSearchText(query)
        if (searching) return template.setLoading(true).build()
        val list = ItemList.Builder()
        results?.forEach(list::addItem)
        if (results?.isEmpty() == true) list.setNoItemsMessage(app.string(R.string.car_nothing_here))
        return template.setItemList(list.build()).build()
    }

    private companion object {
        const val TYPING_PAUSE_MS = 700L
        const val MIN_QUERY = 2
    }
}

// ---- The player and its lyrics ----

/** Android Auto's own full-screen player, drawn from Sonara's session, with the lyrics a tap away. */
@UnstableApi
internal class CarNowPlayingScreen(private val app: SonaraCar) : Screen(app.carContext) {
    override fun onGetTemplate(): Template {
        val lyrics = Action.Builder()
            .setIcon(app.icon(R.drawable.ic_car_lyrics, tint = null))
            .setTitle(app.string(R.string.lyrics_tab))
            .setOnClickListener { app.push(CarLyricsScreen(app)) }
            .build()
        val header = Header.Builder()
            .setStartHeaderAction(Action.BACK)
            .addEndHeaderAction(lyrics)
            .build()
        return MediaPlaybackTemplate.Builder().setHeader(header).build()
    }
}

/**
 * The playing song's lyrics as a list: the line being sung carries Sonara's pink bars, and a tap on
 * a line takes the song there. Only the mark moves, which the car takes as a refresh; a new song
 * gets a fresh screen in this one's place, since Android Auto counts every new list it is sent.
 */
@UnstableApi
internal class CarLyricsScreen(private val app: SonaraCar) : Screen(app.carContext) {
    private var title: String? = null
    private var lines: List<com.music.bitchord.data.lyrics.LyricLine>? = null
    private var synced = false
    private var looked = false
    private var singing = -1
    private val singingMark: CarIcon by lazy { app.icon(R.drawable.ic_car_now) }

    init {
        lifecycleScope.launch {
            val browser = app.browser()
            val song = browser.currentMediaItem?.mediaId
            title = browser.mediaMetadata.title?.toString()
            val found = withTimeoutOrNull(LYRICS_WAIT_MS) { SonaraCarFeed.lyrics.first { it?.videoId == song } }
            lines = found?.lines?.filter { !it.isGap && it.text.isNotBlank() }?.take(app.listLimit)
            synced = found?.synced == true
            looked = true
            invalidate()
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (isActive) {
                    if (browser.currentMediaItem?.mediaId != song) {
                        app.replace(this@CarLyricsScreen, CarLyricsScreen(app))
                        return@repeatOnLifecycle
                    }
                    val now = if (synced) lineAt(browser.currentPosition) else -1
                    if (now != singing) {
                        singing = now
                        invalidate()
                    }
                    delay(if (browser.isPlaying) PLAYING_TICK_MS else PAUSED_TICK_MS)
                }
            }
        }
    }

    private fun lineAt(positionMs: Long): Int {
        val offset = AppSettings.lyricsOffsetMs.value
        return lines.orEmpty().indexOfLast { it.timeMs + offset <= positionMs }
    }

    override fun onGetTemplate(): Template {
        val header = Header.Builder()
            .setStartHeaderAction(Action.BACK)
            .setTitle(title ?: app.string(R.string.lyrics_tab))
            .build()
        if (!looked) return ListTemplate.Builder().setHeader(header).setLoading(true).build()
        val list = ItemList.Builder().setNoItemsMessage(app.string(R.string.car_no_lyrics))
        lines.orEmpty().forEachIndexed { index, line ->
            list.addItem(
                Row.Builder()
                    .setTitle(line.text)
                    .apply {
                        if (index == singing) setImage(singingMark, Row.IMAGE_TYPE_ICON)
                        if (synced) {
                            setOnClickListener {
                                lifecycleScope.launch {
                                    app.browser().seekTo((line.timeMs + AppSettings.lyricsOffsetMs.value).coerceAtLeast(0L))
                                }
                            }
                        }
                    }
                    .build(),
            )
        }
        return ListTemplate.Builder().setHeader(header).setSingleList(list.build()).build()
    }

    private companion object {
        const val LYRICS_WAIT_MS = 10_000L
        const val PLAYING_TICK_MS = 300L
        const val PAUSED_TICK_MS = 900L
    }
}
