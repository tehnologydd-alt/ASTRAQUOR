package com.astraquor.game.render

import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Shared visual envelope in M7 model coordinates. No effect on simulation. */
object ShieldField {
    const val X=3.35f
    const val Y=2.85f
    const val Z=8.7f
    const val ROWS=24
    const val COLS=48
    private const val BREAK_TIME=.50f
    val directions=Array((ROWS+1)*(COLS+1)){i->
        val lat=PI.toFloat()*(i/(COLS+1))/ROWS
        val lon=2f*PI.toFloat()*(i%(COLS+1))/COLS
        Vector3(sin(lat)*cos(lon),cos(lat),sin(lat)*sin(lon))
    }
    fun point(d:Vector3)=Vector3(d.x*X,d.y*Y,d.z*Z)
    data class Visual(val alpha:Float=0f,val scale:Float=1f,val stress:Float=0f,
        val time:Float=0f,val breaking:Boolean=false,val breakProgress:Float=0f)
    data class SurfaceSample(val coverage:Float,val current:Float)
    /** Continuous traveling interference fronts, in ship-local directions:
     * no texture seams, random per-frame jumps or camera-dependent movement.
     * Bright crests reveal themselves as the otherwise transparent field fails. */
    fun sample(d:Vector3,v:Visual):SurfaceSample{
        val t=v.time
        val warp=sin(d.x*3.7f-d.y*4.2f+d.z*2.6f+t*.45f)
        val a=sin(d.z*15f+d.x*4.5f+d.y*3f-t*3.1f+1.35f*warp)
        val b=sin(d.x*11f-d.y*7f+d.z*3.2f+t*2.15f+1.1f*sin(d.z*6.3f+d.y*5f-t*.7f))
        val c=sin(d.y*10f+d.z*5f-d.x*3f-t*1.8f)
        val wide=(.5f+.5f*(a*.62f+b*.27f+c*.11f)).coerceIn(0f,1f)
        val crest=maxOf((.5f+.5f*a).pow(6),(.5f+.5f*b).pow(9)*.77f)
        val irregular=.52f+.48f*(.5f+.5f*sin(d.z*6f+d.x*9f+d.y*4f+t*1.45f))
        val collapse=if(v.breaking)(1f-v.breakProgress) else 1f
        return SurfaceSample(
            (.10f+.50f*wide+.28f*crest*v.stress)*irregular,
            (crest*irregular*(.30f+.70f*v.stress)*collapse).coerceIn(0f,1f))
    }

    class State {
        private var wasAlive:Boolean?=null
        private var remaining=0f
        private var time=0f
        private var solarGlow=0f
        fun update(shield:Int,maxShield:Int,dt:Float,reset:Boolean=false,radiation:Float=0f):Visual {
            val alive=shield>0&&maxShield>0
            val step=dt.coerceIn(0f,.1f)
            if(reset){wasAlive=null;remaining=0f;time=0f;solarGlow=0f}
            val goal=if(alive)radiation.coerceIn(0f,1f) else 0f
            solarGlow+=(goal-solarGlow)*(1f-exp(-step*(if(goal>solarGlow)15f else 5f)))
            // The animation clock advances independently of the ship/camera.
            time+=step
            if(wasAlive==true&&!alive)remaining=BREAK_TIME
            wasAlive=alive
            if(!alive){
                val left=(remaining/BREAK_TIME).coerceIn(0f,1f)
                remaining=(remaining-step).coerceAtLeast(0f)
                return if(left>0f)Visual(.58f*left*left,1f+.032f*(1f-left),1f,time,true,1f-left)
                    else Visual(time=time)
            }
            remaining=0f
            val fraction=(shield.toFloat()/maxShield).coerceIn(0f,1f)
            val weak=((.40f-fraction)/.40f).coerceIn(0f,1f)
            val smooth=weak*weak*(3f-2f*weak)
            // Irregular, softly varying flicker instead of a uniformly flashing
            // bright sphere. At critical charge the traveling currents dominate.
            val critical=((.17f-fraction)/.17f).coerceIn(0f,1f)
            val pulse=.78f+.13f*sin(time*8.7f)+.09f*sin(time*17.3f+.6f*sin(time*3f))
            val flutter=1f-critical*(1f-pulse)
            // Keep an energy-loaded healthy shield visible throughout the front.
            val solar=solarGlow.coerceIn(0f,1f)
            val interference=(.55f+.45f*sin(time*6.1f).let{it*it})
            return Visual(maxOf(.46f*smooth*flutter,.62f*sqrt(solar)*interference),1f,maxOf(smooth,solar),time)
        }
    }
}
