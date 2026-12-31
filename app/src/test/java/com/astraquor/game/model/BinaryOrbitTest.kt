package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.pow

class BinaryOrbitTest {
    private fun p(b:AltairSystem.Body)=TrafficPoint(b.x,b.y,b.z)

    @Test fun existingPairsMoveAndStayClear() {
        val systems=GalaxyCatalog.systems.filter{it.type==SystemType.BINARY}
        assertEquals(15,systems.size)
        for(s in systems){
            val initial=BinaryOrbit.at(s,0.0)
            val period=BinaryOrbit.period(s)
            val stars=initial.objects.filter{it.kind.stellar}.map{it.body}
            assertEquals(s.name,2,stars.size)
            val separation=p(stars[0]).distance(p(stars[1]))
            val ma=stars[0].radius.pow(1.4);val mb=stars[1].radius.pow(1.4)
            val centre=(p(stars[0])*ma+p(stars[1])*mb)*(1.0/(ma+mb))
            val fixed=s.objects.filter{!it.kind.stellar}.map{p(it.body) to (it.body.radius*(if(it.rings)2.5 else 1.0)+it.body.approachClearance)}+
                (s.stations+s.researchBodies+listOfNotNull(s.pirateBase)).map{p(it) to (it.radius+it.approachClearance)}
            for(i in 0..72){
                val current=BinaryOrbit.at(s,period*i/72.0)
                val moving=current.objects.filter{it.kind.stellar}.map{it.body}
                assertEquals(initial.bodies.map{it.name},current.bodies.map{it.name})
                assertEquals(s.objects.filter{!it.kind.stellar},current.objects.filter{!it.kind.stellar})
                assertEquals(s.stations,current.stations)
                assertEquals(separation,p(moving[0]).distance(p(moving[1])),.001)
                assertTrue(separation>moving.sumOf{it.radius+it.approachClearance})
                assertTrue(centre.distance((p(moving[0])*ma+p(moving[1])*mb)*(1.0/(ma+mb)))<.001)
                for(star in moving)for((pos,r) in fixed)
                    assertTrue(s.name,p(star).distance(pos)>star.radius+star.approachClearance+r)
                if(i==36)assertTrue(s.name,p(moving[0]).distance(p(stars[0]))>1000)
                if(i==72)assertTrue(s.name,p(moving[0]).distance(p(stars[0]))<.001)
            }
        }
    }

    @Test fun normalSystemsRemainUnchanged() {
        for(s in GalaxyCatalog.systems.filter{it.type!=SystemType.BINARY})
            assertSame(s,BinaryOrbit.at(s,1000.0))
    }
}
