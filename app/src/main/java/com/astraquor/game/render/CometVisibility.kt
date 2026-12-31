package com.astraquor.game.render

/** Render-only distance compensation, bounded and smooth at both ends. */
internal object CometVisibility{
    fun scale(distance:Double):Double{
        val t=((distance-28_000.0)/255_000.0).coerceIn(0.0,1.0)
        return 1.0+.55*t*t*(3.0-2.0*t)
    }
}
