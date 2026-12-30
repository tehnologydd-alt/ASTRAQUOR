package com.astraquor.game.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Actual annular disk plus two open, wispy curved sheets.
 * The wave never draws a closed sphere or a surface over either pole. */
internal class SolarWaveDisk{
    private val program=ShaderProgram(VERTEX,FRAGMENT)
    private val mesh:Mesh
    private val loops:Mesh
    init{
        val rows=24;val segments=192
        val vertices=FloatArray((rows+1)*(segments+1)*3)
        val indices=ShortArray(rows*segments*6)
        var v=0;var k=0
        for(y in 0..rows)for(x in 0..segments){
            val a=x*2.0*PI/segments
            vertices[v++]=cos(a).toFloat();vertices[v++]=y.toFloat()/rows;vertices[v++]=sin(a).toFloat()
        }
        for(y in 0 until rows)for(x in 0 until segments){
            val a=y*(segments+1)+x;val b=a+segments+1
            indices[k++]=a.toShort();indices[k++]=(a+1).toShort();indices[k++]=b.toShort()
            indices[k++]=(a+1).toShort();indices[k++]=(b+1).toShort();indices[k++]=b.toShort()
        }
        mesh=Mesh(true,vertices.size/3,indices.size,VertexAttribute.Position())
        mesh.setVertices(vertices);mesh.setIndices(indices)
        loops=magneticLoops()
        if(!program.isCompiled)Gdx.app.error("SolarWaveDisk",program.log)
    }
    /** Crossed soft ribbons for separate, oppositely twisted magnetic loops. */
    private fun magneticLoops():Mesh{
        val count=32;val steps=32;val strands=2;val across=4
        val stride=(steps+1)*(across+1)
        val vertices=FloatArray(count*strands*stride*3)
        val indices=ShortArray(count*strands*steps*across*6)
        var v=0;var k=0
        for(i in 0 until count)for(s in 0 until strands){
            val base=(i*strands+s)*stride
            for(j in 0..steps)for(w in 0..across){
                vertices[v++]=(i*2+s).toFloat()
                vertices[v++]=j.toFloat()/steps
                vertices[v++]=w.toFloat()/across*2f-1f
            }
            for(j in 0 until steps)for(w in 0 until across){
                val a=base+j*(across+1)+w;val b=a+across+1
                indices[k++]=a.toShort();indices[k++]=(a+1).toShort();indices[k++]=b.toShort()
                indices[k++]=(a+1).toShort();indices[k++]=(b+1).toShort();indices[k++]=b.toShort()
            }
        }
        return Mesh(true,vertices.size/3,indices.size,VertexAttribute.Position()).apply{
            setVertices(vertices);setIndices(indices)
        }
    }
    fun draw(cam:PerspectiveCamera,centre:Vector3,axis:Vector3,radius:Float,width:Float,
        age:Float,seed:Float,strength:Float,colour:Color){
        if(!program.isCompiled||strength<.003f||radius<=0f)return
        // Orient every sheet around the real stellar equatorial plane.
        val east=axis.cpy().crs(if(abs(axis.y)>.85f)Vector3.Z else Vector3.Y).nor()
        val north=axis.cpy().crs(east).nor()
        program.bind();program.setUniformMatrix("u_projView",cam.combined)
        program.setUniformf("u_centre",centre);program.setUniformf("u_pole",axis)
        program.setUniformf("u_east",east);program.setUniformf("u_north",north)
        program.setUniformf("u_radius",radius)
        program.setUniformf("u_width",min(width*.82f,radius*.16f).coerceAtLeast(radius*.025f))
        program.setUniformf("u_age",age);program.setUniformf("u_seed",seed)
        program.setUniformf("u_strength",strength)
        program.setUniformf("u_colour",colour.r,colour.g,colour.b)
        // First the broad disk in the equatorial plane; then independent
        // wisps on the upper and lower flanks. Open edges fade to zero.
        for(sheet in floatArrayOf(0f,1f,-1f)){
            program.setUniformf("u_sheet",sheet)
            mesh.render(program,GL20.GL_TRIANGLES)
        }
        program.setUniformf("u_sheet",2f)
        loops.render(program,GL20.GL_TRIANGLES)
    }
    fun dispose(){mesh.dispose();loops.dispose();program.dispose()}
    companion object{
        private const val VERTEX="""
            #ifdef GL_ES
            #define MP mediump
            #else
            #define MP
            #endif
            attribute vec3 a_position;
            uniform mat4 u_projView;
            uniform vec3 u_centre;
            uniform vec3 u_east;
            uniform vec3 u_north;
            uniform vec3 u_pole;
            uniform float u_radius;
            uniform float u_width;
            uniform MP float u_age;
            uniform MP float u_seed;
            uniform MP float u_sheet;
            #ifdef GL_ES
            varying mediump vec2 v_angle;
            varying mediump float v_span;
            varying mediump float v_cross;
            #else
            varying vec2 v_angle;
            varying float v_span;
            varying float v_cross;
            #endif
            void main(){
                if(u_sheet>1.5){
                    float index=floor(a_position.x*.5);
                    float ribbon=mod(a_position.x,2.0);
                    float raw=a_position.y;
                    float side=mod(index,2.0)<.5?1.0:-1.0;
                    float swirl=mod(floor(index*.5),2.0)<.5?1.0:-1.0;
                    float rand=fract(sin(index*17.31+u_seed*3.9)*137.13);
                    // Free-floating pieces of magnetic loops, not bridges from rim to rim.
                    float t=mix(.16+.08*rand,.77+.10*rand,raw);
                    float base=index*6.283185/32.0+u_seed*.19+side*u_age*.035;
                    float span=.15+.20*rand;
                    float arch=sin(t*3.141593);
                    float bend=swirl*(span*(t-.5)+.035*arch*sin(t*4.712389+u_age*.25+index));
                    float theta=base+bend;
                    vec2 a=vec2(cos(theta),sin(theta));
                    float curl=swirl*(t*3.141593+u_age*.45+index*.8);
                    float height=u_radius*(.075+.145*rand)*arch;
                    float r=u_radius+u_width*(.13*sin(curl)*arch-.56*(1.0-t));
                    r-=u_radius*(.018+.047*rand)*arch;
                    float h=side*(height+u_width*.10*sin(curl+.9)*arch);
                    float thick=(.011+.009*rand)*u_radius*(.35+.65*arch);
                    float crossWidth=a_position.z*thick;
                    r+=crossWidth*(ribbon<.5?1.0:0.0);
                    h+=crossWidth*(ribbon<.5?0.0:1.0);
                    vec3 p=u_centre+(u_east*a.x+u_north*a.y)*r+u_pole*h;
                    v_angle=vec2(cos(base),sin(base));v_span=raw;v_cross=a_position.z;
                    gl_Position=u_projView*vec4(p,1.0);
                    return;
                }
                vec2 angle=normalize(a_position.xz);
                float v=a_position.y;
                float ripple=sin(dot(angle,vec2(17.0,23.0))+u_seed-u_age*.52)
                    +.35*sin(dot(angle,vec2(37.0,-41.0))+u_age*.83);
                float r=u_radius+u_width*.06*ripple;
                float h=0.0;
                if(abs(u_sheet)<.5){
                    // An open radial band, the luminous crest at its outer edge.
                    r+=u_width*(v-.88);
                    h=u_width*(.13*sin(dot(angle,vec2(13.0,9.0))+v*7.0+u_age*.38)+.06*sin(dot(angle,vec2(-21.0,16.0))-v*9.0-u_age*.5));
                }else{
                    // Up/down streams curve inward like the flanks of a
                    // spherical wave, but extend only a short way from the disk.
                    float maxHeight=u_radius*.42;
                    h=u_sheet*v*maxHeight*(.84+.16*sin(dot(angle,vec2(11.0,-9.0))+v*7.0-u_age*.46));
                    float twist=u_sheet*(.14*sin(dot(angle,vec2(7.0,5.0))+v*5.0-u_age*.32)+.055*sin(v*9.0+u_age*.42))*v;
                    angle=vec2(angle.x*cos(twist)-angle.y*sin(twist),angle.x*sin(twist)+angle.y*cos(twist));
                    r=sqrt(max(0.0,r*r-h*h))-u_width*.23*v;
                    r+=u_width*.13*v*sin(dot(angle,vec2(31.0,-19.0))+v*15.0-u_age*.8);
                }
                vec3 p=u_centre+(u_east*angle.x+u_north*angle.y)*r+u_pole*h;
                v_angle=angle;v_span=v;v_cross=0.0;
                gl_Position=u_projView*vec4(p,1.0);
            }
        """
        private const val FRAGMENT="""
            #ifdef GL_ES
            #define MP mediump
            precision mediump float;
            varying mediump vec2 v_angle;
            varying mediump float v_span;
            varying mediump float v_cross;
            #else
            #define MP
            varying vec2 v_angle;
            varying float v_span;
            varying float v_cross;
            #endif
            uniform MP float u_age;
            uniform MP float u_seed;
            uniform MP float u_sheet;
            uniform float u_strength;
            uniform vec3 u_colour;
            void main(){
                vec2 a=normalize(v_angle);
                float v=v_span;
                if(u_sheet>1.5){
                    float t=v;
                    float arch=sin(t*3.141593);
                    float edge=pow(max(0.0,1.0-abs(v_cross)),2.5);
                    float phase=dot(a,vec2(13.0,19.0))+u_seed;
                    float wave=.48+.52*pow(.5+.5*sin(t*17.0-u_age*1.15+phase),2.0);
                    float split=.46+.09*sin(phase*1.7);
                    float first=smoothstep(.0,.15,t)*(1.0-smoothstep(split-.12,split-.035,t));
                    float second=smoothstep(split+.07,split+.18,t)*(1.0-smoothstep(.83,1.0,t));
                    float envelope=max(first,second*(.60+.40*sin(phase)*sin(phase)));
                    float strength=edge*envelope*wave*(.18+.39*arch);
                    vec3 colour=mix(u_colour,vec3(1.0,.96,.88),.32+.60*edge);
                    gl_FragColor=vec4(colour,strength*u_strength);
                    return;
                }
                float whirl=sin(dot(a,vec2(7.0,-11.0))+v*7.0-u_age*.44);
                float q=sin(dot(a,vec2(19.0,29.0))+v*15.0-u_age*.83+u_seed+1.65*whirl);
                float p=sin(dot(a,vec2(-29.0,21.0))+v*28.0+q*2.1+u_age*.64+1.8*sin(v*7.0+whirl));
                float f=sin(dot(a,vec2(67.0,57.0))-v*48.0+p*2.0+u_age*.35);
                float counter=sin(dot(a,vec2(25.0,17.0))-v*23.0+1.5*sin(v*7.0-whirl)-u_age*.76);
                float thread=max(pow(.5+.5*p,4.0),.72*pow(.5+.5*counter,5.0))*(.40+.60*(.5+.5*f));
                float turbulence=.42+.58*smoothstep(-.65,.85,q);
                float alpha;
                if(abs(u_sheet)<.5){
                    float fade=smoothstep(0.0,.18,v)*(1.0-smoothstep(.91,1.0,v));
                    float crest=1.0-smoothstep(.035,.21,abs(v-.83-.033*q));
                    alpha=fade*(.08+.31*thread+crest*(.12+.42*thread))*turbulence;
                }else{
                    // Torn, separate filaments; a rapid fade away from the
                    // equator and no smooth bubble-shaped sheet.
                    float broken=smoothstep(.30,.82,.5+.5*q);
                    float fade=pow(max(0.0,1.0-v),2.85)*(1.0-smoothstep(.45,1.0,v));
                    float base=(1.0-smoothstep(.015,.15,v))*.07;
                    float gaps=smoothstep(.08,.42,.5+.5*sin(dot(a,vec2(13.0,-17.0))+v*11.0-u_age*.21));
                    alpha=fade*(base+broken*(.025+.40*thread))*turbulence*gaps;
                }
                vec3 colour=mix(u_colour,vec3(1.0,.96,.84),.18+.67*thread);
                gl_FragColor=vec4(colour,alpha*u_strength);
            }
        """
    }
}
