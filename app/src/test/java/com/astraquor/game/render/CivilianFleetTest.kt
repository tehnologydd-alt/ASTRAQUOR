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
                assertTrue(ship.faces.size in 100..20000)
                assertTrue(ship.nozzles.size>=2)
                assertTrue(ship.radius.isFinite()&&ship.radius>0f)
                assertTrue(ship.longitudinalSpan>0f)
                assertTrue(ship.faces.all{it.normal().len2()>.9f})
            }
        }
    }
    @Test fun integratedCabinIsPartOfBowSurface(){
        for(r in listOf(0,1,3))for((c,ship) in CivilianFleet.ships(r).withIndex()){
            val surface=if(r==3)VektarFleet.Surface.ELIOR_GLASS else VektarFleet.Surface.GLASS
            val glass=ship.faces.filter{it.surface==surface}
            assertTrue(glass.size>=4)
            val h=floatArrayOf(.48f,.63f,.77f,.92f)[c]
            val l=floatArrayOf(3.8f,5.8f,8.0f,10.5f)[c]
            val metal=ship.faces.filter{it.surface!=surface}.flatMap{listOf(it.a,it.b,it.c)}.toHashSet()
            val vertices=glass.flatMap{listOf(it.a,it.b,it.c)}
            assertTrue(vertices.all{it.y in 0f..h&&it.z>l*.20f&&it.z<l*.48f})
            assertTrue(vertices.distinct().count{it in metal}>=4)
        }
    }
    @Test fun civilianTexturesAreIsolatedAndDeterministic(){
        for(r in 0..3)for(ship in CivilianFleet.ships(r)){
            val surfaces=ship.faces.map{it.surface}
            assertEquals(r<2,surfaces.any{CivilianArmor.applies(it)})
            if(r<2)assertTrue(surfaces.filter{CivilianArmor.applies(it)}.all{CivilianArmor.isSiran(it)==(r==1)})
        }
        val v=CivilianArmor.pixels(false);val s=CivilianArmor.pixels(true)
        assertEquals(CivilianArmor.SIZE*CivilianArmor.SIZE,v.size)
        assertFalse(v.contentEquals(s))
        assertTrue(v.all{(it and 255)>=140})
        assertTrue(s.all{(it and 255)>=140})
    }
    @Test fun originalCatalogueDimensionsPreserved(){
        val lengths=listOf(listOf(38,125,340,680),listOf(42,140,380,740),listOf(48,155,440,820),listOf(35,110,310,650))
        for(r in 0..3)assertEquals(lengths[r],CivilianFleet.ships(r).map{it.lengthMeters})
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
