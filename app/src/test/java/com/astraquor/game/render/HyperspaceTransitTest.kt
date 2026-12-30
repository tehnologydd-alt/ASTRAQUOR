package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class HyperspaceTransitTest{
    @Test fun waitsForBothTimeAndDestination(){
        val a=HyperspaceTransit()
        repeat(60){a.advance(.1f,true)}
        assertEquals(HyperspaceTransit.Phase.TUNNEL,a.phase)
        repeat(60){a.advance(.1f,false)}
        assertEquals(HyperspaceTransit.Phase.TUNNEL,a.phase)
        a.advance(.1f,true)
        assertEquals(HyperspaceTransit.Phase.EXIT,a.phase)
        assertEquals(0f,a.exit,0f)
        repeat(20){a.advance(.1f,true)}
        assertEquals(HyperspaceTransit.Phase.DONE,a.phase)
    }
    @Test fun pauseOrLargeFrameDoesNotSkipTunnel(){
        val a=HyperspaceTransit()
        a.advance(60f,true)
        assertEquals(HyperspaceTransit.Phase.TUNNEL,a.phase)
        assertTrue(a.seconds<=.1f)
        a.advance(Float.NaN,true)
        assertTrue(a.seconds.isFinite())
    }
}
