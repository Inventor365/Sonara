package com.music.bitchord.car

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element

/** A tap on Android Auto's media card opens Sonara's player, whichever way the car asks for it. */
class CarPlayerRequestTest {
    @Test
    fun `every form of the car's request opens the player`() {
        assertTrue(asksForPlayer("androidx.car.app.media.action.SHOW_MEDIA_PLAYBACK"))
        assertTrue(asksForPlayer("MEDIA_SHOW_PLAYBACK_VIEW"))
        assertTrue(asksForPlayer("androidx.car.app.media.MEDIA_SHOW_PLAYBACK_VIEW"))
    }

    @Test
    fun `opening Sonara from the car's app bar stays on Home`() {
        assertFalse(asksForPlayer(null))
        assertFalse(asksForPlayer("android.intent.action.MAIN"))
        assertFalse(asksForPlayer("androidx.car.app.CarAppService"))
    }

    @Test
    fun `the car service declares the player request`() {
        val file = listOf("src/main/AndroidManifest.xml", "app/src/main/AndroidManifest.xml").map(::File).first(File::exists)
        val services = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file).getElementsByTagName("service")
        val car = (0 until services.length).map { services.item(it) as Element }
            .single { it.getAttribute("android:name") == ".car.SonaraCarAppService" }
        val actions = car.getElementsByTagName("action")
        assertTrue(
            (0 until actions.length).any {
                (actions.item(it) as Element).getAttribute("android:name") == "androidx.car.app.media.action.SHOW_MEDIA_PLAYBACK"
            },
        )
    }
}
