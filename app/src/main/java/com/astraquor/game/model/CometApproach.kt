package com.astraquor.game.model
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Moving safety envelope. Outbound movement remains available. */
internal object CometApproach{
    const val CLEARANCE=12_000.0
    const val WARNING=25_000.0
    data class Danger(val name:String,val distance:Double)
    data class Limit(val name:String,val speed:Float)
    data class Hit(val name:String,val fraction:Double)
    private fun point(p:FlightMotion.Pose)=TrafficPoint(p.x,p.y,p.z)
    private fun name(c:CelestialEvents.Comet)="Комета · "+c.kind.label
    fun danger(pose:FlightMotion.Pose,comets:List<CelestialEvents.Comet>):Danger?=
        comets.mapNotNull{c->
            val d=(point(pose).distance(c.position)-c.radius).coerceAtLeast(0.0)
            if(d<=WARNING)Danger(name(c),d)else null
        }.minByOrNull{it.distance}
    fun limit(pose:FlightMotion.Pose,profile:FlightProfile,comets:List<CelestialEvents.Comet>,reverse:Boolean):Limit?{
        val forward=pose.rotation().transform(Vector3(0f,0f,if(reverse)-1f else 1f)).nor()
        val dir=TrafficPoint(forward.x.toDouble(),forward.y.toDouble(),forward.z.toDouble())
        val maximum=max(abs(pose.speed).toDouble(),(if(reverse)profile.reverse else profile.forward).toDouble()).coerceAtLeast(1.0)
        val braking=profile.braking.toDouble().coerceAtLeast(1.0)
        val origin=point(pose)
        var result:Limit?=null
        for(c in comets){
            val separation=c.position-origin
            if(separation.dot(dir)<=0.0)continue
            val r=c.radius+CLEARANCE
            val look=(maximum/braking+3.0).coerceIn(3.0,20.0)
            for(t in doubleArrayOf(0.0,look*.35,look*.7,look)){
                val ahead=separation+c.velocity*t
                val along=ahead.dot(dir)
                if(along<=0.0)continue
                val d2=(ahead.dot(ahead)-along*along).coerceAtLeast(0.0)
                if(d2>=r*r)continue
                val d=(along-sqrt(r*r-d2)).coerceAtLeast(0.0)
                val incoming=(-c.velocity.dot(dir)).coerceAtLeast(0.0)
                val allowed=(sqrt(2.0*braking*d)*.72-incoming*.30).coerceAtLeast(0.0).toFloat()
                if(allowed<maximum&&(result==null||allowed<result.speed))result=Limit(name(c),allowed)
            }
        }
        return result
    }
    fun firstIntersection(before:FlightMotion.Pose,next:FlightMotion.Pose,comets:List<CelestialEvents.Comet>,dt:Float):Hit?{
        val from=point(before);val move=point(next)-from
        if(move.length()<.0001)return null
        return comets.mapNotNull{c->
            val rel=from-c.position
            if(rel.dot(move)>=0.0)return@mapNotNull null
            val delta=move-c.velocity*dt.coerceIn(0f,.1f).toDouble()
            val r=c.radius+CLEARANCE
            val a=delta.dot(delta);val b=rel.dot(delta);val cc=rel.dot(rel)-r*r
            if(a<1e-12||b>=0.0)return@mapNotNull null
            if(cc<=0.0)Hit(name(c),0.0)else {
                val discriminant=b*b-a*cc
                if(discriminant<0.0)null else {
                    val f=(-b-sqrt(discriminant))/a
                    if(f in 0.0..1.0)Hit(name(c),f)else null
                }
            }
        }.minByOrNull{it.fraction}
    }
}
