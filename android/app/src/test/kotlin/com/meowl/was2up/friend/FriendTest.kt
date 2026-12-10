package com.meowl.was2up.friend

import org.junit.Assert.assertEquals
import org.junit.Test

class FriendTest {
    @Test
    fun savedKeyRestoresFriendAndUnknownKeyFallsBackToCat() {
        assertEquals(Friend.FROG, Friend.fromKey("frog"))
        assertEquals(Friend.CAT, Friend.fromKey(null))
        assertEquals(Friend.CAT, Friend.fromKey("dragon"))
    }

    @Test
    fun nextWrapsAround() {
        assertEquals(Friend.OWL, Friend.CAT.next())
        assertEquals(Friend.CAT, Friend.MUSHROOM.next())
    }

    @Test
    fun sameUserAlwaysGetsSameFace() {
        assertEquals(Friend.forUser(3), Friend.forUser(12))
        assertEquals(Friend.CAT, Friend.forUser(0))
    }
}
