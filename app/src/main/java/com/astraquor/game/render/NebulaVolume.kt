package com.astraquor.game.render

import com.astraquor.game.model.CosmicRegions
import com.astraquor.game.model.FlightMotion
import com.astraquor.game.model.TrafficPoint
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.glutils.FrameBuffer
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.BufferUtils
import kotlin.math.*

/** One low-resolution ray-marched gas volume, with smooth boundaries.
 * GPU objects are only allocated on the first visit to a nebula. */
internal class NebulaVolume{
    private var attempted=false
    private var volume:ShaderProgram?=null
    private var composite:ShaderProgram?=null
    private var mesh:Mesh?=null
    private var atlas:Texture?=null
    private var atlasType=-1
    private var buffer:FrameBuffer?=null
    private var foreground=0f
    private val origin=Vector3()
    private val forward=Vector3()
    private val up=Vector3()
    private val right=Vector3()
    private val glState=BufferUtils.newIntBuffer(4)
    private fun currentFramebuffer():Int{
        glState.clear();Gdx.gl.glGetIntegerv(GL20.GL_FRAMEBUFFER_BINDING,glState)
        return glState.get(0)
    }
    private fun init():Boolean{
        if(attempted)return volume!=null&&composite!=null
        attempted=true
        val v=ShaderProgram(VERTEX,VOLUME)
        val c=ShaderProgram(VERTEX,COMPOSITE)
        if(!v.isCompiled||!c.isCompiled){
            Gdx.app.log("NebulaVolume",v.log+" "+c.log);v.dispose();c.dispose();return false
        }
        volume=v;composite=c
        mesh=Mesh(true,4,6,VertexAttribute.Position(),VertexAttribute.TexCoords(0)).apply{
            setVertices(floatArrayOf(-1f,-1f,0f,0f,0f,1f,-1f,0f,1f,0f,1f,1f,0f,1f,1f,-1f,1f,0f,0f,1f))
            setIndices(shortArrayOf(0,1,2,0,2,3))
        }
        return true
    }
    private fun selectAtlas(type:Int){
        if(atlasType==type&&atlas!=null)return
        atlas?.dispose();atlas=null;atlasType=-1
        atlas=Texture(Gdx.files.internal("nebula/nebula_"+type+".png")).apply{
            setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear)
            setWrap(Texture.TextureWrap.ClampToEdge,Texture.TextureWrap.ClampToEdge)
        }
        atlasType=type
    }
    fun draw(cam:PerspectiveCamera,inverse:Quaternion?,pose:FlightMotion.Pose,region:CosmicRegions.Nebula?,time:Double){
        foreground=0f
        if(region==null)return
        val radius=region.radius
        origin.set(((pose.x-region.centre.x)/radius).toFloat(),((pose.y-region.centre.y)/radius).toFloat(),((pose.z-region.centre.z)/radius).toFloat())
        val distance=origin.len()
        val remnant=region.remnantIndex>=0
        if(distance>24f)return
        // Fade the distant shell when the camera approaches or enters it.
        val visibility=if(remnant){
            val t=((distance-.45f)/1.05f).coerceIn(0f,1f)
            .16f+.84f*t*t*(3f-2f*t)
        }else 1f
        forward.set(cam.direction);up.set(cam.up)
        val q=inverse?.cpy()?.conjugate()
        rotateResearchVector(forward,q);rotateResearchVector(up,q)
        right.set(forward).crs(up).nor();up.set(right).crs(forward).nor()
        if(distance>2f&&forward.dot(origin)>distance*.70f)return
        if(remnant&&distance>1.1f){
            val aspect=cam.viewportWidth/cam.viewportHeight.coerceAtLeast(1f)
            val diagonal=atan(tan(cam.fieldOfView*PI.toFloat()/360f)*sqrt(1f+aspect*aspect))
            val angularRadius=asin((1f/distance).coerceIn(0f,1f))
            if(-forward.dot(origin)/distance<cos(diagonal+angularRadius))return
        }
        if(!init())return
        selectAtlas(if(region.remnantIndex>=0)4+region.remnantIndex else region.gas.ordinal)
        val width=minOf(if(remnant)448 else 560,maxOf(160,cam.viewportWidth.toInt()/3))
        val height=maxOf(90,(width*cam.viewportHeight/cam.viewportWidth).toInt())
        val previousFramebuffer=currentFramebuffer()
        glState.clear();Gdx.gl.glGetIntegerv(GL20.GL_VIEWPORT,glState)
        val vx=glState.get(0);val vy=glState.get(1);val vw=glState.get(2);val vh=glState.get(3)
        if(buffer?.width!=width||buffer?.height!=height){
            buffer?.dispose();buffer=FrameBuffer(Pixmap.Format.RGBA8888,width,height,false)
            buffer!!.colorBufferTexture.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear)
        }
        val b=buffer!!;val s=volume!!
        val half=tan(cam.fieldOfView*PI.toFloat()/360f)
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthMask(false);Gdx.gl.glDisable(GL20.GL_CULL_FACE);Gdx.gl.glDisable(GL20.GL_BLEND)
        b.begin()
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST);Gdx.gl.glColorMask(true,true,true,true)
        try{
        atlas!!.bind(0);s.bind()
        s.setUniformi("u_atlas",0)
        s.setUniformf("u_origin",origin);s.setUniformf("u_forward",forward)
        s.setUniformf("u_right",right);s.setUniformf("u_up",up)
        s.setUniformf("u_lens",half*cam.viewportWidth/cam.viewportHeight,half)
        val g=region.gas
        s.setUniformf("u_bright",g.bright.r,g.bright.g,g.bright.b)
        s.setUniformf("u_shadow",g.shadow.r,g.shadow.g,g.shadow.b)
        s.setUniformf("u_opacity",if(remnant).77f else g.opacity)
        s.setUniformf("u_remnant",if(region.remnantIndex>=0)1f else 0f)
        s.setUniformf("u_time",(time%6283.185).toFloat()*.001f)
        val angle=if(region.systemId==0)0f else (region.seed%6283)*.001f
        s.setUniformf("u_rotation",cos(angle),sin(angle))
        s.setUniformf("u_dark",if(g==CosmicRegions.Gas.DARK)1f else 0f)
        mesh!!.render(s,GL20.GL_TRIANGLES)
        }finally{
            b.end()
            Gdx.gl.glBindFramebuffer(GL20.GL_FRAMEBUFFER,previousFramebuffer)
            Gdx.gl.glViewport(vx,vy,vw,vh)
        }
        overlay(visibility)
        // Remnants are distant sky volumes, never layers over nearby ships.
        foreground=if(remnant)0f else (region.density(TrafficPoint(pose.x,pose.y,pose.z))*.32).toFloat()
    }
    fun foreground(){if(foreground>.002f)overlay(foreground)}
    private fun overlay(amount:Float){
        val b=buffer?:return;val shader=composite?:return
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthMask(false);Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        Gdx.gl.glEnable(GL20.GL_BLEND);Gdx.gl.glBlendEquation(GL20.GL_FUNC_ADD)
        Gdx.gl.glBlendFunc(GL20.GL_ONE,GL20.GL_ONE_MINUS_SRC_ALPHA)
        b.colorBufferTexture.bind(0);shader.bind();shader.setUniformi("u_texture",0);shader.setUniformf("u_amount",amount)
        mesh!!.render(shader,GL20.GL_TRIANGLES)
        Gdx.gl.glDisable(GL20.GL_BLEND);Gdx.gl.glDepthMask(true);Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL);Gdx.gl.glColorMask(true,true,true,true);Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0)
    }
    fun dispose(){volume?.dispose();composite?.dispose();mesh?.dispose();atlas?.dispose();buffer?.dispose()}
    companion object{
        private const val VERTEX="""
attribute vec3 a_position;
attribute vec2 a_texCoord0;
varying vec2 v_uv;
void main(){v_uv=a_texCoord0;gl_Position=vec4(a_position,1.0);}
"""
        private const val VOLUME="""
#ifdef GL_ES
precision highp float;
#endif
varying vec2 v_uv;
uniform sampler2D u_atlas;
uniform vec3 u_origin,u_forward,u_right,u_up,u_bright,u_shadow;
uniform vec2 u_lens,u_rotation;
uniform float u_time,u_opacity,u_dark,u_remnant;
// 96 slices packed as 12x8 tiles of 98px (one duplicated border).
// Two bilinear samples implement continuous trilinear volume sampling.
vec3 sliceAt(vec2 p,float layer){
    vec2 tile=vec2(mod(layer,12.0),floor(layer/12.0));
    vec2 pixel=tile*98.0+vec2(1.5)+p*95.0;
    return texture2D(u_atlas,pixel/vec2(1176.0,784.0)).rgb;
}
vec3 cloud(vec3 p){
    p.xz=vec2(p.x*u_rotation.x-p.z*u_rotation.y,p.x*u_rotation.y+p.z*u_rotation.x);
    // Almost imperceptible motion, not a rotating sky texture.
    p.xy+=vec2(sin(p.z*3.0+u_time),cos(p.z*2.1+u_time*2.0))*.012;
    if(max(max(abs(p.x),abs(p.y)),abs(p.z))>1.0)return vec3(0.0);
    vec3 v=p*.5+.5;
    float z=v.z*95.0;
    float layer=floor(z);
    return mix(sliceAt(v.xy,layer),sliceAt(v.xy,min(layer+1.0,95.0)),fract(z));
}
void main(){
    vec2 xy=(v_uv*2.0-1.0)*u_lens;
    vec3 ray=normalize(u_forward+u_right*xy.x+u_up*xy.y);
    float b=dot(u_origin,ray);
    float k=b*b-dot(u_origin,u_origin)+1.0;
    if(k<=0.0){gl_FragColor=vec4(0.0);return;}
    float h=sqrt(k),lo=max(0.0,-b-h),hi=-b+h;
    if(hi<=lo){gl_FragColor=vec4(0.0);return;}
    float stepSize=(hi-lo)/30.0;
    vec4 total=vec4(0.0);
    for(int i=0;i<30;i++){
        vec3 p=u_origin+ray*(lo+(float(i)+0.5)*stepSize);
        vec3 voxel=cloud(p);
        float density=voxel.r;
        float light=voxel.g;
        float filament=voxel.b;
        float alpha=1.0-exp(-density*stepSize*(9.2*u_opacity));
        float lit=pow(clamp(light*.78+filament*.34,0.0,1.0),1.35);
        vec3 color=mix(u_shadow,u_bright,lit)*(.45+.72*light);
        color+=u_bright*(filament*filament*.25)*(1.0-.4*u_dark);
        if(u_remnant>.5){
            color=mix(color,vec3(.24,.67,.97)*(.55+.7*light),filament*.65);
            color+=u_bright*light*light*.24;
        }
        total.rgb+=(1.0-total.a)*color*alpha;
        total.a+=(1.0-total.a)*alpha;
        if(total.a>.985)break;
    }
    gl_FragColor=total;
}
"""
        private const val COMPOSITE="""
#ifdef GL_ES
precision mediump float;
#endif
varying vec2 v_uv;
uniform sampler2D u_texture;
uniform float u_amount;
void main(){gl_FragColor=texture2D(u_texture,v_uv)*u_amount;}
"""
    }
}
