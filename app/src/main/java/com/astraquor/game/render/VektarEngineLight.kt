package com.astraquor.game.render

import kotlin.math.sin

/** Engine core brightness. No physics or ship balance changes. */
object VektarEngineLight {
    fun output(speed:Int,phase:Float,effects:Boolean):Float{
        if(!effects)return .65f
        val thrust=speed.coerceIn(0,900)/900f
        val pulse=(sin(phase)+1f)*.5f
        return (.32f+.51f*thrust+.14f*pulse).coerceIn(0f,1f)
    }
}
