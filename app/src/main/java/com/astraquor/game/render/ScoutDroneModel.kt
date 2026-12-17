package com.astraquor.game.render

import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder

/** M7 unmanned scout, metres, +Z nose. No cockpit or weapon meshes. */
object ScoutDroneModel {
    fun create():Model {
        val b=ModelBuilder();b.begin()
        val attrs=(VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal).toLong()
        fun part(name:String,r:Float,g:Float,blue:Float,lit:Boolean=false)=b.part(name,GL20.GL_TRIANGLES,attrs,
            if(lit)Material(ColorAttribute.createDiffuse(r,g,blue,1f),ColorAttribute.createEmissive(r,g,blue,1f))
            else Material(ColorAttribute.createDiffuse(r,g,blue,1f)))
        val hull=part("graphite",.16f,.20f,.25f)
        hull.box(0f,0f,-.6f,3.8f,1.65f,7.2f)
        hull.box(0f,-.10f,3.4f,2.6f,1.35f,2.3f)
        hull.box(0f,-.12f,4.75f,1.8f,1.1f,1.3f)
        val plate=part("steel",.42f,.48f,.54f)
        // Segmented low-profile armour and tapered shoulder plates.
        plate.box(0f,.88f,-.5f,3.5f,.26f,5.7f)
        plate.box(0f,.65f,3.15f,2.35f,.22f,1.8f)
        val orange=part("orange",.83f,.32f,.055f)
        val dark=part("recess",.055f,.075f,.10f)
        val blue=part("sensor",.12f,.68f,1f,true)
        for(s in listOf(-1f,1f)){
            hull.box(s*2.65f,0f,-2.0f,1.75f,1.65f,5.8f)
            plate.box(s*2.75f,.9f,-2f,1.5f,.2f,4.8f)
            hull.box(s*2.65f,-.1f,.85f,2.7f,.55f,2.25f)
            plate.box(s*3.1f,.28f,.7f,1.8f,.22f,1.7f)
            orange.box(s*2.18f,.99f,-.8f,.5f,.16f,2.5f)
            orange.box(s*3.8f,.23f,.65f,.27f,.26f,1.5f)
            dark.box(s*2.65f,0f,-4.96f,1.4f,1.36f,.22f)
            blue.box(s*2.65f,0f,-5.1f,1.05f,1.05f,.12f)
            blue.box(s*1.93f,0f,1.3f,.10f,.25f,1.6f)
            for(i in 0..3)dark.box(s*2.65f,1.02f,-3.8f+i*.55f,1.1f,.06f,.16f)
        }
        dark.box(0f,.05f,5.45f,1.48f,.85f,.3f)
        // Raised optical aperture, mounted at the nose rather than a cockpit.
        blue.box(0f,.05f,5.65f,.65f,.65f,.16f)
        blue.box(-.55f,.05f,5.62f,.20f,.30f,.12f)
        blue.box(.55f,.05f,5.62f,.20f,.30f,.12f)
        dark.box(0f,1.04f,-2.0f,1.25f,.18f,1.8f)
        orange.box(0f,.77f,4.65f,1.05f,.10f,.45f)
        val white=part("white marking",.92f,.94f,.96f)
        white.box(0f,1.04f,.45f,.17f,.03f,1.15f)
        white.box(-.34f,1.04f,.17f,.45f,.03f,.15f)
        white.box(.34f,1.04f,.17f,.45f,.03f,.15f)
        return b.end()
    }
}
