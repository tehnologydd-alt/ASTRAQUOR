package com.astraquor.game.render

import com.astraquor.game.model.FlightMotion
import com.astraquor.game.model.ResearchKind
import com.astraquor.game.model.ResearchSite
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g3d.ModelInstance
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Rotate without LibGDX Quaternion.transform's shared temporary quaternions. */
internal fun rotateResearchVector(v:Vector3,q:Quaternion?){
    if(q==null)return
    val x=v.x;val y=v.y;val z=v.z
    val tx=2f*(q.y*z-q.z*y);val ty=2f*(q.z*x-q.x*z);val tz=2f*(q.x*y-q.y*x)
    v.set(x+q.w*tx+q.y*tz-q.z*ty,y+q.w*ty+q.z*tx-q.x*tz,z+q.w*tz+q.x*ty-q.y*tx)
}

/** Bounded apparent gravitational lens of the distant sky, not flight physics.
 * Reuses the panorama and star positions; no new framebuffer or texture. */
internal class BlackHoleLens {
    private val direction=Vector3()
    private val ray=Vector3()
    private val tangent=Vector3()
    private val localDirection=Vector3()
    private val inverseSky=Matrix4()
    private val mvp=Matrix4()
    private var radius=0f
    private var outerCos=1f
    private var shader:ShaderProgram?=null
    private var attempted=false
    fun prepare(sites:List<ResearchSite>,pose:FlightMotion.Pose,inverse:Quaternion?,camera:PerspectiveCamera){
        radius=0f
        for(site in sites){
            if(site.kind!=ResearchKind.BLACK_HOLE)continue
            val b=site.body
            val dx=b.x-pose.x;val dy=b.y-pose.y;val dz=b.z-pose.z
            val distance=sqrt(dx*dx+dy*dy+dz*dz)
            if(distance<=0.0)continue
            val angle=atan2(b.radius,distance).toFloat()
            if(angle<.002f||angle<=radius)continue
            ray.set((dx/distance).toFloat(),(dy/distance).toFloat(),(dz/distance).toFloat())
            rotateResearchVector(ray,inverse)
            if(ray.dot(camera.direction)<=0f)continue
            direction.set(ray).nor();radius=angle
        }
        outerCos=cos((radius*2.65f).coerceAtMost(PI.toFloat()))
    }
    /** Only background star vertices, never navigation marks or foreground. */
    fun warpStar(point:Vector3,camera:PerspectiveCamera){
        if(radius<=0f)return
        ray.set(point).sub(camera.position)
        val distance=ray.len()
        if(distance<.001f)return
        ray.scl(1f/distance)
        val dot=ray.dot(direction).coerceIn(-1f,1f)
        if(dot<outerCos)return
        tangent.set(ray).mulAdd(direction,-dot)
        val sine=tangent.len()
        if(sine<.000001f)return
        val theta=atan2(sine,dot)
        val apparent=apparentAngle(theta,radius)
        if(apparent==theta)return
        tangent.scl(1f/sine)
        point.set(direction).scl(cos(apparent)*distance).mulAdd(tangent,sin(apparent)*distance).add(camera.position)
    }
    fun drawPanorama(camera:PerspectiveCamera,sky:ModelInstance,texture:Texture):Boolean{
        if(radius<=0f)return false
        if(!attempted){
            attempted=true
            shader=ShaderProgram(VERTEX,FRAGMENT).also{if(!it.isCompiled)Gdx.app.error("BlackHoleLens",it.log)}
        }
        val program=shader?:return false
        if(!program.isCompiled)return false
        localDirection.set(direction).rot(inverseSky.set(sky.transform).inv()).nor()
        mvp.set(camera.combined).mul(sky.transform)
        val gl=Gdx.gl
        gl.glDisable(GL20.GL_CULL_FACE);gl.glDisable(GL20.GL_BLEND)
        gl.glEnable(GL20.GL_DEPTH_TEST);gl.glDepthMask(true);gl.glDepthFunc(GL20.GL_LEQUAL)
        texture.bind(0);program.bind()
        program.setUniformMatrix("u_mvp",mvp)
        program.setUniformi("u_texture",0)
        program.setUniformf("u_lens",localDirection)
        program.setUniformf("u_radius",radius)
        program.setUniformf("u_outer",outerCos)
        for(part in sky.model.meshParts)part.render(program)
        return true
    }
    fun dispose(){shader?.dispose();shader=null}
    companion object{
        internal fun apparentAngle(theta:Float,radius:Float):Float{
            if(radius<=0f||theta>=radius*2.65f||theta<0f)return theta
            val e=radius*.79f
            val t=((theta/radius-1.15f)/1.50f).coerceIn(0f,1f)
            val fade=1f-t*t*(3f-2f*t)
            return theta+(.5f*(sqrt(theta*theta+4f*e*e)-theta))*fade
        }
        private const val VERTEX="""
            attribute vec3 a_position;
            attribute vec2 a_texCoord0;
            uniform mat4 u_mvp;
            #ifdef GL_ES
            varying mediump vec3 v_ray;
            varying mediump vec2 v_uv;
            #else
            varying vec3 v_ray;
            varying vec2 v_uv;
            #endif
            void main(){v_ray=a_position;v_uv=a_texCoord0;gl_Position=u_mvp*vec4(a_position,1.0);}
        """
        private const val FRAGMENT="""
            #ifdef GL_ES
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            varying mediump vec3 v_ray;
            varying mediump vec2 v_uv;
            #else
            varying vec3 v_ray;
            varying vec2 v_uv;
            #endif
            uniform sampler2D u_texture;
            uniform vec3 u_lens;
            uniform float u_radius;
            uniform float u_outer;
            const float PI=3.14159265;
            void main(){
                vec3 ray=normalize(v_ray);
                float cosine=clamp(dot(ray,u_lens),-1.0,1.0);
                if(cosine<u_outer){gl_FragColor=texture2D(u_texture,v_uv);return;}
                vec3 tangent=ray-u_lens*cosine;
                float sine=length(tangent);
                float theta=atan(sine,cosine);
                vec2 uv=v_uv;
                if(theta<u_radius*2.65 && sine>.000001){
                    float fade=1.0-smoothstep(1.15,2.65,theta/u_radius);
                    float e=u_radius*.79;
                    float beta=theta-(e*e)/max(theta,u_radius*.12)*fade;
                    vec3 bent=u_lens*cos(beta)+tangent/sine*sin(beta);
                    float du=atan(bent.z,bent.x)-atan(ray.z,ray.x);
                    du=mod(du+PI,2.0*PI)-PI;
                    float dv=acos(clamp(bent.y,-1.0,1.0))-acos(clamp(ray.y,-1.0,1.0));
                    // LibGDX sphere UV: reversed longitude, polar angle.
                    uv=vec2(fract(uv.x-du/(2.0*PI)),clamp(uv.y+dv/PI,0.0,1.0));
                }
                gl_FragColor=texture2D(u_texture,uv);
            }
        """
    }
}
