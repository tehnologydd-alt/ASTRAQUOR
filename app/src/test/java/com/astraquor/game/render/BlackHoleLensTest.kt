package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class BlackHoleLensTest {
    @Test fun localPositiveImageBendsOutward(){
        val r=.12f
        assertTrue(BlackHoleLens.apparentAngle(r*.3f,r)>r*.3f)
        assertTrue(BlackHoleLens.apparentAngle(r*.7f,r)>r*.7f)
        assertEquals(r*1.4f,BlackHoleLens.apparentAngle(r*1.4f,r),0f)
        assertEquals(.1f,BlackHoleLens.apparentAngle(.1f,0f),0f)
    }
    @Test fun finiteAtCentreAndContinuousAtEdge(){
        val r=.08f
        assertTrue(BlackHoleLens.apparentAngle(0f,r).isFinite())
        assertEquals(r*.34f,BlackHoleLens.apparentAngle(0f,r),.000001f)
        assertEquals(r*1.35f,BlackHoleLens.apparentAngle(r*1.3499f,r),.00002f)
    }
}
