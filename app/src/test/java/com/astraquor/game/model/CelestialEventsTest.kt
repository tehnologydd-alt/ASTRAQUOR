package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class CelestialEventsTest {
    @Test fun cometHasStableTrackAndTail(){
        val system=GalaxyCatalog.systems.first()
        val timeline=CelestialEvents.Timeline()
        val star=system.objects.first{it.kind.stellar}.body
        var seen=0
        for(t in 0..300){
            val c=timeline.sample(system,t.toDouble()).comet?:continue
            seen++
            assertTrue(c.antiSun.dot((c.position-TrafficPoint(star.x,star.y,star.z)).unit())>.9999)
            assertTrue(c.velocity.length()>0)
            assertTrue(c.opacity in 0f..1f)
            for(b in system.bodies)assertTrue(c.position.distance(TrafficPoint(b.x,b.y,b.z))>b.radius+30_000)
        }
        assertTrue(seen>100)
    }
    @Test fun cometHasNoOpacityTimerOrPositionJump(){
        val system=GalaxyCatalog.systems.first()
        val timeline=CelestialEvents.Timeline()
        var prev=timeline.sample(system,0.0).comet!!
        for(t in 2..1800 step 2){
            val c=timeline.sample(system,t.toDouble()).comet!!
            assertEquals(1f,c.opacity,0f)
            assertTrue(c.position.distance(prev.position)<=8401.0)
            prev=c
        }
    }
    @Test fun cometGroupsShareColourButKeepDistinctSizeAndContinuousOrbits(){
        val system=GalaxyCatalog.systems.first()
        val timeline=CelestialEvents.Timeline()
        for(kind in CelestialEvents.CometKind.values()){
            val first=timeline.sample(system,0.0,kind,3).comets
            assertEquals(3,first.size)
            assertEquals(kind,first.first().kind)
            assertEquals(1,first.map{it.kind}.distinct().size)
            assertEquals(3,first.map{it.radius}.distinct().size)
            assertEquals(3,first.map{it.position}.distinct().size)
            var prior=first
            for(t in 2..1000 step 2){
                val group=timeline.sample(system,t.toDouble(),kind,3).comets
                for(i in group.indices){
                    assertEquals(prior[i].kind,group[i].kind)
                    assertEquals(1f,group[i].opacity,0f)
                    assertTrue(group[i].position.distance(prior[i].position)<=8401.0)
                }
                prior=group
            }
        }
        assertEquals(setOf(1,2,3),(0..99).map{CelestialEvents.cometCount(it)}.toSet())
    }
    @Test fun meteorsReachSurfaceAndExpire(){
        val system=GalaxyCatalog.systems.first()
        val timeline=CelestialEvents.Timeline()
        var quietFrames=0;var smallFlight=false;var largeFlight=false;var smallImpact=false;var largeImpact=false;var quiet=false
        for(t in 0..1500*4){
            val f=timeline.sample(system,t*.25)
            assertTrue(f.meteors.size<=CelestialEvents.MAX_METEORS)
            if(f.meteors.isEmpty()){quiet=true;quietFrames++}
            for(m in f.meteors){
                val surface=m.position.distance(TrafficPoint(m.body.x,m.body.y,m.body.z))-m.body.radius
                assertTrue(surface>=-.00001)
                if(m.flash>0){
                    assertTrue(abs(surface)<.00001)
                    assertEquals(0f,m.opacity,0f)
                    if(m.major)largeImpact=true else smallImpact=true
                }else if(m.opacity>0){
                    assertTrue(surface>0)
                    if(m.major)largeFlight=true else smallFlight=true
                }
            }
        }
        assertTrue(smallFlight&&largeFlight&&smallImpact&&largeImpact&&quiet)
        assertTrue(quietFrames>5400)
    }
    @Test fun productionCometsSpendMostOfOrbitBeyondLocalSpace(){
        val s=GalaxyCatalog.systems.first()
        val timeline=CelestialEvents.Timeline()
        var distant=0;var nearby=0
        for(t in 0..7200 step 15){
            val comet=timeline.sample(s,t.toDouble()).comet!!
            if(comet.position.length()>1_450_000.0)distant++ else nearby++
        }
        assertTrue(distant>nearby)
        assertTrue(nearby>0)
    }
    @Test fun reproducibleAcrossSectorChanges(){
        val timeline=CelestialEvents.Timeline()
        val system=GalaxyCatalog.systems.first()
        val expected=timeline.sample(system,160.25)
        for(other in GalaxyCatalog.systems){
            val a=timeline.sample(other,160.25)
            val b=CelestialEvents.Timeline().sample(other,160.25)
            assertEquals(a,b)
            assertTrue(a.meteors.size<=CelestialEvents.MAX_METEORS)
        }
        assertEquals(expected,timeline.sample(system,160.25))
    }
}
