package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class SquadTacticsTest{
    private fun ship(id:Int,model:Int,faction:Int,x:Double,z:Double=0.0,
        civilian:Boolean=false,phase:TrafficPhase=TrafficPhase.TRANSIT):TrafficContact{
        val fit=NpcShipyard.commission(id,FleetHullKey(faction,civilian,model))
        val len=when(fit.size){ShipSizeClass.S->35;ShipSizeClass.M->125;ShipSizeClass.L->320;ShipSizeClass.XL->650}
        return TrafficContact(id,"NPC $id",civilian,model,TrafficHull(len,len*.6,len*.3),
            TrafficPoint(x,0.0,z),0f,0f,phase,-1,"","Патруль",loadout=fit)
    }

    @Test fun sharedLeaderTargetAndSeparatedSlotsUseActualHulls(){
        val scout=ship(80001,0,0,-550.0)
        val interceptor=ship(80002,1,0,600.0)
        val escort=ship(80003,3,0,-900.0,-400.0)
        val flagship=ship(80004,5,0,0.0)
        val enemy=ship(81001,3,1,0.0,2600.0)
        val civilian=ship(71001,1,1,0.0,100.0,true)
        val docked=ship(81002,3,1,0.0,200.0,phase=TrafficPhase.SERVICE)
        val group=listOf(scout,interceptor,escort,flagship)
        val plan=SquadTactics.plan("Сектор",group,listOf(enemy,civilian,docked))
        assertEquals(group.map{it.id}.toSet(),plan.keys)
        assertTrue(plan.values.all{it.leaderId==flagship.id&&it.size==4&&it.target==enemy.id})
        assertEquals(SquadRole.SCOUT,plan.getValue(scout.id).role)
        assertEquals(SquadRole.INTERCEPTOR,plan.getValue(interceptor.id).role)
        assertEquals(SquadRole.ESCORT,plan.getValue(escort.id).role)
        assertEquals(SquadRole.LINE,plan.getValue(flagship.id).role)
        assertEquals(4,plan.values.map{it.waypoint}.distinct().size)
        assertTrue(plan.getValue(flagship.id).speed<=group.minOf{it.loadout!!.cruiseSpeed}.toDouble())
        for(c in group){
            val order=plan.getValue(c.id)
            val next=SquadTactics.step(c.position,order,.1)
            assertTrue(next.distance(c.position)<=c.loadout!!.cruiseSpeed*.1+1e-6)
        }
    }

    @Test fun reportOutsideAllScannersDoesNotBecomeAFiringTarget(){
        val a=ship(80001,0,0,0.0)
        val b=ship(80002,3,0,600.0)
        val distant=ship(80003,3,1,25000.0)
        val plan=SquadTactics.plan("Сектор",listOf(a,b),listOf(distant))
        assertTrue(plan.values.all{it.target==null&&it.targetFaction==1})
        assertTrue(plan.getValue(b.id).waypoint.distance(distant.position)<b.position.distance(distant.position))
    }

    @Test fun squadronsNeverDuplicateHullsOrMixFactionsAndDistantShips(){
        val near=(0..7).map{ship(80000+it,3,0,it*400.0)}
        val far=ship(80020,3,0,100000.0)
        val allied=ship(80030,3,1,200.0)
        val all=near+far+allied
        val plan=SquadTactics.plan("Сектор",all,emptyList())
        assertEquals(all.size,plan.size)
        assertTrue(plan.values.all{it.size in 1..SquadTactics.MAX_MEMBERS})
        assertEquals(1,plan.getValue(far.id).size)
        assertEquals(1,plan.getValue(allied.id).size)
        assertTrue(near.all{plan.getValue(it.id).size==4})
        assertEquals(2,near.map{plan.getValue(it.id).squadId}.distinct().size)
        val survivors=all.filter{it.id!=plan.getValue(near.first().id).leaderId}
        val reorganised=SquadTactics.plan("Сектор",survivors,emptyList())
        assertEquals(survivors.map{it.id}.toSet(),reorganised.keys)
        assertTrue(reorganised.values.all{it.leaderId in reorganised.keys})
    }

    @Test fun commanderSlowsDownForSeparatedWing(){
        val flagship=ship(80004,5,0,0.0)
        val escort=ship(80003,3,0,12000.0)
        val plan=SquadTactics.plan("Сектор",listOf(flagship,escort),emptyList())
        assertEquals(flagship.id,plan.getValue(escort.id).leaderId)
        assertTrue(plan.getValue(flagship.id).speed<escort.loadout!!.cruiseSpeed*.5)
    }
}
