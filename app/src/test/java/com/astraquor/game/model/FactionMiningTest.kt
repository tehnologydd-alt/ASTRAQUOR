package com.astraquor.game.model

import com.astraquor.game.render.FactionTraffic
import org.junit.Assert.*
import org.junit.Test

class FactionMiningTest {
    @Test fun miningUsesUnreservedRealPortsAndOwnFactionModels(){
        val survey=SectorSurvey()
        val ids=mutableSetOf<Int>()
        val factions=mutableSetOf<Int>()
        val models=mutableSetOf<Int>()
        for(name in FactionTraffic.sectors){
            val base=FactionTraffic.create(name)
            val used=base.craft.flatMap{listOf(it.source.key,it.destination.key)}.toMutableSet()
            val system=GalaxyCatalog.get(name)
            for(c in FactionTraffic.miners(name,base,survey.all(name))){
                assertTrue(ids.add(c.id))
                assertTrue(used.add(c.source.key))
                assertEquals(c.source,c.destination)
                assertTrue(c.source.accepts(c.hull))
                assertTrue(system.stationKind(c.source.station) in listOf(StationKind.REFINERY,StationKind.TRADE))
                assertEquals(system.stationFaction,c.loadout!!.key.faction)
                assertTrue(c.loadout.key.mining)
                assertNotNull(c.mine)
                factions.add(c.loadout.key.faction)
                models.add(c.modelIndex)
            }
        }
        assertEquals(setOf(0,1,2,3),factions)
        assertEquals(setOf(4,5),models)
    }
    @Test fun mineToDockConservesSharedOreAndSavedMinerState(){
        val sector=GalaxyCatalog.systems.first{it.id>=6&&it.stations.size==1&&it.stationKind(0)==StationKind.REFINERY}.name
        // Isolate mining from ordinary freight so deliveredKg is raw ore.
        val base=SectorTraffic(emptyList())
        val deposits=SectorSurvey().all(sector)
        val world=FactionSectorWorld(sector,base,deposits)
        assertTrue(world.craft.isNotEmpty())
        val initial=deposits.sumOf{it.remaining.sum()}
        val clock=world.craft.first()
        var save:String?=null
        repeat(16_000){
            if(world.market.deliveredKg==0L){
                world.advance(.1f)
                if(save==null&&world.contacts.any{it.freightKg>0})save=world.encode()
            }
        }
        assertNotNull(save)
        assertTrue(world.market.deliveredKg>0)
        val removed=(initial-deposits.sumOf{it.remaining.sum()})*1000L
        assertEquals(removed,world.market.deliveredKg+world.contacts.sumOf{it.freightKg})
        val restored=FactionSectorWorld(sector,base,deposits)
        assertTrue(restored.restore(world.encode()))
        assertEquals(world.encode(),restored.encode())
        assertEquals(world.contacts.map{it.mineId},restored.contacts.map{it.mineId})
        assertTrue(restored.restore(save!!))
        assertTrue(restored.contacts.any{it.freightKg>0})
        assertTrue(restored.damage(clock.id,1_000_000))
        assertTrue(restored.contacts.none{it.id==clock.id})
        assertTrue(world.restore(restored.encode()))
        assertTrue(world.contacts.none{it.id==clock.id})
    }
}
