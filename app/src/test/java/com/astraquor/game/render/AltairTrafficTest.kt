package com.astraquor.game.render

import com.astraquor.game.model.*
import org.junit.Assert.*
import org.junit.Test

class AltairTrafficTest{
    @Test fun classCatalogueUsesActualLengths(){
        val military=List(4){race->RaceFleet.ships(race).map{ShipSizeClass.forLength(it.lengthMeters)}}
        assertEquals(listOf(listOf("S","S","S","M","L","XL"),listOf("S","S","M","L","XL","XL"),
            listOf("S","S","M","M","L","XL"),listOf("S","S","M","L","XL","XL")),
            military.map{classes->classes.map{it.name}})
        assertEquals(listOf("S","M","XL","XL","M","XL"),CivilianFleet.ships(2).map{ShipSizeClass.forLength(it.lengthMeters).name})
        assertEquals(ShipSizeClass.XL,ShipSizeClass.forLength(ArkonM7.LENGTH))
    }
    @Test fun everyTargonModelAndStationAppearsWithExclusiveCompatiblePorts(){
        val traffic=AltairTraffic.create()
        assertEquals(14,traffic.craft.size)
        assertEquals(5,traffic.craft.count{it.civilian})
        assertEquals((0..3).toSet(),traffic.craft.filter{it.civilian}.map{it.modelIndex}.toSet())
        assertEquals((0..5).toSet(),traffic.craft.filter{!it.civilian}.map{it.modelIndex}.toSet())
        val reserved=traffic.craft.flatMap{listOf(it.source,it.destination)}
        assertEquals(28,reserved.map{it.key}.distinct().size)
        assertEquals((0..3).toSet(),reserved.map{it.station}.toSet())
        assertEquals(12,reserved.count{it.size.internal})
        assertEquals(16,reserved.count{!it.size.internal})
        for(c in traffic.craft){
            assertTrue(c.source.accepts(c.hull));assertTrue(c.destination.accepts(c.hull))
            assertTrue(c.source.size.internal==c.hull.size.internal)
        }
        assertEquals(28,StationPortLayout.allPorts.size)
    }
    @Test fun movementContinuousAndAllServiceStagesReached(){
        val traffic=AltairTraffic.create()
        val initial=traffic.snapshot(0.0)
        assertEquals(14,initial.size)
        assertTrue(initial.any{it.phase==TrafficPhase.SERVICE})
        assertTrue(initial.any{it.phase==TrafficPhase.TRANSIT})
        for(c in traffic.craft){
            val cycle=traffic.cycleSeconds(c.id)
            val start=initial.first{it.id==c.id}
            val end=traffic.snapshot(cycle).first{it.id==c.id}
            assertTrue(start.position.distance(end.position)<.001)
            val phases=mutableSetOf<TrafficPhase>()
            val stations=mutableSetOf<Int>()
            var prev=start
            var t=0.0
            while(t<cycle){
                t+=1.0
                val next=traffic.snapshot(t).first{it.id==c.id}
                assertTrue(next.position.x.isFinite()&&next.position.y.isFinite()&&next.position.z.isFinite())
                assertTrue("Discontinuous "+c.name,prev.position.distance(next.position)<=c.cruiseSpeed+1.0)
                if(next.phase==TrafficPhase.SERVICE){
                    stations.add(next.station)
                    val port=if(next.station==c.source.station)c.source else c.destination
                    assertTrue(next.position.distance(port.berth(c.hull))<.001)
                }
                phases.add(next.phase);prev=next
            }
            // Scheduled transport and patrol routes have no mining stop.\n            assertEquals(setOf(TrafficPhase.SERVICE,TrafficPhase.DEPARTURE,\n                TrafficPhase.TRANSIT,TrafficPhase.APPROACH),phases)
            assertEquals(setOf(c.source.station,c.destination.station),stations)
        }
    }
}
