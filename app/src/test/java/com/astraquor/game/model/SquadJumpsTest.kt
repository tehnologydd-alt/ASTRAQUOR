package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class SquadJumpsTest{
    private val source=GalaxyCatalog.systems.first{GalaxyCatalog.neighbours(it.name).size>=2}
    private val next=GalaxyCatalog.neighbours(source.name)[0]
    private val other=GalaxyCatalog.neighbours(source.name)[1]
    private fun candidate(id:Int,x:Double,due:Boolean=false,faction:Int=0,dest:String=next.name,
        wounded:Boolean=false,away:Boolean=false):SquadJumps.Candidate{
        val fit=NpcShipyard.commission(id,FleetHullKey(faction,false,3))
        val c=TrafficContact(id,"NPC",false,3,TrafficHull(320,200.0,80.0),TrafficPoint(x,30000.0,0.0),
            0f,0f,TrafficPhase.TRANSIT,-1,"","Патруль",loadout=fit,
            hullFraction=if(wounded).2f else 1f,withdrawing=away)
        return SquadJumps.Candidate(c,source.name,dest,80001,80001,due)
    }
    @Test fun onlyLiveMembersWithIdenticalAdjacentHopPrepareTogether(){
        val invalid=GalaxyCatalog.systems.first{it!=source&&!GalaxyCatalog.canJump(source.name,it.name)}
        val good=listOf(candidate(80001,0.0,true),candidate(80002,800.0))
        val plan=SquadJumps.prepare(good+listOf(
            candidate(80003,400.0,dest=other.name),
            candidate(80004,500.0,faction=1),
            candidate(80005,600.0,wounded=true),
            candidate(80006,700.0,away=true),
            candidate(80007,30000.0),
            candidate(80008,900.0,dest=invalid.name,due=true)))
        assertEquals(setOf(80001,80002),plan.keys)
        assertEquals(2,plan.values.map{it.slot}.distinct().size)
        assertTrue(plan.values.all{it.leaderId==80001})
        assertTrue(plan.getValue(80001).rally.distance(plan.getValue(80002).rally)>320.0)
        assertTrue(SquadJumps.prepare(good.map{it.copy(due=false)}).isEmpty())
        val a=SquadJumps.arrival(plan.getValue(80001),source,next)
        val b=SquadJumps.arrival(plan.getValue(80002),source,next)
        assertTrue(a.distance(b)>320.0)
        assertEquals(plan.getValue(80001).rally.distance(plan.getValue(80002).rally),a.distance(b),1e-8)
    }
    @Test fun gatherAndChargeAreRequiredAndTimeoutNeverTeleportsLaggingShip(){
        val plan=SquadJumps.prepare(listOf(candidate(80001,0.0,true),candidate(80002,800.0),candidate(80003,1300.0)))
        fun waiting(elapsed:Double,late:Boolean)=plan.map{(id,o)->
            SquadJumps.Waiting(id,if(late&&id==80003)o.rally+TrafficPoint(1000.0,0.0,0.0) else o.rally,o,elapsed)
        }
        assertNull(SquadJumps.release(waiting(SquadJumps.CHARGE_SECONDS-1,false)))
        assertNull(SquadJumps.release(waiting(SquadJumps.GATHER_LIMIT-1,true)))
        val all=SquadJumps.release(waiting(SquadJumps.CHARGE_SECONDS,false))!!
        assertEquals(plan.keys,all.together);assertTrue(all.alone.isEmpty())
        val timeout=SquadJumps.release(waiting(SquadJumps.GATHER_LIMIT,true))!!
        assertEquals(setOf(80001,80002),timeout.together)
        assertEquals(setOf(80003),timeout.alone)
        val survivor=SquadJumps.release(waiting(SquadJumps.GATHER_LIMIT,false).take(1))!!
        assertTrue(survivor.together.isEmpty());assertEquals(setOf(80001),survivor.alone)
    }
}
