package com.astraquor.game.render

import com.astraquor.game.model.FlightMotion
import kotlin.math.*

/** Single render-frame pose shared by the hull, chase camera and world projections. */
object FlightPoseSmoothing {
    fun approach(current:FlightMotion.Pose,target:FlightMotion.Pose,dt:Float):FlightMotion.Pose {
        val dx=target.x-current.x;val dy=target.y-current.y;val dz=target.z-current.z
        val distance=hypot(hypot(dx,dy),dz)
        // Never animate across a teleport or loaded checkpoint.
        if(distance>maxOf(2000.0,abs(target.speed.toDouble())*.5))return target
        val alpha=1f-exp(-22f*dt.coerceIn(0f,.1f))
        val q=current.rotation().slerp(target.rotation(),alpha).nor()
        return target.copy(qx=q.x,qy=q.y,qz=q.z,qw=q.w,
            x=current.x+dx*alpha,y=current.y+dy*alpha,z=current.z+dz*alpha)
    }
}
