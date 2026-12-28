package com.astraquor.game.model

import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import com.astraquor.game.render.*
import kotlin.math.*

/** Physical, oriented hull envelopes in sector metres, independent of preview magnification.
 * Continuous SAT prevents a fast ship from crossing another between simulation ticks. */
object ShipCollision {
    const val PLAYER=0
    private val zero=TrafficPoint(0.0,0.0,0.0)
    data class Body(val id:Int,val name:String,val centre:TrafficPoint,val axes:List<TrafficPoint>,
        val half:TrafficPoint,val length:Double,val velocity:TrafficPoint)
    data class Hit(val moving:Body,val other:Body,val fraction:Double,val normal:TrafficPoint,val speed:Double)
    private fun point(v:Vector3)=TrafficPoint(v.x.toDouble(),v.y.toDouble(),v.z.toDouble())
    fun box(id:Int,name:String,hull:TrafficHull,centre:TrafficPoint,q:Quaternion=Quaternion(),
        velocity:TrafficPoint=zero):Body = Body(id,name,centre,
        listOf(Vector3.X,Vector3.Y,Vector3.Z).map{point(q.transform(it.cpy()))},
        TrafficPoint(hull.width*.5,hull.height*.5,hull.length*.5),hull.length.toDouble(),velocity)
    private val playerCentre by lazy{CarrierHangar.bounds(ArkonM7.flightHull).center.scl(ShipScale.sceneMetresPerUnit)}
    fun player(p:FlightMotion.Pose):Body{
        val q=p.rotation()
        return box(PLAYER,"М7",PlayerDockGeometry.hull,TrafficPoint(p.x,p.y,p.z)+point(q.transform(playerCentre.cpy())),q,
            point(q.transform(Vector3(0f,0f,p.speed.toFloat()))))
    }
    fun traffic(t:TrafficContact)=box(t.id,t.name,t.hull,t.position,
        Quaternion().setFromAxis(Vector3.Y,t.yaw).mul(Quaternion().setFromAxis(Vector3.X,-t.pitch)),t.velocity)
    private data class Geometry(val hull:TrafficHull,val offset:Vector3)
    private val combatGeometry=mutableMapOf<Pair<Int,Int>,Geometry>()
    fun combat(t:CombatTarget):Body{
        val g=combatGeometry.getOrPut(t.faction to t.shipClass){
            val ship=ShipScale.ship(t.faction,t.shipClass)
            Geometry(AltairTraffic.hull(ship),CarrierHangar.bounds(ship).center.scl(ship.lengthMeters/ship.longitudinalSpan))
        }
        val q=Quaternion().setFromAxis(Vector3.Y,t.yaw).mul(Quaternion().setFromAxis(Vector3.X,-t.pitch))
        val centre=TrafficPoint(t.x.toDouble(),t.y.toDouble(),t.z.toDouble())*ShipScale.WORLD_METRES.toDouble()
        return box(t.id,t.name,g.hull,centre+point(q.transform(g.offset.cpy())),q,t.velocity)
    }
    private fun cross(a:TrafficPoint,b:TrafficPoint)=TrafficPoint(a.y*b.z-a.z*b.y,a.z*b.x-a.x*b.z,a.x*b.y-a.y*b.x)
    private fun axes(a:Body,b:Body)=a.axes+b.axes+a.axes.flatMap{x->b.axes.mapNotNull{y->
        val c=cross(x,y);if(c.length()>1e-6)c.unit() else null}}
    private fun radius(b:Body,n:TrafficPoint)=b.half.x*abs(b.axes[0].dot(n))+b.half.y*abs(b.axes[1].dot(n))+b.half.z*abs(b.axes[2].dot(n))
    private data class Overlap(val depth:Double,val normal:TrafficPoint)
    private fun overlap(a:Body,b:Body):Overlap?{
        var depth=Double.POSITIVE_INFINITY
        var normal=zero
        for(n in axes(a,b)){
            val d=(a.centre-b.centre).dot(n)
            val penetration=radius(a,n)+radius(b,n)-abs(d)
            if(penetration<=0.0)return null
            if(penetration<depth){depth=penetration;normal=n*(if(d>=0)1.0 else -1.0)}
        }
        return Overlap(depth,normal)
    }
    private fun sweep(a:Body,end:Body,b:Body,dt:Double):Hit?{
        val v=end.centre-a.centre
        val rel=a.centre-b.centre
        val distance=if(v.dot(v)>1e-9)(rel+v*((-rel.dot(v)/v.dot(v)).coerceIn(0.0,1.0))).length() else rel.length()
        if(distance>a.half.length()+b.half.length())return null
        val initial=overlap(a,b)
        val final=overlap(end,b)
        fun hit(t:Double,n:TrafficPoint):Hit{
            val delta=v*(1.0/dt.coerceAtLeast(.001))-b.velocity
            return Hit(a,b,t,n,(-delta.dot(n)).coerceAtLeast(0.0))
        }
        // A legacy save may already contain an overlap: allow separation, never deepen it.
        if(initial!=null){
            if(final==null||final.depth<initial.depth-1e-5||v.dot(initial.normal)>1e-6)return null
            if(v.length()<1e-7&&final.depth<=initial.depth+1e-5)return null
            return hit(0.0,initial.normal)
        }
        var enter=0.0;var exit=1.0;var normal=zero
        for(n in axes(a,b)){
            val r=radius(a,n)+radius(b,n)
            val d=rel.dot(n);val dv=v.dot(n)
            if(abs(dv)<1e-9){
                if(abs(d)>=r)return final?.let{hit(0.0,it.normal)}
                continue
            }
            val t1=(-r-d)/dv;val t2=(r-d)/dv
            val lo=min(t1,t2);val hi=max(t1,t2)
            if(lo>=enter){enter=lo;normal=n*(if(dv>0)-1.0 else 1.0)}
            exit=min(exit,hi)
            if(enter>=exit)return final?.let{hit(0.0,it.normal)}
        }
        if(exit>0.0&&enter in 0.0..1.0&&normal.length()>0.0)return hit(enter,normal)
        return final?.let{hit(0.0,it.normal)}
    }
    fun firstHit(from:Body,to:Body,others:Collection<Body>,dt:Float):Hit?{
        if(!dt.isFinite()||dt<=0f)return null
        return others.asSequence().filter{it.id!=from.id}.mapNotNull{sweep(from,to,it,dt.toDouble())}
            .minWithOrNull(compareBy<Hit>{it.fraction}.thenBy{it.other.id})
    }
    /** Mass proxy uses hull volume; shield/armor/hull absorption stays in existing damage systems. */
    fun damage(speed:Double,victim:Body,other:Body):Int{
        if(!speed.isFinite()||speed<5.0)return 0
        fun volume(b:Body)=b.half.x*b.half.y*b.half.z
        val ratio=sqrt(volume(other)/volume(victim)).coerceIn(.25,3.5)
        return (speed*speed/100.0*ratio).coerceIn(1.0,60_000.0).toInt()
    }
    class ContactLatch{
        private var clock=0.0
        private val seen=mutableMapOf<Pair<Int,Int>,Double>()
        fun advance(dt:Float){
            clock+=dt.coerceIn(0f,.1f).toDouble()
            seen.entries.removeAll{clock-it.value>.55}
        }
        fun fresh(h:Hit):Boolean{
            val key=min(h.moving.id,h.other.id) to max(h.moving.id,h.other.id)
            return seen.put(key,clock)==null
        }
        fun reset(){seen.clear();clock=0.0}
    }
}
