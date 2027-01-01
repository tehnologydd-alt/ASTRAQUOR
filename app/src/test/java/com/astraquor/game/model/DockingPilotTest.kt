package com.astraquor.game.model

import com.astraquor.game.render.PlayerDockGeometry
import com.astraquor.game.render.StationPortLayout
import org.junit.Assert.*
import org.junit.Test

class DockingPilotTest{
    @Test fun legacyApproachEndsAtNewContactAndOldDockedSaveRemainsValid(){
        val port=StationPortLayout.allPorts.first{PlayerDockGeometry.accepts(it)}
        val body=AltairSystem.stations[port.station]
        val berth=PlayerDockGeometry.berth(port)
        val old=berth-port.inward*6.0
        val approach=PlayerDockGeometry.approach(port)
        val center=TrafficPoint(body.x,body.y,body.z)
        val from=center+(approach-center).unit()*(body.radius+2500.0)
        var p=FlightMotion.Pose(x=from.x,y=from.y,z=from.z)
        val pilot=DockingPilot()
        assertTrue(pilot.start(port,p,body,old,approach,EngineType.BASIC.profile(0)))
        val restored=DockingPilot()
        assertTrue(restored.restore(pilot.encode(),p,{_,_->port},{berth}))
        assertTrue(restored.resume())
        var ticks=0
        while(!restored.docked&&ticks++<15000)p=restored.advance(.1f,p){null}
        assertTrue(restored.docked)
        assertTrue(TrafficPoint(p.x,p.y,p.z).distance(berth)<.001)
        val legacy=DockingPilot()
        val oldPose=p.copy(x=old.x,y=old.y,z=old.z)
        assertTrue(legacy.restore(restored.encode(),oldPose,{_,_->port},{berth}))
        assertTrue(legacy.docked)
    }
    @Test fun pausedDepartureCanReturnToSameReservedBerth(){
        val port=StationPortLayout.allPorts.first{PlayerDockGeometry.accepts(it)}
        val body=AltairSystem.stations[port.station]
        val berth=PlayerDockGeometry.berth(port)
        val approach=PlayerDockGeometry.approach(port)
        val center=TrafficPoint(body.x,body.y,body.z)
        val from=center+(approach-center).unit()*(body.radius+2500.0)
        var pose=FlightMotion.Pose(x=from.x,y=from.y,z=from.z)
        val pilot=DockingPilot();val profile=EngineType.BASIC.profile(0)
        assertTrue(pilot.start(port,pose,body,berth,approach,profile))
        var ticks=0
        while(!pilot.docked&&ticks++<15000)pose=pilot.advance(.1f,pose){null}
        assertTrue(pilot.docked)
        assertTrue(pilot.depart(pose,approach,profile))
        assertFalse(pilot.canRedock(pose,berth,approach))
        repeat(20){pose=pilot.advance(.1f,pose){null}}
        pilot.pause()
        assertTrue(pilot.canRedock(pose,berth,approach))
        assertTrue(pilot.redock(pose,berth,approach,profile))
        assertEquals(port.key,pilot.port?.key)
        ticks=0
        while(!pilot.docked&&ticks++<15000)pose=pilot.advance(.1f,pose){null}
        assertTrue(pilot.docked)
        assertTrue(TrafficPoint(pose.x,pose.y,pose.z).distance(berth)<.01)
    }
    @Test fun temporaryObstacleDoesNotRequireManualResume(){
        val port=StationPortLayout.allPorts.first{PlayerDockGeometry.accepts(it)}
        val body=AltairSystem.stations[port.station]
        val berth=PlayerDockGeometry.berth(port)
        val approach=PlayerDockGeometry.approach(port)
        val center=TrafficPoint(body.x,body.y,body.z)
        val from=center+(approach-center).unit()*(body.radius+2500.0)
        fun pose(a:TrafficPoint)=FlightMotion.Pose(x=a.x,y=a.y,z=a.z)
        val p=pose(from)
        val pilot=DockingPilot()
        assertTrue(pilot.start(port,p,body,berth,approach,EngineType.BASIC.profile(0)))
        assertEquals(p,pilot.advance(.1f,p){"NPC"})
        assertFalse(pilot.paused)
        assertEquals("NPC",pilot.obstruction)
        pilot.advance(.1f,p){null}
        assertEquals("",pilot.obstruction)
        assertTrue(DockingPilot.inReservedCorridor(pose(approach),pose(berth),berth,approach))
        assertTrue(DockingPilot.inReservedCorridor(pose(berth),pose(approach),berth,approach))
        assertFalse(DockingPilot.inReservedCorridor(pose(approach+(approach-berth).unit()*20.0),pose(berth),berth,approach))
        pilot.pause()
        assertTrue(pilot.paused)
    }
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
                p=saved.advance(.1f,p){candidate->
                    val bodies=if(DockingPilot.inReservedCorridor(before,candidate,berth,approach))AltairSystem.bodies.filterNot{it==body} else AltairSystem.bodies
                    CelestialApproach.firstIntersection(before,candidate,bodies)?.body?.name}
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
