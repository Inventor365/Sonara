package com.music.bitchord.auth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sign-in check that refused every account in 2.1.7: a @handle is not an address. */
class ChosenAccountTest {

    @Test
    fun aHandleFromTheAccountMenuIsAccepted() {
        assertTrue(isSameChosenAccount("@alex", "alex@gmail.com"))
        assertTrue(isSameChosenAccount("@MusicLover365", "musiclover365@gmail.com"))
    }

    @Test
    fun noPickOrNoAnswerIsAccepted() {
        assertTrue(isSameChosenAccount("someone@gmail.com", null))
        assertTrue(isSameChosenAccount("", "someone@gmail.com"))
    }

    @Test
    fun theSameAddressIsAcceptedInAnyCase() {
        assertTrue(isSameChosenAccount("Alex.Rivera7@gmail.com", "alex.rivera7@gmail.com"))
    }

    @Test
    fun anotherAddressIsRefused() {
        assertFalse(isSameChosenAccount("someoneelse@gmail.com", "alex.rivera7@gmail.com"))
    }
}
