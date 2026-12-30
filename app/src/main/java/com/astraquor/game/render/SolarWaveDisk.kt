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
    init{
        val rows=16;val segments=128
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
        if(!program.isCompiled)Gdx.app.error("SolarWaveDisk",program.log)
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
    }
    fun dispose(){mesh.dispose();program.dispose()}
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
            #else
            varying vec2 v_angle;
            varying float v_span;
            #endif
            void main(){
                vec2 angle=normalize(a_position.xz);
                float v=a_position.y;
                float ripple=sin(dot(angle,vec2(17.0,23.0))+u_seed-u_age*.52)
                    +.35*sin(dot(angle,vec2(37.0,-41.0))+u_age*.83);
                float r=u_radius+u_width*.06*ripple;
                float h=0.0;
                if(abs(u_sheet)<.5){
                    // An open radial band, the luminous crest at its outer edge.
                    r+=u_width*(v-.88);
                    h=u_width*.045*sin(dot(angle,vec2(26.0,13.0))+v*6.0+u_age*.38);
                }else{
                    // Up/down streams curve inward like the flanks of a
                    // spherical wave, but extend only a short way from the disk.
                    float maxHeight=u_radius*.42;
                    h=u_sheet*v*maxHeight;
                    r=sqrt(max(0.0,r*r-h*h))-u_width*.23*v;
                    r+=u_width*.13*v*sin(dot(angle,vec2(31.0,-19.0))+v*15.0-u_age*.8);
                }
                vec3 p=u_centre+(u_east*angle.x+u_north*angle.y)*r+u_pole*h;
                v_angle=angle;v_span=v;
                gl_Position=u_projView*vec4(p,1.0);
            }
        """
        private const val FRAGMENT="""
            #ifdef GL_ES
            #define MP mediump
            precision mediump float;
            varying mediump vec2 v_angle;
            varying mediump float v_span;
            #else
            #define MP
            varying vec2 v_angle;
            varying float v_span;
            #endif
            uniform MP float u_age;
            uniform MP float u_seed;
            uniform MP float u_sheet;
            uniform float u_strength;
            uniform vec3 u_colour;
            void main(){
                vec2 a=normalize(v_angle);
                float v=v_span;
                float q=sin(dot(a,vec2(19.0,29.0))+v*15.0-u_age*.83+u_seed);
                float p=sin(dot(a,vec2(-43.0,31.0))+v*38.0+q*2.4+u_age*.64);
                float f=sin(dot(a,vec2(67.0,57.0))-v*48.0+p*2.0+u_age*.35);
                float thread=pow(.5+.5*p,4.0)*(.40+.60*(.5+.5*f));
                float turbulence=.42+.58*smoothstep(-.65,.85,q);
                float alpha;
                if(abs(u_sheet)<.5){
                    float fade=smoothstep(0.0,.18,v)*(1.0-smoothstep(.91,1.0,v));
                    float crest=1.0-smoothstep(.035,.21,abs(v-.83-.033*q));
                    alpha=fade*(.065+.24*thread+crest*(.20+.49*thread))*turbulence;
                }else{
                    // Torn, separate filaments; a rapid fade away from the
                    // equator and no smooth bubble-shaped sheet.
                    float broken=smoothstep(.30,.82,.5+.5*q);
                    float fade=pow(max(0.0,1.0-v),3.8)*(1.0-smoothstep(.45,1.0,v));
                    float base=(1.0-smoothstep(.015,.15,v))*.20;
                    alpha=fade*(base+broken*(.018+.36*thread))*turbulence;
                }
                vec3 colour=mix(u_colour,vec3(1.0,.96,.84),.18+.67*thread);
                gl_FragColor=vec4(colour,alpha*u_strength);
            }
        """
    }
}
