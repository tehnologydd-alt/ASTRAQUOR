package com.astraquor.game.render

import com.astraquor.game.model.*
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Two shared GLES meshes: local cloud flashes and open polar curtains. */
internal class PlanetWeatherVisual{
    private val stormShader=ShaderProgram(STORM_VERTEX,STORM_FRAGMENT)
    private val auroraShader=ShaderProgram(AURORA_VERTEX,AURORA_FRAGMENT)
    private val patch=grid(16,16)
    private val curtain=grid(96,12)
    init{
        if(!stormShader.isCompiled)Gdx.app.error("PlanetStorm",stormShader.log)
        if(!auroraShader.isCompiled)Gdx.app.error("Aurora",auroraShader.log)
    }
    private fun grid(cols:Int,rows:Int):Mesh{
        val v=FloatArray((cols+1)*(rows+1)*3);val ix=ShortArray(cols*rows*6)
        var k=0;var n=0
        for(y in 0..rows)for(x in 0..cols){v[k++]=x.toFloat()/cols;v[k++]=y.toFloat()/rows;v[k++]=0f}
        for(y in 0 until rows)for(x in 0 until cols){
            val a=y*(cols+1)+x;val b=a+cols+1
            ix[n++]=a.toShort();ix[n++]=(a+1).toShort();ix[n++]=b.toShort()
            ix[n++]=(a+1).toShort();ix[n++]=(b+1).toShort();ix[n++]=b.toShort()
        }
        return Mesh(true,v.size/3,ix.size,VertexAttribute.Position()).apply{setVertices(v);setIndices(ix)}
    }
    private fun rgb(s:ShaderProgram,name:String,c:Int)=s.setUniformf(name,((c ushr 16) and 255)/255f,((c ushr 8) and 255)/255f,(c and 255)/255f)
    fun draw(cam:PerspectiveCamera,centre:Vector3,radius:Float,p:PlanetWeather.Profile,
        rotation:Quaternion,polarRotation:Quaternion,sun:Vector3,time:Double,visualTime:Double,boost:Float,kind:CelestialKind){
        if(p.atmosphere<=0f||!cam.frustum.sphereInFrustum(centre,radius*1.22f)||radius/centre.len().coerceAtLeast(radius)<.011f)return
        val gl=Gdx.gl
        gl.glEnable(GL20.GL_DEPTH_TEST);gl.glDepthFunc(GL20.GL_LEQUAL);gl.glDepthMask(false);gl.glDisable(GL20.GL_CULL_FACE)
        gl.glEnable(GL20.GL_BLEND);gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE)
        val t=(time%3600.0).toFloat()
        if(stormShader.isCompiled&&p.storm>0f){
            val s=stormShader;s.bind();s.setUniformMatrix("u_proj",cam.combined);s.setUniformf("u_centre",centre)
            s.setUniformf("u_radius",radius*1.022f);s.setUniformf("u_sun",sun)
            rgb(s,"u_colour",when(kind){CelestialKind.VOLCANIC->0xffa980;CelestialKind.ICE->0xb1dfff;else->0xb6d7ff})
            s.setUniformf("u_atmo",p.atmosphere)
            for(cell in PlanetWeather.cells(p,time)){
                val lon=cell.longitude*PI.toFloat()/180f;val lat=cell.latitude*PI.toFloat()/180f
                val normal=rotation.transform(Vector3(cos(lat)*cos(lon),sin(lat),cos(lat)*sin(lon))).nor()
                val east=rotation.transform(Vector3(-sin(lon),0f,cos(lon))).nor()
                val north=east.cpy().crs(normal).nor()
                s.setUniformf("u_normal",normal);s.setUniformf("u_east",east);s.setUniformf("u_north",north)
                s.setUniformf("u_size",cell.size);s.setUniformf("u_flash",cell.flash);s.setUniformf("u_phase",cell.phase+t*.031f)
                patch.render(s,GL20.GL_TRIANGLES)
            }
        }
        if(auroraShader.isCompiled&&p.aurora>0f){
            val magnetic=polarRotation.cpy().mul(Quaternion().setFromAxis(Vector3.Z,p.magneticTilt))
            val s=auroraShader;s.bind();s.setUniformMatrix("u_proj",cam.combined);s.setUniformf("u_centre",centre);s.setUniformf("u_radius",radius)
            s.setUniformf("u_pole",magnetic.transform(Vector3.Y.cpy()).nor());s.setUniformf("u_east",magnetic.transform(Vector3.X.cpy()).nor())
            s.setUniformf("u_north",magnetic.transform(Vector3.Z.cpy()).nor());s.setUniformf("u_sun",sun)
            s.setUniformf("u_time",((visualTime*.055)%(2.0*PI)).toFloat());s.setUniformf("u_seed",(p.seed and 1023)*.031f)
            s.setUniformf("u_strength",(p.aurora*(.86f+boost*1.5f)).coerceAtMost(1.35f));s.setUniformf("u_boost",boost)
            rgb(s,"u_low",p.colour);rgb(s,"u_high",p.upperColour)
            for(sign in floatArrayOf(-1f,1f)){s.setUniformf("u_sign",sign);curtain.render(s,GL20.GL_TRIANGLES)}
        }
        gl.glDepthMask(true);gl.glDisable(GL20.GL_BLEND)
    }
    fun dispose(){patch.dispose();curtain.dispose();stormShader.dispose();auroraShader.dispose()}
    companion object{
        private const val STORM_VERTEX="""
            attribute vec3 a_position;
            uniform mat4 u_proj;
            uniform vec3 u_centre,u_normal,u_east,u_north;
            uniform float u_radius,u_size;
            varying mediump vec2 v_uv;
            varying mediump vec3 v_dir;
            void main(){
                vec2 uv=a_position.xy*2.0-1.0;
                vec3 d=normalize(u_normal+(u_east*uv.x+u_north*uv.y)*u_size);
                v_uv=uv;v_dir=d;gl_Position=u_proj*vec4(u_centre+d*u_radius,1.0);
            }
        """
        private const val STORM_FRAGMENT="""
            #ifdef GL_ES
            precision mediump float;
            #endif
            uniform vec3 u_sun,u_colour;
            uniform float u_atmo,u_flash,u_phase;
            varying mediump vec2 v_uv;
            varying mediump vec3 v_dir;
            float glow(float x,float w){return exp(-x*x/(w*w));}
            void main(){
                vec2 p=v_uv;float d=length(p);float fade=1.0-smoothstep(.52,1.0,d);
                float cloud=.50+.5*sin(p.x*12.0+p.y*10.0+2.1*sin(p.y*7.0)+u_phase);
                cloud*=.65+.35*sin(p.x*19.0-p.y*14.0+u_phase*.8);
                float night=1.0-.76*smoothstep(-.12,.7,dot(normalize(v_dir),u_sun));
                float y=p.y;
                float path=.17*sin(y*12.0+u_phase)+.065*sin(y*31.0-u_phase*2.0)+.055;
                float main=glow(p.x-path,.026)*smoothstep(-.64,-.48,y)*(1.0-smoothstep(.48,.67,y));
                float fork=glow(p.x-path-(y+.18)*.70,.025)*smoothstep(-.19,-.06,y)*(1.0-smoothstep(.26,.40,y));
                float fork2=glow(p.x-path+(y-.03)*.65,.023)*smoothstep(-.42,-.27,y)*(1.0-smoothstep(.01,.10,y));
                float bolt=max(main,max(fork*.72,fork2*.6));
                float flash=u_flash*(.62*glow(d,.48)*(.58+.42*cloud)+.95*bolt);
                gl_FragColor=vec4(mix(u_colour,vec3(1.0),bolt*.8),fade*night*(.025*u_atmo*cloud+flash));
            }
        """
        private const val AURORA_VERTEX="""
            #ifdef GL_ES
            #define MP mediump
            #else
            #define MP
            #endif
            attribute vec3 a_position;
            uniform mat4 u_proj;
            uniform vec3 u_centre,u_pole,u_east,u_north;
            uniform float u_radius,u_sign,u_boost;
            uniform MP float u_time,u_seed;
            varying mediump vec2 v_angle;
            varying mediump float v_height;
            varying mediump vec3 v_dir;
            void main(){
                float a=a_position.x*6.283185;float h=a_position.y;
                float wave=.045*sin(a*5.0-u_time+u_seed)+.025*sin(a*11.0+u_time);
                float lat=1.12-u_boost*.10+wave+.05*h*sin(a*8.0+u_time*2.0);
                vec3 equator=u_east*cos(a)+u_north*sin(a);
                vec3 d=equator*cos(lat)+u_pole*(sin(lat)*u_sign);
                float r=u_radius*(1.025+h*(.10+.045*sin(a*4.0+u_time+u_seed)));
                v_angle=vec2(cos(a),sin(a));v_height=h;v_dir=d;
                gl_Position=u_proj*vec4(u_centre+d*r,1.0);
            }
        """
        private const val AURORA_FRAGMENT="""
            #ifdef GL_ES
            #define MP mediump
            precision mediump float;
            #else
            #define MP
            #endif
            uniform vec3 u_low,u_high,u_sun;
            uniform MP float u_time,u_seed;
            uniform float u_strength;
            varying mediump vec2 v_angle;
            varying mediump float v_height;
            varying mediump vec3 v_dir;
            void main(){
                vec2 a=normalize(v_angle);float h=v_height;
                float curtain=.42+.58*pow(.5+.5*sin(dot(a,vec2(27.0,19.0))+1.4*sin(dot(a,vec2(8.0,-9.0))-u_time*2.0)+u_seed),3.0);
                float flow=.58+.42*sin(dot(a,vec2(-10.0,15.0))+u_time+h*8.0);
                float fade=smoothstep(0.0,.10,h)*pow(max(0.0,1.0-h),1.8);
                float night=1.0-.80*smoothstep(-.18,.6,dot(normalize(v_dir),u_sun));
                gl_FragColor=vec4(mix(u_low,u_high,smoothstep(.27,.88,h)),fade*curtain*flow*night*u_strength*.86);
            }
        """
    }
}
