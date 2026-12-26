package com.music.bitchord.desktop

import com.music.bitchord.data.discord.DiscordApplication
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.IOException
import java.net.StandardProtocolFamily
import java.net.UnixDomainSocketAddress
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.channels.ServerSocketChannel
import java.nio.channels.SocketChannel
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The conversation with Discord, against a stand-in on a real socket. */
class DesktopDiscordPipeTest {
    private val song = buildJsonObject { put("details", "A song") }

    private fun withDiscord(server: (SocketChannel) -> Unit, client: (DesktopDiscordIpc) -> Unit) {
        val directory = Files.createTempDirectory("dc")
        val address = UnixDomainSocketAddress.of(directory.resolve("s"))
        ServerSocketChannel.open(StandardProtocolFamily.UNIX).use { listener ->
            listener.bind(address)
            val worker = thread(isDaemon = true) { runCatching { listener.accept().use(server) } }
            val ipc = DesktopDiscordIpc(SocketChannel.open(StandardProtocolFamily.UNIX).apply { connect(address) }, null, "test", 400)
            client(ipc)
            ipc.close()
            worker.join(2_000)
        }
        directory.toFile().deleteRecursively()
    }

    private fun SocketChannel.next(): Pair<Int, String> {
        val header = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN)
        while (header.hasRemaining()) if (read(header) < 0) throw IOException("gone")
        header.flip()
        val opcode = header.int
        val body = ByteBuffer.allocate(header.int)
        while (body.hasRemaining()) if (read(body) < 0) throw IOException("gone")
        return opcode to String(body.array())
    }

    private fun SocketChannel.say(opcode: Int, body: String) { write(ByteBuffer.wrap(discordFrame(opcode, body))) }

    @Test
    fun `a refused card keeps the connection`() = withDiscord({ discord ->
        repeat(2) {
            val nonce = discord.next().second.substringAfterLast("\"nonce\":")
            discord.say(1, """{"evt":"ERROR","data":{"code":4000},"nonce":$nonce""")
        }
        val (opcode, body) = discord.next()
        assertEquals(3, opcode)
        discord.say(4, body)
    }) { ipc ->
        ipc.setActivity(song)
        ipc.setActivity(song)
        assertTrue(ipc.ping())
    }

    @Test
    fun `Discord's own ping is answered while waiting`() {
        val heard = CopyOnWriteArrayList<Pair<Int, String>>()
        withDiscord({ discord ->
            val (_, body) = discord.next()
            discord.say(3, "{\"theirs\":1}")
            heard += discord.next()
            discord.say(4, body)
        }) { ipc -> assertTrue(ipc.ping()) }
        assertEquals(listOf(4 to "{\"theirs\":1}"), heard.toList())
    }

    @Test
    fun `a Discord that stops answering does not hang the caller`() = withDiscord({ Thread.sleep(1_500) }) { ipc ->
        assertFalse(ipc.ping())
    }

    @Test
    fun `a Discord that quits is noticed`() = withDiscord({ it.next() }) { ipc ->
        assertFailsWith<IOException> { ipc.ping() }
    }

    /** `BITCHORD_LIVE_DISCORD=1` runs it against the Discord open on this machine, then clears up. */
    @Test
    fun `the Discord on this machine takes a card`() {
        if (System.getenv("BITCHORD_LIVE_DISCORD") != "1") return
        val local = DesktopDiscordLocal(log = ::println) { DesktopDiscordIpc.connect(DiscordApplication.ID) }
        assertTrue(local.show(buildJsonObject { put("type", 2); put("name", "Sonara"); put("details", discordText("X")!!) }))
        assertTrue(local.check("settings"))
        assertTrue(local.show(buildJsonObject { put("type", 2); put("name", "Sonara"); put("details", discordText("a".repeat(300))!!) }))
        local.clear()
        assertTrue(local.check("end"))
        println("LIVE OK")
    }
}
