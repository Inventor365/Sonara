package com.music.bitchord.data.spotify

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ImportLedgerTest {
    @Test
    fun entriesSurviveTheRoundTrip() {
        val entries = listOf(
            ImportLedger.Entry(ImportLedger.Service.APPLE_MUSIC, "VLPLx", "Road trip", 42, "https://img/a.jpg", 10L),
            ImportLedger.Entry(ImportLedger.Service.AMAZON_MUSIC, "local:playlist:7", "Gym", 12, null, 5L),
        )
        assertEquals(entries, ImportLedger.decode(ImportLedger.encode(entries)))
        assertNull(ImportLedger.decode(ImportLedger.encode(entries))[1].cover)
    }

    @Test
    fun unknownServicesAndJunkAreDropped() {
        val raw = """[{"service":"TIDAL","browseId":"x","title":"t","songs":1,"at":1},
            {"service":"SPOTIFY","browseId":"","title":"t","songs":1,"at":1},
            {"service":"SPOTIFY","browseId":"VLok","title":"ok","songs":3,"at":2}]"""
        val decoded = ImportLedger.decode(raw)
        assertEquals(listOf("VLok"), decoded.map { it.browseId })
        assertTrue(ImportLedger.decode("not json").isEmpty())
        assertTrue(ImportLedger.decode(null).isEmpty())
    }
}
