package com.music.bitchord

import com.music.bitchord.data.NativeCrashReport
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NativeCrashReportTest {

    private class Message {
        private val out = ByteArrayOutputStream()
        val bytes: ByteArray get() = out.toByteArray()

        private fun varint(value: Long) {
            var left = value
            while (left and 0x7FL.inv() != 0L) {
                out.write(((left and 0x7F) or 0x80).toInt())
                left = left ushr 7
            }
            out.write(left.toInt())
        }

        fun number(field: Int, value: Long) = apply { varint(field * 8L); varint(value) }
        fun bytes(field: Int, value: ByteArray) = apply { varint(field * 8L + 2); varint(value.size.toLong()); out.write(value) }
        fun text(field: Int, value: String) = bytes(field, value.toByteArray())
    }

    private fun frame(pc: Long, function: String, offset: Long, file: String) =
        Message().number(1, pc).number(2, -1L).text(4, function).number(5, offset).text(6, file).bytes

    private fun thread(id: Long, name: String, vararg frames: ByteArray) = Message().number(1, id)
        .bytes(2, Message().number(1, id).text(2, name).also { m -> frames.forEach { m.bytes(4, it) } }.bytes).bytes

    private val report = Message()
        .number(5, 100).number(6, 102)
        .bytes(10, Message().number(1, 11).text(2, "SIGSEGV").text(4, "SEGV_MAPERR").number(8, 1).number(9, 0x74a12e20acL).bytes)
        .text(14, "stale Global")
        .bytes(16, thread(101, "main", frame(1, "idle", 0, "/system/lib64/libc.so")))
        .bytes(
            16,
            thread(
                102, "ExoPlayer:Playb",
                frame(0x1f0, "memcpy", 232, "/apex/com.android.runtime/lib64/bionic/libc.so"),
                frame(0x2a, "", 0, "/data/app/~~x==/com.music.bitchord-y==/base.apk!libquickjs.so"),
            ),
        )
        .bytes(18, Message().text(1, "private system log").bytes)
        .bytes

    @Test
    fun `names the signal and the crashing thread's calls, and nothing else`() {
        assertEquals(
            "SIGSEGV SEGV_MAPERR at 0x74a12e20ac\n" +
                "  abort: stale Global\n" +
                "  thread: ExoPlayer:Playb\n" +
                "  #0 1f0 libc.so (memcpy+232)\n" +
                "  #1 2a base.apk!libquickjs.so",
            NativeCrashReport.summarise(report),
        )
    }

    @Test
    fun `a cut-off or foreign report is not read`() {
        assertNull(NativeCrashReport.summarise(report.copyOf(report.size - 3)))
        assertNull(NativeCrashReport.summarise("not a tombstone".toByteArray()))
        assertNull(NativeCrashReport.summarise(ByteArray(0)))
    }
}
