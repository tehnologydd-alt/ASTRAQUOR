package com.astraquor.game.model

import kotlin.math.*

/** Flight-assist approximation of an anomalous gravity well.
 * All distances refer to the visible body's gameplay envelope. A stationary
 * ship is held by the flight computer, so research never requires fighting drift. */
object BlackHoleField {
    const val RANGE=30_000.0
    private const val MAX_DRIFT=.18
    data class Drift(val x:Double,val y:Double,val z:Double)
    data class Local(val body:AltairSystem.Body,val distance:Double,val strength:Float){
        fun speedLimit(profile:FlightProfile,reverse:Boolean=false)=
            (if(reverse)profile.reverse else profile.forward)*(1f-.35f*strength)
        fun drift(pose:FlightMotion.Pose,seconds:Float):Drift{
            val dx=body.x-pose.x;val dy=body.y-pose.y;val dz=body.z-pose.z
            val d=sqrt(dx*dx+dy*dy+dz*dz)
            if(d<.001||pose.speed==0)return Drift(0.0,0.0,0.0)
            val displacement=abs(pose.speed.toDouble())*MAX_DRIFT*strength*seconds.coerceIn(0f,.1f)
            // Never pull a ship beyond its safety envelope; the swept guard
            // independently protects against the ship's commanded motion.
            val f=min(displacement,(d-body.radius-CelestialApproach.clearance(body)).coerceAtLeast(0.0))/d
            return Drift(dx*f,dy*f,dz*f)
        }
    }
    fun local(sites:List<ResearchSite>,pose:FlightMotion.Pose):Local?=
        sites.asSequence().filter{it.kind==ResearchKind.BLACK_HOLE}.mapNotNull{site->
            val b=site.body;val d=b.surfaceDistance(pose)
            if(d>=RANGE)null else {
                val t=((RANGE-d)/(RANGE-CelestialApproach.clearance(b))).coerceIn(0.0,1.0)
                Local(b,d,(t*t).toFloat())
            }
        }.maxByOrNull{it.strength}
}
