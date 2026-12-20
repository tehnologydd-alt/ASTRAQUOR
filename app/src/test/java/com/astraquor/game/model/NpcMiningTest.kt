package com.astraquor.game.model

import com.astraquor.game.render.AltairTraffic
import com.astraquor.game.render.StationPortLayout
import org.junit.Assert.*
import org.junit.Test

class NpcMiningTest{
    @Test fun finiteOreFitsHoldAndIsConservedThroughDelivery(){
        val d=Deposit(0,"test",0.0,0.0,0.0,intArrayOf(4,10,0,0,0,0))
        val m=IntArray(CargoItem.values().size)
        val c=FleetCargo(6_000L,10_000L,true)
        assertEquals(6,NpcMining.take(d,m,c,40))
        assertEquals(4,m[0]);assertEquals(2,m[1])
        assertEquals(0,d.remaining[0]);assertEquals(8,d.remaining[1])
        assertFalse(NpcMining.canExtract(d,m,c))
        assertEquals(0,NpcMining.take(d,m,c,40))
        val market=StationEconomy()
        val old=market.quantity(1,CargoItem.IRON_ORE)
        val cash=market.balance(1)
        assertEquals(6_000L,market.unload(1,m))
        assertEquals(old+4,market.quantity(1,CargoItem.IRON_ORE))
        assertEquals(cash,market.balance(1))
        assertEquals(0,m.sum())
        val small=FleetCargo(20_000L,700L,true)
        assertEquals(2,NpcMining.take(d,m,small,40))
        assertEquals(6,d.remaining[1])
        assertFalse(NpcMining.canExtract(d,m,small))
    }
    @Test fun allFactionsHaveMiningFitsAndTargonPortsAcceptBoth(){
        for(f in 0..3)for(i in 4..5){
            val bp=FleetBlueprints.get(f,true,i)
            assertTrue(bp.key.mining&&bp.cargo.freight)
            val heads=if(i==4)2 else 4
            assertEquals(heads,bp.miningHeads)
            assertEquals(if(i==4)180_000L else 720_000L,bp.cargo.massKg)
            val recipe=ShipyardProduction.recipe(NpcShipyard.commission(5000,bp.key))
            assertEquals(heads,recipe.total[CargoItem.DRILL])
            assertEquals(0,bp.missileCells)
            if(f==2){
                val hull=AltairTraffic.hull(AltairTraffic.ship(true,i))
                for(station in 0..1)assertTrue(StationPortLayout.ports(station).any{it.accepts(hull)})
            }
        }
    }
    @Test fun routeApproachesOreAndReturnsToRefinery(){
        val h=AltairTraffic.hull(AltairTraffic.ship(true,4))
        val a=StationPortLayout.ports(0).first{it.accepts(h)}
        val b=StationPortLayout.ports(1).first{it.accepts(h)}
        val d=SectorSurvey().all("Альтаир-7").first()
        val site=MiningSite.from(d)
        val c=TrafficCraft(9999,"Miner",true,4,h,310.0,"Ore",a,b,mine=site)
        val route=SectorTraffic(listOf(c),initialOffsets=false)
        val contacts=(0..route.cycleSeconds(c.id).toInt()).map{route.sample(c.id,it.toDouble())}
        val mining=contacts.filter{it.phase==TrafficPhase.MINING}
        assertTrue(mining.size in 89..91)
        assertTrue(mining.all{it.mineId==d.id&&it.pitch < -89f&&it.position.distance(site.centre)>site.radius+h.length*.5})
        assertTrue(contacts.dropWhile{it.phase!=TrafficPhase.MINING}.any{it.phase==TrafficPhase.SERVICE&&it.station==1})
    }
}
