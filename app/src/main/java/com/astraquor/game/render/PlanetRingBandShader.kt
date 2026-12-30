package com.astraquor.game.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g3d.Renderable
import com.badlogic.gdx.graphics.g3d.Shader
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.utils.BaseShaderProvider
import com.badlogic.gdx.graphics.g3d.utils.RenderContext
import com.badlogic.gdx.graphics.glutils.ShaderProgram

/** Distant unresolved ring dust fades out around the local rock patch.
 * Position is already relative to the player in 500 metre sky units. */
internal class PlanetRingBandShader(private val program:ShaderProgram):Shader {
    override fun init(){}
    override fun canRender(instance:Renderable)=true
    override fun compareTo(other:Shader)=0
    override fun begin(camera:Camera,context:RenderContext){
        program.bind()
        program.setUniformMatrix("u_projView",camera.combined)
        context.setDepthTest(GL20.GL_LEQUAL)
        context.setDepthMask(false)
        context.setCullFace(GL20.GL_NONE)
        context.setBlending(true,GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA)
    }
    override fun render(renderable:Renderable){
        val tint=(renderable.material.get(ColorAttribute.Diffuse) as ColorAttribute).color
        val opacity=(renderable.material.get(BlendingAttribute.Type) as BlendingAttribute).opacity
        program.setUniformf("u_tint",tint.r,tint.g,tint.b,opacity)
        program.setUniformMatrix("u_world",renderable.worldTransform)
        renderable.meshPart.render(program)
    }
    override fun end(){}
    override fun dispose(){program.dispose()}
    class Provider(private val shader:PlanetRingBandShader):BaseShaderProvider(){
        override fun createShader(renderable:Renderable):Shader=shader
    }
    companion object {
        fun create():PlanetRingBandShader?{
            val p=ShaderProgram(VERTEX,FRAGMENT)
            if(!p.isCompiled){Gdx.app.error("Altair","Ring band shader fallback: "+p.log);p.dispose();return null}
            return PlanetRingBandShader(p)
        }
        private const val VERTEX="""
            attribute vec3 a_position;
            attribute vec4 a_color;
            uniform mat4 u_projView;
            uniform mat4 u_world;
            varying vec4 v_color;
            varying vec3 v_relative;
            void main(){
                vec4 world=u_world*vec4(a_position,1.0);
                v_relative=world.xyz;
                v_color=a_color;
                gl_Position=u_projView*world;
            }
        """
        private const val FRAGMENT="""
            #ifdef GL_ES
            precision mediump float;
            #endif
            uniform vec4 u_tint;
            varying vec4 v_color;
            varying vec3 v_relative;
            void main(){
                // Near 2.5–10 km the actual rock shapes replace the flat dust.
                float farDust=smoothstep(5.0,20.0,length(v_relative));
                gl_FragColor=vec4(u_tint.rgb*v_color.rgb,u_tint.a*v_color.a*farDust);
            }
        """
    }
}
