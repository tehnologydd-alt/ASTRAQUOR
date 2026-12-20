package com.astraquor.game.render

import com.astraquor.game.model.RelicDecoder
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.graphics.g3d.Environment
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.ModelBatch
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import kotlin.math.sin

/** Solid gyroscopic navigation mechanism. Everything fits the existing
 * spherical envelope; parts rotate in sector space, not towards the camera. */
internal class RelicVisual {
    private val attributes=(VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal).toLong()
    private fun metal(r:Float,g:Float,b:Float)=Material(ColorAttribute.createDiffuse(Color(r,g,b,1f)))
    private fun luminous()=Material(ColorAttribute.createDiffuse(Color(.72f,.66f,.41f,1f)),
        ColorAttribute.createEmissive(Color(.28f,.18f,.035f,1f)))
    private val lighting=Environment().apply{
        set(ColorAttribute(ColorAttribute.AmbientLight,.42f,.46f,.55f,1f))
        add(DirectionalLight().set(.85f,.79f,.66f,-.65f,-.5f,-.7f))
        add(DirectionalLight().set(.26f,.42f,.65f,.6f,.6f,.3f))
    }
    private fun ringModel():Model{
        val b=ModelBuilder()
        b.begin()
        // Build each material's mesh part completely before starting another.
        fun part(name:String,material:Material,geometry:(com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder,Int)->Unit){
            val builder=b.part(name,GL20.GL_TRIANGLES,attributes,material)
            for(i in 0 until 12){
                builder.setVertexTransform(Matrix4().setToRotation(Vector3.Y,i*30f).translate(.80f,0f,0f))
                geometry(builder,i)
            }
            builder.setVertexTransform(null)
        }
        part("rib",metal(.18f,.22f,.28f)){mesh,_->mesh.box(0f,0f,0f,.105f,.12f,.39f)}
        part("plates",metal(.44f,.38f,.27f)){mesh,i->
            mesh.box(.035f,0f,0f,.17f,.19f,.30f)
            mesh.box(-.055f,0f,0f,.10f,.14f,.35f)
            if(i%3==0)mesh.box(-.14f,0f,0f,.12f,.18f,.17f)
        }
        part("seams",metal(.11f,.15f,.18f)){mesh,_->
            mesh.box(.123f,0f,0f,.012f,.148f,.245f)
            mesh.box(.03f,.102f,0f,.12f,.014f,.22f)
            mesh.box(.03f,-.102f,0f,.12f,.014f,.22f)
        }
        part("energy",luminous()){mesh,i->
            mesh.box(.130f,0f,0f,.012f,.035f,.18f)
            mesh.box(.03f,.113f,0f,.025f,.012f,.18f)
            mesh.box(.03f,-.113f,0f,.025f,.012f,.18f)
            if(i%3==0)mesh.box(-.21f,0f,0f,.02f,.055f,.09f)
        }
        return b.end()
    }
    private fun cageModel():Model{
        val b=ModelBuilder()
        b.begin()
        fun part(name:String,material:Material,geometry:(com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder)->Unit){
            val builder=b.part(name,GL20.GL_TRIANGLES,attributes,material)
            for(i in 0 until 4){
                builder.setVertexTransform(Matrix4().setToRotation(Vector3.Y,i*90f).translate(.28f,0f,0f))
                geometry(builder)
            }
            builder.setVertexTransform(null)
        }
        part("cage",metal(.25f,.29f,.33f)){it.box(0f,0f,0f,.075f,1.03f,.075f)}
        part("tips",metal(.57f,.46f,.30f)){
            it.box(-.06f,.45f,0f,.18f,.14f,.12f);it.box(-.06f,-.45f,0f,.18f,.14f,.12f)
        }
        part("nodes",luminous()){
            it.box(.042f,.25f,0f,.014f,.17f,.04f);it.box(.042f,-.25f,0f,.014f,.17f,.04f)
        }
        return b.end()
    }
    private val ringMesh=ringModel()
    private val cageMesh=cageModel()
    private val crystalMesh=ModelBuilder().createSphere(.44f,.95f,.44f,6,4,luminous(),attributes)
    private val outer=ModelInstance(ringMesh)
    private val inner=ModelInstance(ringMesh)
    private val cage=ModelInstance(cageMesh)
    private val crystal=ModelInstance(crystalMesh)
    private fun tint(instance:ModelInstance,brightness:Float,recovered:Boolean){
        for(material in instance.materials){
            val color=(material.get(ColorAttribute.Emissive) as? ColorAttribute)?.color?:continue
            if(recovered)color.set(.16f*brightness,.57f*brightness,.47f*brightness,1f)
            else color.set(.88f*brightness,.53f*brightness,.10f*brightness,1f)
        }
    }
    fun draw(batch:ModelBatch,camera:PerspectiveCamera,pos:Vector3,radius:Float,inverse:Quaternion?,time:Float,id:Int,state:RelicDecoder.Visual?){
        val signal=state?.takeIf{it.systemId==id}
        val decoding=signal?.decoding==true
        val recovered=signal?.recovered==true
        val phase=id*37f
        val pulse=.5f+.5f*sin(time*(if(decoding)4.3f else 1.35f)+phase)
        val intensity=if(decoding).45f+.20f*(signal?.progress?:0f)+.34f*pulse else if(recovered).40f+.15f*pulse else .23f+.15f*pulse
        fun place(instance:ModelInstance){
            instance.transform.idt().translate(pos)
            if(inverse!=null)instance.transform.rotate(inverse)
            instance.transform.rotate(Vector3.Z,phase%87f-43f).rotate(Vector3.X,23f+(id%7)*6f)
                .scale(radius,radius,radius)
            tint(instance,intensity,recovered)
        }
        place(outer);outer.transform.rotate(Vector3.Y,time*9f+phase)
        place(inner);inner.transform.rotate(Vector3.Z,73f).rotate(Vector3.Y,-time*15f+phase).scale(.70f,.70f,.70f)
        place(cage);cage.transform.rotate(Vector3.Y,time*4f)
        place(crystal);crystal.transform.rotate(Vector3.Y,-time*19f).scale(1f+.035f*pulse,1f,1f+.035f*pulse)
        tint(crystal,(intensity+.17f).coerceAtMost(1f),recovered)
        batch.begin(camera)
        batch.render(outer,lighting);batch.render(inner,lighting);batch.render(cage,lighting);batch.render(crystal,lighting)
        batch.end()
    }
    fun dispose(){ringMesh.dispose();cageMesh.dispose();crystalMesh.dispose()}
}
