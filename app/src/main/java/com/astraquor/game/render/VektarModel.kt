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

object VektarModel {
    private fun color(rgb:Int)=Color(((rgb shr 16) and 255)/255f,((rgb shr 8) and 255)/255f,(rgb and 255)/255f,1f)
    fun create(ship:VektarFleet.Ship):Model{
        val builder=ModelBuilder()
        builder.begin()
        for((surface,faces) in ship.faces.groupBy{it.surface}){
            val c=color(surface.rgb)
            val material=Material(ColorAttribute.createDiffuse(c))
            if(surface.emissive)material.set(ColorAttribute.createEmissive(c))
            val part=builder.part(surface.name,GL20.GL_TRIANGLES,
                (VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal).toLong(),material)
            for(face in faces){
                val n=face.normal()
                fun vert(v:Vector3)=MeshPartBuilder.VertexInfo().setPos(v.x,v.y,v.z).setNor(n.x,n.y,n.z)
                part.triangle(vert(face.a),vert(face.b),vert(face.c))
            }
        }
        return builder.end()
    }
}
