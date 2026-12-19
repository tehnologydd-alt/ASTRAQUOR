package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class SectorTrafficTest{
    @Test fun standardSizeBoundaries(){
        assertEquals(listOf(ShipSizeClass.S,ShipSizeClass.S,ShipSizeClass.M,ShipSizeClass.M,ShipSizeClass.L,ShipSizeClass.L,ShipSizeClass.XL),
            listOf(1,50,51,180,181,400,401).map{ShipSizeClass.forLength(it)})
        assertEquals(ShipSizeClass.XL,ShipSizeClass.forLength(950))
        assertTrue(ShipSizeClass.S.internal&&ShipSizeClass.M.internal)
        assertFalse(ShipSizeClass.L.internal||ShipSizeClass.XL.internal)
    }
    @Test fun berthRequiresPhysicalClearanceAndCorrectClass(){
        val p=TrafficPoint(0.0,0.0,0.0)
        val direction=TrafficPoint(0.0,0.0,-1.0)
        val port=TrafficPort(0,1,ShipSizeClass.M,p,direction,p-direction*1400.0,p+direction*1400.0,160.0,80.0,240.0)
        assertTrue(port.accepts(TrafficHull(150,60.0,40.0)))
        assertFalse(port.accepts(TrafficHull(150,155.0,40.0)))
        assertFalse(port.accepts(TrafficHull(150,60.0,75.0)))
        assertFalse(port.accepts(TrafficHull(50,40.0,20.0)))
        assertFalse(port.accepts(TrafficHull(181,60.0,40.0)))
    }
    @Test fun neutralContactNeverAcquiresCombatTarget(){
        val neutral=TargetMark(3000,.5f,.5f,.15f,.15f,1f,neutral=true)
        assertTrue(neutral.nonHostile)
        assertNull(Targeting.hit(listOf(neutral),.5f,.5f))
        assertEquals(neutral,Targeting.inspect(listOf(neutral),.5f,.5f))
    }
}
