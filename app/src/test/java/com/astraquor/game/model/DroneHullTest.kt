package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class DroneHullTest{
    @Test fun individualHullSurvivesSortieReset(){
        val s=GameState()
        assertTrue(s.mining.damage(0,300))
        assertEquals(600,s.mining.integrity[0])
        assertEquals(900,s.mining.integrity[1])
        s.mining.reset()
        assertEquals(600,s.mining.integrity[0])
        s.scout.damage(1000)
        assertEquals(3,s.scout.integrity.available)
        assertTrue(s.canLaunchScout)
        s.newGame()
        assertEquals(650,s.scout.integrity[0])
    }
    @Test fun noNegativeHull(){
        val r=DroneHull(4,1000)
        assertTrue(r.damage(1,5000));assertEquals(0,r[1]);assertEquals(3,r.available)
        assertFalse(r.damage(1,1));assertTrue(r.consumeChange())
    }
    @Test fun warehouseRepairOnlyWhenDockedAndNeverResurrects(){
        val s=GameState();val k=FighterWing.Kind.LIGHT;val i=CargoItem.ARMOR_PANEL.ordinal
        assertTrue(s.toggleFighters(k,2));s.fighters.damageFighter(s,0,600)
        s.warehouse[i]=1
        assertEquals(0,s.serviceHangar());assertEquals(k.maxHull-600,s.fighters.hull(k,0))
        s.fighters.recall(k);repeat(300){s.fighters.advance(s,.1f)}
        assertEquals(400,s.serviceHangar());assertEquals(k.maxHull-200,s.fighters.hull(k,0));assertEquals(0,s.warehouse[i])
        s.scout.damage(1000);s.warehouse[i]=1
        assertEquals(200,s.serviceHangar());assertEquals(k.maxHull,s.fighters.hull(k,0));assertEquals(0,s.scout.integrity[0]);assertEquals(0,s.warehouse[i])
        assertEquals(0,s.serviceHangar())
    }
    @Test fun warehouseProductionConsumesInputs(){
        val w=IntArray(CargoItem.values().size)
        w[CargoItem.STEEL.ordinal]=2;w[CargoItem.NICKEL_ALLOY.ordinal]=1
        assertTrue(HangarService.produce(w,CargoItem.ARMOR_PANEL))
        assertEquals(2,w[CargoItem.ARMOR_PANEL.ordinal]);assertEquals(0,w[CargoItem.STEEL.ordinal])
        assertFalse(HangarService.produce(w,CargoItem.ARMOR_PANEL))
        assertEquals(2,w[CargoItem.ARMOR_PANEL.ordinal])
    }
}
