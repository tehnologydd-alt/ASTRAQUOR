package com.astraquor.game.model

import kotlin.math.sqrt

data class AsteroidSnapshot(val id:Int,val x:Double,val y:Double,val z:Double,val radiusMetres:Float,val mineralType:Int,val depleted:Boolean)
/** Conservative sphere-based clearance for the 950 metre carrier, independent of rendering. */
object AsteroidApproach{
    const val SHIP_CLEARANCE=500f
    data class Hit(val deposit:Deposit,val fraction:Double)
    fun firstIntersection(before:FlightMotion.Pose,after:FlightMotion.Pose,deposits:List<Deposit>):Hit?{
        val dx=after.x-before.x;val dy=after.y-before.y;val dz=after.z-before.z
        val a=dx*dx+dy*dy+dz*dz
        if(a<1e-12)return null
        var best:Hit?=null
        for(d in deposits){
            val ox=before.x-d.x;val oy=before.y-d.y;val oz=before.z-d.z
            val r=d.safetyRadius.toDouble()
            val c=ox*ox+oy*oy+oz*oz-r*r
            val b=ox*dx+oy*dy+oz*dz
            val f=if(c<=0.0){
                // A migrated save inside the buffer may move outward, never further inward.
                if(b>=0.0)continue
                0.0
            }else{
                if(b>=0.0)continue
                val disc=b*b-a*c
                if(disc<0.0)continue
                (-b-sqrt(disc))/a
            }
            if(f in 0.0..1.0&&(best==null||f<best.fraction))best=Hit(d,f)
        }
        return best
    }
}
