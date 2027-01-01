package com.astraquor.game.model

import com.astraquor.game.render.PlayerDockGeometry
import org.junit.Assert.*
import org.junit.Test

class DockingInvitationTest{
    private fun nearStation(s:GameState,distance:Double):GameState.DockOffer{
        for(body in AltairSystem.stations){
            s.restoreFlight(FlightMotion.Pose(x=body.x,y=body.y,z=body.z+body.radius+distance))
            s.dockingOffer()?.let{return it}
        }
        error("No available XL berth")
    }
    @Test fun deployedAircraftDoNotBlockDockingOrRecall(){
        val s=GameState()
        val station=s.currentSystem.stations.indices.first{i->s.stationPorts(i).any{PlayerDockGeometry.accepts(it)&&s.canReserveTrafficPort(it)}}
        val port=s.stationPorts(station).first{PlayerDockGeometry.accepts(it)&&s.canReserveTrafficPort(it)}
        val body=s.currentSystem.stations[station]
        val centre=TrafficPoint(body.x,body.y,body.z)
        val from=centre+(PlayerDockGeometry.approach(port)-centre).unit()*(body.radius+2200.0)
        s.restoreFlight(FlightMotion.Pose(x=from.x,y=from.y,z=from.z))
        val offer=s.dockingOffer()!!
        val k=FighterWing.Kind.LIGHT
        assertTrue(s.toggleFighters(k,2))
        repeat(160){s.fighters.advance(s,.1f)}
        assertNotNull(s.dockingOffer())
        assertNull(s.requestDock(offer.station))
        var ticks=0
        while(!s.docking.docked&&!s.docking.paused&&ticks++<15000){
            s.advanceFlight(.1f)
            s.fighters.advance(s,.1f)
        }
        assertTrue(s.docking.docked)
        assertEquals(2,s.fighters.airborne(k))
        assertTrue(s.fighters.groups(k).none{it.returning})
        repeat(120){s.fighters.advance(s,.1f)}
        assertEquals(2,s.fighters.airborne(k))
    }
    @Test fun invitationMeasuresDistanceFromStationEnvelope(){
        for(body in AltairSystem.stations){
            fun at(surface:Double)=FlightMotion.Pose(x=body.x,y=body.y,z=body.z+body.radius+surface)
            assertFalse(DockingPilot.inOfferRange(body,at(3100.0)))
            assertTrue(DockingPilot.inOfferRange(body,at(3000.0)))
            assertTrue(DockingPilot.inOfferRange(body,at(1000.0)))
            assertFalse(DockingPilot.inOfferRange(body,at(600.0)))
        }
    }
    @Test fun proximityDoesNotReserveAndDeclineLastsUntilLeavingZone(){
        val s=GameState()
        assertNull(s.dockingOffer())
        val offer=nearStation(s,DockingPilot.OFFER_RANGE-20.0)
        assertEquals(ShipSizeClass.XL,offer.port.size)
        assertTrue(PlayerDockGeometry.accepts(offer.port))
        assertFalse(s.docking.locked)
        assertTrue(s.declineDockOffer(offer.station))
        assertFalse(s.docking.locked)
        assertNull(s.dockingOffer())
        // Fly farther from the station without accepting; crossing the
        // outer radius rearms the invitation but never starts docking.
        s.motion.thrust=100
        repeat(40){s.advanceFlight(.1f)}
        assertTrue(DockingPilot.surfaceDistance(AltairSystem.stations[offer.station],s.pose)>DockingPilot.OFFER_RANGE)
        assertNull(s.dockingOffer())
        s.motion.thrust=-100
        repeat(150){s.advanceFlight(.1f)}
        val returned=s.dockingOffer()
        assertNotNull(returned)
        assertEquals(offer.station,returned!!.station)
        assertFalse(s.docking.locked)
        assertEquals(-100,s.motion.thrust)
    }
    @Test fun confirmWhileMovingBrakesThenReservesAndApproaches(){
        val s=GameState()
        val offer=nearStation(s,1600.0)
        s.motion.thrust=100
        repeat(40){s.advanceFlight(.1f)}
        assertTrue(s.pose.speed>100)
        val speed=s.pose.speed
        assertFalse(s.docking.locked)
        assertNull(s.requestDock(offer.station))
        assertEquals(DockingPilot.Phase.BRAKING,s.docking.phase)
        assertTrue(s.docking.locked)
        assertNull(s.dockingOffer())
        assertEquals(speed,s.pose.speed)
        val p=s.pose
        s.advanceFlight(.1f)
        assertTrue(s.pose.speed in 1 until speed)
        assertTrue(s.pose.z>p.z)
        val port=s.docking.port!!
        assertTrue(PlayerDockGeometry.accepts(port))
        val restored=DockingPilot()
        assertTrue(restored.restore(s.docking.encode(),s.pose,{_,_->port},{PlayerDockGeometry.berth(it)}))
        assertTrue(restored.paused)
        repeat(100){if(s.docking.phase==DockingPilot.Phase.BRAKING)s.advanceFlight(.1f)}
        assertEquals(DockingPilot.Phase.APPROACH,s.docking.phase)
        assertEquals(0,s.pose.speed)
        assertEquals(port,s.docking.port)
        assertFalse(s.docking.paused)
    }
    @Test fun ignoreAndCancelDoNotForceADock(){
        val s=GameState();val offer=nearStation(s,2000.0)
        assertFalse(s.docking.locked)
        assertNull(s.requestDock(offer.station))
        assertTrue(s.abortDock())
        assertFalse(s.docking.locked)
        assertNull(s.dockingOffer())
    }
}
