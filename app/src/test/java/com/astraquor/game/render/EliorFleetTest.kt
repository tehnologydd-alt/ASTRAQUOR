package com.astraquor.game.render
import org.junit.Assert.*
import org.junit.Test

class EliorFleetTest {
    @Test fun sixCurvedShipsWithVioletEnginesAndWhiteMarks(){
        val ships=EliorFleet.ships
        assertEquals(com.astraquor.game.model.Catalog.factions[3].classes,ships.map{it.name})
        assertTrue(ships.zipWithNext().all{it.first.radius<it.second.radius&&it.first.lengthMeters<it.second.lengthMeters})
        for(ship in ships){
            assertEquals(2,ship.nozzles.size)
            assertTrue(ship.nozzles.all{it.z<0f&&it.radius>0f})
            assertTrue(ship.faces.count{it.surface==VektarFleet.Surface.MARK}>100)
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.ELIOR_LIGHT})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.ELIOR_ENGINE})
            assertTrue(ship.faces.all{it.normal().len2()>.9f})
            assertTrue(ship.faces.count{it.surface==VektarFleet.Surface.ELIOR_HULL}>1000)
        }
    }
    @Test fun fourthRaceSelectedInTrial(){
        assertSame(EliorFleet.ships,RaceFleet.ships(3))
        val trial=FleetTrial();trial.start(3);trial.next();trial.restart()
        assertEquals(3,trial.snapshot()!!.faction)
        assertEquals(0,trial.snapshot()!!.index)
    }
}
