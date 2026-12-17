package com.astraquor.game.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.attributes.DepthTestAttribute
import com.badlogic.gdx.graphics.g3d.attributes.FloatAttribute
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.Vector3
import com.astraquor.game.render.VektarFleet.Surface
import kotlin.math.abs

/** Drone-sized neutral alloy grain. Real panel boundaries and vents are geometry;
 * never tile the carrier's large baked panel/relief atlas over these surfaces. */
object FighterMaterials {
    const val SIZE=512
    private fun hash(x:Int,y:Int):Int {
        var n=(x and 511)*374761393+(y and 511)*668265263
        n=(n xor (n ushr 13))*1274126177
        return (n xor (n ushr 16)) and 255
    }
    fun intensity(x:Int,y:Int):Int{
        val fine=(hash(x,y)-128)/27
        val brush=(hash(x,0)-128)/35
        val wear=if(hash(x,y)>252&&hash(x,y/17)>185)-18 else 0
        val stain=(hash(x/23,y/17)-128)/22
        val scratch=if(hash(x,11)>249&&hash(x,y/21)>180)-16 else 0
        return (235+fine+brush+wear+stain+scratch).coerceIn(196,252)
    }
    fun textured(s:Surface)=!s.emissive&&s !in setOf(Surface.VENT,Surface.ARKON_DARK,Surface.ARKON_NOZZLE_LINER,Surface.ARKON_GLASS)
    fun uv(v:Vector3,n:Vector3):Pair<Float,Float>{
        val x=abs(n.x);val y=abs(n.y);val z=abs(n.z)
        val scale=.36f
        return when{
            y>=x&&y>=z->v.x*scale to v.z*scale
            x>=z->v.z*scale to v.y*scale
            else->v.x*scale to v.y*scale
        }
    }
    fun texture():Texture{
        val p=Pixmap(SIZE,SIZE,Pixmap.Format.RGBA8888)
        try{
            for(y in 0 until SIZE)for(x in 0 until SIZE){
                val n=intensity(x,y)
                p.drawPixel(x,y,(n shl 24) or (n shl 16) or (n shl 8) or 255)
            }
            return Texture(p,true).apply{
                setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.Repeat)
                setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear)
            }
        }finally{p.dispose()}
    }
    private fun rgb(s:Surface)=when(s){
        Surface.PLATE->0x71767d
        Surface.ARKON_GRAPHITE->0x41464c
        Surface.ARKON_DARK->0x25292d
        Surface.ARKON_ORANGE->0xe17b23
        Surface.EDGE->0x92979c
        Surface.ARKON_NOZZLE_METAL->0x6d747a
        Surface.ARKON_GLASS->0x152536
        else->s.rgb
    }
    private fun color(rgb:Int)=Color(((rgb shr 16) and 255)/255f,((rgb shr 8) and 255)/255f,(rgb and 255)/255f,1f)
    fun create(ship:VektarFleet.Ship,grain:Texture):Model{
        val b=ModelBuilder();b.begin()
        for((s,faces) in ship.faces.groupBy{it.surface}){
            val c=color(rgb(s))
            val mat=Material("FIGHTER_"+s.name,ColorAttribute.createDiffuse(c),DepthTestAttribute(GL20.GL_LEQUAL,true),IntAttribute.createCullFace(GL20.GL_NONE))
            val tex=textured(s)
            val normals=HashMap<Vector3,Vector3>()
            if(s==Surface.ARKON_GLASS)for(face in faces)for(v in listOf(face.a,face.b,face.c))normals.getOrPut(v){Vector3()}.add(face.normal())
            if(s.emissive)mat.set(ColorAttribute.createEmissive(c))
            else{
                val spec=when(s){Surface.ARKON_GLASS->.76f;Surface.EDGE,Surface.ARKON_NOZZLE_METAL->.30f;Surface.ARKON_ORANGE->.14f;else->.19f}
                mat.set(ColorAttribute.createSpecular(spec,spec,spec,1f))
                mat.set(FloatAttribute.createShininess(if(s==Surface.ARKON_GLASS)72f else 36f))
            }
            if(tex)mat.set(TextureAttribute.createDiffuse(grain))
            val attrs=VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal or (if(tex)VertexAttributes.Usage.TextureCoordinates else 0)
            for((i,chunk) in faces.chunked(8000).withIndex()){
                val part=b.part(s.name+"_"+i,GL20.GL_TRIANGLES,attrs.toLong(),mat)
                for(f in chunk){
                    val n=f.normal()
                    fun vertex(v:Vector3):MeshPartBuilder.VertexInfo{
                        val avg=normals[v]?.cpy()?.nor()?:n
                        val nn=if(avg.dot(n)>.5f)avg else n
                        return MeshPartBuilder.VertexInfo().setPos(v.x,v.y,v.z).setNor(nn.x,nn.y,nn.z).apply{
                        if(tex){val uv=uv(v,n);setUV(uv.first,uv.second)}
                    }
                    }
                    part.triangle(vertex(f.a),vertex(f.b),vertex(f.c))
                }
            }
        }
        return b.end()
    }
}
