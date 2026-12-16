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
        val armor:Int=8400,val shield:Int=6200,val energy:Int=1250,val enemy:Int=16500,val battle:Boolean=false)
    companion object {
        const val EYE_Y=2.12f
        const val EYE_Z=-3.65f
        const val WINDOW_Z=4.65f
        const val FOV=55f
        fun normalized(value:Int,max:Int)=if(max>0)(value.toFloat()/max).coerceIn(0f,1f) else 0f
        fun course(heading:Int)=((heading%360)+360)%360
    }
    private val builder=ModelBuilder()
    private val usage=(VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal).toLong()
    private fun color(rgb:Int)=Color(((rgb shr 16)and 255)/255f,((rgb shr 8)and 255)/255f,(rgb and 255)/255f,1f)
    private fun material(name:String,rgb:Int,emissive:Boolean=false)=Material(name,ColorAttribute.createDiffuse(color(rgb))).apply{
        if(emissive)set(ColorAttribute.createEmissive(color(rgb)))
        set(IntAttribute.createCullFace(GL20.GL_NONE))
    }
    private fun v(x:Float,y:Float,z:Float)=Vector3(x,y,z)
    private fun quad(part:MeshPartBuilder,a:Vector3,b:Vector3,c:Vector3,d:Vector3){
        val n=b.cpy().sub(a).crs(c.cpy().sub(a)).nor()
        fun vert(q:Vector3)=MeshPartBuilder.VertexInfo().setPos(q.x,q.y,q.z).setNor(n.x,n.y,n.z)
        part.triangle(vert(a),vert(b),vert(c));part.triangle(vert(a),vert(c),vert(d))
    }
    private fun beam(part:MeshPartBuilder,a:Vector3,b:Vector3,width:Float,depth:Float){
        val d=b.cpy().sub(a).nor()
        val reference=if(abs(d.y)>.92f)v(0f,0f,1f) else v(0f,1f,0f)
        val u=d.cpy().crs(reference).nor().scl(width/2)
        val w=d.cpy().crs(u).nor().scl(depth/2)
        fun ring(p:Vector3)=listOf(p.cpy().add(u).add(w),p.cpy().sub(u).add(w),
            p.cpy().sub(u).sub(w),p.cpy().add(u).sub(w))
        val r=ring(a);val s=ring(b)
        for(i in 0..3){val j=(i+1)%4;quad(part,r[i],r[j],s[j],s[i])}
        quad(part,r[3],r[2],r[1],r[0]);quad(part,s[0],s[1],s[2],s[3])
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
    private val pixels=Pixmap(512,256,Pixmap.Format.RGBA8888)
    private val display=Texture(pixels).apply{setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear)}
    private var last:Telemetry?=null
    private val structure:Model
    val instance:ModelInstance
    init{
        builder.begin()
        val dark=PartQueue("interior_graphite",material("graphite",0x192532))
        val steel=PartQueue("structural_alloy",material("alloy",0x344253))
        val trim=PartQueue("panel_trim",material("trim",0x657887))
        val amber=PartQueue("amber_lighting",material("amber",0xe28a34,true))
        val blue=PartQueue("blue_lighting",material("blue",0x29c9ff,true))
        val screen=PartQueue("side_screen_glass",material("screen",0x062131,true))
        // Wide forward bay: clear central window; angular mullions and roof.
        dark.box(0f,-.27f,.2f,18f,.45f,11f)
        dark.box(0f,5.03f,.2f,18f,.48f,11f)
        dark.box(0f,.12f,WINDOW_Z,17.8f,.70f,.46f)
        dark.box(0f,4.60f,WINDOW_Z,17.8f,.58f,.52f)
        for(side in listOf(-1,1)){
            val s=side.toFloat()
            // Actual side viewports for the +/-90 degree head turn.
            dark.box(s*8.85f,.37f,.25f,.65f,.95f,10f)
            dark.box(s*8.85f,4.60f,.25f,.65f,.78f,10f)
            for(z in listOf(-4.65f,-1.55f,1.55f,4.65f)){
                beam(dark,v(s*8.85f,.77f,z),v(s*8.85f,4.22f,z+.26f),.37f,.48f)
                beam(trim,v(s*8.58f,.84f,z),v(s*8.58f,4.17f,z+.26f),.08f,.09f)
            }
            beam(steel,v(s*8.53f,1.03f,-4.65f),v(s*8.53f,1.03f,4.55f),.24f,.27f)
            beam(amber,v(s*8.49f,4.10f,-4.55f),v(s*8.49f,4.10f,4.45f),.045f,.05f)
            // Armored side window ledges and equipment at each station.
            for(j in 0..5){
                val z=-4.15f+j*1.5f
                steel.box(s*8.48f,.47f,z,.23f,.58f,1.30f)
                dark.box(s*8.31f,.47f,z,.09f,.38f,1.10f)
                for(k in 0..5)trim.box(s*8.25f,.47f,z+(k-2.5f)*.15f,.045f,.29f,.035f)
                blue.box(s*8.22f,.84f,z,.035f,.042f,.95f)
            }
            // Sloped window pillars keep the main view unobstructed.
            for(x in listOf(2.9f,6.0f,8.5f)){
                val a=v(s*x,.42f,WINDOW_Z);val b=v(s*(x+.54f),4.42f,WINDOW_Z)
                beam(dark,a,b,.31f,.41f)
                beam(steel,a.cpy().add(0f,0f,-.22f),b.cpy().add(0f,0f,-.22f),.115f,.07f)
            }
            beam(steel,v(s*.35f,4.29f,WINDOW_Z-.31f),v(s*8.60f,4.29f,WINDOW_Z-.31f),.16f,.20f)
            beam(amber,v(s*.60f,4.16f,WINDOW_Z-.42f),v(s*8.40f,4.16f,WINDOW_Z-.42f),.035f,.035f)
            beam(blue,v(s*.6f,.58f,WINDOW_Z-.32f),v(s*8.15f,.58f,WINDOW_Z-.32f),.035f,.05f)
            // Layered structural trim, fasteners, and segmented window rails.
            for(j in 0..7){
                val x=s*(.65f+j*1.03f)
                steel.box(x,.44f,WINDOW_Z-.29f,.91f,.15f,.22f)
                trim.box(x,.52f,WINDOW_Z-.40f,.72f,.045f,.06f)
                dark.box(x,4.36f,WINDOW_Z-.52f,.89f,.22f,.24f)
                amber.box(x,4.23f,WINDOW_Z-.54f,.46f,.025f,.06f)
            }
            // Long ceiling rails and edge lighting, not a painted backdrop.
            for(x in listOf(3.4f,6.8f)){
                beam(steel,v(s*x,4.76f,-4f),v(s*x,4.76f,4.4f),.21f,.25f)
                for(j in 0..4){
                    val z=-3.4f+j*1.55f
                    beam(amber,v(s*x,4.58f,z),v(s*x,4.58f,z+.78f),.075f,.04f)
                }
            }
            // Armored side workstations, angled in toward the captain.
            for(j in 0..1){
                val x=s*(2.85f+j*2.20f);val z=.10f+j*.65f
                dark.box(x,.46f,z,1.96f,.92f,1.52f)
                steel.box(x,.98f,z,2.13f,.18f,1.70f)
                dark.box(x,1.29f,z+.53f,1.98f,.64f,.21f)
                screen.box(x,1.32f,z+.40f,1.77f,.44f,.035f)
                // Varied telemetry graphics and a bank of physical keys.
                for(k in 0..7){
                    val xx=x+(k-3.5f)*.19f
                    val height=.07f+((k*3+j*2)%5)*.042f
                    blue.box(xx,1.18f+height/2,z+.375f,.095f,height,.022f)
                    trim.box(xx,1.09f,z-.31f,.13f,.035f,.14f)
                    dark.box(xx,1.10f,z-.53f,.13f,.045f,.12f)
                    if(k%3==0)amber.box(xx,1.128f,z-.53f,.065f,.012f,.045f)
                }
                for(k in 0..3){
                    blue.box(x-.53f+k*.35f,1.47f,z+.37f,.22f,.018f,.016f)
                    trim.box(x-.53f+k*.35f,1.12f,z-.08f,.24f,.048f,.15f)
                }
                dark.box(x,.68f,z-.80f,1.75f,.25f,.055f)
                for(k in 0..8)steel.box(x+(k-4)*.17f,.68f,z-.84f,.062f,.19f,.045f)
                blue.box(x,1.51f,z+.371f,1.61f,.027f,.022f)
                amber.box(x,.84f,z-.86f,1.73f,.045f,.025f)
                for(k in 0..5)dark.box(x+(k-2.5f)*.27f,.66f,z-.78f,.16f,.18f,.035f)
            }
            // Side-facing consoles at the window (visible at full head turn).
            val xx=s*6.70f
            dark.box(xx,.47f,-2.20f,1.52f,.94f,2.32f)
            steel.box(xx,1.0f,-2.20f,1.60f,.13f,2.42f)
            dark.box(s*7.36f,1.34f,-2.20f,.20f,.64f,2.05f)
            screen.box(s*7.245f,1.35f,-2.20f,.035f,.49f,1.84f)
            for(j in 0..6){
                val z=-2.95f+j*.25f
                val hh=.08f+((j*5)%4)*.055f
                blue.box(s*7.218f,1.13f+hh/2,z,.02f,hh,.12f)
                trim.box(s*6.50f,1.085f,z,.20f,.045f,.15f)
                amber.box(s*6.00f,.82f,z,.035f,.04f,.12f)
            }
            // Floor ribs and recessed illuminated paths.
            for(j in 0..5){
                val z=-3.1f+j*1.35f
                steel.box(s*2.13f,-.016f,z,.09f,.035f,1.16f)
                amber.box(s*2.36f,.006f,z,.042f,.024f,.90f)
            }
            // Seats and pedestal silhouettes behind the outer stations.
            dark.box(s*5.05f,.32f,-1.54f,.52f,.61f,.58f)
            steel.box(s*5.05f,.75f,-1.54f,.89f,.25f,.79f)
            dark.box(s*5.05f,1.15f,-1.97f,.92f,.81f,.22f)
            trim.box(s*5.05f,1.60f,-1.97f,.43f,.13f,.22f)
        }
        // Recessed dark panels, seams and bevels in the deck and ceiling.
        for(j in 0..6){
            val z=-4.0f+j*1.30f
            dark.box(0f,4.74f,z,5.8f,.09f,1.12f)
            steel.box(0f,4.66f,z-.57f,5.75f,.12f,.12f)
            for(s in listOf(-1f,1f)){
                trim.box(s*1.98f,4.58f,z,.08f,.06f,.75f)
                amber.box(s*2.16f,4.55f,z,.045f,.035f,.46f)
                steel.box(s*1.14f,-.025f,z,1.95f,.035f,1.20f)
            }
        }
        // The central captain's console sits below the sight line.
        dark.box(0f,.46f,-.48f,3.67f,.96f,1.50f)
        steel.box(0f,1.02f,-.48f,3.84f,.19f,1.64f)
        dark.box(0f,1.33f,.14f,3.30f,.61f,.23f)
        trim.box(0f,1.63f,.14f,3.32f,.075f,.28f)
        amber.box(0f,.88f,-1.31f,3.40f,.043f,.035f)
        for(side in listOf(-1,1)){
            blue.box(side*1.69f,1.32f,.005f,.065f,.42f,.03f)
            for(i in 0..5){
                val x=side*(.35f+i*.21f)
                dark.box(x,1.13f,-.88f,.18f,.047f,.22f)
                trim.box(x,1.16f,-.88f,.13f,.035f,.15f)
                if(i%2==0)blue.box(x,1.184f,-.88f,.065f,.012f,.07f)
                dark.box(x,1.13f,-.59f,.17f,.05f,.20f)
            }
            for(i in 0..3)steel.box(side*(.54f+i*.25f),.72f,-1.245f,.11f,.17f,.035f)
            beam(steel,v(side*1.89f,.56f,-1.10f),v(side*1.74f,1.02f,.28f),.12f,.14f)
        }
        for(queue in listOf(dark,steel,trim,amber,blue,screen)){
            val part=builder.part(queue.name,GL20.GL_TRIANGLES,usage,queue.material)
            queue.commands.forEach{it(part)}
        }
        // Single live instrument texture mapped to the screen facing the eye.
        val panel=builder.part("live_telemetry",GL20.GL_TRIANGLES,
            usage or VertexAttributes.Usage.TextureCoordinates.toLong(),
            material("telemetry",0xffffff).apply{
                set(TextureAttribute.createDiffuse(display))
                set(ColorAttribute.createEmissive(.025f,.045f,.06f,1f))
            })
        fun vertex(x:Float,y:Float,u:Float,t:Float)=MeshPartBuilder.VertexInfo().setPos(x,y,.009f).setNor(0f,0f,-1f).setUV(u,t)
        // Camera looks along +Z; screen-right is world -X.
        val a=vertex(-1.53f,1.07f,1f,1f);val b=vertex(-1.53f,1.59f,1f,0f)
        val c=vertex(1.53f,1.59f,0f,0f);val d=vertex(1.53f,1.07f,0f,1f)
        panel.triangle(a,b,c);panel.triangle(a,c,d)
        structure=builder.end()
        instance=ModelInstance(structure)
    }
    private fun rect(x:Int,y:Int,w:Int,h:Int,rgba:Int){
        pixels.setColor(rgba);pixels.fillRectangle(x,y,w,h)
    }
    private val digits=intArrayOf(0x3f,0x06,0x5b,0x4f,0x66,0x6d,0x7d,0x07,0x7f,0x6f)
    private fun number(value:Int,x:Int,y:Int,count:Int,tint:Int){
        val chars=value.coerceAtLeast(0).toString().padStart(count,'0').takeLast(count)
        for((i,ch) in chars.withIndex()){
            val mask=digits[ch-'0'];val xx=x+i*30
            val segments=arrayOf(intArrayOf(4,0,19,4),intArrayOf(23,4,4,19),intArrayOf(23,27,4,19),
                intArrayOf(4,46,19,4),intArrayOf(0,27,4,19),intArrayOf(0,4,4,19),intArrayOf(4,23,19,4))
            segments.forEachIndexed{j,q->rect(xx+q[0],y+q[1],q[2],q[3],if(mask and (1 shl j)!=0)tint else 0x123645ff)}
        }
    }
    fun update(t:Telemetry){
        if(last==t)return
        last=t
        pixels.setBlending(Pixmap.Blending.None)
        rect(0,0,512,256,0x061b2aff)
        rect(4,4,504,3,0x39c9f5ff);rect(4,249,504,3,0x39c9f5ff)
        for(i in 0..11)rect(16+i*42,16,24,2,0x285267ff)
        // Left: actual velocity, right: actual heading.
        number(t.speed,30,37,3,0x64e8ffff)
        number(course(t.heading),375,37,3,0x64e8ffff)
        rect(24,96,116,4,0x28bdeeff);rect(368,96,116,4,0x28bdeeff)
        pixels.setColor(0x2689adff);pixels.drawCircle(256,67,43);pixels.drawCircle(256,67,28);pixels.drawCircle(256,67,14)
        for(j in 0..11){
            val a=j*PI.toFloat()/6f
            pixels.drawLine(256+(sin(a)*40).toInt(),67+(cos(a)*40).toInt(),256+(sin(a)*46).toInt(),67+(cos(a)*46).toInt())
        }
        pixels.drawLine(208,67,304,67);pixels.drawLine(256,19,256,115)
        val r=course(t.heading)*PI.toFloat()/180f
        pixels.setColor(0xffb54aff.toInt());pixels.drawLine(256,67,256+(sin(r)*38).toInt(),67-(cos(r)*38).toInt())
        if(t.battle&&t.enemy>0){pixels.setColor(0xff626bff.toInt());pixels.fillCircle(256,42,3)}
        val values=listOf(normalized(t.hull,24800),normalized(t.armor,8400),normalized(t.shield,6200),normalized(t.energy,1250))
        val colors=intArrayOf(0x4de7aaff,0xffbb57ff.toInt(),0x45d9ffff,0xb78cffff.toInt())
        values.forEachIndexed{i,f->
            val y=135+i*24
            rect(30,y,452,12,0x163848ff)
            rect(30,y,(452*f).toInt(),12,colors[i])
            for(j in 1..9)rect(30+j*45,y,2,12,0x163848ff)
        }
        if(t.battle){rect(185,120,142,5,0x49222aff);rect(185,120,(142*normalized(t.enemy,16500)).toInt(),5,0xff626bff.toInt())}
        display.draw(pixels,0,0)
    }
    fun dispose(){structure.dispose();display.dispose();pixels.dispose()}
}
