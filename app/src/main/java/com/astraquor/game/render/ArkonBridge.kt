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
        const val EYE_Y=2.12f
        const val EYE_Z=-4.20f
        const val WINDOW_Z=4.65f
        const val FOV=55f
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
        val dark=PartQueue("interior_graphite",material("graphite",0x19232d))
        val steel=PartQueue("structural_alloy",material("alloy",0x425366))
        val trim=PartQueue("panel_trim",material("trim",0x8597aa))
        val deck=PartQueue("deck",material("deck",0x263643))
        val amber=PartQueue("amber_lighting",material("amber",0xffa139,true))
        val blue=PartQueue("blue_lighting",material("blue",0x20c5ff,true))
        val screen=PartQueue("screen_recess",material("screen",0x04121d,true))
        dark.box(0f,-.22f,.2f,18f,.42f,11f)
        dark.box(0f,5.03f,.2f,18f,.48f,11f)
        // Wide trapezoid windshield, with cropped corners and double rim.
        // Reference: wider at the ceiling, narrower at the sill.
        val window=listOf(v(-3.48f,1.35f,WINDOW_Z),v(3.48f,1.35f,WINDOW_Z),
            v(3.78f,1.62f,WINDOW_Z),v(4.50f,4.13f,WINDOW_Z),
            v(4.27f,4.48f,WINDOW_Z),v(-4.27f,4.48f,WINDOW_Z),
            v(-4.50f,4.13f,WINDOW_Z),v(-3.78f,1.62f,WINDOW_Z))
        dark.box(0f,.52f,WINDOW_Z,17.8f,1.22f,.68f)
        dark.box(0f,4.83f,WINDOW_Z,17.8f,.44f,.70f)
        for(i in window.indices){
            val a=window[i];val b=window[(i+1)%window.size]
            beam(dark,a,b,.55f,.63f)
            beam(steel,a.cpy().add(0f,0f,-.28f),b.cpy().add(0f,0f,-.28f),.36f,.16f)
            beam(trim,a.cpy().add(0f,0f,-.39f),b.cpy().add(0f,0f,-.39f),.075f,.065f)
            val aa=a.cpy().lerp(v(0f,2.9f,WINDOW_Z),.035f).add(0f,0f,-.44f)
            val bb=b.cpy().lerp(v(0f,2.9f,WINDOW_Z),.035f).add(0f,0f,-.44f)
            beam(blue,aa,bb,.022f,.026f)
        }
        val sidePanels=mutableListOf<Panel>()
        for(side in listOf(-1,1)){
            val s=side.toFloat()
            // Narrower outer window connects to real side viewports.
            for(j in 0..1){
                val x=s*(7.95f-j*.15f)
                beam(dark,v(x,1.27f,WINDOW_Z),v(x+s*.50f,4.45f,WINDOW_Z),.47f,.52f)
                beam(steel,v(x,1.27f,WINDOW_Z-.30f),v(x+s*.50f,4.45f,WINDOW_Z-.30f),.26f,.12f)
                break
            }
            beam(steel,v(s*3.52f,1.27f,WINDOW_Z-.28f),v(s*8.0f,1.27f,WINDOW_Z-.28f),.30f,.32f)
            beam(steel,v(s*4.30f,4.49f,WINDOW_Z-.29f),v(s*8.45f,4.49f,WINDOW_Z-.29f),.32f,.30f)
            for(y in listOf(2.10f,3.72f)){
                val x=s*(3.70f+(y-1.62f)*.29f)
                beam(amber,v(x,y-.26f,WINDOW_Z-.47f),v(x+s*.14f,y+.26f,WINDOW_Z-.47f),.065f,.045f)
            }
            dark.box(s*8.85f,.42f,.25f,.65f,1.05f,10f)
            dark.box(s*8.85f,4.72f,.25f,.65f,.54f,10f)
            for(z in listOf(-4.85f,-1.65f,1.55f,4.65f)){
                beam(dark,v(s*8.85f,.9f,z),v(s*8.85f,4.46f,z+.30f),.42f,.55f)
                beam(steel,v(s*8.53f,.96f,z),v(s*8.53f,4.40f,z+.30f),.19f,.12f)
            }
            beam(steel,v(s*8.5f,1.06f,-4.65f),v(s*8.5f,1.06f,4.55f),.29f,.27f)
            beam(blue,v(s*8.40f,1.21f,-4.65f),v(s*8.40f,1.21f,4.55f),.035f,.04f)
            beam(amber,v(s*8.49f,4.35f,-4.55f),v(s*8.49f,4.35f,4.45f),.045f,.05f)
            // Angled wing consoles, with rearward swept housings and
            // tilted screens. Inner edge joins the main console.
            for(j in 0..1){
                val panel=Panel(s*(3.42f+j*2.35f),1.35f,.53f-j*.65f,s*(27f+j*35f),30f)
                solid(dark,panel,2.24f,.96f,.22f,.48f)
                border(steel,panel,2.31f,.99f,.23f,-.02f,2.12f,.82f,.17f,-.11f)
                border(trim,panel,2.12f,.82f,.17f,-.11f,1.97f,.70f,.12f,-.13f)
                border(screen,panel,1.97f,.70f,.12f,-.13f,1.86f,.61f,.06f,-.12f)
                sidePanels.add(panel)
                val foot=panel.at(0f,-.55f,.25f)
                dark.box(foot.x,.43f,foot.z,1.38f,.86f,1.12f)
                val key=Panel(panel.x,.94f,panel.z-.53f,panel.yaw,77f)
                solid(steel,key,2.22f,.70f,.12f,.16f)
                for(k in 0..7){
                    val u=(k-3.5f)*.21f
                    val c=key.at(u,.03f,-.05f)
                    dark.box(c.x,c.y,c.z,.15f,.06f,.15f)
                    val d=key.at(u,.03f,-.09f)
                    (if(k%3==0)amber else trim).box(d.x,d.y,d.z,.085f,.024f,.075f)
                }
                beam(blue,key.at(-.85f,-.34f,-.055f),key.at(.85f,-.34f,-.055f),.045f,.04f)
                beam(amber,panel.at(-.83f,.48f,-.06f),panel.at(-.43f,.48f,-.06f),.042f,.04f)
            }
            // Side-facing workstation visible during the head turn.
            val sidePanel=Panel(s*6.7f,1.42f,-2.30f,s*90f,22f)
            // Its local -Z faces the captain.
            solid(dark,sidePanel,2.30f,.92f,.16f,.45f)
            border(steel,sidePanel,2.36f,.96f,.16f,-.02f,2.08f,.76f,.12f,-.11f)
            border(screen,sidePanel,2.08f,.76f,.12f,-.11f,1.86f,.61f,.06f,-.12f)
            sidePanels.add(sidePanel)
            dark.box(s*7.0f,.44f,-2.30f,1.65f,.88f,2.4f)
            // Sculpted ceiling supports and recessed light cartridges.
            for(j in 0..3){
                val z=-3.9f+j*2.15f
                val a=v(s*1.45f,4.74f,z);val b=v(s*6.4f,4.74f,z+.78f)
                beam(steel,a,b,.29f,.32f)
                beam(dark,a.cpy().add(0f,-.12f,0f),b.cpy().add(0f,-.12f,0f),.17f,.12f)
                beam(if(j%2==0)amber else blue,a.cpy().lerp(b,.32f).add(0f,-.20f,0f),a.cpy().lerp(b,.69f).add(0f,-.20f,0f),.075f,.05f)
            }
            // Side handrails and deck panels, visible in perspective.
            beam(steel,v(s*5.7f,.35f,-2.8f),v(s*5.7f,1.35f,-2.8f),.11f,.11f)
            beam(amber,v(s*5.7f,.72f,-2.81f),v(s*5.7f,1.35f,-2.81f),.045f,.04f)
            beam(steel,v(s*5.7f,1.35f,-2.8f),v(s*7.3f,1.35f,-2.1f),.11f,.11f)
            for(j in 0..6){
                val z=-4.4f+j*1.35f
                for(k in 0..2){
                    val x=s*(.82f+k*1.77f)
                    deck.box(x,-.008f,z,1.68f,.045f,1.24f)
                    beam(trim,v(x-.80f,.025f,z-.59f),v(x+.80f,.025f,z-.59f),.035f,.028f)
                    for(l in 0..6)dark.box(x+(l-3)*.21f,.018f,z,.095f,.012f,.70f)
                }
                amber.box(s*2.50f,.034f,z,.045f,.022f,.92f)
            }
        }
        // A broad sloping armored command console, not a vertical box.
        val main=Panel(0f,1.20f,.05f,0f,25f)
        solid(dark,main,5.05f,1.68f,.40f,.72f)
        border(steel,main,5.15f,1.72f,.44f,-.015f,4.81f,1.45f,.33f,-.11f)
        border(trim,main,4.81f,1.45f,.33f,-.11f,4.53f,1.28f,.26f,-.16f)
        border(dark,main,4.53f,1.28f,.26f,-.16f,4.24f,1.10f,.16f,-.18f)
        border(screen,main,4.24f,1.10f,.16f,-.18f,4.08f,1.00f,.09f,-.16f)
        // Screen plane is inset behind the trim. Its corner cutouts are
        // covered by the physical rim rather than a floating HUD.
        dark.box(0f,.32f,.55f,4.28f,.64f,1.32f)
        for(s in listOf(-1f,1f)){
            beam(blue,main.at(s*2.37f,-.47f,-.14f),main.at(s*2.05f,-.72f,-.14f),.055f,.042f)
            beam(blue,main.at(s*2.23f,.40f,-.17f),main.at(s*2.12f,.54f,-.17f),.042f,.04f)
            beam(amber,main.at(s*.70f,-.76f,-.075f),main.at(s*1.70f,-.76f,-.075f),.045f,.045f)
            // Grilles recessed into the lower housing, on the actual slope.
            val q=Panel(s*1.15f,.51f,-.23f,0f,15f)
            solid(screen,q,1.10f,.22f,.05f,.07f)
            for(k in 0..11)beam(steel,q.at((k-5.5f)*.078f,-.065f,-.012f),
                q.at((k-5.5f)*.078f,.065f,-.012f),.023f,.02f)
        }
        // Low captain seat silhouette at the bottom of the view.
        val seat=Panel(0f,.88f,-1.97f,0f,-10f)
        solid(dark,seat,1.16f,.76f,.19f,.20f)
        border(steel,seat,1.18f,.78f,.19f,-.01f,1.04f,.64f,.15f,-.06f)
        cap(dark,outline(1.04f,.64f,.15f).map{seat.at(it.first,it.second,-.06f)})
        beam(amber,seat.at(-.31f,.27f,-.07f),seat.at(.31f,.27f,-.07f),.038f,.028f)
        // Center ceiling housing.
        val ceiling=Panel(0f,4.61f,2.9f,0f,-70f)
        solid(dark,ceiling,2.50f,1.35f,.23f,.22f)
        border(steel,ceiling,2.55f,1.40f,.23f,-.02f,2.15f,1.06f,.17f,-.08f)
        beam(blue,ceiling.at(-.60f,.1f,-.09f),ceiling.at(.60f,.1f,-.09f),.085f,.07f)
        beam(amber,ceiling.at(-.72f,-.43f,-.09f),ceiling.at(.72f,-.43f,-.09f),.045f,.04f)
        for(queue in listOf(dark,steel,trim,deck,amber,blue,screen)){
            val part=builder.part(queue.name,GL20.GL_TRIANGLES,usage,queue.material)
            queue.commands.forEach{it(part)}
        }
        fun screenMaterial(id:String,tex:Texture)=material(id,0xffffff).apply{
            set(TextureAttribute.createDiffuse(tex))
            set(ColorAttribute.createEmissive(.045f,.07f,.09f,1f))
        }
        val panel=builder.part("live_telemetry",GL20.GL_TRIANGLES,usage,screenMaterial("telemetry",display))
        screenQuad(panel,main,4.10f,1.02f,-.165f)
        for(i in 0..1)sideTextures.add(sideTexture(i==1))
        for(i in 0..1){
            val part=builder.part("side_display_"+i,GL20.GL_TRIANGLES,usage,screenMaterial("side_display_"+i,sideTextures[i]))
            sidePanels.filterIndexed{j,_->(j/3)==i}.forEach{screenQuad(part,it,1.87f,.62f,-.125f)}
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
