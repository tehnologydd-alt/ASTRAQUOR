package com.astraquor.game.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.attributes.DepthTestAttribute
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import kotlin.math.*

/** Low-cost additive exhaust: four intersecting tapered planes with vertex
 * alpha falloff. The ship occludes the plume through depth testing. */
object VektarExhaust {
    fun length(speed:Int,phase:Float):Float{
        val thrust=speed.coerceIn(0,900)/900f
        return (.15f+thrust*1.05f)*(1f+.07f*sin(phase))
    }
    fun create():Model{
        val b=ModelBuilder()
        b.begin()
        val material=Material("EXHAUST",ColorAttribute.createDiffuse(Color.WHITE),
            BlendingAttribute(GL20.GL_SRC_ALPHA,GL20.GL_ONE,.75f),
            DepthTestAttribute(GL20.GL_LEQUAL,false),
            IntAttribute.createCullFace(GL20.GL_NONE))
        val part=b.part("plume",GL20.GL_TRIANGLES,
            (VertexAttributes.Usage.Position or VertexAttributes.Usage.ColorUnpacked).toLong(),material)
        val zs=floatArrayOf(0f,-.18f,-.52f,-1f)
        val radii=floatArrayOf(.94f,.85f,.48f,.015f)
        val alphas=floatArrayOf(.72f,.54f,.20f,0f)
        for(i in 0..3){
            val a=i*PI.toFloat()/4f;val dx=cos(a);val dy=sin(a)
            fun vertex(row:Int,col:Int):MeshPartBuilder.VertexInfo{
                val lateral=col.toFloat()*radii[row]
                val core=col==0
                val color=if(core)Color(1f,.64f,.42f,alphas[row])
                    else Color(1f,.075f,.035f,0f)
                return MeshPartBuilder.VertexInfo().setPos(dx*lateral,dy*lateral,zs[row]).setCol(color)
            }
            for(row in 0..2)for(col in -1..0){
                part.triangle(vertex(row,col),vertex(row,col+1),vertex(row+1,col+1))
                part.triangle(vertex(row,col),vertex(row+1,col+1),vertex(row+1,col))
            }
        }
        return b.end()
    }
}
