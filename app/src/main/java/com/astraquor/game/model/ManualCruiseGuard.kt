package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Conservative forward clearance before engaging and during manual cruise.
 * The actual swept asteroid, station and ship collision tests remain the last line of protection. */
internal object ManualCruiseGuard{
    fun lookAhead(speed:Int,profile:FlightProfile):Double{
        val v=speed.coerceAtLeast(0).toDouble()
        val brake=(profile.braking*CruiseDrive.BRAKE_MULTIPLIER).coerceAtLeast(1f)
        return max(CruiseDrive.MIN_DISTANCE,v*v/(2.0*brake)+CruiseDrive.EXIT_DISTANCE+v*.25)
    }
    fun firstObstacle(pose:FlightMotion.Pose,profile:FlightProfile,rocks:List<Deposit>,
        celestial:List<AltairSystem.Body>,traffic:List<TrafficContact>):String?{
        val forward=pose.rotation().transform(Vector3(0f,0f,1f)).nor()
        val dir=TrafficPoint(forward.x.toDouble(),forward.y.toDouble(),forward.z.toDouble())
        val origin=TrafficPoint(pose.x,pose.y,pose.z)
        var nearest=lookAhead(pose.speed,profile)
        var name:String?=null
        fun sphere(label:String,center:TrafficPoint,radius:Double){
            val rel=center-origin
            val along=rel.dot(dir)
            if(along<=0.0)return // Allow leaving a safety envelope.
            val perpendicular2=(rel.dot(rel)-along*along).coerceAtLeast(0.0)
            val r2=radius*radius
            if(perpendicular2>r2)return
            val entry=(along-sqrt(r2-perpendicular2)).coerceAtLeast(0.0)
            if(entry<=nearest){nearest=entry;name=label}
        }
        for(d in rocks)sphere(d.name,TrafficPoint(d.x,d.y,d.z),d.safetyRadius.toDouble())
        for(body in celestial)sphere(body.name,TrafficPoint(body.x,body.y,body.z),
            body.radius+maxOf(CelestialApproach.clearance(body),650.0))
        for(t in traffic){
            val h=t.hull
            val radius=.5*sqrt(h.length.toDouble()*h.length+h.width*h.width+h.height*h.height)
            sphere(t.name,t.position,radius+AsteroidApproach.SHIP_CLEARANCE)
        }
        return name
    }
}
