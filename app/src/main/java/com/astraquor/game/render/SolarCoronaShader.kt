package com.astraquor.game.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g3d.Renderable
import com.badlogic.gdx.graphics.g3d.Shader
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute
import com.badlogic.gdx.graphics.g3d.utils.BaseShaderProvider
import com.badlogic.gdx.graphics.g3d.utils.RenderContext
import com.badlogic.gdx.graphics.glutils.ShaderProgram

/** Two independently advected filament layers, with outward-moving pulses.
 * Reuses the existing stellar halo textures; no per-frame image allocation. */
internal class SolarCoronaShader(private val program:ShaderProgram):Shader{
    var cycle=0f
    var seed=0f
    private lateinit var context:RenderContext
    override fun init(){}
    override fun canRender(instance:Renderable)=true
    override fun compareTo(other:Shader)=0
    override fun begin(camera:Camera,context:RenderContext){
        this.context=context
        program.bind()
        program.setUniformMatrix("u_projView",camera.combined)
        program.setUniformf("u_cycle",cycle)
        program.setUniformf("u_seed",seed)
        context.setDepthTest(GL20.GL_LEQUAL)
        context.setDepthMask(false)
        context.setCullFace(GL20.GL_NONE)
        context.setBlending(true,GL20.GL_SRC_ALPHA,GL20.GL_ONE)
    }
    override fun render(renderable:Renderable){
        val tile=renderable.material.get(TextureAttribute.Diffuse) as TextureAttribute
        program.setUniformi("u_corona",context.textureBinder.bind(tile.textureDescription))
        program.setUniformMatrix("u_world",renderable.worldTransform)
        renderable.meshPart.render(program)
    }
    override fun end(){}
    override fun dispose(){program.dispose()}
    class Provider(private val shader:SolarCoronaShader):BaseShaderProvider(){
        override fun createShader(renderable:Renderable):Shader=shader
    }
    companion object{
        fun create():SolarCoronaShader?{
            val p=ShaderProgram(VERTEX,FRAGMENT)
            if(!p.isCompiled){Gdx.app.error("Altair","Solar corona shader fallback: "+p.log);p.dispose();return null}
            return SolarCoronaShader(p)
        }
        private const val VERTEX="""
            attribute vec3 a_position;
            attribute vec2 a_texCoord0;
            uniform mat4 u_projView;
            uniform mat4 u_world;
            varying vec2 v_uv;
            void main(){
                v_uv=a_texCoord0;
                gl_Position=u_projView*u_world*vec4(a_position,1.0);
            }
        """
        private const val FRAGMENT="""
            #ifdef GL_ES
            precision mediump float;
            #endif
            uniform sampler2D u_corona;
            uniform float u_cycle;
            uniform float u_seed;
            varying vec2 v_uv;
            vec2 polar(float angle,float radius){
                return vec2(cos(angle),sin(angle))*radius*.5+.5;
            }
            void main(){
                vec2 p=v_uv*2.0-1.0;
                float d=length(p);
                if(d>=1.0||d<.001)discard;
                float a=atan(p.y,p.x);
                float t=u_cycle;
                float seed=u_seed;
                // Integer cycle harmonics ensure no jump at the clock wrap.
                // These bend the ray paths instead of rotating the disk as a whole.
                float bend=.14*sin(5.0*a-19.0*t+8.0*d+seed)
                    +.075*sin(11.0*a+31.0*t-14.0*d+seed);
                float bend2=.12*sin(7.0*a+23.0*t-9.0*d+seed)
                    +.06*sin(13.0*a-17.0*t+12.0*d);
                float flow1=a+t+.24*sin(3.0*a+7.0*t+seed)+bend;
                float flow2=a-2.0*t+seed+bend2;
                // Travelling brightness and slight radial expansion of the filaments.
                float wave1=sin(25.0*d-24.0*t+3.0*a+seed);
                float wave2=sin(31.0*d-19.0*t-5.0*a+seed);
                float envelope=smoothstep(.29,.43,d);
                float r1=clamp(d-.023*wave1*envelope,0.0,.999);
                float r2=clamp(d-.030*wave2*envelope,0.0,.999);
                vec4 first=texture2D(u_corona,polar(flow1,r1));
                vec4 second=texture2D(u_corona,polar(flow2,r2));
                float p1=.88+.20*wave1;
                float p2=.84+.23*wave2;
                float mixWeight=.36+.08*sin(9.0*t+3.0*a+seed);
                float opacity=mix(first.a*p1,second.a*p2,mixWeight);
                float limb=exp(-abs(d-.345)*18.0);
                float hot=limb*(.5+.5*sin(7.0*a-21.0*t+seed));
                vec3 colour=mix(first.rgb,second.rgb,mixWeight);
                colour=mix(colour,vec3(1.0),hot*.12);
                gl_FragColor=vec4(colour,clamp(opacity*(1.0-smoothstep(.88,1.0,d)),0.0,1.0));
            }
        """
    }
}
