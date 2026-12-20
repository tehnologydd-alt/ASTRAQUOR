package com.astraquor.game.model

import kotlin.math.sqrt
import com.astraquor.game.render.TargonStations
import com.astraquor.game.render.VektarFleet.Surface
import com.badlogic.gdx.math.Vector3

/** Swept sphere guard, including high-speed cruise. Outbound motion remains possible. */
object CelestialApproach {
    data class Hit(val body:AltairSystem.Body,val fraction:Double)
    const val PLANET_CLEARANCE=5000.0
    const val WARNING_RANGE=PLANET_CLEARANCE
    fun clearance(body:AltairSystem.Body)=if(body in AltairSystem.stations)500.0 else PLANET_CLEARANCE
    data class Danger(val body:AltairSystem.Body,val distance:Double)
    /** The warning is measured from the visible surface, not the centre.
     * The 25 m tolerance keeps the warning visible after swept braking. */
    fun danger(pose:FlightMotion.Pose,bodies:List<AltairSystem.Body> = AltairSystem.planets):Danger?=bodies.mapNotNull{body->
        val distance=body.distance(pose)-body.radius
        if(distance<=maxOf(WARNING_RANGE,clearance(body)+25.0))Danger(body,distance.coerceAtLeast(0.0)) else null
    }.minByOrNull{it.distance}
    // Station collision uses the same solid triangles and transform as the renderer.
    private val solids by lazy {
        TargonStations.ships.map { ship -> ship.faces.filter { it.surface in setOf(
            Surface.STATION_SILVER, Surface.STATION_PANEL, Surface.EDGE,
            Surface.DARK, Surface.STATION_YELLOW
        ) } }
    }
    private fun stationHit(body:AltairSystem.Body,index:Int,before:FlightMotion.Pose,next:FlightMotion.Pose):Hit? {
        val ship=TargonStations.ships[index]
        val scale=body.radius/ship.radius
        fun local(p:FlightMotion.Pose)=Vector3(((p.x-body.x)/scale).toFloat(),
            ((p.y-body.y)/scale).toFloat(),((p.z-body.z)/scale).toFloat()).rotate(Vector3.Y,-index*37f)
        val origin=local(before)
        val direction=local(next).sub(origin)
        val len2=direction.len2()
        if(len2<1e-16f)return null
        val closest=origin.cpy().mulAdd(direction,(-origin.dot(direction)/len2).coerceIn(0f,1f))
        if(closest.len2()>ship.radius*ship.radius)return null
        var best=Float.POSITIVE_INFINITY
        val e1=Vector3();val e2=Vector3();val p=Vector3();val t=Vector3();val q=Vector3()
        for(face in solids[index]){
            e1.set(face.b).sub(face.a);e2.set(face.c).sub(face.a)
            p.set(direction).crs(e2)
            val det=e1.dot(p)
            if(kotlin.math.abs(det)<1e-12f)continue
            val inv=1f/det
            t.set(origin).sub(face.a)
            val u=t.dot(p)*inv
            if(u<0f||u>1f)continue
            q.set(t).crs(e1)
            val v=direction.dot(q)*inv
            if(v<0f||u+v>1f)continue
            val f=e2.dot(q)*inv
            if(f>1e-6f&&f<=1f&&f<best)best=f
        }
        return if(best.isFinite())Hit(body,best.toDouble()) else null
    }
    fun firstIntersection(before:FlightMotion.Pose,next:FlightMotion.Pose,bodies:List<AltairSystem.Body> = AltairSystem.bodies):Hit?{
        val dx=next.x-before.x;val dy=next.y-before.y;val dz=next.z-before.z
        val a=dx*dx+dy*dy+dz*dz
        if(a<1e-12)return null
        return bodies.mapNotNull{body->
            val index=AltairSystem.stations.indexOf(body)
            if(index>=0)return@mapNotNull stationHit(body,index,before,next)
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
