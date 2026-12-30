package com.astraquor.game.render

import kotlin.math.*

/** Unique port/starboard paint and decals, projected onto the real lateral
 * armor plates. No physical holes, extra polygons or repeated windows.
 * Alpha is a signal mask: 255 normal paint, 0 lit windows, 40 navigation. */
object ArkonExpedition{
    const val WIDTH=1024
    const val HEIGHT=1024
    private const val HALF=256
    private const val Z_MIN=-7.8f
    private const val Z_SPAN=15.6f
    private const val Y_MIN=-1.2f
    private const val Y_SPAN=2.4f
    fun side(surface:VektarFleet.Surface)=surface==VektarFleet.Surface.ARKON_EXP_SIDE
    fun uv(x:Float,y:Float,z:Float):VektarMetal.UV{
        val u=((z-Z_MIN)/Z_SPAN).coerceIn(0f,1f)
        val v=((y-Y_MIN)/Y_SPAN).coerceIn(.004f,.996f)
        return VektarMetal.UV(u,(v+if(x<0f)1f else 0f)*.25f)
    }
    private fun labelIndex(s:VektarFleet.Surface)=when(s){
        VektarFleet.Surface.ARKON_EXP_HAB->0
        VektarFleet.Surface.ARKON_EXP_ENG->1
        VektarFleet.Surface.ARKON_EXP_ROOF->2
        VektarFleet.Surface.ARKON_EXP_STRIPE->3
        else->-1
    }
    fun decal(s:VektarFleet.Surface)=side(s)||labelIndex(s)>=0
    // One unique strip per real exterior bevel. U is reversed on port so
    // stencils read normally from either side; V tracks the tapered armor.
    fun uv(s:VektarFleet.Surface,x:Float,y:Float,z:Float):VektarMetal.UV{
        val index=labelIndex(s)
        if(index<0)return uv(x,y,z)
        if(index==2){
            val u=((z+.44f)/2.12f).coerceIn(0f,1f)
            val v=((abs(x)-1.328f)/.704f).coerceIn(0f,1f)
            return VektarMetal.UV(u,(832f+4f+152f*v)/HEIGHT)
        }
        if(index==3){
            val u=((z-4.50f)/1.03f).coerceIn(0f,1f)
            val v=((abs(x)-.43f)/.82f).coerceIn(0f,1f)
            return VektarMetal.UV(u,(992f+2f+28f*v)/HEIGHT)
        }
        val center=if(index==0)4.37f else -4.85f
        val cy=if(index==0)-.065f else .075f
        val halfZ=if(index==0).66f else .69f
        val halfY=if(index==0).154f else .175f
        val t=((z-center+halfZ)/(2f*halfZ)).coerceIn(0f,1f)
        val v=((y-cy+halfY)/(2f*halfY)).coerceIn(0f,1f)
        return VektarMetal.UV(if(x>0f)1f-t else t,(512f+index*160f+4f+152f*v)/HEIGHT)
    }
    private fun hash(x:Int,y:Int):Int{
        var h=x*374761393+y*668265263
        h=(h xor (h ushr 13))*1274126177
        return (h xor (h ushr 16)) and 255
    }
    private fun rgba(rgb:Int,alpha:Int=255)=(alpha shl 24) or rgb
    private fun paint(rgb:Int,delta:Int):Int{
        fun channel(s:Int)=(((rgb ushr s) and 255)+delta).coerceIn(0,255)
        return rgba((channel(16) shl 16) or (channel(8) shl 8) or channel(0))
    }
    private val glyphs=mapOf(
        '0' to "01110100011001110101110011000101110",
        '3' to "11110000010000101110000010000111110",
        '7' to "11111000010001000100010000100001000",
        'H' to "10001100011000111111100011000110001",
        'A' to "01110100011000111111100011000110001",
        'B' to "11110100011000111110100011000111110",
        'E' to "11111100001000011110100001000011111",
        'N' to "10001110011100110101100111001110001",
        'G' to "01111100001000010111100011000101110",
        '-' to "00000000000000011111000000000000000")
    val pixels:IntArray by lazy{
        val data=IntArray(WIDTH*HEIGHT)
        for(y in 0 until HALF*2)for(x in 0 until WIDTH){
            val row=y%HALF
            val yy=Y_MIN+(row+.5f)/HALF*Y_SPAN
            val zz=Z_MIN+(x+.5f)/WIDTH*Z_SPAN
            val panel=floor((zz+7.8f)/.64f).toInt()
            val edge=(zz+7.8f)-panel*.64f
            val colour=when{
                zz>=6.15f->0xe78a39
                yy<-.18f->0x242c32
                yy<-.145f->0x30353a
                else->0xeee4d3
            }
            val noise=(hash(x,row)-128)/22+(hash(x/3,row/4)-128)/42
            val seam=if(edge<.015f||edge>.625f)-38 else if(edge<.035f||edge>.605f)10 else 0
            val shade=(hash(panel,7)-128)/18
            data[y*WIDTH+x]=paint(colour,noise+seam+shade)
        }
        fun rect(side:Int,z:Float,y:Float,w:Float,h:Float,colour:Int){
            val x0=floor((z-w/2-Z_MIN)/Z_SPAN*WIDTH).toInt().coerceIn(0,WIDTH-1)
            val x1=ceil((z+w/2-Z_MIN)/Z_SPAN*WIDTH).toInt().coerceIn(0,WIDTH-1)
            val y0=floor((y-h/2-Y_MIN)/Y_SPAN*HALF).toInt().coerceIn(0,HALF-1)
            val y1=ceil((y+h/2-Y_MIN)/Y_SPAN*HALF).toInt().coerceIn(0,HALF-1)
            for(yy in y0..y1)for(xx in x0..x1)data[(side*HALF+yy)*WIDTH+xx]=colour
        }
        fun window(side:Int,z:Float,y:Float,lit:Boolean){
            rect(side,z,y,.124f,.105f,rgba(0x788087))
            rect(side,z,y,.099f,.079f,rgba(0x242d34))
            if(lit){
                rect(side,z,y,.076f,.054f,rgba(0xffc983,0))
                rect(side,z,y+.009f,.054f,.030f,rgba(0xffedc7,0))
            }else rect(side,z,y,.073f,.052f,rgba(0x424950))
        }
        for(side in 0..1){
            for(i in 0..6)window(side,4.10f+i*.20f,-.06f,(i+side*2)%4!=1)
            for(i in 0..5)window(side,-4.15f-i*.19f,.13f,(i+side)%4!=2)
            for(z in listOf(5.82f,-5.92f)){
                rect(side,z,-.085f,.115f,.095f,rgba(0x353e45))
                rect(side,z,-.085f,.075f,.061f,rgba(if(side==0)0x64ffaa else 0xff6262,40))
            }
        }
        // The upper flank markings have their own atlas area, with a dark
        // outline, copper warning stripe, bolts and readable stencil numbers.
        fun panelRect(x0:Int,y0:Int,x1:Int,y1:Int,rgb:Int){
            for(y in y0 until y1)for(x in x0 until x1)data[y*WIDTH+x]=rgb
        }
        for((index,name) in listOf("HAB-07","ENG-3A").withIndex()){
            val b=512+index*160
            for(y in b until b+160)for(x in 0 until WIDTH)
                data[y*WIDTH+x]=paint(0xe9dfcf,(hash(x,y)-128)/28)
            // Rounded, double-edged metal flange with inset face.
            for(y in 9 until 151)for(x in 22 until 1002){
                val dx=max(0,max(58-x,x-966))
                val dy=max(0,max(30-y,y-130))
                val corner=dx*dx/1296f+dy*dy/441f
                if(corner<=1f)data[(b+y)*WIDTH+x]=rgba(0x293138)
            }
            panelRect(58,b+18,966,b+142,rgba(0x8b8980))
            panelRect(67,b+26,957,b+134,rgba(0xc2b9a8))
            panelRect(75,b+34,949,b+126,rgba(0xd8d0bf))
            for(x in listOf(91,923))for(y in listOf(b+34,b+119))
                panelRect(x,y,x+10,y+7,rgba(0x40474b))
            panelRect(115,b+49,145,b+110,rgba(0x333b42))
            panelRect(121,b+55,139,b+104,rgba(if(index==1)0xffbb62 else 0x7ce3e6,0))
            panelRect(879,b+49,909,b+110,rgba(0x333b42))
            panelRect(885,b+55,903,b+104,rgba(0xffcc82,0))
            val step=15
            val start=(WIDTH-(name.length*6-1)*step)/2
            for((i,ch) in name.withIndex()){
                val glyph=glyphs[ch]?:continue
                for(row in 0..6)for(col in 0..4)if(glyph[row*5+col]=='1'){
                    val x=start+(i*6+col)*step
                    val y=b+42+(6-row)*11
                    panelRect(x,y,x+step,y+11,rgba(0x252e34))
                }
            }
            if(index==1)for(y in 45 until 112)for(x in 158 until 211){
                val half=(y-45)*.40f
                val rel=abs(x-184f)
                if(rel<=half&&(rel>=half-5f||y>=105||abs(x-184)<3&&y in 68..90))
                    data[(b+y)*WIDTH+x]=rgba(0xc06925)
            }
        }
        // Roof: unique painted access hatch with four bolts, a brushed
        // graphite centre and a double recessed outline. No physical hole.
        for(y in 832 until 992)for(x in 0 until WIDTH)
            data[y*WIDTH+x]=paint(0xe7dfd0,(hash(x,y)-128)/27)
        panelRect(382,850,670,974,rgba(0x252d34))
        panelRect(389,855,663,969,rgba(0x9b9fa0))
        panelRect(397,860,655,964,rgba(0x58636c))
        panelRect(412,867,640,957,rgba(0x69747c))
        for(x in listOf(411,628))for(y in listOf(868,945)){
            panelRect(x,y,x+14,y+8,rgba(0x303941))
            panelRect(x+3,y+2,x+11,y+4,rgba(0xa3acb0))
        }
        panelRect(504,908,548,916,rgba(0x323b43))
        // Three short copper warning slashes on the forward top armor.
        for(y in 992 until HEIGHT)for(x in 0 until WIDTH){
            val yy=y-992
            val stripe=x-yy*13
            val hit=yy in 8..23&&(stripe in 185..247||stripe in 295..357||stripe in 405..467)
            data[y*WIDTH+x]=paint(if(hit)0xd68035 else 0xe7dfd0,(hash(x,y)-128)/35)
        }
        data
    }
    fun sample(u:Float,v:Float):Int{
        val x=(u*WIDTH).toInt().coerceIn(0,WIDTH-1)
        val y=(v*HEIGHT).toInt().coerceIn(0,HEIGHT-1)
        return pixels[y*WIDTH+x]
    }
}
