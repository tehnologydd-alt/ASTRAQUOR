package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.sqrt

class PulsarLayoutTest {
    @Test fun onlyReservedSectorsHavePulsars(){
        val ids=GalaxyCatalog.systems.filter{CosmicRegions.pulsar(it.id)!=null}.map{it.id}
        assertEquals(3,ids.size)
        assertEquals(CosmicRegions.distribution.filterValues{it==CosmicRegions.Kind.PULSAR}.keys,ids.toSet())
        assertEquals(setOf(0,1,2),ids.map{CosmicRegions.pulsar(it)!!.variant}.toSet())
        for(id in ids){
            val p=CosmicRegions.pulsar(id)!!
            assertTrue(id>=6)
            assertNull(CosmicRegions.quasar(id))
            assertNull(CosmicRegions.nebula(id))
            assertEquals(1.0,sqrt(p.bearing.x*p.bearing.x+p.bearing.y*p.bearing.y+p.bearing.z*p.bearing.z),1e-8)
            assertTrue(p.period>3.0)
        }
        assertEquals(3,ids.map{CosmicRegions.pulsar(it)!!.period}.toSet().size)
    }
}
