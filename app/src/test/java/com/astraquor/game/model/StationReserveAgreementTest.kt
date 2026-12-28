package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class StationReserveAgreementTest{
    @Test fun reserveDoesNotShrinkAsStockIsSold(){
        val market=StationEconomy(listOf(StationKind.TRADE))
        val item=CargoItem.IRON_ORE
        val start=market.quantity(0,item);val reserve=market.protectedStock(0,item)
        assertEquals((start+9)/10,reserve)
        assertTrue(market.takeForSale(0,item,start-reserve))
        assertEquals(0,market.availableForSale(0,item))
        assertFalse(market.takeForSale(0,item,1))
        assertEquals(reserve,market.quantity(0,item))
        assertTrue(market.take(0,item,1)) // internal industry may use reserve
        assertEquals(0,market.availableForSale(0,item))
        assertTrue(market.put(0,item,8))
        assertEquals(7,market.availableForSale(0,item))
        val copy=StationEconomy(listOf(StationKind.TRADE))
        assertTrue(copy.restore(market.encode()))
        assertEquals(7,copy.availableForSale(0,item))
    }
    @Test fun agreementsAreIndependentAndPersist(){
        val d=PlayerDiplomacy()
        assertTrue(d.requestAgreement(0,DiplomaticAgreement.MINING))
        assertFalse(d.hasAgreement(1,DiplomaticAgreement.MINING))
        assertFalse(d.requestAgreement(0,DiplomaticAgreement.NON_AGGRESSION))
        d.change(0,40)
        assertTrue(d.requestAgreement(0,DiplomaticAgreement.NON_AGGRESSION))
        assertTrue(d.requestAgreement(0,DiplomaticAgreement.SERVICE))
        assertTrue(d.requestAgreement(0,DiplomaticAgreement.INTELLIGENCE))
        assertEquals(10,d.serviceDiscount(0))
        d.change(0,-60)
        assertTrue(d.canDock(0));assertFalse(d.hasAgreement(0,DiplomaticAgreement.MINING))
        val copy=PlayerDiplomacy();assertTrue(copy.restore(d.encode()))
        assertTrue(copy.canDock(0))
        copy.change(0,-20)
        assertFalse(copy.canDock(0))
        copy.change(0,50)
        assertFalse(copy.hasAgreement(0,DiplomaticAgreement.NON_AGGRESSION))
        assertTrue(copy.hasAgreement(0,DiplomaticAgreement.MINING))
        assertTrue(copy.restore("2|0,0,0,0|0,0,0,0||1,0,0,0"))
        assertTrue(copy.canTrade(0));assertFalse(copy.hasAgreement(0,DiplomaticAgreement.MINING))
    }
}
