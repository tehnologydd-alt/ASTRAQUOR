package com.astraquor.game.render

import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.g3d.*
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** M7 captain's bridge. Local +Z faces the bow. Real open viewports,
 * structural beams, consoles and emissive instruments in the same scene. */
class ArkonBridge {
    data class Telemetry(val speed:Int=0,val heading:Int=0,val hull:Int=24800,
        val armor:Int=8400,val shield:Int=6200,val energy:Int=1250,val enemy:Int=16500,val battle:Boolean=false,val pitch:Int=0,val roll:Int=0,val maxShield:Int=6200,val maxArmor:Int=8400,val maxEnergy:Int=1250)
    companion object {
        const val EYE_Y=3.20f
        const val EYE_Z=-4.20f
        const val WINDOW_Z=4.65f
        const val FOV=55f
        const val HULL_EYE_Y=1.90f
        const val HULL_EYE_Z=-.98f
        const val LOOK_DOWN=.1584f
        fun throughWindow(ray:Vector3):Boolean{
            if(ray.z<=0f)return false
            val t=(WINDOW_Z-EYE_Z)/ray.z
            val y=EYE_Y+ray.y*t
            val x=ray.x*t
            return y in .72f..4.76f && abs(x)<=8.20f
        }
        fun normalized(value:Int,max:Int)=if(max>0)(value.toFloat()/max).coerceIn(0f,1f) else 0f
        fun course(heading:Int)=((heading%360)+360)%360
    }
    private val builder=ModelBuilder()
    private val usage=(VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal or VertexAttributes.Usage.TextureCoordinates).toLong()
    private fun alloyTexture():Texture{
        val pm=Pixmap(256,256,Pixmap.Format.RGBA8888)
        val rng=kotlin.random.Random(72)
        val streak=IntArray(256){rng.nextInt(-12,13)}
        for(y in 0 until 256)for(x in 0 until 256){
            val c=(221+streak[y]/3+rng.nextInt(-3,4)).coerceIn(0,255)
            pm.drawPixel(x,y,(c shl 24) or (c shl 16) or (c shl 8) or 255)
        }
        return Texture(pm,true).apply{
            setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear)
            setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.Repeat)
            pm.dispose()
        }
    }
    private val alloy=alloyTexture()
    private fun color(rgb:Int)=Color(((rgb shr 16)and 255)/255f,((rgb shr 8)and 255)/255f,(rgb and 255)/255f,1f)
    private fun material(name:String,rgb:Int,emissive:Boolean=false)=Material(name,ColorAttribute.createDiffuse(color(rgb))).apply{
        if(emissive)set(ColorAttribute.createEmissive(color(rgb)))
        else if(name in listOf("graphite","alloy","trim","deck")){
            set(TextureAttribute.createDiffuse(alloy))
            set(ColorAttribute.createSpecular(.24f,.29f,.34f,1f))
            set(com.badlogic.gdx.graphics.g3d.attributes.FloatAttribute.createShininess(32f))
        }
        set(IntAttribute.createCullFace(GL20.GL_NONE))
    }
    private fun v(x:Float,y:Float,z:Float)=Vector3(x,y,z)
    private fun quad(part:MeshPartBuilder,a:Vector3,b:Vector3,c:Vector3,d:Vector3){
        val n=b.cpy().sub(a).crs(c.cpy().sub(a)).nor()
        val u=a.dst(b)*1.3f;val t=a.dst(d)*1.3f
        fun vert(q:Vector3,x:Float,y:Float)=MeshPartBuilder.VertexInfo().setPos(q.x,q.y,q.z).setNor(n.x,n.y,n.z).setUV(x,y)
        part.triangle(vert(a,0f,0f),vert(b,u,0f),vert(c,u,t));part.triangle(vert(a,0f,0f),vert(c,u,t),vert(d,0f,t))
    }
    private fun beam(part:MeshPartBuilder,a:Vector3,b:Vector3,width:Float,depth:Float){
        val d=b.cpy().sub(a).nor()
        val reference=if(abs(d.y)>.92f)v(0f,0f,1f) else v(0f,1f,0f)
        val u=d.cpy().crs(reference).nor().scl(width/2)
        val w=d.cpy().crs(u).nor().scl(depth/2)
        val section=listOf(.72f to 1f,-.72f to 1f,-1f to .72f,-1f to -.72f,
            -.72f to -1f,.72f to -1f,1f to -.72f,1f to .72f)
        fun ring(p:Vector3)=section.map{(x,y)->p.cpy().mulAdd(u,x).mulAdd(w,y)}
        val r=ring(a);val s=ring(b)
        for(i in r.indices){val j=(i+1)%r.size;quad(part,r[i],r[j],s[j],s[i])}
        fun end(points:List<Vector3>,n:Vector3){
            fun vert(q:Vector3)=MeshPartBuilder.VertexInfo().setPos(q.x,q.y,q.z).setNor(n.x,n.y,n.z).setUV(q.x,q.y)
            for(i in 1 until points.lastIndex)part.triangle(vert(points[0]),vert(points[i]),vert(points[i+1]))
        }
        end(r.reversed(),d.cpy().scl(-1f));end(s,d)
    }
    // ModelBuilder may reuse a MeshBuilder for all equal vertex layouts.
    // Collect by material and emit each part consecutively, never interleave.
    private class PartQueue(val name:String,val material:Material){
        val commands=mutableListOf<(MeshPartBuilder)->Unit>()
        fun box(x:Float,y:Float,z:Float,w:Float,h:Float,l:Float){
            commands.add{it.box(x,y,z,w,h,l)}
        }
    }
    private fun beam(part:PartQueue,a:Vector3,b:Vector3,width:Float,depth:Float){
        part.commands.add{beam(it,a,b,width,depth)}
    }
    private val pixels=Pixmap(2048,512,Pixmap.Format.RGBA8888)
    private val instrumentBitmap=android.graphics.Bitmap.createBitmap(2048,512,android.graphics.Bitmap.Config.ARGB_8888)
    private val instrumentCanvas=android.graphics.Canvas(instrumentBitmap).apply{scale(2f,2f)}
    private val instrumentPaint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
    private val instrumentArgb=IntArray(2048*512)
    private val instrumentRgba=IntArray(2048*512)
    private val textFace=android.graphics.Typeface.create("sans-serif",android.graphics.Typeface.NORMAL)
    private val numberFace=android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL)
    private val display=Texture(pixels).apply{setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear)}
    private var last:Telemetry?=null
    private val structure:Model
    val instance:ModelInstance
    // Chamfered octagonal profile, from bottom left clockwise in the
    // panel's local horizontal/vertical plane. All panel bodies are solid.
    private fun outline(w:Float,h:Float,c:Float):List<Pair<Float,Float>>{
        val x=w/2;val y=h/2;val k=min(c,min(x,y)*.8f)
        val corners=listOf(-x+k to -y,x-k to -y,x to -y+k,x to y-k,
            x-k to y,-x+k to y,-x to y-k,-x to -y+k)
        // Rounded transition around each of the eight chamfer vertices.
        // Same topology at each depth; no cracks between trim layers.
        return corners.flatMapIndexed{i,b->
            val a=corners[(i+7)%8];val d=corners[(i+1)%8]
            val r=.24f
            val start=(b.first+(a.first-b.first)*r) to (b.second+(a.second-b.second)*r)
            val end=(b.first+(d.first-b.first)*r) to (b.second+(d.second-b.second)*r)
            (0..3).map{j->
                val t=j/3f;val s=1f-t
                (s*s*start.first+2*s*t*b.first+t*t*end.first) to
                    (s*s*start.second+2*s*t*b.second+t*t*end.second)
            }
        }
    }
    private fun ring(q:PartQueue,a:List<Vector3>,b:List<Vector3>){
        require(a.size==b.size)
        q.commands.add{part->for(i in a.indices){val j=(i+1)%a.size;quad(part,a[i],a[j],b[j],b[i])}}
    }
    private fun cap(q:PartQueue,a:List<Vector3>){
        q.commands.add{part->
            for(i in 1 until a.lastIndex){
                val n=a[i].cpy().sub(a[0]).crs(a[i+1].cpy().sub(a[0])).nor()
                fun vert(v:Vector3)=MeshPartBuilder.VertexInfo().setPos(v.x,v.y,v.z).setNor(n.x,n.y,n.z).setUV(v.x*.8f,v.y*.8f+v.z*.4f)
                part.triangle(vert(a[0]),vert(a[i]),vert(a[i+1]))
            }
        }
    }
    private fun face(q:PartQueue,a:Vector3,b:Vector3,c:Vector3,d:Vector3){
        q.commands.add{quad(it,a,b,c,d)}
    }
    private data class Panel(val x:Float,val y:Float,val z:Float,val yaw:Float,val tilt:Float){
        fun at(u:Float,v:Float,depth:Float=0f):Vector3{
            val a=yaw*PI.toFloat()/180f
            val t=tilt*PI.toFloat()/180f
            val zz=v*sin(t)+depth*cos(t)
            return Vector3(x+u*cos(a)+zz*sin(a),y+v*cos(t)-depth*sin(t),z-u*sin(a)+zz*cos(a))
        }
    }
    private fun border(q:PartQueue,p:Panel,w:Float,h:Float,c:Float,depth:Float,iw:Float,ih:Float,ic:Float,id:Float){
        ring(q,outline(w,h,c).map{p.at(it.first,it.second,depth)},outline(iw,ih,ic).map{p.at(it.first,it.second,id)})
    }
    private fun solid(q:PartQueue,p:Panel,w:Float,h:Float,c:Float,depth:Float){
        val a=outline(w,h,c).map{p.at(it.first,it.second,0f)}
        val b=outline(w*.86f,h*.91f,c).map{p.at(it.first,it.second,depth)}
        ring(q,a,b);cap(q,b);cap(q,a.reversed())
    }
    private val sideTextures=mutableListOf<Texture>()
    private fun sideTexture(right:Boolean):Texture{
        val pm=Pixmap(512,256,Pixmap.Format.RGBA8888)
        pm.setColor(0x051824ff);pm.fill()
        pm.setColor(0x2786acff);pm.drawRectangle(8,8,496,240)
        for(x in 20..490 step 24)pm.drawLine(x,22,x,233)
        for(y in 25..230 step 24)pm.drawLine(20,y,492,y)
        pm.setColor(0x052332ff);pm.fillRectangle(24,28,220,196);pm.fillRectangle(260,28,224,196)
        pm.setColor(0x39d8ffff)
        if(right){
            for(i in 0..3)pm.drawCircle(76,128,16+i*13)
            pm.drawLine(76,65,76,191);pm.drawLine(13+14,128,125,128)
            val pts=listOf(145 to 128,175 to 102,213 to 88,236 to 104,245 to 128,236 to 152,213 to 168,175 to 154,145 to 128)
            pts.zipWithNext().forEach{(a,b)->pm.drawLine(a.first,a.second,b.first,b.second)}
            pm.drawLine(145,128,245,128)
        }else{
            for(i in 0..5)pm.drawCircle(125,124,14+i*13)
            pm.drawLine(30,124,225,124);pm.drawLine(125,35,125,215)
            pm.drawLine(125,124,175,72);pm.fillCircle(175,72,4)
        }
        for(j in 0..8){
            val h=35+(j*37+if(right)13 else 0)%120
            pm.setColor(if(j%3==0)0xffb454ff.toInt() else 0x3bcdf6ff)
            pm.fillRectangle(275+j*22,210-h,12,h)
        }
        pm.setColor(0x55c9eaff);pm.drawRectangle(260,28,224,196)
        return Texture(pm).apply{setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);pm.dispose()}
    }
    private fun screenQuad(part:MeshPartBuilder,p:Panel,w:Float,h:Float,depth:Float){
        val n=p.at(0f,0f,-1f).sub(p.at(0f,0f)).nor()
        fun vert(x:Float,y:Float,u:Float,t:Float):MeshPartBuilder.VertexInfo{
            val q=p.at(x,y,depth)
            return MeshPartBuilder.VertexInfo().setPos(q.x,q.y,q.z).setNor(n.x,n.y,n.z).setUV(u,t)
        }
        val a=vert(-w/2,-h/2,1f,1f);val b=vert(-w/2,h/2,1f,0f)
        val c=vert(w/2,h/2,0f,0f);val d=vert(w/2,-h/2,0f,1f)
        part.triangle(a,b,c);part.triangle(a,c,d)
    }
    init{
        builder.begin()
        val dark=PartQueue("interior_graphite",material("graphite",0x18232e))
        val steel=PartQueue("structural_alloy",material("alloy",0x495b6c))
        val trim=PartQueue("panel_trim",material("trim",0x91a0ac))
        val deck=PartQueue("deck",material("deck",0x2b3844))
        val amber=PartQueue("amber_lighting",material("amber",0xffad42,true))
        val blue=PartQueue("blue_lighting",material("blue",0x21c8ff,true))
        val screen=PartQueue("screen_recess",material("screen",0x04121d,true))
        val uniform=PartQueue("crew_uniform",material("uniform",0x263647))
        val skin=PartQueue("crew_skin",material("skin",0xb68d72))
        val hair=PartQueue("crew_hair",material("hair",0x30251f))
        val seat=PartQueue("crew_seats",material("seat",0x17212a))
        dark.box(0f,-.23f,0f,18f,.45f,11f)
        dark.box(0f,5.36f,0f,18f,.34f,11f)
        // A single panoramic forward viewport. No central pillar or captain console.
        val window=listOf(v(-8.35f,.54f,WINDOW_Z),v(8.35f,.54f,WINDOW_Z),
            v(8.96f,1.02f,WINDOW_Z),v(8.96f,4.46f,WINDOW_Z),v(8.35f,4.94f,WINDOW_Z),
            v(-8.35f,4.94f,WINDOW_Z),v(-8.96f,4.46f,WINDOW_Z),v(-8.96f,1.02f,WINDOW_Z))
        dark.box(0f,.20f,WINDOW_Z,18f,.40f,.46f)
        dark.box(0f,5.12f,WINDOW_Z,18f,.30f,.48f)
        for(i in window.indices){
            val a=window[i];val b=window[(i+1)%window.size]
            beam(dark,a,b,.35f,.50f)
            beam(steel,a.cpy().add(0f,0f,-.26f),b.cpy().add(0f,0f,-.26f),.20f,.13f)
            beam(trim,a.cpy().add(0f,0f,-.34f),b.cpy().add(0f,0f,-.34f),.045f,.045f)
        }
        // Captain stands on the raised aft observation platform, looking down into crew pit.
        dark.box(0f,.45f,-3.62f,17.5f,.92f,4.92f)
        deck.box(0f,.94f,-3.62f,17.5f,.10f,4.90f)
        for(i in 0..8){
            val x=(i-4)*1.90f
            for(j in 0..3){
                val z=-5.40f+j*1.12f
                deck.box(x,1.002f,z,1.82f,.035f,1.06f)
                for(k in 0..5)dark.box(x+(k-2.5f)*.24f,1.021f,z,.065f,.012f,.86f)
                beam(trim,v(x-.89f,1.025f,z-.52f),v(x+.89f,1.025f,z-.52f),.025f,.025f)
            }
        }
        // Brushed handrails with angled posts and illuminated safety markings.
        beam(steel,v(-8.65f,2.07f,-1.14f),v(8.65f,2.07f,-1.14f),.13f,.13f)
        beam(trim,v(-8.65f,2.135f,-1.14f),v(8.65f,2.135f,-1.14f),.055f,.06f)
        beam(steel,v(-8.65f,1.16f,-1.14f),v(8.65f,1.16f,-1.14f),.095f,.10f)
        for(x in listOf(-8.2f,-5.6f,-2.6f,2.6f,5.6f,8.2f)){
            beam(dark,v(x,1.02f,-1.08f),v(x+.20f,2.07f,-1.14f),.16f,.19f)
            beam(trim,v(x,1.07f,-1.18f),v(x+.20f,2.04f,-1.24f),.04f,.035f)
            amber.box(x,1.04f,-1.38f,.32f,.025f,.11f)
        }
        for(s in listOf(-1f,1f)){
            // Staircases along sides, keeping the center view unobstructed.
            for(j in 0..3){
                val h=.80f-j*.20f
                deck.box(s*7.95f,h/2f,-.83f+j*.39f,1.28f,h,.40f)
                amber.box(s*7.95f,h+.02f,-.66f+j*.39f,.61f,.026f,.035f)
            }
            dark.box(s*8.85f,.36f,0f,.36f,.72f,10f)
            dark.box(s*8.85f,5.03f,0f,.36f,.58f,10f)
            for(z in listOf(-4.9f,-1.4f,2.0f,4.65f)){
                beam(dark,v(s*8.82f,.7f,z),v(s*8.82f,4.97f,z+.15f),.30f,.40f)
                beam(steel,v(s*8.65f,.8f,z),v(s*8.65f,4.95f,z+.15f),.13f,.09f)
            }
            beam(amber,v(s*8.2f,4.67f,WINDOW_Z-.34f),v(s*8.72f,3.75f,WINDOW_Z-.34f),.075f,.05f)
            beam(blue,v(s*1.9f,4.81f,WINDOW_Z-.34f),v(s*5.5f,4.81f,WINDOW_Z-.34f),.065f,.055f)
            beam(steel,v(s*8.65f,2.07f,-1.14f),v(s*8.65f,2.07f,-4.85f),.12f,.12f)
            beam(steel,v(s*8.65f,1.16f,-1.14f),v(s*8.65f,1.16f,-4.85f),.08f,.08f)
            for(j in 0..2){
                val z=-3.9f+j*2.5f
                beam(steel,v(s*1.2f,5.12f,z),v(s*8.2f,5.12f,z+.55f),.22f,.25f)
                beam(if(j==0)amber else blue,v(s*2f,4.99f,z+.07f),v(s*5.2f,4.99f,z+.30f),.07f,.05f)
            }
        }
        // Four separate lower-deck operator stations, seen from behind the crew.
        val stations=mutableListOf<Panel>()
        for((i,x) in listOf(-3.75f,-1.27f,1.27f,3.75f).withIndex()){
            val z=if(i==0||i==3)1.45f else 1.62f
            val p=Panel(x,1.36f,z+.82f,0f,22f)
            solid(dark,p,2.12f,.80f,.17f,.36f)
            border(steel,p,2.15f,.83f,.18f,-.02f,1.94f,.65f,.12f,-.075f)
            border(screen,p,1.94f,.65f,.12f,-.075f,1.82f,.53f,.07f,-.09f)
            stations.add(p)
            dark.box(x,.47f,z+.88f,1.66f,.94f,.94f)
            val keyboard=Panel(x,.91f,z+.23f,0f,75f)
            solid(steel,keyboard,1.96f,.62f,.10f,.15f)
            for(k in 0..8){
                val key=keyboard.at((k-4)*.18f,0f,-.06f)
                (if(k%4==0)amber else blue).box(key.x,key.y,key.z,.11f,.025f,.068f)
            }
            beam(blue,keyboard.at(-.83f,-.26f,-.05f),keyboard.at(.83f,-.26f,-.05f),.032f,.03f)
            // Seated operator: sculpted low-poly body, separate head, arms and chair.
            val cz=z-.48f
            seat.box(x,.32f,cz,.53f,.12f,.61f)
            steel.box(x,.16f,cz,.18f,.31f,.22f)
            uniform.box(x,.81f,cz,.43f,.52f,.28f)
            uniform.box(x,.99f,cz,.59f,.22f,.27f)
            skin.commands.add{it.setVertexTransform(com.badlogic.gdx.math.Matrix4().setToTranslation(x,1.30f,cz));it.sphere(.32f,.40f,.34f,10,8);it.setVertexTransform(null)}
            hair.commands.add{it.setVertexTransform(com.badlogic.gdx.math.Matrix4().setToTranslation(x,1.365f,cz-.038f));it.sphere(.34f,.30f,.31f,10,6);it.setVertexTransform(null)}
            for(s in listOf(-1f,1f)){
                val shoulder=v(x+s*.29f,.99f,cz)
                val elbow=v(x+s*.35f,.81f,cz+.25f)
                val wrist=v(x+s*.34f,.94f,cz+.63f)
                beam(uniform,shoulder,elbow,.15f,.15f);beam(uniform,elbow,wrist,.13f,.13f)
                skin.box(wrist.x,wrist.y,wrist.z,.115f,.10f,.15f)
            }
            val back=Panel(x,.77f,cz-.22f,0f,-8f)
            solid(seat,back,.68f,.78f,.12f,.13f)
            border(steel,back,.69f,.79f,.12f,-.01f,.59f,.68f,.10f,-.045f)
            beam(amber,back.at(-.20f,.25f,-.05f),back.at(.20f,.25f,-.05f),.035f,.027f)
            // Floor tracks and station strip.
            deck.box(x,.018f,z-.46f,2.22f,.04f,1.64f)
            amber.box(x,.052f,z-1.15f,.46f,.025f,.07f)
        }
        for(queue in listOf(dark,steel,trim,deck,amber,blue,screen,uniform,skin,hair,seat)){
            val part=builder.part(queue.name,GL20.GL_TRIANGLES,usage,queue.material)
            queue.commands.forEach{it(part)}
        }
        fun screenMaterial(id:String,tex:Texture)=material(id,0xffffff).apply{
            set(TextureAttribute.createDiffuse(tex))
            set(ColorAttribute.createEmissive(.045f,.07f,.09f,1f))
        }
        val panel=builder.part("live_telemetry",GL20.GL_TRIANGLES,usage,screenMaterial("telemetry",display))
        for(i in 1..2)screenQuad(panel,stations[i],1.82f,.53f,-.095f)
        for(i in 0..1)sideTextures.add(sideTexture(i==1))
        for(i in 0..1){
            val part=builder.part("side_display_"+i,GL20.GL_TRIANGLES,usage,screenMaterial("side_display_"+i,sideTextures[i]))
            screenQuad(part,stations[if(i==0)0 else 3],1.82f,.53f,-.095f)
        }
        structure=builder.end()
        instance=ModelInstance(structure)
    }
    private fun argb(rgba:Int)=(rgba ushr 8) or (rgba shl 24)
    private fun rect(x:Int,y:Int,w:Int,h:Int,rgba:Int){
        instrumentPaint.style=android.graphics.Paint.Style.FILL
        instrumentPaint.color=argb(rgba)
        instrumentCanvas.drawRect(x.toFloat(),y.toFloat(),(x+w).toFloat(),(y+h).toFloat(),instrumentPaint)
    }
    private fun text(value:String,cx:Int,y:Int,size:Int,tint:Int,bold:Boolean=false){
        instrumentPaint.style=android.graphics.Paint.Style.FILL
        instrumentPaint.color=argb(tint)
        instrumentPaint.typeface=if(bold)numberFace else textFace
        instrumentPaint.textAlign=android.graphics.Paint.Align.CENTER
        instrumentPaint.textSize=size.toFloat()
        instrumentCanvas.drawText(value,cx.toFloat(),y-instrumentPaint.ascent(),instrumentPaint)
    }
    private fun line(x:Float,y:Float,u:Float,v:Float,tint:Int,width:Float=1.5f){
        instrumentPaint.style=android.graphics.Paint.Style.STROKE;instrumentPaint.strokeWidth=width
        instrumentPaint.color=argb(tint);instrumentCanvas.drawLine(x,y,u,v,instrumentPaint)
    }
    private fun circle(x:Float,y:Float,r:Float,tint:Int,filled:Boolean=false){
        instrumentPaint.style=if(filled)android.graphics.Paint.Style.FILL else android.graphics.Paint.Style.STROKE
        instrumentPaint.strokeWidth=1.5f;instrumentPaint.color=argb(tint);instrumentCanvas.drawCircle(x,y,r,instrumentPaint)
    }
    private fun frame(x:Int,y:Int,w:Int,h:Int){
        instrumentPaint.color=argb(0x092638ff);instrumentPaint.style=android.graphics.Paint.Style.FILL
        val r=android.graphics.RectF(x.toFloat(),y.toFloat(),(x+w).toFloat(),(y+h).toFloat())
        instrumentCanvas.drawRoundRect(r,13f,13f,instrumentPaint)
        instrumentPaint.color=argb(0x2786abff);instrumentPaint.style=android.graphics.Paint.Style.STROKE;instrumentPaint.strokeWidth=2f
        instrumentCanvas.drawRoundRect(r,13f,13f,instrumentPaint)
    }
    private var lastDraw=0L
    fun update(t:Telemetry){
        if(last==t)return
        // Limit large texture uploads independently of physics/render rate.
        val now=System.nanoTime()
        if(last!=null&&now-lastDraw<100_000_000L)return
        last=t;lastDraw=now
        instrumentCanvas.drawColor(argb(0x04131fff))
        val cyan=0x55dcffff;val gold=0xffc36aff.toInt()
        frame(26,8,972,56)
        val heading=course(t.heading);val base=heading/10*10
        for(i in -7..7){
            val a=base+i*10;val x=512+((a-heading)*7.5f).toInt()
            if(x !in 42..982)continue
            val major=a%30==0
            rect(x,if(major)42 else 49,2,if(major)18 else 11,cyan)
            if(major)text(course(a).toString(),x,10,20,cyan)
        }
        rect(32,62,960,2,0x52788aff)
        instrumentPaint.style=android.graphics.Paint.Style.FILL;instrumentPaint.color=argb(gold)
        val marker=android.graphics.Path().apply{moveTo(512f,47f);lineTo(503f,60f);lineTo(521f,60f);close()}
        instrumentCanvas.drawPath(marker,instrumentPaint)
        frame(36,85,232,118);frame(756,85,232,118)
        text("КУРС",152,91,22,0xb7e1efff.toInt())
        text(heading.toString().padStart(3,'0')+"°",152,119,47,cyan,true)
        text("СКОРОСТЬ",872,91,22,0xb7e1efff.toInt())
        text(t.speed.toString()+" м/с",872,124,36,cyan,true)
        for(r in listOf(30f,59f,86f))circle(512f,160f,r,0x208eb5ff)
        line(426f,160f,598f,160f,0x208eb5ff);line(512f,74f,512f,246f,0x208eb5ff)
        for(j in 0..11){
            val a=j*PI.toFloat()/6f
            line(512+sin(a)*80,160+cos(a)*80,512+sin(a)*86,160+cos(a)*86,0x208eb5ff)
        }
        val a=heading*PI.toFloat()/180f
        line(512f,160f,512+sin(a)*73,160-cos(a)*73,gold,2f)
        circle(512f,160f,3f,cyan,true)
        if(t.battle&&t.enemy>0)circle(512f,110f,5f,0xff626bff.toInt(),true)
        val values=listOf(normalized(t.hull,24800),normalized(t.armor,t.maxArmor),normalized(t.shield,t.maxShield),normalized(t.energy,t.maxEnergy))
        val colors=intArrayOf(0x4de7aaff,0xffbb57ff.toInt(),0x45d9ffff,0xb78cffff.toInt())
        values.forEachIndexed{i,v->
            for(x in listOf(285,620)){
                val y=109+i*23
                rect(x,y,116,9,0x183b50ff);rect(x,y,(116*v).toInt(),9,colors[i])
                for(j in 1..5)rect(x+j*19,y,2,9,0x092537ff)
            }
        }
        text("ТАНГАЖ "+t.pitch+"°",216,216,19,cyan)
        text("КРЕН "+t.roll+"°",808,216,19,cyan)
        // Android system font rendered with antialiasing at 2x resolution.
        // RGBA byte order is explicit, independent of platform endianness.
        instrumentBitmap.getPixels(instrumentArgb,0,2048,0,0,2048,512)
        for(i in instrumentArgb.indices){
            val c=instrumentArgb[i]
            instrumentRgba[i]=(c shl 8) or (c ushr 24)
        }
        val buf=pixels.pixels
        buf.clear();buf.order(java.nio.ByteOrder.BIG_ENDIAN).asIntBuffer().put(instrumentRgba)
        buf.position(0)
        display.draw(pixels,0,0)
    }
    fun dispose(){structure.dispose();display.dispose();pixels.dispose();instrumentBitmap.recycle();alloy.dispose();sideTextures.forEach{it.dispose()}}
}

