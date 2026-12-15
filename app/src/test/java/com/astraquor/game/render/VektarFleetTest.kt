package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class VektarFleetTest {
    @Test fun sixDistinctMeshClasses(){
        val ships=VektarFleet.ships
        assertEquals(6,ships.size)
        assertEquals(6,ships.map{it.name}.distinct().size)
        assertEquals(6,ships.map{it.faces.size}.distinct().size)
        assertTrue(ships.zipWithNext().all{it.first.lengthMeters<it.second.lengthMeters})
        ships.forEach{ship->
            assertTrue(ship.faces.size in 100..6000)
            assertTrue(ship.radius.isFinite()&&ship.radius>0f)
            assertTrue(ship.faces.all{it.normal().len2()>.9f})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.RED})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.ENGINE})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.MARK})
        }
    }
}
