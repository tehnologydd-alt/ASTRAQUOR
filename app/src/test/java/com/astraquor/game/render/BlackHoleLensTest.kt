package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class BlackHoleLensTest {
    @Test fun localPositiveImageBendsOutward(){
        val r=.12f
        assertTrue(BlackHoleLens.apparentAngle(r*.3f,r)>r*.3f)
        assertTrue(BlackHoleLens.apparentAngle(r*.7f,r)>r*.7f)
        assertTrue(BlackHoleLens.apparentAngle(r*1.4f,r)>r*1.4f)
        assertEquals(r*2.7f,BlackHoleLens.apparentAngle(r*2.7f,r),0f)
        assertEquals(.1f,BlackHoleLens.apparentAngle(.1f,0f),0f)
    }
    @Test fun finiteAtCentreAndContinuousAtEdge(){
        val r=.08f
        assertTrue(BlackHoleLens.apparentAngle(0f,r).isFinite())
        assertEquals(r*.79f,BlackHoleLens.apparentAngle(0f,r),.000001f)
        assertEquals(r*2.65f,BlackHoleLens.apparentAngle(r*2.6499f,r),.00002f)
    }
}
