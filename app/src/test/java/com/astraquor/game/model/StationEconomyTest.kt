package com.astraquor.game.model

import com.astraquor.game.render.AltairTraffic
import org.junit.Assert.*
import org.junit.Test

class StationEconomyTest{
    @Test fun cargoMovesBetweenFiniteStocksWithoutCreatingUnits(){
        val m=StationEconomy()
        val cargo=IntArray(CargoItem.values().size)
        val initial=CargoItem.values().map{m.quantity(2,it)+m.quantity(1,it)}
        m.load(2,1,cargo,120_000L)
        val weight=CargoItem.values().sumOf{it.kg.toLong()*cargo[it.ordinal]}
        assertTrue(weight in 1L..120_000L)
        CargoItem.values().forEach{assertEquals(initial[it.ordinal],m.quantity(2,it)+m.quantity(1,it)+cargo[it.ordinal])}
        assertEquals(weight,m.unload(1,cargo))
        assertEquals(weight,m.deliveredKg)
        assertTrue(cargo.all{it==0})
        CargoItem.values().forEach{assertEquals(initial[it.ordinal],m.quantity(2,it)+m.quantity(1,it))}
    }
    @Test fun freightRespectsBothMassAndVolume(){
        val m=StationEconomy()
        val cargo=IntArray(CargoItem.values().size)
        m.load(2,1,cargo,120_000L,1200L)
        val weight=CargoItem.values().sumOf{it.kg.toLong()*cargo[it.ordinal]}
        val volume=CargoItem.values().sumOf{it.litres.toLong()*cargo[it.ordinal]}
        assertTrue(weight in 1L..120_000L)
        assertTrue(volume in 1L..1200L)
        val saved=cargo.copyOf()
        m.load(2,1,cargo,weight,volume)
        assertArrayEquals(saved,cargo)
    }
    @Test fun productionAndBalancesPersist(){
        val m=StationEconomy()
        val iron=m.quantity(1,CargoItem.IRON_ORE)
        val steel=m.quantity(1,CargoItem.STEEL)
        repeat(15){m.advance(1.0)}
        assertEquals(iron-16,m.quantity(1,CargoItem.IRON_ORE))
        assertEquals(steel+8,m.quantity(1,CargoItem.STEEL))
        assertTrue(m.receiveCredits(1,500))
        assertTrue(m.payCredits(1,100))
        assertFalse(m.payCredits(1,Int.MAX_VALUE.toLong()))
        val n=StationEconomy()
        assertTrue(n.restore(m.encode()))
        assertEquals(m.encode(),n.encode())
        assertFalse(n.restore("corrupt"))
        assertEquals(m.encode(),n.encode())
    }
    @Test fun savedTrafficContinuesFromSamePositionAndFreight(){
        val route=AltairTraffic.create()
        val a=AltairWorld{route}
        repeat(40){a.advance(.1f)}
        assertEquals(14,a.contacts.size)
        assertTrue(a.contacts.any{it.freightKg>0})
        val b=AltairWorld{route}
        assertTrue(b.market.restore(a.market.encode()))
        assertTrue(b.restoreTraffic(a.encodeTraffic()))
        a.advance(.1f);b.advance(.1f)
        assertEquals(a.contacts,b.contacts)
        assertEquals(a.market.encode(),b.market.encode())
    }
}
