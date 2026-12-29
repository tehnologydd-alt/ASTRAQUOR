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
}
