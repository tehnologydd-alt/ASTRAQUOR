package com.astraquor.game.render

import kotlin.math.*

/** Authored procedural material tile: RGB = colored albedo, A = relief height.
 * Shared by the GPU and software preview. All actual hull fragments remain opaque. */
object SiranArmor {
    const val SIZE=512
    private fun hash(x:Int,y:Int):Int{
        var h=x*374761393+y*668265263
        h=(h xor (h ushr 13))*1274126177
        return (h xor (h ushr 16)) and 255
    }
    fun applies(s:VektarFleet.Surface)=when(s){
        VektarFleet.Surface.HULL,VektarFleet.Surface.PLATE,VektarFleet.Surface.PLATE_ALT,
        VektarFleet.Surface.SIDE_DARK,VektarFleet.Surface.HATCH,VektarFleet.Surface.NOZZLE_BAND->true
        else->false
    }
    /** Deliberately asymmetric industrial layout, with broad plates and compact
     * equipment wells, rather than uniform random noise. */
    private fun pixel(x:Int,y:Int):Int{
        val row=y/128
        val xx=(x+if(row%2==0)0 else 64) and 511
        val col=xx/128
        val u=xx%128
        val v=y%128
        val variant=hash(col,row)%5
        val edge=min(min(u,127-u),min(v,127-v))
        var r=94+variant*10;var g=113+variant*10;var b=139+variant*10
        var h=184
        fun set(rr:Int,gg:Int,bb:Int,hh:Int){r=rr;g=gg;b=bb;h=hh}
        when{
            edge<3->set(11,19,30,45)
            edge<6->set(54,74,99,114)
            edge<9->set(170,190,211,170)
            v in 12..37&&u in 16..111->{
                val e=min(min(u-16,111-u),min(v-12,37-v))
                when{
                    e<2->set(145,166,189,149)
                    e<4->set(36,51,68,85)
                    else->{
                        set(13,24,39,50)
                        if((u-21)%13 in 0..3&&v in 18..31)set(55,76,101,105)
                        if(v in 28..31&&u%13 in 5..8)set(227,171,87,121)
                    }
                }
            }
            v in 95..112&&u in 23..104&&variant%2==0->{
                set(15,26,41,65)
                if(u%12 in 2..6&&v in 99..106)set(205,159,85,105)
            }
            u in 12..18&&v in 49..87->set(43,65,89,130)
            v in 44..47&&u in 22..108->set(151,172,193,190)
            else->{
                val bolt=min(abs(u-12),abs(u-115))
                val boltY=min(abs(v-46),abs(v-115))
                if(bolt*bolt+boltY*boltY<=10)set(25,38,51,92)
                else if(bolt*bolt+boltY*boltY<=22)set(168,186,207,195)
                else if(variant==4&&u in 85..103&&v in 66..69)set(177,132,67,184)
            }
        }
        val grain=(hash(x,y)-128)/17+(hash(x/2,0)-128)/25
        val wear=if(edge in 6..11&&hash(x/3,y/4)>238)25 else 0
        val scratch=if(hash(x/2,17)>250&&hash(x,y/17)>205) -17 else 0
        fun c(n:Int)=(n+grain+wear+scratch).coerceIn(0,255)
        return (h shl 24) or (c(r) shl 16) or (c(g) shl 8) or c(b)
    }
    val pixels:IntArray by lazy{IntArray(SIZE*SIZE){i->pixel(i%SIZE,i/SIZE)}}
    fun sample(u:Float,v:Float):Int{
        val x=floor(u*SIZE*.65f).toInt() and (SIZE-1)
        val y=floor(v*SIZE*.65f).toInt() and (SIZE-1)
        return pixels[y*SIZE+x]
    }
}
