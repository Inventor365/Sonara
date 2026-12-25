package com.music.bitchord.data

/**
 * The part of Android's native crash report (a "tombstone") that says what
 * crashed: the signal, the abort message, and the crashing thread's calls.
 *
 * Android hands an app its own tombstones as a protocol buffer. Only the few
 * fields below are read; registers, memory, open files and system log lines
 * are skipped, so none of them can end up in a pasted log. Field numbers are
 * from AOSP's system/core/debuggerd/proto/tombstone.proto.
 */
object NativeCrashReport {

    /** [bytes] as short text, or null when it is not a tombstone. */
    fun summarise(bytes: ByteArray): String? = runCatching { read(bytes) }.getOrNull()

    private fun read(bytes: ByteArray): String? {
        var crashedThread = 0L
        var signal = ""
        var abort = ""
        val causes = mutableListOf<String>()
        val threads = mutableMapOf<Long, Slice>()
        Slice(bytes, 0, bytes.size).fields { field, number, body ->
            when (field) {
                6 -> crashedThread = number
                10 -> body?.let { signal = signal(it) }
                14 -> body?.let { abort = it.text() }
                15 -> body?.fields { f, _, b -> if (f == 1 && b != null) causes += b.text() }
                16 -> body?.let { entry ->
                    var id = 0L
                    var thread: Slice? = null
                    entry.fields { f, n, b -> if (f == 1) id = n else if (f == 2) thread = b }
                    thread?.let { threads[id] = it }
                }
            }
        }
        if (signal.isEmpty() && threads.isEmpty()) return null
        return buildString {
            append(signal.ifEmpty { "unknown signal" })
            if (abort.isNotBlank()) append("\n  abort: ").append(abort.take(MAX_TEXT))
            causes.take(2).forEach { append("\n  cause: ").append(it.take(MAX_TEXT)) }
            threads[crashedThread]?.let { append(thread(it)) }
        }
    }

    private fun signal(body: Slice): String {
        var name = ""
        var code = ""
        var hasAddress = false
        var address = 0L
        body.fields { field, number, text ->
            when (field) {
                2 -> name = text?.text().orEmpty()
                4 -> code = text?.text().orEmpty()
                8 -> hasAddress = number != 0L
                9 -> address = number
            }
        }
        return "$name $code".trim() + if (hasAddress) " at 0x${java.lang.Long.toHexString(address)}" else ""
    }

    private fun thread(body: Slice): String {
        var name = ""
        val frames = mutableListOf<String>()
        body.fields { field, _, value ->
            when (field) {
                2 -> name = value?.text().orEmpty()
                4 -> value?.let { frames += frame(it) }
            }
        }
        return buildString {
            append("\n  thread: ").append(name)
            frames.take(MAX_FRAMES).forEachIndexed { index, frame -> append("\n  #").append(index).append(' ').append(frame) }
            if (frames.size > MAX_FRAMES) append("\n  … ${frames.size - MAX_FRAMES} more")
        }
    }

    private fun frame(body: Slice): String {
        var pc = 0L
        var function = ""
        var offset = 0L
        var file = ""
        body.fields { field, number, value ->
            when (field) {
                1 -> pc = number
                4 -> function = value?.text().orEmpty()
                5 -> offset = number
                6 -> file = value?.text().orEmpty()
            }
        }
        // The folder an app is installed in is random and says nothing.
        val library = file.substringAfterLast('/')
        return "${java.lang.Long.toHexString(pc)} $library" + if (function.isEmpty()) "" else " ($function+$offset)"
    }

    /** One message inside the report. */
    private class Slice(val bytes: ByteArray, val from: Int, val to: Int) {
        fun text() = String(bytes, from, to - from, Charsets.UTF_8)

        /** Calls [each] with every field's number, and its value: a number, or a body. */
        fun fields(each: (field: Int, number: Long, body: Slice?) -> Unit) {
            var at = from
            fun varint(): Long {
                var value = 0L
                var shift = 0
                while (true) {
                    require(at < to && shift < 64) { "truncated" }
                    val byte = bytes[at++].toInt()
                    value = value or ((byte and 0x7F).toLong() shl shift)
                    if (byte and 0x80 == 0) return value
                    shift += 7
                }
            }
            while (at < to) {
                val tag = varint()
                val field = (tag ushr 3).toInt()
                when ((tag and 7).toInt()) {
                    0 -> each(field, varint(), null)
                    1 -> at += 8
                    2 -> {
                        val size = varint()
                        require(size in 0..(to - at).toLong()) { "truncated" }
                        val start = at
                        at += size.toInt()
                        each(field, 0L, Slice(bytes, start, at))
                    }
                    5 -> at += 4
                    else -> error("not a tombstone")
                }
            }
        }
    }

    private const val MAX_FRAMES = 32
    private const val MAX_TEXT = 400
}
