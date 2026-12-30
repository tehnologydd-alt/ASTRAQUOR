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
import com.badlogic.gdx.math.Matrix3
import com.badlogic.gdx.math.Vector3

/** Transparent shell above the terrain. Forward-lit cloud opacity and a
 * view-dependent atmospheric limb, not a camera-facing painted halo. */
internal class PlanetAtmosphereShader(private val program:ShaderProgram):Shader{
    val sun=Vector3(0f,1f,0f)
    val starTint=Vector3(1f,1f,1f)
    val atmosphere=Vector3(.32f,.66f,1f)
    var cloudPhase=0f
    var cloudSeed=0f
    private val normalMatrix=Matrix3()
    private lateinit var context:RenderContext
    override fun init(){}
    override fun canRender(instance:Renderable)=true
    override fun compareTo(other:Shader)=0
    override fun begin(camera:Camera,context:RenderContext){
        this.context=context
        program.bind()
        program.setUniformMatrix("u_projView",camera.combined)
        program.setUniformf("u_camera",camera.position)
        program.setUniformf("u_sun",sun)
        program.setUniformf("u_starTint",starTint)
        program.setUniformf("u_atmosphere",atmosphere)
        program.setUniformf("u_cloudPhase",cloudPhase)
        program.setUniformf("u_cloudSeed",cloudSeed)
        context.setDepthTest(GL20.GL_LEQUAL)
        context.setDepthMask(false)
        context.setCullFace(GL20.GL_BACK)
        context.setBlending(true,GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA)
    }
    override fun render(renderable:Renderable){
        val tile=renderable.material.get(TextureAttribute.Diffuse) as TextureAttribute
        program.setUniformi("u_clouds",context.textureBinder.bind(tile.textureDescription))
        program.setUniformMatrix("u_world",renderable.worldTransform)
        normalMatrix.set(renderable.worldTransform).inv().transpose()
        program.setUniformMatrix("u_normalMatrix",normalMatrix)
        renderable.meshPart.render(program)
    }
    override fun end(){}
    override fun dispose(){program.dispose()}
    class Provider(private val shader:PlanetAtmosphereShader):BaseShaderProvider(){
        override fun createShader(renderable:Renderable):Shader=shader
    }
    companion object{
        fun create():PlanetAtmosphereShader?{
            val p=ShaderProgram(VERTEX,FRAGMENT)
            if(!p.isCompiled){Gdx.app.error("Altair","Planet atmosphere fallback: "+p.log);p.dispose();return null}
            return PlanetAtmosphereShader(p)
        }
        private const val VERTEX="""
            attribute vec3 a_position;
            attribute vec3 a_normal;
            attribute vec2 a_texCoord0;
            uniform mat4 u_projView;
            uniform mat4 u_world;
            uniform mat3 u_normalMatrix;
            varying vec3 v_normal;
            varying vec3 v_worldPos;
            varying vec2 v_uv;
            void main(){
                vec4 world=u_world*vec4(a_position,1.0);
                v_worldPos=world.xyz;
                v_normal=normalize(u_normalMatrix*a_normal);
                v_uv=a_texCoord0;
                gl_Position=u_projView*world;
            }
        """
        private const val FRAGMENT="""
            #ifdef GL_ES
            precision highp float;
            #endif
            uniform sampler2D u_clouds;
            uniform float u_cloudPhase,u_cloudSeed;
            uniform vec3 u_camera;
            uniform vec3 u_sun;
            uniform vec3 u_starTint;
            uniform vec3 u_atmosphere;
            varying vec3 v_normal;
            varying vec3 v_worldPos;
            varying vec2 v_uv;
            void main(){
                vec3 n=normalize(v_normal);
                vec3 view=normalize(u_camera-v_worldPos);
                float sunshine=dot(n,normalize(u_sun));
                float day=smoothstep(-.12,.22,sunshine);
                float lit=max(0.0,sunshine);
                float limb=pow(1.0-max(0.0,dot(n,view)),3.2);
                // Advect two cloud fields independently. Periodic distortion
                // changes their silhouettes and density without resetting a clock.
                float a=v_uv.x*6.283185;
                float pole=sin(v_uv.y*3.141593);
                float phase=u_cloudPhase;
                vec2 flow=vec2(.025*sin(a*3.0+v_uv.y*15.0-phase+u_cloudSeed),
                    .023*sin(a*5.0-v_uv.y*11.0+phase*2.0))*pole;
                vec2 upperFlow=vec2(.040*sin(a*2.0+v_uv.y*9.0+phase*2.0),
                    .035*sin(a*4.0+v_uv.y*17.0-phase+u_cloudSeed))*pole;
                vec4 lower=texture2D(u_clouds,vec2(v_uv.x+flow.x,clamp(v_uv.y+flow.y,0.0,1.0)));
                vec4 upper=texture2D(u_clouds,vec2(v_uv.x+.31+upperFlow.x+phase/6.283185,clamp(v_uv.y+upperFlow.y,0.0,1.0)));
                float shape=.055*sin(a*9.0+v_uv.y*29.0+phase+u_cloudSeed)+.035*sin(a*3.0-v_uv.y*19.0-phase*2.0);
                float low=smoothstep(.08,.68,lower.a+shape*pole);
                float high=smoothstep(.12,.68,upper.a-shape*pole)*.46;
                float density=1.0-(1.0-low*.79)*(1.0-high);
                float ca=density*(.16+.84*day);
                vec3 pigment=mix(lower.rgb,upper.rgb,high/max(low+high,.001));
                vec3 cc=pigment*(vec3(.045,.055,.075)+u_starTint*(.24+.76*lit)*day);
                float aa=(.018+.46*limb)*(.04+.96*day);
                vec3 ac=u_atmosphere*(.10+.90*day)*(.55+.45*lit);
                float alpha=ca+aa*(1.0-ca);
                vec3 color=(cc*ca+ac*aa*(1.0-ca))/max(alpha,.0001);
                gl_FragColor=vec4(clamp(color,0.0,1.0),clamp(alpha,0.0,1.0));
            }
        """
    }
}
