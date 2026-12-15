package com.astraquor.game.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Shader
import android.graphics.Matrix
import android.graphics.LightingColorFilter
import com.astraquor.game.render.VektarMetal
import android.view.MotionEvent
import android.view.View
import com.astraquor.game.render.VektarFleet
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Drag-to-orbit mesh inspection; uses exactly the same triangles as the GL model.
 * Software painter for this small static UI viewport, no additional GL context. */
class ShipPreview(t:Theme,index:Int):View(t.c){
    private val ship=VektarFleet.ships[index.coerceIn(0,5)]
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val path=Path()
    private val grain=BitmapShader(metalBitmap,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT)
    private val grainMatrix=Matrix()
    private val src=FloatArray(6)
    private val dst=FloatArray(6)
    companion object {
        private val metalBitmap:Bitmap by lazy {
            val size=VektarMetal.SIZE
            val pixels=IntArray(size*size){i->val n=VektarMetal.intensity(i%size,i/size);Color.rgb(n,n,n)}
            Bitmap.createBitmap(pixels,size,size,Bitmap.Config.ARGB_8888)
        }
    }
    private var yaw=-1.03f
    private var pitch=.72f
    private var lastX=0f
    private var lastY=0f
    private var moved=false
    private data class Projected(val a:Vector3,val b:Vector3,val c:Vector3,val color:Int,val depth:Float,val source:VektarFleet.Face)
    init{contentDescription="3D-модель: "+ship.name+". Перетаскивайте для вращения.";isClickable=true}
    private fun rotate(v:Vector3):Vector3{
        val cy=cos(yaw);val sy=sin(yaw);val cp=cos(pitch);val sp=sin(pitch)
        val x=v.x*cy+v.z*sy;val z=-v.x*sy+v.z*cy
        return Vector3(x,v.y*cp-z*sp,v.y*sp+z*cp)
    }
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas)
        val w=width.toFloat();val h=height.toFloat()
        if(w<2||h<2)return
        canvas.drawColor(0xff071421.toInt())
        paint.color=0xff183346.toInt();paint.strokeWidth=1f
        for(i in 1..9)canvas.drawLine(w*i/10,0f,w*i/10,h,paint)
        for(i in 1..5)canvas.drawLine(0f,h*i/6,w,h*i/6,paint)
        val scale=min(w*.44f,h*.72f)/ship.radius
        val light=Vector3(-.35f,.58f,.74f).nor()
        val half=light.cpy().add(0f,0f,1f).nor()
        val faces=ship.faces.mapNotNull{f->
            val a=rotate(f.a);val b=rotate(f.b);val c=rotate(f.c)
            val normal=b.cpy().sub(a).crs(c.cpy().sub(a)).nor()
            if(normal.z<=0f)null else{
                val intensity=if(f.surface.emissive)1f else (.35f+.65f*normal.dot(light).coerceAtLeast(0f))
                val highlight=if(f.surface.emissive)0f else normal.dot(half).coerceAtLeast(0f).pow(24f)*if(f.surface==VektarFleet.Surface.PLATE||f.surface==VektarFleet.Surface.PLATE_ALT||f.surface==VektarFleet.Surface.GLASS)65f else 32f
                val rgb=f.surface.rgb
                fun channel(shift:Int)=((((rgb shr shift) and 255)*intensity+highlight).toInt()).coerceIn(0,255)
                val color=Color.rgb(channel(16),channel(8),channel(0))
                Projected(a,b,c,color,(a.z+b.z+c.z)/3,f)
            }
        }.sortedBy{it.depth}
        paint.style=Paint.Style.FILL
        for(f in faces){
            path.reset()
            path.moveTo(w/2+f.a.x*scale,h/2-f.a.y*scale)
            path.lineTo(w/2+f.b.x*scale,h/2-f.b.y*scale)
            path.lineTo(w/2+f.c.x*scale,h/2-f.c.y*scale);path.close()
            paint.color=f.color
            paint.shader=null;paint.colorFilter=null
            if(VektarMetal.applies(f.source.surface)){
                val n=f.source.normal()
                val size=VektarMetal.SIZE.toFloat()
                val a=VektarMetal.uv(f.source.a,n);val b=VektarMetal.uv(f.source.b,n);val c=VektarMetal.uv(f.source.c,n)
                src[0]=a.u*size;src[1]=a.v*size;src[2]=b.u*size;src[3]=b.v*size;src[4]=c.u*size;src[5]=c.v*size
                dst[0]=w/2+f.a.x*scale;dst[1]=h/2-f.a.y*scale
                dst[2]=w/2+f.b.x*scale;dst[3]=h/2-f.b.y*scale
                dst[4]=w/2+f.c.x*scale;dst[5]=h/2-f.c.y*scale
                val area=abs((dst[2]-dst[0])*(dst[5]-dst[1])-(dst[4]-dst[0])*(dst[3]-dst[1]))
                if(area>12f&&grainMatrix.setPolyToPoly(src,0,dst,0,3)){
                    grain.setLocalMatrix(grainMatrix)
                    paint.shader=grain
                    paint.isFilterBitmap=true
                    paint.colorFilter=LightingColorFilter(f.color,0)
                }
            }
            canvas.drawPath(path,paint)
            paint.shader=null;paint.colorFilter=null
        }
    }
    override fun onTouchEvent(event:MotionEvent):Boolean{
        when(event.actionMasked){
            MotionEvent.ACTION_DOWN->{lastX=event.x;lastY=event.y;moved=false;parent.requestDisallowInterceptTouchEvent(true);return true}
            MotionEvent.ACTION_MOVE->{val dx=event.x-lastX;val dy=event.y-lastY;yaw+=dx*.012f;pitch=(pitch+dy*.012f).coerceIn(-1.5f,1.5f);lastX=event.x;lastY=event.y;moved=true;invalidate();return true}
            MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{parent.requestDisallowInterceptTouchEvent(false);if(!moved&&event.actionMasked==MotionEvent.ACTION_UP)performClick();return true}
        }
        return true
    }
    override fun performClick():Boolean{super.performClick();return true}
}
