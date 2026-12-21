package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class PeaceTreatiesTest {
    private fun noGoods()=LongArray(CargoItem.values().size)
    @Test fun weightedLossesDistinguishDrawAndVictory() {
        val small=NpcShipyard.commission(82001,FleetHullKey(0,false,0))
        val heavy=NpcShipyard.commission(82002,FleetHullKey(0,false,5))
        assertTrue(WarOutcome.value(heavy)>WarOutcome.value(small))
        assertEquals(-1,WarOutcome(0,1,1,1,1000,1050).winner)
        assertEquals(1,WarOutcome(0,1,2,1,20000,1000).winner)
        assertEquals(-1,WarOutcome(0,1,0,0,0,0).winner)
        val money=FactionMarket();val peace=PeaceTreaties(money)
        val draw=peace.sign(WarOutcome(0,1,1,1,1000,1050),noGoods())
        assertFalse(draw.active);assertEquals(0L,draw.total)
        assertEquals(FactionMarket.INITIAL,money.balance(0))
    }

    @Test fun creditInstalmentsAreCappedAndConserveMoneyAcrossSave() {
        val money=FactionMarket();val peace=PeaceTreaties(money)
        val outcome=WarOutcome(0,1,5,0,1_000_000,0)
        val first=peace.sign(outcome,noGoods())
        assertEquals(450_000L,first.total)
        assertTrue(first.paid in 1L until first.total)
        assertEquals(FactionMarket.INITIAL-first.paid,money.balance(0))
        assertEquals(first,peace.sign(outcome,noGoods())) // signing twice doesn't pay twice
        val ledger=FactionMarket();assertTrue(ledger.restore(money.encode(),0))
        val loaded=PeaceTreaties(ledger);assertTrue(loaded.restore(peace.encode()))
        assertEquals(peace.encode(),loaded.encode())
        loaded.advance(400.0)
        val end=loaded.treaty(0,1)!!
        assertFalse(end.active);assertEquals(first.total,end.paid)
        assertEquals(FactionMarket.INITIAL-end.paid,ledger.balance(0))
        assertEquals(FactionMarket.INITIAL+end.paid,ledger.balance(1))
        assertEquals(FactionMarket.MONEY_SUPPLY,(0..3).sumOf{ledger.balance(it)})
        assertEquals(0L,ledger.paidCredits) // not market turnover
    }

    @Test fun resourceOnlyAgreementNeverSpendsProtectedCashAndCannotRunForever() {
        val money=FactionMarket()
        val locked=FactionMarket.INITIAL-PeaceTreaties.CASH_RESERVE
        assertTrue(money.hold(0,locked))
        val goods=noGoods();goods[CargoItem.IRON_ORE.ordinal]=2000
        val peace=PeaceTreaties(money)
        val t=peace.sign(WarOutcome(0,1,5,0,100_000,0),goods)
        assertTrue(t.active);assertEquals(0L,t.promisedCash)
        val ore=CargoItem.IRON_ORE.ordinal
        assertEquals(200,t.goods[ore])
        val accepted=IntArray(goods.size);accepted[ore]=25
        assertFalse(peace.deliver(t.id,1,0,accepted))
        assertTrue(peace.deliver(t.id,0,1,accepted))
        assertEquals(175,peace.remainingGoods(t.id)[ore])
        val pending=IntArray(goods.size);pending[ore]=75
        assertEquals(100,peace.remainingGoods(t.id,pending)[ore])
        peace.advance(PeaceTreaties.DEADLINE.toDouble())
        val end=peace.treaty(0,1)!!
        assertEquals(25_000L,end.kg)
        assertFalse(end.active);assertTrue(end.waived>0)
        assertFalse(peace.deliver(t.id,0,1,accepted))
        assertEquals(PeaceTreaties.CASH_RESERVE,money.balance(0))
        money.refund(0,locked)
        assertEquals(FactionMarket.MONEY_SUPPLY,(0..3).sumOf{money.balance(it)})
        val loaded=PeaceTreaties(money)
        assertTrue(loaded.restore(peace.encode()));assertEquals(peace.encode(),loaded.encode())
    }

    @Test fun actualLossSettlementEndsWarAndBlocksRenewalWhileTreatyIsActive(){
        val d=FactionDiplomacy()
        var result:WarOutcome?=null
        val director=DiplomacyDirector(d,{result=it},{a,b->a==0&&b==1&&result!=null})
        d.set(0,1,FactionRelation.WAR)
        repeat(5){director.loss(0,1,20_000)}
        director.loss(1,0,1_000)
        val ready={List(4){FleetReadiness(20,8)}}
        val restored=DiplomacyDirector(d,{result=it},{a,b->a==0&&b==1&&result!=null})
        assertTrue(restored.restore(director.encode()))
        restored.advance(190.0,ready){_,_,_,_->}
        assertEquals(FactionRelation.TRUCE,d.relation(0,1))
        assertEquals(1,result!!.winner)
        assertEquals(100_000L,result!!.costA)
        restored.advance(3000.0,ready){_,_,_,_->}
        assertEquals(FactionRelation.ALLIANCE,d.relation(0,1))
    }
}
