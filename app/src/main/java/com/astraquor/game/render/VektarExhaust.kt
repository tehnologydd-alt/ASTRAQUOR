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
        return (.10f+thrust*1.28f)*(1f+.055f*sin(phase))
    }
    fun width(speed:Int)=.95f+.34f*speed.coerceIn(0,900)/900f
    /** The unique jump drive changes only its visual palette, not thrust geometry. */
    private val spectrum=intArrayOf(0x50dfff,0x9690ff,0xde91ff,0xffc07b,0x74f7df)
    internal fun horizonColor(distance:Float,hot:Float,plane:Int,row:Int,alpha:Float):Color{
        val rgb=spectrum[(plane+row.coerceAtLeast(0)/2)%spectrum.size]
        val r=((rgb shr 16)and 255)/255f;val g=((rgb shr 8)and 255)/255f;val b=(rgb and 255)/255f
        val edge=(distance*1.15f).coerceIn(0f,1f)*(1f-hot*.65f)
        return Color(1f+(r-1f)*edge,1f+(g-1f)*edge,1f+(b-1f)*edge,alpha)
    }
    fun create(blue:Boolean=false,amber:Boolean=false,violet:Boolean=false,tint:Color?=null,orangeCore:Boolean=false,prismatic:Boolean=false):Model{
        val b=ModelBuilder()
        b.begin()
        val material=Material("EXHAUST",ColorAttribute.createDiffuse(Color.WHITE),
            BlendingAttribute(GL20.GL_SRC_ALPHA,GL20.GL_ONE,.90f),
            DepthTestAttribute(GL20.GL_LEQUAL,false),
            IntAttribute.createCullFace(GL20.GL_NONE))
        val part=b.part("plume",GL20.GL_TRIANGLES,
            (VertexAttributes.Usage.Position or VertexAttributes.Usage.ColorUnpacked).toLong(),material)
        // Bright white-red core, broad red envelope, then a soft tapered tail.
        val zs=floatArrayOf(0f,-.055f,-.17f,-.38f,-.70f,-1f)
        val radii=floatArrayOf(1.25f,1.55f,1.38f,.90f,.44f,.02f)
        val alphas=floatArrayOf(.95f,.88f,.68f,.34f,.12f,0f)
        val cols=floatArrayOf(-1f,-.62f,-.27f,0f,.27f,.62f,1f)
        for(i in 0..4){
            val a=i*PI.toFloat()/5f;val dx=cos(a);val dy=sin(a)
            fun vertex(row:Int,col:Int):MeshPartBuilder.VertexInfo{
                val fraction=cols[col];val lateral=fraction*radii[row]
                val distance=abs(fraction)
                val alpha=alphas[row]*(1f-distance).pow(1.5f)
                val hot=(1f-distance*1.8f).coerceIn(0f,1f)*(1f-row/5f)
                val color=if(prismatic)horizonColor(distance,hot,i,row,alpha) else if(tint!=null){
                    val mix=if(orangeCore) .28f else .82f
                    Color(tint.r+(1f-tint.r)*hot*mix,tint.g+(1f-tint.g)*hot*mix,tint.b+(1f-tint.b)*hot*mix,alpha)
                }
                    else if(blue)Color(.03f+.79f*hot,.46f+.49f*hot,1f,alpha) else if(amber)Color(1f,.42f+.52f*hot,.045f+.80f*hot,alpha) else if(violet)Color(.54f+.43f*hot,.08f+.84f*hot,1f,alpha) else Color(1f,.065f+.88f*hot,.03f+.79f*hot,alpha)
                return MeshPartBuilder.VertexInfo().setPos(dx*lateral,dy*lateral,zs[row]).setCol(color)
            }
            for(row in 0 until zs.lastIndex)for(col in 0 until cols.lastIndex){
                part.triangle(vertex(row,col),vertex(row,col+1),vertex(row+1,col+1))
                part.triangle(vertex(row,col),vertex(row+1,col+1),vertex(row+1,col))
            }
        }
        return b.end()
    }
}
