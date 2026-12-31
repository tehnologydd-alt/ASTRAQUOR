package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.sqrt

class StellarEvolutionTest {
    @Test fun compactStarsReplaceThePrimary() {
        val systems=GalaxyCatalog.systems
        val pulsars=systems.filter{CosmicRegions.pulsar(it.id)!=null}
        val remnants=systems.filter{CosmicRegions.remnant(it.id)!=null}
        assertEquals(3,pulsars.size)
        assertEquals(4,remnants.size)
        assertEquals(4,remnants.map{CosmicRegions.remnant(it.id)!!.remnantIndex}.distinct().size)
        for(s in pulsars+remnants){
            val star=s.objects.filter{it.kind.stellar}.single().body
            // Pulsars use an enlarged gameplay scale; remnants stay compact.
            if(CosmicRegions.pulsar(s.id)!=null) {
                assertEquals(36_000.0,star.radius,.001)
            } else {
                assertEquals(3_500.0,star.radius,.001)
            }
            assertNotEquals(SystemType.BINARY,s.type)
            assertTrue(SolarStorms.sample(s,100.0).isEmpty())
            CosmicRegions.remnant(s.id)?.let{field->
                assertEquals(TrafficPoint(star.x,star.y,star.z),field.centre)
                assertTrue(field.radius>=star.radius*2.0)
                assertTrue(field.radius<=125_000.0)
                for(b in s.bodies.filter{it!=star}){
                    val ring=s.objects.any{it.body==b&&it.rings}
                    assertTrue(field.centre.distance(TrafficPoint(b.x,b.y,b.z))>field.radius+b.radius*(if(ring)2.5 else 1.0))
                }
            }
        }
    }
    @Test fun binaryStarsHaveIndependentClearance(){
        val binaries=GalaxyCatalog.systems.filter{it.type==SystemType.BINARY}
        assertEquals(15,binaries.size)
        for(s in binaries){
            val stars=s.objects.filter{it.kind.stellar}
            assertEquals(2,stars.size)
            fun distance(a:AltairSystem.Body,b:AltairSystem.Body):Double{
                val x=a.x-b.x;val y=a.y-b.y;val z=a.z-b.z
                return sqrt(x*x+y*y+z*z)
            }
            assertTrue(distance(stars[0].body,stars[1].body)>stars.sumOf{it.body.radius})
            for(star in stars)for(p in s.objects.filterNot{it.kind.stellar}){
                assertTrue(distance(star.body,p.body)>star.body.radius+p.body.radius*(if(p.rings)2.5 else 1.0))
            }
        }
    }
}
