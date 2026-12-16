package com.astraquor.game.render

import kotlin.math.*

/** Industrial Targon albedo multiplier and relief tile. A channel holds height,
 * never opacity. The painted ochre and graphite share the pattern but retain
 * their respective base colors. */
object TargonArmor {
    const val SIZE=512
    fun applies(s:VektarFleet.Surface)=when(s){
        VektarFleet.Surface.TARGON_ARMOR,VektarFleet.Surface.TARGON_OCHRE->true
        else->false
    }
    private fun hash(x:Int,y:Int):Int{
        var h=x*374761393+y*668265263
        h=(h xor (h ushr 13))*1274126177
        return (h xor (h ushr 16)) and 255
    }
    private fun pixel(x:Int,y:Int):Int{
        val row=y/128
        val xx=(x+if(row%2==0)0 else 128) and 511
        val u=xx%256;val v=y%128;val variant=hash(xx/256,row)%4
        val edge=min(min(u,255-u),min(v,127-v))
        var n=178+variant*12;var height=190
        when{
            edge<2->{n=35;height=43}
            edge<5->{n=90;height=102}
            edge<8->{n=232;height=175}
            v in 12..26&&u in 22..233->{
                n=if(v in 15..23)48 else 116;height=if(v in 15..23)68 else 135
                if(u%19 in 3..7&&v in 16..22){n=151;height=148}
            }
            variant%2==0&&u in 177..231&&v in 43..92->{
                val e=min(min(u-177,231-u),min(v-43,92-v))
                n=if(e<3)225 else if(e<6)60 else 127;height=if(e<3)210 else if(e<6)83 else 155
                if(u in 190..218&&v in 61..65){n=43;height=88}
            }
            else->{
                val dx=min(abs(u-15),abs(u-240));val dy=min(abs(v-39),abs(v-113))
                if(dx*dx+dy*dy<13){n=62;height=94}
                else if(dx*dx+dy*dy<25){n=238;height=205}
                else if(variant==3&&v in 96..105&&u in 40..113){n=if((u+v)/8%2==0)224 else 80;height=181}
            }
        }
        val grain=(hash(x,y)-128)/15+(hash(x,0)-128)/20
        val scratch=if(hash(x/2,7)>248&&hash(x,y/19)>128)-38 else 0
        val wear=if(edge in 5..11&&hash(x/3,y/4)>210)33 else 0
        n=(n+grain+scratch+wear).coerceIn(0,255)
        return (height shl 24) or (n shl 16) or (n shl 8) or n
    }
    val pixels:IntArray by lazy{IntArray(SIZE*SIZE){i->pixel(i%SIZE,i/SIZE)}}
    fun sample(u:Float,v:Float):Int{
        val x=floor(u*SIZE*.34f).toInt() and 511
        val y=floor(v*SIZE*.34f).toInt() and 511
        return pixels[y*SIZE+x]
    }
}
