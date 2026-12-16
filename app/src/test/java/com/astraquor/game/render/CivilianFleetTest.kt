package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class CivilianFleetTest{
    @Test fun completeDistinctCivilianCatalog(){
        val all=(0..3).flatMap{CivilianFleet.ships(it)}
        assertEquals(16,all.size)
        assertEquals(16,all.map{it.name}.distinct().size)
        assertEquals(16,all.map{it.faces}.distinct().size)
        for(r in 0..3){
            val ships=CivilianFleet.ships(r)
            assertEquals(4,ships.size)
            assertTrue(ships.zipWithNext().all{(a,b)->a.lengthMeters<b.lengthMeters})
            for(ship in ships){
                assertTrue(ship.hardpoints.isEmpty())
                assertTrue(ship.faces.size in 100..45000)
                assertTrue(ship.nozzles.size>=2)
                assertTrue(ship.radius.isFinite()&&ship.radius>0f)
                assertTrue(ship.longitudinalSpan>0f)
                assertTrue(ship.faces.all{it.normal().len2()>.9f})
            }
        }
    }
    @Test fun civilianMaterialsAndHullGeometryAreFinite(){
        for(r in 0..3)for(ship in CivilianFleet.ships(r)){
            assertTrue(ship.faces.any{VektarMetal.civilian(it.surface)})
            assertTrue(ship.faces.any{VektarMetal.civilianGlass(it.surface)})
            assertTrue(ship.faces.all{f->listOf(f.a,f.b,f.c).all{it.x.isFinite()&&it.y.isFinite()&&it.z.isFinite()}})
        }
    }
    @Test fun trialPreservesCivilianModeAndEndsAfterFour(){
        val trial=FleetTrial()
        trial.start(3,true)
        assertTrue(trial.snapshot()!!.civilian)
        repeat(3){trial.next()}
        assertEquals(3,trial.snapshot()!!.index)
        assertFalse(trial.snapshot()!!.finished)
        trial.next()
        assertTrue(trial.snapshot()!!.finished)
        trial.restart()
        assertEquals(0,trial.snapshot()!!.index)
        assertTrue(trial.snapshot()!!.civilian)
        trial.start(0)
        assertFalse(trial.snapshot()!!.civilian)
        repeat(5){trial.next()}
        assertEquals(5,trial.snapshot()!!.index)
    }
}
