package com.music.bitchord.desktop

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.io.RandomAccessFile
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.SocketChannel
import java.util.UUID

/**
 * Discord's local Rich Presence socket.
 *
 * The official way for a desktop application to set a presence, and the one
 * Android has no equivalent of: the Discord client, running on the same
 * machine, listens on a named pipe, and an application connects to it with
 * nothing but its own application id. No account token, no login, no
 * impersonation — the presence is attributed to the application and the client
 * already knows who is signed in.
 *
 * Framing is a 32-bit little-endian opcode, a 32-bit little-endian length, and
 * that many bytes of JSON.
 */
internal class DesktopDiscordIpc internal constructor(
    private val channel: SocketChannel?,
    private val pipe: RandomAccessFile?,
    override val label: String,
    private val answerTimeoutMs: Long = ANSWER_TIMEOUT_MS,
) : DiscordConnection {

    /** Only asked how much is waiting: a read on a Windows pipe can be neither timed nor cancelled. */
    private val waiting: FileInputStream? = pipe?.let { FileInputStream(it.fd) }

    init {
        channel?.configureBlocking(false)
    }

    companion object {
        private const val OP_HANDSHAKE = 0
        private const val OP_FRAME = 1
        private const val OP_CLOSE = 2
        private const val OP_PING = 3
        private const val OP_PONG = 4

        /** How long Discord gets to answer. A card's first cover art takes it a second or two. */
        private const val ANSWER_TIMEOUT_MS = 5_000L
        private const val POLL_MS = 10L

        /**
         * Connects to the first Discord that answers.
         *
         * Discord numbers its sockets 0-9 so several clients — stable, PTB,
         * canary — can run at once, and sandboxed builds put theirs inside
         * their own runtime directory rather than at the top of it.
         */
        fun connect(applicationId: String): DesktopDiscordIpc? {
            for (candidate in candidates()) {
                val ipc = runCatching { open(candidate) }.getOrNull() ?: continue
                val ready = runCatching {
                    ipc.handshake(applicationId)
                }.getOrDefault(false)
                if (ready) return ipc
                ipc.close()
            }
            return null
        }

        private fun open(path: String): DesktopDiscordIpc =
            if (DesktopPlatform.isWindows) {
                DesktopDiscordIpc(null, RandomAccessFile(path, "rw"), path)
            } else {
                val socket = SocketChannel.open(StandardProtocolFamily.UNIX)
                socket.connect(UnixDomainSocketAddress.of(path))
                DesktopDiscordIpc(socket, null, path)
            }

        private fun candidates(): List<String> {
            if (DesktopPlatform.isWindows) {
                return (0..9).map { """\\.\pipe\discord-ipc-$it""" }
            }
            val roots = listOfNotNull(
                System.getenv("XDG_RUNTIME_DIR"),
                System.getenv("TMPDIR"),
                "/tmp",
            ).distinct()
            // Flatpak and Snap builds keep their socket a level down.
            val nested = listOf("", "app/com.discordapp.Discord", "snap.discord", ".flatpak/dev.vencord.Vesktop/xdg-run")
            return roots.flatMap { root ->
                nested.flatMap { sub ->
                    val dir = if (sub.isEmpty()) root else "$root/$sub"
                    (0..9).map { "$dir/discord-ipc-$it" }
                }
            }.filter { File(it).exists() || DesktopPlatform.isWindows }
        }
    }

    internal fun handshake(applicationId: String): Boolean {
        send(OP_HANDSHAKE, """{"v":1,"client_id":"$applicationId"}""")
        return read(deadline())?.opcode == OP_FRAME
    }

    /** The SET_ACTIVITY payload, as its own function so a test can read it. */
    internal fun activityPayload(activity: JsonObject?, nonce: String = UUID.randomUUID().toString()): String = buildString {
        append("""{"cmd":"SET_ACTIVITY","args":{"pid":""")
        append(ProcessHandle.current().pid())
        append(""","activity":""")
        append(activity?.let { Json.encodeToString(JsonObject.serializer(), it) } ?: "null")
        append("""},"nonce":"$nonce"}""")
    }

    /**
     * Publishes an activity, or takes the presence down when given null.
     *
     * The answer is read because a refused card is otherwise indistinguishable from a shown one.
     * A refusal is logged rather than thrown: the connection is fine, and sending it again would
     * only be refused again.
     */
    override fun setActivity(activity: JsonObject?) {
        val nonce = UUID.randomUUID().toString()
        send(OP_FRAME, activityPayload(activity, nonce))
        val answer = await { it.opcode == OP_FRAME && nonce in it.body }
        if (answer == null) {
            DesktopTrackLog.log("discord: no answer to the presence yet")
        } else if ("\"evt\":\"ERROR\"" in answer.body) {
            DesktopTrackLog.log("discord: presence refused: ${answer.body.take(300)}")
        }
    }

    override fun ping(): Boolean {
        val nonce = UUID.randomUUID().toString()
        send(OP_PING, """{"nonce":"$nonce"}""")
        return await { it.opcode == OP_PONG && nonce in it.body } != null
    }

    private class Frame(val opcode: Int, val body: String)

    private fun deadline() = System.nanoTime() + answerTimeoutMs * 1_000_000

    /** Reads until [wanted] turns up, answering pings on the way; null when it did not in time. */
    private fun await(wanted: (Frame) -> Boolean): Frame? {
        val deadline = deadline()
        while (true) {
            val frame = read(deadline) ?: return null
            when {
                wanted(frame) -> return frame
                frame.opcode == OP_PING -> send(OP_PONG, frame.body)
                frame.opcode == OP_CLOSE -> throw IOException("Discord closed it: ${frame.body.take(200)}")
            }
        }
    }

    private fun send(opcode: Int, payload: String) {
        val frame = ByteBuffer.wrap(discordFrame(opcode, payload))
        frame.position(frame.limit())
        frame.flip()
        if (channel != null) {
            while (frame.hasRemaining()) channel.write(frame)
        } else {
            pipe!!.write(frame.array())
        }
    }

    /** The next frame, or null when none has started by [deadline]. */
    private fun read(deadline: Long): Frame? {
        val header = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        if (!fill(header, deadline)) return null
        header.flip()
        val opcode = header.int
        val length = header.int
        if (length < 0 || length > 1 shl 20) throw IOException("bad frame length $length")
        val body = ByteBuffer.allocate(length)
        if (length > 0 && !fill(body, deadline())) throw IOException("cut off mid-frame")
        return Frame(opcode, String(body.array(), Charsets.UTF_8))
    }

    /** Fills [buffer]; false when nothing at all came by [deadline]. */
    private fun fill(buffer: ByteBuffer, deadline: Long): Boolean {
        while (buffer.hasRemaining()) {
            val got = if (channel != null) channel.read(buffer) else readWaiting(buffer)
            if (got < 0) throw IOException("closed by Discord")
            if (got > 0) continue
            if (System.nanoTime() >= deadline) {
                if (buffer.position() == 0) return false
                throw IOException("cut off mid-frame")
            }
            Thread.sleep(POLL_MS)
        }
        return true
    }

    private fun readWaiting(buffer: ByteBuffer): Int {
        val ready = minOf(waiting!!.available(), buffer.remaining())
        if (ready <= 0) return 0
        val bytes = ByteArray(ready)
        val got = pipe!!.read(bytes)
        if (got > 0) buffer.put(bytes, 0, got)
        return got
    }

    override fun close() {
        runCatching { send(OP_CLOSE, "{}") }
        runCatching { channel?.close() }
        runCatching { pipe?.close() }
    }
}

/**
 * One framed message: a little-endian opcode, a little-endian length, and the
 * JSON. Discord drops the connection on a frame it cannot parse, with nothing
 * said about why, so the byte order is worth pinning down in a test.
 */
internal fun discordFrame(opcode: Int, payload: String): ByteArray {
    val body = payload.toByteArray(Charsets.UTF_8)
    return ByteBuffer.allocate(8 + body.size)
        .order(ByteOrder.LITTLE_ENDIAN)
        .putInt(opcode)
        .putInt(body.size)
        .put(body)
        .array()
}
