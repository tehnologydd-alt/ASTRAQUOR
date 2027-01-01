package com.astraquor.game.model

import com.astraquor.game.render.PlayerDockGeometry
import com.astraquor.game.render.StationPortLayout
import org.junit.Assert.*
import org.junit.Test

class CargoTradeQuantityTest{
    private fun docked(permit:Boolean=true,role:StationKind=StationKind.TRADE):GameState{
        val s=GameState()
        val port=StationPortLayout.allPorts.first{s.currentSystem.stationKind(it.station)==role&&PlayerDockGeometry.accepts(it)}
        val berth=PlayerDockGeometry.berth(port)
        s.restoreFlight(FlightMotion.Pose(x=berth.x,y=berth.y,z=berth.z))
        s.restoreDocking("DOCKED,${port.station},${port.number},0,0,0.0")
        assertEquals(port.station,s.dockedStation)
        if(permit)assertTrue(s.requestFactionTradePermit(requireNotNull(s.currentSystem.stationFaction)))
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
        val reserve=market.protectedStock(station,item)
        assertTrue(initial>reserve+3);assertTrue(market.take(station,item,initial-reserve-3))
        s.credits=s.cargoBuyUnit(item)*2
        assertEquals(2,s.maxCargoBuy(item))
        val before=s.cargo[item.ordinal]
        assertFalse(s.buyCargo(item,3))
        assertFalse(s.buyCargo(item,0))
        assertEquals(reserve+3,market.quantity(station,item));assertEquals(before,s.cargo[item.ordinal])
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

    @Test fun stationTradeRequiresPermitAndSuspendsWithoutChangingBalances(){
        val s=docked(permit=false);val station=s.dockedStation!!
        val faction=requireNotNull(s.currentSystem.stationFaction)
        val item=CargoItem.IRON_ORE;val market=s.altairWorld.market
        val credits=s.credits;val cargo=s.cargo[item.ordinal]
        val stock=market.quantity(station,item);val funds=market.balance(station)
        fun assertBlocked(){
            assertEquals(0,s.maxCargoBuy(item));assertEquals(0,s.maxCargoSell(item))
            assertFalse(s.buyCargo(item,1));assertFalse(s.sellCargo(item,1))
            assertEquals(credits,s.credits);assertEquals(cargo,s.cargo[item.ordinal])
            assertEquals(stock,market.quantity(station,item));assertEquals(funds,market.balance(station))
        }
        assertEquals(TradeAccess.REQUIRED,s.playerStationTradeAccess)
        assertBlocked()
        assertTrue(s.requestFactionTradePermit(faction))
        assertTrue(s.maxCargoBuy(item)>0);assertTrue(s.maxCargoSell(item)>0)
        s.playerDiplomacy.change(faction,-10)
        assertEquals(TradeAccess.SUSPENDED,s.playerStationTradeAccess)
        assertBlocked()
        s.playerDiplomacy.change(faction,10)
        assertEquals(TradeAccess.OPEN,s.playerStationTradeAccess)
        assertTrue(s.buyCargo(item,1))
        assertTrue(s.sellCargo(item,1))
    }

    @Test fun factionDiscountIsUsedForActualStationPurchase(){
        val s=docked();val station=s.dockedStation!!
        val faction=requireNotNull(s.currentSystem.stationFaction)
        val market=s.altairWorld.market;val item=CargoItem.IRON_ORE
        val base=market.buyPrice(item);val bid=market.sellPrice(item)
        s.playerDiplomacy.change(faction,80)
        assertEquals(10,s.playerStationDiscount)
        val price=s.cargoBuyUnit(item)
        assertEquals(s.playerDiplomacy.purchasePrice(faction,base,bid),price)
        assertTrue(price<=base)
        val money=s.credits;val funds=market.balance(station)
        assertTrue(s.buyCargo(item,1))
        assertEquals(money-price,s.credits)
        assertEquals(funds+price,market.balance(station))
    }

    @Test fun tradeHubUsesOneUnitAndActualHoldLimit(){
        val s=docked();val item=CargoItem.IRON_ORE
        s.credits=3*s.cargoBuyUnit(item)
        assertEquals(3,s.maxCargoBuy(item))
        assertTrue(s.buyCargo(item,1))
        assertEquals(2,s.maxCargoBuy(item))
        assertFalse(s.buyCargo(item,3))
        assertEquals(0,s.maxCargoBuy(CargoItem.MINING_DRONE))
        assertEquals(0,s.maxCargoSell(CargoItem.MINING_DRONE))
    }

    @Test fun undockedResourceTradeIsBlockedWithoutDebitingCargoOrMoney(){
        val s=GameState();val item=CargoItem.IRON_ORE
        val money=s.credits;val cargo=s.cargo.copyOf()
        assertEquals(0,s.maxCargoBuy(item))
        assertEquals(0,s.maxCargoSell(item))
        assertFalse(s.buyCargo(item,1))
        assertFalse(s.sellCargo(item,1))
        assertEquals(money,s.credits)
        assertArrayEquals(cargo,s.cargo)
    }

    @Test fun refineryPurchasesOreAndBuysBackItsRefinedGoodsAtReducedPrice(){
        val s=docked(role=StationKind.REFINERY);val station=s.dockedStation!!
        val market=s.localStationMarket!!
        val ore=CargoItem.IRON_ORE;val steel=CargoItem.STEEL
        val money=s.credits;val cargo=s.cargo.copyOf();val stocks=market.encode()
        assertTrue(market.availableForSale(station,ore)>0)
        assertEquals(0,s.maxCargoBuy(ore))
        assertFalse(s.buyCargo(ore,1))
        assertFalse(s.stationRegularBuyer(steel))
        assertTrue(s.stationBuys(steel))
        val bid=s.cargoSellUnit(steel);val ask=s.cargoBuyUnit(steel)
        assertTrue(bid in 1 until market.sellPrice(steel))
        assertTrue(bid<ask)
        assertEquals(money,s.credits);assertArrayEquals(cargo,s.cargo)
        assertEquals(stocks,market.encode())
        assertTrue(s.sellCargo(ore,1))
        val before=s.credits;val funds=market.balance(station);val qty=market.quantity(station,steel)
        val held=s.cargo[steel.ordinal]
        assertTrue(s.buyCargo(steel,1))
        assertTrue(s.sellCargo(steel,1))
        assertEquals(held,s.cargo[steel.ordinal])
        assertEquals(qty,market.quantity(station,steel))
        assertEquals(before-ask+bid,s.credits)
        assertEquals(funds+ask-bid,market.balance(station))
    }
}
