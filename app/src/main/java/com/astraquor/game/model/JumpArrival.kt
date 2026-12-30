package com.astraquor.game.model

import kotlin.math.*

/** Arrival is outside the outermost body/planetary ring envelope.
 * The origin's direction on the galaxy map selects the entry side. */
object JumpArrival{
    const val CLEARANCE=60_000.0
    fun boundary(system:GalaxySystem):Double{
        val planets=system.objects.maxOfOrNull{it.body.centreDistance+it.body.radius*(if(it.rings)3.0 else 1.0)}?:0.0
        val bodies=system.bodies.maxOfOrNull{it.centreDistance+it.radius+it.approachClearance}?:0.0
        return max(planets,bodies)+CLEARANCE
    }
    fun pose(origin:GalaxySystem,destination:GalaxySystem):FlightMotion.Pose{
        val dx=origin.x-destination.x
        val dz=origin.y-destination.y
        val length=hypot(dx,dz)
        val nx=if(length>1e-9)dx/length else 0.0
        val nz=if(length>1e-9)dz/length else 1.0
        val radius=boundary(destination)
        val heading=FlightAttitude.wrap(Math.toDegrees(atan2(nx,-nz)).toFloat())
        val q=FlightAttitude.rotation(heading,0f,0f)
        return FlightMotion.Pose(qx=q.x,qy=q.y,qz=q.z,qw=q.w,x=nx*radius,z=nz*radius,
            heading=(heading.roundToInt()+360)%360)
    }
}
