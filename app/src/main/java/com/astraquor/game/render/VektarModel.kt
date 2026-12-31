package com.astraquor.game.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.attributes.FloatAttribute
import com.badlogic.gdx.graphics.g3d.attributes.DepthTestAttribute
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.Vector3

object VektarModel {
    private fun color(rgb:Int)=Color(((rgb shr 16) and 255)/255f,((rgb shr 8) and 255)/255f,(rgb and 255)/255f,1f)
    fun createMetalTexture():Texture{
        val pix=Pixmap(VektarMetal.SIZE,VektarMetal.SIZE,Pixmap.Format.RGBA8888)
        try{
            for(y in 0 until VektarMetal.SIZE)for(x in 0 until VektarMetal.SIZE){
                val n=VektarMetal.intensity(x,y)
                pix.drawPixel(x,y,(n shl 24) or (n shl 16) or (n shl 8) or 255)
            }
            return Texture(pix,true).apply{
                setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.Repeat)
                setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear)
            }
        }finally{pix.dispose()}
    }
    fun createSiranTexture():Texture{
        val pix=Pixmap(SiranArmor.SIZE,SiranArmor.SIZE,Pixmap.Format.RGBA8888)
        try{
            pix.setBlending(Pixmap.Blending.None)
            SiranArmor.pixels.forEachIndexed{i,c->
                pix.drawPixel(i%SiranArmor.SIZE,i/SiranArmor.SIZE,(c shl 8) or (c ushr 24))
            }
            return Texture(pix,true).apply{
                setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.Repeat)
                setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear)
            }
        }finally{pix.dispose()}
    }
    fun createTargonTexture():Texture{
        val pix=Pixmap(TargonArmor.SIZE,TargonArmor.SIZE,Pixmap.Format.RGBA8888)
        try{
            pix.setBlending(Pixmap.Blending.None)
            TargonArmor.pixels.forEachIndexed{i,c->pix.drawPixel(i%TargonArmor.SIZE,i/TargonArmor.SIZE,(c shl 8) or (c ushr 24))}
            return Texture(pix,true).apply{
                setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.Repeat)
                setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear)
            }
        }finally{pix.dispose()}
    }
    fun createEliorTexture():Texture{
        val pix=Pixmap(EliorArmor.SIZE,EliorArmor.SIZE,Pixmap.Format.RGBA8888)
        try{
            pix.setBlending(Pixmap.Blending.None)
            EliorArmor.pixels.forEachIndexed{i,c->pix.drawPixel(i%EliorArmor.SIZE,i/EliorArmor.SIZE,(c shl 8) or (c ushr 24))}
            return Texture(pix,true).apply{
                setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.Repeat)
                setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear)
            }
        }finally{pix.dispose()}
    }
    fun createArkonTexture():Texture{
        val pix=Pixmap(ArkonArmor.SIZE,ArkonArmor.SIZE,Pixmap.Format.RGBA8888)
        try{
            pix.setBlending(Pixmap.Blending.None)
            ArkonArmor.pixels.forEachIndexed{i,c->pix.drawPixel(i%ArkonArmor.SIZE,i/ArkonArmor.SIZE,(c shl 8) or (c ushr 24))}
            return Texture(pix,true).apply{
                setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.Repeat)
                setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear)
            }
        }finally{pix.dispose()}
    }
    fun createExpeditionTexture():Texture{
        val pix=Pixmap(ArkonExpedition.WIDTH,ArkonExpedition.HEIGHT,Pixmap.Format.RGBA8888)
        try{
            pix.setBlending(Pixmap.Blending.None)
            ArkonExpedition.pixels.forEachIndexed{i,value->pix.drawPixel(i%ArkonExpedition.WIDTH,i/ArkonExpedition.WIDTH,(value shl 8) or (value ushr 24))}
            return Texture(pix,true).apply{
                setWrap(Texture.TextureWrap.ClampToEdge,Texture.TextureWrap.ClampToEdge)
                setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear)
            }
        }finally{pix.dispose()}
    }
    fun createCivilianTexture(style:Int):Texture{
        val pix=Pixmap(CivilianArmor.SIZE,CivilianArmor.SIZE,Pixmap.Format.RGBA8888)
        try{
            pix.setBlending(Pixmap.Blending.None)
            CivilianArmor.pixels(style).forEachIndexed{i,c->pix.drawPixel(i%CivilianArmor.SIZE,i/CivilianArmor.SIZE,(c shl 8) or (c ushr 24))}
            return Texture(pix,true).apply{
                setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.Repeat)
                setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear)
            }
        }finally{pix.dispose()}
    }
    fun create(ship:VektarFleet.Ship,metal:Texture,siranArt:Texture?=null,targonArt:Texture?=null,eliorArt:Texture?=null,arkonArt:Texture?=null,civilianArt:Texture?=null,expeditionArt:Texture?=null):Model{
        val builder=ModelBuilder()
        builder.begin()
        for((surface,faces) in ship.faces.groupBy{it.surface}){
            val c=color(surface.rgb)
            val smooth=CivilianArmor.smooth(surface)||surface in setOf(VektarFleet.Surface.ELIOR_HULL,VektarFleet.Surface.ELIOR_PLATE,
                VektarFleet.Surface.ELIOR_DARK,VektarFleet.Surface.ELIOR_GLASS)
            data class Key(val x:Int,val y:Int,val z:Int)
            fun key(v:Vector3)=Key(kotlin.math.round(v.x*100000f).toInt(),kotlin.math.round(v.y*100000f).toInt(),kotlin.math.round(v.z*100000f).toInt())
            val normals=HashMap<Key,Vector3>()
            if(smooth)for(face in faces){
                val n=face.normal()
                for(v in listOf(face.a,face.b,face.c))normals.getOrPut(key(v)){Vector3()}.add(n)
            }
            val civil=civilianArt!=null&&CivilianArmor.applies(surface)
            val art=siranArt!=null&&SiranArmor.applies(surface)
            val targon=targonArt!=null&&TargonArmor.applies(surface)
            val elior=eliorArt!=null&&EliorArmor.applies(surface)
            val expedition=expeditionArt!=null&&ArkonExpedition.decal(surface)
            val arkon=expedition||arkonArt!=null&&ArkonArmor.applies(surface)
            val material=Material(if(civil)"CIV_ART_"+surface.name else if(art)"SIRAN_ART_"+surface.name else if(targon)"TARGON_ART_"+surface.name else if(elior)"ELIOR_ART_"+surface.name else if(arkon)"ARKON_ART_"+surface.name else surface.name,ColorAttribute.createDiffuse(c),
                DepthTestAttribute(GL20.GL_LEQUAL,true),IntAttribute.createCullFace(GL20.GL_NONE))
            if(surface.emissive)material.set(ColorAttribute.createEmissive(c))
            else {
                // Mobile-friendly Blinn-Phong highlights, not a PBR material.
                val strength=when(surface){
                    VektarFleet.Surface.PLATE,VektarFleet.Surface.PLATE_ALT->.66f
                    VektarFleet.Surface.GLASS->.82f
                    VektarFleet.Surface.RED,VektarFleet.Surface.RED_ALT->.39f
                    VektarFleet.Surface.HULL,VektarFleet.Surface.HATCH->.48f
                    VektarFleet.Surface.FASTENER->.72f
                    VektarFleet.Surface.EDGE->.95f
                    VektarFleet.Surface.NOZZLE_RIM->.76f
                    VektarFleet.Surface.SIDE_DARK->.30f
                    else->if(civil).58f else .19f
                }
                material.set(ColorAttribute.createSpecular(strength,strength,strength,1f))
                material.set(FloatAttribute.createShininess(when(surface){VektarFleet.Surface.GLASS->64f;VektarFleet.Surface.EDGE->54f;else->28f}))
            }
            val textured=VektarMetal.applies(surface)||elior||arkon||civil
            if(textured)material.set(TextureAttribute.createDiffuse(if(civil)civilianArt!! else if(art)siranArt!! else if(targon)targonArt!! else if(elior)eliorArt!! else if(expedition)expeditionArt!! else if(arkon)arkonArt!! else metal))
            val usage=VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal or (if(textured)VertexAttributes.Usage.TextureCoordinates else 0)
            for((chunkIndex,chunk) in faces.chunked(8000).withIndex()){
            val part=builder.part(surface.name+"_"+chunkIndex,GL20.GL_TRIANGLES,usage.toLong(),material)
            for(face in chunk){
                val n=face.normal()
                fun vert(v:Vector3):MeshPartBuilder.VertexInfo{
                    val avg=if(smooth)normals[key(v)]?.cpy()?.nor()?:n else n
                    val nn=if(avg.dot(n)>.5f)avg else n
                    return MeshPartBuilder.VertexInfo().setPos(v.x,v.y,v.z).setNor(nn.x,nn.y,nn.z).apply{
                    if(textured){val uv=if(expedition)ArkonExpedition.uv(surface,v.x,v.y,v.z)else VektarMetal.uv(v,n);setUV(uv.u,uv.v)}
                    }
                }
                part.triangle(vert(face.a),vert(face.b),vert(face.c))
            }
            }
        }
        return builder.end()
    }
}
