package com.astraquor.game.render

import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder

object DerelictModel {
    fun create(archive:Boolean):Model {
        val builder=ModelBuilder()
        builder.begin()
        val flags=(VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal).toLong()
        fun box(name:String,x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,shade:Float){
            val material=Material(ColorAttribute.createDiffuse(shade,shade*.94f,shade*.87f,1f))
            builder.part(name,GL20.GL_TRIANGLES,flags,material).box(x,y,z,w,h,d)
        }
        if(archive){
            box("core",0f,0f,0f,18f,16f,34f,.28f)
            for(i in -2..2)box("rib$i",0f,0f,i*6f,23f,20f,1.5f,.42f)
            box("arm",-18f,0f,0f,22f,4f,5f,.22f)
            box("panel",-26f,0f,0f,9f,1f,18f,.15f)
            box("brokenArm",13f,2f,0f,8f,4f,5f,.19f)
            box("archive",0f,10f,-5f,8f,5f,10f,.34f)
        }else{
            box("hull",0f,0f,-5f,12f,8f,26f,.24f)
            box("brokenNose",2f,1f,12f,8f,5f,7f,.18f)
            box("wing",-10f,0f,-4f,12f,2f,12f,.31f)
            box("engine",5f,-2f,-19f,5f,5f,8f,.14f)
            box("fragment",15f,3f,5f,6f,3f,9f,.21f)
            box("beacon",0f,6f,-4f,3f,5f,3f,.43f)
        }
        return builder.end()
    }
}
