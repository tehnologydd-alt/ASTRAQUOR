package com.astraquor.game.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.glutils.ShaderProgram

/** Opaque procedural corridor, followed by a transparent expanding cloud.
 * One fullscreen triangle strip, no particle textures or framebuffers. */
internal class HyperspaceVisual{
    private val mesh=Mesh(true,4,0,VertexAttribute.Position()).apply{
        setVertices(floatArrayOf(-1f,-1f,0f,1f,-1f,0f,-1f,1f,0f,1f,1f,0f))
    }
    private val shader=ShaderProgram(VERT,FRAG)
    init{if(!shader.isCompiled)Gdx.app.error("Hyperspace",shader.log)}
    fun draw(w:Float,h:Float,time:Float,exit:Float=-1f,originX:Float=0f,originY:Float=0f,portalRadius:Float=-1f,portalStrength:Float=1f){
        val gl=Gdx.gl
        gl.glDisable(GL20.GL_DEPTH_TEST);gl.glDepthMask(false);gl.glDisable(GL20.GL_CULL_FACE)
        if(!shader.isCompiled){
            if(exit<0f&&portalRadius<0f){gl.glClearColor(.035f,.10f,.24f,1f);gl.glClear(GL20.GL_COLOR_BUFFER_BIT)}
            gl.glDepthMask(true);return
        }
        if(exit<0f&&portalRadius<0f)gl.glDisable(GL20.GL_BLEND) else{
            gl.glEnable(GL20.GL_BLEND);gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA)
        }
        shader.bind()
        shader.setUniformf("u_aspect",w/h.coerceAtLeast(1f))
        shader.setUniformf("u_time",time%160f)
        shader.setUniformf("u_exit",exit)
        shader.setUniformf("u_origin",originX,originY)
        shader.setUniformf("u_portalRadius",portalRadius)
        shader.setUniformf("u_portalStrength",portalStrength)
        mesh.render(shader,GL20.GL_TRIANGLE_STRIP)
        gl.glDepthMask(true);gl.glDisable(GL20.GL_BLEND)
    }
    fun dispose(){mesh.dispose();shader.dispose()}
    companion object{
        private const val VERT="""
            attribute vec3 a_position;
            varying mediump vec2 v_uv;
            void main(){v_uv=a_position.xy;gl_Position=vec4(a_position,1.0);}
        """
        private const val FRAG="""
            #ifdef GL_ES
            precision mediump float;
            #endif
            varying mediump vec2 v_uv;
            uniform float u_aspect,u_time,u_exit,u_portalRadius,u_portalStrength;
            uniform vec2 u_origin;
            float hash(vec2 p){return fract(sin(dot(p,vec2(127.1,311.7)))*4375.854);}
            float noise(vec2 p){
                vec2 i=floor(p),f=fract(p);f=f*f*(3.0-2.0*f);
                return mix(mix(hash(i),hash(i+vec2(1,0)),f.x),mix(hash(i+vec2(0,1)),hash(i+vec2(1,1)),f.x),f.y);
            }
            void main(){
                vec2 p=(v_uv-u_origin)*vec2(u_aspect,1.0);
                float r=length(p),a=atan(p.y,p.x+.00001);
                if(u_portalRadius>0.0){
                    float q=r/u_portalRadius;
                    float swirl=sin(a*7.0-u_time*3.0+q*14.0)+.5*sin(a*13.0+u_time*2.0);
                    float edge=1.0+.065*swirl;
                    float ring=exp(-pow((q-edge)/.11,2.0));
                    float halo=exp(-pow((q-edge)/.31,2.0));
                    float inner=1.0-smoothstep(edge-.12,edge+.05,q);
                    float filament=pow(.5+.5*sin(a*11.0+q*25.0-u_time*7.0+swirl),5.0);
                    vec3 core=mix(vec3(.006,.012,.038),vec3(.10,.31,.63),filament*smoothstep(.30,.95,q));
                    vec3 light=vec3(.16,.32,.75)*halo*.65+vec3(.40,.76,1.0)*ring*(.55+.45*filament);
                    if(u_exit>=0.0){gl_FragColor=vec4(clamp(light,0.0,1.0),max(ring,halo*.54)*u_portalStrength);return;}
                    gl_FragColor=vec4(clamp(core*inner+light,0.0,1.0),max(inner,max(ring,halo*.54))*u_portalStrength);
                    return;
                }
                if(u_exit>=0.0){
                    float t=u_exit;
                    // Only a brief veil opens the new scene. The plasma
                    // left by the ship is drawn as 3D particles, not an overlay.
                    float veil=1.0-smoothstep(0.0,.18,t);
                    float n=noise(p*8.0);
                    float flash=(1.0-smoothstep(0.0,.12,t))*exp(-r*r*2.3);
                    vec3 colour=mix(vec3(.035,.06,.16),vec3(.40,.65,1.0),clamp(n*.44+flash*.30,0.0,1.0));
                    gl_FragColor=vec4(colour,veil);return;
                }
                // A deep, dark opening ahead, with the plasma walls receding into it.
                float hole=.30+.025*sin(u_time*.8);
                float radial=max(0.0,r-hole);
                float z=1.0/(.29+radial);
                float flow=z*5.5+u_time*2.25;
                float wave=sin(a*5.0+flow*.68+1.5*sin(a*3.0-flow*.42));
                float stream=pow(.5+.5*sin(a*13.0+wave*2.2+flow*.7),5.0);
                float cloud=noise(vec2(a*3.2+wave,flow*.45))*.66+noise(vec2(a*6.0,flow*.94))*.34;
                float arc=pow(.5+.5*sin(flow*3.0+wave*3.0+cloud*3.5),7.0);
                vec3 base=mix(vec3(.045,.065,.18),vec3(.12,.36,.64),smoothstep(.15,.84,cloud));
                base+=vec3(.10,.39,.68)*stream*(.45+.55*cloud)+vec3(.23,.47,.66)*arc*.47;
                base+=vec3(.23,.08,.33)*pow(.5+.5*sin(a*2.0+flow*.3),3.0);
                float wall=smoothstep(hole*.92,hole*1.55,r);
                float rim=(r-hole*1.35)/.11;
                float lip=exp(-rim*rim);
                base+=vec3(.06,.18,.32)*lip*(.35+.65*cloud);
                base=mix(vec3(.006,.009,.028),base,wall);
                gl_FragColor=vec4(clamp(base,0.0,1.0),1.0);
            }
        """
    }
}
