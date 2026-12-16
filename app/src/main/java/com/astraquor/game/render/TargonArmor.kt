package com.astraquor.game.render

import kotlin.math.*

/** Designed industrial texture atlas (1024 square), repeated in hull space.
 * RGB is a neutral albedo multiplier; alpha is relief, never opacity.
 * Different plate patterns, exposed edges, corrosion/pitting, paint chips,
 * bolt heads and warning stencils are generated deterministically offline. */
object TargonArmor {
    const val SIZE=1024
    private const val MASK=SIZE-1
    fun applies(s:VektarFleet.Surface)=when(s){
        VektarFleet.Surface.TARGON_ARMOR,VektarFleet.Surface.TARGON_OCHRE->true
        else->false
    }
    private fun hash(x:Int,y:Int):Int{
        var h=x*374761393+y*668265263
        h=(h xor (h ushr 13))*1274126177
        return (h xor (h ushr 16)) and 255
    }
    private fun noise(x:Int,y:Int,cell:Int):Int{
        val ix=x/cell;val iy=y/cell
        val fx=x%cell;val fy=y%cell
        val period=SIZE/cell
        val a=hash(ix%period,iy%period)
        val b=hash((ix+1)%period,iy%period)
        val c=hash(ix%period,(iy+1)%period)
        val d=hash((ix+1)%period,(iy+1)%period)
        return ((a*(cell-fx)+b*fx)*(cell-fy)+(c*(cell-fx)+d*fx)*fy)/(cell*cell)
    }
    private fun pixel(x:Int,y:Int):Int{
        val row=y/256
        val xx=(x+if(row%2==0)0 else 256) and MASK
        val u=xx%512;val v=y%256;val variant=hash(xx/512,row)%6
        val edge=min(min(u,511-u),min(v,255-v))
        val grime=noise(x,y,32)
        val fine=hash(x,y)
        var n=174+variant*8+(grime-128)/12
        var h=194
        when{
            edge<4->{n=27+(grime/12);h=35}
            edge<8->{n=71;h=86}
            edge<14->{n=139+(grime/5);h=146}
            edge<19->{n=190;h=181}
            v in 25..48&&u in 42..469->{
                val e=min(min(v-25,48-v),min(u-42,469-u))
                n=when{e<2->220;e<5->78;else->42}
                h=when{e<2->195;e<5->114;else->66}
                if(u%35 in 7..12&&v in 33..40){n=155;h=142}
            }
            variant%3==0&&u in 340..460&&v in 87..187->{
                val e=min(min(u-340,460-u),min(v-87,187-v))
                n=when{e<4->227;e<9->55;else->119}
                h=when{e<4->214;e<9->79;else->151}
                if(u in 369..430&&v in 128..137){n=39;h=75}
            }
            variant==3&&u in 65..203&&v in 181..204->{
                n=if((u+v)/13%2==0)204 else 62
                h=184
            }
            else->{
                val dx=min(abs(u-30),abs(u-481))
                val dy=min(abs(v-76),abs(v-228))
                val rr=dx*dx+dy*dy
                if(rr<=81){
                    n=if(rr<20)57 else if(rr<45)126 else 225
                    h=if(rr<20)97 else 211
                }
                // Scattered maintenance stencil marks on selected plates.
                if(variant==4&&v in 93..98&&u in 63..113&&u%13<8){n=225;h=193}
            }
        }
        // Clustered edge chips, exposed steel and sparse short scratches.
        // Do not blanket the painted face in bright white noise.
        val chip= edge in 10..30&&noise(x,y,8)>195&&fine>85
        val isolated= edge>30&&noise(x,y,8)>226&&fine>70
        if(chip||isolated){n=244-(fine%8);h=min(h,166)}
        val brush=(hash(x,0)-128)/31
        val grain=(fine-128)/26
        val scratch=if(hash(x/2,7)>251&&hash(x/4,y/23)>190)-35 else 0
        val pit=if(fine>252&&grime<110)-22 else 0
        n=(n+brush+grain+scratch+pit).coerceIn(0,255)
        return (h shl 24) or (n shl 16) or (n shl 8) or n
    }
    val pixels:IntArray by lazy{IntArray(SIZE*SIZE){i->pixel(i%SIZE,i/SIZE)}}
    fun sample(u:Float,v:Float):Int{
        val x=floor(u*SIZE*.34f).toInt() and MASK
        val y=floor(v*SIZE*.34f).toInt() and MASK
        return pixels[y*SIZE+x]
    }
}
