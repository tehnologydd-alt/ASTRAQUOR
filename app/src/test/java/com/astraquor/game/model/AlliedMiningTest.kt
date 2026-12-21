package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class AlliedMiningTest {
    private class Fixture {
        val diplomacy=FactionDiplomacy().also{d->for(a in 0..3)for(b in a+1..3)d.set(a,b,FactionRelation.ALLIANCE)}
        val navigation=TerritoryNavigation(diplomacy)
        val survey=SectorSurvey()
        val ledger=FactionMarket()
        private val markets=mutableMapOf<String,StationEconomy>()
        var blocked:String?=null
        fun market(name:String):StationEconomy? {
            val s=GalaxyCatalog.find(name)?:return null
            if(s.stations.isEmpty())return null
            return markets.getOrPut(name){StationEconomy(s.stations.indices.map{s.stationKind(it)})}
        }
        fun engine()=AlliedMining(navigation,::market,::market,survey::all,{emptySet()},
            {name,_->name!=blocked},ledger::balance,{seller,system,market,station,manifest->
                if(navigation.marketAllowed(seller,system))ledger.purchaseOre(seller,system.stationFaction!!,market,station,manifest) else 0L
            })
        fun stock(name:String):Long {
            val m=market(name)!!
            return (0 until m.stationCount).sumOf{s->CargoItem.values().take(6).sumOf{it.kg.toLong()*m.quantity(s,it)}}
        }
        fun ore(name:String)=survey.all(name).sumOf{it.remaining.sum().toLong()}*1000L
        fun route(e:AlliedMining)=e.encode().substringAfterLast('|').split(':')[5].split(',').map{GalaxyCatalog.systems[it.toInt()]}
    }

    @Test fun miningConsumesSharedOreAndSellsOnlyAtAnAvailableDock() {
        val f=Fixture();val e=f.engine()
        val a=e.assignments.first{it.model==4&&e.dispatch(it)}
        val dest=f.route(e).last()
        val home=a.home
        val before=f.ore(dest.name);val stock=f.stock(dest.name)
        f.blocked=dest.name
        assertFalse(e.dispatch(a))
        repeat(2500){e.advanceMissions(1.0,"")}
        assertTrue(e.minedKg>0L)
        assertEquals(e.minedKg,before-f.ore(dest.name))
        assertEquals(0L,e.soldKg)
        assertEquals(stock,f.stock(dest.name))
        assertTrue(e.contacts(dest.name).single().waiting)
        assertEquals(e.minedKg,e.contacts(dest.name).single().freightKg)
        val saved=e.encode();val loaded=f.engine()
        assertTrue(loaded.restore(saved));assertEquals(saved,loaded.encode())
        f.blocked=null
        repeat(4000){loaded.advanceMissions(1.0,"")}
        assertEquals(e.minedKg,loaded.soldKg)
        assertEquals(stock+loaded.soldKg,f.stock(dest.name))
        assertEquals(FactionMarket.MONEY_SUPPLY,(0..3).sumOf{f.ledger.balance(it)})
        assertTrue(f.ledger.balance(home.stationFaction!!)>FactionMarket.INITIAL)
        assertTrue(f.ledger.balance(dest.stationFaction!!)<FactionMarket.INITIAL)
        assertTrue(loaded.contacts(home.name).isEmpty()&&loaded.contacts(dest.name).isEmpty())
        assertTrue(loaded.blockedPorts(home.name).isEmpty()&&loaded.reservedMines(dest.name).isEmpty())
        assertEquals(loaded.soldKg,f.ledger.exchangedKg)
    }

    @Test fun allianceRevocationBeforeDepartureReturnsWithoutMiningOrSale() {
        val f=Fixture();val e=f.engine()
        val a=e.assignments.first{it.model==4&&e.dispatch(it)}
        val dest=f.route(e).last();val before=f.ore(dest.name);val stock=f.stock(dest.name)
        f.diplomacy.set(a.home.stationFaction!!,dest.stationFaction!!,FactionRelation.WAR)
        repeat(2500){e.advanceMissions(1.0,"")}
        assertEquals(0L,e.minedKg);assertEquals(0L,e.soldKg)
        assertEquals(before,f.ore(dest.name));assertEquals(stock,f.stock(dest.name))
        assertTrue(e.contacts(a.home.name).isEmpty()&&e.contacts(dest.name).isEmpty())
        assertTrue(e.reservedMines(dest.name).isEmpty())
    }

    @Test fun orePurchaseUsesOnlyAffordableDemandAndConservesCredits() {
        val ledger=FactionMarket()
        val market=StationEconomy(listOf(StationKind.REFINERY))
        val ore=CargoItem.IRON_ORE
        val lots=IntArray(CargoItem.values().size);lots[ore.ordinal]=500
        val before=market.quantity(0,ore)
        assertEquals(400_000L,ledger.purchaseOre(0,1,market,0,lots))
        assertEquals(before+400,market.quantity(0,ore))
        assertEquals(100,lots[ore.ordinal])
        assertEquals(0L,ledger.purchaseOre(0,1,market,0,lots))
        assertEquals(FactionMarket.MONEY_SUPPLY,(0..3).sumOf{ledger.balance(it)})
    }
}
