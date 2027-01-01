package com.astraquor.game.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class GalaxyMapViewportTest {
    @Test fun opensAtMaximumZoomCenteredOnAnyCurrentSystem(){
        for((x,y) in listOf(.13f to .82f,.92f to .06f,.5f to .5f)){
            val view=GalaxyMapViewport(x,y)
            assertEquals(GalaxyMapViewport.MAX_ZOOM,view.zoom,0f)
            for((w,h) in listOf(1186 to 592,700 to 350,500 to 700)){
                assertEquals(w*.5f,view.x(x,w,h),.001f)
                assertEquals(h*.5f,view.y(y,w,h),.001f)
            }
        }
    }
    @Test fun controlsZoomAroundWindowCenterAndOverviewResets(){
        val view=GalaxyMapViewport(.15f,.8f)
        view.scaleBy(.8f,1200,600)
        assertEquals(4f,view.zoom,.001f)
        assertEquals(600f,view.x(.15f,1200,600),.001f)
        assertEquals(300f,view.y(.8f,1200,600),.001f)
        view.reset()
        assertEquals(1f,view.zoom,0f)
        assertEquals(600f,view.x(.5f,1200,600),.001f)
        assertEquals(300f,view.y(.5f,1200,600),.001f)
    }
    @Test fun pinchKeepsPointUnderFingerAndPanMovesMap(){
        val view=GalaxyMapViewport(.4f,.6f)
        val x=.45f;val y=.62f
        val beforeX=view.x(x,1000,500);val beforeY=view.y(y,1000,500)
        view.scaleBy(.8f,1000,500,beforeX-500f,beforeY-250f)
        assertEquals(beforeX,view.x(x,1000,500),.01f)
        assertEquals(beforeY,view.y(y,1000,500),.01f)
        view.pan(35f,-20f,1000,500)
        assertEquals(beforeX+35f,view.x(x,1000,500),.01f)
        assertEquals(beforeY-20f,view.y(y,1000,500),.01f)
    }
}
