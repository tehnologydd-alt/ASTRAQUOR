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
}
