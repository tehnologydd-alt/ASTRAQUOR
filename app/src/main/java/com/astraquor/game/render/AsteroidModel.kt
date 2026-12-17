package com.astraquor.game.render

import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.g3d.Material
import com.badlogic.gdx.graphics.g3d.Model
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute
import com.badlogic.gdx.graphics.g3d.attributes.FloatAttribute
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Seam-free mineral-specific albedo, smooth irregular geometry and fine relief.
 * Physical bounding radius is unchanged. Texture generated once per cached model. */
object AsteroidModel{
    private fun hash(x:Int,y:Int,z:Int,seed:Int):Float{
        var h=x*73856093 xor y*19349663 xor z*83492791 xor seed*1597334677
        h=h xor (h ushr 13);h*=1274126177;h=h xor (h ushr 16)
        return (h and 65535)/65535f
    }
    private fun noise(x:Float,y:Float,z:Float,seed:Int):Float{
        val ix=floor(x).toInt();val iy=floor(y).toInt();val iz=floor(z).toInt()
        fun smooth(a:Float)=a*a*(3-2*a)
        val u=smooth(x-ix);val v=smooth(y-iy);val w=smooth(z-iz)
        fun lerp(a:Float,b:Float,t:Float)=a+(b-a)*t
        fun plane(k:Int)=lerp(lerp(hash(ix,iy,k,seed),hash(ix+1,iy,k,seed),u),lerp(hash(ix,iy+1,k,seed),hash(ix+1,iy+1,k,seed),u),v)
        return lerp(plane(iz),plane(iz+1),w)
    }
    private fun fbm(x:Float,y:Float,z:Float,seed:Int):Float{
        var frequency=1f;var amplitude=.55f;var value=0f
        repeat(5){value+=noise(x*frequency,y*frequency,z*frequency,seed+it*37)*amplitude;frequency*=2.13f;amplitude*=.48f}
        return value
    }
    private fun radial(d:Vector3,id:Int):Float{
        val large=fbm(d.x*2.4f,d.y*2.4f,d.z*2.4f,id+87)
        val cut=noise(d.x*6,d.y*6,d.z*6,id+19)
        return (.76f+.26f*large+.10f*cut).coerceIn(.72f,1f)
    }
    private fun texture(id:Int,mineral:Int,depleted:Boolean):Texture{
        val width=512;val height=256
        val pix=Pixmap(width,height,Pixmap.Format.RGBA8888)
        val base=when(mineral){0->0x49403a;1->0x50565b;2->0x333d4d;3->0x4c3930;4->0x77736a;else->0x39314d}
        val ore=when(mineral){0->0xb86b39;1->0xc7d0d4;2->0x487bc6;3->0xd58b49;4->0xd5d2bc;else->0xa88bfa}
        fun channel(rgb:Int,shift:Int)=(rgb shr shift and 255)/255f
        for(y in 0 until height){
            val theta=PI.toFloat()*y/(height-1)
            for(x in 0 until width){
                val phi=2f*PI.toFloat()*x/(width-1)
                val dx=sin(theta)*cos(phi);val dy=cos(theta);val dz=sin(theta)*sin(phi)
                val n=fbm(dx*7,dy*7,dz*7,id+13)
                val grain=noise(dx*95,dy*95,dz*95,id+321)
                val seam=abs(noise(dx*13+n*2,dy*13,dz*13,id+7)-.5f)
                val vein=if(depleted)0f else ((.105f-seam)/.085f).coerceIn(0f,1f).pow(2)*(.45f+.55f*grain)
                val crack=if(seam<.013f).46f else 1f
                val shade=(.53f+n*.83f+grain*.22f)*crack
                fun c(shift:Int):Int{
                    val a=channel(if(depleted)0x494746 else base,shift)*shade
                    val b=channel(ore,shift)*(.65f+grain*.45f)
                    return ((a+(b-a)*vein).coerceIn(0f,1f)*255).toInt()
                }
                pix.drawPixel(x,y,(c(16) shl 24) or (c(8) shl 16) or (c(0) shl 8) or 255)
            }
        }
        val tex=Texture(pix,true);pix.dispose()
        tex.setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear)
        tex.setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.ClampToEdge)
        return tex
    }
    fun create(id:Int,mineral:Int,depleted:Boolean):Model{
        val tex=texture(id,mineral,depleted)
        val rings=28;val sides=48
        val builder=ModelBuilder();builder.begin()
        val material=Material("rock",ColorAttribute.createDiffuse(Color.WHITE),TextureAttribute.createDiffuse(tex),
            ColorAttribute.createSpecular(if(depleted).08f else .26f,if(depleted).08f else .25f,if(depleted).08f else .27f,1f),FloatAttribute.createShininess(12f))
        val usage=VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal or VertexAttributes.Usage.TextureCoordinates
        val part=builder.part("asteroid",GL20.GL_TRIANGLES,usage.toLong(),material)
        fun point(d:Vector3)=d.cpy().scl(radial(d,id))
        fun direction(theta:Float,phi:Float)=Vector3(sin(theta)*cos(phi),cos(theta),sin(theta)*sin(phi))
        val vertices=Array(rings+1){i->Array(sides+1){j->
            val theta=PI.toFloat()*i/rings;val phi=2f*PI.toFloat()*j/sides
            val d=direction(theta,phi);val pos=point(d)
            val tangent=if(abs(d.y)>.99f)Vector3(1f,0f,0f) else Vector3.Y.cpy().crs(d).nor()
            val bitangent=d.cpy().crs(tangent).nor()
            val e=.008f
            val a=point(d.cpy().mulAdd(tangent,e).nor()).sub(point(d.cpy().mulAdd(tangent,-e).nor()))
            val b=point(d.cpy().mulAdd(bitangent,e).nor()).sub(point(d.cpy().mulAdd(bitangent,-e).nor()))
            val normal=a.crs(b).nor()
            if(normal.dot(d)<0f)normal.scl(-1f)
            normal.lerp(d,.22f).nor()
            MeshPartBuilder.VertexInfo().setPos(pos).setNor(normal).setUV(j.toFloat()/sides,i.toFloat()/rings)
        }}
        // With theta increasing toward south, phi increasing around +Y,
        // this winding faces outward. Degenerate pole triangles omitted.
        for(i in 0 until rings)for(j in 0 until sides){
            val a=vertices[i][j];val b=vertices[i+1][j];val c=vertices[i][j+1];val d=vertices[i+1][j+1]
            if(i>0)part.triangle(a,c,b)
            if(i<rings-1)part.triangle(c,d,b)
        }
        return builder.end().also{it.manageDisposable(tex)}
    }
}
