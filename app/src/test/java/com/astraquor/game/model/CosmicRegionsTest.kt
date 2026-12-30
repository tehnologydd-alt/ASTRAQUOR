package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class CosmicRegionsTest{
    @Test fun layoutIsStableAndMatchesPlan(){
        val kinds=CosmicRegions.distribution.values.groupingBy{it}.eachCount()
        assertEquals(100,kinds.values.sum())
        assertEquals(65,kinds[CosmicRegions.Kind.ORDINARY]?:0)
        assertEquals(12,kinds[CosmicRegions.Kind.COLOURED_NEBULA]?:0)
        assertEquals(6,kinds[CosmicRegions.Kind.DARK_NEBULA]?:0)
        assertEquals(8,kinds[CosmicRegions.Kind.BINARY]?:0)
        assertEquals(4,kinds[CosmicRegions.Kind.REMNANT]?:0)
        assertEquals(3,kinds[CosmicRegions.Kind.PULSAR]?:0)
        assertEquals(2,kinds[CosmicRegions.Kind.QUASAR]?:0)
        val fields=GalaxyCatalog.systems.mapNotNull{CosmicRegions.nebula(it.id)}
        assertEquals(18,fields.size)
        assertEquals(listOf(4,4,4,6),CosmicRegions.Gas.values().map{gas->fields.count{it.gas==gas}})
        assertNull(CosmicRegions.nebula(0))
    }
    @Test fun interferenceRecoversBeyondCloud(){
        val field=GalaxyCatalog.systems.mapNotNull{CosmicRegions.nebula(it.id)}.first()
        val edge=field.centre+TrafficPoint(field.radius,0.0,0.0)
        assertEquals(1.0,field.density(field.centre),0.000001)
        assertEquals(0.0,field.density(edge),0.000001)
        assertEquals(1.0,field.sensorFactor(edge),0.000001)
        assertTrue(field.sensorFactor(field.centre)<1.0)
    }
}
