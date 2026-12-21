package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class FactionDiplomacyTest{
    @Test fun accessRulesDistinguishIndependentSpaceFromNeutralRelations(){
        val diplomacy=FactionDiplomacy()
        val nav=TerritoryNavigation(diplomacy)
        val faction=0
        val own=GalaxyCatalog.systems.first{it.stationFaction==faction}
        val other=GalaxyCatalog.systems.first{it.stationFaction==1}
        val independent=GalaxyCatalog.systems.first{it.initialOwner==GalaxyOwner.NEUTRAL}
        val pirate=GalaxyCatalog.systems.first{it.initialOwner==GalaxyOwner.PIRATE}
        assertTrue(nav.canEnter(faction,true,own))
        assertTrue(nav.canEnter(faction,true,independent))
        assertFalse(nav.canEnter(faction,true,pirate))
        for(relation in FactionRelation.values()){
            assertTrue(diplomacy.set(faction,1,relation))
            assertEquals(relation,diplomacy.relation(1,faction))
            assertEquals(relation==FactionRelation.ALLIANCE,nav.canEnter(faction,true,other))
            assertTrue(nav.canEnter(faction,false,other))
            assertTrue(nav.canEnter(faction,false,pirate))
            assertFalse(nav.ownStation(faction,other))
        }
        assertEquals(FactionRelation.NEUTRAL,diplomacy.relation(faction,2))
    }
    @Test fun diplomacyPersistsAllSixPairsAndRejectsInvalidSaveAtomically(){
        val d=FactionDiplomacy()
        d.set(0,1,FactionRelation.ALLIANCE)
        d.set(1,3,FactionRelation.WAR)
        d.set(2,3,FactionRelation.TRUCE)
        val saved=d.encode()
        val restored=FactionDiplomacy()
        assertTrue(restored.restore(saved))
        assertEquals(saved,restored.encode())
        assertEquals(FactionRelation.ALLIANCE,restored.relation(1,0))
        assertEquals(FactionRelation.WAR,restored.relation(3,1))
        assertFalse(restored.restore("1|ALLIANCE"))
        assertEquals(saved,restored.encode())
        assertTrue(restored.restore(null))
        assertEquals(FactionRelation.NEUTRAL,restored.relation(0,1))
    }
    @Test fun everyActualRouteRespectsFactionPermissions(){
        val d=FactionDiplomacy()
        d.set(0,1,FactionRelation.ALLIANCE)
        d.set(0,2,FactionRelation.WAR)
        val nav=TerritoryNavigation(d)
        val start=GalaxyCatalog.systems.first{it.stationFaction==0}
        val civil=nav.paths(start,0,true)
        val military=nav.paths(start,0,false)
        assertTrue(civil.isNotEmpty())
        assertEquals(GalaxyCatalog.systems.size-1,military.size)
        assertTrue(civil.all{path->path.all{nav.canEnter(0,true,it)}})
        assertTrue((civil+military).all{p->p.zipWithNext().all{(a,b)->GalaxyCatalog.canJump(a.name,b.name)}})
    }
}
