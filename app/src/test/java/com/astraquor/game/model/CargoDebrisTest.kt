package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class CargoDebrisTest{
    @Test fun cargoSurvivesSaveAndPartialPickup(){
        val debris=CargoDebris()
        val p=TrafficPoint(0.0,0.0,2000.0)
        val goods=IntArray(CargoItem.values().size).apply{this[CargoItem.STEEL.ordinal]=10}
        val id=requireNotNull(debris.add(0,p,goods))
        goods.fill(0)
        assertEquals(0,debris.collect(id,0,TrafficPoint(0.0,0.0,0.0)){_,n->n})
        assertEquals(0,debris.collect(id,1,p){_,n->n})
        assertEquals(3,debris.collect(id,0,p){_,_->3})
        val loaded=CargoDebris()
        assertTrue(loaded.restore(debris.encode()))
        assertEquals(7,loaded.contacts(0).single().lots[CargoItem.STEEL])
        assertEquals(7,loaded.collect(id,0,p){_,n->n})
        assertEquals(0,loaded.collect(id,0,p){_,n->n})
        assertTrue(loaded.contacts(0).isEmpty())
    }
    @Test fun playerTeleportHasFiveKilometreBoundary(){
        val debris=CargoDebris();val origin=TrafficPoint(0.0,0.0,0.0)
        val goods=IntArray(CargoItem.values().size).apply{this[CargoItem.STEEL.ordinal]=10}
        val within=requireNotNull(debris.add(0,TrafficPoint(3000.0,4000.0,0.0),goods))
        val beyond=requireNotNull(debris.add(0,TrafficPoint(5000.01,0.0,0.0),goods))
        assertEquals(0,debris.collect(within,0,origin){_,n->n})
        assertEquals(0,debris.collect(beyond,0,origin,CargoDebris.PLAYER_PICKUP_RANGE){_,n->n})
        assertEquals(10,debris.collect(within,0,origin,CargoDebris.PLAYER_PICKUP_RANGE){_,n->n})
    }
    @Test fun selectiveAndMassTeleportOnlyTakeEligibleCrates(){
        val s=GameState();s.automaticCargo=false;s.cargo.fill(0)
        val p=s.pose;val sector=s.currentSystem.id
        val goods=IntArray(CargoItem.values().size).apply{this[CargoItem.STEEL.ordinal]=3}
        val near=requireNotNull(s.cargoDebris.add(sector,TrafficPoint(p.x+100.0,p.y,p.z),goods))
        val edge=requireNotNull(s.cargoDebris.add(sector,TrafficPoint(p.x+3000.0,p.y+4000.0,p.z),goods))
        val far=requireNotNull(s.cargoDebris.add(sector,TrafficPoint(p.x+5001.0,p.y,p.z),goods))
        val other=requireNotNull(s.cargoDebris.add((sector+1)%GalaxyCatalog.systems.size,TrafficPoint(p.x,p.y,p.z),goods))
        assertEquals(CargoDebris.CollectionResult(1,3),s.collectDebrisBatch(setOf(edge,far,other)))
        assertEquals(listOf(edge),s.cargoTeleports.map{it.id})
        assertEquals(CargoDebris.CollectionResult(1,3),s.collectDebrisBatch())
        assertEquals(setOf(near,edge),s.cargoTeleports.map{it.id}.toSet())
        assertEquals(6,s.cargo[CargoItem.STEEL.ordinal])
        assertEquals(listOf(far),s.cargoDebris.contacts(sector).map{it.id})
        assertEquals(CargoDebris.CollectionResult(0,0),s.collectDebrisBatch())
    }
    @Test fun massTeleportLeavesUnacceptedCargoAndNoFalseEffects(){
        val s=GameState();s.automaticCargo=false;s.cargo.fill(0)
        s.cargo[CargoItem.STEEL.ordinal]=14999
        val p=s.pose;val sector=s.currentSystem.id
        val goods=IntArray(CargoItem.values().size).apply{this[CargoItem.STEEL.ordinal]=3}
        val first=requireNotNull(s.cargoDebris.add(sector,TrafficPoint(p.x+100.0,p.y,p.z),goods))
        val second=requireNotNull(s.cargoDebris.add(sector,TrafficPoint(p.x+200.0,p.y,p.z),goods))
        assertEquals(CargoDebris.CollectionResult(1,1),s.collectDebrisBatch())
        val remaining=s.cargoDebris.contacts(sector).associateBy{it.id}
        assertEquals(2,remaining[first]?.lots?.get(CargoItem.STEEL))
        assertEquals(3,remaining[second]?.lots?.get(CargoItem.STEEL))
        assertEquals(listOf(first),s.cargoTeleports.map{it.id})
    }
    @Test fun nearbyFiltersSectorAndRangeWithoutRemovingCargo(){
        val debris=CargoDebris()
        val origin=TrafficPoint(0.0,0.0,0.0)
        val goods=IntArray(CargoItem.values().size).apply{this[CargoItem.STEEL.ordinal]=10}
        val far=requireNotNull(debris.add(0,TrafficPoint(5000.0,0.0,0.0),goods))
        val middle=requireNotNull(debris.add(0,TrafficPoint(800.0,0.0,0.0),goods))
        val near=requireNotNull(debris.add(0,TrafficPoint(100.0,0.0,0.0),goods))
        debris.add(1,origin,goods)
        assertEquals(listOf(near,middle),debris.nearby(0,origin,1000.0).map{it.id})
        assertEquals(3,debris.contacts(0).size)
        assertEquals(10,debris.collect(far,0,TrafficPoint(5000.0,0.0,0.0)){_,n->n})
    }
}
