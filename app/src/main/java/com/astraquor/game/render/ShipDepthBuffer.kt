package com.astraquor.game.render

import kotlin.math.*

/** Orthographic opaque triangle rasterizer. Larger camera-space Z is nearer.
 * No painter sorting and no alpha compositing between solid faces. */
class ShipDepthBuffer(val width:Int,val height:Int){
    data class Vertex(val x:Float,val y:Float,val z:Float,val u:Float=0f,val v:Float=0f,val rgb:Int=-1)
    val pixels=IntArray(width*height)
    private val depth=FloatArray(width*height)
    companion object {
        private val texture=IntArray(VektarMetal.SIZE*VektarMetal.SIZE){i->
            VektarMetal.intensity(i%VektarMetal.SIZE,i/VektarMetal.SIZE)
        }
    }
    fun clear(background:Int,grid:Boolean=false){
        pixels.fill(background or (0xff shl 24));depth.fill(Float.NEGATIVE_INFINITY)
        if(grid){
            val line=0xff183346.toInt()
            for(i in 1..9){val x=width*i/10;for(y in 0 until height)pixels[y*width+x]=line}
            for(i in 1..5){val y=height*i/6;for(x in 0 until width)pixels[y*width+x]=line}
        }
    }
    fun triangle(a:Vertex,b:Vertex,c:Vertex,rgb:Int,textured:Boolean=false,siranArt:Boolean=false,artLight:Float=1f,artTint:Float=1f,targonArt:Boolean=false,eliorArt:Boolean=false,arkonArt:Boolean=false,civilianArt:Int=0,atlas:IntArray?=null,atlasWidth:Int=0,atlasHeight:Int=0,expeditionSide:Boolean=false){
        val abx=b.x-a.x;val aby=b.y-a.y
        val acx=c.x-a.x;val acy=c.y-a.y
        val area=abx*acy-aby*acx
        if(abs(area)<.00001f)return
        val inv=1f/area
        val x0=floor(min(a.x,min(b.x,c.x))).toInt().coerceAtLeast(0)
        val x1=ceil(max(a.x,max(b.x,c.x))).toInt().coerceAtMost(width-1)
        val y0=floor(min(a.y,min(b.y,c.y))).toInt().coerceAtLeast(0)
        val y1=ceil(max(a.y,max(b.y,c.y))).toInt().coerceAtMost(height-1)
        if(x0>x1||y0>y1)return
        val r=(rgb ushr 16)and 255;val g=(rgb ushr 8)and 255;val bl=rgb and 255
        val opaque=rgb or (0xff shl 24)
        val smooth=a.rgb>=0&&b.rgb>=0&&c.rgb>=0
        for(y in y0..y1){
            val dy=y+.5f-a.y
            for(x in x0..x1){
                val dx=x+.5f-a.x
                val wb=(dx*acy-dy*acx)*inv
                val wc=(abx*dy-aby*dx)*inv
                val wa=1f-wb-wc
                if(wa<-.00001f||wb<-.00001f||wc<-.00001f)continue
                val z=wa*a.z+wb*b.z+wc*c.z
                val i=y*width+x
                if(z<=depth[i])continue
                depth[i]=z
                if(atlas!=null&&atlasWidth>0&&atlasHeight>0){
                    val u=wa*a.u+wb*b.u+wc*c.u;val v=wa*a.v+wb*b.v+wc*c.v
                    val tx=(u.coerceIn(0f,1f)*(atlasWidth-1)).roundToInt();val ty=(v.coerceIn(0f,1f)*(atlasHeight-1)).roundToInt()
                    val tile=atlas[ty*atlasWidth+tx]
                    val light=if(smooth)(wa*(a.rgb and 255)+wb*(b.rgb and 255)+wc*(c.rgb and 255))/255f else artLight
                    fun lit(s:Int)=(((tile ushr s)and 255)*light).roundToInt().coerceIn(0,255)
                    pixels[i]=(0xff shl 24) or (lit(16) shl 16) or (lit(8) shl 8) or lit(0)
                }else if(civilianArt==2){
                    val tile=CivilianArmor.sample(wa*a.u+wb*b.u+wc*c.u,wa*a.v+wb*b.v+wc*c.v,2)
                    val factor=.42f+.67f*(tile and 255)/255f
                    fun lit(n:Int)=(n*factor).toInt().coerceIn(0,255)
                    pixels[i]=(0xff shl 24) or (lit(r) shl 16) or (lit(g) shl 8) or lit(bl)
                }else if(civilianArt!=0||smooth){
                    val factor=if(civilianArt==0)1f else {
                        val tile=CivilianArmor.sample(wa*a.u+wb*b.u+wc*c.u,wa*a.v+wb*b.v+wc*c.v,civilianArt)
                        .42f+.67f*(tile and 255)/255f
                    }
                    fun ch(shift:Int,flat:Int):Int{
                        val value=if(smooth)wa*((a.rgb ushr shift)and 255)+wb*((b.rgb ushr shift)and 255)+wc*((c.rgb ushr shift)and 255) else flat.toFloat()
                        return (value*factor).roundToInt().coerceIn(0,255)
                    }
                    pixels[i]=(0xff shl 24) or (ch(16,r) shl 16) or (ch(8,g) shl 8) or ch(0,bl)
                }else if(expeditionSide){
                    val tile=ArkonExpedition.sample(wa*a.u+wb*b.u+wc*c.u,wa*a.v+wb*b.v+wc*c.v)
                    val mask=tile ushr 24
                    val illumination=if(mask<70)1.10f else artLight.coerceIn(.35f,1.35f)
                    fun lit(shift:Int)=(((tile ushr shift)and 255)*illumination).toInt().coerceIn(0,255)
                    pixels[i]=(0xff shl 24) or (lit(16) shl 16) or (lit(8) shl 8) or lit(0)
                }else if(arkonArt){
                    val tile=ArkonArmor.sample(wa*a.u+wb*b.u+wc*c.u,wa*a.v+wb*b.v+wc*c.v)
                    val relief=(tile ushr 24)/255f
                    val cavity=.68f+.32f*((relief-.16f)/.62f).coerceIn(0f,1f)
                    val value=((tile ushr 16)and 255)/255f
                    val chip=((value-.91f)/.065f).coerceIn(0f,1f)*(1f-((relief-.64f)/.11f).coerceIn(0f,1f))
                    val wear=chip*(if(r-bl>30).90f else .35f)
                    fun lit(n:Int,metal:Int,shift:Int):Int{
                        val tint=((tile ushr shift)and 255)/255f
                        return ((n*(1f-wear)+metal*artLight*wear)*(.32f+.88f*tint)*cavity).toInt().coerceIn(0,255)
                    }
                    pixels[i]=(0xff shl 24) or (lit(r,194,16) shl 16) or (lit(g,204,8) shl 8) or lit(bl,219,0)
                }else if(eliorArt){
                    val u=wa*a.u+wb*b.u+wc*c.u;val v=wa*a.v+wb*b.v+wc*c.v
                    val tile=EliorArmor.sample(u,v)
                    val value=(tile and 255)/255f
                    val relief=(tile ushr 24)/255f
                    val factor=(.47f+.78f*value)*(.55f+.45f*((relief-.20f)/.57f).coerceIn(0f,1f))
                    fun lit(n:Int)=(n*factor).toInt().coerceIn(0,255)
                    pixels[i]=(0xff shl 24) or (lit(r) shl 16) or (lit(g) shl 8) or lit(bl)
                }else if(targonArt){
                    val tile=TargonArmor.sample(wa*a.u+wb*b.u+wc*c.u,wa*a.v+wb*b.v+wc*c.v)
                    val value=(tile and 255)/255f
                    val relief=(tile ushr 24)/255f
                    val cavity=.48f+.52f*((relief-.16f)/.54f).coerceIn(0f,1f)
                    val factor=(.42f+value*.98f)*cavity
                    val wear=((value-.90f)/.065f).coerceIn(0f,1f)*(1f-((relief-.66f)/.10f).coerceIn(0f,1f))*.82f
                    fun lit(n:Int,metal:Int)=((n*(1f-wear)+metal*artLight*wear)*factor).toInt().coerceIn(0,255)
                    pixels[i]=(0xff shl 24) or (lit(r,164) shl 16) or (lit(g,171) shl 8) or lit(bl,181)
                }else if(siranArt){
                    val tile=SiranArmor.sample(wa*a.u+wb*b.u+wc*c.u,wa*a.v+wb*b.v+wc*c.v)
                    val factor=artLight*artTint
                    val rr=(tile ushr 16)and 255;val gg=(tile ushr 8)and 255;val bb=tile and 255
                    val lamp=if(rr>150&&rr-bb>45) .18f else 0f
                    fun lit(n:Int)=(n*(factor+lamp)).toInt().coerceIn(0,255)
                    pixels[i]=(0xff shl 24) or (lit(rr) shl 16) or (lit(gg) shl 8) or lit(bb)
                }else if(textured){
                    val u=floor((wa*a.u+wb*b.u+wc*c.u)*VektarMetal.SIZE).toInt() and (VektarMetal.SIZE-1)
                    val v=floor((wa*a.v+wb*b.v+wc*c.v)*VektarMetal.SIZE).toInt() and (VektarMetal.SIZE-1)
                    val n=texture[v*VektarMetal.SIZE+u]
                    pixels[i]=(0xff shl 24) or ((r*n/255) shl 16) or ((g*n/255) shl 8) or (bl*n/255)
                }else pixels[i]=opaque
            }
        }
    }
}
