package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class GalaxyEnvironmentTest{
    @Test fun backgroundsAreStableAndDistinct(){
        val systems=GalaxyCatalog.systems
        val profiles=systems.map(GalaxyEnvironment::profile)
        assertEquals(100,profiles.map{it.seed}.toSet().size)
        assertTrue(profiles.map{it.style}.toSet().size>=5)
        assertEquals(5,profiles.count{it.anomaly})
        assertEquals(NebulaStyle.ORIGINAL,profiles.first().style)
        val p=profiles[1]
        val stars=GalaxyEnvironment.stars(p)
        assertEquals(p.starCount,stars.size)
        assertEquals(stars,GalaxyEnvironment.stars(GalaxyEnvironment.profile(systems[1])))
        assertNotEquals(stars,GalaxyEnvironment.stars(profiles[2]))
        assertTrue(stars.all{sqrt(it.x*it.x+it.y*it.y+it.z*it.z) in 109.9f..135.1f})
    }
    @Test fun binarySystemsHaveTwoWorldSpaceLightDirections(){
        val system=GalaxyCatalog.systems.first{it.type==SystemType.BINARY}
        val field=GalaxyEnvironment.sunlight(system,0.0,0.0,0.0)
        assertEquals(2,field.rays.size)
        assertTrue(field.rays.all{abs(sqrt(it.x*it.x+it.y*it.y+it.z*it.z)-1f)<.0001f&&it.strength in .65f..1.50f})
        val red=GalaxyCatalog.systems.first{it.type==SystemType.RED_DWARF}
        val star=red.objects.first{it.kind.stellar}.body
        val ray=GalaxyEnvironment.sunlight(red,0.0,0.0,0.0).rays.single()
        val length=sqrt(star.x*star.x+star.y*star.y+star.z*star.z)
        assertEquals(1.0,(ray.x*star.x+ray.y*star.y+ray.z*star.z)/length,.0001)
        assertTrue(ray.colour.r>ray.colour.b)
    }
    @Test fun richBeltsHaveStablePhysicalDepositsAndBookmarkIds(){
        val belt=GalaxyCatalog.systems.first{it.type==SystemType.BELT}
        val survey=SectorSurvey()
        val deposits=survey.all(belt.name)
        assertEquals(24,deposits.size)
        assertEquals((0..23).toList(),deposits.map{it.id})
        assertEquals(deposits.map{it.snapshot()},SectorSurvey().all(belt.name).map{it.snapshot()})
        assertTrue(deposits.drop(12).all{it.remaining.sum()>0&&hypot(it.x,it.z)>40000.0})
        for(a in deposits)for(b in deposits)if(a.id!=b.id&&(a.id>=12||b.id>=12)){
            val d=sqrt((a.x-b.x).pow(2)+(a.y-b.y).pow(2)+(a.z-b.z).pow(2))
            assertTrue(d>a.safetyRadius+b.safetyRadius)
        }
        assertTrue(RouteBookmark.deposit(belt.name,23).valid)
        assertFalse(RouteBookmark.deposit(belt.name,24).valid)
        assertEquals(12,survey.all(GalaxyCatalog.systems.first().name).size)
        assertFalse(RouteBookmark.deposit(GalaxyCatalog.systems.first().name,12).valid)
    }
}
