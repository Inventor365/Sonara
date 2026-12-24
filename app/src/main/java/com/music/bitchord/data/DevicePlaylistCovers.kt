package com.music.bitchord.data

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File

/**
 * Covers the listener picked for playlists whose own cover isn't theirs to change: saved from
 * someone else, imported or downloaded. They live on this device only, keyed by `browseId`; the
 * account's own playlists get a real new cover instead, uploaded to YouTube Music.
 */
object DevicePlaylistCovers {
    private const val PREF_NAME = "device_playlist_covers"
    private const val KEY_MAP = "covers_json"
    private const val DIR_NAME = "playlist_covers"
    private const val MAX_DIM_PX = 1024

    @Volatile
    private var prefs: SharedPreferences? = null
    private val io = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _covers = MutableStateFlow<Map<String, String>>(emptyMap())
    val covers: StateFlow<Map<String, String>> = _covers.asStateFlow()

    fun ensureInit(context: Context) {
        if (prefs != null) return
        synchronized(this) {
            if (prefs != null) return
            val sp = context.applicationContext.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            prefs = sp
            _covers.value = load(sp)
        }
    }

    fun set(context: Context, browseId: String, thumbnailUrl: String) {
        ensureInit(context)
        val appContext = context.applicationContext
        val previous = _covers.value[browseId]
        persist(_covers.updateAndGet { it + (browseId to thumbnailUrl) })
        if (previous != null && previous != thumbnailUrl) {
            io.launch { deleteManagedFileIfLocal(appContext, previous) }
        }
    }

    fun saveFromGallery(context: Context, browseId: String, sourceUri: Uri) {
        ensureInit(context)
        val appContext = context.applicationContext
        io.launch {
            runCatching {
                val dir = File(appContext.filesDir, DIR_NAME).apply { mkdirs() }
                val safeName = browseId.replace(Regex("[^a-zA-Z0-9._-]"), "_") + "_" + System.currentTimeMillis() + ".jpg"
                val dest = File(dir, safeName)

                if (saveDownsampledJpeg(appContext, sourceUri, dest)) {
                    val fileUri = Uri.fromFile(dest).toString()
                    val previous = _covers.value[browseId]
                    persist(_covers.updateAndGet { it + (browseId to fileUri) })
                    if (previous != null && previous != fileUri) {
                        deleteManagedFileIfLocal(appContext, previous)
                    }
                }
            }
        }
    }

    fun clear(context: Context, browseId: String) {
        ensureInit(context)
        val appContext = context.applicationContext
        val previous = _covers.value[browseId]
        persist(_covers.updateAndGet { it - browseId })
        if (previous != null) {
            io.launch { deleteManagedFileIfLocal(appContext, previous) }
        }
    }

    private fun saveDownsampledJpeg(context: Context, sourceUri: Uri, dest: File): Boolean {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            BitmapFactory.decodeStream(input, null, bounds)
        } ?: return false
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return false

        var sample = 1
        while (bounds.outWidth / (sample * 2) >= MAX_DIM_PX || bounds.outHeight / (sample * 2) >= MAX_DIM_PX) {
            sample *= 2
        }
        val decoded = context.contentResolver.openInputStream(sourceUri)?.use { input ->
            BitmapFactory.decodeStream(input, null, BitmapFactory.Options().apply { inSampleSize = sample })
        } ?: return false

        val rotation = runCatching {
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                when (ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)

        val maxSide = maxOf(decoded.width, decoded.height)
        val scale = if (maxSide > MAX_DIM_PX) MAX_DIM_PX.toFloat() / maxSide else 1f
        val finalBitmap = if (rotation != 0f || scale < 1f) {
            val matrix = Matrix().apply {
                if (scale < 1f) postScale(scale, scale)
                if (rotation != 0f) postRotate(rotation)
            }
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true).also {
                if (it !== decoded) decoded.recycle()
            }
        } else {
            decoded
        }

        return try {
            dest.outputStream().use { out ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
        } finally {
            finalBitmap.recycle()
        }
    }

    private fun deleteManagedFileIfLocal(context: Context, uriString: String) {
        if (!uriString.startsWith("file://")) return
        runCatching {
            val path = Uri.parse(uriString).path ?: return
            val dir = File(context.filesDir, DIR_NAME).canonicalFile
            val file = File(path).canonicalFile
            if (file.parentFile == dir && file.exists()) {
                file.delete()
            }
        }
    }

    private fun load(sp: SharedPreferences): Map<String, String> {
        val raw = sp.getString(KEY_MAP, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            buildMap {
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = obj.optString(key)
                    if (value.isNotEmpty()) put(key, value)
                }
            }
        }.getOrDefault(emptyMap())
    }

    private fun persist(map: Map<String, String>) {
        val json = JSONObject(map).toString()
        prefs?.edit()?.putString(KEY_MAP, json)?.apply()
    }
}
