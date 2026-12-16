package com.astraquor.game.render

import kotlin.math.*

/** Four dedicated civilian alloy atlases. RGB = neutral reflectance; A = shallow relief.
 * Shared between the GPU and the software catalog, no changes to ship geometry. */
object CivilianArmor{
    const val SIZE=512
    private const val MASK=SIZE-1
    // IDs are 1..4 in rendering code, 0 for non-civilian materials.
    fun style(s:VektarFleet.Surface)=when{
        s.name.startsWith("CV_")->1
        s.name.startsWith("CS_")->2
        s.name.startsWith("CT_")->3
        s.name.startsWith("CE_")->4
        else->0
    }
    fun applies(s:VektarFleet.Surface)=style(s)!=0
    fun isSiran(s:VektarFleet.Surface)=style(s)==2
    fun smooth(s:VektarFleet.Surface)=style(s) in listOf(2,4)
    private fun hash(x:Int,y:Int):Int{
        var n=x*374761393+y*668265263
        n=(n xor (n ushr 13))*1274126177
        return (n xor (n ushr 16)) and 255
    }
    private fun legacyPixel(x:Int,y:Int,siran:Boolean):Int{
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
    private fun pixel(x:Int,y:Int,style:Int):Int{
        if(style==2)return legacyPixel(x,y,true)
        val height=when(style){1->128;3->128;else->256}
        val row=y/height
        val bend=when(style){
            1->((y%height)*.30f).roundToInt()
            4->(20f*sin(y*2f*PI.toFloat()/SIZE)).roundToInt()
            else->0
        }
        val xx=(x+bend+if(row%2==0)0 else 128) and MASK
        val u=xx%256;val v=y%height
        val variant=hash(xx/256,row+style*19)%5
        val e=min(min(u,255-u),min(v,height-1-v))
        val diagonal=min(u,255-u)+min(v,height-1-v)
        val corner=when(style){1->10;2->13;3->15;else->8}
        var n=when(style){1->218;2->228;3->212;else->235}+variant*3
        var relief=224
        when{
            e<=2||diagonal<corner->{n=if(style==3)154 else 177;relief=154}
            e<=4->{n=206;relief=193}
            e<=6->{n=245;relief=229}
            style==3&&variant%2==0&&u in 36..219&&v in 24..43->{
                val d=min(min(u-36,219-u),min(v-24,43-v))
                n=if(d<2)238 else if(d<4)166 else if(u%17 in 4..7)186 else 207
                relief=if(d<4)177 else 209
            }
            style==1&&variant==2&&u in 36..102&&v in 25..53->{
                val d=min(min(u-36,102-u),min(v-25,53-v))
                n=if(d<2)241 else if(d<4)179 else 214
                relief=if(d<4)181 else 216
            }
            style==2&&variant==1&&u in 84..173&&v in 100..127->{
                val d=min(min(u-84,173-u),min(v-100,127-v))
                n=if(d<3)239 else if(d<5)185 else 217
                relief=if(d<5)185 else 218
            }
            style==4&&variant==3&&u in 170..219&&v in 60..148->{
                val d=min(min(u-170,219-u),min(v-60,148-v))
                n=if(d<2)245 else if(d<4)193 else 229
                relief=if(d<4)195 else 220
            }
            else->{
                val dx=min(abs(u-14),abs(u-241));val dy=min(abs(v-14),abs(v-(height-15)))
                if(dx*dx+dy*dy<if(style==3)13 else 7){n=183;relief=181}
            }
        }
        n=(n+(hash(x,y)-128)/55+(hash(x,0)-128)/48).coerceIn(140,255)
        return (relief shl 24) or (n shl 16) or (n shl 8) or n
    }
    private val tiles=Array(4){i->lazy{IntArray(SIZE*SIZE){k->pixel(k%SIZE,k/SIZE,i+1)}}}
    fun pixels(style:Int)=tiles[(style-1).coerceIn(0,3)].value
    fun pixels(siranStyle:Boolean)=pixels(if(siranStyle)2 else 1)
    fun sample(u:Float,v:Float,style:Int):Int{
        // Preserve the approved 0.1.74 Siran catalog sampling exactly.
        if(style==2){
            val x=floor(u*SIZE*(.38f/1.1f)).toInt() and MASK
            val y=floor(v*SIZE*(.38f/1.1f)).toInt() and MASK
            return pixels(2)[y*SIZE+x]
        }
        val x=u*SIZE*(.38f/1.1f)-.5f;val y=v*SIZE*(.38f/1.1f)-.5f
        val ix=floor(x).toInt();val iy=floor(y).toInt()
        val tx=x-ix;val ty=y-iy
        val a=pixels(style)
        fun p(dx:Int,dy:Int)=a[((iy+dy) and MASK)*SIZE+((ix+dx) and MASK)]
        val p00=p(0,0);val p10=p(1,0);val p01=p(0,1);val p11=p(1,1)
        fun c(shift:Int):Int{
            val a0=((p00 ushr shift)and 255)*(1f-tx)+((p10 ushr shift)and 255)*tx
            val a1=((p01 ushr shift)and 255)*(1f-tx)+((p11 ushr shift)and 255)*tx
            return (a0*(1f-ty)+a1*ty).roundToInt().coerceIn(0,255)
        }
        val n=c(0)
        return (c(24) shl 24) or (n shl 16) or (n shl 8) or n
    }
    fun sample(u:Float,v:Float,siranStyle:Boolean)=sample(u,v,if(siranStyle)2 else 1)
}
