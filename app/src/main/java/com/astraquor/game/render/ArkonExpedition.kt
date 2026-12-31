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
    // Bounds are the inset corners of the selected upper shoulder armor tiles.
    // Interpolating the upper/lower edges follows their actual taper.
    data class Stencil(val surface:VektarFleet.Surface,val z0:Float,val z1:Float,
        val bottom0:Float,val bottom1:Float,val top0:Float,val top1:Float,val atlasY:Int){
        fun bottom(t:Float)=bottom0+(bottom1-bottom0)*t
        fun top(t:Float)=top0+(top1-top0)*t
    }
    internal const val STENCIL_HEIGHT=106
    internal const val STENCIL_X=64
    internal const val STENCIL_WIDTH=384
    val stencils=listOf(
        Stencil(VektarFleet.Surface.ARKON_EXP_HAB,3.535951f,4.474351f,.129648f,.049878f,.424106f,.288595f,512),
        Stencil(VektarFleet.Surface.ARKON_EXP_ENG,-4.521923f,-3.482323f,.167385f,.243193f,.468386f,.638954f,618))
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
        val t=((z-label.z0)/(label.z1-label.z0)).coerceIn(0f,1f)
        val v=((y-label.bottom(t))/(label.top(t)-label.bottom(t))).coerceIn(0f,1f)
        // Keep the texture footprint close to the plate aspect ratio. The old
        // full-width strip caused excessive vertical mip blur on mobile.
        val u=if(x>0f)1f-t else t
        return VektarMetal.UV((STENCIL_X+2f+(STENCIL_WIDTH-4f)*u)/WIDTH,
            (label.atlasY+2f+(STENCIL_HEIGHT-4f)*v)/HEIGHT)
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
    // Custom industrial lettering: continuous strokes, chamfered bowls and
    // consistent cap height. Coordinates are in a 32 x 44 design cell.
    private val glyphs=mapOf(
        '0' to listOf(floatArrayOf(10f,4f,22f,4f,30f,12f,30f,32f,22f,40f,10f,40f,2f,32f,2f,12f,10f,4f)),
        '3' to listOf(floatArrayOf(2f,40f,22f,40f,30f,34f,30f,27f,22f,22f,12f,22f),floatArrayOf(22f,22f,30f,17f,30f,10f,22f,4f,2f,4f)),
        '7' to listOf(floatArrayOf(2f,40f,30f,40f,13f,4f)),
        'H' to listOf(floatArrayOf(2f,4f,2f,40f),floatArrayOf(30f,4f,30f,40f),floatArrayOf(2f,22f,30f,22f)),
        'A' to listOf(floatArrayOf(2f,4f,13f,40f,19f,40f,30f,4f),floatArrayOf(7f,17f,25f,17f)),
        'B' to listOf(floatArrayOf(2f,4f,2f,40f,20f,40f,29f,34f,29f,28f,22f,22f,2f,22f),floatArrayOf(22f,22f,30f,16f,30f,10f,22f,4f,2f,4f)),
        'E' to listOf(floatArrayOf(30f,40f,2f,40f,2f,4f,30f,4f),floatArrayOf(2f,22f,25f,22f)),
        'N' to listOf(floatArrayOf(2f,4f,2f,40f,30f,4f,30f,40f)),
        'G' to listOf(floatArrayOf(30f,40f,10f,40f,2f,32f,2f,12f,10f,4f,24f,4f,30f,10f,30f,21f,19f,21f)),
        '-' to listOf(floatArrayOf(8f,22f,24f,22f)))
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
        // Technical registration painted on the existing ivory tiles.
        // Deliberately generous whitespace, balanced cap proportions and a
        // small copper identifier; no simulated plaque or raised hardware.
        fun panelRect(x0:Int,y0:Int,x1:Int,y1:Int,rgb:Int){
            for(y in y0 until y1)for(x in x0 until x1)data[y*WIDTH+x]=rgb
        }
        fun blend(x:Int,y:Int,rgb:Int,coverage:Float){
            if(coverage<=0f)return
            val i=y*WIDTH+x
            val old=data[i]
            fun c(shift:Int):Int{
                val from=(old ushr shift) and 255
                val to=(rgb ushr shift) and 255
                return (from+(to-from)*coverage).roundToInt().coerceIn(0,255)
            }
            data[i]=rgba((c(16) shl 16) or (c(8) shl 8) or c(0))
        }
        fun line(x0:Float,y0:Float,x1:Float,y1:Float,width:Float,rgb:Int){
            val dx=x1-x0;val dy=y1-y0
            val len2=dx*dx+dy*dy
            val r=width*.5f
            for(y in floor(min(y0,y1)-r-1f).toInt()..ceil(max(y0,y1)+r+1f).toInt())
                for(x in floor(min(x0,x1)-r-1f).toInt()..ceil(max(x0,x1)+r+1f).toInt()){
                    val t=if(len2>0f)(((x+.5f-x0)*dx+(y+.5f-y0)*dy)/len2).coerceIn(0f,1f) else 0f
                    val px=x+.5f-x0-t*dx;val py=y+.5f-y0-t*dy
                    blend(x,y,rgb,(r+.5f-sqrt(px*px+py*py)).coerceIn(0f,1f))
                }
        }
        for((index,name) in listOf("HAB-07","ENG-3A").withIndex()){
            val b=stencils[index].atlasY
            for(y in b until b+STENCIL_HEIGHT)for(x in 0 until WIDTH)
                data[y*WIDTH+x]=paint(0xeee4d3,(hash(x,y)-128)/28)
            val ink=0x252e34
            val copper=0xc16b2b
            val x=STENCIL_X.toFloat()
            // Paired diagonal copper bars and short graphite baseline.
            line(x+49,b+39f,x+60,b+68f,7f,copper)
            line(x+62,b+39f,x+73,b+68f,7f,copper)
            line(x+84,b+23f,x+320,b+23f,2.6f,0x777d7c)
            for((i,ch) in name.withIndex()){
                val gx=x+84+i*41f
                val gy=b+31f
                for(path in glyphs.getValue(ch))for(k in 0 until path.size/2-1){
                    line(gx+path[k*2],gy+path[k*2+1],
                        gx+path[k*2+2],gy+path[k*2+3],7.8f,ink)
                }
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
