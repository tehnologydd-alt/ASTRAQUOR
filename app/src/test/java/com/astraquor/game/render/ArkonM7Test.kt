package com.astraquor.game.render
import org.junit.Assert.*
import org.junit.Test

class ArkonM7Test{
    @Test fun independentFlagshipGeometry(){
        val s=ArkonM7.ship
        assertEquals("АРКОН-М7",s.name)
        assertEquals(950,s.lengthMeters)
        assertEquals(3,s.nozzles.size)
        assertEquals(9,s.hardpoints.size)
        assertEquals(9,s.hardpoints.map{it.id}.distinct().size)
        assertTrue(s.nozzles.all{it.z<0&&it.radius>0})
        assertTrue(s.faces.all{it.normal().len2()>.9f})
        assertTrue(s.faces.any{it.surface==VektarFleet.Surface.MARK})
        assertTrue(s.faces.any{it.surface==VektarFleet.Surface.ARKON_BLUE})
        assertTrue(s.faces.any{it.surface==VektarFleet.Surface.ARKON_AMBER})
        for(i in 0..3){assertEquals(6,RaceFleet.ships(i).size);assertTrue(RaceFleet.ships(i).none{it===s})}
    }
    @Test fun dedicatedArmor(){
        assertEquals(1024*1024,ArkonArmor.pixels.size)
        assertTrue(ArkonArmor.pixels.any{it ushr 24<70})
        assertTrue(ArkonArmor.pixels.any{it ushr 24>190})
        assertFalse(ArkonArmor.applies(VektarFleet.Surface.MARK))
    }
}
