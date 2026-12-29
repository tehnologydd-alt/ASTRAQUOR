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
}
