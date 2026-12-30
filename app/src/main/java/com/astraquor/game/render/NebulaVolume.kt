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
import kotlin.math.*
import kotlin.random.Random

/** One low-resolution ray-marched gas volume, with smooth boundaries.
 * GPU objects are only allocated on the first visit to a nebula. */
internal class NebulaVolume{
    private var attempted=false
    private var volume:ShaderProgram?=null
    private var composite:ShaderProgram?=null
    private var mesh:Mesh?=null
    private var noise:Texture?=null
    private var buffer:FrameBuffer?=null
    private var foreground=0f
    private val origin=Vector3()
    private val forward=Vector3()
    private val up=Vector3()
    private val right=Vector3()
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
        val p=Pixmap(128,128,Pixmap.Format.RGBA8888)
        val r=Random(0x4e4255)
        // Four coherent noise octaves are precomputed once, no per-frame CPU allocations.
        val cells=Array(4){i->FloatArray((4 shl i)*(4 shl i)){r.nextFloat()}}
        fun sample(x:Int,y:Int,oct:Int):Float{
            val n=4 shl oct;val fx=x*n/128f;val fy=y*n/128f
            val ix=fx.toInt();val iy=fy.toInt()
            fun smooth(t:Float)=t*t*(3f-2f*t)
            val u=smooth(fx-ix);val v=smooth(fy-iy)
            fun at(a:Int,b:Int)=cells[oct][(b%n)*n+a%n]
            val a=at(ix,iy)*(1-u)+at(ix+1,iy)*u
            val b=at(ix,iy+1)*(1-u)+at(ix+1,iy+1)*u
            return a*(1-v)+b*v
        }
        for(y in 0 until 128)for(x in 0 until 128){
            val a=sample(x,y,0)*.48f+sample(x,y,1)*.28f+sample(x,y,2)*.16f+sample(x,y,3)*.08f
            p.setColor(a,a,a,1f);p.drawPixel(x,y)
        }
        noise=Texture(p).apply{setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.Repeat)}
        p.dispose();return true
    }
    fun draw(cam:PerspectiveCamera,inverse:Quaternion?,pose:FlightMotion.Pose,region:CosmicRegions.Nebula?,time:Double){
        foreground=0f
        if(region==null)return
        val radius=region.radius
        origin.set(((pose.x-region.centre.x)/radius).toFloat(),((pose.y-region.centre.y)/radius).toFloat(),((pose.z-region.centre.z)/radius).toFloat())
        val distance=origin.len()
        if(distance>24f)return
        forward.set(cam.direction);up.set(cam.up)
        val q=inverse?.cpy()?.conjugate()
        rotateResearchVector(forward,q);rotateResearchVector(up,q)
        right.set(forward).crs(up).nor();up.set(right).crs(forward).nor()
        if(distance>2f&&forward.dot(origin)>distance*.70f)return
        if(!init())return
        val width=minOf(640,maxOf(160,cam.viewportWidth.toInt()/3))
        val height=maxOf(90,(width*cam.viewportHeight/cam.viewportWidth).toInt())
        if(buffer?.width!=width||buffer?.height!=height){
            buffer?.dispose();buffer=FrameBuffer(Pixmap.Format.RGBA8888,width,height,false)
            buffer!!.colorBufferTexture.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear)
        }
        val b=buffer!!;val s=volume!!
        val half=tan(cam.fieldOfView*PI.toFloat()/360f)
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthMask(false);Gdx.gl.glDisable(GL20.GL_CULL_FACE);Gdx.gl.glDisable(GL20.GL_BLEND)
        b.begin()
        noise!!.bind(0);s.bind()
        s.setUniformi("u_noise",0)
        s.setUniformf("u_origin",origin);s.setUniformf("u_forward",forward)
        s.setUniformf("u_right",right);s.setUniformf("u_up",up)
        s.setUniformf("u_lens",half*cam.viewportWidth/cam.viewportHeight,half)
        val g=region.gas
        s.setUniformf("u_bright",g.bright.r,g.bright.g,g.bright.b)
        s.setUniformf("u_shadow",g.shadow.r,g.shadow.g,g.shadow.b)
        s.setUniformf("u_opacity",g.opacity)
        s.setUniformf("u_time",(time%10000.0).toFloat()*.002f+(region.seed%997)*.013f)
        mesh!!.render(s,GL20.GL_TRIANGLES)
        b.end()
        overlay(1f)
        foreground=(region.density(TrafficPoint(pose.x,pose.y,pose.z))*.32).toFloat()
    }
    fun foreground(){if(foreground>.002f)overlay(foreground)}
    private fun overlay(amount:Float){
        val b=buffer?:return;val shader=composite?:return
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthMask(false);Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        Gdx.gl.glEnable(GL20.GL_BLEND);Gdx.gl.glBlendFunc(GL20.GL_ONE,GL20.GL_ONE_MINUS_SRC_ALPHA)
        b.colorBufferTexture.bind(0);shader.bind();shader.setUniformi("u_texture",0);shader.setUniformf("u_amount",amount)
        mesh!!.render(shader,GL20.GL_TRIANGLES)
        Gdx.gl.glDisable(GL20.GL_BLEND);Gdx.gl.glDepthMask(true);Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
    }
    fun dispose(){volume?.dispose();composite?.dispose();mesh?.dispose();noise?.dispose();buffer?.dispose()}
    companion object{
        private const val VERTEX="""
attribute vec3 a_position;
attribute vec2 a_texCoord0;
varying vec2 v_uv;
void main(){v_uv=a_texCoord0;gl_Position=vec4(a_position,1.0);}
"""
        private const val VOLUME="""
#ifdef GL_ES
precision mediump float;
#endif
varying vec2 v_uv;
uniform sampler2D u_noise;
uniform vec3 u_origin,u_forward,u_right,u_up,u_bright,u_shadow;
uniform vec2 u_lens;
uniform float u_time,u_opacity;
void main(){
    vec2 xy=(v_uv*2.0-1.0)*u_lens;
    vec3 ray=normalize(u_forward+u_right*xy.x+u_up*xy.y);
    float b=dot(u_origin,ray);
    float k=b*b-dot(u_origin,u_origin)+1.0;
    if(k<=0.0){gl_FragColor=vec4(0.0);return;}
    float h=sqrt(k),lo=max(0.0,-b-h),hi=-b+h;
    if(hi<=lo){gl_FragColor=vec4(0.0);return;}
    float stepSize=(hi-lo)/12.0;
    vec4 total=vec4(0.0);
    for(int i=0;i<12;i++){
        vec3 p=u_origin+ray*(lo+(float(i)+0.5)*stepSize);
        float edge=1.0-smoothstep(0.30,1.0,length(p));
        vec2 warp=vec2(p.y*0.21,p.x*0.18);
        float n=texture2D(u_noise,p.xz*0.63+warp+vec2(u_time,0.0)).r;
        float m=texture2D(u_noise,p.yz*1.1+vec2(n*0.24,-u_time*0.7)).r;
        float filaments=smoothstep(0.32,0.79,n*0.68+m*0.32);
        float alpha=clamp(edge*(0.16+filaments*1.5)*stepSize*u_opacity,0.0,0.6);
        vec3 color=mix(u_shadow,u_bright,filaments*filaments);
        total.rgb+=(1.0-total.a)*color*alpha;
        total.a+=(1.0-total.a)*alpha;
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
