package com.astraquor.game.render

import com.astraquor.game.model.CelestialKind
import com.astraquor.game.model.GalaxyCatalog
import org.junit.Assert.*
import org.junit.Test

class PlanetAppearanceTest{
    @Test fun everyCatalogPlanetHasPersistentIndependentGeography(){
        val profiles=GalaxyCatalog.systems.flatMap{system->
            system.objects.mapIndexedNotNull{i,obj->
                if(obj.kind.stellar)null else PlanetAppearance.profile(system.id,i,obj.kind).also{
                    assertEquals(it,PlanetAppearance.profile(system.id,i,obj.kind))
                }
            }
        }
        assertTrue(profiles.size>300)
        assertEquals(profiles.size,profiles.map{it.seed}.distinct().size)
        for(kind in listOf(CelestialKind.TERRESTRIAL,CelestialKind.VOLCANIC,CelestialKind.ICE,CelestialKind.GAS,CelestialKind.ROCK)){
            assertEquals((0..4).toSet(),profiles.filter{it.kind==kind}.map{it.style}.toSet())
        }
    }
    @Test fun oceanAndContinentalWorldsHaveGenuinelyDifferentWaterCoverage(){
        val samples=(1..100).map{PlanetAppearance.profile(it,2,CelestialKind.TERRESTRIAL)}
            .distinctBy{it.style}.sortedBy{it.style}
        assertEquals(5,samples.size)
        for(p in samples)assertEquals(p.water,PlanetMaps.measuredWater(p),.055f)
        assertTrue(PlanetMaps.measuredWater(samples.first())>.78f)
        assertTrue(PlanetMaps.measuredWater(samples.last())<.25f)
    }
    @Test fun sameWorldRegeneratesIdenticallyButOtherWorldsDoNotReuseItsPixels(){
        for(kind in listOf(CelestialKind.TERRESTRIAL,CelestialKind.VOLCANIC,CelestialKind.ICE,CelestialKind.GAS,CelestialKind.ROCK,CelestialKind.MOON)){
            val a=PlanetAppearance.profile(3,1,kind)
            val b=(4..90).map{PlanetAppearance.profile(it,1,kind)}.first{it.style==a.style}
            val first=PlanetMaps.generate(a,128,128)
            val repeat=PlanetMaps.generate(a,128,128)
            val second=PlanetMaps.generate(b,128,128)
            assertArrayEquals(first.surface.rgba,repeat.surface.rgba)
            assertFalse(first.surface.rgba.contentEquals(second.surface.rgba))
            assertEquals(128*64*4,first.surface.rgba.size)
            val alpha=first.surface.rgba.indices.filter{it%4==3}.map{first.surface.rgba[it].toInt() and 255}
            assertTrue(alpha.all{it in 7..248})
            if(a.cloudy){
                val cloud=requireNotNull(first.clouds).rgba
                assertArrayEquals(cloud,requireNotNull(repeat.clouds).rgba)
                assertFalse(cloud.contentEquals(requireNotNull(second.clouds).rgba))
                val density=cloud.indices.filter{it%4==3}.map{cloud[it].toInt() and 255}
                assertTrue(density.any{it<10})
                assertTrue(density.any{it>120})
            }else assertNull(first.clouds)
        }
    }
    @Test fun weatherMovesRelativeToSurfaceAndUsesStableWorldSeed(){
        val p=PlanetAppearance.profile(3,1,CelestialKind.TERRESTRIAL)
        val start=PlanetAppearance.cloudRotation(p,.5f,0.0)
        val later=PlanetAppearance.cloudRotation(p,.5f,10.0)
        val relative=((later-start-5f+540f)%360f)-180f
        assertEquals(p.wind*10f,relative,.0002f)
        assertTrue(kotlin.math.abs(relative)>5f)
        assertTrue(later in 0f..360f)
    }
}
