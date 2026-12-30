package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class HyperspaceTransitTest{
    private fun enter(a:HyperspaceTransit){
        repeat(19){a.advance(.1f,true)}
        assertEquals(HyperspaceTransit.Phase.ENTRY,a.phase)
        repeat(19){a.advance(.1f,true)}
        assertEquals(HyperspaceTransit.Phase.TUNNEL,a.phase)
    }
    @Test fun departureWaitsAndAccelerates(){
        val a=HyperspaceTransit()
        repeat(50){a.advance(.1f,false)}
        assertEquals(HyperspaceTransit.Phase.CHARGE,a.phase)
        assertEquals(0f,a.charge,0f)
        repeat(19){a.advance(.1f,true)}
        assertEquals(HyperspaceTransit.Phase.ENTRY,a.phase)
        val start=a.flightSpeed
        repeat(9){a.advance(.1f,true)}
        assertTrue(a.flightSpeed>start)
        assertTrue(a.travel>0f)
    }
    @Test fun waitsForDestinationButPlasmaDoesNotLockControls(){
        val a=HyperspaceTransit();enter(a)
        repeat(100){a.advance(.1f,false)}
        assertEquals(HyperspaceTransit.Phase.TUNNEL,a.phase)
        a.advance(.1f,true)
        assertEquals(HyperspaceTransit.Phase.EXIT,a.phase)
        assertFalse(a.cinematic)
        assertEquals(0f,a.exit,0f)
        repeat(34){a.advance(.1f,true)}
        assertEquals(HyperspaceTransit.Phase.DONE,a.phase)
    }
    @Test fun trackingMovesFromRearToSideAndBack(){
        val a=HyperspaceTransit();enter(a)
        repeat(36){a.advance(.1f,false)}
        assertTrue(a.cameraYaw>40f)
        repeat(40){a.advance(.1f,false)}
        assertEquals(0f,a.cameraYaw,.2f)
    }
    @Test fun largeFrameCannotSkipCharge(){
        val a=HyperspaceTransit()
        a.advance(60f,true);a.advance(Float.NaN,true)
        assertEquals(HyperspaceTransit.Phase.CHARGE,a.phase)
        assertTrue(a.seconds<=.1f)
    }
}
