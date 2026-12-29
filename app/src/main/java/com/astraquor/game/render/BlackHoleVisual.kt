package com.astraquor.game.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import kotlin.math.abs

/** Procedural apparent image: a dark shadow, an inclined glowing accretion
 * disc, photon ring and secondary lensed arcs. The disc axis stays fixed
 * in sector space while the viewing angle changes. No large sky overlay. */
internal class BlackHoleVisual {
    private val mesh=Mesh(true,4,6,VertexAttribute.Position())
    private val shader=ShaderProgram(VERTEX,FRAGMENT)
    private val mvp=Matrix4()
    private val model=Matrix4()
    private val normal=Vector3()
    private val right=Vector3()
    private val up=Vector3()
    private val axis=Vector3()
    init{
        mesh.setVertices(floatArrayOf(-1f,-1f,0f,1f,-1f,0f,1f,1f,0f,-1f,1f,0f))
        mesh.setIndices(shortArrayOf(0,1,2,0,2,3))
        if(!shader.isCompiled)Gdx.app.error("BlackHoleVisual",shader.log)
    }
    fun draw(camera:PerspectiveCamera,pos:Vector3,radius:Float,inverse:Quaternion?,time:Float,id:Int):Boolean{
        if(!shader.isCompiled||pos.len2()<.0001f)return false
        normal.set(camera.position).sub(pos).nor()
        right.set(camera.up).crs(normal)
        if(right.len2()<.000001f)right.set(camera.direction).crs(camera.up)
        right.nor();up.set(normal).crs(right).nor()
        // Stable camera-facing basis; the disc normal itself is fixed in sector space.
        val phase=(id*19.0*Math.PI/180.0)
        val c=kotlin.math.cos(phase).toFloat();val sn=kotlin.math.sin(phase).toFloat()
        axis.set(.08f+.14f*sn,1f,.16f*c).nor()
        rotateResearchVector(axis,inverse)
        val x=axis.dot(right);val y=axis.dot(up)
        val tilt=abs(axis.dot(normal)).coerceIn(.075f,1f)
        val len=kotlin.math.sqrt(x*x+y*y)
        val ax=if(len>.001f)x/len else 0f
        val ay=if(len>.001f)y/len else 1f
        model.idt()
        val m=model.`val`
        val extent=radius*1.35f
        m[Matrix4.M00]=right.x*extent;m[Matrix4.M10]=right.y*extent;m[Matrix4.M20]=right.z*extent
        m[Matrix4.M01]=up.x*extent;m[Matrix4.M11]=up.y*extent;m[Matrix4.M21]=up.z*extent
        m[Matrix4.M02]=normal.x*radius;m[Matrix4.M12]=normal.y*radius;m[Matrix4.M22]=normal.z*radius
        m[Matrix4.M03]=pos.x;m[Matrix4.M13]=pos.y;m[Matrix4.M23]=pos.z
        mvp.set(camera.combined).mul(model)
        val gl=Gdx.gl
        gl.glEnable(GL20.GL_DEPTH_TEST);gl.glDepthFunc(GL20.GL_LEQUAL);gl.glDepthMask(false)
        gl.glDisable(GL20.GL_CULL_FACE);gl.glEnable(GL20.GL_BLEND);gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA)
        shader.bind()
        shader.setUniformMatrix("u_mvp",mvp)
        shader.setUniformf("u_time",(time%60f)*(2f*Math.PI.toFloat()/60f))
        shader.setUniformf("u_tilt",tilt)
        shader.setUniformf("u_axis",ax,ay)
        shader.setUniformf("u_seed",(id%97)*.137f)
        mesh.render(shader,GL20.GL_TRIANGLES)
        gl.glDepthMask(true);gl.glDisable(GL20.GL_BLEND)
        return true
    }
    fun dispose(){mesh.dispose();shader.dispose()}
    companion object{
        private const val VERTEX="""
            attribute vec3 a_position;
            uniform mat4 u_mvp;
            #ifdef GL_ES
            varying mediump vec2 v_point;
            #else
            varying vec2 v_point;
            #endif
            void main(){v_point=a_position.xy;gl_Position=u_mvp*vec4(a_position,1.0);}
        """
        private const val FRAGMENT="""
            #ifdef GL_ES
            #ifdef GL_FRAGMENT_PRECISION_HIGH
            precision highp float;
            #else
            precision mediump float;
            #endif
            #endif
            #ifdef GL_ES
            varying mediump vec2 v_point;
            #else
            varying vec2 v_point;
            #endif
            uniform float u_time;
            uniform float u_tilt;
            uniform vec2 u_axis;
            uniform float u_seed;
            float band(float x,float centre,float width){
                float v=(x-centre)/width;
                return exp(-v*v);
            }
            // Smoothly joins a bent image of the far disk to its flat extensions.
            // Signed distance approximated with the local gradient so bright
            // filaments stay thin even at the steep shoulders.
            float arcDistance(vec2 p,float r,float base,float stretch){
                float q=r*r-p.x*p.x;
                float k=.010;
                float soft=sqrt(q*q+k*k);
                float h=sqrt(max(.000001,.5*(q+soft)));
                float slope=-p.x*(1.0+q/soft)/(2.0*h);
                float delta=p.y-base-stretch*h;
                float slope2=min(4.0,stretch*stretch*slope*slope);
                return delta/sqrt(1.0+slope2);
            }
            void main(){
                vec2 p=1.35*vec2(dot(v_point,vec2(u_axis.y,-u_axis.x)),dot(v_point,u_axis));
                float d=length(p);
                float x=abs(p.x);
                float t=u_time;
                // Near-equatorial views expose the foreground disk as a thin
                // luminous sheet; a pole-on view still opens the physical disk.
                float tilt=.035+.965*pow(u_tilt,4.5);
                float edge=1.0-smoothstep(.27,.90,tilt);
                float r=length(vec2(p.x,p.y/tilt));
                float a=atan(p.y/tilt,p.x+.00001);
                float angle=atan(p.y,p.x+.00001);
                float shadow=1.0-smoothstep(.288,.296,d);
                float span=1.0-smoothstep(.74,1.29,x);
                float diskMask=smoothstep(.29,.34,r)*(1.0-smoothstep(.83,1.27,r));
                // Fine, continuous concentric filaments, not sweeping spiral arms.
                float swirl=a-t*8.0+u_seed+2.1*log(max(.28,r));
                float shear=sin(5.0*swirl+19.0*r)+.48*sin(9.0*a-t*47.0+31.0*r+u_seed);
                float filaments=.52+.17*sin(70.0*r+1.60*shear)
                    +.15*sin(133.0*r-1.9*shear)
                    +.08*sin(219.0*r+2.3*shear);
                float hotKnot=pow(.5+.5*sin(4.0*swirl+14.0*r),3.0);
                filaments*=.74+.62*hotKnot;
                float nearSide=1.0-smoothstep(-.012,.012,p.y);
                float visible=max(1.0-shadow,nearSide);
                float warm=1.0-smoothstep(.33,1.14,r);
                float doppler=.78+.22*cos(a+.25);
                float disk=diskMask*visible*filaments*doppler;
                float planeY=-.018-.18*tilt-.012*(1.0-smoothstep(.20,.75,x));
                float plane=band(p.y,planeY,.015+.065*tilt)*span*edge;
                float planeGlow=band(p.y,planeY,.095+.04*tilt)*span*edge*.32;
                // Advect fine luminous density waves along the projected disc.
                float planeFlow=.76+.24*sin(22.0*p.x-t*17.0+1.2*sin(8.0*p.x+t*3.0))
                    +.12*sin(43.0*p.x-t*29.0+u_seed);
                // Both gravitational images are continuations of the disk.
                // They bend above and below the shadow, then meet its hot plane.
                vec2 top=p;
                vec2 bottom=vec2(p.x,-p.y);
                float up0=arcDistance(top,.309,.006,1.04);
                float up1=arcDistance(top,.336,.010,1.09);
                float up2=arcDistance(top,.365,.012,1.12);
                float lo0=arcDistance(bottom,.307,.014,.96);
                float lo1=arcDistance(bottom,.331,.018,.99);
                float arcSpan=(1.0-smoothstep(.66,1.15,x))*edge;
                float topLines=(1.20*band(up0,0.0,.0055)+.82*band(up1,0.0,.006)+.38*band(up2,0.0,.008))*arcSpan;
                float bottomLines=(.68*band(lo0,0.0,.005)+.37*band(lo1,0.0,.006))*arcSpan;
                float arcGlow=(.55*band(up1,0.0,.046)+.20*band(up2,0.0,.085)+.34*band(lo1,0.0,.032))*arcSpan;
                float arcFlow=5.0*angle+8.0*p.x-t*11.0+u_seed;
                float shimmer=.72+.25*pow(.5+.5*sin(arcFlow),2.0)+.15*sin(11.0*angle-t*19.0+4.0*p.x);
                float ripples=.82+.18*sin(3.0*angle-t*7.0+12.0*p.x);
                float ring=band(d,.300,.0035)*(.18+.50*(1.0-edge));
                // Orange outer gas, hotter golden inner plasma and white-hot cores.
                vec3 ember=vec3(1.0,.24,.065);
                vec3 gold=vec3(1.0,.60,.27);
                vec3 whiteHot=vec3(1.0,.88,.68);
                float innerHeat=1.0-smoothstep(.28,.94,x);
                float sideLight=.83+.17*smoothstep(-.82,.65,p.x);
                vec3 light=mix(ember,gold,warm)*disk*(.60+1.10*warm)
                    +mix(gold,whiteHot,innerHeat)*plane*(1.05+1.10*innerHeat)*planeFlow
                    +ember*planeGlow
                    +whiteHot*(topLines+bottomLines)*shimmer*1.63
                    +ember*arcGlow*1.52*ripples+gold*ring;
                float gasR=length(vec2(p.x,p.y/(.115+.60*tilt)));
                float gasEnvelope=smoothstep(.30,.37,gasR)*(1.0-smoothstep(.92,1.29,gasR));
                float gasAngle=atan(p.y/(.115+.60*tilt),p.x+.00001);
                float gasSwirl=gasAngle-t*5.0+u_seed+3.0*log(max(.28,gasR));
                float wave=sin(5.0*gasSwirl+14.0*gasR)+.45*sin(9.0*gasAngle-t*37.0+26.0*gasR);
                float gasThreads=(.52+.21*sin(gasR*91.0+1.8*wave)+.15*sin(gasR*161.0-1.6*wave))*(.65+.55*pow(.5+.5*sin(3.0*gasSwirl),2.0));
                float atmosphere=band(p.y,planeY,.24)*span*edge*.025;
                atmosphere+=gasEnvelope*gasThreads*visible*edge*.22;
                light=light*sideLight+ember*atmosphere;
                // Tone-map the optical emission without replacing the black core
                // by a flat opaque glowing ellipse.
                vec3 colour=1.0-exp(-light*1.60);
                float emission=max(colour.r,max(colour.g,colour.b));
                float alpha=max(shadow,emission);
                alpha*=1.0-smoothstep(1.25,1.35,d);
                if(alpha<.003)discard;
                gl_FragColor=vec4(colour/max(max(shadow,emission),.003),alpha);
            }
        """
    }
}
