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

    @Test fun freightRoutesCrossOnlyPermittedAdjacentSystems(){
        val e=InterstellarLogistics({null},{null},{_,_->false})
        for(home in GalaxyCatalog.systems.filter{it.stationFaction!=null}){
            for(route in e.routes(home)){
                assertEquals(home,route.first())
                assertTrue(route.size in 2..4)
                assertEquals(route.size,route.distinct().size)
                assertEquals(home.stationFaction,route.last().stationFaction)
                assertTrue(route.all{it.stationFaction==home.stationFaction||it.initialOwner==GalaxyOwner.NEUTRAL})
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

    @Test fun revokedAllianceCancelsJumpAndReturnsManifestWithoutDelivery(){
        val probe=InterstellarLogistics({null},{null},{_,_->true})
        fun fits(s:GalaxySystem):Boolean{
            val faction=s.stationFaction?:return false
            val h=AltairTraffic.hull(AltairTraffic.ship(true,InterstellarLogistics.MODEL,faction))
            val ports=if(s.id==0)StationPortLayout.allPorts else FactionTraffic.ports(s.name)
            return ports.any{it.accepts(h)}
        }
        val route=GalaxyCatalog.systems.asSequence().filter{fits(it)}.flatMap{probe.routes(it).asSequence()}
            .first{it.size==3&&fits(it.last())}
        val home=route.first();val dest=route.last();val bridge=route[1]
        val faction=home.stationFaction!!
        val ally=GalaxyOwner.values().first{it.fleetFaction!=null&&it.fleetFaction!=faction}
        val d=FactionDiplomacy()
        d.set(faction,ally.fleetFaction!!,FactionRelation.ALLIANCE)
        val nav=TerritoryNavigation(d){s->when(s.id){
            home.id,dest.id->home.initialOwner
            bridge.id->ally
            else->GalaxyOwner.PIRATE
        }}
        val a=StationEconomy(List(home.stations.size){StationKind.TRADE})
        val b=StationEconomy(List(dest.stations.size){StationKind.REFINERY})
        fun market(n:String)=when(n){home.name->a;dest.name->b;else->null}
        fun engine()=InterstellarLogistics(::market,::market,{_,_->true},nav)
        fun stock(m:StationEconomy)=(0 until m.stationCount).sumOf{i->CargoItem.values().sumOf{it.kg.toLong()*m.quantity(i,it)}}
        val original=stock(a)+stock(b);val target=stock(b)
        val e=engine()
        assertTrue(e.dispatch(home))
        repeat(2000){
            val r=e.encode().substringAfterLast('|').split(':')
            if(r[1]!="JUMP_OUT"||r[11]!=bridge.id.toString())e.advanceMissions(1.0,"")
        }
        val r=e.encode().substringAfterLast('|').split(':')
        assertEquals("JUMP_OUT",r[1]);assertEquals(bridge.id.toString(),r[11])
        d.set(faction,ally.fleetFaction!!,FactionRelation.WAR)
        assertTrue(e.routes(home).isEmpty())
        val loaded=engine()
        assertTrue(loaded.restore(e.encode()))
        repeat(2500){loaded.advanceMissions(1.0,"")}
        assertEquals(0L,loaded.deliveredKg)
        assertEquals(target,stock(b))
        assertEquals(original,stock(a)+stock(b))
        assertTrue(loaded.contacts(home.name).isEmpty())
        assertFalse(loaded.dispatch(home))
    }

    @Test fun legacyFreightRecordStillLoads(){
        val f=Fixture();val e=f.newEngine()
        assertTrue(e.dispatch(f.home))
        val saved=e.encode().split('|',limit=7)
        val record=saved[6].split(':').toMutableList()
        record[4]=record[4].split(',').take(CargoItem.LEGACY_COUNT).joinToString(",")
        val old=(listOf("1")+saved.subList(1,4)+record.take(10).joinToString(":")).joinToString("|")
        val loaded=f.newEngine()
        assertTrue(loaded.restore(old))
        assertEquals(e.encode(),loaded.encode())
        val v2=(listOf("2")+saved.subList(1,4)+record.take(12).joinToString(":")).joinToString("|")
        assertTrue(loaded.restore(v2))
        assertEquals(e.encode(),loaded.encode())
        val v3=(listOf("3")+saved.subList(1,5)+saved[6].split(':').take(13).joinToString(":")).joinToString("|")
        assertTrue(loaded.restore(v3))
        assertEquals(e.encode(),loaded.encode())
    }
}
