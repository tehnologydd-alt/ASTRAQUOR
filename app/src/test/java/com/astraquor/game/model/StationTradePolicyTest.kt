package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class StationTradePolicyTest{
    @Test fun differentSectorsAndRolesOfferDifferentMerchandise(){
        assertTrue(StationTradePolicy.buys(0,StationKind.REFINERY,CargoItem.IRON_ORE))
        assertFalse(StationTradePolicy.sells(0,StationKind.REFINERY,CargoItem.IRON_ORE))
        assertTrue(StationTradePolicy.sells(0,StationKind.REFINERY,CargoItem.STEEL))
        assertTrue(StationTradePolicy.buys(0,StationKind.SHIPYARD,CargoItem.STEEL))
        assertTrue(StationTradePolicy.sells(0,StationKind.TRADE,CargoItem.IRON_ORE))
        assertFalse(StationTradePolicy.sells(2,StationKind.TRADE,CargoItem.IRON_ORE))
        assertFalse(StationTradePolicy.sells(0,StationKind.TRADE,CargoItem.MISSILE_HEAVY))
        for(item in CargoItem.values().filter{it.tradeable}){
            assertTrue((0..3).any{StationTradePolicy.sells(it,StationKind.TRADE,item)})
            assertTrue((0..3).any{StationTradePolicy.buys(it,StationKind.TRADE,item)})
        }
    }
    @Test fun buybackNeverRemovesSpecialisationAndTradeHubsAcceptAllLegalCargo(){
        for(item in CargoItem.values()){
            val normal=StationEconomy().sellPrice(item)
            for(role in StationKind.values())for(system in 0..3){
                val accepts=StationTradePolicy.acceptsPlayerSale(system,role,item)
                val bid=StationTradePolicy.playerSellPrice(system,role,item,normal)
                assertEquals(accepts,bid>0)
                if(StationTradePolicy.buys(system,role,item))assertEquals(normal,bid)
                if(StationTradePolicy.sells(system,role,item))assertTrue(accepts)
                if(role==StationKind.TRADE)assertEquals(item.tradeable,accepts)
            }
            assertFalse(StationTradePolicy.acceptsPlayerSale(0,null,item))
        }
    }
}
