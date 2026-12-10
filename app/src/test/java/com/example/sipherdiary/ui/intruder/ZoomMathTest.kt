package com.example.sipherdiary.ui.intruder
import org.junit.Assert.assertEquals
import org.junit.Test

class ZoomMathTest {

    private val eps = 0.001f

    @Test
    fun scale_isClampedBetweenOneAndFour() {
        assertEquals(1f, ZoomMath.clampScale(0.5f), eps)   // dicubit terlalu kecil
        assertEquals(1f, ZoomMath.clampScale(1f), eps)
        assertEquals(2.3f, ZoomMath.clampScale(2.3f), eps)
        assertEquals(4f, ZoomMath.clampScale(10f), eps)    // dicubit terlalu besar
    }

    @Test
    fun maxOffset_growsWithZoom_andIsZeroAtOneX() {
        assertEquals(0f, ZoomMath.maxOffset(containerSize = 1000f, scale = 1f), eps)
        assertEquals(500f, ZoomMath.maxOffset(containerSize = 1000f, scale = 2f), eps)
        assertEquals(1500f, ZoomMath.maxOffset(containerSize = 1000f, scale = 4f), eps)
        assertEquals(0f, ZoomMath.maxOffset(containerSize = 1000f, scale = 0.5f), eps) // skala aneh tetap aman
    }

    @Test
    fun offset_isClampedSoPhotoEdgeStaysOnScreen() {
        assertEquals(500f, ZoomMath.clampOffset(800f, containerSize = 1000f, scale = 2f), eps)
        assertEquals(-500f, ZoomMath.clampOffset(-800f, containerSize = 1000f, scale = 2f), eps)
        assertEquals(200f, ZoomMath.clampOffset(200f, containerSize = 1000f, scale = 2f), eps)
        assertEquals(0f, ZoomMath.clampOffset(300f, containerSize = 1000f, scale = 1f), eps) // 1× tidak bisa digeser
    }

    @Test
    fun doubleTap_togglesBetweenOneXAndTwoPointFiveX() {
        assertEquals(2.5f, ZoomMath.doubleTapTarget(1f), eps)
        assertEquals(1f, ZoomMath.doubleTapTarget(2.5f), eps)
        assertEquals(1f, ZoomMath.doubleTapTarget(3.7f), eps)
    }
}
