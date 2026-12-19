package com.astraquor.game.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.TextureRegion
import com.badlogic.gdx.graphics.glutils.FrameBuffer
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Matrix4

/** Screen-space bright-pass soft halo around lamps and exhaust.
 * Single composite pass; the opaque scene retains its own depth buffer. */
class VektarGlow{
    private var fbo:FrameBuffer?=null
    private var failed=false
    private val batch=SpriteBatch()
    private val shader=ShaderProgram(VERT,FRAG)
    val available get()=shader.isCompiled
    fun begin(w:Int,h:Int):Boolean{
        if(!available||failed||w<=0||h<=0)return false
        if(fbo?.width!=w||fbo?.height!=h){
            fbo?.dispose()
            // The convenience constructor allocates DEPTH_COMPONENT16 even when
            // the Android window requests 24 bits. Use a 24-bit attachment
            // for the actual scene render target; fall back to direct rendering.
            try{
                val builder=com.badlogic.gdx.graphics.glutils.GLFrameBuffer.FrameBufferBuilder(w,h)
                builder.addBasicColorTextureAttachment(Pixmap.Format.RGBA8888)
                builder.addDepthRenderBuffer(com.badlogic.gdx.graphics.GL30.GL_DEPTH_COMPONENT24)
                fbo=builder.build()
            }catch(e:RuntimeException){
                fbo=null
                failed=true
                com.badlogic.gdx.graphics.glutils.FrameBuffer.unbind()
                Gdx.gl.glViewport(0,0,w,h)
                Gdx.app.error("VektarGlow","24-bit depth unavailable; using window framebuffer",e)
                return false
            }
            fbo?.colorBufferTexture?.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear)
        }
        fbo?.begin()
        return true
    }
    fun end(w:Int,h:Int,blue:Boolean=false,amber:Boolean=false,violet:Boolean=false){
        val buffer=fbo?:return
        buffer.end()
        Gdx.gl.glViewport(0,0,w,h)
        Gdx.gl.glColorMask(true,true,true,true)
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        batch.disableBlending()
        batch.projectionMatrix=Matrix4().setToOrtho2D(0f,0f,w.toFloat(),h.toFloat())
        batch.shader=shader
        batch.begin()
        shader.setUniformf("u_pixel",1f/w,1f/h)
        shader.setUniformf("u_blue",if(blue)1f else 0f)
        shader.setUniformf("u_amber",if(amber)1f else 0f)
        shader.setUniformf("u_violet",if(violet)1f else 0f)
        val region=TextureRegion(buffer.colorBufferTexture).apply{flip(false,true)}
        batch.draw(region,0f,0f,w.toFloat(),h.toFloat())
        batch.end()
        batch.shader=null
        batch.enableBlending()
    }
    fun dispose(){fbo?.dispose();batch.dispose();shader.dispose()}
    companion object{
        private const val VERT="""
            attribute vec4 a_position;
            attribute vec4 a_color;
            attribute vec2 a_texCoord0;
            uniform mat4 u_projTrans;
            varying vec2 v_uv;
            void main(){v_uv=a_texCoord0;gl_Position=u_projTrans*a_position;}
        """
        private const val FRAG="""
            #ifdef GL_ES
            precision highp float;
            #endif
            varying vec2 v_uv;
            uniform sampler2D u_texture;
            uniform vec2 u_pixel;
            uniform float u_blue;
            uniform float u_amber;
            uniform float u_violet;
            vec3 bright(vec2 uv){
                vec3 c=texture2D(u_texture,clamp(uv,0.0,1.0)).rgb;
                float red=smoothstep(.50,.93,c.r)*smoothstep(.06,.35,c.r-c.g);
                float white=smoothstep(.85,1.0,min(c.r,min(c.g,c.b)));
                float cyan=smoothstep(.50,.93,c.b)*smoothstep(.06,.35,c.b-c.r);
                float gold=smoothstep(.62,.97,c.r)*smoothstep(.18,.45,c.g)*smoothstep(.12,.40,c.r-c.b);
                float purple=smoothstep(.50,.94,c.b)*smoothstep(.18,.55,c.r)*smoothstep(.09,.35,c.b-c.g);
                return c*max(mix(mix(mix(red,cyan,u_blue),gold,u_amber),purple,u_violet),white*.16);
            }
            void main(){
                vec3 base=texture2D(u_texture,v_uv).rgb;
                vec3 glow=vec3(0.0);
                for(int i=0;i<8;i++){
                    float a=float(i)*.78539816;
                    vec2 d=vec2(cos(a),sin(a))*u_pixel;
                    glow+=bright(v_uv+d*3.0)*.047;
                    glow+=bright(v_uv+d*8.0)*.036;
                    glow+=bright(v_uv+d*16.0)*.020;
                }
                gl_FragColor=vec4(min(base+glow*.75,vec3(1.0)),1.0);
            }
        """
    }
}
