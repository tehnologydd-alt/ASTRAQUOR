package com.astraquor.game.render

import org.junit.Assert.*
import org.junit.Test

class CarrierHangarTest{
    @Test fun twentyFourDistinctBerths(){
        val bay=CarrierHangar
        assertEquals(24,bay.berths.size)
        assertEquals(24,bay.berths.distinct().size)
        for(side in listOf(-1,1))for(deck in 0..1)
            assertEquals(6,bay.berths.count{it.side==side&&it.deck==deck})
    }
    @Test fun boundsArePhysicalAndLargeShipsRejected(){
        val bay=CarrierHangar
        val scout=VektarFleet.ships[0]
        val fighter=VektarFleet.ships[1]
        assertEquals(28f,bay.physicalSize(fighter).z,.001f)
        assertEquals(24,bay.capacity(scout))
        assertEquals(0,bay.capacity(ArkonM7.flightHull))
        for(craft in listOf(scout,fighter))for(berth in bay.berths.filter{bay.fits(craft,it.deck)}){
            val bounds=bay.bounds(craft)
            val (factor,offset)=bay.parkingTransform(craft,berth)
            val lo=bounds.min.cpy().scl(factor).add(offset)
            val hi=bounds.max.cpy().scl(factor).add(offset)
            assertTrue(lo.x>=berth.x-bay.width/2-.0001f)
            assertTrue(hi.x<=berth.x+bay.width/2+.0001f)
            assertTrue(lo.z>=berth.z-bay.length/2-.0001f)
            assertTrue(hi.z<=berth.z+bay.length/2+.0001f)
            assertTrue(lo.y>=berth.y)
            assertTrue(hi.y<=bay.ceiling(berth.deck))
        }
    }
    @Test fun cutawayUsesRealMeshes(){
        val craft=VektarFleet.ships[0]
        val deck=ArkonM7.hangarDeckPreview(0,craft)
        assertTrue(deck.faces.size>=craft.faces.size*6)
    }
}
