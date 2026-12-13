package com.meowl.was2up.main

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Test

class MascotDragTest {
    // 폭 1000인 화면에서 (400, 1200)~(600, 1400)이 제자리인 친구
    private val home = Rect(400f, 1200f, 600f, 1400f)

    @Test
    fun followsTheFingerInsideTheScreen() {
        assertEquals(Offset(-100f, -300f), clampToArea(Offset(-100f, -300f), home, 1000f))
    }

    @Test
    fun stopsAtTheScreenEdges() {
        assertEquals(Offset(-400f, -1200f), clampToArea(Offset(-900f, -2000f), home, 1000f))
        assertEquals(Offset(400f, 0f), clampToArea(Offset(900f, 500f), home, 1000f))
    }
}
