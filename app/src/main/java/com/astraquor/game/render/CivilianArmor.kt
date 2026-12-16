package com.astraquor.game.render

import kotlin.math.*

/** Distinct neutral albedo/relief tiles for civilian alloys.
 * RGB is an albedo multiplier, alpha is shallow relief, never transparency. */
object CivilianArmor{
    const val SIZE=512
    private const val MASK=SIZE-1
    fun applies(s:VektarFleet.Surface)=s.name.startsWith("CV_")||s.name.startsWith("CS_")
    fun isSiran(s:VektarFleet.Surface)=s.name.startsWith("CS_")
    private fun hash(x:Int,y:Int):Int{
        var n=x*374761393+y*668265263
        n=(n xor (n ushr 13))*1274126177
        return (n xor (n ushr 16)) and 255
    }
    private fun pixel(x:Int,y:Int,siran:Boolean):Int{
        // Siran has larger rounded rectangular plates and sparse service ports;
        // Vektar uses swept, staggered angular panels and brushed graphite alloy.
        val row=y/(if(siran)256 else 128)
        val bend=if(siran)0 else ((y%128)*.34f).roundToInt()
        val xx=(x+bend+if(row%2==0)0 else 128) and MASK
        val u=xx%256;val v=y%(if(siran)256 else 128)
        val height=if(siran)256 else 128
        val corner=if(siran)10 else 6
        val e=min(min(u,255-u),min(v,height-1-v))
        val diagonal=min(u,255-u)+min(v,height-1-v)
        val variant=hash(xx/256,row)%5
        var n=if(siran)231+variant*3 else 218+variant*4
        var relief=219
        when{
            e<=2||diagonal<corner->{n=163;relief=146}
            e<=4->{n=204;relief=186}
            e<=6->{n=245;relief=228}
            variant==2&&u in 37..83&&v in 28..51->{
                val d=min(min(u-37,83-u),min(v-28,51-v))
                n=if(d<2)243 else if(d<4)174 else 215
                relief=if(d<4)177 else 211
            }
            else->{
                val dx=min(abs(u-14),abs(u-241));val dy=min(abs(v-14),abs(v-(height-15)))
                if(dx*dx+dy*dy<7){n=185;relief=184}
            }
        }
        n=(n+(hash(x,y)-128)/45+(hash(x,0)-128)/42).coerceIn(140,255)
        return (relief shl 24) or (n shl 16) or (n shl 8) or n
    }
    private val vektar by lazy{IntArray(SIZE*SIZE){i->pixel(i%SIZE,i/SIZE,false)}}
    private val siran by lazy{IntArray(SIZE*SIZE){i->pixel(i%SIZE,i/SIZE,true)}}
    fun pixels(siranStyle:Boolean)=if(siranStyle)siran else vektar
    fun sample(u:Float,v:Float,siranStyle:Boolean):Int{
        val x=floor(u*SIZE*(.38f/1.1f)).toInt() and MASK
        val y=floor(v*SIZE*(.38f/1.1f)).toInt() and MASK
        return pixels(siranStyle)[y*SIZE+x]
    }
}
