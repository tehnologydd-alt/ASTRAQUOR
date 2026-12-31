package com.astraquor.game.model

import kotlin.math.*

/** Deterministic circular orbits in sector metres, shared by simulation and renderer.
 * Existing object IDs and save format are unchanged. */
object BinaryOrbit {
    private data class Plan(val first:Int,val second:Int,val centre:TrafficPoint,
        val u:TrafficPoint,val v:TrafficPoint,val ra:Double,val rb:Double,val period:Double)
    private data class Cached(val id:Int,val time:Double,val system:GalaxySystem)
    private val cache=ThreadLocal<Cached>()
    private val origin=TrafficPoint(0.0,0.0,0.0)
    private fun point(b:AltairSystem.Body)=TrafficPoint(b.x,b.y,b.z)
    private fun cross(a:TrafficPoint,b:TrafficPoint)=TrafficPoint(a.y*b.z-a.z*b.y,a.z*b.x-a.x*b.z,a.x*b.y-a.y*b.x)
    private val plans by lazy {
        GalaxyCatalog.systems.filter{it.type==SystemType.BINARY}.mapNotNull{s->plan(s)?.let{s.id to it}}.toMap()
    }
    private fun plan(s:GalaxySystem):Plan? {
        val stars=s.objects.withIndex().filter{it.value.kind.stellar}
        if(stars.size!=2)return null
        val a=stars[0].value.body;val b=stars[1].value.body
        val ma=a.radius.pow(1.4);val mb=b.radius.pow(1.4)
        val fraction=mb/(ma+mb)
        val centre=point(a)+(point(b)-point(a))*fraction
        val u=(point(b)-point(a)).unit()
        val reference=if(abs(u.y)<.95)TrafficPoint(0.0,1.0,0.0) else TrafficPoint(1.0,0.0,0.0)
        val v0=cross(reference,u).unit()
        val v1=cross(u,v0).unit()
        val fixed=s.objects.filter{!it.kind.stellar}.map{point(it.body) to (it.body.radius*(if(it.rings)2.5 else 1.0)+it.body.approachClearance)}+
            (s.stations+s.researchBodies+listOfNotNull(s.pirateBase)).map{point(it) to (it.radius+it.approachClearance)}+
            listOf(origin to 150_000.0)
        val minimum=a.radius+b.radius+a.approachClearance+b.approachClearance+10_000.0
        val separation=max(point(a).distance(point(b)),minimum)
        fun candidate(c:TrafficPoint,d:Double,v:TrafficPoint):Plan?{
            val ra=d*fraction;val rb=d*(1.0-fraction)
            val normal=cross(u,v).unit()
            // Check the entire orbit against every fixed body, not only its initial phase.
            fun clear(r:Double,star:AltairSystem.Body)=fixed.all{(p,otherRadius)->
                val delta=p-c;val z=delta.dot(normal)
                val radial=sqrt((delta.dot(delta)-z*z).coerceAtLeast(0.0))
                hypot(radial-r,z)>star.radius+star.approachClearance+otherRadius
            }
            if(!clear(ra,a)||!clear(rb,b))return null
            return Plan(stars[0].index,stars[1].index,c,u,v,ra,rb,480.0+(s.id%7)*25.0)
        }
        for(d in listOf(separation,max(minimum,separation*.8),minimum).distinct()){
            for(i in 0 until 24){
                val theta=i*PI/24.0
                candidate(centre,d,v0*cos(theta)+v1*sin(theta))?.let{return it}
            }
        }
        // Last resort: keep both original stars and IDs, move their common
        // centre beyond the fixed bodies so the full orbit remains clear.
        val extent=fixed.maxOf{(p,r)->p.length()+r}
        val safeCentre=centre.unit()*(extent+minimum+max(a.radius+a.approachClearance,b.radius+b.approachClearance)+100_000.0)
        return candidate(safeCentre,minimum,v0)
    }
    fun period(system:GalaxySystem)=plans[system.id]?.period?:480.0
    fun centre(system:GalaxySystem):TrafficPoint?=plans[system.id]?.centre
    fun at(system:GalaxySystem,seconds:Double):GalaxySystem{
        if(system.type!=SystemType.BINARY)return system
        val p=plans[system.id]?:return system
        val clock=seconds.takeIf{it.isFinite()&&it>=0.0}?:0.0
        cache.get()?.let{if(it.id==system.id&&it.time==clock)return it.system}
        val angle=(clock%p.period)/p.period*2.0*PI
        val axis=p.u*cos(angle)+p.v*sin(angle)
        val objects=system.objects.mapIndexed{i,obj->
            val pos=when(i){p.first->p.centre-axis*p.ra;p.second->p.centre+axis*p.rb;else->null}
            if(pos==null)obj else obj.copy(body=obj.body.copy(x=pos.x,y=pos.y,z=pos.z))
        }
        return system.copy(objects=objects).also{cache.set(Cached(system.id,clock,it))}
    }
}
