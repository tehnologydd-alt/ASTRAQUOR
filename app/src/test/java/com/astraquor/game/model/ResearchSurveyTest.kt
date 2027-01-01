package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class ResearchSurveyTest{
    @Test fun exactlyThirtySystemsContainOneRareSite(){
        val all=GalaxyCatalog.systems
        val occupied=all.filter{it.researchSites.isNotEmpty()}
        assertEquals(30,occupied.size)
        assertEquals(70,all.size-occupied.size)
        assertTrue(occupied.all{it.researchSites.size==1})
        assertTrue(all.filter{it.type==SystemType.ANOMALOUS}.all{it.researchSites.size==1})
        assertTrue(all.first().researchSites.isEmpty())
        val sites=occupied.flatMap{it.researchSites}
        assertEquals(30,sites.map{it.systemId}.distinct().size)
        assertEquals(ResearchKind.values().toSet(),sites.map{it.kind}.toSet())
        for(system in occupied){
            val site=system.researchSites.single()
            assertEquals(site,ResearchSite.place(system.copy(researchSites=emptyList()),site.kind))
            assertTrue(site.body.centreDistance>150_000)
            for(b in system.planets+system.stations){
                val d=sqrt((b.x-site.body.x).pow(2)+(b.y-site.body.y).pow(2)+(b.z-site.body.z).pow(2))
                assertTrue(d>site.body.radius*2+b.radius*2.6+30_000)
            }
            val index=system.bodies.indexOf(site.body)
            // Existing anomaly IDs precede newly attached stations in non-Altair systems.
            // Preserve the index used by older saved routes, including Vega's anomaly.
            assertEquals(system.planets.size,index)
            assertEquals(system.stations,system.bodies.drop(index+1))
            val bookmark=RouteBookmark.body(index,system.name)
            assertTrue(bookmark.valid)
            assertEquals(site.body,bookmark.body)
            val restored=RouteBookmarks()
            restored.restore("${system.name}|BODY|${system.planets.size}")
            assertEquals(listOf(bookmark),restored.all)
            assertEquals(site.body,restored.all.single().body)
        }
    }
    @Test fun scanApproachResearchAndSaveOnlyOneArtifact(){
        val system=GalaxyCatalog.systems.first{it.researchSites.isNotEmpty()}
        val site=system.researchSites.single()
        val s=GameState()
        s.sector=system.name
        val b=site.body
        assertFalse(s.knownBody(b))
        assertFalse(s.study(site))
        val far=FlightMotion.Pose(x=b.x+b.radius+70_000,y=b.y,z=b.z)
        s.restoreFlight(far)
        assertTrue(s.scan())
        assertFalse(s.knownBody(b))
        assertFalse(s.research.identified(site,far,1))
        s.restoreFlight(far.copy(x=b.x+b.radius+15_000))
        assertTrue(s.scan())
        assertTrue(s.knownBody(b))
        assertTrue(s.canStartPlanetRoute(b))
        assertFalse(s.canStudy(site))
        s.restoreFlight(far.copy(x=b.x+b.radius+7_000))
        assertTrue(s.research.identified(site,s.pose,1))
        assertTrue(s.canStudy(site))
        val energy=s.energy
        assertTrue(s.study(site))
        if(site.kind==ResearchKind.RELIC){
            assertEquals(0,s.homeCampaign.progress)
            repeat(125){s.advanceFlight(.1f)}
        }
        assertEquals(energy-ResearchSite.STUDY_ENERGY,s.energy)
        assertFalse(s.study(site))
        assertEquals(1,s.research.entries.size)
        val loaded=ResearchLedger()
        loaded.restore(s.research.encode()+";0:2;999:2;invalid")
        assertEquals(listOf(site),loaded.entries)
        assertFalse(loaded.finish(site))
        assertEquals(1,loaded.signatures)
        s.newGame()
        assertEquals(0,s.research.entries.size)
    }
    @Test fun scoutIdentifiesNearbyAnomalyWithoutCompletingResearch(){
        val system=GalaxyCatalog.systems.first{it.researchSites.isNotEmpty()}
        val site=system.researchSites.single();val b=site.body
        val ledger=ResearchLedger()
        val far=FlightMotion.Pose(x=b.x+b.radius+70_000,y=b.y,z=b.z)
        ledger.discover(system)
        assertEquals(0,ledger.classifyFromScout(system,far))
        assertFalse(ledger.identified(site,far,1))
        assertEquals(1,ledger.classifyFromScout(system,far.copy(x=b.x+b.radius+25_000)))
        assertTrue(ledger.identified(site,far,1))
        assertFalse(ledger.complete(site))
        assertTrue(ledger.entries.isEmpty())
        val loaded=ResearchLedger();loaded.restore(ledger.encode())
        assertTrue(loaded.identified(site,far,1))
        assertFalse(loaded.complete(site))
        assertFalse(loaded.canStudy(site,far))
    }
    @Test fun sweptGuardProtectsAnomaliesAndAllowsRetreat(){
        val system=GalaxyCatalog.systems.first{it.researchSites.isNotEmpty()}
        val site=system.researchSites.single();val b=site.body
        val from=FlightMotion.Pose(x=b.x+b.radius+12_000,y=b.y,z=b.z)
        val inside=from.copy(x=b.x)
        assertEquals(b,CelestialApproach.firstIntersection(from,inside,system.bodies)?.body)
        assertNull(CelestialApproach.firstIntersection(inside,from,system.bodies))
        assertTrue(TacticalSectorMap.visible(MapKind.ANOMALY,null,setOf(MapLayer.NAVIGATION)))
        assertFalse(TacticalSectorMap.visible(MapKind.ANOMALY,null,setOf(MapLayer.FLEET)))
    }
}
