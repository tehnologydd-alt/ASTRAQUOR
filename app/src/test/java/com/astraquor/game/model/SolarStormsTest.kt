package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class SolarStormsTest{
    @Test fun waveReachesPlayerAndPlanets(){
        val s=GalaxyCatalog.systems.first()
        val origin=TrafficPoint(0.0,0.0,0.0)
        var warned=false;var passed=false;var flare=false;var quiet=false
        var previous:SolarStorms.Event?=null
        for(t in 0..800){
            val time=t*.25
            val events=SolarStorms.sample(s,time)
            val alert=SolarStorms.alert(s,time,origin)
            warned=warned||alert?.passing==false
            passed=passed||alert?.passing==true
            if(events.isEmpty())quiet=true
            val e=events.firstOrNull()
            if(e!=null){
                flare=flare||e.flare>.5f
                assertTrue(e.radius>=e.star.body.radius)
                assertTrue(e.opacity in 0f..1f)
                assertTrue(e.exposure(origin) in 0f..1f)
                val p=previous
                if(p!=null&&p.launched&&e.launched&&e.age>p.age)
                    assertTrue(abs(e.radius-p.radius-e.speed*.25)<.001)
                if(e.launched&&e.opacity>.05f){
                    assertTrue(e.exposure(e.centre+e.axis*e.radius)>.04f)
                    assertEquals(0f,e.exposure(e.centre+e.axis*(e.radius+e.width*2)),0f)
                }
            }
            previous=e
        }
        assertTrue(warned&&passed&&flare&&quiet)
    }
    @Test fun deterministicAndIndependent(){
        for(s in GalaxyCatalog.systems){
            val a=SolarStorms.sample(s,45.25)
            assertEquals(a,SolarStorms.sample(s,45.25))
            for(e in a)assertTrue(e.star.kind.stellar)
        }
        val binary=GalaxyCatalog.systems.first{it.type==SystemType.BINARY}
        var different=false
        for(t in 0..200){
            val e=SolarStorms.sample(binary,t.toDouble())
            if(e.size==2){assertNotEquals(e[0].age,e[1].age);different=true}
        }
        assertTrue(different)
    }
}
