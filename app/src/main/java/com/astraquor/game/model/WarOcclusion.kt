package com.astraquor.game.model

/** Cheap metre-space segment test against celestial bodies and conservative
 * station cores. Dock/hangar openings are not treated as solid station shells. */
internal object WarOcclusion{
    data class Sphere(val centre:TrafficPoint,val radius:Double)
    fun blockers(sector:String):List<Sphere>{
        val system=GalaxyCatalog.find(sector)?:return emptyList()
        return system.planets.map{Sphere(TrafficPoint(it.x,it.y,it.z),it.radius)}+
            system.stations.map{Sphere(TrafficPoint(it.x,it.y,it.z),it.radius*.40)}
    }
    fun clear(from:TrafficPoint,to:TrafficPoint,blockers:List<Sphere>):Boolean{
        val delta=to-from
        val lengthSquared=delta.dot(delta)
        if(lengthSquared<1e-9)return true
        return blockers.none{body->
            val relative=body.centre-from
            val t=(relative.dot(delta)/lengthSquared).coerceIn(0.0,1.0)
            val offset=relative-delta*t
            offset.dot(offset)<body.radius*body.radius
        }
    }
}
