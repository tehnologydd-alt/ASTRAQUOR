package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class StationLandingSignalsTest{
    private val port=TrafficPort(0,1,ShipSizeClass.XL,TrafficPoint(0.0,0.0,0.0),
        TrafficPoint(0.0,0.0,1.0),TrafficPoint(0.0,0.0,-1000.0),TrafficPoint(0.0,0.0,-1000.0),500.0,300.0,1250.0)
    @Test fun freeReservedOccupiedDepartureAndReleasedAreIndependent(){
        val signals=StationLandingSignals()
        val a=StationGuide(true,1);val b=StationGuide(true,2)
        val key=a.key(0)
        fun colour(g:StationGuide)= (signals.snapshot[g.key(0)]?:PortSignal.IDLE).colour(g)
        assertEquals(LandingColour.STANDBY,colour(a))
        signals.update(.1f,mapOf(key to PortOperation.ARRIVAL))
        assertEquals(LandingColour.CLEARED,colour(a))
        assertEquals(LandingColour.BLOCKED,colour(a.copy(exit=true)))
        assertEquals(LandingColour.STANDBY,colour(b))
        signals.update(.1f,mapOf(key to PortOperation.OCCUPIED,b.key(0) to PortOperation.OCCUPIED))
        assertEquals(LandingColour.BLOCKED,colour(a))
        assertEquals(LandingColour.BLOCKED,colour(b))
        signals.update(.1f,mapOf(key to PortOperation.DEPARTURE,b.key(0) to PortOperation.OCCUPIED))
        assertEquals(LandingColour.BLOCKED,colour(a))
        assertEquals(LandingColour.CLEARED,colour(a.copy(exit=true)))
        signals.update(.1f,mapOf(b.key(0) to PortOperation.OCCUPIED))
        assertEquals(LandingColour.CLEARED,colour(a))
        assertEquals(LandingColour.BLOCKED,colour(b))
        signals.update(StationLandingSignals.RELEASE_SECONDS+.1f,mapOf(b.key(0) to PortOperation.OCCUPIED))
        assertEquals(LandingColour.STANDBY,colour(a))
        signals.reset()
        assertEquals(LandingColour.STANDBY,colour(b))
    }
    @Test fun playerDockAndNpcReservationFeedTheSameLights(){
        val c=TrafficContact(3000,"NPC",true,0,TrafficHull(28,20.0,8.0),
            TrafficPoint(0.0,0.0,0.0),0f,0f,TrafficPhase.APPROACH,0,"Ангар 1","")
        fun operation(phase:DockingPilot.Phase,paused:Boolean=false)=StationLandingSignals.operations(listOf(c),port,phase,paused)
        assertEquals(PortOperation.ARRIVAL,operation(DockingPilot.Phase.BRAKING)[port.key])
        assertEquals(PortOperation.ARRIVAL,operation(DockingPilot.Phase.APPROACH)[Triple(0,true,1)])
        assertEquals(PortOperation.BLOCKED,operation(DockingPilot.Phase.APPROACH,true)[port.key])
        assertEquals(PortOperation.OCCUPIED,operation(DockingPilot.Phase.DOCKED)[port.key])
        assertEquals(PortOperation.DEPARTURE,operation(DockingPilot.Phase.DEPARTURE)[port.key])
        assertTrue(StationLandingSignals.operations(listOf(c.copy(phase=TrafficPhase.TRANSIT)),null,DockingPilot.Phase.OFF,false).isEmpty())
        assertEquals(PortOperation.BLOCKED,StationLandingSignals.operations(listOf(c.copy(waiting=true)),null,DockingPilot.Phase.OFF,false)[Triple(0,true,1)])
    }
    @Test fun externalWaveReversesAndExtinguishedBeaconsAreInvisible(){
        val near=StationGuide(false,1,step=1)
        val far=near.copy(step=8)
        val arrival=PortSignal.forOperation(PortOperation.ARRIVAL)
        val departure=PortSignal.forOperation(PortOperation.DEPARTURE)
        assertEquals(LandingColour.CLEARED,departure.displayColour(near))
        assertTrue(arrival.intensity(far,.32f)>.95f)
        assertEquals(0f,arrival.intensity(near,.32f),.001f)
        assertTrue(arrival.intensity(near,1.58f)>.95f)
        assertTrue(departure.intensity(near,.32f)>.95f)
        assertEquals(0f,departure.intensity(far,.32f),.001f)
        assertTrue(departure.intensity(far,1.58f)>.95f)
        assertEquals(PortSignal.IDLE.intensity(near,.38f),PortSignal.IDLE.intensity(far,.38f),.001f)
        assertTrue(PortSignal.IDLE.intensity(near,1.1f)>.8f)
        assertEquals(PortSignal.IDLE.intensity(near,.38f),PortSignal.IDLE.intensity(near,1.1f),.001f)
        assertEquals(LandingColour.BLOCKED,PortSignal.forOperation(PortOperation.OCCUPIED).displayColour(near))
        assertEquals(near,StationGuide.fromMaterialId(near.materialId))
    }
    @Test fun redWarningRunsFromBothEndsToTheCentre(){
        val red=PortSignal.forOperation(PortOperation.BLOCKED)
        val left=StationGuide(false,1,step=1)
        val right=left.copy(step=8)
        val midA=left.copy(step=4)
        val midB=left.copy(step=5)
        assertTrue(red.intensity(left,.32f)>.95f)
        assertEquals(red.intensity(left,.32f),red.intensity(right,.32f),.001f)
        assertEquals(0f,red.intensity(midA,.32f),.001f)
        assertTrue(red.intensity(midA,.86f)>.95f)
        assertEquals(red.intensity(midA,.86f),red.intensity(midB,.86f),.001f)
        assertEquals(0f,red.intensity(left,.86f),.001f)
        for(i in 0..100)assertEquals(.86f,PortSignal.IDLE.intensity(left,i*.09f),.0001f)
    }
    @Test fun materialIdIdentifiesEveryBerthAndDirection(){
        for(internal in listOf(false,true))for(n in 1..4)for(exit in listOf(false,true)){
            val guide=StationGuide(internal,n,exit)
            assertEquals(guide,StationGuide.fromMaterialId(guide.materialId))
        }
        assertNull(StationGuide.fromMaterialId("STATION_ENTRY"))
    }
}
