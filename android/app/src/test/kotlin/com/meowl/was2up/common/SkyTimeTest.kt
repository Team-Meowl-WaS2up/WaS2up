package com.meowl.was2up.common

import com.meowl.was2up.common.ui.forest.SkyTime
import com.meowl.was2up.common.ui.forest.skyAt
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalTime

class SkyTimeTest {
    @Test
    fun skyChangesAtSevenSixteenAndNineteen() {
        assertEquals(SkyTime.NIGHT, skyAt(LocalTime.of(6, 59)))
        assertEquals(SkyTime.DAY, skyAt(LocalTime.of(7, 0)))
        assertEquals(SkyTime.DAY, skyAt(LocalTime.of(15, 59)))
        assertEquals(SkyTime.SUNSET, skyAt(LocalTime.of(16, 0)))
        assertEquals(SkyTime.SUNSET, skyAt(LocalTime.of(18, 59)))
        assertEquals(SkyTime.NIGHT, skyAt(LocalTime.of(19, 0)))
        assertEquals(SkyTime.NIGHT, skyAt(LocalTime.MIDNIGHT))
    }
}
