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
    var cloudBias=0f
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
        program.setUniformf("u_cloudBias",cloudBias)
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
            varying vec3 v_sphere;
            void main(){
                vec4 world=u_world*vec4(a_position,1.0);
                v_worldPos=world.xyz;
                v_normal=normalize(u_normalMatrix*a_normal);
                v_sphere=normalize(a_position);
                gl_Position=u_projView*world;
            }
        """
        private const val FRAGMENT="""
            #ifdef GL_ES
            precision highp float;
            #endif
            uniform sampler2D u_clouds;
            uniform float u_cloudPhase,u_cloudSeed,u_cloudBias;
            uniform vec3 u_camera;
            uniform vec3 u_sun;
            uniform vec3 u_starTint;
            uniform vec3 u_atmosphere;
            varying vec3 v_normal;
            varying vec3 v_worldPos;
            varying vec3 v_sphere;
            // Continuous value noise in 3D from a single small repeatable
            // random lattice. No seams at the poles or baked cloud patterns.
            float noise3(vec3 p){
                vec3 cell=floor(p);vec3 f=fract(p);
                f=f*f*(3.0-2.0*f);
                vec2 uv=(cell.xy+f.xy+vec2(37.0,17.0)*cell.z+.5)/128.0;
                float a=texture2D(u_clouds,uv).r;
                float b=texture2D(u_clouds,uv+vec2(37.0,17.0)/128.0).r;
                return mix(a,b,f.z);
            }
            vec3 rotateY(vec3 q,float a){
                float c=cos(a),s=sin(a);
                return vec3(c*q.x+s*q.z,q.y,-s*q.x+c*q.z);
            }
            void main(){
                vec3 n=normalize(v_normal);
                vec3 view=normalize(u_camera-v_worldPos);
                float sunshine=dot(n,normalize(u_sun));
                float day=smoothstep(-.12,.22,sunshine);
                float lit=max(0.0,sunshine);
                float limb=pow(1.0-max(0.0,dot(n,view)),3.2);
                vec3 q=normalize(v_sphere);
                float time=u_cloudPhase;
                vec3 seed=vec3(u_cloudSeed, u_cloudSeed*.47, u_cloudSeed*.81);
                // Dense low-altitude clouds rotate and curl; the upper
                // independent thin field moves in the opposite direction.
                vec3 l=rotateY(q,time)*vec3(7.2,9.0,7.2);
                l+=vec3(sin(l.y*.7+time),cos(l.z*.6-time),sin(l.x*.6+time))*.68;
                l+=seed+vec3(cos(time),sin(time),cos(time))*.55;
                float lowField=.57*noise3(l)+.28*noise3(l*2.03+13.0)+.15*noise3(l*4.07-7.0);
                vec3 h=rotateY(q,-time)*vec3(10.0,17.0,10.0);
                h+=vec3(sin(h.y*.37+time),sin(h.z*.31-time),cos(h.x*.43+time))*.92;
                h+=seed.yzx+vec3(41.0,19.0,57.0)+vec3(sin(time),cos(time),sin(time))*.8;
                float highField=.68*noise3(h)+.32*noise3(h*2.9+9.0);
                float bias=clamp(u_cloudBias,-.2,.2)*.14;
                float low=smoothstep(.46+bias,.64+bias,lowField);
                float high=.40*smoothstep(.43+bias,.67+bias,highField);
                float ca=low+(1.0-low)*high;
                vec3 lower=mix(vec3(.66,.71,.78),vec3(1.0,.99,.96),smoothstep(.46,.75,lowField));
                vec3 upper=vec3(.91,.94,1.0);
                vec3 pigment=(upper*high+lower*low*(1.0-high))/max(ca,.001);
                vec3 cc=pigment*(vec3(.028,.035,.052)+u_starTint*(.24+.76*lit)*day);
                float aa=(.018+.46*limb)*(.04+.96*day);
                vec3 ac=u_atmosphere*(.10+.90*day)*(.55+.45*lit);
                float alpha=ca+aa*(1.0-ca);
                vec3 color=(cc*ca+ac*aa*(1.0-ca))/max(alpha,.0001);
                gl_FragColor=vec4(clamp(color,0.0,1.0),clamp(alpha,0.0,1.0));
            }
        """
    }
}
