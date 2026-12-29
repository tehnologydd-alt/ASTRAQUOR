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
