package com.astraquor.game.model

import com.astraquor.game.render.AltairTraffic
import com.astraquor.game.render.FactionTraffic
import com.astraquor.game.render.StationPortLayout
import org.junit.Assert.*
import org.junit.Test

class InterstellarLogisticsTest{
    private class Fixture{
        private val probe=InterstellarLogistics({null},{null},{_,_->false})
        private fun ports(s:GalaxySystem)=if(s.id==0)StationPortLayout.allPorts else FactionTraffic.ports(s.name)
        private fun fits(s:GalaxySystem)=ports(s).any{it.accepts(AltairTraffic.hull(AltairTraffic.ship(true,1,s.stationFaction!!)))}
        val home=GalaxyCatalog.systems.first{s->s.stationFaction!=null&&fits(s)&&probe.routes(s).any{fits(it.last())}}
        val dest=probe.routes(home).first{fits(it.last())}.last()
        val a=StationEconomy(List(home.stations.size){StationKind.TRADE})
        val b=StationEconomy(List(dest.stations.size){StationKind.REFINERY})
        var destFree=false
        fun newEngine()=InterstellarLogistics(
            {n->when(n){home.name->a;dest.name->b;else->null}},
            {n->when(n){home.name->a;dest.name->b;else->null}},
            {n,_->n==home.name||n==dest.name&&destFree}
        )
        fun stock(m:StationEconomy)= (0 until m.stationCount).sumOf{s->
            CargoItem.values().sumOf{it.kg.toLong()*m.quantity(s,it)}
        }
        fun balance(m:StationEconomy)=(0 until m.stationCount).sumOf{m.balance(it).toLong()}
        val id=InterstellarLogistics.FIRST_ID+home.id
    }

    @Test fun freightRoutesOnlyCrossAdjacentOwnSystems(){
        val e=InterstellarLogistics({null},{null},{_,_->false})
        for(home in GalaxyCatalog.systems.filter{it.stationFaction!=null}){
            for(route in e.routes(home)){
                assertEquals(home,route.first())
                assertTrue(route.size in 2..4)
                assertEquals(route.size,route.distinct().size)
                assertTrue(route.all{it.stationFaction==home.stationFaction})
                assertTrue(route.zipWithNext().all{(a,b)->GalaxyCatalog.canJump(a.name,b.name)})
            }
        }
    }

    @Test fun realCargoWaitsForPortAndSurvivesSaveWithoutDoubleDelivery(){
        val f=Fixture()
        val e=f.newEngine()
        val stock=f.stock(f.a)+f.stock(f.b)
        val destStock=f.stock(f.b)
        val credits=f.balance(f.a)+f.balance(f.b)
        assertTrue(e.dispatch(f.home))
        assertFalse(e.dispatch(f.home)) // no second ship with the same serial
        val manifest=e.contacts(f.home.name).single().freightKg
        assertTrue(manifest in 5000L..120000L)
        assertEquals(stock-manifest,f.stock(f.a)+f.stock(f.b))
        assertEquals(destStock,f.stock(f.b))
        assertEquals(1,e.blockedPorts(f.home.name).size)
        repeat(1500){e.advanceMissions(1.0,"")}
        assertTrue(e.contacts(f.dest.name).single().waiting)
        assertEquals(0L,e.deliveredKg)
        assertEquals(destStock,f.stock(f.b))
        assertTrue(e.blockedPorts(f.dest.name).isEmpty())
        assertTrue(e.blockedPorts(f.home.name).isEmpty())
        val saved=e.encode()
        val loaded=f.newEngine()
        assertTrue(loaded.restore(saved))
        assertEquals(saved,loaded.encode())
        assertEquals(manifest,loaded.contacts(f.dest.name).single().freightKg)
        f.destFree=true
        repeat(3000){loaded.advanceMissions(1.0,"")}
        assertEquals(manifest,loaded.deliveredKg)
        assertEquals(stock,f.stock(f.a)+f.stock(f.b))
        assertEquals(credits,f.balance(f.a)+f.balance(f.b))
        assertTrue(loaded.contacts(f.home.name).isEmpty())
        assertTrue(loaded.contacts(f.dest.name).isEmpty())
        val done=loaded.encode()
        repeat(30){loaded.advanceMissions(1.0,"")}
        assertEquals(done,loaded.encode())
        assertTrue(loaded.dispatch(f.home)) // same freighter is reused
        assertEquals(f.id,loaded.contacts(f.home.name).single().id)
    }

    @Test fun rejectedOrdersAndDestroyedFreightDoNotMintCargoOrReplacementShips(){
        val f=Fixture();val e=f.newEngine()
        val original=f.stock(f.a)+f.stock(f.b)
        assertTrue(e.dispatch(f.home))
        val mass=e.contacts(f.home.name).single().freightKg
        assertTrue(e.damage(f.id,1_000_000))
        assertTrue(e.contacts(f.home.name).isEmpty())
        assertTrue(e.blockedPorts(f.home.name).isEmpty())
        assertFalse(e.dispatch(f.home))
        val saved=e.encode()
        val loaded=f.newEngine();assertTrue(loaded.restore(saved))
        assertEquals(saved,loaded.encode())
        assertFalse(loaded.dispatch(f.home))
        repeat(100){loaded.advanceMissions(1.0,"")}
        assertEquals(original-mass,f.stock(f.a)+f.stock(f.b))
        assertEquals(0L,loaded.deliveredKg)
        assertFalse(loaded.restore("corrupt"))
        assertEquals(saved,loaded.encode())
    }
}
