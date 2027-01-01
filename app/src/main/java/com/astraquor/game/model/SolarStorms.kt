package com.astraquor.game.model

import kotlin.math.*

/** Stylized stellar eruptions. All fronts use absolute sector metres and the
 * saved simulation clock; independent stars never share an accidental phase. */
internal object SolarStorms{
    const val LAUNCH_DELAY=3.0
    const val FLARE_DURATION=12.0
    const val WARNING_SECONDS=8.0
    const val SHIELD_DRAIN_PER_SECOND=5000.0
    // Identical latitude fade for the simulation and the visible plasma belt.
    fun beltStrength(latitude:Double)=1.0-smooth((abs(latitude)-.12)/(.72-.12))
    fun shieldDrain(intensity:Float,seconds:Double):Int{
        if(!seconds.isFinite()||!intensity.isFinite()||seconds<=0)return 0
        return (SHIELD_DRAIN_PER_SECOND*intensity.coerceIn(0f,1f)*seconds.coerceAtMost(.1)).roundToInt()
    }
    data class Event(val star:GalaxyBody,val age:Double,val speed:Double,val width:Double,
        val radius:Double,val opacity:Float,val flare:Float,val axis:TrafficPoint,val seed:Float){
        val centre get()=TrafficPoint(star.body.x,star.body.y,star.body.z)
        val launched get()=age>=LAUNCH_DELAY
        val waveAxis get()=TrafficPoint(.11*cos(seed.toDouble()),1.0,.11*sin(seed.toDouble())).unit()
        fun latitude(position:TrafficPoint)=(position-centre).unit().dot(waveAxis)
        fun belt(position:TrafficPoint)=beltStrength(latitude(position))
        fun arrivalIn(position:TrafficPoint):Double=
            (position.distance(centre)-star.body.radius)/speed+LAUNCH_DELAY-age
        fun exposure(position:TrafficPoint):Float{
            if(!launched)return 0f
            val d=abs(position.distance(centre)-radius)/width
            return (if(d>=1.0)0.0 else (1.0-d*d).pow(2)*opacity*belt(position)).toFloat()
        }
    }
    data class Alert(val star:String,val seconds:Double,val intensity:Float){
        val passing get()=intensity>.015f
    }
    // Solar eruptions are rare events; keep the original deterministic phases per star.
    fun period(systemId:Int,starIndex:Int)=2700.0+(systemId%7)*270.0+starIndex*399.0
    private fun phaseOffset(systemId:Int,starIndex:Int)=systemId*173.7+starIndex*331.3+117.0
    private fun hasFlareSource(system:GalaxySystem):Boolean{
        val region=CosmicRegions.distribution[system.id]
        return region!=CosmicRegions.Kind.PULSAR&&region!=CosmicRegions.Kind.REMNANT
    }
    /** Find the next real eruption from the same clock used in sample().
     * The observation mode must not depend on a hard-coded search horizon. */
    fun nextFlareStart(system:GalaxySystem,seconds:Double=0.0):Double?{
        if(!hasFlareSource(system))return null
        val now=seconds.takeIf{it.isFinite()&&it>=0.0}?:0.0
        return system.objects.withIndex().filter{it.value.kind.stellar}.minOfOrNull{(index,_)->
            val p=period(system.id,index)
            val offset=phaseOffset(system.id,index)
            val age=(now+offset)%p
            // Small positive tolerance avoids sampling the end of the old
            // cycle because of floating-point rounding at the boundary.
            now+(if(age<1e-7)0.0 else p-age)+1e-5
        }
    }
    private fun smooth(x:Double):Double{val t=x.coerceIn(0.0,1.0);return t*t*(3-2*t)}
    fun sample(system:GalaxySystem,seconds:Double):List<Event>{
        // A compact stellar remnant is not a normal photospheric flare source.
        if(!hasFlareSource(system))return emptyList()
        val now=seconds.takeIf{it.isFinite()&&it>=0.0}?:0.0
        val result=ArrayList<Event>(2)
        for((index,obj) in system.objects.withIndex()){
            if(!obj.kind.stellar)continue
            val period=period(system.id,index)
            val clock=now+phaseOffset(system.id,index)
            val cycle=floor(clock/period).toLong()
            val age=clock%period
            if(age>70.0)continue
            val b=obj.body;val centre=TrafficPoint(b.x,b.y,b.z)
            val range=system.bodies.maxOf{centre.distance(TrafficPoint(it.x,it.y,it.z))+it.radius}+180_000.0
            // Compressed game time: the plasma front crosses the entire system
            // in about 35–50 seconds, irrespective of its physical extent.
            val speed=max(32_000.0,(range-b.radius)/(39.0+(system.id+index)%10))
            val width=speed*2.8
            val radius=b.radius+speed*(age-LAUNCH_DELAY).coerceAtLeast(0.0)
            if(radius>range+width&&age>FLARE_DURATION)continue
            val flare=(smooth(age/1.5)*smooth((FLARE_DURATION-age)/5.0)).toFloat()
            val opacity=if(age<LAUNCH_DELAY)0f else
                (smooth((age-LAUNCH_DELAY)/2.4)*smooth((range+width-radius)/(width*1.25))).toFloat()
            val seed=((system.id*1.73+index*3.7+(cycle%1024)*2.39996)%6.283185).toFloat()
            // Favor the inhabited hemisphere but vary the longitude of each eruption.
            val inward=(centre*(-1.0)).unit()
            val side=TrafficPoint(-inward.z,0.0,inward.x).unit()
            val axis=(inward*.75+side*(cos(seed.toDouble())*.65)+TrafficPoint(0.0,sin(seed.toDouble())*.47,0.0)).unit()
            result.add(Event(obj,age,speed,width,radius,opacity,flare,axis,seed))
        }
        return result
    }
    fun alert(system:GalaxySystem,seconds:Double,position:TrafficPoint):Alert? =
        sample(system,seconds).mapNotNull{e->
            val exposure=e.exposure(position);val eta=e.arrivalIn(position)
            if(exposure>.015f||(e.belt(position)>.015&&eta in 0.0..WARNING_SECONDS))
                Alert(e.star.body.name,eta.coerceAtLeast(0.0),exposure) else null
        }.maxWithOrNull(compareBy<Alert>{it.passing}.thenBy{it.intensity}.thenBy{-it.seconds})
}
