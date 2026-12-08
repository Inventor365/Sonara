package com.music.bitchord.data.spotify

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Every playlist brought in from another service, and from which one: what the Library's
 * Imported tab counts (songs and playlists per service, as Mochy's does) and lists.
 *
 * Written when an import finishes ([PlaylistImport]); nothing is guessed about playlists
 * imported before this record existed. An entry whose playlist has since been deleted is left
 * here and dropped where it is shown, which knows what the library still holds.
 */
object ImportLedger {
    /** Where an import came from; the names are stored, so they must not change. */
    enum class Service { SPOTIFY, APPLE_MUSIC, AMAZON_MUSIC }

    data class Entry(
        val service: Service,
        val browseId: String,
        val title: String,
        val songs: Int,
        val cover: String?,
        val atMs: Long,
    )

    private const val PREFS = "import_ledger"
    private const val KEY = "entries"
    private var prefs: SharedPreferences? = null
    private val _entries = MutableStateFlow<List<Entry>>(emptyList())

    /** Newest first. */
    val entries: StateFlow<List<Entry>> = _entries.asStateFlow()

    fun init(context: Context) {
        val p = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        _entries.value = decode(p.getString(KEY, null))
    }

    /** Records a finished import; a second import into the same playlist replaces the first. */
    @Synchronized
    fun record(service: Service, browseId: String, title: String, songs: Int, cover: String?, atMs: Long = System.currentTimeMillis()) {
        val next = listOf(Entry(service, browseId, title, songs, cover, atMs)) +
            _entries.value.filterNot { it.browseId == browseId }
        _entries.value = next
        prefs?.edit()?.putString(KEY, encode(next))?.apply()
    }

    internal fun encode(entries: List<Entry>): String = JSONArray().apply {
        entries.forEach { e ->
            put(
                JSONObject()
                    .put("service", e.service.name)
                    .put("browseId", e.browseId)
                    .put("title", e.title)
                    .put("songs", e.songs)
                    .put("cover", e.cover ?: JSONObject.NULL)
                    .put("at", e.atMs),
            )
        }
    }.toString()

    internal fun decode(raw: String?): List<Entry> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                val service = runCatching { Service.valueOf(o.getString("service")) }.getOrNull() ?: return@mapNotNull null
                Entry(
                    service = service,
                    browseId = o.optString("browseId").ifBlank { return@mapNotNull null },
                    title = o.optString("title"),
                    songs = o.optInt("songs"),
                    cover = o.optString("cover").takeIf { it.isNotBlank() && !o.isNull("cover") },
                    atMs = o.optLong("at"),
                )
            }
        }.getOrDefault(emptyList())
    }
}
