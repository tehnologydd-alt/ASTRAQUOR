package com.astraquor.game.model

import kotlin.math.*
import kotlin.random.Random

/** Reproducible phenomena in absolute sector metres, sampled from the saved
 * active-game clock. No spawns depend on frame rate or on looking at a planet. */
internal object CelestialEvents {
    const val MAX_METEORS=8
    const val RAIN_PERIOD=74.0
    const val IMPACT_PERIOD=151.0
    data class Comet(val position:TrafficPoint,val velocity:TrafficPoint,val antiSun:TrafficPoint,
        val radius:Double,val tailLength:Double,val opacity:Float,val spin:Float)
    data class Meteor(val body:AltairSystem.Body,val position:TrafficPoint,val trail:TrafficPoint,
        val normal:TrafficPoint,val radius:Double,val opacity:Float,val flash:Float,
        val impactRadius:Double,val elapsed:Double,val major:Boolean,val atmosphere:Boolean)
    data class Frame(val comet:Comet?,val meteors:List<Meteor>)
    private val zero=TrafficPoint(0.0,0.0,0.0)
    private val up=TrafficPoint(0.0,1.0,0.0)
    private fun centre(body:AltairSystem.Body)=TrafficPoint(body.x,body.y,body.z)
    private fun phase(seconds:Double,period:Double):Double=((seconds%period)+period)%period
    private fun smooth(v:Double):Double{val t=v.coerceIn(0.0,1.0);return t*t*(3.0-2.0*t)}
    private fun cross(a:TrafficPoint,b:TrafficPoint)=TrafficPoint(a.y*b.z-a.z*b.y,a.z*b.x-a.x*b.z,a.x*b.y-a.y*b.x)
    private data class Track(val radial:TrafficPoint,val tangent:TrafficPoint,val height:Double){
        fun point(u:Double)=radial*(150_000.0+65_000.0*u*u)+tangent*(180_000.0*u)+up*(height+17_000.0*u)
        fun velocity(u:Double,period:Double)=(radial*(130_000.0*u)+tangent*180_000.0+up*17_000.0)*(2.0/period)
    }
    private fun track(system:GalaxySystem):Track?{
        // The flyby is outside the traffic/mining area and must not cross
        // a station, moon or other celestial envelope.
        val start=(system.id*2.399963229728653)% (2*PI)
        for(i in 0 until 24){
            val a=start+i*2.399963229728653
            val radial=TrafficPoint(cos(a),0.0,sin(a))
            val tangent=TrafficPoint(-sin(a),0.0,cos(a))
            val route=Track(radial,tangent,if((system.id+i)%2==0)42_000.0 else -42_000.0)
            if((0..24).all{k->
                val p=route.point(k/12.0-1.0)
                system.bodies.all{p.distance(centre(it))>it.radius+35_000.0}
            })return route
        }
        return null
    }
    class Timeline {
        private var sector=-1
        private var route:Track?=null
        private var targets:List<GalaxyBody> = emptyList()
        fun sample(system:GalaxySystem,seconds:Double):Frame{
            if(sector!=system.id){
                sector=system.id;route=track(system)
                targets=system.objects.filter{!it.kind.stellar&&it.kind!=CelestialKind.GAS&&it.kind!=CelestialKind.MOON}
                    .ifEmpty{system.objects.filter{!it.kind.stellar}}
            }
            val now=seconds.takeIf{it.isFinite()&&it>=0.0}?:0.0
            val period=202.0+(system.id%7)*11.0
            val ctime=phase(now+37.0+system.id*19.0,period)
            val u=2.0*ctime/period-1.0
            val comet=route?.let{path->
                val p=path.point(u)
                val star=system.objects.asSequence().filter{it.kind.stellar}.minByOrNull{p.distance(centre(it.body))}
                val antiSun=if(star!=null)(p-centre(star.body)).unit() else p.unit()
                val alpha=(smooth(ctime/7.0)*smooth((period-ctime)/7.0)).toFloat()
                Comet(p,path.velocity(u,period),antiSun,470.0+(system.id%5)*75,52_000.0+(system.id%5)*6500,
                    alpha,(now*12.0%360.0).toFloat())
            }?.takeIf{it.opacity>.001f}
            if(targets.isEmpty())return Frame(comet,emptyList())
            val result=ArrayList<Meteor>(MAX_METEORS)
            val rainTime=now+system.id*9.7+4.0
            val rainCycle=floor(rainTime/RAIN_PERIOD).toLong()
            val rainPhase=phase(rainTime,RAIN_PERIOD)
            val rainTarget=targets[(rainCycle%targets.size).toInt()]
            for(i in 0 until 7){
                val age=rainPhase-i*1.45
                if(age>=0.0&&age<14.0)meteor(system.id,rainCycle,i,rainTarget,age,false)?.let(result::add)
            }
            val impactTime=now+system.id*13.4+24.0
            val impactCycle=floor(impactTime/IMPACT_PERIOD).toLong()
            val impactPhase=phase(impactTime,IMPACT_PERIOD)
            val impactTarget=targets[((impactCycle+1)%targets.size).toInt()]
            if(impactPhase<27.0)meteor(system.id,impactCycle,7,impactTarget,impactPhase,true)?.let(result::add)
            return Frame(comet,result)
        }
    }
    private fun meteor(system:Int,cycle:Long,index:Int,obj:GalaxyBody,age:Double,major:Boolean):Meteor?{
        val random=Random(system*17891+cycle.toInt()*5399+index*191+43)
        val body=obj.body;val origin=centre(body)
        val front=(zero-origin).unit()
        val side=cross(up,front).unit()
        val north=cross(front,side).unit()
        // A stream has a common radiant and lands near the visible limb;
        // individual fragments have staggered contact points.
        val spin=(cycle%1000)*1.83+system*.83+random.nextDouble(-.28,.28)
        val tangent=(side*cos(spin)+north*sin(spin)).unit()
        val normal=(front*(.27+random.nextDouble(0.0,.26))+tangent*.87).unit()
        val slope=cross(normal,cross(normal,tangent)).unit()*(-1.0)
        val outward=(normal*.57+slope*.83).unit()
        val contact=origin+normal*body.radius
        val length=if(major)max(45_000.0,body.radius*.95) else max(13_000.0,body.radius*.48)
        val duration=if(major)16.0+random.nextDouble(0.0,3.0) else 7.0+random.nextDouble(0.0,3.0)
        val radius=if(major)max(320.0,body.radius*.012) else 45.0+random.nextDouble(0.0,65.0)
        val atmosphere=obj.kind==CelestialKind.TERRESTRIAL||obj.kind==CelestialKind.GAS||obj.kind==CelestialKind.VOLCANIC
        val burst=if(major)7.0 else 3.0
        val impactRadius=if(major)body.radius*.12 else body.radius*.038
        if(age<duration){
            fun point(at:Double):TrafficPoint{
                val u=(at/duration).coerceIn(0.0,1.0)
                return contact+outward*(length*(1.0-(.32*u+.68*u*u)))
            }
            val p=point(age)
            val trail=point(age-(if(major)3.4 else 1.4))
            return Meteor(body,p,trail,normal,radius,smooth(age/.6).toFloat(),0f,impactRadius,age,major,atmosphere)
        }
        val delta=age-duration
        if(delta>=burst)return null
        val fade=(1.0-delta/burst).coerceIn(0.0,1.0)
        return Meteor(body,contact,contact,normal,radius,0f,(fade*fade).toFloat(),impactRadius,delta,major,atmosphere)
    }
}
