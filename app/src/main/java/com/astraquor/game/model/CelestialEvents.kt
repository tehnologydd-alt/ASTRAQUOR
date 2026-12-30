package com.astraquor.game.model

import kotlin.math.*
import kotlin.random.Random

/** Reproducible phenomena in absolute sector metres, sampled from the saved
 * active-game clock. No spawns depend on frame rate or on looking at a planet. */
internal object CelestialEvents {
    const val MAX_METEORS=8
    const val RAIN_PERIOD=540.0
    const val IMPACT_PERIOD=1500.0
    enum class CometKind(val label:String,val ion:Int,val dust:Int,val nucleus:Int,
        val size:Double,val length:Double,val width:Double,val bend:Double,val shape:Double){
        ICE("Ледяная",0x60C9FF,0xD1C5A8,0xB1C9DC,1.0,1.0,1.0,1.0,1.16),
        EMERALD("Изумрудная",0x54F4A4,0xA5D9B1,0x83AD9E,.82,.86,1.2,1.35,.88),
        AMBER("Янтарная",0xFFB45B,0xE89156,0xC2A07D,1.22,.78,1.48,1.6,1.42),
        VIOLET("Фиолетовая",0xB08CFF,0xE6AACD,0xB0A5C9,.90,1.33,.76,.72,1.30),
        AZURE("Белая",0xD3EEFF,0xC6B9F6,0xDAE3EB,1.08,1.18,1.1,.90,1.02)
    }
    data class Comet(val position:TrafficPoint,val velocity:TrafficPoint,val antiSun:TrafficPoint,
        val radius:Double,val tailLength:Double,val opacity:Float,val spin:Float,val kind:CometKind=CometKind.ICE)
    data class Meteor(val body:AltairSystem.Body,val position:TrafficPoint,val trail:TrafficPoint,
        val normal:TrafficPoint,val radius:Double,val opacity:Float,val flash:Float,
        val impactRadius:Double,val elapsed:Double,val major:Boolean,val atmosphere:Boolean)
    data class Frame(val comet:Comet?,val meteors:List<Meteor>,val companions:List<Comet> = emptyList()){
        val comets get()=listOfNotNull(comet)+companions
    }
    fun cometCount(systemId:Int)=when(systemId%7){2,5->2;6->3;else->1}
    private val zero=TrafficPoint(0.0,0.0,0.0)
    private val up=TrafficPoint(0.0,1.0,0.0)
    private fun centre(body:AltairSystem.Body)=TrafficPoint(body.x,body.y,body.z)
    private fun phase(seconds:Double,period:Double):Double=((seconds%period)+period)%period
    private fun smooth(v:Double):Double{val t=v.coerceIn(0.0,1.0);return t*t*(3.0-2.0*t)}
    private fun cross(a:TrafficPoint,b:TrafficPoint)=TrafficPoint(a.y*b.z-a.z*b.y,a.z*b.x-a.x*b.z,a.x*b.y-a.y*b.x)
    /** A closed, continuous path. The visible leg crosses the inhabited
     * region; the opposite end is aligned behind an actual planet as viewed
     * from the sector centre. Depth testing, not an opacity timer, hides it. */
    private data class Track(val radial:TrafficPoint,val tangent:TrafficPoint,val near:Double,
        val far:Double,val minor:Double,val occluder:AltairSystem.Body?){
        val major=(far-near)*.5
        val period=max(220.0,2*PI*max(major,minor)/4200.0)
        fun point(t:Double):TrafficPoint{
            val a=t*2*PI
            return radial*(near+major*(1.0-cos(a)))+tangent*(minor*sin(a))
        }
        fun velocity(t:Double):TrafficPoint{
            val a=t*2*PI
            return (radial*(major*sin(a))+tangent*(minor*cos(a)))*(2*PI/period)
        }
    }
    private fun track(system:GalaxySystem,outer:Boolean=false):Track?{
        val planets=system.objects.filter{!it.kind.stellar&&it.kind!=CelestialKind.MOON}
            .sortedByDescending{it.body.radius}
        fun clear(route:Track):Boolean{
            // High sampling density plus a generous margin covers the curved
            // segments between samples as well as the visible nucleus.
            val steps=(2*PI*max(route.major,route.minor)/18_000.0).toInt().coerceIn(192,2400)
            return (0..steps).all{k->
                val p=route.point(k.toDouble()/steps)
                system.bodies.all{p.distance(centre(it))>it.radius+35_000.0}
            }
        }
        for((index,obj) in planets.withIndex()){
            val body=obj.body;val radial=centre(body).unit()
            val side=cross(up,radial).unit();val north=cross(radial,side).unit()
            val near=150_000.0+(system.id%4)*8_000
            val far=if(outer)max(3_800_000.0,system.overviewRadius*2.8) else body.centreDistance+max(130_000.0,body.radius+85_000.0)
            if(far-near<100_000.0)continue
            for(i in 0 until 16){
                val angle=(system.id+index)*.71+i*PI/8.0
                val tangent=(side*cos(angle)+north*sin(angle)).unit()
                val minor=if(outer)(far-near)*(.25+(i%4)*.055) else max(120_000.0,body.radius*2.0+65_000.0)*(1.0+(i%4)*.25)
                val route=Track(radial,tangent,near,far,minor,body)
                if(clear(route))return route
            }
        }
        // Rare crowded layouts still get a continuous, collision-free orbit;
        // no teleport or brightness reset even if no planetary eclipse fits.
        for(i in 0 until 16){
            val angle=(system.id+i)*2.3999632297
            val radial=TrafficPoint(cos(angle),0.0,sin(angle))
            val tangent=(TrafficPoint(-sin(angle),0.0,cos(angle))*cos(i*.21)+up*sin(i*.21)).unit()
            val r=230_000.0+(i%4)*25_000.0
            val route=if(outer)Track(radial,tangent,-r,max(3_800_000.0,system.overviewRadius*2.8),max(950_000.0,system.overviewRadius*.75),null) else Track(radial,tangent,-r,r,r,null)
            if(clear(route))return route
        }
        return null
    }
    data class EclipsePreview(val start:Double,val duration:Double,val observer:TrafficPoint,val body:AltairSystem.Body)
    class Timeline {
        private var sector=-1
        private var route:Track?=null
        private var previewRoute:Track?=null
        private var previewReady=false
        private var targets:List<GalaxyBody> = emptyList()
        fun eclipsePreview(system:GalaxySystem):EclipsePreview?{
            sample(system,0.0,previewCount=1)
            val path=previewRoute?:return null
            val body=path.occluder?:return null
            val observer=centre(body)*.60
            val offset=37.0+(system.id%7)*9.0
            val mid=phase(path.period*.5-offset,path.period)
            fun eclipsed(t:Double):Boolean{
                val ray=path.point(phase(t+offset,path.period)/path.period)-observer
                val direction=ray.unit()
                val delta=centre(body)-observer
                val along=delta.dot(direction)
                return along>0.0&&along<ray.length()&&(delta-direction*along).length()<body.radius
            }
            var ingress=mid
            while(ingress>mid-path.period*.25&&eclipsed(ingress))ingress-=.5
            return EclipsePreview((ingress-12.0).coerceAtLeast(0.0),36.0,observer,body)
        }
        fun sample(system:GalaxySystem,seconds:Double,previewKind:CometKind?=null,previewCount:Int?=null):Frame{
            if(sector!=system.id){
                sector=system.id;route=track(system,true);previewRoute=null;previewReady=false
                targets=system.objects.filter{!it.kind.stellar&&it.kind!=CelestialKind.GAS&&it.kind!=CelestialKind.MOON}
                    .ifEmpty{system.objects.filter{!it.kind.stellar}}
            }
            val now=seconds.takeIf{it.isFinite()&&it>=0.0}?:0.0
            val preview=previewKind!=null||previewCount!=null
            if((preview||route==null)&&!previewReady){previewRoute=track(system);previewReady=true}
            val comets=(if(preview)previewRoute else route?:previewRoute)?.let{path->
                val count=(previewCount?:cometCount(system.id)).coerceIn(1,3)
                val kinds=CometKind.values()
                List(count){index->
                    // The fragments follow the same safe ellipse at fixed,
                    // separate phase offsets. No teleport at the orbital seam.
                    val delay=if(index==0)0.0 else if(index==1)10.0 else 23.0
                    val offset=if(preview)37.0+(system.id%7)*9.0 else path.period*((.17+system.id*.3819660113)%1.0)
                    val t=phase(now+offset-delay,path.period)/path.period
                    val p=path.point(t)
                    val star=system.objects.asSequence().filter{it.kind.stellar}.minByOrNull{p.distance(centre(it.body))}
                    val antiSun=if(star!=null)(p-centre(star.body)).unit() else p.unit()
                    val main=previewKind?:kinds[system.id%kinds.size]
                    val kind=main
                    val size=if(index==0)1.0 else if(index==1).75 else .61
                    Comet(p,path.velocity(t),antiSun,(470.0+(system.id%5)*75)*kind.size*size,
                        (52_000.0+(system.id%5)*6500)*kind.length*sqrt(size),
                        1f,((now*(12.0+index*3.0)+index*83.0)%360.0).toFloat(),kind)
                }
            }?:emptyList()
            val comet=comets.firstOrNull()
            val companions=comets.drop(1)
            if(targets.isEmpty())return Frame(comet,emptyList(),companions)
            val result=ArrayList<Meteor>(MAX_METEORS)
            val rainPeriod=RAIN_PERIOD+(system.id%7)*65.0
            val rainTime=now+system.id*137.7+4.0
            val rainCycle=floor(rainTime/rainPeriod).toLong()
            val rainPhase=phase(rainTime,rainPeriod)
            val rainTarget=targets[(rainCycle%targets.size).toInt()]
            for(i in 0 until 7){
                val age=rainPhase-i*1.45
                if(age>=0.0&&age<14.0)meteor(system.id,rainCycle,i,rainTarget,age,false)?.let(result::add)
            }
            val impactPeriod=IMPACT_PERIOD+(system.id%7)*125.0
            val impactTime=now+system.id*231.4+310.0
            val impactCycle=floor(impactTime/impactPeriod).toLong()
            val impactPhase=phase(impactTime,impactPeriod)
            val impactTarget=targets[((impactCycle+1)%targets.size).toInt()]
            if(impactPhase<27.0)meteor(system.id,impactCycle,7,impactTarget,impactPhase,true)?.let(result::add)
            return Frame(comet,result,companions)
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
