package com.astraquor.game.model

import com.astraquor.game.render.PlayerDockGeometry
import com.astraquor.game.render.StationPortLayout
import org.junit.Assert.*
import org.junit.Test

class CargoTradeQuantityTest{
    private fun docked():GameState{
        val s=GameState()
        val port=StationPortLayout.allPorts.first{it.station in 1..2&&PlayerDockGeometry.accepts(it)}
        val berth=PlayerDockGeometry.berth(port)
        s.restoreFlight(FlightMotion.Pose(x=berth.x,y=berth.y,z=berth.z))
        s.restoreDocking("DOCKED,${port.station},${port.number},0,0,0.0")
        assertEquals(port.station,s.dockedStation)
        return s
    }

    @Test fun arbitraryIndividualTonnesTransferStockAndExactCredits(){
        val s=docked();val station=s.dockedStation!!
        val item=CargoItem.IRON_ORE;val market=s.altairWorld.market
        val initialStock=market.quantity(station,item)
        val initialCargo=s.cargo[item.ordinal]
        val initialFunds=market.balance(station)
        val initialCredits=s.credits
        val ask=s.cargoBuyUnit(item);val bid=s.cargoSellUnit(item)
        assertTrue(s.maxCargoBuy(item)>=3)
        assertTrue(s.buyCargo(item,3))
        assertEquals(initialCargo+3,s.cargo[item.ordinal])
        assertEquals(initialStock-3,market.quantity(station,item))
        assertEquals(initialFunds+ask*3,market.balance(station))
        assertEquals(initialCredits-ask*3,s.credits)
        assertTrue(s.sellCargo(item,7))
        assertEquals(initialCargo-4,s.cargo[item.ordinal])
        assertEquals(initialStock+4,market.quantity(station,item))
        assertEquals(initialFunds+ask*3-bid*7,market.balance(station))
        assertEquals(initialCredits-ask*3+bid*7,s.credits)
    }

    @Test fun maximumUpdatesAndRejectsQuantityBeyondStockOrMoney(){
        val s=docked();val station=s.dockedStation!!
        val market=s.altairWorld.market;val item=CargoItem.IRON_ORE
        val initial=market.quantity(station,item)
        assertTrue(initial>3);assertTrue(market.take(station,item,initial-3))
        s.credits=s.cargoBuyUnit(item)*2
        assertEquals(2,s.maxCargoBuy(item))
        val before=s.cargo[item.ordinal]
        assertFalse(s.buyCargo(item,3))
        assertFalse(s.buyCargo(item,0))
        assertEquals(3,market.quantity(station,item));assertEquals(before,s.cargo[item.ordinal])
        assertTrue(s.buyCargo(item,2))
        assertEquals(0,s.maxCargoBuy(item))
        val balance=market.balance(station)
        val value=s.cargoSellUnit(item)*5
        assertTrue(market.payCredits(station,(balance-value).toLong()))
        assertEquals(5,s.maxCargoSell(item))
        assertFalse(s.sellCargo(item,6))
        assertTrue(s.sellCargo(item,5))
        assertEquals(0,s.maxCargoSell(item))
        assertTrue(s.departDock())
        assertEquals(0,s.maxCargoBuy(item))
        assertEquals(0,s.maxCargoSell(item))
    }

    @Test fun generalResourceStoreUsesOneUnitAndActualHoldLimit(){
        val s=GameState();val item=CargoItem.IRON_ORE
        s.credits=3*s.cargoBuyUnit(item)
        assertEquals(3,s.maxCargoBuy(item))
        assertTrue(s.buyCargo(item,1))
        assertEquals(2,s.maxCargoBuy(item))
        assertFalse(s.buyCargo(item,3))
        assertEquals(0,s.maxCargoBuy(CargoItem.MINING_DRONE))
        assertEquals(0,s.maxCargoSell(CargoItem.MINING_DRONE))
    }
}
