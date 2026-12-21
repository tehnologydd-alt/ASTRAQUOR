package com.astraquor.game.model

import com.astraquor.game.render.AltairTraffic
import com.astraquor.game.render.FactionTraffic
import com.astraquor.game.render.StationPortLayout
import org.junit.Assert.*
import org.junit.Test

class FactionTradeTest{
    private class Fixture{
        val diplomacy=FactionDiplomacy().apply{
            for(a in 0..3)for(b in a+1..3)set(a,b,FactionRelation.ALLIANCE)
        }
        val nav=TerritoryNavigation(diplomacy)
        private val probe=InterstellarLogistics({null},{null},{_,_->true},nav)
        private fun fits(system:GalaxySystem,hull:TrafficHull):Boolean{
            val ports=if(system.id==0)StationPortLayout.allPorts else FactionTraffic.ports(system.name)
            return ports.any{it.accepts(hull)}
        }
        val route=GalaxyCatalog.systems.asSequence().filter{it.stationFaction!=null}.flatMap{home->
            val hull=AltairTraffic.hull(AltairTraffic.ship(true,InterstellarLogistics.MODEL,home.stationFaction!!))
            if(!fits(home,hull))emptySequence() else probe.routes(home).asSequence().filter{r->
                r.last().stationFaction!=home.stationFaction&&fits(r.last(),hull)
            }
        }.first()
        val home=route.first();val dest=route.last()
        val seller=home.stationFaction!!;val buyer=dest.stationFaction!!
        val a=StationEconomy(List(home.stations.size){StationKind.TRADE})
        val b=StationEconomy(List(dest.stations.size){StationKind.SHIPYARD})
        var destFree=false
        fun market(name:String)=when(name){home.name->a;dest.name->b;else->null}
        fun engine()=InterstellarLogistics(::market,::market,{name,_->name==home.name||name==dest.name&&destFree},nav)
        fun stock(m:StationEconomy)=(0 until m.stationCount).sumOf{s->CargoItem.values().sumOf{it.kg.toLong()*m.quantity(s,it)}}
        fun totalMoney(e:InterstellarLogistics)=(0..3).sumOf{e.treasury(it)+e.escrow(it)}
        fun modules(m:StationEconomy)=(0 until m.stationCount).sumOf{i->CargoItem.values().filter{it.equipment}.sumOf{m.quantity(i,it)}}
    }
    @Test fun alliedDeliverySettlesOnlyRealDeliveredEquipmentAndConservesCredits(){
        val f=Fixture();val e=f.engine()
        val originalStock=f.stock(f.a)+f.stock(f.b)
        val originalModules=f.modules(f.b)
        assertTrue(e.dispatch(f.home))
        val manifest=e.contacts(f.home.name).single().freightKg
        val bill=e.escrow(f.buyer)
        assertTrue(bill>0);assertEquals(FactionMarket.INITIAL-bill,e.treasury(f.buyer))
        assertEquals(FactionMarket.INITIAL,e.treasury(f.seller))
        assertEquals(FactionMarket.MONEY_SUPPLY,f.totalMoney(e))
        repeat(2000){e.advanceMissions(1.0,"")}
        assertEquals(0L,e.foreignKg);assertEquals(bill,e.escrow(f.buyer))
        val loaded=f.engine()
        val saved=e.encode()
        assertTrue(loaded.restore(saved));assertEquals(saved,loaded.encode())
        f.destFree=true
        repeat(4000){loaded.advanceMissions(1.0,"")}
        assertEquals(manifest,loaded.foreignKg)
        assertEquals(bill,loaded.foreignCredits)
        assertEquals(FactionMarket.INITIAL+bill,loaded.treasury(f.seller))
        assertEquals(0L,loaded.escrow(f.buyer))
        assertEquals(FactionMarket.MONEY_SUPPLY,f.totalMoney(loaded))
        assertEquals(originalStock,f.stock(f.a)+f.stock(f.b))
        assertTrue(f.modules(f.b)>originalModules)
        assertTrue(loaded.contacts(f.home.name).isEmpty())
    }
    @Test fun materialReparationsRequireAllianceAndPhysicalBerthWithoutBuyerPayment(){
        val f=Fixture();val e=f.engine()
        val a=minOf(f.seller,f.buyer);val b=maxOf(f.seller,f.buyer)
        val outcome=WarOutcome(a,b,if(a==f.seller)5 else 0,if(b==f.seller)5 else 0,
            if(a==f.seller)200_000L else 0L,if(b==f.seller)200_000L else 0L)
        f.diplomacy.set(f.seller,f.buyer,FactionRelation.TRUCE)
        val treaty=e.negotiatePeace(outcome)
        assertEquals(f.buyer,treaty.winner)
        assertTrue(treaty.goodsValue>0L)
        val sellerBalance=e.treasury(f.seller);val buyerBalance=e.treasury(f.buyer)
        assertFalse(e.dispatch(f.home))
        f.diplomacy.set(f.seller,f.buyer,FactionRelation.ALLIANCE)
        val totalStock=f.stock(f.a)+f.stock(f.b)
        val destStock=f.stock(f.b)
        assertTrue(e.dispatch(f.home))
        val cargo=e.contacts(f.home.name).single()
        assertTrue(cargo.operation.contains("Репарации"))
        assertTrue(cargo.freightKg>0L)
        assertEquals(0L,e.escrow(f.buyer))
        assertEquals(totalStock-cargo.freightKg,f.stock(f.a)+f.stock(f.b))
        repeat(2000){e.advanceMissions(1.0,"")}
        assertEquals(0L,e.peaceTreaty(a,b)!!.receivedValue)
        assertEquals(destStock,f.stock(f.b))
        val saved=e.encode();val loaded=f.engine()
        assertTrue(loaded.restore(saved));assertEquals(saved,loaded.encode())
        f.destFree=true
        repeat(4000){loaded.advanceMissions(1.0,"")}
        val received=loaded.peaceTreaty(a,b)!!
        assertTrue(received.receivedValue>0L)
        assertEquals(cargo.freightKg,received.kg)
        assertEquals(totalStock,f.stock(f.a)+f.stock(f.b))
        assertEquals(sellerBalance,loaded.treasury(f.seller))
        assertEquals(buyerBalance,loaded.treasury(f.buyer))
        assertEquals(0L,loaded.foreignKg)
        assertEquals(FactionMarket.MONEY_SUPPLY,f.totalMoney(loaded))
        assertEquals(treaty.remaining-received.receivedValue,received.remaining)
    }

    @Test fun cancelledReparationCargoReturnsAndDoesNotSettleDebt(){
        val f=Fixture();val e=f.engine()
        val a=minOf(f.seller,f.buyer);val b=maxOf(f.seller,f.buyer)
        val t=e.negotiatePeace(WarOutcome(a,b,if(a==f.seller)5 else 0,if(b==f.seller)5 else 0,
            if(a==f.seller)400_000L else 0L,if(b==f.seller)400_000L else 0L))
        assertTrue(t.goodsValue>0L)
        val stock=f.stock(f.a)+f.stock(f.b);val destStock=f.stock(f.b)
        assertTrue(e.dispatch(f.home))
        assertTrue(e.contacts(f.home.name).single().operation.contains("Репарации"))
        f.diplomacy.set(f.seller,f.buyer,FactionRelation.TRUCE)
        val loaded=f.engine();assertTrue(loaded.restore(e.encode()))
        repeat(4000){loaded.advanceMissions(1.0,"")}
        assertEquals(stock,f.stock(f.a)+f.stock(f.b))
        assertEquals(destStock,f.stock(f.b))
        assertEquals(0L,loaded.peaceTreaty(a,b)!!.receivedValue)
        assertEquals(t.remaining,loaded.peaceTreaty(a,b)!!.remaining)
        assertEquals(0L,loaded.escrow(f.buyer))
        assertEquals(FactionMarket.MONEY_SUPPLY,f.totalMoney(loaded))
    }

    @Test fun brokenTreatyRefundsBuyerAndReturnsUnsoldCargo(){
        val f=Fixture();val e=f.engine()
        val stock=f.stock(f.a)+f.stock(f.b)
        assertTrue(e.dispatch(f.home))
        val before=f.stock(f.b)
        f.diplomacy.set(f.seller,f.buyer,FactionRelation.WAR)
        val loaded=f.engine();assertTrue(loaded.restore(e.encode()))
        repeat(4000){loaded.advanceMissions(1.0,"")}
        assertEquals(0L,loaded.foreignKg);assertEquals(before,f.stock(f.b))
        assertEquals(stock,f.stock(f.a)+f.stock(f.b))
        assertEquals(FactionMarket.INITIAL,loaded.treasury(f.buyer))
        assertEquals(0L,loaded.escrow(f.buyer))
        assertFalse(loaded.dispatch(f.home))
    }
    @Test fun destroyedFreighterRefundsBuyerButDoesNotMintCargo(){
        val f=Fixture();val e=f.engine()
        val stock=f.stock(f.a)+f.stock(f.b)
        assertTrue(e.dispatch(f.home))
        val ship=e.contacts(f.home.name).single()
        assertTrue(e.damage(ship.id,1_000_000))
        assertEquals(FactionMarket.INITIAL,e.treasury(f.buyer))
        assertEquals(FactionMarket.INITIAL,e.treasury(f.seller))
        assertEquals(FactionMarket.MONEY_SUPPLY,f.totalMoney(e))
        assertEquals(stock-ship.freightKg,f.stock(f.a)+f.stock(f.b))
        val loaded=f.engine();assertTrue(loaded.restore(e.encode()))
        assertEquals(e.encode(),loaded.encode())
    }
    @Test fun equipmentIsFabricatedFromRealComponentsAndLegacyStocksStillLoad(){
        val old=StationEconomy(listOf(StationKind.TRADE,StationKind.SHIPYARD))
        val full=old.encode().split(',')
        val header=full.take(4)
        val lots=full.drop(4).chunked(CargoItem.values().size).flatMap{it.take(CargoItem.LEGACY_COUNT)}
        val market=StationEconomy(listOf(StationKind.TRADE,StationKind.SHIPYARD))
        assertTrue(market.restore((header+lots).joinToString(",")))
        assertEquals(old.quantity(0,CargoItem.IRON_ORE),market.quantity(0,CargoItem.IRON_ORE))
        assertEquals(0,market.quantity(0,CargoItem.TURRET_S_MODULE))
        val recipe=ShipyardProduction.componentInputs.getValue(CargoItem.TURRET_S_MODULE)
        val before=recipe.keys.associateWith{market.quantity(1,it)}
        assertTrue(market.fabricate(1,CargoItem.TURRET_S_MODULE,recipe))
        assertEquals(1,market.quantity(1,CargoItem.TURRET_S_MODULE))
        recipe.forEach{(item,n)->assertEquals(before.getValue(item)-n,market.quantity(1,item))}
        assertFalse(CargoItem.LIGHT_FIGHTER.tradeable)
        assertEquals(CargoItem.values().size,CargoItem.restoreLots(List(CargoItem.LEGACY_COUNT){"0"}.joinToString(","))!!.size)
    }
}
