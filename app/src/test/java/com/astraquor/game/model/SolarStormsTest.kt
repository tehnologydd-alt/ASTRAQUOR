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
        var quietTicks=0
        val ticks=((SolarStorms.period(s.id,0)+70.0)*4).toInt()
        for(t in 0..ticks){
            val time=t*.25
            val events=SolarStorms.sample(s,time)
            val alert=SolarStorms.alert(s,time,origin)
            warned=warned||alert?.passing==false
            passed=passed||alert?.passing==true
            if(events.isEmpty()){quiet=true;quietTicks++}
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
                    val equator=TrafficPoint(e.waveAxis.z,0.0,-e.waveAxis.x).unit()
                    assertTrue(e.exposure(e.centre+equator*e.radius)>.04f)
                    assertEquals(0f,e.exposure(e.centre+equator*(e.radius+e.width*2)),0f)
                    assertEquals(0f,e.exposure(e.centre+e.waveAxis*e.radius),0f)
                }
            }
            previous=e
        }
        assertTrue(warned&&passed&&flare&&quiet)
        assertTrue(quietTicks>ticks*.94)
        assertTrue(SolarStorms.period(s.id,0)>=2700.0)
    }
    @Test fun previewFindsNextRealFlareWithoutAnArbitrarySearchLimit(){
        for(system in GalaxyCatalog.systems){
            val start=SolarStorms.nextFlareStart(system,10_000.0)
            if(start==null){
                assertTrue(SolarStorms.sample(system,10_000.0).isEmpty())
                continue
            }
            assertTrue(start>=10_000.0)
            assertTrue(SolarStorms.sample(system,start).any{it.age<.001})
        }
        val system=GalaxyCatalog.systems.first()
        val start=requireNotNull(SolarStorms.nextFlareStart(system))
        assertTrue("The previous 1600-second preview window is too short",start>1600.0)
        assertTrue(SolarStorms.sample(system,start).any{it.age<.001})
    }
    @Test fun equalAbsoluteDrainTimesDifferentShieldCapacities(){
        val step=.05
        var loss=0
        for(i in -56..56){
            val x=i*step/2.8
            val exposure=((1-x*x).coerceAtLeast(0.0).let{it*it}).toFloat()
            loss+=SolarStorms.shieldDrain(exposure,step)
        }
        assertTrue(loss in 14_800..15_100)
        assertTrue(6000-loss<0)
        assertTrue(31_000-loss>15_000)
        assertTrue(72_500-loss>57_000)
        assertEquals(0.0,SolarStorms.beltStrength(1.0),0.0)
        assertEquals(1.0,SolarStorms.beltStrength(0.0),0.0)
        assertTrue(SolarStorms.beltStrength(.4) in 0.3..0.8)
    }
    @Test fun actualNpcDrainNeverDamagesArmorOrHull(){
        val fit=NpcShipyard.commission(24000,FleetHullKey(0,false,0))
        val ship=NpcMaintenance(fit)
        val hull=ship.hull;val armor=ship.armor;val initial=ship.shield
        assertEquals(initial,ship.drainShield(Int.MAX_VALUE))
        assertEquals(0,ship.shield)
        assertEquals(hull,ship.hull)
        assertEquals(armor,ship.armor)
        assertEquals(0,ship.drainShield(5000))
        ship.recover((fit.shieldDelay+1f).toDouble())
        assertTrue(ship.shield>0)
    }
    @Test fun deterministicAndIndependent(){
        for(s in GalaxyCatalog.systems){
            val a=SolarStorms.sample(s,45.25)
            assertEquals(a,SolarStorms.sample(s,45.25))
            for(e in a)assertTrue(e.star.kind.stellar)
        }
        val binary=GalaxyCatalog.systems.first{it.type==SystemType.BINARY}
        val firstByStar=mutableMapOf<String,Int>()
        for(t in 0..(SolarStorms.period(binary.id,binary.objects.lastIndex)+100).toInt()){
            for(e in SolarStorms.sample(binary,t.toDouble()))if(e.age<2.0)
                firstByStar.putIfAbsent(e.star.body.name,t)
        }
        assertEquals(2,firstByStar.size)
        assertEquals(2,firstByStar.values.distinct().size)
    }
}
