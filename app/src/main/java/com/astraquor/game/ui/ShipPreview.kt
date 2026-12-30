package com.astraquor.game.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View
import com.astraquor.game.render.ShipDepthBuffer
import com.astraquor.game.render.VektarFleet
import com.astraquor.game.render.VektarMetal
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Opaque, depth-tested software viewport. Shares geometry with flight view. */
class ShipPreview(t:Theme,index:Int,faction:Int=0,custom:VektarFleet.Ship?=null,private val stationPreview:Boolean=false,private val staticImage:Boolean=false):View(t.c){
    private val arkon=faction==4
    private val civilian=custom!=null&&faction in 0..3&&!stationPreview
    private val ship=custom?:if(arkon)com.astraquor.game.render.ArkonM7.ship else com.astraquor.game.render.RaceFleet.ships(faction)[index.coerceIn(0,5)]
    private val paint=Paint(Paint.FILTER_BITMAP_FLAG)
    private val destination=Rect()
    private var buffer:ShipDepthBuffer?=null
    private var bitmap:Bitmap?=null
    private var dirty=true
    private var yaw=-1.03f
    private val siran=faction==1
    private val targon=faction==2
    private val elior=faction==3
    private var pitch=if(siran)1.01f else .72f
    private var lastX=0f
    private var lastY=0f
    private var moved=false
    var selectedHardpoint:Int=-1
    var occupiedHardpoints:Set<Int> = emptySet()
    var onHardpointSelected:((Int)->Unit)?=null
    private val markerPoints=mutableListOf<Pair<Float,Float>>()
    private val markerPaint=Paint(Paint.ANTI_ALIAS_FLAG)

    private data class Prepared(val face:VektarFleet.Face,val normal:Vector3,val textured:Boolean,
        val uvA:VektarMetal.UV,val uvB:VektarMetal.UV,val uvC:VektarMetal.UV)
    private data class Key(val x:Int,val y:Int,val z:Int,val surface:VektarFleet.Surface)
    private fun key(v:Vector3,s:VektarFleet.Surface)=Key((v.x*100000f).roundToInt(),(v.y*100000f).roundToInt(),(v.z*100000f).roundToInt(),s)
    private fun smoothSurface(s:VektarFleet.Surface)=civilian&&!siran&&(com.astraquor.game.render.CivilianArmor.smooth(s)||
        ((siran||elior)&&(s==VektarFleet.Surface.GLASS||s==VektarFleet.Surface.ELIOR_GLASS)))
    private val smoothNormals=HashMap<Key,Vector3>().apply{
        if(civilian)for(f in ship.faces)if(smoothSurface(f.surface)){
            val n=f.normal()
            for(v in listOf(f.a,f.b,f.c))getOrPut(key(v,f.surface)){Vector3()}.add(n)
        }
    }
    private val prepared=ship.faces.map{f->
        val n=f.normal()
        fun uv(v:Vector3)=if(com.astraquor.game.render.ArkonExpedition.decal(f.surface))com.astraquor.game.render.ArkonExpedition.uv(f.surface,v.x,v.y,v.z)else VektarMetal.uv(v,n)
        Prepared(f,n,VektarMetal.applies(f.surface),uv(f.a),uv(f.b),uv(f.c))
    }
    init{contentDescription=if(staticImage)"Изображение: "+ship.name else "3D-модель: "+ship.name+". Перетаскивайте для вращения.";isClickable=!staticImage}
    private fun rebuild(target:ShipDepthBuffer){
        val w=target.width.toFloat();val h=target.height.toFloat()
        target.clear(0xff071421.toInt(),true)
        val cy=cos(yaw);val sy=sin(yaw);val cp=cos(pitch);val sp=sin(pitch)
        fun rotate(v:Vector3):Vector3{
            val x=v.x*cy+v.z*sy;val z=-v.x*sy+v.z*cy
            return Vector3(x,v.y*cp-z*sp,v.y*sp+z*cp)
        }
        // Clamp the actual rotated extent, so spheres and tall towers never
        // leave the preview area. Preserve the previously approved Vektar scale.
        val scale=if(siran||targon||elior||arkon||stationPreview){
            var mx=.001f;var my=.001f
            for(f in prepared)for(v in listOf(f.face.a,f.face.b,f.face.c)){
                val q=rotate(v);mx=max(mx,abs(q.x));my=max(my,abs(q.y))
            }
            min(min(w*.45f,h*.91f)/ship.radius,min(w*.46f/mx,h*.46f/my))
        }else min(w*.44f,h*.72f)/ship.radius
        markerPoints.clear()
        ship.hardpoints.forEach{m->
            val q=rotate(Vector3(m.x,m.y+.25f,m.z))
            markerPoints.add((.5f+q.x*scale/w) to (.5f-q.y*scale/h))
        }
        val light=Vector3(-.35f,.58f,.74f).nor()
        val half=light.cpy().add(0f,0f,1f).nor()
        for(f in prepared){
            val surface=f.face.surface
            val normal=rotate(f.normal)
            // Two-sided solid armor prevents holes from inverted winding.
            if(normal.z<0f)normal.scl(-1f)
            val intensity=if(surface.emissive)1f else if(civilian&&!siran) .40f+.60f*normal.dot(light).coerceAtLeast(0f) else if(siran||targon||elior||arkon) .18f+.82f*normal.dot(light).coerceAtLeast(0f) else .35f+.65f*normal.dot(light).coerceAtLeast(0f)
            val highlight=if(surface.emissive)0f else normal.dot(half).coerceAtLeast(0f).pow(24f)*
                (when(surface){VektarFleet.Surface.ARKON_WHITE->90f;VektarFleet.Surface.ARKON_GRAPHITE->62f;VektarFleet.Surface.ARKON_ORANGE->45f;VektarFleet.Surface.ELIOR_TRIM->105f;VektarFleet.Surface.ELIOR_HULL,VektarFleet.Surface.ELIOR_PLATE,VektarFleet.Surface.ELIOR_GLASS->82f;VektarFleet.Surface.CS_HULL,VektarFleet.Surface.CS_PLATE,VektarFleet.Surface.CS_TRIM->78f;VektarFleet.Surface.CV_HULL,VektarFleet.Surface.CV_PLATE,VektarFleet.Surface.CT_HULL,VektarFleet.Surface.CT_PLATE->68f;VektarFleet.Surface.CE_HULL,VektarFleet.Surface.CE_PLATE,VektarFleet.Surface.CE_TRIM->91f;VektarFleet.Surface.EDGE->110f;VektarFleet.Surface.PLATE,VektarFleet.Surface.PLATE_ALT,VektarFleet.Surface.GLASS->65f;else->32f})
            val rim=if((siran||targon||elior||arkon)&&!surface.emissive) (1f-normal.z.coerceIn(0f,1f)).pow(3f)*24f else 0f
            fun channel(shift:Int)=((((surface.rgb ushr shift)and 255)*intensity+highlight+rim).toInt()).coerceIn(0,255)
            val color=(channel(16) shl 16) or (channel(8) shl 8) or channel(0)
            fun vertex(v:Vector3,uv:VektarMetal.UV):ShipDepthBuffer.Vertex{
                val q=rotate(v)
                val n0=if(smoothSurface(surface))smoothNormals[key(v,surface)]?.cpy()?.nor() else null
                val rgb=if(n0!=null&&n0.dot(f.normal)>.70f){
                    val nn=rotate(n0)
                    if(nn.z<0f)nn.scl(-1f)
                    val diffuse=.40f+.60f*nn.dot(light).coerceAtLeast(0f)
                    val glass=surface==VektarFleet.Surface.GLASS||surface==VektarFleet.Surface.ELIOR_GLASS
                    val spec=nn.dot(half).coerceAtLeast(0f).pow(if(glass)36f else 22f)*(if(glass)110f else 83f)
                    val rim=(1f-nn.z.coerceIn(0f,1f)).pow(3f)*20f
                    fun c(shift:Int)=((((surface.rgb ushr shift)and 255)*diffuse+spec+rim).toInt()).coerceIn(0,255)
                    (c(16) shl 16) or (c(8) shl 8) or c(0)
                }else -1
                return ShipDepthBuffer.Vertex(w/2+q.x*scale,h/2-q.y*scale,q.z,uv.u,uv.v,rgb)
            }
            val civil=com.astraquor.game.render.CivilianArmor.style(surface)
            val art=siran&&com.astraquor.game.render.SiranArmor.applies(surface)
            val tint=sqrt(listOf(16,8,0).sumOf{shift->
                val q=((surface.rgb ushr shift)and 255)/255.0;q*q
            }).toFloat()/.76f
            target.triangle(vertex(f.face.a,f.uvA),vertex(f.face.b,f.uvB),vertex(f.face.c,f.uvC),color,f.textured,art,
                (intensity+highlight/180f+rim/140f).coerceIn(.22f,1.45f),tint.coerceIn(.60f,1.38f),targon&&com.astraquor.game.render.TargonArmor.applies(surface),elior&&com.astraquor.game.render.EliorArmor.applies(surface),arkon&&com.astraquor.game.render.ArkonArmor.applies(surface),civil,expeditionSide=com.astraquor.game.render.ArkonExpedition.decal(surface))
        }
    }
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas)
        if(width<2||height<2)return
        val ratio=min(1f,min(768f/width,420f/height))
        val bw=(width*ratio).roundToInt().coerceAtLeast(2)
        val bh=(height*ratio).roundToInt().coerceAtLeast(2)
        if(buffer?.width!=bw||buffer?.height!=bh||bitmap==null){
            // Android's render thread may still be using the previous display list.
            // Let the runtime reclaim the old bitmap rather than recycling it here.
            buffer=ShipDepthBuffer(bw,bh)
            bitmap=Bitmap.createBitmap(bw,bh,Bitmap.Config.ARGB_8888).apply{setHasAlpha(false)}
            dirty=true
        }
        if(dirty){
            val target=buffer?:return
            rebuild(target)
            bitmap?.setPixels(target.pixels,0,bw,0,0,bw,bh)
            dirty=false
        }
        destination.set(0,0,width,height)
        bitmap?.let{canvas.drawBitmap(it,null,destination,paint)}
        if(onHardpointSelected!=null){
            val density=resources.displayMetrics.density
            val radius=10f*density
            markerPoints.forEachIndexed{i,p->
                val x=p.first*width;val y=p.second*height
                markerPaint.style=Paint.Style.FILL;markerPaint.color=0xee101b28.toInt()
                canvas.drawCircle(x,y,radius,markerPaint)
                markerPaint.style=Paint.Style.STROKE;markerPaint.strokeWidth=1.5f*density
                markerPaint.color=if(i==selectedHardpoint)0xffff9b43.toInt() else if(i in occupiedHardpoints)0xff54cba3.toInt() else 0xff91a6b8.toInt()
                canvas.drawCircle(x,y,radius,markerPaint)
                markerPaint.style=Paint.Style.FILL;markerPaint.color=0xffe4edf5.toInt()
                markerPaint.textSize=10f*density;markerPaint.textAlign=Paint.Align.CENTER
                canvas.drawText((i+1).toString(),x,y-(markerPaint.ascent()+markerPaint.descent())/2,markerPaint)
            }
        }
    }
    override fun onDetachedFromWindow(){
        bitmap=null;buffer=null;dirty=true
        super.onDetachedFromWindow()
    }
    override fun onTouchEvent(event:MotionEvent):Boolean{
        if(staticImage)return false
        when(event.actionMasked){
            MotionEvent.ACTION_DOWN->{lastX=event.x;lastY=event.y;moved=false;parent?.requestDisallowInterceptTouchEvent(true);return true}
            MotionEvent.ACTION_MOVE->{
                val turn=2f*PI.toFloat()
                yaw=(yaw+(event.x-lastX)*.012f)%turn
                pitch=(pitch+(event.y-lastY)*.012f)%turn
                lastX=event.x;lastY=event.y;moved=true;dirty=true;postInvalidateOnAnimation();return true
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{parent?.requestDisallowInterceptTouchEvent(false);if(!moved&&event.actionMasked==MotionEvent.ACTION_UP){
                val callback=onHardpointSelected
                val nearest=markerPoints.indices.minByOrNull{i->val p=markerPoints[i];hypot(p.first*width-event.x,p.second*height-event.y)}
                if(callback!=null&&nearest!=null&&hypot(markerPoints[nearest].first*width-event.x,markerPoints[nearest].second*height-event.y)<=20f*resources.displayMetrics.density)callback(nearest)
                else performClick()
            };return true}
        }
        return true
    }
    override fun performClick():Boolean{super.performClick();return true}
}
