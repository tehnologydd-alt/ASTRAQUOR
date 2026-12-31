package com.astraquor.game.render

import com.astraquor.game.model.CosmicRegions
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Remote, inert sky object. A single additive quad is drawn only in the
 * two reserved sectors (or on the observation range), before opaque bodies. */
internal class QuasarVisual{
    private var attempted=false
    private var shader:ShaderProgram?=null
    private var mesh:Mesh?=null
    private val centre=Vector3()
    private val axis=Vector3()
    private val east=Vector3()
    private val right=Vector3()
    private val up=Vector3()
    private fun init():Boolean{
        if(attempted)return shader!=null
        attempted=true
        val s=ShaderProgram(VERTEX,FRAGMENT)
        if(!s.isCompiled){Gdx.app.log("QuasarVisual",s.log);s.dispose();return false}
        shader=s
        mesh=Mesh(true,4,6,VertexAttribute.Position()).apply{
            setVertices(floatArrayOf(-1f,-1f,0f,1f,-1f,0f,1f,1f,0f,-1f,1f,0f))
            setIndices(shortArrayOf(0,1,2,0,2,3))
        }
        return true
    }
    fun draw(camera:PerspectiveCamera,inverse:Quaternion?,q:CosmicRegions.Quasar?,time:Double,preview:Boolean=false){
        if(q==null)return
        centre.set(q.bearing.x.toFloat(),q.bearing.y.toFloat(),q.bearing.z.toFloat())
        axis.set(q.axis.x.toFloat(),q.axis.y.toFloat(),q.axis.z.toFloat())
        inverse?.transform(centre);inverse?.transform(axis)
        centre.nor();axis.mulAdd(centre,-axis.dot(centre)).nor()
        east.set(axis).crs(centre).nor()
        val depth=centre.dot(camera.direction)
        if(depth<.40f)return
        right.set(camera.direction).crs(camera.up).nor()
        up.set(right).crs(camera.direction).nor()
        val lens=tan(camera.fieldOfView*PI.toFloat()/360f)
        val aspect=camera.viewportWidth/camera.viewportHeight
        val scale=if(preview).122f else .073f
        val cx=centre.dot(right)/(depth*lens*aspect)
        val cy=centre.dot(up)/(depth*lens)
        // Conservative bounds; keeps fill rate low even at the edge of view.
        val margin=scale*4.8f/(depth*lens)
        if(abs(cx)>1f+margin/aspect||abs(cy)>1f+margin)return
        if(!init())return
        val s=shader?:return
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthMask(false)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE);Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_ONE,GL20.GL_ONE)
        s.bind()
        s.setUniformf("u_bounds",cx,cy,margin/aspect,margin)
        s.setUniformf("u_forward",camera.direction);s.setUniformf("u_right",right);s.setUniformf("u_up",up)
        s.setUniformf("u_centre",centre);s.setUniformf("u_axis",axis);s.setUniformf("u_east",east)
        s.setUniformf("u_lens",lens*aspect,lens)
        s.setUniformf("u_scale",scale);s.setUniformf("u_time",(time%628.31853).toFloat()*.10f)
        s.setUniformf("u_seed",q.seed*.037f)
        s.setUniformf("u_variant",(q.variant%2).toFloat())
        mesh!!.render(s,GL20.GL_TRIANGLES)
        Gdx.gl.glDisable(GL20.GL_BLEND);Gdx.gl.glDepthMask(true);Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
    }
    fun dispose(){shader?.dispose();mesh?.dispose()}
    companion object{
        private const val VERTEX="""
attribute vec3 a_position;
uniform vec4 u_bounds;
varying vec2 v_screen;
void main(){
    v_screen=u_bounds.xy+a_position.xy*u_bounds.zw;
    gl_Position=vec4(v_screen,0.0,1.0);
}
"""
        private const val FRAGMENT="""
#ifdef GL_ES
precision highp float;
#endif
varying vec2 v_screen;
uniform vec3 u_forward,u_right,u_up,u_centre,u_axis,u_east;
uniform vec2 u_lens;
uniform float u_scale,u_time,u_seed,u_variant;
float bell(float x,float w){float a=x/w;return exp(-a*a);}
float hash(vec2 p){return fract(sin(dot(p,vec2(127.1,311.7)))*43758.5453);}
float noise(vec2 p){
    vec2 i=floor(p),f=fract(p);f=f*f*(3.0-2.0*f);
    return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),mix(hash(i+vec2(0,1)),hash(i+vec2(1,1)),f.x),f.y);
}
void main(){
    vec3 ray=normalize(u_forward+u_right*v_screen.x*u_lens.x+u_up*v_screen.y*u_lens.y);
    float depth=dot(ray,u_centre);
    if(depth<.001){gl_FragColor=vec4(0.0);return;}
    vec2 p=vec2(dot(ray,u_east),dot(ray,u_axis))/(depth*u_scale);
    if(abs(p.x)>2.3||abs(p.y)>3.6){gl_FragColor=vec4(0.0);return;}
    float t=u_time,seed=u_seed;
    float inclination=mix(.37,.52,u_variant);
    vec2 d=vec2(p.x,p.y/inclination);
    float r=length(d),a=atan(d.y,d.x+.00001);
    float angle=a-t*(1.5/(.35+r));
    vec2 orbit=vec2(cos(angle),sin(angle));
    float turb=noise(orbit*8.0+r*vec2(21.0,13.0)+seed)*.68+noise(orbit*18.0+r*34.0)*.32;
    float bands=.60+.40*sin(57.0*r+3.0*sin(angle*5.0+r*5.0)+turb*5.0);
    float inner=smoothstep(.12,.25,r),outer=1.0-smoothstep(.88,1.52,r);
    float disk=inner*outer*(.45+.55*turb)*(.48+.52*bands);
    disk*=1.4*exp(-r*.95)*(.85+.24*cos(a));
    vec3 hot=mix(vec3(1.0,.44,.11),vec3(.81,.43,1.0),u_variant);
    vec3 cool=mix(vec3(.42,.14,.035),vec3(.18,.085,.50),u_variant);
    vec3 c=mix(hot,vec3(1.0,.94,.76),1.0-smoothstep(.20,.80,r))*disk;
    c+=cool*bell(r-1.00,.45)*.17*(.5+turb);
    // Lensed inner arc and compact hot centre; no opaque bubble.
    float lensRing=bell(length(vec2(p.x,p.y*1.36))-.22,.032);
    c+=vec3(1.0,.84,.56)*lensRing*.56;
    float core=length(p);
    c+=vec3(1.0,.9,.72)*(bell(core,.082)*1.5+bell(core,.24)*.32);
    c+=hot*bell(core,.55)*.10;
    // Opposite relativistic jets with moving knots and fading turbulent edges.
    float z=abs(p.y),sg=sign(p.y);
    float centreLine=sg*(.045*sin(z*2.3-seed)+.035*sin(4.0*z-t))*smoothstep(.1,.7,z);
    float width=.046+.052*z+.036*z*z;
    float x=p.x-centreLine;
    float envelope=smoothstep(.07,.21,z)*(1.0-smoothstep(2.25,3.50,z))*exp(-z*.39);
    float knots=.53+.47*noise(vec2(z*8.0-t*2.5,seed+sg*7.0));
    float strands=.62+.38*sin(15.0*z-3.8*t+6.0*noise(vec2(x*12.0,z*2.0-t)));
    float spine=bell(x,width*.32),sheath=bell(x,width);
    float jet=envelope*(.72+.28*knots);
    vec3 plasma=mix(vec3(.14,.57,1.0),vec3(.48,.26,1.0),u_variant);
    c+=plasma*jet*(sheath*.58*(.55+.45*strands)+bell(x,width*2.5)*.095);
    c+=vec3(.67,.88,1.0)*jet*spine*(.69+.7*knots);
    // Wispy outer lobes, not solid cones; smoothly vanish into space.
    float lobe=bell(z-2.58,.55)*bell(x,width*1.4)*noise(vec2(x*9.0,z*6.0-t*.4));
    c+=plasma*lobe*.10*(1.0-smoothstep(3.0,3.55,z));
    c*=1.0-smoothstep(1.8,2.3,abs(p.x));
    gl_FragColor=vec4(1.0-exp(-max(c,vec3(0.0))*1.6),1.0);
}
"""
    }
}
