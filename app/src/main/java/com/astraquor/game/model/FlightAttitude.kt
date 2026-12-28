package com.astraquor.game.model

import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Shared sector reference: +Y is up, +Z is heading zero.
 * All reported and commanded attitudes use the real hull quaternion. */
object FlightAttitude {
    private const val RAD_TO_DEG=57.2957795f
    private const val DEG_TO_RAD=.0174532925f
    const val MAX_ROUTE_BANK=28f
    const val MAX_MANUAL_BANK=10f

    /** A horizontal stick command requests a bounded bank, not continuous barrel roll. */
    fun manualBank(yaw:Float)= (yaw/.65f).coerceIn(-1f,1f)*MAX_MANUAL_BANK
    data class Angles(val heading:Float,val pitch:Float,val roll:Float)
    data class Controls(val yaw:Float,val pitch:Float,val roll:Float)

    fun wrap(degrees:Float)=((degrees%360f+540f)%360f)-180f

    /** Rotate using local scalars only: libGDX Quaternion.transform uses shared
     * scratch quaternions, unsafe across simulation and GL threads. */
    fun transformVector(q:Quaternion,v:Vector3):Vector3 {
        val x=v.x;val y=v.y;val z=v.z
        val tx=2f*(q.y*z-q.z*y)
        val ty=2f*(q.z*x-q.x*z)
        val tz=2f*(q.x*y-q.y*x)
        return v.set(x+q.w*tx+q.y*tz-q.z*ty,
            y+q.w*ty+q.z*tx-q.x*tz,
            z+q.w*tz+q.x*ty-q.y*tx)
    }

    fun angles(q:Quaternion,previousHeading:Float=0f):Angles {
        val forward=Vector3(0f,0f,1f)
        val up=Vector3(0f,1f,0f)
        transformVector(q,forward);transformVector(q,up)
        val horizontal=hypot(forward.x,forward.z)
        // Hold the previous azimuth at a vertical attitude instead of letting
        // numerical noise choose a random heading.
        val heading=if(horizontal>.001f)atan2(-forward.x,forward.z)*RAD_TO_DEG else previousHeading
        val pitch=atan2(forward.y,horizontal)*RAD_TO_DEG
        val h=heading*DEG_TO_RAD
        val right=Vector3(cos(h),0f,sin(h))
        val levelUp=forward.cpy().crs(right).nor()
        val roll=atan2(-up.dot(right),up.dot(levelUp))*RAD_TO_DEG
        return Angles(wrap(heading),pitch,wrap(roll))
    }

    fun rotation(heading:Float,pitch:Float,roll:Float):Quaternion =
        Quaternion().setFromAxis(0f,1f,0f,-heading)
            .mul(Quaternion().setFromAxis(1f,0f,0f,-pitch))
            .mul(Quaternion().setFromAxis(0f,0f,1f,roll)).nor()

    /** Stabilize bank only, preserving the pilot's full three-dimensional
     * course (both heading and pitch). Bound the correction by the engine. */
    fun level(current:Angles,profile:FlightProfile,dt:Float):Angles {
        fun settle(value:Float,limit:Float):Float {
            if(dt<=0f||limit<=0f)return value
            if(abs(value)<=.08f)return 0f
            val step=min(abs(value)*(1f-exp(-2.2f*dt)),limit*dt)
            return value-sign(value)*step
        }
        return current.copy(roll=settle(current.roll,profile.roll))
    }

    /** Convert sector-relative course/pitch/roll rates back into the local
     * yaw, pitch and roll axes. Banking then remains independent of the nose's
     * course even while the ship is pitched up or down. */
    fun routeControls(pose:FlightMotion.Pose,targetX:Double,targetY:Double,targetZ:Double,profile:FlightProfile):Controls {
        val a=angles(pose.rotation(),pose.heading.toFloat())
        val dx=targetX-pose.x;val dy=targetY-pose.y;val dz=targetZ-pose.z
        val horizontal=hypot(dx,dz)
        val distance=hypot(horizontal,dy)
        if(distance<.001||!distance.isFinite())return Controls(0f,0f,0f)
        val targetHeading=if(horizontal/distance>.001) Math.toDegrees(atan2(-dx,dz)).toFloat() else a.heading
        val targetPitch=Math.toDegrees(atan2(dy,horizontal)).toFloat()
        val headingError=wrap(targetHeading-a.heading)
        val desiredBank=(headingError*.45f).coerceIn(-MAX_ROUTE_BANK,MAX_ROUTE_BANK)*
            cos(targetPitch*DEG_TO_RAD).coerceIn(0f,1f)
        val headingRate=(headingError*1.6f).coerceIn(-profile.yaw,profile.yaw)
        val pitchRate=((targetPitch-a.pitch)*1.6f).coerceIn(-profile.pitch,profile.pitch)
        val bankRate=(wrap(desiredBank-a.roll)*1.8f).coerceIn(-profile.roll,profile.roll)
        val r=a.roll*DEG_TO_RAD
        val p=a.pitch*DEG_TO_RAD
        val localYaw=headingRate*cos(p)*cos(r)-pitchRate*sin(r)
        val localPitch=headingRate*cos(p)*sin(r)+pitchRate*cos(r)
        val localRoll=bankRate-headingRate*sin(p)
        fun axis(rate:Float,limit:Float)=if(limit>0f)(rate/limit).coerceIn(-1f,1f) else 0f
        return Controls(axis(localYaw,profile.yaw),axis(localPitch,profile.pitch),axis(localRoll,profile.roll))
    }
}
