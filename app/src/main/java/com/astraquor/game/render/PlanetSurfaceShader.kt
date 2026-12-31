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

/** Height is kept in the diffuse texture's alpha, not opacity. Calculate
 * a per-pixel surface normal so craters respond to the actual star light. */
internal class PlanetSurfaceShader(private val program:ShaderProgram):Shader{
    var lavaTime=0f
    var gasTime=0f
    var citySeed=0f
    var cityEnabled=0f
    val sun=Vector3(0f,1f,0f)
    val sunTint=Vector3(.91f,.90f,.86f)
    val secondSun=Vector3(0f,1f,0f)
    val secondTint=Vector3()
    var secondStrength=0f
    private val normalMatrix=Matrix3()
    private lateinit var context:RenderContext
    override fun init(){}
    override fun canRender(instance:Renderable)=true
    override fun compareTo(other:Shader)=0
    override fun begin(camera:Camera,context:RenderContext){
        this.context=context
        program.bind()
        program.setUniformMatrix("u_projView",camera.combined)
        program.setUniformf("u_sun",sun)
        program.setUniformf("u_camera",camera.position)
        program.setUniformf("u_sunTint",sunTint)
        program.setUniformf("u_secondSun",secondSun)
        program.setUniformf("u_secondTint",secondTint)
        program.setUniformf("u_secondStrength",secondStrength)
        program.setUniformf("u_lavaTime",lavaTime)
        program.setUniformf("u_gasTime",gasTime)
        program.setUniformf("u_citySeed",citySeed)
        program.setUniformf("u_cityEnabled",cityEnabled)
        context.setDepthTest(GL20.GL_LEQUAL)
        context.setDepthMask(true)
        context.setCullFace(GL20.GL_BACK)
        context.setBlending(false,GL20.GL_ONE,GL20.GL_ZERO)
    }
    override fun render(renderable:Renderable){
        val material=renderable.material
        val tile=material.get(TextureAttribute.Diffuse) as TextureAttribute
        program.setUniformi("u_colorHeight",context.textureBinder.bind(tile.textureDescription))
        val texture=tile.textureDescription.texture
        program.setUniformf("u_texel",1f/texture.width,1f/texture.height)
        val kind=material.id.removePrefix("PLANET_").toFloatOrNull()?:4f
        program.setUniformf("u_kind",kind)
        program.setUniformMatrix("u_world",renderable.worldTransform)
        normalMatrix.set(renderable.worldTransform).inv().transpose()
        program.setUniformMatrix("u_normalMatrix",normalMatrix)
        renderable.meshPart.render(program)
    }
    override fun end(){}
    override fun dispose(){program.dispose()}
    class Provider(private val shader:PlanetSurfaceShader):BaseShaderProvider(){
        override fun createShader(renderable:Renderable):Shader=shader
    }
    companion object{
        fun create():PlanetSurfaceShader?{
            val p=ShaderProgram(VERTEX,FRAGMENT)
            if(!p.isCompiled){Gdx.app.error("Altair","Planet relief shader fallback: "+p.log);p.dispose();return null}
            return PlanetSurfaceShader(p)
        }
        private const val VERTEX="""
            attribute vec3 a_position;
            attribute vec3 a_normal;
            attribute vec2 a_texCoord0;
            uniform mat4 u_projView;
            uniform mat4 u_world;
            uniform mat3 u_normalMatrix;
            varying vec3 v_local;
            varying vec3 v_worldPos;
            varying vec3 v_normal;
            varying vec2 v_uv;
            void main(){
                v_local=normalize(a_position);
                v_normal=normalize(u_normalMatrix*a_normal);
                v_uv=a_texCoord0;
                vec4 world=u_world*vec4(a_position,1.0);
                v_worldPos=world.xyz;
                gl_Position=u_projView*world;
            }
        """
        private const val FRAGMENT="""
            #ifdef GL_ES
            precision highp float;
            #endif
            uniform sampler2D u_colorHeight;
            uniform vec2 u_texel;
            uniform float u_kind,u_lavaTime,u_gasTime,u_citySeed,u_cityEnabled;
            uniform vec3 u_sun;
            uniform vec3 u_sunTint,u_secondSun,u_secondTint;
            uniform float u_secondStrength;
            uniform vec3 u_camera;
            uniform mat3 u_normalMatrix;
            varying vec3 v_local;
            varying vec3 v_worldPos;
            varying vec3 v_normal;
            varying vec2 v_uv;
            void main(){
                vec2 pigmentUV=v_uv;
                if(u_kind>1.5&&u_kind<2.5){
                    // Smooth differential rotation: neighbouring atmospheric jets
                    // travel east and west with different velocities.
                    float latitude=v_uv.y;
                    float band=sin(latitude*39.0+u_citySeed*.23);
                    float jet=sin(latitude*22.0+u_citySeed*.11);
                    float drift=u_gasTime*(.0012+.0022*band+.0009*jet);
                    float longitude=v_uv.x*6.2831853;
                    float poles=smoothstep(.015,.12,latitude)*(1.0-smoothstep(.88,.985,latitude));
                    float eddy=sin(longitude*5.0+latitude*40.0-u_gasTime*.095+u_citySeed)
                              +.48*sin(longitude*9.0-latitude*27.0+u_gasTime*.063);
                    float wave=sin(longitude*3.0+latitude*19.0+u_gasTime*.042);
                    pigmentUV.x=fract(v_uv.x+drift+.007*eddy*poles);
                    pigmentUV.y=clamp(latitude+poles*(.0045*eddy+.0035*wave),.001,.999);
                }
                vec4 tile=texture2D(u_colorHeight,pigmentUV);
                // A wider central difference smooths pixel quantization, without
                // painting random roughness onto the flat parts of the planet.
                vec2 du=vec2(u_texel.x*1.6,0.0);
                vec2 dv=vec2(0.0,u_texel.y*1.6);
                float sx=(texture2D(u_colorHeight,v_uv+du).a-texture2D(u_colorHeight,v_uv-du).a)/1.6;
                float sy=(texture2D(u_colorHeight,v_uv+dv).a-texture2D(u_colorHeight,v_uv-dv).a)/1.6;
                vec3 q=normalize(v_local);
                vec3 east=vec3(q.z,0.0,-q.x);
                float polar=length(east);
                east=polar>.0001?east/polar:vec3(1.0,0.0,0.0);
                vec3 south=normalize(cross(east,q));
                vec3 n=normalize(v_normal);
                float strength=u_kind<.5?2.4:(u_kind<1.5?1.65:(u_kind<2.5?0.0:(u_kind<3.5?2.9:2.55)));
                vec3 tangent=normalize(u_normalMatrix*east);
                vec3 bitangent=normalize(u_normalMatrix*south);
                // Limit slopes, not elevation: trenches and crater rims keep their
                // shape but cannot turn into exaggerated waves or glitter.
                float resolution=clamp(1.0/(1024.0*u_texel.x),0.5,2.0);
                vec2 slope=resolution*strength*vec2(sx*smoothstep(.05,.30,polar),sy);
                slope*=min(1.0,.39/max(length(slope),.00001));
                n=normalize(n-slope.x*tangent-slope.y*bitangent);
                float lit=max(0.0,dot(n,normalize(u_sun)));
                float macro=max(0.0,dot(normalize(v_normal),normalize(u_sun)));
                // The terminator still follows the planet, not a baked light direction.
                float day=smoothstep(-.08,.10,dot(normalize(v_normal),normalize(u_sun)));
                // Fine continuous spherical pigment detail remains sharp
                // under magnification; it does not alter the terrain normal.
                // This is separate from the height field used for real relief.
                float speckle=sin(q.x*293.0+sin(q.z*177.0))*sin(q.y*251.0+q.z*109.0);
                float fleck=sin(q.z*527.0+q.y*73.0)*sin(q.x*419.0+q.y*201.0);
                float landTint=smoothstep(.02,.14,tile.g-tile.b);
                float amplitude=u_kind<.5?.040:(u_kind<1.5?.012+.027*landTint:(u_kind<2.5?.008:.026));
                vec3 pigment=tile.rgb*(1.0+amplitude*(speckle*.7+fleck*.3));
                float secondDay=smoothstep(-.08,.10,dot(normalize(v_normal),normalize(u_secondSun)))*u_secondStrength;
                float secondLit=max(0.0,dot(n,normalize(u_secondSun)));
                vec3 color=pigment*(vec3(.12,.13,.15)+u_sunTint*lit*day+u_secondTint*secondLit*secondDay);
                if(u_kind<.5){
                    float lava=smoothstep(.18,.48,tile.r-tile.g);
                    float flow=.72+.28*sin(q.x*11.0+q.z*17.0+sin(q.y*13.0)-u_lavaTime);
                    color+=tile.rgb*lava*(.30+.38*flow);
                }
                if(u_kind>.5&&u_kind<1.5){
                    // Cities follow land and the actual terminator, never the camera.
                    // Low-frequency clusters plus irregular street-sized lights.
                    float night=1.0-smoothstep(-.28,-.04,dot(normalize(v_normal),normalize(u_sun)));
                    night*=1.0-clamp(secondDay*2.0,0.0,1.0);
                    if(night>.003&&u_cityEnabled>.5){
                        float land=smoothstep(-.025,.08,tile.r-tile.b)*smoothstep(.448,.464,tile.a);
                        land*=1.0-smoothstep(.75,.97,abs(q.y));
                        float cluster=.5+.5*sin(q.x*30.0+q.z*19.0+u_citySeed+2.2*sin(q.y*16.0+q.z*8.0));
                        cluster*=.60+.40*sin(q.y*37.0-q.z*23.0+u_citySeed*1.7);
                        float urban=smoothstep(.43,.81,cluster)*land;
                        vec3 grid=q*vec3(310.0,270.0,290.0)+vec3(sin(q.z*42.0),sin(q.x*36.0),sin(q.y*48.0))*2.8;
                        vec3 cell=floor(grid);
                        float rand=fract(sin(dot(cell,vec3(12.9898,78.233,43.71))+u_citySeed)*43758.5453);
                        vec3 offset=fract(grid)-vec3(.25+.50*rand,.30+.40*fract(rand*7.3),.25+.50*fract(rand*11.7));
                        float point=1.0-smoothstep(.09,.31,length(offset));
                        float roads=pow(max(0.0,1.0-min(abs(offset.x),abs(offset.y))*11.0),3.0)*.20;
                        float glow=urban*(.075+point*1.05*step(.28,rand)+roads*.30);
                        color+=vec3(1.0,.66,.22)*night*glow;
                    }
                    // Ocean glint follows real stellar illumination and observer.
                    float water=(1.0-smoothstep(.465,.490,tile.a))*smoothstep(.012,.095,tile.b-tile.r);
                    vec3 view=normalize(u_camera-v_worldPos);
                    vec3 halfRay=normalize(normalize(u_sun)+view);
                    float spec=pow(max(0.0,dot(normalize(v_normal),halfRay)),45.0);
                    float fresnel=pow(1.0-max(0.0,dot(normalize(v_normal),view)),4.0);
                    color+=water*day*(u_sunTint*spec*.20+vec3(.025,.055,.075)*fresnel);
                }
                color+=tile.rgb*.025*macro;
                gl_FragColor=vec4(clamp(color,0.0,1.0),1.0);
            }
        """
    }
}
