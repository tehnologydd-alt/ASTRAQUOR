package com.astraquor.game.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import com.astraquor.game.model.PirateBase
import com.astraquor.game.model.SpaceObjectCatalog
import com.astraquor.game.render.AsteroidModel
import com.astraquor.game.render.ShipDepthBuffer
import com.astraquor.game.render.WreckVisuals
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.model.Node
import kotlin.math.*

/** Reads the existing flight meshes on the GL thread, then releases temporary
 * GL objects. The native catalogue uses the same depth-buffer viewer as fleet
 * previews and needs no additional live flight scene. */
internal class ObjectModelPreview(t:Theme,private val entry:SpaceObjectCatalog.Entry):View(t.c){
    private data class Part(val xyz:FloatArray,val stride:Int,val pos:Int,val nor:Int,val uv:Int,
        val indices:IntArray,val color:Int,val emissive:Boolean,val rock:Boolean)
    private data class Snapshot(val parts:List<Part>,val atlas:IntArray?,val cx:Float,val cy:Float,val cz:Float,val radius:Float)
    @Volatile private var generation=0
    private var snapshot:Snapshot?=null
    private var status="Загрузка 3D-модели…"
    private var yaw=-.75f;private var pitch=.35f;private var zoom=1f
    private var lastX=0f;private var lastY=0f
    private var dirty=true
    private var buffer:ShipDepthBuffer?=null
    private var bitmap:Bitmap?=null
    private val paint=Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val destination=Rect()
    private val scaleDetector=ScaleGestureDetector(context,object:ScaleGestureDetector.SimpleOnScaleGestureListener(){
        override fun onScale(detector:ScaleGestureDetector):Boolean{
            zoom=(zoom*detector.scaleFactor).coerceIn(.65f,2.5f);dirty=true;postInvalidateOnAnimation();return true
        }
    })
    init{contentDescription="3D-модель: "+entry.title+". Вращение касанием, масштаб двумя пальцами.";isClickable=true}
    override fun onAttachedToWindow(){
        super.onAttachedToWindow()
        val ticket=++generation
        val app=Gdx.app
        if(app==null){status="3D-движок ещё не запущен";invalidate();return}
        app.postRunnable{
            if(ticket!=generation)return@postRunnable
            val result=runCatching{capture(entry)}
            post{
                if(ticket==generation&&isAttachedToWindow){
                    snapshot=result.getOrNull();status=if(snapshot==null)"Не удалось загрузить 3D-модель" else ""
                    dirty=true;invalidate()
                }
            }
        }
        Gdx.graphics?.requestRendering()
    }
    override fun onDetachedFromWindow(){generation++;snapshot=null;buffer=null;bitmap=null;dirty=true;super.onDetachedFromWindow()}
    private fun capture(entry:SpaceObjectCatalog.Entry):Snapshot{
        var maps:AsteroidModel.Maps?=null
        var model:Model?=null
        var atlas:IntArray?=null
        try{
            val made=when(entry.kind){
                SpaceObjectCatalog.Kind.SHIP_WRECK,SpaceObjectCatalog.Kind.STATION_RUIN->WreckVisuals().create(entry.variant)
                else->{
                    val pirate=entry.kind==SpaceObjectCatalog.Kind.PIRATE_BASE
                    val mineral=if(pirate)0 else entry.variant
                    val seed=if(pirate)PirateBase.ROCK_SEED else entry.variant
                    val material=AsteroidModel.createMaps(mineral,pirate){pixmap->
                        atlas=IntArray(512*256){i->pixmap.getPixel(i%512*pixmap.width/512,i/512*pixmap.height/256) ushr 8}
                    }
                    maps=material
                    AsteroidModel.create(seed,mineral,pirate,material,true,pirateBase=pirate)
                }
            }
            model=made
            val parts=mutableListOf<Part>()
            val vertices=HashMap<Mesh,FloatArray>()
            val elements=HashMap<Mesh,ShortArray>()
            var minX=Float.POSITIVE_INFINITY;var minY=minX;var minZ=minX
            var maxX=Float.NEGATIVE_INFINITY;var maxY=maxX;var maxZ=maxX
            fun visit(node:Node){
                for(np in node.parts){
                    val mp=np.meshPart;val m=mp.mesh
                    val attrs=m.vertexAttributes;val stride=m.vertexSize/4
                    val p=attrs.findByUsage(VertexAttributes.Usage.Position).offset/4
                    val n=attrs.findByUsage(VertexAttributes.Usage.Normal)?.offset?.div(4)?:-1
                    val uv=attrs.findByUsage(VertexAttributes.Usage.TextureCoordinates)?.offset?.div(4)?:-1
                    val data=vertices.getOrPut(m){FloatArray(m.numVertices*stride).also{m.getVertices(it)}}
                    val index=elements.getOrPut(m){ShortArray(m.numIndices).also{if(it.isNotEmpty())m.getIndices(it)}}
                    val ids=IntArray(mp.size){i->if(index.isEmpty())mp.offset+i else index[mp.offset+i].toInt() and 65535}
                    val c=(np.material.get(ColorAttribute.Diffuse) as? ColorAttribute)?.color
                    val rgb=if(c==null)0xb0b0b0 else (c.r.times(255).roundToInt() shl 16) or (c.g.times(255).roundToInt() shl 8) or c.b.times(255).roundToInt()
                    val glow=np.material.has(ColorAttribute.Emissive)
                    val rock=np.material.id=="ore"&&uv>=0
                    for(i in ids){
                        val q=i*stride+p
                        minX=min(minX,data[q]);maxX=max(maxX,data[q])
                        minY=min(minY,data[q+1]);maxY=max(maxY,data[q+1])
                        minZ=min(minZ,data[q+2]);maxZ=max(maxZ,data[q+2])
                    }
                    parts.add(Part(data,stride,p,n,uv,ids,rgb,glow,rock))
                }
                for(child in node.children)visit(child)
            }
            for(node in made.nodes)visit(node)
            require(parts.isNotEmpty())
            val cx=(minX+maxX)/2;val cy=(minY+maxY)/2;val cz=(minZ+maxZ)/2
            val radius=sqrt((maxX-cx).pow(2)+(maxY-cy).pow(2)+(maxZ-cz).pow(2)).coerceAtLeast(.001f)
            return Snapshot(parts,atlas,cx,cy,cz,radius)
        }finally{model?.dispose();maps?.dispose()}
    }
    private fun drawMesh(s:Snapshot,b:ShipDepthBuffer){
        b.clear(0xff091624.toInt(),true)
        val scale=min(b.width,b.height)*.46f/s.radius*zoom
        val cy=cos(yaw);val sy=sin(yaw);val cp=cos(pitch);val sp=sin(pitch)
        for(part in s.parts){
            val transformed=arrayOfNulls<ShipDepthBuffer.Vertex>(part.xyz.size/part.stride)
            fun vert(i:Int):ShipDepthBuffer.Vertex{
                transformed[i]?.let{return it}
                val data=part.xyz;val k=i*part.stride
                val x=data[k+part.pos]-s.cx;val y=data[k+part.pos+1]-s.cy;val z=data[k+part.pos+2]-s.cz
                val rx=x*cy+z*sy;val rz=-x*sy+z*cy
                val ry=y*cp-rz*sp;val depth=y*sp+rz*cp
                var light=.85f
                if(part.nor>=0&&!part.emissive){
                    val nx=data[k+part.nor];val ny=data[k+part.nor+1];val nz=data[k+part.nor+2]
                    val ax=nx*cy+nz*sy;val az=-nx*sy+nz*cy
                    val ay=ny*cp-az*sp;val zz=ny*sp+az*cp
                    light=(.46f+.78f*(-.35f*ax+.57f*ay+.74f*zz).coerceAtLeast(0f)).coerceAtMost(1f)
                    if(part.rock)light=(light*1.25f).coerceAtMost(1f)
                }else if(part.emissive)light=1f
                fun c(shift:Int)=(((part.color ushr shift)and 255)*light).roundToInt().coerceIn(0,255)
                val rgb=if(part.rock){val l=(light*255).roundToInt();(l shl 16) or (l shl 8) or l}else (c(16) shl 16) or (c(8) shl 8) or c(0)
                val u=if(part.uv>=0)data[k+part.uv] else 0f;val v=if(part.uv>=0)data[k+part.uv+1] else 0f
                return ShipDepthBuffer.Vertex(b.width*.5f+rx*scale,b.height*.5f-ry*scale,depth,u,v,rgb).also{transformed[i]=it}
            }
            var j=0
            while(j+2<part.indices.size){
                val a=vert(part.indices[j]);val c=vert(part.indices[j+1]);val d=vert(part.indices[j+2])
                b.triangle(a,c,d,part.color,atlas=if(part.rock)s.atlas else null,atlasWidth=512,atlasHeight=256)
                j+=3
            }
        }
    }
    override fun onDraw(canvas:Canvas){
        val s=snapshot
        if(s==null){canvas.drawColor(0xff091624.toInt());paint.color=0xffb9c8d4.toInt();paint.textAlign=Paint.Align.CENTER;paint.textSize=13*resources.displayMetrics.density;canvas.drawText(status,width/2f,height/2f,paint);return}
        if(width<2||height<2)return
        val ratio=min(1f,min(768f/width,420f/height))
        val w=(width*ratio).roundToInt().coerceAtLeast(2);val h=(height*ratio).roundToInt().coerceAtLeast(2)
        if(buffer?.width!=w||buffer?.height!=h||bitmap==null){
            buffer=ShipDepthBuffer(w,h);bitmap=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);dirty=true
        }
        if(dirty){val b=buffer?:return;drawMesh(s,b);bitmap?.setPixels(b.pixels,0,w,0,0,w,h);dirty=false}
        destination.set(0,0,width,height);bitmap?.let{canvas.drawBitmap(it,null,destination,paint)}
    }
    override fun onTouchEvent(event:MotionEvent):Boolean{
        scaleDetector.onTouchEvent(event)
        when(event.actionMasked){
            MotionEvent.ACTION_DOWN->{parent?.requestDisallowInterceptTouchEvent(true);lastX=event.x;lastY=event.y}
            MotionEvent.ACTION_MOVE->{if(!scaleDetector.isInProgress&&event.pointerCount==1){yaw=(yaw+(event.x-lastX)*.012f)%(2*PI.toFloat());pitch=(pitch+(event.y-lastY)*.012f)%(2*PI.toFloat());dirty=true;postInvalidateOnAnimation()};lastX=event.x;lastY=event.y}
            MotionEvent.ACTION_POINTER_UP->{val i=if(event.actionIndex==0)1 else 0;if(i<event.pointerCount){lastX=event.getX(i);lastY=event.getY(i)}}
            MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{parent?.requestDisallowInterceptTouchEvent(false);if(event.actionMasked==MotionEvent.ACTION_UP)performClick()}
        }
        return true
    }
    override fun performClick():Boolean{super.performClick();return true}
}
