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
        VektarFleet.Surface.ARKON_EXP_SERVICE->2
        else->-1
    }
    fun decal(s:VektarFleet.Surface)=side(s)||labelIndex(s)>=0
    // One unique strip per real exterior bevel. U is reversed on port so
    // stencils read normally from either side; V tracks the tapered armor.
    fun uv(s:VektarFleet.Surface,x:Float,y:Float,z:Float):VektarMetal.UV{
        val index=labelIndex(s)
        if(index<0)return uv(x,y,z)
        val z0=when(index){0->4.50f;1->-5.67f;else->-4.55f}
        val z1=when(index){0->5.53f;1->-4.55f;else->-3.42f}
        val t=((z-z0)/(z1-z0)).coerceIn(0f,1f)
        val y0=when(index){0->-.12f;1->-.08f;else->-.04f}
        val y1=when(index){0->-.16f;1->-.04f;else->-.02f}
        val h0=when(index){0->.39f;1->.36f;else->.49f}
        val h1=when(index){0->.30f;1->.49f;else->.66f}
        val h=h0+(h1-h0)*t
        val low=y0+(y1-y0)*t+h*.34f+.025f
        val v=((y-low)/(.66f*h)).coerceIn(0f,1f)
        return VektarMetal.UV(if(x>0f)1f-t else t,(512f+index*160f+8f+144f*v)/HEIGHT)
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
        'H' to "101101111101101",'A' to "010101111101101",'B' to "110101110101110",
        'E' to "111100110100111",'N' to "101111111111101",'G' to "111100101101111",
        'S' to "111100111001111",'V' to "101101101101010",'0' to "111101101101111",
        '7' to "111001010010010",'3' to "111001111001111",'4' to "101101111001001",
        '-' to "000000111000000")
    val pixels:IntArray by lazy{
        val data=IntArray(WIDTH*HEIGHT)
        for(y in 0 until HALF*2)for(x in 0 until WIDTH){
            val row=y%HALF
            val yy=Y_MIN+(row+.5f)/HALF*Y_SPAN
            val zz=Z_MIN+(x+.5f)/WIDTH*Z_SPAN
            val panel=floor((zz+7.8f)/.64f).toInt()
            val edge=(zz+7.8f)-panel*.64f
            val colour=when{
                yy<-.22f->0x3c464d
                yy<-.185f->0x252c31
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
        fun label(side:Int,z:Float,y:Float,label:String){
            val step=.035f
            // Each side reads correctly when seen from outside.
            val direction=if(side==0)-1f else 1f
            for((i,ch) in label.withIndex()){
                val glyph=glyphs[ch]?:continue
                for(row in 0..4)for(col in 0..2)if(glyph[row*3+col]=='1'){
                    val dz=(i*4+col-(label.length*4-1)/2f)*step
                    rect(side,z+direction*dz,y+(2-row)*step,step*.96f,step*.96f,rgba(0x202a30))
                }
            }
        }
        fun window(side:Int,z:Float,y:Float,lit:Boolean){
            rect(side,z,y,.124f,.105f,rgba(0x788087))
            rect(side,z,y,.099f,.079f,rgba(0x242d34))
            if(lit){
                rect(side,z,y,.076f,.054f,rgba(0xffc983,0))
                rect(side,z,y+.009f,.054f,.030f,rgba(0xffedc7,0))
            }else rect(side,z,y,.073f,.052f,rgba(0x424950))
        }
        fun hatch(side:Int,z:Float,y:Float,name:String){
            rect(side,z,y,1.02f,.30f,rgba(0x6c7476))
            rect(side,z,y,.98f,.27f,rgba(0x313b42))
            rect(side,z,y,.94f,.235f,rgba(0xbebdb4))
            rect(side,z-.45f,y,.025f,.10f,rgba(0x737e84))
            rect(side,z+.45f,y,.025f,.10f,rgba(0x737e84))
            label(side,z,y,name)
            rect(side,z+.43f,y+.059f,.050f,.033f,rgba(0x69dbdf,0))
            rect(side,z-.43f,y-.059f,.05f,.033f,rgba(0xffd396,0))
        }
        for(side in 0..1){
            hatch(side,3.80f,-.25f,"HAB-07")
            hatch(side,-5.06f,-.11f,"ENG-3A")
            hatch(side,-3.08f,-.18f,"SV-04")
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
        for((index,name) in listOf("HAB-07","ENG-3A","SV-04").withIndex()){
            val b=512+index*160
            for(y in b until b+160)for(x in 0 until WIDTH)
                data[y*WIDTH+x]=paint(0xe9dfcf,(hash(x,y)-128)/28)
            panelRect(56,b+16,968,b+144,rgba(0x333b42))
            panelRect(65,b+23,959,b+137,rgba(0xaaa599))
            panelRect(74,b+30,950,b+130,rgba(0xded4c1))
            for(x in listOf(91,923))for(y in listOf(b+34,b+119))
                panelRect(x,y,x+10,y+7,rgba(0x40474b))
            panelRect(115,b+49,145,b+110,rgba(0x333b42))
            panelRect(121,b+55,139,b+104,rgba(if(index==1)0xffbb62 else 0x7ce3e6,0))
            panelRect(879,b+49,909,b+110,rgba(0x333b42))
            panelRect(885,b+55,903,b+104,rgba(0xffcc82,0))
            val step=26
            val start=(WIDTH-(name.length*4-1)*step)/2
            for((i,ch) in name.withIndex()){
                val glyph=glyphs[ch]?:continue
                for(row in 0..4)for(col in 0..2)if(glyph[row*3+col]=='1'){
                    val x=start+(i*4+col)*step
                    val y=b+40+(4-row)*16
                    panelRect(x,y,x+step,y+16,rgba(0x252e34))
                }
            }
            if(index==1)for(y in b+38 until b+122)for(x in 158 until 204)
                if((x+(y-b)/2)%23<10)data[y*WIDTH+x]=rgba(0xc97831)
        }
        data
    }
    fun sample(u:Float,v:Float):Int{
        val x=(u*WIDTH).toInt().coerceIn(0,WIDTH-1)
        val y=(v*HEIGHT).toInt().coerceIn(0,HEIGHT-1)
        return pixels[y*WIDTH+x]
    }
}
