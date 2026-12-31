package com.astraquor.game.render

import com.astraquor.game.model.CelestialKind
import kotlin.math.*
import kotlin.random.Random

/** Stable vents and intermittent local activity; no extra particle simulation. */
internal object PlanetGeology{
    data class Site(val x:Float,val y:Float,val z:Float)
    data class Activity(val site:Site,val progress:Float,val strength:Float,val dust:Boolean)
    fun sites(seed:Int):List<Site>{
        val r=Random(seed xor 0x56454e54)
        return List(3){
            val y=r.nextFloat()*1.5f-.75f
            val a=r.nextFloat()*2f*PI.toFloat()
            val d=sqrt(1f-y*y)
            Site(d*cos(a),y,d*sin(a))
        }
    }
    private fun period(seed:Int,dust:Boolean)=(if(dust)260.0 else 190.0)+(seed and 127)*1.6
    private fun offset(seed:Int)=((seed ushr 6) and 511)*.71
    fun previewStart(seed:Int,dust:Boolean):Double{
        val p=period(seed,dust)
        return (p-offset(seed)%p)%p
    }
    fun activity(seed:Int,kind:CelestialKind,atmosphere:Float,time:Double):Activity?{
        val dust=kind==CelestialKind.ROCK
        if(kind!=CelestialKind.VOLCANIC&&(!dust||atmosphere<=0f))return null
        val clock=time.coerceAtLeast(0.0)+offset(seed)
        val period=period(seed,dust)
        val age=clock%period
        val duration=if(dust)35.0 else 26.0
        if(age>=duration)return null
        val t=(age/duration).toFloat()
        fun smooth(v:Float):Float{val x=v.coerceIn(0f,1f);return x*x*(3f-2f*x)}
        val strength=smooth(t/.16f)*smooth((1f-t)/.34f)
        val site=sites(seed)[(floor(clock/period).toLong()%3).toInt()]
        return Activity(site,t,strength,dust)
    }
}
