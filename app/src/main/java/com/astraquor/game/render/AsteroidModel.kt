package com.astraquor.game.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.Vector3
import kotlin.math.*
import kotlin.random.Random

/** Low-poly irregular rock with individually lit facets and mineral veins.
 * The unit bounding sphere matches the physical radius in the survey model. */
object AsteroidModel{
    fun create(id:Int,mineral:Int,depleted:Boolean):Model{
        val rng=Random(0x415354+id*7919)
        val rings=10;val sides=16
        val phase=rng.nextFloat()*2f*PI.toFloat()
        val north=Vector3(0f,.84f,0f);val south=Vector3(0f,-.79f,0f)
        val points=Array(rings-1){i->
            val theta=PI.toFloat()*(i+1)/rings
            Array(sides){j->
                val phi=2f*PI.toFloat()*j/sides+phase
                val radial=(.83f+.11f*sin(phi*3f+theta*4f)+.07f*cos(theta*7f-phi*5f)+rng.nextFloat()*.12f).coerceIn(.62f,1f)
                Vector3(sin(theta)*cos(phi)*radial,cos(theta)*radial,sin(theta)*sin(phi)*radial)
            }
        }
        val palette=when(mineral){
            0->Color(.42f,.36f,.32f,1f) // iron
            1->Color(.49f,.49f,.47f,1f) // nickel
            2->Color(.32f,.39f,.47f,1f) // cobalt
            3->Color(.55f,.32f,.20f,1f) // copper
            4->Color(.53f,.51f,.45f,1f) // silicate
            else->Color(.39f,.29f,.49f,1f) // astraquor
        }
        val mineralColor=if(depleted)Color(.40f,.39f,.37f,1f) else palette
        val builder=ModelBuilder();builder.begin()
        val material=Material("rock",ColorAttribute.createDiffuse(Color.WHITE))
        val usage=VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal or VertexAttributes.Usage.ColorUnpacked
        val part=builder.part("asteroid",GL20.GL_TRIANGLES,usage.toLong(),material)
        fun triangle(a:Vector3,b:Vector3,c:Vector3){
            var v=b;var w=c
            var normal=v.cpy().sub(a).crs(w.cpy().sub(a))
            if(normal.len2()<1e-8f)return
            if(normal.dot(a.cpy().add(v).add(w))<0f){v=c;w=b;normal=v.cpy().sub(a).crs(w.cpy().sub(a))}
            normal.nor()
            val vein=!depleted&&rng.nextFloat()<.19f
            val factor=if(vein)1.25f+rng.nextFloat()*.35f else .62f+rng.nextFloat()*.38f
            val color=Color((mineralColor.r*factor).coerceAtMost(1f),(mineralColor.g*factor).coerceAtMost(1f),(mineralColor.b*factor).coerceAtMost(1f),1f)
            fun vert(p:Vector3)=MeshPartBuilder.VertexInfo().setPos(p.x,p.y,p.z).setNor(normal.x,normal.y,normal.z).setCol(color)
            part.triangle(vert(a),vert(v),vert(w))
        }
        for(j in 0 until sides){
            val k=(j+1)%sides
            triangle(north,points[0][j],points[0][k])
            for(i in 0 until points.lastIndex){
                triangle(points[i][j],points[i+1][j],points[i][k])
                triangle(points[i][k],points[i+1][j],points[i+1][k])
            }
            triangle(south,points.last()[k],points.last()[j])
        }
        return builder.end()
    }
}
