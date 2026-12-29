package com.astraquor.game.render

import com.astraquor.game.model.*
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.g3d.*
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute
import com.badlogic.gdx.graphics.g3d.attributes.DepthTestAttribute
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Two depth-tested procedural billboards per site. Textures are built once per
 * type and reused; their different rotation speeds animate plasma and filaments.
 * A black hole's opaque core obscures the distant sky, not foreground objects. */
internal class ResearchVisuals{
    private data class Visual(val model:Model,val texture:Texture,val instance:ModelInstance)
    private val cache=mutableMapOf<Pair<ResearchKind,Boolean>,Visual>()
    private var blackHole:BlackHoleVisual?=null
    private var ionStorm:IonStormVisual?=null
    private var relic:RelicVisual?=null
    private val attrs=(VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal or VertexAttributes.Usage.TextureCoordinates).toLong()
    private fun ring(distance:Float,centre:Float,width:Float)=exp(-((distance-centre)/width).pow(2))
    private fun build(kind:ResearchKind,glow:Boolean):Visual{
        val image=Pixmap(768,768,Pixmap.Format.RGBA8888)
        image.setBlending(Pixmap.Blending.None)
        val tint=Color(((kind.colour ushr 16) and 255)/255f,((kind.colour ushr 8) and 255)/255f,(kind.colour and 255)/255f,1f)
        for(j in 0 until image.height)for(i in 0 until image.width){
            val x=(i+.5f)/image.width*2f-1f
            val y=(j+.5f)/image.height*2f-1f
            val d=sqrt(x*x+y*y);val a=atan2(y,x)
            val edge=(1f-d).coerceIn(0f,1f)
            var value=0f;var alpha=0f;var white=0f
            when(kind){
                ResearchKind.BLACK_HOLE->{
                    val disk=sqrt(x*x+(y*3.7f).pow(2))
                    val crescent=.62f+.38f*sin(a+.9f)
                    val arcs=ring(d,.39f,.024f)*crescent
                    val stream=ring(disk,.55f,.23f)*(.66f+.34f*sin(disk*53f+a*4f))
                    if(!glow&&d<.30f){alpha=1f;value=0f}
                    else if(d>=.30f){
                        value=if(glow)(arcs*.60f+ring(d,.40f,.095f)*.20f+stream*.20f) else (arcs*.94f+stream*.7f)
                        alpha=value.coerceIn(0f,1f);white=arcs*.75f
                    }
                }
                ResearchKind.WORMHOLE->{
                    val spiral=.5f+.5f*sin(6f*a-22f*d+1.5f*sin(3f*a))
                    val throat=ring(d,.35f,.055f)
                    val rim=ring(d,.55f,.13f)
                    value=if(glow)rim*spiral.pow(2)*.8f+throat*.26f else throat*.72f+rim*(.23f+.76f*spiral)+exp(-d*7f)*.38f
                    val edgeMix=((.29f-d)/.022f).coerceIn(0f,1f)
                    val throatFill=edgeMix*edgeMix*(3f-2f*edgeMix)
                    alpha=(value+if(!glow).68f*throatFill else 0f).coerceIn(0f,1f)
                    white=throat*.35f+spiral*rim*.24f
                }
                ResearchKind.ION_STORM->{
                    val curls=.5f+.5f*sin(8f*a+18f*d+2.5f*sin(5f*a-9f*d))
                    val strands=curls.pow(5)*ring(d,.49f,.36f)
                    val mist=ring(d,.35f,.37f)*(.40f+.36f*sin(6f*a+d*40f))
                    value=if(glow)strands*.8f else mist*.72f+strands*.5f
                    alpha=value.coerceIn(0f,1f);white=strands*.65f
                }
                ResearchKind.RELIC->{
                    val hex=d*(.86f+.14f*cos(a*6f))
                    val segments=(.5f+.5f*cos(a*12f)).pow(4)
                    val band=ring(hex,.48f,.024f)
                    val inner=ring(hex,.23f,.021f)
                    val beacon=exp(-d*d*65f)
                    value=if(glow)band*segments*.50f+inner*.23f+beacon*.8f else band*.85f+inner*.64f+ring(d,.63f,.012f)*segments*.65f+beacon*.5f
                    alpha=value.coerceIn(0f,1f);white=beacon*.8f
                }
            }
            val fade=if(d<.82f)1f else (edge/.18f).coerceIn(0f,1f)
            val light=(.32f+value*.85f).coerceIn(0f,1f)
            val blackCore=kind==ResearchKind.BLACK_HOLE&&!glow&&d<.30f
            val r=if(blackCore)0f else (tint.r*light+white*.45f).coerceIn(0f,1f)
            val g=if(blackCore)0f else (tint.g*light+white*.45f).coerceIn(0f,1f)
            val b=if(blackCore)0f else (tint.b*light+white*.45f).coerceIn(0f,1f)
            image.drawPixel(i,j,Color.rgba8888(r,g,b,alpha*fade))
        }
        val texture=Texture(image);image.dispose()
        texture.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear)
        val mat=Material(TextureAttribute.createDiffuse(texture),IntAttribute.createCullFace(GL20.GL_NONE),
            DepthTestAttribute(GL20.GL_LEQUAL,false),BlendingAttribute(GL20.GL_SRC_ALPHA,if(glow)GL20.GL_ONE else GL20.GL_ONE_MINUS_SRC_ALPHA,1f))
        val model=ModelBuilder().createRect(-1f,-1f,0f,1f,-1f,0f,1f,1f,0f,-1f,1f,0f,0f,0f,1f,mat,attrs)
        return Visual(model,texture,ModelInstance(model))
    }
    fun draw(batch:ModelBatch,camera:PerspectiveCamera,sites:List<ResearchSite>,pose:FlightMotion.Pose,inverse:Quaternion?,time:Float,relicState:RelicDecoder.Visual?=null){
        if(sites.isEmpty())return
        for(site in sites){
            val b=site.body;val unit=AltairSystem.METRES_PER_SKY_UNIT
            val pos=Vector3(((b.x-pose.x)/unit).toFloat(),((b.y-pose.y)/unit).toFloat(),((b.z-pose.z)/unit).toFloat())
            rotateResearchVector(pos,inverse)
            val normal=pos.cpy().nor().scl(-1f)
            val radius=(b.radius/unit).toFloat()
            if(site.kind==ResearchKind.BLACK_HOLE){
                val visual=blackHole?:BlackHoleVisual().also{blackHole=it}
                if(visual.draw(camera,pos,radius,inverse,time,site.systemId))continue
            }
            if(site.kind==ResearchKind.ION_STORM){
                val visual=ionStorm?:IonStormVisual().also{ionStorm=it}
                if(visual.draw(camera,pos,radius,time,site.systemId))continue
            }
            if(site.kind==ResearchKind.RELIC){
                val visual=relic?:RelicVisual().also{relic=it}
                visual.draw(batch,camera,pos,radius,inverse,time,site.systemId,relicState,pose)
                continue
            }
            val phase=site.systemId*73f
            // The core pass is rendered before its additive glow on purpose.
            for(glow in listOf(false,true)){
                val visual=cache.getOrPut(site.kind to glow){build(site.kind,glow)}
                val spin=when(site.kind){ResearchKind.BLACK_HOLE->if(glow)-3.4f else .6f;ResearchKind.WORMHOLE->if(glow)-13f else 8f;ResearchKind.ION_STORM->if(glow)-7f else 3f;ResearchKind.RELIC->if(glow)-4f else 1f}
                val pulse=.95f+.05f*sin(time*1.5f+phase)
                val scale=radius*(if(glow)1.05f*pulse else 1f)
                visual.instance.transform.idt().translate(pos).rotate(Vector3.Z,normal).rotate(Vector3.Z,phase+time*spin).scale(scale,scale,scale)
                val blend=visual.instance.materials[0].get(BlendingAttribute.Type) as BlendingAttribute
                blend.opacity=if(glow).74f+.20f*sin(time*1.8f+phase) else 1f
                batch.begin(camera);batch.render(visual.instance);batch.end()
            }
        }
    }
    fun dispose(){blackHole?.dispose();blackHole=null;ionStorm?.dispose();ionStorm=null;relic?.dispose();relic=null;cache.values.forEach{it.model.dispose();it.texture.dispose()};cache.clear()}
}
