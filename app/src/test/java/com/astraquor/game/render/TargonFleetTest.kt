package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class TargonFleetTest {
    @Test fun sixIndustrialClassesWithCompleteMarksAndAftEngines(){
        val ships=TargonFleet.ships
        assertEquals(listOf("Штурмовик","Канонерка","Эсминец","Корвет","Крейсер","Линкор"),ships.map{it.name})
        assertEquals(listOf(2,2,3,4,4,6),ships.map{it.nozzles.size})
        assertTrue(ships.zipWithNext().all{it.first.lengthMeters<it.second.lengthMeters&&it.first.radius<it.second.radius})
        ships.forEach{ship->
            assertEquals(TargonInsignia.triangles.size,ship.faces.count{it.surface==VektarFleet.Surface.MARK})
            assertTrue(ship.nozzles.all{it.z<0f&&it.radius>0f})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.TARGON_ENGINE})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.TARGON_OCHRE})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.FASTENER})
            assertFalse(ship.faces.any{it.surface==VektarFleet.Surface.ENGINE||it.surface==VektarFleet.Surface.SIRAN_ENGINE})
            assertTrue(ship.faces.all{it.normal().len2()>.9f})
        }
    }
    @Test fun trialRetainsTargonSelection(){
        val t=FleetTrial();t.start(2);t.next();t.restart()
        assertEquals(2,t.snapshot()!!.faction)
        assertEquals(0,t.snapshot()!!.index)
        assertSame(TargonFleet.ships,RaceFleet.ships(2))
        assertFalse(RaceFleet.supported(3))
    }
}
