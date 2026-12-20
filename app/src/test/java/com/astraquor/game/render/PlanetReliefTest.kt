package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class PlanetReliefTest {
    @Test fun iceFaultIsAnIncisedChannelNotARaisedWave(){
        fun height(d:Float)=PlanetRelief.ice(0f,PlanetRelief.channelTrough(d),PlanetRelief.channelCore(d))
        assertTrue(height(0f)<height(.05f))
        assertTrue(height(.05f)<height(.12f))
        assertTrue(height(.12f)<height(.18f))
        assertEquals(height(.18f),height(.5f),.00001f)
        assertTrue(height(.5f)-height(0f)>.16f)
        var previous=height(0f)
        for(i in 1..200){
            val h=height(i*.001f)
            assertTrue(h>=previous-.000001f)
            previous=h
        }
    }

    @Test fun volcanicFloorAndCraterRimsFollowVisibleGeology(){
        val flat=PlanetRelief.volcanic(0f,0f,0f,0f)
        assertTrue(PlanetRelief.volcanic(0f,0f,1f,1f)<flat)
        assertTrue(PlanetRelief.airless(0f,-.16f)<PlanetRelief.airless(0f,0f))
        assertTrue(PlanetRelief.airless(0f,.07f)>PlanetRelief.airless(0f,0f))
    }

    @Test fun liquidOceanIsFlatAndLandFollowsMountainField(){
        val coast=PlanetRelief.terrestrial(0f,0f)
        assertEquals(coast,PlanetRelief.terrestrial(-.3f,1f),.00001f)
        assertEquals(0f,PlanetRelief.mountain(-.01f,.9f),.00001f)
        assertTrue(PlanetRelief.terrestrial(.2f,1f)>PlanetRelief.terrestrial(.2f,0f))
        assertEquals(.5f,PlanetRelief.GAS_HEIGHT,0f)
    }
}
