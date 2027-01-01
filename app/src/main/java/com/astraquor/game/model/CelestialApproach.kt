package com.astraquor.game.model

import kotlin.math.*
import com.astraquor.game.render.TargonStations
import com.astraquor.game.render.VektarStations
import com.astraquor.game.render.SiranStations
import com.astraquor.game.render.EliorStations
import com.astraquor.game.render.VektarFleet.Surface
import com.badlogic.gdx.math.Vector3

/** Swept sphere guard, including high-speed cruise. Outbound motion remains possible. */
object CelestialApproach {
    data class Hit(val body:AltairSystem.Body,val fraction:Double)
    const val PLANET_CLEARANCE=20_000.0
    const val WARNING_RANGE=PLANET_CLEARANCE
    fun clearance(body:AltairSystem.Body)=if(AltairSystem.isStation(body))500.0 else body.approachClearance
    fun isPlanetEnvelope(body:AltairSystem.Body)=!AltairSystem.isStation(body)&&body.approachClearance>=PLANET_CLEARANCE
    data class BrakeLimit(val body:AltairSystem.Body,val distance:Double,val speed:Float)
    /** Distance along the actual direction of travel, not just the radial
     * distance. Brake only on a course intersecting the safety sphere. */
    fun approachLimit(pose:FlightMotion.Pose,profile:FlightProfile,bodies:List<AltairSystem.Body>,reverse:Boolean=false,extraProtected:List<AltairSystem.Body> = emptyList()):BrakeLimit?{
        val dir=FlightAttitude.transformVector(pose.rotation(),Vector3(0f,0f,if(reverse)-1f else 1f)).nor()
        val braking=profile.braking.toDouble().coerceAtLeast(1.0)
        val maximum=(if(reverse)profile.reverse else profile.forward).toDouble().coerceAtLeast(1.0)
        return bodies.asSequence().filter{isPlanetEnvelope(it)||it in extraProtected}.mapNotNull{body->
            val dx=body.x-pose.x;val dy=body.y-pose.y;val dz=body.z-pose.z
            val along=dx*dir.x+dy*dir.y+dz*dir.z
            if(along<=0.0)return@mapNotNull null
            val r=body.radius+clearance(body)
            val cross=(dx*dx+dy*dy+dz*dz-along*along).coerceAtLeast(0.0)
            if(cross>=r*r)return@mapNotNull null
            val distance=(along-sqrt((r*r-cross).coerceAtLeast(0.0))).coerceAtLeast(0.0)
            val limit=if(distance<=1.0)0.0 else sqrt(2.0*braking*(distance-1.0))*.78
            if(limit>=max(maximum,abs(pose.speed).toDouble()))null else BrakeLimit(body,distance,limit.toFloat())
        }.minByOrNull{it.speed}
    }
    data class Danger(val body:AltairSystem.Body,val distance:Double)
    /** The warning is measured from the visible surface, not the centre.
     * The 25 m tolerance keeps the warning visible after swept braking. */
    fun danger(pose:FlightMotion.Pose,bodies:List<AltairSystem.Body> = AltairSystem.planets):Danger?=bodies.mapNotNull{body->
        val distance=body.distance(pose)-body.radius
        if(distance<=maxOf(5_000.0,clearance(body)+25.0))Danger(body,distance.coerceAtLeast(0.0)) else null
    }.minByOrNull{it.distance}
    // Station collision uses the same solid triangles and transform as the renderer.
    private val solids by lazy {
        TargonStations.ships.map { ship -> ship.faces.filter { it.surface in setOf(
            Surface.STATION_SILVER, Surface.STATION_PANEL, Surface.EDGE,
            Surface.DARK, Surface.STATION_YELLOW
        ) } }
    }
    private val vektarSolids by lazy{
        VektarStations.ships.map{ship->ship.faces.filter{!it.surface.emissive}}
    }
    private val siranSolids by lazy{SiranStations.ships.map{ship->ship.faces.filter{!it.surface.emissive}}}
    private val eliorSolids by lazy{EliorStations.ships.map{ship->ship.faces.filter{!it.surface.emissive}}}
    private fun stationHit(body:AltairSystem.Body,index:Int,before:FlightMotion.Pose,next:FlightMotion.Pose,vektar:Boolean=false,siran:Boolean=false,elior:Boolean=false):Hit? {
        val ship=when{ elior->EliorStations.ships[index];siran->SiranStations.ships[index];vektar->VektarStations.ships[index];else->TargonStations.ships[index] }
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
        for(face in (when{ elior->eliorSolids[index];siran->siranSolids[index];vektar->vektarSolids[index];else->solids[index] })){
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
            body.station?.let{meta->
                val faction=meta.owner.fleetFaction
                if(faction!=null)return@mapNotNull stationHit(body,meta.kind.ordinal,before,next,
                    vektar=faction==0,siran=faction==1,elior=faction==3)
            }
            val index=AltairSystem.stations.indexOf(body)
            if(index>=0)return@mapNotNull stationHit(body,index,before,next)
            val vektarIndex=VegaStations.bodies.indexOf(body)
            if(vektarIndex>=0)return@mapNotNull stationHit(body,vektarIndex,before,next,true)
            val siranIndex=SiriusStations.bodies.indexOf(body)
            if(siranIndex>=0)return@mapNotNull stationHit(body,siranIndex,before,next,siran=true)
            val eliorIndex=OrionStations.bodies.indexOf(body)
            if(eliorIndex>=0)return@mapNotNull stationHit(body,eliorIndex,before,next,elior=true)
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
