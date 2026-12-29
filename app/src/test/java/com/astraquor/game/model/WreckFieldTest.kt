package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class WreckFieldTest{
    @Test fun wreckPersistsAndCanBeResearchedOnlyOnce(){
        val field=WreckField();val origin=TrafficPoint(0.0,0.0,0.0)
        val id=requireNotNull(field.ship(0,"Тест",TrafficPoint(3000.0,4000.0,0.0),180f,2,45f,8f))
        var rewards=0
        assertFalse(field.research(0,id,TrafficPoint(-1.0,0.0,0.0)){rewards++;true})
        assertFalse(field.research(1,id,origin){rewards++;true})
        assertFalse(field.research(0,id,origin){false})
        assertTrue(field.research(0,id,origin){w->assertTrue(field.salvage(w)[CargoItem.CHIP.ordinal]>0);rewards++;true})
        assertEquals(1,rewards)
        val loaded=WreckField();assertTrue(loaded.restore(field.encode()))
        assertTrue(loaded.find(0,id)!!.researched)
        assertFalse(loaded.research(0,id,origin){rewards++;true})
        assertEquals(1,rewards)
        assertEquals(field.find(0,id),loaded.find(0,id))
    }
    @Test fun stationRuinsAreNotActiveStationsAndSurviveReset(){
        val field=WreckField()
        val stations=GalaxyCatalog.systems.flatMap{field.all(it.id)}.filter{it.kind==WreckField.Kind.STATION}
        assertEquals(3,stations.size)
        for(w in stations){
            val system=GalaxyCatalog.systems[w.sector]
            assertTrue(system.stations.isEmpty())
            assertTrue(system.researchSites.isEmpty())
        }
        field.reset()
        assertEquals(stations,GalaxyCatalog.systems.flatMap{field.all(it.id)}.filter{it.kind==WreckField.Kind.STATION})
    }
    @Test fun researchCreatesActualCollectableCargoWithoutDuplication(){
        val state=GameState();state.automaticCargo=false;state.cargo.fill(0)
        val p=state.pose;val sector=state.currentSystem.id
        val id=requireNotNull(state.wreckField.ship(sector,"Тест",TrafficPoint(p.x+1000,p.y,p.z),120f,1,0f,0f))
        val before=state.energy
        assertTrue(state.researchWreck(id));assertTrue(state.energy<before)
        assertFalse(state.researchWreck(id))
        assertEquals(1,state.cargoDebris.contacts(sector).size)
        assertEquals(1,state.collectDebrisBatch().containers)
        assertTrue(state.cargo[CargoItem.CHIP.ordinal]>0)
    }
}
