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

/** Render the scene at a modest mobile resolution and calculate the soft
 * bright-pass halo on a separate quarter-resolution target. HUD stays native. */
class VektarGlow{
    private var fbo:FrameBuffer?=null
    private var bloom:FrameBuffer?=null
    private var sceneRegion:TextureRegion?=null
    private var bloomRegion:TextureRegion?=null
    private var failed=false
    private val batch=SpriteBatch()
    private val projection=Matrix4()
    private val shader=ShaderProgram(VERT,FRAG)
    private val composite=ShaderProgram(VERT,COMPOSITE)
    val available get()=shader.isCompiled&&composite.isCompiled
    fun begin(w:Int,h:Int):Boolean{
        if(!available||failed||w<=0||h<=0)return false
        val sw=(w*.8f).toInt().coerceAtLeast(1)
        val sh=(h*.8f).toInt().coerceAtLeast(1)
        if(fbo?.width!=sw||fbo?.height!=sh){
            fbo?.dispose();fbo=null
            bloom?.dispose();bloom=null
            sceneRegion=null;bloomRegion=null
            try{
                val builder=com.badlogic.gdx.graphics.glutils.GLFrameBuffer.FrameBufferBuilder(sw,sh)
                builder.addBasicColorTextureAttachment(Pixmap.Format.RGBA8888)
                builder.addDepthRenderBuffer(com.badlogic.gdx.graphics.GL30.GL_DEPTH_COMPONENT24)
                fbo=builder.build()
                bloom=FrameBuffer(Pixmap.Format.RGBA8888,(sw/4).coerceAtLeast(1),(sh/4).coerceAtLeast(1),false)
                fun region(buffer:FrameBuffer):TextureRegion{
                    buffer.colorBufferTexture.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear)
                    return TextureRegion(buffer.colorBufferTexture).apply{flip(false,true)}
                }
                sceneRegion=region(requireNotNull(fbo));bloomRegion=region(requireNotNull(bloom))
            }catch(e:RuntimeException){
                fbo?.dispose();fbo=null;bloom?.dispose();bloom=null
                sceneRegion=null;bloomRegion=null;failed=true
                FrameBuffer.unbind()
                Gdx.gl.glViewport(0,0,w,h)
                Gdx.app.error("VektarGlow","Offscreen framebuffer unavailable; using window",e)
                return false
            }
        }
        // Managed FBOs may replace their textures on Android context recovery.
        if(sceneRegion?.texture!==fbo?.colorBufferTexture)sceneRegion=TextureRegion(requireNotNull(fbo).colorBufferTexture).apply{flip(false,true)}
        if(bloomRegion?.texture!==bloom?.colorBufferTexture)bloomRegion=TextureRegion(requireNotNull(bloom).colorBufferTexture).apply{flip(false,true)}
        fbo?.begin()
        return true
    }
    /** A sky pass can bind its own FBO. Restore this actual scene target,
     * not a window-sized viewport inside the 80%-resolution texture. */
    fun restoreSceneTarget(){
        val target=fbo?:return
        target.bind()
        Gdx.gl.glViewport(0,0,target.width,target.height)
    }
    fun end(w:Int,h:Int,blue:Boolean=false,amber:Boolean=false,violet:Boolean=false){
        val buffer=fbo?:return
        val halo=bloom?:return
        val scene=sceneRegion?:return
        val overlay=bloomRegion?:return
        buffer.end()
        Gdx.gl.glColorMask(true,true,true,true)
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        batch.disableBlending()
        batch.projectionMatrix=projection.setToOrtho2D(0f,0f,w.toFloat(),h.toFloat())
        halo.begin()
        batch.shader=shader
        batch.begin()
        shader.setUniformf("u_pixel",1f/buffer.width,1f/buffer.height)
        shader.setUniformf("u_blue",if(blue)1f else 0f)
        shader.setUniformf("u_amber",if(amber)1f else 0f)
        shader.setUniformf("u_violet",if(violet)1f else 0f)
        batch.draw(scene,0f,0f,w.toFloat(),h.toFloat())
        batch.end()
        halo.end()
        Gdx.gl.glViewport(0,0,w,h)
        // Combine the two full-screen draws into one, preserving additive RGB.
        batch.shader=composite
        batch.begin()
        composite.setUniformi("u_halo",1)
        overlay.texture.bind(1)
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0)
        batch.draw(scene,0f,0f,w.toFloat(),h.toFloat())
        batch.end()
        batch.shader=null
        batch.enableBlending()
        batch.setBlendFunction(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA)
    }
    fun dispose(){fbo?.dispose();bloom?.dispose();batch.dispose();shader.dispose();composite.dispose()}
    companion object{
        private const val VERT="""
            attribute vec4 a_position;
            attribute vec4 a_color;
            attribute vec2 a_texCoord0;
            uniform mat4 u_projTrans;
            varying vec2 v_uv;
            void main(){v_uv=a_texCoord0;gl_Position=u_projTrans*a_position;}
        """
        private const val COMPOSITE="""
            #ifdef GL_ES
            precision highp float;
            #endif
            varying vec2 v_uv;
            uniform sampler2D u_texture;
            uniform sampler2D u_halo;
            void main(){
                vec4 scene=texture2D(u_texture,v_uv);
                vec4 halo=texture2D(u_halo,v_uv);
                gl_FragColor=clamp(scene+halo,0.0,1.0);
            }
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
                
                vec3 glow=vec3(0.0);
                vec2 d0=vec2(1.0,0.0)*u_pixel;
                glow+=bright(v_uv+d0*3.0)*.047;
                glow+=bright(v_uv+d0*8.0)*.036;
                glow+=bright(v_uv+d0*16.0)*.020;
                vec2 d1=vec2(.70710678,.70710678)*u_pixel;
                glow+=bright(v_uv+d1*3.0)*.047;
                glow+=bright(v_uv+d1*8.0)*.036;
                glow+=bright(v_uv+d1*16.0)*.020;
                vec2 d2=vec2(0.0,1.0)*u_pixel;
                glow+=bright(v_uv+d2*3.0)*.047;
                glow+=bright(v_uv+d2*8.0)*.036;
                glow+=bright(v_uv+d2*16.0)*.020;
                vec2 d3=vec2(-.70710678,.70710678)*u_pixel;
                glow+=bright(v_uv+d3*3.0)*.047;
                glow+=bright(v_uv+d3*8.0)*.036;
                glow+=bright(v_uv+d3*16.0)*.020;
                vec2 d4=vec2(-1.0,0.0)*u_pixel;
                glow+=bright(v_uv+d4*3.0)*.047;
                glow+=bright(v_uv+d4*8.0)*.036;
                glow+=bright(v_uv+d4*16.0)*.020;
                vec2 d5=vec2(-.70710678,-.70710678)*u_pixel;
                glow+=bright(v_uv+d5*3.0)*.047;
                glow+=bright(v_uv+d5*8.0)*.036;
                glow+=bright(v_uv+d5*16.0)*.020;
                vec2 d6=vec2(0.0,-1.0)*u_pixel;
                glow+=bright(v_uv+d6*3.0)*.047;
                glow+=bright(v_uv+d6*8.0)*.036;
                glow+=bright(v_uv+d6*16.0)*.020;
                vec2 d7=vec2(.70710678,-.70710678)*u_pixel;
                glow+=bright(v_uv+d7*3.0)*.047;
                glow+=bright(v_uv+d7*8.0)*.036;
                glow+=bright(v_uv+d7*16.0)*.020;
                gl_FragColor=vec4(glow*.75,1.0);
            }
        """
    }
}
