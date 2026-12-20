package com.astraquor.game.model

import com.astraquor.game.render.PlayerDockGeometry
import com.astraquor.game.render.StationPortLayout
import org.junit.Assert.*
import org.junit.Test

class DockingPilotTest{
    @Test fun realM7UsesExternalBerthsAndCanDepart(){
        val fitting=StationPortLayout.allPorts.filter{PlayerDockGeometry.accepts(it)}
        assertTrue(fitting.isNotEmpty())
        assertTrue(fitting.all{it.size==ShipSizeClass.XL})
        for(port in fitting){
            val body=AltairSystem.stations[port.station]
            val center=TrafficPoint(body.x,body.y,body.z)
            val approach=PlayerDockGeometry.approach(port)
            val berth=PlayerDockGeometry.berth(port)
            val from=center+(approach-center).unit()*(body.radius+2500.0)
            var p=FlightMotion.Pose(x=from.x,y=from.y,z=from.z)
            val pilot=DockingPilot()
            val profile=EngineType.BASIC.profile(0)
            assertTrue(pilot.start(port,p,body,berth,approach,profile))
            repeat(20){p=pilot.advance(.1f,p){null}}
            val saved=DockingPilot()
            assertTrue(saved.restore(pilot.encode(),p,{_,_->port},{berth}))
            assertTrue(saved.paused)
            assertTrue(saved.resume())
            var ticks=0
            while(!saved.docked&&!saved.paused&&ticks++<15000){
                val before=p
                p=saved.advance(.1f,p){candidate->CelestialApproach.firstIntersection(before,candidate)?.body?.name}
                assertTrue(TrafficPoint(p.x,p.y,p.z).distance(TrafficPoint(before.x,before.y,before.z))<=profile.forward*.1+1.0)
            }
            assertTrue("Station ${port.station} dock ${port.number}: ${saved.status}",saved.docked)
            assertEquals(0,p.speed)
            assertTrue(TrafficPoint(p.x,p.y,p.z).distance(berth)<.01)
            val docked=DockingPilot()
            assertTrue(docked.restore(saved.encode(),p,{_,_->port},{berth}))
            assertTrue(docked.docked)
            assertTrue(docked.depart(p,approach,profile))
            ticks=0
            while(docked.locked&&ticks++<15000){p=docked.advance(.1f,p){null}}
            assertFalse(docked.locked)
            assertTrue(TrafficPoint(p.x,p.y,p.z).distance(approach)<.01)
        }
    }
}
