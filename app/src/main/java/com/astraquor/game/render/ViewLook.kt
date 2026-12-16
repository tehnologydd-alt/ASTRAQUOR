package com.astraquor.game.render
import kotlin.math.*

/** A camera-only angular offset, in degrees. Positive is pilot's right. */
object ViewLook {
    const val LIMIT=52f
    fun clamp(yaw:Float)=if(yaw.isFinite())yaw.coerceIn(-LIMIT,LIMIT) else 0f
    fun drag(yaw:Float,deltaX:Float,width:Float)=
        if(width>0f)clamp(yaw-deltaX/width*(LIMIT*2f)) else clamp(yaw)
    const val CHASE_ELEVATION=35f
    // Aim above the hull by 9 degrees to leave clear space ahead.
    const val CHASE_FRAMING=9f
    /** Ship-local chase camera: +Z is bow, -Z is stern. */
    fun aftOffset(out:com.badlogic.gdx.math.Vector3,distance:Float,yaw:Float):com.badlogic.gdx.math.Vector3{
        val angle=clamp(yaw)*PI.toFloat()/180f
        val elevation=CHASE_ELEVATION*PI.toFloat()/180f
        val horizontal=distance*cos(elevation)
        return out.set(horizontal*sin(angle),distance*sin(elevation),-horizontal*cos(angle))
    }
    /** Tilt the optical axis upward relative to the line toward the hull.
     * This changes framing, not the 35 degree orbital elevation. */
    fun chaseDirection(out:com.badlogic.gdx.math.Vector3,yaw:Float):com.badlogic.gdx.math.Vector3{
        val angle=clamp(yaw)*PI.toFloat()/180f
        val depression=(CHASE_ELEVATION-CHASE_FRAMING)*PI.toFloat()/180f
        return out.set(-sin(angle)*cos(depression),-sin(depression),cos(angle)*cos(depression))
    }
    fun approach(current:Float,target:Float,dt:Float):Float {
        val goal=clamp(target)
        return if(abs(goal-current)<.04f)goal else clamp(current+(goal-current)*(1f-exp(-15f*dt.coerceIn(0f,.1f))))
    }
}
