package com.astraquor.game.render

import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Shared visual envelope in M7 model coordinates. No effect on simulation. */
object ShieldField {
    const val X=3.35f
    const val Y=2.85f
    const val Z=8.7f
    const val ROWS=18
    const val COLS=36
    val directions=Array((ROWS+1)*(COLS+1)){i->
        val lat=PI.toFloat()*(i/(COLS+1))/ROWS
        val lon=2f*PI.toFloat()*(i%(COLS+1))/COLS
        Vector3(sin(lat)*cos(lon),cos(lat),sin(lat)*sin(lon))
    }
    fun point(d:Vector3)=Vector3(d.x*X,d.y*Y,d.z*Z)
    data class Visual(val alpha:Float=0f,val scale:Float=1f)
    class State {
        private var wasAlive:Boolean?=null
        private var remaining=0f
        private var time=0f
        fun update(shield:Int,maxShield:Int,dt:Float,reset:Boolean=false):Visual {
            val alive=shield>0&&maxShield>0
            val step=dt.coerceIn(0f,.1f)
            if(reset){wasAlive=null;remaining=0f;time=0f}
            time=(time+step)%1000f
            if(wasAlive==true&&!alive)remaining=.45f
            wasAlive=alive
            if(!alive){
                val left=(remaining/.45f).coerceIn(0f,1f)
                remaining=(remaining-step).coerceAtLeast(0f)
                return Visual(.72f*left*left,1f+.045f*(1f-left))
            }
            remaining=0f
            val fraction=(shield.toFloat()/maxShield).coerceIn(0f,1f)
            val weak=((.40f-fraction)/.40f).coerceIn(0f,1f)
            val smooth=weak*weak*(3f-2f*weak)
            val pulse=if(fraction<.15f) .92f+.08f*sin(time*19f) else 1f
            return Visual(.50f*smooth*pulse)
        }
    }
}
