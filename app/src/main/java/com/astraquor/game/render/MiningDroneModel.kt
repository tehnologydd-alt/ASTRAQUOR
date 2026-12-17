package com.astraquor.game.render

import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder

/** Industrial uncrewed mining craft. Mesh coordinates in metres; +Z drill nose. */
object MiningDroneModel{
    fun create():Model{
        val b=ModelBuilder();b.begin()
        val attrs=(VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal).toLong()
        fun part(name:String,r:Float,g:Float,blue:Float,lit:Boolean=false)=b.part(name,GL20.GL_TRIANGLES,attrs,
            if(lit)Material(ColorAttribute.createDiffuse(r,g,blue,1f),ColorAttribute.createEmissive(r,g,blue,1f))
            else Material(ColorAttribute.createDiffuse(r,g,blue,1f)))
        val hull=part("hull",.20f,.25f,.30f)
        hull.box(0f,0f,-.5f,5f,3.5f,8f)
        hull.box(0f,-.5f,3.5f,3f,2.4f,3f)
        for(side in listOf(-1f,1f)){
            hull.box(side*3.25f,0f,-1f,1.8f,2.7f,6.5f)
            hull.box(side*2.6f,-1.8f,1.2f,1.2f,1f,2.6f)
        }
        val armor=part("armor",.88f,.42f,.09f)
        armor.box(0f,1.9f,-1.1f,4.4f,.45f,5.6f)
        for(side in listOf(-1f,1f))armor.box(side*4.05f,0f,-.6f,.35f,2.2f,4.8f)
        val drill=part("drill",.68f,.72f,.75f)
        drill.box(0f,0f,5f,1.9f,1.9f,2.2f)
        drill.box(0f,0f,6.1f,1.2f,1.2f,1.3f)
        drill.box(0f,0f,6.85f,.5f,.5f,.5f)
        val lamps=part("lamps",.15f,.8f,1f,true)
        for(side in listOf(-1f,1f)){
            lamps.box(side*3.25f,0f,-4.35f,1.1f,1.1f,.18f)
            lamps.box(side*1.5f,.65f,4.45f,.6f,.5f,.2f)
        }
        val steel=part("metal",.42f,.50f,.56f)
        val inset=part("inset",.065f,.09f,.12f)
        for(side in listOf(-1f,1f)){
            steel.box(side*3.25f,0f,-4.4f,1.6f,1.5f,.35f)
            inset.box(side*3.25f,0f,-4.62f,1.22f,1.15f,.18f)
            for(k in 0..4)steel.box(side*3.25f,1.45f,-3.1f+k*.82f,1.35f,.14f,.30f)
            steel.box(side*2.3f,-1.6f,2.8f,.85f,.8f,2.5f)
            armor.box(side*2.5f,.1f,2.45f,.55f,2.3f,1.1f)
        }
        lamps.box(-3.25f,0f,-4.74f,.92f,.86f,.12f)
        lamps.box(3.25f,0f,-4.74f,.92f,.86f,.12f)
        inset.box(0f,2.14f,-.9f,2.3f,.10f,3.4f)
        for(k in 0..3)steel.box(0f,2.23f,-2.1f+k*.8f,2.1f,.12f,.22f)
        val warning=part("warning",1f,.55f,.1f,true)
        warning.box(0f,2.2f,-1f,.7f,.25f,.7f)
        return b.end()
    }
}
