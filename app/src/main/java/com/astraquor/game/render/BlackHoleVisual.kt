package com.astraquor.game.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import kotlin.math.abs

/** Procedural apparent image: a dark shadow, an inclined glowing accretion
 * disc, photon ring and secondary lensed arcs. The disc axis stays fixed
 * in sector space while the viewing angle changes. No large sky overlay. */
internal class BlackHoleVisual {
    private val mesh=Mesh(true,4,6,VertexAttribute.Position())
    private val shader=ShaderProgram(VERTEX,FRAGMENT)
    private val mvp=Matrix4()
    init{
        mesh.setVertices(floatArrayOf(-1f,-1f,0f,1f,-1f,0f,1f,1f,0f,-1f,1f,0f))
        mesh.setIndices(shortArrayOf(0,1,2,0,2,3))
        if(!shader.isCompiled)Gdx.app.error("BlackHoleVisual",shader.log)
    }
    fun draw(camera:PerspectiveCamera,pos:Vector3,radius:Float,inverse:Quaternion?,time:Float,id:Int):Boolean{
        if(!shader.isCompiled||pos.len2()<.0001f)return false
        val normal=camera.position.cpy().sub(pos).nor()
        val rotation=Quaternion().setFromCross(Vector3.Z,normal)
        val axis=Vector3(.23f,1f,.41f).nor().rotate(Vector3.Z,id*19f)
        inverse?.transform(axis)
        rotation.cpy().conjugate().transform(axis)
        val tilt=abs(axis.z).coerceIn(.075f,1f)
        // Project the intrinsic disc normal into the apparent image.
        val len=kotlin.math.sqrt(axis.x*axis.x+axis.y*axis.y)
        val ax=if(len>.001f)axis.x/len else 0f
        val ay=if(len>.001f)axis.y/len else 1f
        mvp.set(camera.combined).translate(pos).rotate(rotation).scale(radius,radius,radius)
        val gl=Gdx.gl
        gl.glEnable(GL20.GL_DEPTH_TEST);gl.glDepthFunc(GL20.GL_LEQUAL);gl.glDepthMask(false)
        gl.glDisable(GL20.GL_CULL_FACE);gl.glEnable(GL20.GL_BLEND);gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA)
        shader.bind()
        shader.setUniformMatrix("u_mvp",mvp)
        shader.setUniformf("u_time",time%480f)
        shader.setUniformf("u_tilt",tilt)
        shader.setUniformf("u_axis",ax,ay)
        shader.setUniformf("u_seed",(id%97)*.137f)
        mesh.render(shader,GL20.GL_TRIANGLES)
        gl.glDepthMask(true);gl.glDisable(GL20.GL_BLEND)
        return true
    }
    fun dispose(){mesh.dispose();shader.dispose()}
    companion object{
        private const val VERTEX="""
            attribute vec3 a_position;
            uniform mat4 u_mvp;
            #ifdef GL_ES
            varying mediump vec2 v_point;
            #else
            varying vec2 v_point;
            #endif
            void main(){v_point=a_position.xy;gl_Position=u_mvp*vec4(a_position,1.0);}
        """
        private const val FRAGMENT="""
            #ifdef GL_ES
            precision mediump float;
            #endif
            varying vec2 v_point;
            uniform float u_time;
            uniform float u_tilt;
            uniform vec2 u_axis;
            uniform float u_seed;
            float band(float x,float centre,float width){
                float v=(x-centre)/width;
                return exp(-v*v);
            }
            void main(){
                vec2 p=vec2(dot(v_point,vec2(u_axis.y,-u_axis.x)),dot(v_point,u_axis));
                float d=length(p);
                float t=u_time;
                float angle=atan(p.y,p.x+0.00001);
                float u=p.x;
                float projectedY=p.y/u_tilt;
                float r=length(vec2(u,projectedY));
                float a=atan(projectedY,u+0.00001);
                float inner=smoothstep(.30,.38,r);
                float outer=1.0-smoothstep(.73,.94,r);
                float swirl=a-t*(.52+.19/max(.30,r))+u_seed;
                // Multiple fine turbulent bands rather than a handful of bright spiral arms.
                float turbulence=sin(7.0*swirl+19.0*r)+.5*sin(13.0*swirl-36.0*r);
                float detail=.52+.11*sin(69.0*r+1.3*swirl+.8*turbulence)
                    +.075*sin(133.0*r-2.1*swirl+1.5*turbulence)
                    +.05*sin(229.0*r+4.1*swirl)+.045*sin(17.0*swirl+41.0*r);
                detail*=.76+.24*sin(3.0*swirl+13.0*r)*sin(3.0*swirl+13.0*r);
                float hot=1.0-smoothstep(.39,.82,r);
                float doppler=.21+1.03*smoothstep(-.85,.87,cos(a));
                float disk=inner*outer*clamp(detail,.10,1.0)*doppler;
                float shadow=1.0-smoothstep(.286,.296,d);
                // The near half of the disk remains in front of the shadow.
                float visibility=max(1.0-shadow,(1.0-smoothstep(-.018,.018,p.y))*(1.0-u_tilt));
                disk*=visibility;
                float asym=.38+.62*smoothstep(-.85,.8,cos(angle-.45));
                float photon=band(d,.311,.0055)*asym;
                float photonHalo=band(d,.313,.018)*.20*asym;
                float side=sin(angle);
                float edgeOn=1.0-u_tilt;
                // The far image wraps above the shadow; the secondary lower
                // image is thinner and dimmer, both fade into the flat disc.
                float arch=.335+.19*edgeOn*side*side;
                float upper=band(d,arch,.018+.024*edgeOn)*smoothstep(-.1,.78,side);
                float lower=band(d,.325+.11*edgeOn*side*side,.009+.010*edgeOn)*smoothstep(.05,.85,-side);
                float lensed=(upper+.46*lower)*(.70+.30*asym)*edgeOn
                    *(.80+.20*sin(10.0*angle+t*.21+u_seed));
                float halo=band(d,.36,.10)*.075+band(r,.55,.27)*.055;
                halo*=1.0-shadow;
                vec3 cool=vec3(.76,.105,.025);
                vec3 warm=vec3(1.0,.83,.48);
                vec3 color=mix(cool,warm,pow(hot,.70))*disk*1.08+
                    vec3(1.0,.91,.73)*(photon*.96+photonHalo)+vec3(1.0,.53,.15)*lensed*.66+vec3(.68,.25,.08)*halo;
                float alpha=clamp(max(shadow,disk*.88+photon+photonHalo+lensed*.68+halo),0.0,1.0);
                alpha*=1.0-smoothstep(.91,1.0,d);
                if(alpha<.003)discard;
                gl_FragColor=vec4(clamp(color/max(alpha,.05),0.0,1.0),alpha);
            }
        """
    }
}
