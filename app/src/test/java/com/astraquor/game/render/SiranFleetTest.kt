package com.astraquor.game.render
import org.junit.Assert.*
import org.junit.Test

class SiranFleetTest {
    @Test fun fleetHasDistinctMeshesAndBlueEmitters(){
        val ships=SiranFleet.ships
        assertEquals(6,ships.size)
        assertEquals(listOf("Дрон","Разведчик","Фрегат","Крейсер","Носитель","Линкор"),ships.map{it.name})
        assertEquals(6,ships.map{it.faces.size}.distinct().size)
        assertEquals(listOf(1,2,2,4,4,6),ships.map{it.nozzles.size})
        ships.forEach{ship->
            assertTrue(ship.radius.isFinite()&&ship.radius>0f)
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.SIRAN_LIGHT})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.SIRAN_ENGINE})
            assertFalse(ship.faces.any{it.surface==VektarFleet.Surface.ENGINE})
            assertTrue(ship.faces.all{it.normal().len2()>.9f})
        }
    }
    @Test fun trialKeepsRaceOnRestart(){
        val trial=FleetTrial();trial.start(1);trial.next();trial.restart()
        assertEquals(1,trial.snapshot()!!.faction)
        assertEquals(0,trial.snapshot()!!.index)
        trial.stop();trial.start()
        assertEquals(0,trial.snapshot()!!.faction)
    }
}
