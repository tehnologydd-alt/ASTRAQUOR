package com.astraquor.game.render

import com.astraquor.game.model.*
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.graphics.g3d.*
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Small shared meshes: broken frames, exposed ribs and displaced hull plates.
 * No new textures, no live ship systems or economic stations are instantiated. */
internal class WreckVisuals{
    private val models=mutableMapOf<Int,Model>()
    private val instances=mutableMapOf<Int,ModelInstance>()
    private val failed=hashSetOf<Int>()
    private val pos=Vector3()
    private val delta=Vector3()
    private val projected=Vector3()
    private fun variant(w:WreckField.Wreck)=if(w.kind==WreckField.Kind.STATION)4 else w.faction.coerceIn(0,3)
    fun prepare(wrecks:List<WreckField.Wreck>,pose:FlightMotion.Pose){
        val origin=TrafficPoint(pose.x,pose.y,pose.z)
        val nearby=wrecks.filter{it.position.distance(origin)<=18000.0}.take(32)
        val ids=nearby.map{it.id}.toSet()
        instances.keys.retainAll(ids)
        for(w in nearby)if(w.id !in instances){
            val key=variant(w)
            if(key in failed)continue
            try{instances[w.id]=ModelInstance(models.getOrPut(key){create(key)})}
            catch(e:RuntimeException){failed.add(key);com.badlogic.gdx.Gdx.app.error("WreckVisuals","Wreck mesh unavailable; marker retained",e)}
        }
    }
    fun draw(batch:ModelBatch,cam:PerspectiveCamera,light:Environment,wrecks:List<WreckField.Wreck>,
        pose:FlightMotion.Pose,sector:Int,local:Boolean,width:Float,height:Float):List<TargetMark>{
        val marks=mutableListOf<TargetMark>();val unit=ShipScale.sceneMetresPerUnit
        val inverse=if(local)pose.rotation().conjugate() else null
        for(w in wrecks.take(64)){
            if(w.sector!=sector)continue
            pos.set(((w.position.x-pose.x)/unit).toFloat(),((w.position.y-pose.y)/unit).toFloat(),((w.position.z-pose.z)/unit).toFloat())
            val distance=pos.len()*unit
            rotateResearchVector(pos,inverse)
            delta.set(pos).sub(cam.position)
            if(delta.dot(cam.direction)<=0f||local&&!ArkonBridge.throughWindow(delta))continue
            val size=w.length/unit
            if(!cam.frustum.sphereInFrustum(pos,size))continue
            val instance=instances[w.id]
            if(instance!=null){
                instance.transform.idt().translate(pos)
                if(inverse!=null)instance.transform.rotate(inverse)
                instance.transform.rotate(Vector3.Y,w.yaw).rotate(Vector3.X,-w.pitch).rotate(Vector3.Z,(w.id%9-4)*6f).scale(size,size,size)
                batch.render(instance,light)
            }
            val q=cam.project(projected.set(pos),0f,0f,width,height)
            if(q.z in 0f..1f&&q.x in 0f..width&&q.y in 0f..height)
                marks.add(TargetMark(w.id,q.x/width,(1f-q.y/height-.037f).coerceIn(0f,1f),16f/width,16f/height,
                    delta.len2(),name=if(w.kind==WreckField.Kind.STATION)"Руины станции" else "Обломки",metres=distance.toInt(),neutral=true,unitName=if(w.researched)"Исследовано" else "Не исследовано"))
        }
        return marks
    }
    fun dispose(){instances.clear();models.values.forEach{it.dispose()};models.clear();failed.clear()}
    internal fun create(v:Int):Model{
        val b=ModelBuilder();b.begin()
        val flags=(VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal).toLong()
        data class Piece(val x:Float,val y:Float,val z:Float,val w:Float,val h:Float,val d:Float,val yaw:Float,val roll:Float)
        data class Part(val name:String,val material:Material,val pieces:MutableList<Piece> = mutableListOf())
        val parts=mutableListOf<Part>()
        fun part(name:String,r:Float,g:Float,bl:Float)=Part(name,Material(ColorAttribute.createDiffuse(r,g,bl,1f))).also{parts.add(it)}
        val black=part("scorched",.17f,.18f,.19f)
        val steel=part("fractured alloy",.43f,.45f,.47f)
        val trim=part("exposed structure",.51f,.35f,.23f)
        val plate=when(v){
            0->part("red hull remains",.37f,.19f,.18f)
            1->part("blue hull remains",.23f,.35f,.42f)
            2->part("targon hull remains",.46f,.35f,.19f)
            3->part("violet hull remains",.34f,.28f,.42f)
            else->part("station armour",.36f,.38f,.39f)
        }
        val matrix=Matrix4()
        fun box(p:Part,x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,yaw:Float=0f,roll:Float=0f){
            p.pieces.add(Piece(x,y,z,w,h,d,yaw,roll))
        }
        if(v==4){
            box(black,0f,0f,-.09f,.22f,.20f,.56f)
            for(i in -2..2)if(i!=1)box(steel,0f,0f,i*.105f,.33f,.26f,.026f)
            for(i in 0 until 8)if(i !in 2..3){
                val angle=i*PI.toFloat()/4f
                val x=cos(angle)*.33f;val y=sin(angle)*.33f
                box(plate,x,y,0f,.23f,.10f,.15f,0f,i*45f+90f)
                if(i%2==0)box(trim,x*.60f,y*.60f,0f,.18f,.035f,.035f,0f,i*45f)
            }
            box(plate,-.24f,0f,-.27f,.26f,.052f,.32f,-7f,5f)
            box(steel,.43f,.16f,.15f,.16f,.065f,.24f,27f,-28f)
            box(black,-.05f,.03f,.42f,.17f,.16f,.18f,-12f,20f)
        }else{
            val w=if(v==1).28f else if(v==2).33f else .21f
            box(black,0f,0f,-.18f,w,.13f,.48f)
            box(plate,-w*.24f,.065f,-.23f,w*.58f,.044f,.43f)
            box(plate,w*.24f,-.057f,-.22f,w*.58f,.036f,.36f)
            // Open central cross section, torn ribs and exposed conduits.
            for(i in 0..3){
                val z=-.02f+i*.045f
                box(steel,0f,0f,z,w*.94f,.155f,.016f,0f,(i-1)*4f)
                box(trim,w*.27f,.035f,z,.026f,.026f,.068f)
            }
            when(v){
                0->{box(plate,-.17f,-.01f,-.13f,.13f,.045f,.38f,-28f,-8f);box(steel,.16f,.01f,-.17f,.085f,.04f,.24f,33f,19f)}
                1->{box(plate,-.16f,0f,-.19f,.18f,.088f,.35f,-8f,8f);box(plate,.13f,.02f,-.17f,.15f,.081f,.28f,12f,-14f)}
                2->{box(plate,-.18f,0f,-.17f,.13f,.12f,.37f);box(steel,.19f,.02f,-.23f,.09f,.10f,.22f,6f,-12f)}
                else->{box(plate,-.12f,.015f,-.15f,.12f,.065f,.42f,-13f);box(steel,.15f,-.02f,-.20f,.10f,.05f,.31f,15f,13f)}
            }
            box(black,.05f,.03f,.30f,w*.80f,.11f,.28f,13f,19f)
            box(plate,.08f,.09f,.34f,w*.58f,.025f,.22f,17f,27f)
            box(steel,-.24f,.12f,.25f,.12f,.032f,.16f,-33f,-24f)
            box(trim,.20f,-.11f,.14f,.044f,.047f,.11f,48f,19f)
            for(i in 0..2)box(steel,(i-1)*w*.29f,0f,-.43f,.055f,.072f,.10f,0f,4f*i)
        }
        for(p in parts){
            if(p.pieces.isEmpty())continue
            val mesh=b.part(p.name,GL20.GL_TRIANGLES,flags,p.material)
            for(q in p.pieces){
                mesh.setVertexTransform(matrix.idt().translate(q.x,q.y,q.z).rotate(Vector3.Y,q.yaw).rotate(Vector3.Z,q.roll))
                mesh.box(q.w,q.h,q.d)
            }
            mesh.setVertexTransform(matrix.idt())
        }
        return b.end()
    }
}
