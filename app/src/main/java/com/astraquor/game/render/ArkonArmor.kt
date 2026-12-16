package com.astraquor.game.render
import kotlin.math.*

/** Dedicated M7 paint/relief atlas: worn ceramic-metal panels, scratches,
 * recessed fasteners and industrial service channels. Alpha is height. */
object ArkonArmor {
    const val SIZE=1024
    fun applies(s:VektarFleet.Surface)=s in setOf(VektarFleet.Surface.ARKON_WHITE,VektarFleet.Surface.ARKON_GRAPHITE,VektarFleet.Surface.ARKON_ORANGE,VektarFleet.Surface.ARKON_DARK)
    private fun hash(x:Int,y:Int):Int{
        var h=x*374761393+y*668265263
        h=(h xor (h ushr 13))*1274126177
        return (h xor (h ushr 16)) and 255
    }
    private fun pixel(x:Int,y:Int):Int{
        val row=y/256;val u=(x+row%2*128) and 511;val v=y and 255
        val edge=min(min(u,511-u),min(v,255-v))
        val f=hash(x,y)
        var n=188+hash(x/128,y/64)%42;var h=202
        when{
            edge<3->{n=35;h=46}
            edge<8->{n=99;h=113}
            edge<15->{n=235;h=184}
            v in 19..37&&u in 42..470->{n=if(v in 24..32)55 else 134;h=if(v in 24..32)76 else 147}
            u in 360..459&&v in 80..169&&row%2==0->{
                val d=min(min(u-360,459-u),min(v-80,169-v))
                n=if(d<4)235 else if(d<8)62 else 164;h=if(d<4)211 else if(d<8)76 else 171
            }
            else->{
                val dx=min(abs(u-23),abs(u-488));val dy=min(abs(v-59),abs(v-230))
                if(dx*dx+dy*dy<44){n=if(dx*dx+dy*dy<12)62 else 238;h=155}
            }
        }
        if(edge in 8..32&&hash(x/4,y/4)>227){n=249;h=152}
        if(u in 56..440&&v in 190..215&&hash(x/18,y/3)>244){n=102;h=172}
        if(u in 65..450&&v in 41..49&&u%37<20){n=137;h=155}
        if(f>251&&hash(x/3,y/26)>190)n-=30
        n=(n+(f-128)/18+(hash(x,0)-128)/28).coerceIn(0,255)
        return (h shl 24) or (n shl 16) or (n shl 8) or n
    }
    val pixels:IntArray by lazy{IntArray(SIZE*SIZE){pixel(it%SIZE,it/SIZE)}}
    fun sample(u:Float,v:Float):Int{
        val x=floor(u*SIZE*.38f).toInt() and 1023
        val y=floor(v*SIZE*.38f).toInt() and 1023
        return pixels[y*SIZE+x]
    }
}
