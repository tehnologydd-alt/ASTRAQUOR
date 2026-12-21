package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class CombatManeuversTest{
    private fun ship(id:Int,model:Int,faction:Int,x:Double):TrafficContact{
        val fit=NpcShipyard.commission(id,FleetHullKey(faction,false,model))
        val len=when(fit.size){ShipSizeClass.S->35;ShipSizeClass.M->125;ShipSizeClass.L->320;ShipSizeClass.XL->650}
        return TrafficContact(id,"NPC",false,model,TrafficHull(len,len*.6,len*.3),TrafficPoint(x,0.0,0.0),
            0f,0f,TrafficPhase.TRANSIT,-1,"","Патруль",loadout=fit)
    }
    @Test fun retreatThresholdUsesRealHullAndDefences(){
        val c=ship(80001,3,0,0.0)
        assertFalse(CombatManeuvers.mustWithdraw(c))
        assertTrue(CombatManeuvers.mustWithdraw(c.copy(hullFraction=.34f)))
        assertTrue(CombatManeuvers.mustWithdraw(c.copy(hullFraction=.50f,armorPoints=0,shieldPoints=0)))
        assertFalse(CombatManeuvers.mustWithdraw(c.copy(hullFraction=.7f,armorPoints=0,shieldPoints=0)))
        val h=NpcMaintenance(c.loadout!!)
        assertTrue(CombatManeuvers.ready(h))
        h.damage(h.shield+h.armor*100+1)
        assertFalse(CombatManeuvers.ready(h))
    }
    @Test fun maneuverDoesNotReactToUnseenEnemyAndKeepsSpeedLimit(){
        val c=ship(80001,1,0,0.0)
        val near=ship(81000,3,1,2000.0)
        val far=near.copy(position=TrafficPoint(100000.0,0.0,0.0))
        val order=SquadTactics.plan("S",listOf(c),listOf(near)).getValue(c.id)
        assertEquals(order,CombatManeuvers.maneuver(c,far,order))
        val result=CombatManeuvers.maneuver(c,near,order)
        assertEquals(order.target,result.target)
        assertEquals(order.speed,result.speed,0.0)
        assertTrue(kotlin.math.abs(result.waypoint.z)>0)
        val next=SquadTactics.step(c.position,result,.1)
        assertTrue(next.distance(c.position)<=c.loadout!!.cruiseSpeed*.1+1e-6)
    }
    @Test fun fixedEscapeWaypointMovesAwayFromHostile(){
        val c=ship(80001,3,0,0.0)
        val foe=ship(81001,2,1,2000.0)
        val escape=CombatManeuvers.escape(c,foe)
        assertTrue(escape.x<0)
        assertTrue(escape.distance(foe.position)>=6500.0+2000.0)
    }
}
