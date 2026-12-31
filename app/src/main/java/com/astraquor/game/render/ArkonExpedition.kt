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
    // One high-resolution stencil strip per marking. Geometry uses these
    // very same bounds to partition the real armor, instead of floating signs.
    data class Stencil(val surface:VektarFleet.Surface,val z:Float,val y:Float,
        val halfZ:Float,val halfY:Float,val atlasY:Int)
    private const val STENCIL_HEIGHT=106
    val stencils=listOf(
        Stencil(VektarFleet.Surface.ARKON_EXP_HAB,4.37f,-.105f,.66f,.065f,512),
        Stencil(VektarFleet.Surface.ARKON_EXP_ENG,-4.85f,-.065f,.69f,.085f,618),
        Stencil(VektarFleet.Surface.ARKON_EXP_SERVICE,2.87f,-.115f,.72f,.115f,724))
    fun decal(s:VektarFleet.Surface)=side(s)||stencils.any{it.surface==s}||
        s==VektarFleet.Surface.ARKON_EXP_ROOF||s==VektarFleet.Surface.ARKON_EXP_STRIPE
    fun uv(s:VektarFleet.Surface,x:Float,y:Float,z:Float):VektarMetal.UV{
        if(s==VektarFleet.Surface.ARKON_EXP_ROOF){
            val u=((z+.44f)/2.12f).coerceIn(0f,1f)
            val v=((abs(x)-1.328f)/.704f).coerceIn(0f,1f)
            return VektarMetal.UV(u,(832f+4f+152f*v)/HEIGHT)
        }
        if(s==VektarFleet.Surface.ARKON_EXP_STRIPE){
            val u=((z-4.50f)/1.03f).coerceIn(0f,1f)
            val v=((abs(x)-.43f)/.82f).coerceIn(0f,1f)
            return VektarMetal.UV(u,(992f+2f+28f*v)/HEIGHT)
        }
        val label=stencils.firstOrNull{it.surface==s}?:return uv(x,y,z)
        val t=((z-label.z+label.halfZ)/(2f*label.halfZ)).coerceIn(0f,1f)
        val v=((y-label.y+label.halfY)/(2f*label.halfY)).coerceIn(0f,1f)
        return VektarMetal.UV(if(x>0f)1f-t else t,(label.atlasY+2f+(STENCIL_HEIGHT-4f)*v)/HEIGHT)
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
        // Service names are paint on the armor. No metallic raised edging
        // or simulated mounting screws; preserve the tiny status lights.
        fun panelRect(x0:Int,y0:Int,x1:Int,y1:Int,rgb:Int){
            for(y in y0 until y1)for(x in x0 until x1)data[y*WIDTH+x]=rgb
        }
        for((index,name) in listOf("HAB-07","ENG-3A").withIndex()){
            val label=stencils[index];val b=label.atlasY
            for(y in b until b+STENCIL_HEIGHT)for(x in 0 until WIDTH){
                val yy=label.y-label.halfY+(y-b+.5f)/STENCIL_HEIGHT*2f*label.halfY
                val zz=label.z-label.halfZ+(x+.5f)/WIDTH*2f*label.halfZ
                val colour=if(yy<-.18f)0x242c32 else if(yy<-.145f)0x30353a else 0xeee4d3
                val panel=floor((zz+7.8f)/.64f).toInt()
                data[y*WIDTH+x]=paint(colour,(hash(x,y)-128)/28+(hash(panel,7)-128)/18)
            }
            // Flat paint lines and marker lights, not a separate plate.
            for(y in listOf(b+20,b+84))panelRect(108,y,917,y+3,rgba(0x858077))
            panelRect(117,b+37,143,b+69,rgba(0x313b40))
            panelRect(121,b+41,139,b+65,rgba(if(index==1)0xffbb62 else 0x7ce3e6,0))
            panelRect(881,b+37,907,b+69,rgba(0x313b40))
            panelRect(885,b+41,903,b+65,rgba(0xffcc82,0))
            val step=16
            val start=(WIDTH-(name.length*6-1)*step)/2
            for((i,ch) in name.withIndex()){
                val glyph=glyphs[ch]?:continue
                for(row in 0..6)for(col in 0..4)if(glyph[row*5+col]=='1'){
                    val x=start+(i*6+col)*step
                    val y=b+25+(6-row)*8
                    panelRect(x,y,x+step,y+8,rgba(0x252e34))
                }
            }
        }
        // The original white triangular emblem and M7 registration, now
        // printed on a graphite paint swatch on the underlying armor itself.
        val registration=stencils[2]
        val rb=registration.atlasY
        for(y in rb until rb+STENCIL_HEIGHT)for(x in 0 until WIDTH){
            val yy=registration.y-registration.halfY+(y-rb+.5f)/STENCIL_HEIGHT*2f*registration.halfY
            val base=if(yy<-.18f)0x242c32 else if(yy<-.145f)0x30353a else 0xeee4d3
            val painted=x in 27..996&&y-rb in 6..99
            data[y*WIDTH+x]=paint(if(painted)0x27313b else base,(hash(x,y)-128)/28)
        }
        fun poly(vararg coords:Float){
            val n=coords.size/2
            fun px(i:Int)=(coords[i*2]+.77f)/1.54f*WIDTH
            fun py(i:Int)=(coords[i*2+1]+.29f)/.58f*STENCIL_HEIGHT
            val x0=floor((0 until n).minOf{px(it)}).toInt().coerceIn(0,WIDTH-1)
            val x1=ceil((0 until n).maxOf{px(it)}).toInt().coerceIn(0,WIDTH-1)
            val y0=floor((0 until n).minOf{py(it)}).toInt().coerceIn(0,STENCIL_HEIGHT-1)
            val y1=ceil((0 until n).maxOf{py(it)}).toInt().coerceIn(0,STENCIL_HEIGHT-1)
            for(y in y0..y1)for(x in x0..x1){
                var inside=false;var j=n-1
                for(i in 0 until n){
                    val yi=py(i);val yj=py(j)
                    if((yi>y+.5f)!=(yj>y+.5f)&&x+.5f<(px(j)-px(i))*(y+.5f-yi)/(yj-yi)+px(i))inside=!inside
                    j=i
                }
                if(inside)data[(rb+y)*WIDTH+x]=rgba(0xf2f0e9)
            }
        }
        fun emblem(vararg a:Float){
            val mapped=a.mapIndexed{i,q->if(i%2==0)-.43f+q*.53f else q*.43f}.toFloatArray()
            poly(*mapped)
        }
        emblem(0f,.56f,-.16f,.23f,-.055f,.28f,.05f,.40f)
        emblem(-.20f,.16f,-.48f,-.38f,-.11f,-.18f,-.22f,-.13f,-.10f,.13f)
        emblem(.16f,.22f,.48f,-.38f,.09f,-.19f,.19f,-.10f,.09f,.13f)
        emblem(-.08f,.16f,.08f,.16f,.14f,-.10f,0f,-.04f,-.14f,-.10f)
        emblem(-.08f,-.18f,.08f,-.18f,0f,-.34f)
        fun stroke(a:Float,b:Float,c:Float,d:Float){
            val dx=c-a;val dy=d-b;val k=.031f/sqrt(dx*dx+dy*dy)
            poly(a-dy*k,b+dx*k,c-dy*k,d+dx*k,c+dy*k,d-dx*k,a+dy*k,b-dx*k)
        }
        stroke(-.06f,-.18f,-.06f,.18f);stroke(-.06f,.18f,.09f,-.015f)
        stroke(.09f,-.015f,.24f,.18f);stroke(.24f,.18f,.24f,-.18f)
        stroke(.36f,.18f,.65f,.18f);stroke(.65f,.18f,.44f,-.18f)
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
