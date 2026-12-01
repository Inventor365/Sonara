package com.music.bitchord.auth

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The sign-in check that refused every account in 2.1.7: a @handle is not an address. */
class ChosenAccountTest {

    @Test
    fun aHandleFromTheAccountMenuIsAccepted() {
        assertTrue(isSameChosenAccount("@pranav", "pranav@gmail.com"))
        assertTrue(isSameChosenAccount("@Inventor365", "pranavinventor365@gmail.com"))
    }

    @Test
    fun noPickOrNoAnswerIsAccepted() {
        assertTrue(isSameChosenAccount("someone@gmail.com", null))
        assertTrue(isSameChosenAccount("", "someone@gmail.com"))
    }

    @Test
    fun theSameAddressIsAcceptedInAnyCase() {
        assertTrue(isSameChosenAccount("Pranav.Tehlan7@gmail.com", "pranav.tehlan7@gmail.com"))
    }

    @Test
    fun anotherAddressIsRefused() {
        assertFalse(isSameChosenAccount("inventoanotheralt@gmail.com", "pranav.tehlan7@gmail.com"))
    }
}
