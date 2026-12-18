package com.astraquor.game.model

import kotlin.math.sqrt

/** Swept sphere guard, including high-speed cruise. Outbound motion remains possible. */
object CelestialApproach {
    data class Hit(val body:AltairSystem.Body,val fraction:Double)
    fun clearance(body:AltairSystem.Body)=if(body in AltairSystem.stations)500.0 else maxOf(2000.0,body.radius*.65)
    fun firstIntersection(before:FlightMotion.Pose,next:FlightMotion.Pose):Hit?{
        val dx=next.x-before.x;val dy=next.y-before.y;val dz=next.z-before.z
        val a=dx*dx+dy*dy+dz*dz
        if(a<1e-12)return null
        return AltairSystem.bodies.mapNotNull{body->
            val x=before.x-body.x;val y=before.y-body.y;val z=before.z-body.z
            val radius=body.radius+clearance(body)
            val c=x*x+y*y+z*z-radius*radius
            val dot=x*dx+y*dy+z*dz
            if(c<=0.0){
                if(dot<0.0)Hit(body,0.0) else null
            }else{
                val disc=dot*dot-a*c
                if(dot>=0.0||disc<0.0)null else {
                    val f=(-dot-sqrt(disc))/a
                    if(f in 0.0..1.0)Hit(body,f) else null
                }
            }
        }.minByOrNull{it.fraction}
    }
}
