package com.astraquor.game.ui

import kotlin.math.min
import kotlin.math.max

/** The visible center is stored in galaxy coordinates, independent of screen size. */
internal class GalaxyMapViewport(currentX:Float,currentY:Float){
    companion object {
        const val MIN_ZOOM=1f
        const val MAX_ZOOM=5f
    }
    var zoom=MAX_ZOOM
        private set
    private var centerX=currentX
    private var centerY=currentY

    fun mapSize(width:Int,height:Int)=min(width,height).coerceAtLeast(1)*.91f*zoom
    fun offsetX(width:Int,height:Int)=(.5f-centerX)*mapSize(width,height)
    fun offsetY(width:Int,height:Int)=(.5f-centerY)*mapSize(width,height)
    fun x(worldX:Float,width:Int,height:Int)=width*.5f+(worldX-centerX)*mapSize(width,height)
    fun y(worldY:Float,width:Int,height:Int)=height*.5f+(worldY-centerY)*mapSize(width,height)

    /** Overview intentionally returns to the complete galaxy, not just the current system. */
    fun reset(){zoom=MIN_ZOOM;centerX=.5f;centerY=.5f}

    fun scaleBy(factor:Float,width:Int,height:Int,focusX:Float=0f,focusY:Float=0f){
        val before=mapSize(width,height)
        zoom=(zoom*factor).coerceIn(MIN_ZOOM,MAX_ZOOM)
        val after=mapSize(width,height)
        // Keep the galaxy point under the pinch (or the window center for +/-).
        centerX+=focusX*(1f/before-1f/after)
        centerY+=focusY*(1f/before-1f/after)
        constrain(width,height)
    }
    fun pan(dx:Float,dy:Float,width:Int,height:Int){
        val size=mapSize(width,height)
        centerX-=dx/size;centerY-=dy/size
        constrain(width,height)
    }
    private fun constrain(width:Int,height:Int){
        if(zoom<=1.0001f){centerX=.5f;centerY=.5f;return}
        val limit=.5f+max(width,height)*.15f/mapSize(width,height)
        centerX=centerX.coerceIn(.5f-limit,.5f+limit)
        centerY=centerY.coerceIn(.5f-limit,.5f+limit)
    }
}
