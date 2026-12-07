package com.example.timerapp.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FlipMotionTest {

    @Test
    fun gravityTopFlapEasing_acceleratesIntoCenterHinge() {
        val early = TopFlapGravityEasing.transform(0.25f)
        val mid = TopFlapGravityEasing.transform(0.50f)
        val late = TopFlapGravityEasing.transform(0.75f)
        assertTrue("Top flap should accelerate (gain speed toward hinge)", mid < 0.5f)
        assertTrue(early < mid && mid < late)
        assertEquals(0f, TopFlapGravityEasing.transform(0f), 0.0001f)
        assertEquals(1f, TopFlapGravityEasing.transform(1f), 0.0001f)
    }

    @Test
    fun bottomFlapDropEasing_snapsAndCushionsSmoothly() {
        val mid = BottomFlapDropEasing.transform(0.50f)
        assertTrue("Bottom flap should drop quickly and cushion to rest", mid > 0.5f)
        assertEquals(0f, BottomFlapDropEasing.transform(0f), 0.0001f)
        assertEquals(1f, BottomFlapDropEasing.transform(1f), 0.0001f)
    }

    @Test
    fun airDropEasing_isSmoothWithoutHarshEarlySpike() {
        val at15 = AirDropEasing.transform(0.15f)
        val at50 = AirDropEasing.transform(0.50f)
        assertTrue("AirDrop wave should ease gently instead of spiking >65% in first 15%", at15 < 0.65f)
        assertTrue(at50 > at15)
        assertEquals(0f, AirDropEasing.transform(0f), 0.0001f)
        assertEquals(1f, AirDropEasing.transform(1f), 0.0001f)
    }

    @Test
    fun airySlideEasing_progressesMonotonically() {
        val p1 = AirySlideEasing.transform(0.25f)
        val p2 = AirySlideEasing.transform(0.75f)
        assertTrue(p1 in 0f..p2 && p2 <= 1f)
        assertEquals(0f, AirySlideEasing.transform(0f), 0.0001f)
        assertEquals(1f, AirySlideEasing.transform(1f), 0.0001f)
    }
}
