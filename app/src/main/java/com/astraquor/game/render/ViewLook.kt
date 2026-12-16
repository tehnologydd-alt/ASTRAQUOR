package com.astraquor.game.render
import kotlin.math.*

/** A camera-only angular offset, in degrees. Positive is pilot's right. */
object ViewLook {
    const val LIMIT=52f
    fun clamp(yaw:Float)=if(yaw.isFinite())yaw.coerceIn(-LIMIT,LIMIT) else 0f
    fun drag(yaw:Float,deltaX:Float,width:Float)=
        if(width>0f)clamp(yaw-deltaX/width*(LIMIT*2f)) else clamp(yaw)
    /** Ship-local chase camera: +Z is bow, -Z is stern. */
    fun aftOffset(out:com.badlogic.gdx.math.Vector3,distance:Float,yaw:Float):com.badlogic.gdx.math.Vector3{
        val angle=clamp(yaw)*PI.toFloat()/180f
        return out.set(distance*sin(angle),0f,-distance*cos(angle))
    }
    fun approach(current:Float,target:Float,dt:Float):Float {
        val goal=clamp(target)
        return if(abs(goal-current)<.04f)goal else clamp(current+(goal-current)*(1f-exp(-15f*dt.coerceIn(0f,.1f))))
    }
}
