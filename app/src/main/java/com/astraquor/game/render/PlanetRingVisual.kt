package com.astraquor.game.render

import com.astraquor.game.model.*
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.g3d.*
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Four reusable smooth-shaded ice/rock models and a fixed instance pool. The local
 * layer uses the ordinary flight camera, so nearby chunks have real parallax
 * and depth against M7, stations, NPC ships and one another. */
internal class PlanetRingVisual {
    private val field=PlanetRingField.Local()
    private val models=ArrayList<Model>(4)
    private val instances=Array(4){ArrayList<ModelInstance>()}
    private val batch=ModelBatch()
    private val sun=DirectionalLight().set(1f,.94f,.86f,-1f,-.3f,0f)
    private val light=Environment().apply{
        set(ColorAttribute(ColorAttribute.AmbientLight,.28f,.30f,.35f,1f));add(sun)
    }
    private val pos=Vector3()
    private val counts=IntArray(4)
    private fun make(variant:Int):Model {
        val tones=arrayOf(Color(.60f,.69f,.75f,1f),Color(.40f,.43f,.46f,1f),Color(.72f,.76f,.79f,1f),Color(.49f,.43f,.36f,1f))
        val builder=ModelBuilder();builder.begin()
        val part=builder.part("ring-rock",GL20.GL_TRIANGLES,
            (VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal or VertexAttributes.Usage.ColorUnpacked).toLong(),
            Material(ColorAttribute.createDiffuse(tones[variant])))
        val rows=16;val sides=24
        fun direction(i:Int,j:Int):Vector3{
            val theta=PI.toFloat()*i/rows;val phi=2f*PI.toFloat()*j/sides
            return Vector3(sin(theta)*cos(phi),cos(theta),sin(theta)*sin(phi))
        }
        fun point(d:Vector3)=d.cpy().scl(AsteroidModel.radial(d,800+variant))
        val vertices=Array(rows+1){i->Array(sides+1){j->
            val d=direction(i,j)
            val tangent=if(abs(d.y)>.99f)Vector3.X.cpy() else Vector3.Y.cpy().crs(d).nor()
            val u=tangent.mulAdd(d,-tangent.dot(d)).nor()
            val w=d.cpy().crs(u).nor()
            fun derivative(t:Vector3)=point(d.cpy().mulAdd(t,.008f).nor()).sub(point(d.cpy().mulAdd(t,-.008f).nor()))
            val n=derivative(u).crs(derivative(w)).nor()
            if(n.dot(d)<0f)n.scl(-1f)
            n.lerp(d,.22f).nor()
            val shade=(.91f+.09f*sin(d.x*14f+d.y*8f+d.z*11f)*sin(d.z*16f-d.y*7f)).coerceIn(.78f,1f)
            MeshPartBuilder.VertexInfo().setPos(point(d)).setNor(n).setCol(shade,shade,shade,1f)
        }}
        for(i in 0 until rows)for(j in 0 until sides){
            val a=vertices[i][j];val b=vertices[i+1][j];val c=vertices[i][j+1];val d=vertices[i+1][j+1]
            if(i>0)part.triangle(a,c,b)
            if(i<rows-1)part.triangle(c,d,b)
        }
        return builder.end()
    }
    fun draw(cam:PerspectiveCamera,system:GalaxySystem,pose:FlightMotion.Pose,local:Boolean){
        val rocks=field.sample(system,TrafficPoint(pose.x,pose.y,pose.z))
        if(rocks.isEmpty())return
        if(models.isEmpty())repeat(4){models.add(make(it))}
        val inverse=if(local)pose.rotation().conjugate() else null
        val unit=ShipScale.sceneMetresPerUnit
        system.objects.filter{it.kind.stellar}.minByOrNull{it.body.distance(pose)}?.body?.let{star->
            sun.direction.set((pose.x-star.x).toFloat(),(pose.y-star.y).toFloat(),(pose.z-star.z).toFloat()).nor()
            inverse?.transform(sun.direction)
        }
        batch.begin(cam)
        counts.fill(0)
        for(r in rocks){
            pos.set(((r.centre.x-pose.x)/unit).toFloat(),((r.centre.y-pose.y)/unit).toFloat(),((r.centre.z-pose.z)/unit).toFloat())
            inverse?.transform(pos)
            val radius=(r.radius/unit).toFloat()
            if(!cam.frustum.sphereInFrustum(pos,radius))continue
            val pool=instances[r.variant]
            val i=counts[r.variant]++
            val instance=if(i>=pool.size)ModelInstance(models[r.variant]).also{pool.add(it)} else pool[i]
            instance.transform.idt().translate(pos)
            if(inverse!=null)instance.transform.rotate(inverse)
            instance.transform.rotate(Vector3.Y,r.angle).rotate(Vector3.X,r.angle*.37f).scale(radius,radius,radius)
            batch.render(instance,light)
        }
        batch.end()
    }
    fun dispose(){batch.dispose();models.forEach{it.dispose()};models.clear();instances.forEach{it.clear()};field.clear()}
}
