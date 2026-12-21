package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class FactionWarCombatTest{
    private fun contact(id:Int,faction:Int,at:Double,health:NpcMaintenance,civilian:Boolean=false,phase:TrafficPhase=TrafficPhase.TRANSIT):TrafficContact{
        val fit=health.fit
        return TrafficContact(id,"NPC "+id,civilian,fit.key.index,TrafficHull(120,50.0,30.0),
            TrafficPoint(at,0.0,0.0),0f,0f,phase,-1,"","Патруль",loadout=fit,
            hullFraction=health.hullFraction,armorPoints=health.armor,shieldPoints=health.shield)
    }
    @Test fun designatedSquadTargetWinsOverACloserEnemyButCannotExtendRange(){
        val d=FactionDiplomacy().apply{set(0,1,FactionRelation.WAR)}
        val war=FactionWarCombat(d)
        val attacker=NpcMaintenance(NpcShipyard.commission(82001,FleetHullKey(0,false,3)))
        val near=NpcMaintenance(NpcShipyard.commission(82002,FleetHullKey(1,false,3)))
        val primary=NpcMaintenance(NpcShipyard.commission(82003,FleetHullKey(1,false,3)))
        val hit=mutableSetOf<Int>()
        fun step(distance:Double){
            hit.clear()
            war.advance(1.0,"sector",{setOf("sector")},{
                listOf(contact(1,0,0.0,attacker).copy(tacticalTarget=3),
                    contact(2,1,700.0,near),contact(3,1,distance,primary))
            },{_,id,_->hit.add(id);false},{_,_->})
        }
        step(1500.0)
        assertTrue(3 in hit);assertFalse(2 in hit)
        step(20000.0)
        assertTrue(2 in hit);assertFalse(3 in hit)
    }
    @Test fun onlyActualEnemyWarshipsWithinRangeExchangeDamage(){
        val d=FactionDiplomacy()
        val war=FactionWarCombat(d)
        val a=NpcMaintenance(NpcShipyard.commission(82001,FleetHullKey(0,false,3)))
        val b=NpcMaintenance(NpcShipyard.commission(82002,FleetHullKey(1,false,3)))
        val c=NpcMaintenance(NpcShipyard.commission(82003,FleetHullKey(1,true,1)))
        val before=a.encode() to b.encode()
        val civilian=c.encode()
        var distance=1000.0
        var phase=TrafficPhase.TRANSIT
        var losses=0
        fun step(){
            war.advance(1.0,"sector",{setOf("sector")},{
                listOfNotNull(
                    if(a.alive)contact(1,0,0.0,a) else null,
                    if(b.alive)contact(2,1,distance,b,phase=phase) else null,
                    contact(3,1,500.0,c,civilian=true))
            },{_,id,n->when(id){1->a.damage(n);2->b.damage(n);else->c.damage(n)}},{_,_->losses++})
        }
        repeat(10){step()}
        assertEquals(before,a.encode() to b.encode())
        d.set(0,1,FactionRelation.WAR)
        distance=20_000.0;repeat(5){step()}
        assertEquals(before,a.encode() to b.encode())
        distance=1000.0;phase=TrafficPhase.SERVICE;repeat(5){step()}
        assertEquals(before,a.encode() to b.encode())
        phase=TrafficPhase.TRANSIT
        step()
        assertTrue(before!=(a.encode() to b.encode()))
        assertTrue(war.pulses("sector").isNotEmpty())
        repeat(2000){if(a.alive&&b.alive)step()}
        assertTrue(!a.alive||!b.alive)
        assertTrue(losses>0)
        assertEquals(civilian,c.encode())
        d.set(0,1,FactionRelation.TRUCE)
        val after=a.encode() to b.encode()
        repeat(20){step()}
        assertEquals(after,a.encode() to b.encode())
    }
}
