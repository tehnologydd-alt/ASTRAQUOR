package com.astraquor.game.model

import com.astraquor.game.render.FactionTraffic
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class StationDistributionTest {
    private fun point(b:AltairSystem.Body)=TrafficPoint(b.x,b.y,b.z)

    @Test fun factionTerritoriesHaveVariableInfrastructureAndCapitalPositionsStayIntact(){
        val systems=GalaxyCatalog.systems
        val inhabited=systems.filter{it.stationFaction!=null}
        assertEquals(82,inhabited.size)
        assertEquals(18,systems.count{it.stations.isEmpty()})
        assertEquals(listOf(22,34,16,10),(1..4).map{n->inhabited.count{it.stations.size==n}})
        assertEquals(178,inhabited.sumOf{it.stations.size})
        assertEquals(AltairSystem.stations,GalaxyCatalog.get("Альтаир-7").stations)
        assertEquals(VegaStations.bodies,GalaxyCatalog.get(VegaStations.SECTOR).stations)
        assertEquals(SiriusStations.bodies,GalaxyCatalog.get(SiriusStations.SECTOR).stations)
        assertEquals(OrionStations.bodies,GalaxyCatalog.get(OrionStations.SECTOR).stations)
        val counts=StationDistribution.counts(systems)
        val rocks=SectorSurvey()
        for(system in inhabited.filter{it.id>=6}){
            val stations=system.stations
            assertEquals(counts[system.id],stations.size)
            assertEquals(stations,StationDistribution.place(system,stations.size))
            assertEquals(stations.size,stations.map{it.station!!.kind}.distinct().size)
            for((index,b) in stations.withIndex()){
                assertEquals(system.initialOwner,b.station!!.owner)
                assertTrue(AltairSystem.isStation(b))
                assertEquals(500.0,CelestialApproach.clearance(b),0.0)
                assertEquals(system.planets.size+system.researchSites.size+index,system.bodies.indexOf(b))
                assertTrue(RouteBookmark.body(system.bodies.indexOf(b),system.name).valid)
                assertTrue(b.centreDistance>b.radius+25_000.0)
                for(other in system.celestialBodies+stations.filter{it!=b}){
                    assertTrue(system.name,point(b).distance(point(other))>b.radius+other.radius+15_000.0)
                }
                for(rock in rocks.all(system.name)){
                    assertTrue(system.name,point(b).distance(TrafficPoint(rock.x,rock.y,rock.z))>b.radius+rock.radiusMetres+2000.0)
                }
            }
        }
    }

    @Test fun everyPopulatedSystemHasCompatiblePortsAndLocalShipsWithUniqueIds(){
        val ids=mutableSetOf<Int>()
        for(name in FactionTraffic.sectors){
            val system=GalaxyCatalog.get(name)
            val ports=FactionTraffic.ports(name)
            val fleet=FactionTraffic.create(name)
            assertTrue(name,fleet.craft.isNotEmpty())
            assertTrue(name,fleet.craft.any{!it.civilian})
            val used=mutableSetOf<Triple<Int,Boolean,Int>>()
            val touched=mutableSetOf<Int>()
            for(c in fleet.craft){
                assertTrue(name,ids.add(c.id))
                assertEquals(system.stationFaction,c.loadout!!.key.faction)
                for(port in listOf(c.source,c.destination).distinctBy{it.key}){
                    assertTrue(port in ports)
                    assertTrue(port.accepts(c.hull))
                    assertTrue(used.add(port.key))
                    touched.add(port.station)
                }
                if(system.stations.size==1){
                    assertNotNull(c.patrol)
                    assertEquals(c.source,c.destination)
                    val duration=fleet.cycleSeconds(c.id)
                    val samples=(0..80).map{fleet.sample(c.id,duration*it/80)}
                    assertTrue(samples.any{it.phase==TrafficPhase.TRANSIT&&it.position.distance(point(system.stations[0]))>10_000})
                    assertTrue(samples.any{it.phase==TrafficPhase.SERVICE})
                }else{
                    assertNull(c.patrol)
                    assertNotEquals(c.source.station,c.destination.station)
                }
            }
            assertEquals(name,system.stations.indices.toSet(),touched)
            if(system.stations.size>1)assertTrue(name,fleet.craft.any{it.civilian})
        }
    }

    @Test fun generatedWorldResumesSavedRouteWithoutChangingOtherSector(){
        val system=GalaxyCatalog.systems.first{it.id>=6&&it.stations.size==1}
        val state=GameState()
        state.sector=system.name
        state.advanceTraffic(.1f)
        val saved=state.encodeFactionTraffic(system.name)!!
        assertTrue(state.trafficContacts.isNotEmpty())
        val loaded=GameState()
        loaded.restoreFactionTraffic(system.name,saved)
        assertEquals(saved,loaded.encodeFactionTraffic(system.name))
        loaded.sector=system.name
        assertEquals(state.trafficContacts.map{it.id},loaded.trafficContacts.map{it.id})
        assertEquals(saved,loaded.encodeFactionTraffic(system.name))
        loaded.newGame()
        assertNull(loaded.encodeFactionTraffic(system.name))
    }
}
