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
                vec4 cloud=texture2D(u_clouds,v_uv);
                float ca=cloud.a*(.16+.84*day);
                vec3 cc=cloud.rgb*(vec3(.045,.055,.075)+u_starTint*(.24+.76*lit)*day);
                float aa=(.018+.46*limb)*(.04+.96*day);
                vec3 ac=u_atmosphere*(.10+.90*day)*(.55+.45*lit);
                float alpha=ca+aa*(1.0-ca);
                vec3 color=(cc*ca+ac*aa*(1.0-ca))/max(alpha,.0001);
                gl_FragColor=vec4(clamp(color,0.0,1.0),clamp(alpha,0.0,1.0));
            }
        """
    }
}
