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

/** Fractured, asymmetric asteroid geometry. All surfaces fit the original
 * collision sphere. Mineral maps are shared across rocks and detail levels. */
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
        val n=noise(x,y,z,seed)
        val m=noise(x*2.13f,y*2.13f,z*2.13f,seed+37)
        val f=noise(x*4.53f,y*4.53f,z*4.53f,seed+74)
        return .57f*n+.28f*m+.15f*f
    }
    private data class Cut(val n:Vector3,val offset:Float)
    private data class Shape(val ax:Float,val ay:Float,val az:Float,val cuts:List<Cut>,val hollow:Vector3)
    private val shapes=mutableMapOf<Int,Shape>()
    private fun shape(id:Int)=shapes.getOrPut(id){
        val axes=when(id%4){
            0->floatArrayOf(.98f,.57f,.76f)
            1->floatArrayOf(.59f,.91f,.98f)
            2->floatArrayOf(.90f,.49f,.98f)
            else->floatArrayOf(.93f,.78f,.66f)
        }
        val cuts=(0 until 9).map{k->
            val y=1f-2f*(k+.5f)/9
            val phi=k*2.3999632f+id*.71f
            val r=sqrt(1-y*y)
            val n=Vector3(cos(phi)*r,y,sin(phi)*r)
            Cut(n,.64f+hash(id,k,4,39)*.27f)
        }
        val hollow=Vector3(.65f-hash(id,3,2,37),.45f-hash(id,9,2,37),.60f-hash(id,5,3,37)).nor()
        Shape(axes[0],axes[1],axes[2],cuts,hollow)
    }
    fun radial(d:Vector3,id:Int):Float{
        val s=shape(id)
        val x=d.x;val y=d.y;val z=d.z
        var r=1f/sqrt(x*x/(s.ax*s.ax)+y*y/(s.ay*s.ay)+z*z/(s.az*s.az)).coerceAtLeast(.001f)
        // Large broken faces with a rounded transition; no high-frequency
        // displacement. Fine cracks and grains belong in the material.
        for(c in s.cuts){
            val q=d.dot(c.n)
            if(q>.08f){
                val cut=c.offset/q
                val h=(.08f-abs(r-cut)).coerceAtLeast(0f)/.08f
                r=min(r,cut)-h*h*.02f
            }
        }
        val broad=noise(x*2.5f,y*2.5f,z*2.5f,id+87)
        val chips=noise(x*5f,y*5f,z*5f,id+19)
        val hollow=((d.dot(s.hollow)-.70f)/.30f).coerceIn(0f,1f)
        r=r*(.92f+.17f*broad+.045f*chips)-.09f*hollow*hollow
        return r.coerceIn(.29f,1f)
    }

    data class Maps(val diffuse:Texture,val specular:Texture){
        fun dispose(){diffuse.dispose();specular.dispose()}
    }
    // The rock is matte; only the strongest mineral patches have a faint
    // reflection. Keep the baked highlights bounded as well as the live shader.
    internal fun mineralGloss(mineral:Int,depleted:Boolean,ore:Float):Float{
        if(depleted)return 0f
        val peak=when(mineral){0->.055f;1->.075f;2->.06f;3->.065f;4->.04f;else->.07f}
        val local=((ore-.58f)/.42f).coerceIn(0f,1f)
        return .002f+peak*local*local
    }
    internal fun reliefLighting(du:Float,dv:Float):Float=(1f+du*.85f-dv*1.1f).coerceIn(.78f,1.15f)
    /** 1024x512 spherical material atlas. Shared by mineral; seam-free sampling
     * in 3D, baked microrelief, reflective ore separated from matte rock. */
    fun createMaps(mineral:Int,depleted:Boolean):Maps{
        val w=1024;val h=512
        val seed=if(depleted)931 else 771+mineral*71
        val base=if(depleted)0x3c3936 else when(mineral){0->0x34302d;1->0x343c42;2->0x252b38;3->0x392c27;4->0x55544c;else->0x28243a}
        val ore=when(mineral){0->0xc17640;1->0x88929a;2->0x377bde;3->0xe89a53;4->0xd6cfb8;else->0xbda0ff}
        val relief=FloatArray(w*h)
        val metal=FloatArray(w*h)
        val shade=FloatArray(w*h)
        val cs=FloatArray(w){cos(2*PI.toFloat()*it/(w-1))}
        val sn=FloatArray(w){sin(2*PI.toFloat()*it/(w-1))}
        for(j in 0 until h){
            val t=PI.toFloat()*j/(h-1)
            val sy=cos(t);val sr=sin(t)
            for(i in 0 until w){
                val x=cs[i]*sr;val y=sy;val z=sn[i]*sr
                val coarse=fbm(x*5f,y*5f,z*5f,seed)
                val strata=noise(x*9f+coarse*2.8f,y*18f+coarse,z*9f,seed+19)
                val seam=abs(strata-.5f)
                val fracture=noise(x*26f+coarse*3,y*26f,z*26f,seed+47)
                val grit=noise(x*137f,y*137f,z*137f,seed+83)
                val ridge=1f-abs(fracture*2-1)
                val crack=(1f-seam/.022f).coerceIn(0f,1f)
                val veins=if(depleted)0f else ((.125f-seam)/.105f).coerceIn(0f,1f).pow(1.5f)*(.45f+.55f*coarse)
                val clusters=if(depleted)0f else ((coarse-.62f)*4.4f).coerceIn(0f,1f)*(.30f+.70f*fracture)
                val k=j*w+i
                metal[k]=(max(veins,clusters)*.72f).coerceIn(0f,1f)
                relief[k]=coarse*.47f+ridge*.065f+grit*.035f+metal[k]*.08f-crack*.13f
                shade[k]=(.42f+.65f*coarse+.23f*grit)*(1f-crack*.66f)
            }
        }
        val diffuse=Pixmap(w,h,Pixmap.Format.RGBA8888)
        val spec=Pixmap(w,h,Pixmap.Format.RGBA8888)
        fun channel(rgb:Int,shift:Int)=((rgb shr shift) and 255)/255f
        fun at(x:Int,y:Int)=relief[y.coerceIn(0,h-1)*w+((x%(w-1)+(w-1))%(w-1))]
        for(j in 0 until h)for(i in 0 until w){
            val k=j*w+i;val m=metal[k]
            // Directional baked relief gives sharp mineral flake edges even
            // when the mobile renderer uses only its standard diffuse shader.
            val du=at(i+1,j)-at(i-1,j);val dv=at(i,j+1)-at(i,j-1)
            val light=reliefLighting(du,dv)
            val glint=(max(0f,du-dv)*1.6f).coerceIn(0f,.035f)*mineralGloss(mineral,depleted,m)
            fun c(shift:Int):Int{
                val stone=channel(base,shift)*shade[k]
                val mineralColor=channel(ore,shift)*(.65f+shade[k]*.6f)
                return (((stone+(mineralColor-stone)*m)*light+glint).coerceIn(0f,1f)*255).toInt()
            }
            diffuse.drawPixel(i,j,(c(16) shl 24) or (c(8) shl 16) or (c(0) shl 8) or 255)
            val gloss=(mineralGloss(mineral,depleted,m)*255).toInt().coerceIn(0,255)
            spec.drawPixel(i,j,(gloss shl 24) or (gloss shl 16) or (gloss shl 8) or 255)
        }
        fun upload(p:Pixmap):Texture{
            val t=Texture(p,true);p.dispose()
            t.setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear)
            t.setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.ClampToEdge)
            return t
        }
        return Maps(upload(diffuse),upload(spec))
    }
    // Three broad excavations, with actual recessed geometry rather than
    // dark decals floating above the rock. The original asteroid shape is unchanged.
    private val tunnelDirections=listOf(Vector3(0f,.08f,1f).nor(),
        Vector3(-.90f,.12f,-.45f).nor(),Vector3(.83f,-.08f,-.55f).nor())
    private fun tunnelAlignment(d:Vector3)=tunnelDirections.maxOf{d.dot(it)}
    internal fun baseRadial(d:Vector3,id:Int):Float{
        val t=((tunnelAlignment(d)-.94f)/.045f).coerceIn(0f,1f)
        return radial(d,id)*(1f-.54f*t*t*(3f-2f*t))
    }
    fun create(id:Int,mineral:Int,depleted:Boolean,maps:Maps,near:Boolean,pirateBase:Boolean=false):Model{
        val rings=if(near)36 else 20;val sides=if(near)64 else 32
        val builder=ModelBuilder();builder.begin()
        val material=Material("ore",ColorAttribute.createDiffuse(Color.WHITE),TextureAttribute.createDiffuse(maps.diffuse),
            TextureAttribute.createSpecular(maps.specular),ColorAttribute.createSpecular(.075f,.075f,.075f,1f),FloatAttribute.createShininess(if(mineral==4||depleted)6f else 9f))
        val usage=VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal or VertexAttributes.Usage.TextureCoordinates
        val parts=if(pirateBase)listOf("asteroid" to material,
            "excavated_tunnels" to Material("tunnel",ColorAttribute.createDiffuse(.035f,.030f,.027f,1f)),
            "reinforced_mouths" to Material("reinforcement",ColorAttribute.createDiffuse(.17f,.15f,.13f,1f)))
            else listOf("asteroid" to material)
        fun point(d:Vector3)=d.cpy().scl(if(pirateBase)baseRadial(d,id) else radial(d,id))
        fun direction(theta:Float,phi:Float)=Vector3(sin(theta)*cos(phi),cos(theta),sin(theta)*sin(phi))
        val vertices=Array(rings+1){i->Array(sides+1){j->
            val d=direction(PI.toFloat()*i/rings,2f*PI.toFloat()*j/sides)
            val pos=point(d)
            val tangent=if(abs(d.y)>.99f)Vector3(1f,0f,0f) else Vector3.Y.cpy().crs(d).nor()
            val bitangent=d.cpy().crs(tangent).nor()
            val e=.045f
            val a=point(d.cpy().mulAdd(tangent,e).nor()).sub(point(d.cpy().mulAdd(tangent,-e).nor()))
            val b=point(d.cpy().mulAdd(bitangent,e).nor()).sub(point(d.cpy().mulAdd(bitangent,-e).nor()))
            val normal=a.crs(b).nor()
            if(normal.dot(d)<0f)normal.scl(-1f)
            if(normal.len2()<.001f)normal.set(d)
            normal.lerp(d,.20f).nor()
            MeshPartBuilder.VertexInfo().setPos(pos).setNor(normal).setUV(j.toFloat()/sides,i.toFloat()/rings)
        }}
        for((index,entry) in parts.withIndex()){
            val part=builder.part(entry.first,GL20.GL_TRIANGLES,usage.toLong(),entry.second)
            for(i in 0 until rings)for(j in 0 until sides){
                val face=if(pirateBase){
                    val alignment=tunnelAlignment(direction(PI.toFloat()*(i+.5f)/rings,2f*PI.toFloat()*(j+.5f)/sides))
                    when{alignment>.974f->1;alignment>.945f->2;else->0}
                }else 0
                if(face!=index)continue
                val a=vertices[i][j];val b=vertices[i+1][j];val c=vertices[i][j+1];val d=vertices[i+1][j+1]
                if(i>0)part.triangle(a,c,b)
                if(i<rings-1)part.triangle(c,d,b)
            }
        }
        // Scene owns and releases the shared textures, not each mesh.
        return builder.end()
    }
}
