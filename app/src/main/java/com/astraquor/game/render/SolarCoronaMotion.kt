package com.astraquor.game.render

import kotlin.math.PI
import kotlin.math.sin

/** A continuous 120-second cycle (also divides the sky clock's 7200s wrap).
 * Independent stellar phases prevent synchronized binary-star pulsations. */
internal object SolarCoronaMotion {
    private val tau=(2.0*PI).toFloat()
    data class Sample(val cycle:Float,val seed:Float,val rotationDegrees:Float,val scale:Float,val opacity:Float)
    fun sample(seconds:Float,phaseDegrees:Float):Sample{
        val cycle=(seconds%120f)/120f*tau
        val seed=phaseDegrees/360f*tau
        val wave=sin(18f*cycle+seed)
        val sweep=sin(7f*cycle+seed)
        return Sample(cycle,seed,cycle*360f/tau+phaseDegrees+6f*sweep,
            1f+.025f*wave,.91f+.09f*sin(23f*cycle+seed))
    }
}
