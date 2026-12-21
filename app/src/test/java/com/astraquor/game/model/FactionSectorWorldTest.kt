package com.astraquor.game.model

import com.astraquor.game.render.FactionTraffic
import org.junit.Assert.*
import org.junit.Test

class FactionSectorWorldTest {
    @Test fun eachCapitalHasItsOwnCivilianAndMilitaryTrafficUsingRealPorts(){
        val ids=mutableSetOf<Int>()
        for(sector in FactionTraffic.capitalSectors){
            val faction=FactionTraffic.faction(sector)!!
            val route=FactionTraffic.create(sector)
            val ports=FactionTraffic.ports(sector)
            assertTrue(sector,route.craft.any{it.civilian})
            assertTrue(sector,route.craft.any{!it.civilian})
            val reserved=mutableSetOf<Triple<Int,Boolean,Int>>()
            val touched=mutableSetOf<Int>()
            for(c in route.craft){
                assertTrue(ids.add(c.id))
                assertEquals(faction,c.loadout!!.key.faction)
                for(p in listOf(c.source,c.destination)){
                    assertTrue(p in ports)
                    assertTrue(p.accepts(c.hull))
                    assertTrue(reserved.add(p.key))
                    touched.add(p.station)
                }
                assertNotEquals(c.source.station,c.destination.station)
                val duration=route.cycleSeconds(c.id)
                val samples=(0..400).map{route.sample(c.id,duration*it/400)}
                assertTrue(samples.all{it.faction==faction})
                assertTrue(samples.any{it.phase==TrafficPhase.TRANSIT})
                assertTrue(samples.any{it.phase==TrafficPhase.APPROACH})
                assertTrue(samples.any{it.phase==TrafficPhase.DEPARTURE})
                assertEquals(setOf(c.source.station,c.destination.station),samples.filter{it.phase==TrafficPhase.SERVICE}.map{it.station}.toSet())
                assertEquals(samples.first().position.x,samples.last().position.x,1e-6)
                assertEquals(samples.first().position.y,samples.last().position.y,1e-6)
                assertEquals(samples.first().position.z,samples.last().position.z,1e-6)
            }
            assertEquals(sector,(0..3).toSet(),touched)
        }
    }

    @Test fun clocksHealthDestructionAndPortsSurviveSave(){
        val sector=VegaStations.SECTOR
        val world=FactionSectorWorld(sector)
        val id=world.craft.first().id
        val start=world.contacts.first{it.id==id}
        repeat(400){world.advance(.1f)}
        assertNotEquals(start,world.contacts.first{it.id==id})
        val destroyed=world.craft.last().id
        assertTrue(world.damage(destroyed,1_000_000))
        assertTrue(world.contacts.none{it.id==destroyed})
        val saved=world.encode()
        val restored=FactionSectorWorld(sector)
        assertTrue(restored.restore(saved))
        assertEquals(saved,restored.encode())
        assertEquals(world.contacts.map{it.id},restored.contacts.map{it.id})
        for(port in FactionTraffic.ports(sector))assertEquals(world.canReserve(port),restored.canReserve(port))
        assertFalse(restored.restore("invalid"))
        assertEquals(saved,restored.encode())
    }

    @Test fun switchingSectorsCatchesUpOnlyElapsedTimeAndDoesNotReplaceAltair(){
        val state=GameState()
        val altair=state.altairWorld
        state.sector=VegaStations.SECTOR
        state.advanceTraffic(.1f)
        val vega=state.encodeFactionTraffic(VegaStations.SECTOR)
        assertNotNull(vega)
        assertTrue(state.trafficContacts.isNotEmpty())
        assertTrue(state.trafficContacts.all{it.faction==0})
        state.sector=SiriusStations.SECTOR
        state.advanceTraffic(.1f)
        assertTrue(state.trafficContacts.isNotEmpty())
        assertTrue(state.trafficContacts.all{it.faction==1})
        assertEquals(vega,state.encodeFactionTraffic(VegaStations.SECTOR))
        state.sector=VegaStations.SECTOR
        val returned=state.encodeFactionTraffic(VegaStations.SECTOR)
        assertNotEquals(vega,returned)
        state.sector=SiriusStations.SECTOR
        state.sector=VegaStations.SECTOR
        assertEquals(returned,state.encodeFactionTraffic(VegaStations.SECTOR))
        assertSame(altair,state.altairWorld)
        state.sector=GalaxyCatalog.systems.first{it.stations.isEmpty()}.name
        assertTrue(state.trafficContacts.isEmpty())
    }
}
