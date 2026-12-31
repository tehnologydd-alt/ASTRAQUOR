package com.astraquor.game.render
import kotlin.math.*

/** M7 authored procedural alloy atlas. RGB contains cool alloy, baked cavity
 * shading and wear; alpha is relief (never opacity). Tiled in hull units.
 * The concept illustration is a reference, not an original UV texture. */
object ArkonArmor {
    const val SIZE=1024
    const val SCALE=.64f
    fun applies(s:VektarFleet.Surface)=when(s){
        VektarFleet.Surface.ARKON_WHITE,VektarFleet.Surface.ARKON_GRAPHITE,
        VektarFleet.Surface.ARKON_ORANGE,VektarFleet.Surface.ARKON_DARK,
        VektarFleet.Surface.ARKON_EXP_IVORY,VektarFleet.Surface.ARKON_EXP_GRAPHITE,
        VektarFleet.Surface.ARKON_EXP_COPPER,VektarFleet.Surface.ARKON_EXP_DARK->true
        else->false
    }
    private fun hash(x:Int,y:Int):Int{
        var h=x*374761393+y*668265263
        h=(h xor (h ushr 13))*1274126177
        return (h xor (h ushr 16)) and 255
    }
    private fun pixel(x:Int,y:Int):Int{
        val row=y/256
        val u=(x+row%2*128) and 511
        val v=y and 255
        val variant=hash(((x+row%2*128) and 1023)/512,row)%4
        // Clipped corners, inset narrow channels and layered chamfers.
        val corner=min(u,511-u)+min(v,255-v)-18
        val edge=min(min(min(u,511-u),min(v,255-v)),corner)
        val grain=hash(x,y)
        var n=219+variant*6;var height=215
        when{
            edge<3->{n=204;height=195}
            edge<7->{n=213;height=205}
            edge<10->{n=235;height=210}
            v in 32..45&&u in 105..250->{
                n=if(v in 36..40)105 else 160
                height=if(v in 36..40)125 else 165
                if(u%31 in 4..8&&v in 32..43){n=151;height=170}
            }
            variant==0&&u in 331..453&&v in 76..180->{
                val d=min(min(u-331,453-u),min(v-76,180-v))
                n=if(d<3)245 else if(d<6)95 else if(d<10)160 else 179
                height=if(d<3)205 else if(d<6)100 else if(d<10)155 else 186
                if(u in 348..436&&v in 96..158&&u%16 in 1..5){n=69;height=85}
            }
            variant==1&&u in 65..184&&v in 89..164->{
                val d=min(min(u-65,184-u),min(v-89,164-v))
                n=if(d<3)248 else if(d<5)105 else 210
                height=if(d<3)202 else if(d<5)110 else 201
                if(v in 114..119&&u in 87..162){n=115;height=132}
            }
            variant>=2&&u in 300..458&&v in 115..145->{
                val d=min(min(u-300,458-u),min(v-115,145-v))
                n=if(d<3)235 else if(d<7)66 else if(u%20<5)151 else 86
                height=if(d<3)200 else if(d<7)65 else 137
            }
            else->{
                val dx=min(abs(u-27),abs(u-484));val dy=min(abs(v-70),abs(v-220))
                val d=dx*dx+dy*dy
                if(d<49){n=if(d<8)38 else if(dx<2)122 else 249;height=if(d<8)55 else 186}
                if(u in 45..467&&v in 232..237&&u%39<17){n=120;height=156}
            }
        }
        // Patchy dirt gathers at edges; fine scratches follow the metal grain.
        val stain=hash(x/22,y/17)/12
        if(edge in 15..38)n-=stain
        if(hash(x/3,17)>247&&hash(x/5,y/27)>153&&edge>12)n-=29
        if(grain>252&&edge>18)n-=20
        // Bright exposed metal on chipped paint: low relief distinguishes
        // these from bright raised bevels for the material shader.
        if(edge in 10..26&&hash(x/5,y/3)>223){n=251;height=153}
        n=(n+(grain-128)/25+(hash(x,0)-128)/30).coerceIn(0,255)
        val red=(n-3).coerceIn(0,255)
        val green=n
        val blue=(n+5).coerceIn(0,255)
        return (height shl 24) or (red shl 16) or (green shl 8) or blue
    }
    val pixels:IntArray by lazy{IntArray(SIZE*SIZE){i->pixel(i%SIZE,i/SIZE)}}
    fun sample(u:Float,v:Float):Int{
        val x=floor(u*SIZE*SCALE/1.1f).toInt() and (SIZE-1)
        val y=floor(v*SIZE*SCALE/1.1f).toInt() and (SIZE-1)
        return pixels[y*SIZE+x]
    }
}
