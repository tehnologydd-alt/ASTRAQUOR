package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class StrategicDefenseTest{
    private fun ship(id:Int,faction:Int,model:Int=5,civilian:Boolean=false):TrafficContact{
        val fit=NpcShipyard.commission(id,FleetHullKey(faction,civilian,model))
        return TrafficContact(id,"NPC",civilian,model,TrafficHull(650,300.0,100.0),
            TrafficPoint(1000.0*id,0.0,0.0),0f,0f,TrafficPhase.TRANSIT,-1,"","Патруль",loadout=fit)
    }
    @Test fun onlyRealHostileRaidsCreateDefenceNeedAndIncomingCoverReducesIt(){
        val d=FactionDiplomacy()
        val intruder=ship(1,1)
        val civilian=ship(2,1,1,true)
        assertEquals(0.0,StrategicDefense.need(0,listOf(intruder),d,0.0),0.0)
        d.set(0,1,FactionRelation.WAR)
        val need=StrategicDefense.need(0,listOf(intruder),d,0.0)
        assertTrue(need>0)
        assertEquals(need,StrategicDefense.need(0,listOf(intruder,civilian),d,0.0),0.0)
        assertTrue(StrategicDefense.need(0,listOf(intruder,ship(3,0,3)),d,0.0)<need)
        assertEquals(0.0,StrategicDefense.need(0,listOf(intruder),d,100.0),0.0)
        assertEquals(0.0,StrategicDefense.need(0,listOf(intruder.copy(withdrawing=true)),d,0.0),0.0)
        assertTrue(StrategicDefense.priority(need,1)>StrategicDefense.priority(need,3))
        d.set(0,1,FactionRelation.TRUCE)
        assertEquals(0.0,StrategicDefense.need(0,listOf(intruder),d,0.0),0.0)
    }
}
