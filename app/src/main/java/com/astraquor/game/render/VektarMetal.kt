package com.astraquor.game.render

import com.badlogic.gdx.math.Vector3
import kotlin.math.abs

/** Small tileable grayscale albedo, shared by the OpenGL and Canvas renderers.
 * No network, external assets or changes to the physical mesh. */
object VektarMetal {
    const val SIZE=128
    private fun hash(x:Int,y:Int):Int{
        var h=(x and 127)*374761393+(y and 127)*668265263
        h=(h xor (h ushr 13))*1274126177
        return h xor (h ushr 16)
    }
    private fun noise(x:Int,y:Int)=hash(x,y) and 255
    fun intensity(x:Int,y:Int):Int{
        val a=x and 127;val b=y and 127
        // Fine longitudinal brushed grain, irregular short scratches and pitting.
        val brush=(noise(a,0)-128)/13
        val fine=(noise(a,b)-128)/17
        val coarse=(noise(a/4,b/8)-128)/24
        val scratch=if(noise(a,19)>248 && noise(a,b/13)>112) -22 else 0
        val pit=if(noise(a,b)>253) -32 else 0
        val edge=if(noise(a-1,b)>253) 12 else 0
        return (230+brush+fine+coarse+scratch+pit+edge).coerceIn(155,255)
    }
    fun civilian(s:VektarFleet.Surface)=s.name.startsWith("CIV_")
    fun civilianGlass(s:VektarFleet.Surface)=s==VektarFleet.Surface.CIV_GLASS||s==VektarFleet.Surface.CIV_VIOLET_GLASS
    fun applies(s:VektarFleet.Surface)=when(s){
        VektarFleet.Surface.HULL,VektarFleet.Surface.PLATE,VektarFleet.Surface.PLATE_ALT,
        VektarFleet.Surface.RED,VektarFleet.Surface.RED_ALT,VektarFleet.Surface.NOZZLE_RIM,
        VektarFleet.Surface.HATCH,VektarFleet.Surface.FASTENER,VektarFleet.Surface.EDGE,
        VektarFleet.Surface.SIDE_DARK,VektarFleet.Surface.NOZZLE_BAND,VektarFleet.Surface.TARGON_ARMOR,VektarFleet.Surface.TARGON_OCHRE->true
        else->civilian(s)&&!civilianGlass(s)
    }
    data class UV(val u:Float,val v:Float)
    /** Project on the dominant face plane. Coordinates are in local hull units,
     * so neighboring coplanar panels use the same texture scale. */
    fun uv(vertex:Vector3,normal:Vector3):UV{
        val x=abs(normal.x);val y=abs(normal.y);val z=abs(normal.z)
        return when{
            y>=x&&y>=z->UV(vertex.x*1.1f,vertex.z*1.1f)
            x>=z->UV(vertex.y*1.1f,vertex.z*1.1f)
            else->UV(vertex.x*1.1f,vertex.y*1.1f)
        }
    }
}
