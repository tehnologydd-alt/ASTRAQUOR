package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class TradeAccessTest {
    @Test fun permitsAreIndependentAndSuspendWithRelations(){
        val d=PlayerDiplomacy()
        assertEquals(TradeAccess.REQUIRED,d.tradeAccess(0))
        assertTrue(d.standing(0).dockingAllowed)
        assertTrue(d.requestTradePermit(0))
        assertFalse(d.requestTradePermit(0))
        assertTrue(d.canTrade(0));assertFalse(d.canTrade(1))
        d.change(0,-10);assertEquals(TradeAccess.SUSPENDED,d.tradeAccess(0))
        assertFalse(d.requestTradePermit(0));assertFalse(d.canTrade(0))
        d.change(0,10);assertTrue(d.canTrade(0))
        d.change(1,-40);assertEquals(TradeAccess.BLOCKED,d.tradeAccess(1))
    }
    @Test fun savesPreservePermitsAndMigrateOldReputation(){
        val d=PlayerDiplomacy()
        assertTrue(d.restore("1|12,0,-5,-40|0,0,0,0|rescue"))
        assertEquals(12,d.reputation(0));assertEquals(TradeAccess.REQUIRED,d.tradeAccess(0))
        assertTrue(d.requestTradePermit(0));assertTrue(d.requestTradePermit(2))
        d.change(2,-20)
        val copy=PlayerDiplomacy();assertTrue(copy.restore(d.encode()))
        assertEquals(TradeAccess.OPEN,copy.tradeAccess(0))
        assertEquals(TradeAccess.SUSPENDED,copy.tradeAccess(2))
        copy.reset();assertEquals(TradeAccess.REQUIRED,copy.tradeAccess(0))
    }
    @Test fun purchaseDiscountFollowsStandingAndPermit(){
        val d=PlayerDiplomacy()
        d.change(0,10)
        assertEquals(0,d.tradeDiscount(0))
        assertTrue(d.requestTradePermit(0))
        assertEquals(3,d.tradeDiscount(0))
        assertEquals(97,d.purchasePrice(0,100,80))
        d.change(0,30)
        assertEquals(6,d.tradeDiscount(0))
        assertEquals(94,d.purchasePrice(0,100,80))
        d.change(0,40)
        assertEquals(10,d.tradeDiscount(0))
        assertEquals(90,d.purchasePrice(0,100,80))
        assertEquals(98,d.purchasePrice(0,100,97))
        assertEquals(0,d.tradeDiscount(1))
        d.change(0,-100)
        assertEquals(0,d.tradeDiscount(0))
        assertEquals(100,d.purchasePrice(0,100,80))
    }
    @Test fun everyCargoItemHasOneCategoryAndSearchIsCaseInsensitive(){
        for(item in CargoItem.values()){
            assertEquals(1,TradeCategory.values().count{it!=TradeCategory.ALL&&it.contains(item)})
            assertTrue(TradeCategory.of(item).contains(item))
        }
        assertTrue(TradeCategory.matches(CargoItem.IRON_ORE,"ЖЕЛЕЗНАЯ руда"))
        assertFalse(TradeCategory.matches(CargoItem.IRON_ORE,"энергонакопитель"))
        assertTrue(TradeCategory.PRODUCTS.contains(CargoItem.LIGHT_FIGHTER))
        assertFalse(CargoItem.LIGHT_FIGHTER.tradeable)
    }
}
