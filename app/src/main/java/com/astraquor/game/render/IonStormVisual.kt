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

/** An animated local plasma cloud, not a painted sky or a rotating ring. */
internal class IonStormVisual {
    private val mesh=Mesh(true,4,6,VertexAttribute.Position())
    private val shader=ShaderProgram(VERTEX,FRAGMENT)
    private val mvp=Matrix4()
    init{
        mesh.setVertices(floatArrayOf(-1f,-1f,0f,1f,-1f,0f,1f,1f,0f,-1f,1f,0f))
        mesh.setIndices(shortArrayOf(0,1,2,0,2,3))
        if(!shader.isCompiled)Gdx.app.error("IonStormVisual",shader.log)
    }
    fun draw(camera:PerspectiveCamera,pos:Vector3,radius:Float,time:Float,id:Int):Boolean{
        if(!shader.isCompiled||pos.len2()<.0001f)return false
        val rotation=Quaternion().setFromCross(Vector3.Z,pos.cpy().nor().scl(-1f))
        mvp.set(camera.combined).translate(pos).rotate(rotation).scale(radius,radius,radius)
        val gl=Gdx.gl
        gl.glEnable(GL20.GL_DEPTH_TEST);gl.glDepthFunc(GL20.GL_LEQUAL);gl.glDepthMask(false)
        gl.glDisable(GL20.GL_CULL_FACE);gl.glEnable(GL20.GL_BLEND)
        gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA)
        shader.bind()
        shader.setUniformMatrix("u_mvp",mvp)
        shader.setUniformf("u_time",time%240f)
        shader.setUniformf("u_seed",(id%97)*.137f)
        mesh.render(shader,GL20.GL_TRIANGLES)
        gl.glDepthMask(true);gl.glDisable(GL20.GL_BLEND)
        return true
    }
    fun dispose(){mesh.dispose();shader.dispose()}
    companion object {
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
            uniform float u_seed;
            float hash(vec2 p){
                p=fract(p*vec2(.1031,.1030));
                p+=vec2(dot(p,p.yx+19.19));
                return fract((p.x+p.y)*p.x);
            }
            float noise2(vec2 p){
                vec2 i=floor(p),f=fract(p);
                f=f*f*(3.0-2.0*f);
                return mix(mix(hash(i),hash(i+vec2(1.,0.)),f.x),
                    mix(hash(i+vec2(0.,1.)),hash(i+vec2(1.,1.)),f.x),f.y);
            }
            float fbm(vec2 p){
                float n=.54*noise2(p);
                p=mat2(.8,.6,-.6,.8)*p*2.03+vec2(5.1,2.7);
                n+=.28*noise2(p);
                p=mat2(.8,.6,-.6,.8)*p*2.01+vec2(2.3,7.2);
                n+=.13*noise2(p);
                n+=.05*noise2(p*2.1);
                return n;
            }
            float lightning(vec2 p,float t,float seed){
                float x=p.x;
                float path=.14*sin(x*7.0+seed)+.08*sin(x*19.0+t*.8+seed)
                    +.08*(noise2(vec2(x*23.0,seed+t*.3))-.5);
                float end=1.0-smoothstep(.20,.79,abs(x));
                float d=abs(p.y-path);
                float core=1.0-smoothstep(.003,.013,d);
                float glow=exp(-d*d*480.0)*.27;
                float branch=abs(p.y-path-(x+.24)*.45);
                float fork=(1.0-smoothstep(.002,.009,branch))*
                    smoothstep(-.26,-.15,x)*(1.0-smoothstep(.08,.36,x));
                float pulse=pow(max(0.0,sin(t*1.85+seed)),7.0);
                return (core+glow+fork*.55)*end*pulse;
            }
            void main(){
                vec2 p=v_point;
                float d=length(p);
                float t=u_time;
                vec2 drift=vec2(sin(t*.27+u_seed),cos(t*.23+u_seed))*.44;
                vec2 q=p*3.4+vec2(u_seed,2.7)+drift;
                vec2 warp=vec2(fbm(q+vec2(.1,t*.018)),fbm(q+vec2(4.2,-t*.013)));
                float n=fbm(q+warp*2.7);
                float cloud=smoothstep(.22,.73,n)*(1.0-smoothstep(.45,.98,d));
                float filaments=pow(max(0.0,1.0-abs(n-.48)*7.0),2.0)*cloud;
                float core=exp(-d*d*3.8);
                float diffuse=(cloud*.66+filaments*.21)*(.65+.35*core);
                float a=u_seed*.9;
                vec2 rotated=mat2(cos(a),sin(a),-sin(a),cos(a))*p;
                float spark=lightning(rotated,t,u_seed+1.2)
                    +lightning(mat2(.36,.93,-.93,.36)*rotated+vec2(0.,.13),t+1.1,u_seed+5.8)*.75;
                float edge=1.0-smoothstep(.83,1.0,d);
                float alpha=clamp(diffuse+spark*.78,0.0,.93)*edge;
                vec3 colour=mix(vec3(.36,.18,.77),vec3(.15,.77,.93),smoothstep(.31,.69,n));
                colour=mix(colour,vec3(.67,.90,1.0),clamp(filaments*.4+spark,0.0,1.0));
                if(alpha<.003)discard;
                gl_FragColor=vec4(colour,alpha);
            }
        """
    }
}
