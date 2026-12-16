package com.astraquor.game.render

import kotlin.math.*

/** Fine curved alloy panels: neutral albedo in RGB, relief in alpha.
 * The authored procedural pattern is shared by the six Elior hulls.
 * Metallic purple base tint is applied by the renderer. */
object EliorArmor {
    const val SIZE=1024
    private const val MASK=SIZE-1
    fun applies(s:VektarFleet.Surface)=when(s){
        VektarFleet.Surface.ELIOR_HULL,VektarFleet.Surface.ELIOR_PLATE,VektarFleet.Surface.ELIOR_DARK->true
        else->false
    }
    private fun hash(x:Int,y:Int):Int{
        var h=x*374761393+y*668265263
        h=(h xor (h ushr 13))*1274126177
        return (h xor (h ushr 16)) and 255
    }
    private fun pixel(x:Int,y:Int):Int{
        // Curved diagonal seams repeat without abrupt discontinuity.
        val bend=(45f*sin(2f*PI.toFloat()*y/SIZE)+12f*sin(4f*PI.toFloat()*y/SIZE)).roundToInt()
        val row=y/256
        val u=(x+bend+row%2*128) and 255
        val v=y and 255
        val variant=hash(((x+bend) and MASK)/256,row)%4
        val edge=min(u,255-u)
        val cross=min(v,255-v)
        val fine=hash(x,y)
        var n=204+variant*6+(fine-128)/31
        var relief=202
        when{
            edge<2||cross<2->{n=49;relief=52}
            edge<5||cross<4->{n=111;relief=118}
            edge<8||cross<7->{n=236;relief=185}
            // Narrow swept service channels with recessed micro-louvers.
            u in 20..32&&v in 38..218->{
                n=if(u in 23..29)58 else 135
                relief=if(u in 23..29)75 else 140
                if(v%17 in 4..6){n=153;relief=169}
            }
            variant==1&&u in 155..211&&v in 78..145->{
                val d=min(min(u-155,211-u),min(v-78,145-v))
                n=if(d<3)226 else if(d<6)76 else 187
                relief=if(d<3)215 else if(d<6)92 else 183
                if(u in 166..199&&v in 108..111){n=80;relief=100}
            }
            else->{
                val dx=min(abs(u-17),abs(u-237));val dy=min(abs(v-19),abs(v-235))
                val rr=dx*dx+dy*dy
                if(rr<17){n=if(rr<6)86 else 235;relief=if(rr<6)126 else 210}
                if(variant==3&&u in 187..225&&v in 206..211&&u%10<6){n=132;relief=193}
            }
        }
        val brush=(hash(x,0)-128)/42
        val scratch=if(hash(x/2,7)>252&&hash(x/4,y/31)>186)-22 else 0
        val worn=if(edge in 5..10&&hash(x/3,y/5)>235)16 else 0
        n=(n+brush+scratch+worn).coerceIn(0,255)
        return (relief shl 24) or (n shl 16) or (n shl 8) or n
    }
    val pixels:IntArray by lazy{IntArray(SIZE*SIZE){i->pixel(i%SIZE,i/SIZE)}}
    fun sample(u:Float,v:Float):Int{
        val x=floor(u*SIZE*.38f).toInt() and MASK
        val y=floor(v*SIZE*.38f).toInt() and MASK
        return pixels[y*SIZE+x]
    }
}
