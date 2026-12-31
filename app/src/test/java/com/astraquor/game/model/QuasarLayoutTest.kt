package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.sqrt

class QuasarLayoutTest {
    private fun length(v:TrafficPoint)=sqrt(v.x*v.x+v.y*v.y+v.z*v.z)
    @Test fun onlyReservedSectorsHaveQuasars(){
        val ids=GalaxyCatalog.systems.filter{CosmicRegions.quasar(it.id)!=null}.map{it.id}
        assertEquals(2,ids.size)
        assertEquals(CosmicRegions.distribution.filterValues{it==CosmicRegions.Kind.QUASAR}.keys,ids.toSet())
        assertTrue(ids.all{it>=6})
        assertEquals(setOf(0,1),ids.map{CosmicRegions.quasar(it)!!.variant}.toSet())
        for(id in ids){
            val q=CosmicRegions.quasar(id)!!
            assertEquals(1.0,length(q.bearing),1e-8)
            assertEquals(1.0,length(q.axis),1e-8)
            assertEquals(q,CosmicRegions.quasar(id))
        }
    }
    @Test fun twoPreviewVariants(){
        assertNotEquals(CosmicRegions.previewQuasar(0),CosmicRegions.previewQuasar(1))
        assertNull(CosmicRegions.quasar(0))
    }
}
