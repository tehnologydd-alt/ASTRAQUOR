package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class PirateFleetTest{
    private val system=GalaxyCatalog.systems.first{it.initialOwner==GalaxyOwner.PIRATE}
    private val origin=TrafficPoint(0.0,0.0,0.0)
    @Test fun ransomSurvivesSaveAndRefusalMakesRaidHostile(){
        val fleet=PirateFleet();val debris=CargoDebris()
        repeat(240){if(!fleet.demand(system.name))fleet.advance(1.0,system,origin,true,emptyList(),debris,{null},{})}
        assertTrue(fleet.demand(system.name))
        assertTrue(fleet.contacts(system.name).all{it.pirate&&!it.pirateHostile})
        val restored=PirateFleet();restored.restore(fleet.encode())
        assertTrue(restored.demand(system.name))
        assertTrue(restored.answer(system.name,false))
        assertTrue(restored.contacts(system.name).all{it.pirateHostile})
        assertFalse(restored.answer(system.name,true))
    }
    @Test fun cargoCanBeCollectedByRaiderWithoutDuplicatingLots(){
        val fleet=PirateFleet();val debris=CargoDebris()
        val transport=TrafficContact(123,"Транспорт",true,0,TrafficHull(120,40.0,25.0),origin,0f,0f,TrafficPhase.TRANSIT,0,"","",freightKg=12_000)
        var releases=0
        repeat(240){
            if(fleet.contacts(system.name).sumOf{it.freightKg}==12_000L)return@repeat
            fleet.advance(1.0,system,origin,true,listOf(transport),debris,{
                if(releases++==0)IntArray(CargoItem.values().size).apply{this[CargoItem.STEEL.ordinal]=12} else null
            },{})
        }
        assertEquals(1,releases)
        val pirateMass=fleet.contacts(system.name).sumOf{it.freightKg}
        val remaining=debris.contacts(system.id).sumOf{(it.lots[CargoItem.STEEL]?:0)*1000L}
        assertEquals(12_000L,pirateMass+remaining)
    }
    @Test fun galaxyRaidsRunInMultipleSectorsWithoutPlayer(){
        val fleet=PirateFleet();val debris=CargoDebris()
        val current=GalaxyCatalog.systems.first()
        val visited=mutableSetOf<Int>()
        repeat(650){
            fleet.advanceGalaxy(1.0,current,origin,false,{emptyList()},debris,{_,_->null},{})
            val active=GalaxyCatalog.systems.filter{fleet.contacts(it.name).isNotEmpty()}
            assertTrue(active.size<=PirateFleet.MAX_GALAXY_RAIDS)
            visited.addAll(active.map{it.id})
        }
        val occupied=GalaxyCatalog.systems.filter{fleet.contacts(it.name).isNotEmpty()}
        assertTrue(visited.size>=2)
        val ids=occupied.flatMap{fleet.contacts(it.name).map{c->c.id}}
        assertEquals(ids.size,ids.distinct().size)
        val copy=PirateFleet();copy.restore(fleet.encode())
        assertEquals(ids,occupied.flatMap{copy.contacts(it.name).map{c->c.id}})
    }
    @Test fun newGalaxySessionCannotSpawnImmediateRaid(){
        val fleet=PirateFleet();val debris=CargoDebris()
        repeat(89){fleet.advanceGalaxy(1.0,system,origin,true,{emptyList()},debris,{_,_->null},{})}
        assertTrue(GalaxyCatalog.systems.all{fleet.contacts(it.name).isEmpty()})
        assertFalse(fleet.demand(system.name))
    }
}
