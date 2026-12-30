package com.astraquor.game.model

import com.astraquor.game.render.FactionTraffic
import com.astraquor.game.render.PlayerDockGeometry
import org.junit.Assert.*
import org.junit.Test

class GalaxyDockingTest{
    @Test fun everyStationHasACompatiblePhysicalXLPort(){
        val systems=GalaxyCatalog.systems.filter{it.stations.isNotEmpty()}
        assertEquals(178,systems.sumOf{it.stations.size})
        for(system in systems)for(i in system.stations.indices){
            val docks=FactionTraffic.ports(system.name,i).filter{PlayerDockGeometry.accepts(it)}
            assertTrue(system.name+" · "+system.stations[i].name,docks.isNotEmpty())
            assertTrue(docks.all{it.size==ShipSizeClass.XL&&it.station==i})
        }
    }
    @Test fun foreignCapitalInvitationsUseActualStationNamesAndReleaseOnCancel(){
        for(name in FactionTraffic.capitalSectors){
            val s=GameState();s.sector=name
            val index=s.currentSystem.stations.indices.first{i->s.stationPorts(i).any{PlayerDockGeometry.accepts(it)&&s.canReserveTrafficPort(it)}}
            val body=s.currentSystem.stations[index]
            val port=s.stationPorts(index).first{PlayerDockGeometry.accepts(it)&&s.canReserveTrafficPort(it)}
            val centre=TrafficPoint(body.x,body.y,body.z)
            val from=centre+(PlayerDockGeometry.approach(port)-centre).unit()*(body.radius+2200.0)
            s.restoreFlight(FlightMotion.Pose(x=from.x,y=from.y,z=from.z))
            val offer=s.dockingOffer()!!
            assertEquals(index,offer.station)
            assertEquals(ShipSizeClass.XL,offer.port.size)
            assertNull(s.requestDock(index))
            assertEquals(body.name,s.docking.stationName)
            assertTrue(s.encodeDocking().startsWith(s.currentSystem.id.toString()+"#"))
            assertFalse(s.canJumpTo(GalaxyCatalog.systems.first{it.name!=name}.name))
            assertTrue(s.abortDock())
            assertNull(s.dockingOffer())
        }
    }
    @Test fun actualStationMeshAllowsApproachAndDepartureInOtherFactions(){
        for(name in FactionTraffic.capitalSectors){
            val system=GalaxyCatalog.get(name)
            val port=FactionTraffic.ports(name).first{PlayerDockGeometry.accepts(it)}
            val body=system.stations[port.station]
            val centre=TrafficPoint(body.x,body.y,body.z)
            val approach=PlayerDockGeometry.approach(port)
            val berth=PlayerDockGeometry.berth(port)
            val from=centre+(approach-centre).unit()*(body.radius+2500.0)
            var p=FlightMotion.Pose(x=from.x,y=from.y,z=from.z)
            val pilot=DockingPilot{system.stations[it].name}
            val profile=EngineType.BASIC.profile(0)
            assertTrue(pilot.start(port,p,body,berth,approach,profile))
            var ticks=0
            while(!pilot.docked&&!pilot.paused&&ticks++<15000){
                val before=p
                p=pilot.advance(.1f,p){next->
                    val bodies=if(DockingPilot.inReservedCorridor(before,next,berth,approach))system.bodies.filterNot{it==body} else system.bodies
                    CelestialApproach.firstIntersection(before,next,bodies)?.body?.name}
            }
            assertTrue(name+" "+pilot.status,pilot.docked)
            assertTrue(TrafficPoint(p.x,p.y,p.z).distance(berth)<.01)
            assertEquals(body.name,pilot.stationName)
            assertTrue(pilot.depart(p,approach,profile))
            ticks=0
            while(pilot.locked&&!pilot.paused&&ticks++<15000){
                val before=p
                p=pilot.advance(.1f,p){next->
                    val bodies=if(DockingPilot.inReservedCorridor(before,next,berth,approach))system.bodies.filterNot{it==body} else system.bodies
                    CelestialApproach.firstIntersection(before,next,bodies)?.body?.name}
            }
            assertFalse(name+" "+pilot.status,pilot.locked)
            assertTrue(TrafficPoint(p.x,p.y,p.z).distance(approach)<.01)
        }
    }
    @Test fun localTradeAndRepairDoNotTouchAltairAndDockSaveIsSectorBound(){
        val s=GameState()
        val system=GalaxyCatalog.systems.first{it.id>=6&&it.stations.size==1&&it.stationKind(0)==StationKind.TRADE}
        s.sector=system.name
        val port=s.stationPorts(0).first{PlayerDockGeometry.accepts(it)&&s.canReserveTrafficPort(it)}
        val berth=PlayerDockGeometry.berth(port)
        val heading=Math.toDegrees(kotlin.math.atan2(-port.inward.x,port.inward.z)).toFloat()
        s.restoreFlight(DockingPilot.Nav(berth,heading,0f,0f).toPose())
        val savedDock="${system.id}#DOCKED,0,${port.number},0,0,0.0"
        s.restoreDocking(savedDock)
        assertEquals(0,s.dockedStation)
        val market=s.localStationMarket!!
        val oldAltair=s.altairWorld.market.encode()
        // Select cargo from this system's actual two-way commercial catalogue.
        val ore=CargoItem.values().first{item->
            item!=CargoItem.ARMOR_PANEL&&StationTradePolicy.buys(system.id,StationKind.TRADE,item)&&
                StationTradePolicy.sells(system.id,StationKind.TRADE,item)&&market.availableForSale(0,item)>=3
        }
        val initial=market.quantity(0,ore)
        val faction=requireNotNull(system.stationFaction)
        assertEquals(TradeAccess.REQUIRED,s.playerStationTradeAccess)
        assertFalse(s.buyCargo(ore,3))
        // Repair and docking are available without a trade permit at neutral relations.
        s.hp-=400
        val plates=market.quantity(0,CargoItem.ARMOR_PANEL)
        assertEquals(400,s.stationRepair())
        assertEquals(plates-1,market.quantity(0,CargoItem.ARMOR_PANEL))
        assertTrue(s.requestFactionTradePermit(faction))
        val money=s.credits;val price=s.cargoBuyUnit(ore)
        assertTrue(s.buyCargo(ore,3))
        assertEquals(initial-3,market.quantity(0,ore))
        assertEquals(money-price*3,s.credits)
        assertTrue(s.sellCargo(ore,2))
        assertEquals(initial-1,market.quantity(0,ore))
        assertEquals(oldAltair,s.altairWorld.market.encode())
        s.advanceTraffic(.1f)
        assertEquals(PortSignal.forOperation(PortOperation.OCCUPIED),s.stationSignals[port.key])
        val restored=GameState()
        restored.sector=system.name
        restored.restoreFactionTraffic(system.name,s.encodeFactionTraffic(system.name)!!)
        restored.restoreFlight(s.pose)
        restored.restoreDocking(s.encodeDocking())
        assertEquals(s.dockedStation,restored.dockedStation)
        assertEquals(s.docking.stationName,restored.docking.stationName)
        restored.sector=VegaStations.SECTOR
        restored.restoreDocking(savedDock)
        assertFalse(restored.docking.locked)
        assertTrue(s.departDock())
        assertEquals(0,s.maxCargoBuy(ore))
    }
    @Test fun npcWaitsAtReservedApproachUntilPlayerReleasesPort(){
        val sector=VegaStations.SECTOR
        val c=FactionTraffic.create(sector).craft.first{it.destination.size==ShipSizeClass.XL}
        val route=SectorTraffic(listOf(c),initialOffsets=false)
        var t=0.0
        while(t<route.cycleSeconds(c.id)){
            val p=route.sample(c.id,t)
            val n=route.sample(c.id,t+.05)
            if(p.phase==TrafficPhase.TRANSIT&&n.phase==TrafficPhase.APPROACH&&n.station==c.destination.station)break
            t+=.05
        }
        assertTrue(t<route.cycleSeconds(c.id))
        val world=FactionSectorWorld(sector,route)
        val legacy="${c.id}:$t:${NpcMaintenance(c.loadout!!).encode()}"
        assertTrue(world.restore(legacy))
        assertTrue(world.canReserve(c.destination))
        repeat(10){world.advance(.1f,playerPort=c.destination)}
        val waiting=world.contacts.first{it.id==c.id}
        assertEquals(TrafficPhase.TRANSIT,waiting.phase)
        assertTrue(waiting.waiting)
        assertTrue(world.canReserve(c.destination))
        world.advance(.1f)
        assertEquals(TrafficPhase.APPROACH,world.contacts.first{it.id==c.id}.phase)
        assertFalse(world.canReserve(c.destination))
    }
}
