package com.meowl.was2up.friend

import org.junit.Assert.assertEquals
import org.junit.Test

class HopPoseTest {
    @Test
    fun startsAndEndsOnTheGround() {
        assertEquals(0f, hopPose(0f).lift, 0.001f)
        assertEquals(0f, hopPose(1f).lift, 0.001f)
    }

    @Test
    fun reachesTheTopInTheMiddle() {
        assertEquals(1f, hopPose(0.46f).lift, 0.001f)
    }
}
