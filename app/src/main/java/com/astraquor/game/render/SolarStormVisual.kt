package com.astraquor.game.render

import com.astraquor.game.model.*
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** An expanding equatorial shock belt with spherical flanks that dissolve
 * toward the poles. A single indexed sphere provides the curved support. */
internal class SolarStormVisual{
    private val mesh:Mesh
    private val program=ShaderProgram(VERTEX,FRAGMENT)
    private data class Warp(val direction:Vector3,val axis:Vector3,val angle:Float,val width:Float,val strength:Float,val phase:Float)
    private val warps=ArrayList<Warp>(2)
    private val ray=Vector3();private val tangent=Vector3();private val normal=Vector3()
    fun prepareWarp(pose:FlightMotion.Pose,inverse:Quaternion?,events:List<SolarStorms.Event>){
        warps.clear()
        val origin=TrafficPoint(pose.x,pose.y,pose.z)
        for(e in events){
            if(!e.launched||e.opacity<.01f)continue
            val offset=e.centre-origin;val distance=offset.length()
            // The apparent tangent ring exists only outside the front.
            if(distance<=e.radius*1.015)continue
            val dir=offset.unit()
            val d=Vector3(dir.x.toFloat(),dir.y.toFloat(),dir.z.toFloat())
            val a=e.waveAxis;val axis=Vector3(a.x.toFloat(),a.y.toFloat(),a.z.toFloat())
            if(inverse!=null){FlightAttitude.transformVector(inverse,d);FlightAttitude.transformVector(inverse,axis)}
            val angle=asin((e.radius/distance).coerceIn(0.0,.999)).toFloat()
            if(angle<.008f)continue
            val width=(e.width/distance*.20).toFloat().coerceIn(.009f,.065f)
            warps.add(Warp(d,axis,angle,width,e.opacity,e.age.toFloat()+e.seed))
        }
    }
    /** Small, reversible angular ripple of distant star dots at the front.
     * No shift to real planets, ships, collision points or HUD markers. */
    fun warpStar(point:Vector3,cam:PerspectiveCamera){
        for(w in warps){
            ray.set(point).sub(cam.position)
            val length=ray.len()
            if(length<.001f)continue
            ray.scl(1f/length)
            val dot=ray.dot(w.direction).coerceIn(-1f,1f)
            if(dot<0f)continue
            tangent.set(ray).mulAdd(w.direction,-dot)
            val sine=tangent.len()
            if(sine<.00001f)continue
            val theta=atan2(sine,dot)
            val delta=(theta-w.angle)/w.width
            if(abs(delta)>=1f)continue
            normal.set(ray).scl(cos(w.angle)).sub(w.direction).nor()
            val belt=SolarStorms.beltStrength(normal.dot(w.axis).toDouble()).toFloat()
            if(belt<.005f)continue
            val fade=(1f-delta*delta).pow(2)
            val bend=.0045f*fade*belt*w.strength*sin(delta*7f+w.phase*1.7f)
            val apparent=theta+bend
            tangent.scl(1f/sine)
            point.set(w.direction).scl(cos(apparent)*length).mulAdd(tangent,sin(apparent)*length).add(cam.position)
        }
    }
    init{
        val rows=40;val columns=64
        val vertices=FloatArray((rows+1)*(columns+1)*3)
        val indices=ShortArray(rows*columns*6)
        var v=0;var i=0
        for(y in 0..rows)for(x in 0..columns){
            val latitude=PI*y/rows
            val longitude=2*PI*x/columns
            vertices[v++]=(sin(latitude)*cos(longitude)).toFloat()
            vertices[v++]=cos(latitude).toFloat()
            vertices[v++]=(sin(latitude)*sin(longitude)).toFloat()
        }
        for(y in 0 until rows)for(x in 0 until columns){
            val a=y*(columns+1)+x;val b=a+columns+1
            indices[i++]=a.toShort();indices[i++]=(a+1).toShort();indices[i++]=b.toShort()
            indices[i++]=(a+1).toShort();indices[i++]=(b+1).toShort();indices[i++]=b.toShort()
        }
        mesh=Mesh(true,vertices.size/3,indices.size,VertexAttribute.Position())
        mesh.setVertices(vertices);mesh.setIndices(indices)
        if(!program.isCompiled)Gdx.app.error("SolarStorm",program.log)
    }
    fun draw(camera:PerspectiveCamera,pose:FlightMotion.Pose,inverse:Quaternion?,events:List<SolarStorms.Event>){
        if(events.isEmpty()||!program.isCompiled)return
        val origin=TrafficPoint(pose.x,pose.y,pose.z)
        val unit=AltairSystem.METRES_PER_SKY_UNIT
        fun vector(p:TrafficPoint):Vector3{
            val v=Vector3(p.x.toFloat(),p.y.toFloat(),p.z.toFloat())
            if(inverse!=null)FlightAttitude.transformVector(inverse,v)
            return v
        }
        val gl=Gdx.gl
        gl.glEnable(GL20.GL_DEPTH_TEST);gl.glDepthFunc(GL20.GL_LEQUAL)
        gl.glDepthMask(false);gl.glDisable(GL20.GL_CULL_FACE)
        gl.glEnable(GL20.GL_BLEND);gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE)
        program.bind();program.setUniformMatrix("u_projView",camera.combined)
        for(e in events){
            val centre=vector((e.centre-origin)*(1.0/unit))
            val axis=vector(e.axis)
            val colour=when(e.star.kind){
                CelestialKind.BLUE_STAR, CelestialKind.WHITE_STAR -> Color(.42f,.78f,1f,1f)
                CelestialKind.RED_STAR -> Color(1f,.29f,.10f,1f)
                else -> Color(1f,.61f,.20f,1f)
            }
            program.setUniformf("u_centre",centre)
            program.setUniformf("u_axis",axis)
            program.setUniformf("u_waveAxis",vector(e.waveAxis))
            program.setUniformf("u_age",e.age.toFloat())
            program.setUniformf("u_seed",e.seed)
            program.setUniformf("u_colour",colour.r,colour.g,colour.b)
            fun layer(radius:Double,strength:Float,flare:Boolean,exposure:Float){
                if(radius<=0.0||strength<.003f)return
                val r=(radius/unit).toFloat()
                if(!camera.frustum.sphereInFrustum(centre,r*1.4f))return
                program.setUniformf("u_radius",r)
                program.setUniformf("u_strength",strength)
                program.setUniformf("u_flare",if(flare)1f else 0f)
                program.setUniformf("u_exposure",exposure)
                mesh.render(program,GL20.GL_TRIANGLES)
            }
            if(e.flare>.003f){
                val r=e.star.body.radius
                // A localized luminous patch rises through the existing corona,
                // followed by an expanding diffuse envelope.
                layer(r*1.035,e.flare*.88f,true,0f)
                layer(r*(1.14+e.age*.023),e.flare*.46f,true,0f)
                layer(r*(1.27+e.age*.027),e.flare*.19f,true,0f)
            }
            if(e.launched&&e.opacity>.003f){
                val exposure=e.exposure(origin)
                layer(e.radius-e.width*.42,e.opacity*.24f,false,exposure)
                layer(e.radius,e.opacity*.96f,false,exposure)
                layer(e.radius+e.width*.34,e.opacity*.23f,false,exposure)
            }
        }
        gl.glDepthMask(true);gl.glDisable(GL20.GL_BLEND)
    }
    fun dispose(){mesh.dispose();program.dispose()}
    companion object{
        private const val VERTEX="""
            #ifdef GL_ES
            #define MP mediump
            #else
            #define MP
            #endif
            attribute vec3 a_position;
            uniform mat4 u_projView;
            uniform vec3 u_centre;
            uniform MP vec3 u_axis;
            uniform MP vec3 u_waveAxis;
            uniform float u_radius;
            uniform MP float u_flare;
            uniform MP float u_age;
            uniform MP float u_seed;
            #ifdef GL_ES
            varying mediump vec3 v_normal;
            varying mediump vec3 v_view;
            #else
            varying vec3 v_normal;
            varying vec3 v_view;
            #endif
            void main(){
                vec3 d=normalize(a_position);
                float patch=smoothstep(0.60,0.99,dot(d,u_axis));
                float ripples=0.5+0.5*sin(dot(d,vec3(19.0,8.0,14.0))+u_seed-u_age*0.65);
                float bulge=u_flare*patch*(0.08+0.20*ripples);
                float latitude=abs(dot(d,u_waveAxis));
                float belt=1.0-smoothstep(.12,.72,latitude);
                // Corrugated shockfront, never a perfectly smooth globe.
                float wave=(1.0-u_flare)*belt*(.012*sin(dot(d,vec3(21.0,9.0,-18.0))+u_seed+u_age*.37)+.006*sin(dot(d,vec3(44.0,-17.0,31.0))-u_age*.51));
                vec3 p=u_centre+d*u_radius*(1.0+bulge+wave);
                v_normal=d;
                v_view=normalize(-p);
                gl_Position=u_projView*vec4(p,1.0);
            }
        """
        private const val FRAGMENT="""
            #ifdef GL_ES
            #define MP mediump
            precision mediump float;
            varying mediump vec3 v_normal;
            varying mediump vec3 v_view;
            #else
            #define MP
            varying vec3 v_normal;
            varying vec3 v_view;
            #endif
            uniform MP vec3 u_axis;
            uniform MP vec3 u_waveAxis;
            uniform vec3 u_colour;
            uniform MP float u_age;
            uniform MP float u_seed;
            uniform float u_strength;
            uniform MP float u_flare;
            uniform float u_exposure;
            void main(){
                vec3 n=normalize(v_normal);
                float facing=abs(dot(n,normalize(v_view)));
                float rim=pow(1.0-facing,2.5);
                float a=sin(dot(n,vec3(14.0,7.0,11.0))+u_seed+u_age*0.22);
                float b=sin(dot(n,vec3(-25.0,19.0,31.0))+a*2.7-u_age*0.34);
                float c=sin(dot(n,vec3(48.0,37.0,-23.0))+b*2.0+u_age*0.41);
                float filament=smoothstep(0.30,0.94,0.5+0.5*sin(b*2.0+c*0.6+a*1.8));
                float breakup=0.27+0.73*smoothstep(-0.75,0.7,a+b*0.35);
                float latitude=abs(dot(n,u_waveAxis));
                float belt=1.0-smoothstep(.12,.72,latitude);
                // One luminous equatorial crest with curved vapor flanks.
                // No alpha at the poles: the visible shell never closes.
                float crest=1.0-smoothstep(.025,.145,abs(latitude-.022*sin(b*2.3+u_age*.4)));
                float threads=pow(filament,1.6);
                float front=belt*(.014+rim*(.07+.20*threads))*breakup;
                front+=crest*(.10+.47*threads)*(.42+.58*rim)*breakup;
                front+=belt*u_exposure*(.035+.052*threads);
                float patch=smoothstep(0.62,0.98,dot(n,u_axis));
                float flare=patch*(0.13+0.60*filament)*(0.46+0.54*rim);
                float alpha=mix(front,flare,u_flare)*u_strength;
                vec3 colour=mix(u_colour,vec3(1.0,0.95,0.80),filament*(0.48+0.25*u_flare));
                gl_FragColor=vec4(colour,alpha);
            }
        """
    }
}
