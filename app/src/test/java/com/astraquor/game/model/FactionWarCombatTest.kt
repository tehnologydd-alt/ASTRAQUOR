package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class FactionWarCombatTest{
    private fun contact(id:Int,faction:Int,at:Double,health:NpcMaintenance,civilian:Boolean=false,phase:TrafficPhase=TrafficPhase.TRANSIT):TrafficContact{
        val fit=health.fit
        return TrafficContact(id,"NPC "+id,civilian,fit.key.index,TrafficHull(120,50.0,30.0),
            TrafficPoint(at,0.0,0.0),0f,0f,phase,-1,"","Патруль",loadout=fit,
            hullFraction=health.hullFraction,armorPoints=health.armor,shieldPoints=health.shield,missileMask=health.missileMask)
    }
    @Test fun designatedSquadTargetWinsOverACloserEnemyButCannotExtendRange(){
        val d=FactionDiplomacy().apply{set(0,1,FactionRelation.WAR)}
        val war=FactionWarCombat(d)
        val attacker=NpcMaintenance(NpcShipyard.commission(82001,FleetHullKey(0,false,3)))
        val near=NpcMaintenance(NpcShipyard.commission(82002,FleetHullKey(1,false,3)))
        val primary=NpcMaintenance(NpcShipyard.commission(82003,FleetHullKey(1,false,3)))
        val hit=mutableSetOf<Int>()
        fun step(distance:Double){
            hit.clear();war.reset()
            repeat(16){war.advance(.5,"sector",{setOf("sector")},{
                listOf(contact(1,0,0.0,attacker).copy(tacticalTarget=3),
                    contact(2,1,900.0,near).copy(loadout=near.fit.copy(weapons=emptyMap())),
                    contact(3,1,distance,primary).copy(loadout=primary.fit.copy(weapons=emptyMap())))
            },{_,id,_->hit.add(id);false},{_,_->})}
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
        var visual=false
        repeat(12){if(a.alive&&b.alive){step();visual=visual||war.pulses("sector").isNotEmpty()}}
        assertTrue(before!=(a.encode() to b.encode()))
        assertTrue(visual)
        repeat(2000){if(a.alive&&b.alive)step()}
        assertTrue(!a.alive||!b.alive)
        assertTrue(losses>0)
        assertEquals(civilian,c.encode())
        d.set(0,1,FactionRelation.TRUCE)
        val after=a.encode() to b.encode()
        repeat(20){step()}
        assertEquals(after,a.encode() to b.encode())
    }
    @Test fun finiteMissilesFlyAndCannotFireAgainAfterReloadWithoutSupply(){
        val d=FactionDiplomacy().apply{set(0,1,FactionRelation.WAR)}
        val war=FactionWarCombat(d)
        val a=NpcMaintenance(NpcShipyard.commission(82005,FleetHullKey(0,false,5)))
        val b=NpcMaintenance(NpcShipyard.commission(82006,FleetHullKey(1,false,5)))
        val total=a.missilesRemaining
        assertTrue(total in 1..4)
        var launches=0;var hits=0;var rendered=false
        repeat(140){
            war.advance(.5,"sector",{setOf("sector")},{
                listOf(contact(1,0,0.0,a).copy(loadout=a.fit.copy(weapons=emptyMap())),
                    contact(2,1,3000.0,b).copy(loadout=b.fit.copy(weapons=emptyMap())))
            },{_,id,_->if(id==2)hits++;false},{_,_->},launch={_,id,cell->
                if(id==1)a.launchMissile(cell)?.also{launches++} else null
            })
            rendered=rendered||war.projectiles("sector").isNotEmpty()
        }
        assertEquals(total,launches)
        assertEquals(0,a.missilesRemaining)
        assertTrue(rendered);assertTrue(hits>0)
        val old=NpcMaintenance(a.fit)
        assertTrue(old.restore(a.encode().split(',').take(11).joinToString(",")))
        assertEquals(total,old.missilesRemaining)
        val loaded=NpcMaintenance(a.fit)
        assertTrue(loaded.restore(a.encode()));assertEquals(0,loaded.missilesRemaining)
        val market=StationEconomy()
        val station=0
        val steel=market.quantity(station,CargoItem.STEEL)
        assertTrue(market.take(station,CargoItem.STEEL,steel))
        loaded.rearm(station,market)
        assertEquals(0,loaded.missilesRemaining)
        assertTrue(market.put(station,CargoItem.STEEL,100))
        val chips=market.quantity(station,CargoItem.CHIP)
        loaded.rearm(station,market)
        assertEquals(total,loaded.missilesRemaining)
        assertTrue(market.quantity(station,CargoItem.STEEL)<100)
        assertTrue(market.quantity(station,CargoItem.CHIP)<chips)
        val stored=loaded.encode()
        loaded.rearm(station,market);assertEquals(stored,loaded.encode())
    }
    @Test fun peaceCancelsInFlightProjectiles(){
        val d=FactionDiplomacy().apply{set(0,1,FactionRelation.WAR)}
        val war=FactionWarCombat(d)
        val a=NpcMaintenance(NpcShipyard.commission(82005,FleetHullKey(0,false,5)))
        val b=NpcMaintenance(NpcShipyard.commission(82006,FleetHullKey(1,false,5)))
        var hits=0
        fun step()=war.advance(.5,"sector",{setOf("sector")},{
            listOf(contact(1,0,0.0,a).copy(loadout=a.fit.copy(weapons=emptyMap())),
                contact(2,1,3500.0,b).copy(loadout=b.fit.copy(weapons=emptyMap())))
        },{_,_,_->hits++;false},{_,_->},launch={_,id,cell->if(id==1)a.launchMissile(cell) else null})
        repeat(20){if(war.projectiles("sector").isEmpty())step()}
        assertTrue(war.projectiles("sector").isNotEmpty())
        d.set(0,1,FactionRelation.TRUCE)
        repeat(20){step()}
        assertTrue(war.projectiles("sector").isEmpty())
        assertEquals(0,hits)
    }
}
