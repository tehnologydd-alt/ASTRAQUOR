package com.astraquor.game.render

import com.astraquor.game.model.ShipSizeClass
import com.astraquor.game.model.TrafficHull
import org.junit.Assert.*
import org.junit.Test

class VektarStationsTest {
    @Test fun fourDistinctAngularStationsHaveFactionArmorAndClearPreviews(){
        val ships=VektarStations.ships
        assertEquals(4,ships.size)
        assertEquals(4,ships.map{it.name}.toSet().size)
        assertEquals(4,ships.map{it.faces.size}.toSet().size)
        for((i,ship) in ships.withIndex()){
            assertTrue(ship.name.contains("Вектаров"))
            assertTrue(ship.radius.isFinite()&&ship.radius>0f)
            assertTrue(ship.faces.size>1000)
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.CV_RED})
            assertTrue(ship.faces.any{it.surface==VektarFleet.Surface.CV_HULL})
            assertTrue(ship.faces.none{it.surface==VektarFleet.Surface.STATION_YELLOW})
            val preview=VektarStations.preview(i)
            assertTrue(preview.faces.size<ship.faces.size)
            assertTrue(preview.faces.none{it.surface in setOf(VektarFleet.Surface.STATION_FIELD,VektarFleet.Surface.STATION_RIPPLE,VektarFleet.Surface.STATION_BEAM)})
        }
    }
    @Test fun everyTypeHasThroughHangarsAndExternalBerths(){
        for(i in 0..3){
            val ports=VektarStations.ports(i)
            val small=if(i<2)1 else 2
            assertEquals(small,ports.count{it.size==ShipSizeClass.S})
            assertEquals(small,ports.count{it.size==ShipSizeClass.M})
            assertEquals(2,ports.count{it.size==ShipSizeClass.L})
            assertEquals(2,ports.count{it.size==ShipSizeClass.XL})
            assertEquals(ports.size,ports.map{it.key}.toSet().size)
            val samples=listOf(TrafficHull(28,20.0,8.0),TrafficHull(125,50.0,25.0),TrafficHull(340,130.0,70.0),TrafficHull(620,220.0,120.0))
            for(port in ports){
                assertTrue(port.accepts(samples[port.size.ordinal]))
                if(port.size.internal)assertTrue(port.approach.distance(port.departure)>port.length)
                else assertEquals(port.approach,port.departure)
            }
        }
    }
}
