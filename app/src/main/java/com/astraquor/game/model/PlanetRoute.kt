package com.astraquor.game.model

import kotlin.math.*

/** Independent destination controller; arrival is a stopped stand-off, not orbital physics. */
class PlanetRoute {
    private val pilot=ResourceAutopilot()
    private var waypoint:Deposit?=null
    var target:AltairSystem.Body?=null
        private set
    val active get()=pilot.active
    val cruising get()=pilot.cruising
    val status get()=if(pilot.phase==ResourceAutopilot.Phase.ARRIVED)"ПРИБЫТИЕ" else pilot.status
    private fun isIon(body:AltairSystem.Body,sector:String)=GalaxyCatalog.get(sector).researchSites.any{it.body==body&&it.kind==ResearchKind.ION_STORM}
    fun canStart(body:AltairSystem.Body,pose:FlightMotion.Pose,sector:String="Альтаир-7")=
        if(isIon(body,sector))body.surfaceDistance(pose)>IonStormField.OBSERVE_DISTANCE+100.0
        else body.distance(pose)>body.radius+CelestialApproach.clearance(body)+(if(CelestialApproach.isPlanetEnvelope(body))35.0 else 2000.0)
    fun start(body:AltairSystem.Body,pose:FlightMotion.Pose,motion:FlightMotion,sector:String="Альтаир-7"):Boolean{
        if(!canStart(body,pose,sector))return false
        val distance=body.distance(pose)
        // ResourceAutopilot stops safetyRadius+500m before its synthetic
        // waypoint. Account for that extra offset for planetary landfall.
        // The physical envelope remains authoritative even at cruise speed.
        val goal=Deposit(0,body.name,body.x,body.y,body.z,intArrayOf(1)).safetyRadius+500f
        val standOff=if(isIon(body,sector))body.radius+IonStormField.OBSERVE_DISTANCE-goal
            else body.radius+CelestialApproach.clearance(body)+
                (if(CelestialApproach.isPlanetEnvelope(body)) 12.0-goal else 1000.0)
        val f=(distance-standOff)/distance
        val d=Deposit(0,body.name,pose.x+(body.x-pose.x)*f,pose.y+(body.y-pose.y)*f,pose.z+(body.z-pose.z)*f,intArrayOf(1))
        target=body;waypoint=d
        return pilot.start(sector,d,pose,motion,false,true)
    }
    fun startPoint(name:String,point:TrafficPoint,pose:FlightMotion.Pose,motion:FlightMotion,sector:String):Boolean{
        val d=Deposit(0,name,point.x,point.y,point.z,intArrayOf(1))
        target=null;waypoint=d
        return pilot.start(sector,d,pose,motion,false,true)
    }
    fun cancel(motion:FlightMotion){pilot.cancel(motion);target=null;waypoint=null}
    fun command(sector:String,pose:FlightMotion.Pose,motion:FlightMotion,rocks:List<Deposit>,battle:Boolean,alive:Boolean,profile:FlightProfile,cruise:Boolean){
        if(active)pilot.command(sector,waypoint,pose,motion,rocks,battle,alive,profile,cruise)
    }
    fun block(motion:FlightMotion,name:String){pilot.block(motion,name)}
}
