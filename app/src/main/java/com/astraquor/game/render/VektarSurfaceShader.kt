package com.astraquor.game.render

import com.badlogic.gdx.graphics.Camera
import com.badlogic.gdx.graphics.Texture
import com.astraquor.game.model.SolarField
import com.astraquor.game.model.SolarRay
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g3d.Renderable
import com.badlogic.gdx.graphics.g3d.Shader
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute
import com.badlogic.gdx.graphics.g3d.utils.BaseShaderProvider
import com.badlogic.gdx.graphics.g3d.utils.RenderContext
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Matrix3

/** Per-fragment metallic/roughness shading with analytical studio reflections.
 * No cubemap or baked AO is implied. All solid surfaces write depth. */
class VektarSurfaceShader(private val program:ShaderProgram,private val sunlight:()->SolarField?={null},private val scorch:()->Texture?={null}):Shader{
    private val normalMatrix=Matrix3()
    private lateinit var renderContext:RenderContext
    override fun init(){}
    override fun canRender(instance:Renderable)=true
    override fun compareTo(other:Shader)=0
    override fun begin(camera:Camera,context:RenderContext){
        renderContext=context
        program.bind()
        program.setUniformMatrix("u_projView",camera.combined)
        program.setUniformf("u_eye",camera.position)
        val field=sunlight()
        program.setUniformf("u_solarEnabled",if(field!=null)1f else 0f)
        fun upload(direction:String,radiance:String,ray:SolarRay?,gain:Float){
            if(ray==null){
                program.setUniformf(direction,0f,1f,0f);program.setUniformf(radiance,0f,0f,0f)
            }else{
                val c=ray.colour;val power=ray.strength*gain
                program.setUniformf(direction,ray.x,ray.y,ray.z)
                program.setUniformf(radiance,c.r*power,c.g*power,c.b*power)
            }
        }
        upload("u_sunDirection","u_sunRGB",field?.rays?.getOrNull(0),3.2f)
        upload("u_secondDirection","u_secondRGB",field?.rays?.getOrNull(1),2.0f)
        val tint=field?.ambient
        program.setUniformf("u_skyTint",tint?.r?:1f,tint?.g?:1f,tint?.b?:1f)
        context.setDepthTest(GL20.GL_LEQUAL)
        context.setDepthMask(true)
        context.setCullFace(GL20.GL_NONE)
        context.setBlending(false,GL20.GL_ONE,GL20.GL_ZERO)
    }
    override fun render(renderable:Renderable){
        val material=renderable.material
        val damage=scorch()
        program.setUniformf("u_scorchEnabled",if(damage!=null)1f else 0f)
        if(damage!=null)program.setUniformi("u_scorchMask",renderContext.textureBinder.bind(damage))
        val civil=material.id.startsWith("CIV_ART_")
        val art=material.id.startsWith("SIRAN_ART_")
        val targon=material.id.startsWith("TARGON_ART_")
        val elior=material.id.startsWith("ELIOR_ART_")
        val arkon=material.id.startsWith("ARKON_ART_")
        val surface=VektarFleet.Surface.entries.firstOrNull{it.name==material.id.removePrefix("CIV_ART_").removePrefix("SIRAN_ART_").removePrefix("TARGON_ART_").removePrefix("ELIOR_ART_").removePrefix("ARKON_ART_")}?:VektarFleet.Surface.HULL
        program.setUniformf("u_art",if(arkon)4f else if(elior)3f else if(targon)2f else if(art)1f else 0f)
        program.setUniformf("u_civil",if(civil)CivilianArmor.style(surface).toFloat() else 0f)
        program.setUniformf("u_expSide",if(arkon&&ArkonExpedition.decal(surface))1f else 0f)
        program.setUniformf("u_expPaint",if(surface.name.startsWith("ARKON_EXP_"))1f else 0f)
        program.setUniformf("u_navTime",((System.nanoTime()/1_000_000L)%2400L)/2400f)
        if(civil||art||targon||elior||arkon){
            val tile=material.get(TextureAttribute.Diffuse) as TextureAttribute
            program.setUniformi("u_armor",renderContext.textureBinder.bind(tile.textureDescription))
        }
        val rgb=surface.rgb
        val metal=when(surface){
            VektarFleet.Surface.GLASS,VektarFleet.Surface.ELIOR_GLASS,VektarFleet.Surface.ARKON_GLASS->.12f
            VektarFleet.Surface.ARKON_BADGE_BACK->.08f
            VektarFleet.Surface.RED,VektarFleet.Surface.RED_ALT->.48f
            VektarFleet.Surface.VENT,VektarFleet.Surface.SEAM->.18f
            else->.84f
        }
        val rough=when(surface){
            VektarFleet.Surface.EDGE->.24f
            VektarFleet.Surface.SIRAN_PANEL->.29f
            VektarFleet.Surface.TARGON_ARMOR->.46f
            VektarFleet.Surface.TARGON_OCHRE->.35f
            VektarFleet.Surface.ELIOR_HULL->.22f
            VektarFleet.Surface.ELIOR_PLATE->.19f
            VektarFleet.Surface.ELIOR_TRIM->.18f
            VektarFleet.Surface.ELIOR_MOUNT->.27f
            VektarFleet.Surface.ELIOR_VENT->.72f
            VektarFleet.Surface.ELIOR_GLASS->.12f
            VektarFleet.Surface.ARKON_NOZZLE_METAL->.31f
            VektarFleet.Surface.ARKON_NOZZLE_RIM->.24f
            VektarFleet.Surface.ARKON_NOZZLE_LINER->.55f
            VektarFleet.Surface.ARKON_BADGE_BACK->.68f
            VektarFleet.Surface.GLASS->.16f
            VektarFleet.Surface.NOZZLE_RIM,VektarFleet.Surface.FASTENER->.31f
            VektarFleet.Surface.RED,VektarFleet.Surface.RED_ALT->.33f
            VektarFleet.Surface.VENT,VektarFleet.Surface.SEAM->.84f
            else->if(civil).31f else .43f
        }
        val emission=when(surface){
            VektarFleet.Surface.MARK->0f
            VektarFleet.Surface.SIRAN_AMBER->1.2f
            VektarFleet.Surface.TARGON_LIGHT->1.35f
            VektarFleet.Surface.TARGON_ENGINE->1.8f
            VektarFleet.Surface.ELIOR_LIGHT->2.0f
            VektarFleet.Surface.ELIOR_ENGINE,VektarFleet.Surface.ARKON_ENGINE->1.8f
            VektarFleet.Surface.ARKON_BLUE,VektarFleet.Surface.ARKON_EXHAUST_RING->2.5f
            VektarFleet.Surface.ARKON_SHIELD->1f
            VektarFleet.Surface.ARKON_AMBER->1.5f
            VektarFleet.Surface.ARKON_EXP_HANGAR_LAMP->.85f
            VektarFleet.Surface.SIDE_LIGHT,VektarFleet.Surface.LIGHT,VektarFleet.Surface.SIRAN_LIGHT->2.7f
            VektarFleet.Surface.ENGINE,VektarFleet.Surface.SIRAN_ENGINE->1.8f
            else->0f
        }
        val diffuse=material.get(ColorAttribute.Diffuse) as? ColorAttribute
        if((surface==VektarFleet.Surface.ENGINE||surface==VektarFleet.Surface.SIRAN_ENGINE||surface==VektarFleet.Surface.TARGON_ENGINE||surface==VektarFleet.Surface.ELIOR_ENGINE||surface==VektarFleet.Surface.ARKON_ENGINE||surface==VektarFleet.Surface.ARKON_EXHAUST_RING||surface==VektarFleet.Surface.ARKON_SHIELD)&&diffuse!=null)
            program.setUniformf("u_base",diffuse.color.r,diffuse.color.g,diffuse.color.b)
        else program.setUniformf("u_base",((rgb shr 16)and 255)/255f,((rgb shr 8)and 255)/255f,(rgb and 255)/255f)
        program.setUniformf("u_properties",metal,rough,emission,if(VektarMetal.applies(surface))1f else 0f)
        program.setUniformf("u_mark",if(surface==VektarFleet.Surface.MARK)1f else 0f)
        program.setUniformMatrix("u_world",renderable.worldTransform)
        normalMatrix.set(renderable.worldTransform).inv().transpose()
        program.setUniformMatrix("u_normalMatrix",normalMatrix)
        renderable.meshPart.render(program)
    }
    override fun end(){}
    override fun dispose(){program.dispose()}
    class Provider(private val sunlight:()->SolarField?={null}):BaseShaderProvider(){
        var scorchMask:Texture?=null
        override fun createShader(renderable:Renderable):Shader{
            val program=ShaderProgram(VERTEX,FRAGMENT)
            if(!program.isCompiled){
                val log=program.log;program.dispose()
                throw IllegalStateException("Vektar surface shader: "+log)
            }
            return VektarSurfaceShader(program,sunlight){scorchMask}
        }
    }
    companion object {
        private const val VERTEX="""
            attribute vec3 a_position;
            attribute vec3 a_normal;
            attribute vec2 a_texCoord0;
            uniform mat4 u_projView;
            uniform mat4 u_world;
            uniform mat3 u_normalMatrix;
            varying vec2 v_expUv;
            varying vec3 v_local;
            varying vec3 v_localNormal;
            varying vec3 v_world;
            varying vec3 v_normal;
            void main(){
                v_local=a_position;v_localNormal=a_normal;v_expUv=a_texCoord0;
                vec4 world=u_world*vec4(a_position,1.0);
                v_world=world.xyz;v_normal=normalize(u_normalMatrix*a_normal);
                gl_Position=u_projView*world;
            }
        """
        private const val FRAGMENT="""
            #ifdef GL_ES
            precision highp float;
            #endif
            uniform vec3 u_eye;
            uniform float u_solarEnabled;
            uniform vec3 u_sunDirection;
            uniform vec3 u_sunRGB;
            uniform vec3 u_secondDirection;
            uniform vec3 u_secondRGB;
            uniform vec3 u_skyTint;
            uniform vec3 u_base;
            uniform vec4 u_properties;
            uniform float u_mark;
            uniform float u_art;
            uniform float u_civil;
            uniform float u_expSide,u_expPaint,u_navTime;
            uniform sampler2D u_armor;
            uniform sampler2D u_scorchMask;
            uniform float u_scorchEnabled;
            uniform mat3 u_normalMatrix;
            varying vec2 v_expUv;
            varying vec3 v_local;
            varying vec3 v_localNormal;
            varying vec3 v_world;
            varying vec3 v_normal;
            const float PI=3.14159265;
            float hash(vec2 p){return fract(sin(dot(p,vec2(127.1,311.7)))*43758.5453);}
            float panel(vec2 uv){
                vec2 p=uv*vec2(3.1,1.65);
                p.x+=floor(p.y)*0.5;
                vec2 f=fract(p);
                float e=min(min(f.x,1.0-f.x),min(f.y,1.0-f.y));
                float groove=smoothstep(.012,.045,e);
                float edge=1.0-smoothstep(.025,.065,abs(e-.050));
                return groove*.77+edge*.16;
            }
            vec3 studio(vec3 r,float rough){
                float key=pow(max(dot(r,normalize(vec3(-.52,.81,.27))),0.0),mix(72.0,5.0,rough));
                float rim=pow(max(dot(r,normalize(vec3(.71,.48,-.51))),0.0),mix(100.0,8.0,rough));
                float strip=pow(max(1.0-abs(r.y-.48),0.0),mix(28.0,4.0,rough))*
                    smoothstep(-.35,.65,r.x);
                return vec3(.035,.044,.070)+vec3(.85,.91,1.0)*key*1.4+
                    vec3(.70,.80,1.0)*rim*.85+vec3(.72,.75,.80)*strip*.8;
            }
            vec3 brdf(vec3 n,vec3 v,vec3 l,vec3 base,float metal,float rough,vec3 radiance){
                vec3 h=normalize(v+l);
                float nl=max(dot(n,l),0.0),nv=max(dot(n,v),.001),nh=max(dot(n,h),0.0);
                float vh=max(dot(v,h),0.0);
                float a=rough*rough;float a2=a*a;
                float den=nh*nh*(a2-1.0)+1.0;
                float D=a2/(PI*den*den+.0001);
                float k=(rough+1.0)*(rough+1.0)/8.0;
                float G=nv/(nv*(1.0-k)+k)*nl/(nl*(1.0-k)+k);
                vec3 f0=mix(vec3(.04),base,metal);
                vec3 F=f0+(1.0-f0)*pow(1.0-vh,5.0);
                vec3 spec=D*G*F/max(4.0*nl*nv,.001);
                return ((1.0-F)*(1.0-metal)*base/PI+spec)*radiance*nl;
            }
            // Match HullScorch's 64x64x144 voxels, arranged in 8 columns.
            vec2 scorchSlice(vec2 xy,float z){
                vec2 tile=vec2(mod(z,8.0),floor(z/8.0));
                vec2 pixel=tile*64.0+clamp(xy,vec2(0.0),vec2(63.0))+vec2(.5);
                return texture2D(u_scorchMask,pixel/vec2(512.0,1152.0)).rg;
            }
            vec2 scorchAt(vec3 p){
                if(any(greaterThan(abs(p),vec3(4.0,4.0,9.0))))return vec2(0.0);
                vec3 g=(p+vec3(4.0,4.0,9.0))*8.0-vec3(.5);
                float z=clamp(g.z,0.0,143.0);
                return mix(scorchSlice(g.xy,floor(z)),scorchSlice(g.xy,min(143.0,floor(z)+1.0)),fract(z));
            }
            void main(){
                if(u_mark>.5){gl_FragColor=vec4(1.0);return;}
                if(u_properties.z>0.0){
                    gl_FragColor=vec4(clamp(u_base*u_properties.z,0.0,1.0),1.0);return;
                }
                vec3 n=normalize(v_normal);
                if(!gl_FrontFacing)n=-n;
                vec3 v=normalize(u_eye-v_world);
                vec3 ln=abs(normalize(v_localNormal));
                vec2 uv;vec3 tu;vec3 tv;
                if(ln.y>=ln.x && ln.y>=ln.z){uv=v_local.xz;tu=vec3(1,0,0);tv=vec3(0,0,1);}
                else if(ln.x>=ln.z){uv=v_local.yz;tu=vec3(0,1,0);tv=vec3(0,0,1);}
                else {uv=v_local.xy;tu=vec3(1,0,0);tv=vec3(0,1,0);}
                float tex=u_properties.w;
                float p=panel(uv);
                float du=(panel(uv+vec2(.008,0.0))-panel(uv-vec2(.008,0.0)));
                float dv=(panel(uv+vec2(0.0,.008))-panel(uv-vec2(0.0,.008)));
                n=normalize(n-tex*.29*(normalize(u_normalMatrix*tu)*du+normalize(u_normalMatrix*tv)*dv));
                float grain=hash(floor(uv*180.0));
                float shade=mix(1.0,.55+.53*p+.08*grain,tex);
                vec3 base=pow(max(u_base,vec3(.001)),vec3(2.2))*shade;
                float m=u_properties.x,rough=u_properties.y;
                vec3 indicator=vec3(0.0);
                if(u_expSide>.5){
                    vec4 tile=texture2D(u_armor,v_expUv);
                    base=pow(max(tile.rgb,vec3(.001)),vec3(2.2));
                    rough=.58;m=.26;
                    float lamp=1.0-smoothstep(.16,.52,tile.a);
                    // The 0.16 mask marks a nav beacon; other lamps stay lit.
                    float nav=smoothstep(.065,.12,tile.a)*(1.0-smoothstep(.19,.26,tile.a));
                    float flash=smoothstep(.08,.14,u_navTime)*(1.0-smoothstep(.35,.50,u_navTime));
                    float light=lamp*mix(1.0,flash,nav);
                    base=mix(base,base*.15,lamp*(1.0-mix(1.0,flash,nav)));
                    indicator=tile.rgb*light*2.1;
                }else if(u_civil>.5){
                    // Clean alloy, shallow seams, subdued panel variation.
                    vec2 st=uv*.38;
                    vec4 tile=texture2D(u_armor,st);
                    float dx=texture2D(u_armor,st+vec2(.0039,0.0)).a-texture2D(u_armor,st-vec2(.0039,0.0)).a;
                    float dy=texture2D(u_armor,st+vec2(0.0,.0039)).a-texture2D(u_armor,st-vec2(0.0,.0039)).a;
                    n=normalize(n-.085*(normalize(u_normalMatrix*tu)*dx+normalize(u_normalMatrix*tv)*dy));
                    base=pow(clamp(u_base*(.42+.67*tile.r),vec3(.001),vec3(1.0)),vec3(2.2));
                    bool originalSiran=u_civil>1.5&&u_civil<2.5;
                    rough=originalSiran?mix(.42,.27,tile.a):mix(.49,.30,tile.a);
                    m=originalSiran?.78:.72;
                }else if(u_art>.5){
                    // Use the original flat geometric normal for the authored
                    // height tile, not the old generic panel pattern.
                    n=normalize(v_normal);
                    if(!gl_FrontFacing)n=-n;
                    vec2 st=uv*(u_art>3.5?.64:(u_art>2.5?.418:(u_art>1.5?.374:.715)));
                    vec4 tile=texture2D(u_armor,st);
                    float delta=u_art>1.5?.00195:.0039;
                    float dx=texture2D(u_armor,st+vec2(delta,0.0)).a-texture2D(u_armor,st-vec2(delta,0.0)).a;
                    float dy=texture2D(u_armor,st+vec2(0.0,delta)).a-texture2D(u_armor,st-vec2(0.0,delta)).a;
                    n=normalize(n-(u_art>3.5?.22:(u_art>2.5?.32:(u_art>1.5?.62:.40)))*(normalize(u_normalMatrix*tu)*dx+normalize(u_normalMatrix*tv)*dy));
                    float tint=clamp(length(u_base)/.76,.60,1.38);
                    base=pow(clamp(tile.rgb*tint,vec3(.001),vec3(1.0)),vec3(2.2));
                    rough=mix(.68,.27,smoothstep(.29,.78,tile.a));
                    m=mix(.32,.88,smoothstep(.25,.70,tile.a));
                    float gold=smoothstep(.16,.38,tile.r-tile.b)*smoothstep(.56,.80,tile.r);
                    indicator=vec3(.65,.27,.055)*gold*.46;
                    if(u_art>3.5){
                        float painted=step(.22,u_base.r-u_base.b);
                        float chip=smoothstep(.91,.975,tile.r)*(1.0-smoothstep(.64,.75,tile.a));
                        vec3 worn=mix(u_base,vec3(.76,.80,.86),chip*mix(.35,.90,painted));
                        float cavity=mix(.68,1.0,smoothstep(.16,.78,tile.a));
                        base=pow(clamp(worn*(.32+.88*tile.rgb)*cavity,vec3(.001),vec3(1.0)),vec3(2.2));
                        rough=mix(.82,mix(.28,.44,painted),smoothstep(.25,.81,tile.a));
                        rough=mix(rough,.25,chip);
                        m=mix(.27,mix(.86,.38,painted),smoothstep(.25,.79,tile.a));
                        m=mix(m,.91,chip);
                        if(u_expPaint>.5){
                            // Matte ceramic over alloy, with the copper paint
                            // kept visually distinct from the original turrets.
                            rough=max(rough,.46);
                            m=min(m,.44);
                            if(painted<.5)base*=vec3(1.04,1.015,.96);
                        }
                        indicator=vec3(0.0);
                    }else if(u_art>2.5){
                        float cavity=mix(.55,1.0,smoothstep(.20,.77,tile.a));
                        base=pow(clamp(u_base*(.47+.78*tile.r)*cavity,vec3(.001),vec3(1.0)),vec3(2.2));
                        rough=mix(.69,.22,smoothstep(.26,.78,tile.a));
                        m=mix(.31,.88,smoothstep(.25,.75,tile.a));
                        indicator=vec3(0.0);
                    }else if(u_art>1.5){
                        float painted=step(.20,u_base.r-u_base.b);
                        float chip=smoothstep(.90,.965,tile.r)*(1.0-smoothstep(.66,.76,tile.a));
                        vec3 worn=mix(u_base,vec3(.72,.75,.79),chip*.82);
                        float cavity=mix(.48,1.0,smoothstep(.16,.70,tile.a));
                        base=pow(clamp(worn*(.42+tile.r*.98)*cavity,vec3(.001),vec3(1.0)),vec3(2.2));
                        rough=mix(.78,mix(.23,.39,painted),smoothstep(.30,.80,tile.a));
                        rough=mix(rough,.29,chip);
                        m=mix(.42,mix(.92,.38,painted),smoothstep(.30,.74,tile.a));
                        m=mix(m,.93,chip);
                        indicator=vec3(0.0);
                    }
                }
                // Burnt paint is a material property on the actual hull.
                // Darken the existing surface (including panel details), not a
                // separate depth-offset polygon; leave emitters untouched.
                if(u_scorchEnabled>.5){
                    vec2 burn=scorchAt(v_local);
                    float soot=burn.r*(.84+.16*grain);
                    base=mix(base,base*vec3(.24,.12,.07),soot);
                    base=mix(base,base*.13,burn.g);
                    rough=mix(rough,.94,soot);
                    m=mix(m,.08,soot);
                    indicator*=1.0-soot;
                }
                vec3 f0=mix(vec3(.04),base,m);
                vec3 reflection=studio(reflect(-v,n),rough);
                vec3 fresnel=f0+(1.0-f0)*pow(1.0-max(dot(n,v),0.0),5.0);
                vec3 color=base*.18+reflection*fresnel*1.35;
                if(u_solarEnabled>.5){
                    color=base*.21*u_skyTint+reflection*fresnel*.82*u_skyTint;
                    color+=brdf(n,v,normalize(u_sunDirection),base,m,rough,u_sunRGB);
                    if(length(u_secondRGB)>.001)color+=brdf(n,v,normalize(u_secondDirection),base,m,rough,u_secondRGB);
                    color+=brdf(n,v,normalize(vec3(.65,.36,-.65)),base,m,rough,vec3(.54,.61,.72));
                }else{
                    color+=brdf(n,v,normalize(vec3(-.48,.82,.35)),base,m,rough,vec3(3.4,3.25,3.1));
                    color+=brdf(n,v,normalize(vec3(.65,.36,-.65)),base,m,rough,vec3(1.45,1.65,2.1));
                    color+=brdf(n,v,normalize(vec3(.2,-.45,.8)),base,m,rough,vec3(.45,.55,.85));
                }
                // Local artistic bounce only on M7 armor; no global
                // illumination changes for the four NPC fleets.
                if(u_art>3.5){
                    vec3 reactor=vec3(sign(v_local.x)*2.30,0.0,-1.92);
                    vec3 hangar=vec3(sign(v_local.x)*1.95,-.10,.62);
                    vec3 rd=reactor-v_local;
                    vec3 hd=hangar-v_local;
                    float blue=1.0/(1.0+5.0*dot(rd,rd));
                    float amber=1.0/(1.0+4.0*dot(hd,hd));
                    color+=vec3(.018,.15,.32)*blue*(.45+base)*1.4;
                    color+=vec3(.35,.13,.022)*amber*(.40+base)*1.15;
                    color+=base*.055;
                }
                if(u_expPaint>.5)color+=base*.13;
                color+=indicator;
                color=color/(color+vec3(1.0));
                gl_FragColor=vec4(pow(color,vec3(1.0/2.2)),1.0);
            }
        """
    }
}
