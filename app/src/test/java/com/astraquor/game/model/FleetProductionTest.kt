package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class FleetProductionTest{
    private class Fixture(val home:GalaxySystem){
        val losses=mutableListOf<FleetLoss>()
        val markets=mutableMapOf<Int,StationEconomy>()
        var portFree=false
        var legacyBusy=false
        fun engine(priority:(FleetLoss)->Int = {0})=FleetProduction({id->markets[id]},{id->losses.filter{it.home==id}},
            {loss->if(portFree)losses.remove(loss) else false},{_,_->legacyBusy},priority)
        fun market(id:Int)=markets.getOrPut(id){
            StationEconomy(GalaxyCatalog.systems[id].stations.indices.map{GalaxyCatalog.systems[id].stationKind(it)})
        }
        fun clear(m:StationEconomy,station:Int){
            for(item in CargoItem.values()){
                val n=m.quantity(station,item);if(n>0)assertTrue(m.take(station,item,n))
            }
        }
        fun supply(m:StationEconomy,j:ReplacementOrder){
            for((item,n) in j.recipe.total)assertTrue(m.put(j.station,item,n))
        }
    }

    @Test fun eachFactionOrdersFromARealOwnYardAndNeverUsesForeignSystems(){
        val e=FleetProduction({null},{emptyList()},{false})
        for(faction in 0..3){
            val systems=GalaxyCatalog.systems.filter{it.stationFaction==faction}
            assertTrue(systems.isNotEmpty())
            assertTrue(systems.any{e.yards(it.id).isNotEmpty()})
            for(home in systems)for((route,station) in e.yards(home.id)){
                assertEquals(home.id,route.first())
                assertTrue(route.all{GalaxyCatalog.systems[it].stationFaction==faction})
                assertTrue(route.zipWithNext().all{(a,b)->GalaxyCatalog.canJump(GalaxyCatalog.systems[a].name,GalaxyCatalog.systems[b].name)})
                assertEquals(StationKind.SHIPYARD,GalaxyCatalog.systems[route.last()].stationKind(station))
            }
        }
    }

    @Test fun waitsForMaterialsOneAssemblyLaneAndRestoresWithoutPayingTwice(){
        val f=Fixture(GalaxyCatalog.get(VegaStations.SECTOR))
        val e=f.engine()
        val military=FleetLoss(f.home.id,80000,FleetHullKey(f.home.stationFaction!!,false,0))
        val civil=FleetLoss(f.home.id,80001,FleetHullKey(f.home.stationFaction!!,true,1))
        f.losses.addAll(listOf(military,civil))
        assertTrue(e.report(military));assertTrue(e.report(civil));assertFalse(e.report(military))
        val first=e.orders.first()
        val m=f.market(first.yard);f.market(f.home.id)
        f.clear(m,first.station)
        e.applyTargets(first.yard,m)
        assertTrue(first.recipe.total.all{(item,n)->(m.demand(first.station)[item]?:0)>=n})
        val credits=m.balance(first.station)
        e.advance(10.0)
        assertTrue(e.orders.all{it.phase==ReplacementPhase.WAITING})
        f.supply(m,first)
        f.legacyBusy=true;e.advance(5.0)
        assertTrue(e.orders.all{it.phase==ReplacementPhase.WAITING})
        f.legacyBusy=false;e.advance(5.0)
        assertEquals(ReplacementPhase.HULL,e.orders.first().phase)
        assertEquals(1,e.orders.count{it.phase==ReplacementPhase.HULL})
        assertTrue(first.recipe.total.keys.all{m.quantity(first.station,it)==0})
        val saved=e.encode()
        val loaded=f.engine()
        assertTrue(loaded.restore(saved));assertEquals(saved,loaded.encode())
        loaded.advance(200.0)
        assertEquals(ReplacementPhase.READY,loaded.orders.first().phase)
        assertEquals(0L,loaded.completed)
        assertTrue(first.recipe.total.keys.all{m.quantity(first.station,it)==0})
        f.portFree=true;loaded.advance(10.0)
        assertEquals(1L,loaded.completed)
        assertEquals(civil,loaded.orders.single().loss)
        assertFalse(loaded.report(military))
        f.supply(m,loaded.orders.single());loaded.advance(200.0)
        assertEquals(2L,loaded.completed)
        assertTrue(loaded.orders.isEmpty())
        assertEquals(credits,m.balance(first.station))
        assertFalse(loaded.restore("corrupt"))
        assertEquals(2L,loaded.completed)
    }

    @Test fun criticalFreightReplacementCanPrecedeAnOlderMilitaryOrder(){
        val f=Fixture(GalaxyCatalog.get(VegaStations.SECTOR))
        val e=f.engine{if(it.key.civilian)0 else 2}
        val military=FleetLoss(f.home.id,80100,FleetHullKey(f.home.stationFaction!!,false,0))
        val civil=FleetLoss(f.home.id,80101,FleetHullKey(f.home.stationFaction!!,true,1))
        f.losses.addAll(listOf(military,civil))
        assertTrue(e.report(military));assertTrue(e.report(civil))
        val orders=e.orders
        assertEquals(orders[0].yard,orders[1].yard)
        assertEquals(orders[0].station,orders[1].station)
        val m=f.market(orders[0].yard);f.market(f.home.id)
        f.clear(m,orders[0].station)
        orders.forEach{f.supply(m,it)}
        e.advance(5.0)
        assertEquals(ReplacementPhase.HULL,e.orders.single{it.loss==civil}.phase)
        assertEquals(ReplacementPhase.WAITING,e.orders.single{it.loss==military}.phase)
    }

    @Test fun distantReplacementTransfersBeforeReoccupyingItsOldRoute(){
        val probe=FleetProduction({null},{emptyList()},{false})
        val home=GalaxyCatalog.systems.first{system->
            system.stationFaction!=null&&system.stations.indices.none{system.stationKind(it)==StationKind.SHIPYARD}&&
                probe.yards(system.id).isNotEmpty()
        }
        val f=Fixture(home);val e=f.engine()
        val loss=FleetLoss(home.id,80003,FleetHullKey(home.stationFaction!!,true,1))
        f.losses.add(loss);assertTrue(e.report(loss))
        val j=e.orders.single();assertTrue(j.route.size>1)
        val m=f.market(j.yard);f.market(home.id)
        f.clear(m,j.station);f.supply(m,j)
        f.portFree=true
        e.advance(5.0)
        assertEquals(ReplacementPhase.HULL,e.orders.single().phase)
        e.advance(j.recipe.hullSeconds+j.recipe.systemSeconds)
        assertEquals(ReplacementPhase.TRANSFER,e.orders.single().phase)
        assertEquals(0L,e.completed)
        e.advance(j.transferSeconds-1)
        assertEquals(0L,e.completed)
        e.advance(10.0)
        assertEquals(1L,e.completed)
        assertTrue(e.orders.isEmpty())
    }

    @Test fun physicalReplacementRequiresDeadSlotAndFreeHomePort(){
        val world=FactionSectorWorld(VegaStations.SECTOR)
        val craft=world.craft.first()
        val id=craft.id
        assertTrue(world.damage(id,1_000_000))
        val loss=world.lostSlots().single{it.slot==id}
        assertFalse(world.deployReplacement(loss,setOf(craft.source.key)))
        assertTrue(world.contacts.none{it.id==id})
        assertTrue(world.deployReplacement(loss))
        assertEquals(1,world.contacts.count{it.id==id})
        assertEquals(TrafficPhase.SERVICE,world.contacts.single{it.id==id}.phase)
        assertEquals(1f,world.contacts.single{it.id==id}.hullFraction,0f)
        assertFalse(world.deployReplacement(loss))
        assertTrue(world.lostSlots().none{it.slot==id})
        val copy=FactionSectorWorld(VegaStations.SECTOR)
        assertTrue(copy.restore(world.encode()))
        assertTrue(copy.lostSlots().none{it.slot==id})
    }

    @Test fun lostCharterCanBeReplacedExactlyOnce(){
        val home=GalaxyCatalog.systems.first{it.stationFaction!=null}
        // Reuse an actual recorded loss from a charter dispatched with real cargo.
        val probe=InterstellarLogistics({null},{null},{_,_->false})
        val route=probe.routes(home).first()
        val dest=route.last()
        val a=StationEconomy(List(home.stations.size){StationKind.TRADE})
        val b=StationEconomy(List(dest.stations.size){StationKind.REFINERY})
        val markets=mapOf(home.name to a,dest.name to b)
        val e=InterstellarLogistics({markets[it]},{markets[it]},{_,_->true})
        assertTrue(e.dispatch(home))
        val id=InterstellarLogistics.FIRST_ID+home.id
        assertTrue(e.damage(id,1_000_000))
        val loss=e.lostSlots(home.id).single()
        assertTrue(e.deployReplacement(loss))
        assertFalse(e.deployReplacement(loss))
        assertTrue(e.dispatch(home))
        assertEquals(id,e.contacts(home.name).single().id)
    }
}
