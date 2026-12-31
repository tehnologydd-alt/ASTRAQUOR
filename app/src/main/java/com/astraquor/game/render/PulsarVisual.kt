package com.astraquor.game.render

import com.astraquor.game.model.CosmicRegions
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Compact neutron star with rotating magnetic beams. One bounded sky quad,
 * allocated lazily in the reserved sectors or the observation range. */
internal class PulsarVisual{
    private var attempted=false
    private var shader:ShaderProgram?=null
    private var mesh:Mesh?=null
    private val centre=Vector3()
    private val axis=Vector3()
    private val spin=Vector3()
    private val tangent=Vector3()
    private val bitangent=Vector3()
    private val beam=Vector3()
    private val position=Vector3()
    private val front=Vector3()
    private val east=Vector3()
    private val right=Vector3()
    private val up=Vector3()
    private fun init():Boolean{
        if(attempted)return shader!=null
        attempted=true
        val s=ShaderProgram(VERTEX,FRAGMENT)
        if(!s.isCompiled){Gdx.app.log("PulsarVisual",s.log);s.dispose();return false}
        shader=s
        mesh=Mesh(true,4,6,VertexAttribute.Position()).apply{
            setVertices(floatArrayOf(-1f,-1f,0f,1f,-1f,0f,1f,1f,0f,-1f,1f,0f))
            setIndices(shortArrayOf(0,1,2,0,2,3))
        }
        return true
    }
    fun draw(camera:PerspectiveCamera,inverse:Quaternion?,q:CosmicRegions.Pulsar?,time:Double,preview:Boolean=false,localPosition:Vector3?=null,localRadius:Float=0f){
        if(q==null)return
        centre.set(q.bearing.x.toFloat(),q.bearing.y.toFloat(),q.bearing.z.toFloat())
        // Construct the spin frame in world space, so the beam never follows the camera.
        centre.nor()
        axis.set(Vector3.Y).mulAdd(centre,-centre.y).nor()
        east.set(axis).crs(centre).nor()
        val inclination=when(q.variant){0->.82f;1->.62f;else->.96f}
        spin.set(axis).scl(sin(inclination)).mulAdd(centre,cos(inclination)).nor()
        tangent.set(east)
        bitangent.set(spin).crs(tangent).nor()
        val phase=((time/q.period%1.0)*2.0*PI).toFloat()+q.seed*.017f
        // A narrower magnetic wobble avoids a lighthouse-like sweeping beam.
        val tilt=when(q.variant){0->.24f;1->.31f;else->.20f}
        beam.set(spin).scl(cos(tilt)).mulAdd(tangent,sin(tilt)*cos(phase)).mulAdd(bitangent,sin(tilt)*sin(phase)).nor()
        if(localPosition!=null){
            // The spin frame above is absolute. Only the view basis changes
            // with the observer's position relative to the actual star.
            position.set(localPosition)
            centre.set(position).nor()
            axis.set(Vector3.Y).mulAdd(centre,-centre.y).nor()
            if(axis.len2()<.001f)axis.set(Vector3.Z).mulAdd(centre,-centre.z).nor()
            east.set(axis).crs(centre).nor()
            inverse?.transform(position)
        }
        inverse?.transform(centre);inverse?.transform(axis);inverse?.transform(east);inverse?.transform(beam)
        val depth=centre.dot(camera.direction)
        if(depth<.40f)return
        right.set(camera.direction).crs(camera.up).nor()
        up.set(right).crs(camera.direction).nor()
        val lens=tan(camera.fieldOfView*PI.toFloat()/360f)
        val aspect=camera.viewportWidth/camera.viewportHeight
        // Keep the solid star on its own mesh; constrain the glow's angular extent.
        val scale=if(localPosition!=null)(localRadius/position.len().coerceAtLeast(localRadius*1.05f)/.245f).coerceAtMost(.12f) else if(preview).142f else .062f
        val cx=centre.dot(right)/(depth*lens*aspect)
        val cy=centre.dot(up)/(depth*lens)
        // Conservative bounds; keeps fill rate low even at the edge of view.
        val margin=scale*3.5f/(depth*lens)
        if(abs(cx)>1f+margin/aspect||abs(cy)>1f+margin)return
        if(!init())return
        val s=shader?:return
        if(localPosition!=null){
            Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        }else Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthMask(false)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE);Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_ONE,GL20.GL_ONE)
        s.bind()
        s.setUniformf("u_bounds",cx,cy,margin/aspect,margin)
        val z=if(localPosition!=null){
            front.set(position).mulAdd(centre,-localRadius*1.10f)
            (camera.project(front).z*2f-1f).coerceIn(-1f,1f)
        }else 0f
        s.setUniformf("u_depth",z)
        s.setUniformf("u_forward",camera.direction);s.setUniformf("u_right",right);s.setUniformf("u_up",up)
        s.setUniformf("u_centre",centre);s.setUniformf("u_axis",axis);s.setUniformf("u_east",east)
        s.setUniformf("u_lens",lens*aspect,lens)
        s.setUniformf("u_scale",scale);s.setUniformf("u_time",(time%628.31853).toFloat()*.10f)
        s.setUniformf("u_beam",beam.dot(east),beam.dot(axis),beam.dot(centre))
        s.setUniformf("u_variant",q.variant.toFloat())
        mesh!!.render(s,GL20.GL_TRIANGLES)
        Gdx.gl.glDisable(GL20.GL_BLEND);Gdx.gl.glDepthMask(true);Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
    }
    fun dispose(){shader?.dispose();mesh?.dispose()}
    companion object{
        private const val VERTEX="""
attribute vec3 a_position;
uniform vec4 u_bounds;
uniform float u_depth;
varying vec2 v_screen;
void main(){
    v_screen=u_bounds.xy+a_position.xy*u_bounds.zw;
    gl_Position=vec4(v_screen,u_depth,1.0);
}
"""
        private const val FRAGMENT="""
#ifdef GL_ES
precision highp float;
#endif
varying vec2 v_screen;
uniform vec3 u_forward,u_right,u_up,u_centre,u_axis,u_east,u_beam;
uniform vec2 u_lens;
uniform float u_scale,u_time,u_variant;
float bell(float x,float w){float a=x/w;return exp(-a*a);}
void main(){
    vec3 ray=normalize(u_forward+u_right*v_screen.x*u_lens.x+u_up*v_screen.y*u_lens.y);
    float depth=dot(ray,u_centre);
    if(depth<.001){gl_FragColor=vec4(0.0);return;}
    vec2 p=vec2(dot(ray,u_east),dot(ray,u_axis))/(depth*u_scale);
    if(length(p)>3.2){gl_FragColor=vec4(0.0);return;}
    float rr=length(p),t=u_time;
    vec3 tint=mix(vec3(.22,.65,1.0),vec3(.63,.33,1.0),step(.5,u_variant));
    tint=mix(tint,vec3(.42,1.0,.86),step(1.5,u_variant));
    float projected=length(u_beam.xy);
    vec2 direction=u_beam.xy/max(projected,.001);
    float axial=dot(p,direction),side=dot(p,vec2(-direction.y,direction.x));
    float z=abs(axial),range=max(.06,projected*2.74);
    float widen=.045+z*.095;
    // Foreshortened opposing cones rotate with the magnetic pole.
    // Broad low-energy sheath fades instead of showing hard geometric edges.
    float env=smoothstep(.12,.24,z)*(1.0-smoothstep(range*.62,range,z))*exp(-z*.26);
    float flow=.74+.26*sin(z*18.0-t*12.0+.8*sin(z*9.0));
    float approach=clamp(-sign(axial)*u_beam.z,-1.0,1.0);
    float beamLight=.72+.28*approach;
    vec3 c=tint*env*beamLight*(bell(side,widen)*.54+bell(side,widen*2.3)*.12);
    c+=mix(tint,vec3(.84,.95,1.0),.75)*env*bell(side,widen*.32)*flow*.95*beamLight;
    // Compact, textured neutron star. Both hot poles rotate with the beams.
    float coreRadius=.245;
    float sphere=1.0-smoothstep(coreRadius*.985,coreRadius*1.02,rr);
    vec2 xy=p/coreRadius;
    vec3 normal=vec3(xy,-sqrt(max(0.0,1.0-dot(xy,xy))));
    float pole=pow(clamp(abs(dot(normal,u_beam)),0.0,1.0),13.0);
    float detail=.88+.12*sin(normal.x*23.0+normal.y*17.0+sin(normal.z*19.0+t*3.0)*2.0)*sin(normal.y*28.0-normal.z*14.0);
    float limb=.65+.35*abs(normal.z);
    float pulse=smoothstep(.86,.996,abs(u_beam.z));
    vec3 surface=mix(tint,vec3(.95,.99,1.0),.62+.35*pole)*detail*limb;
    c=c*(1.0-sphere)+surface*sphere*(.79+.42*pole);
    c+=tint*(bell(rr,.38)*(.22+.30*pulse)+bell(rr,.78)*(.04+.085*pulse));
    c+=vec3(.83,.97,1.0)*bell(rr,.12)*(.23+.62*pulse);
    // Faint arcs close to the star, not a quasar accretion disk.
    float u=abs(side),v=axial;
    float rad=sqrt(u*u+v*v);
    float st=u/max(rad,.001);
    float dipole=bell(rad-.73*st*st,.022)+bell(rad-1.02*st*st,.026)*.48;
    dipole*=smoothstep(.23,.34,rad)*(1.0-smoothstep(.8,1.15,rad));
    c+=tint*dipole*.15*projected*(.65+.35*abs(sin(rad*16.0-t*3.0)));
    gl_FragColor=vec4(1.0-exp(-max(c,vec3(0.0))*1.45),1.0);
}
"""
    }
}
