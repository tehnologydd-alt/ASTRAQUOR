package com.astraquor.game.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Quaternion
import kotlin.math.*

/** Ship-relative cruise field. Every ribbon is finite 3D geometry in local
 * hull metres/scene units; no star or planet participates in its animation. */
internal class CruiseTunnel{
    private val capacity=6000
    private val data=FloatArray(capacity*7)
    private var count=0
    private val mesh=Mesh(false,capacity,0,VertexAttribute.Position(),VertexAttribute.ColorUnpacked())
    private val shader=ShaderProgram(VERTEX,FRAGMENT)
    private val mvp=Matrix4()
    init{if(!shader.isCompiled)Gdx.app.error("CruiseTunnel",shader.log)}
    private fun vertex(x:Float,y:Float,z:Float,r:Float,g:Float,b:Float,a:Float){
        data[count++]=x;data[count++]=y;data[count++]=z
        data[count++]=r;data[count++]=g;data[count++]=b;data[count++]=a
    }
    private fun ribbon(x:Float,y:Float,z0:Float,z1:Float,tx:Float,ty:Float,width:Float,glow:Boolean,alpha:Float){
        val dx=tx*width;val dy=ty*width
        val r=if(glow).08f else .54f;val g=if(glow).38f else .87f;val b=1f
        // Transparent tail and a brighter leading edge on each strip.
        vertex(x-dx,y-dy,z0,r,g,b,0f);vertex(x+dx,y+dy,z0,r,g,b,0f);vertex(x+dx,y+dy,z1,r,g,b,alpha)
        vertex(x-dx,y-dy,z0,r,g,b,0f);vertex(x+dx,y+dy,z1,r,g,b,alpha);vertex(x-dx,y-dy,z1,r,g,b,alpha)
    }
    private fun arc(radius:Float,a:Float,b:Float,z:Float,w:Float,alpha:Float){
        val x0=cos(a)*radius;val y0=sin(a)*radius
        val x1=cos(b)*radius;val y1=sin(b)*radius
        vertex(x0,y0,z-w,.10f,.48f,.98f,0f);vertex(x1,y1,z-w,.10f,.48f,.98f,0f);vertex(x1,y1,z+w,.19f,.65f,1f,alpha)
        vertex(x0,y0,z-w,.10f,.48f,.98f,0f);vertex(x1,y1,z+w,.19f,.65f,1f,alpha);vertex(x0,y0,z+w,.19f,.65f,1f,alpha)
    }
    fun draw(camera:PerspectiveCamera,rotation:Quaternion?,hullRadius:Float,strength:Float,time:Float){
        if(!shader.isCompiled||strength<.015f)return
        count=0
        val r=hullRadius.coerceAtLeast(1f)
        val front=5.2f*r;val rear=-4.0f*r;val span=front-rear
        val tau=(2*PI).toFloat()
        for(i in 0 until 112){
            val angle=i*2.3999632f+.06f*sin(time*1.4f+i)
            val seed=((i*173+31)%997)/997f
            val u=(seed+time*(.23f+(i%7)*.025f))%1f
            val z=front-u*span
            val radius=r*(.95f+((i*83)%101)/101f*.70f)
            val x=cos(angle)*radius;val y=sin(angle)*radius
            val fade=(sin(u*PI.toFloat()).coerceAtLeast(0f)*strength).pow(.8f)
            val length=r*(.55f+(i%9)*.16f)*(.55f+.45f*strength)
            val tail=(z+length).coerceAtMost(front)
            val width=r*(.010f+(i%3)*.004f)
            ribbon(x,y,tail,z,-sin(angle),cos(angle),width*3.2f,true,fade*.18f)
            ribbon(x,y,tail,z,-sin(angle),cos(angle),width,false,fade*.73f)
        }
        // Broken, soft wavefronts outline the finite cylindrical field.
        for(i in 0 until 5){
            val u=(i*.2f+time*.19f)%1f
            val z=front-u*span
            val radius=r*(1.27f+.08f*sin(time*.8f+i))
            val alpha=sin(u*PI.toFloat()).coerceAtLeast(0f)*strength*.19f
            for(j in 0 until 48){
                if((j+i*3)%8>=5)continue
                val a=tau*j/48f+time*.07f+i*.41f
                arc(radius,a,a+tau/48f,z,r*.036f,alpha)
            }
        }
        mesh.setVertices(data,0,count)
        mvp.set(camera.combined)
        if(rotation!=null)mvp.rotate(rotation)
        val gl=Gdx.gl
        gl.glEnable(GL20.GL_DEPTH_TEST);gl.glDepthFunc(GL20.GL_LEQUAL);gl.glDepthMask(false)
        gl.glDisable(GL20.GL_CULL_FACE);gl.glEnable(GL20.GL_BLEND);gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE)
        shader.bind();shader.setUniformMatrix("u_mvp",mvp)
        mesh.render(shader,GL20.GL_TRIANGLES,0,count/7)
        gl.glDepthMask(true);gl.glDisable(GL20.GL_BLEND);gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA)
    }
    fun dispose(){mesh.dispose();shader.dispose()}
    companion object{
        private const val VERTEX="""
            attribute vec3 a_position;
            attribute vec4 a_color;
            uniform mat4 u_mvp;
            #ifdef GL_ES
            varying mediump vec4 v_color;
            #else
            varying vec4 v_color;
            #endif
            void main(){v_color=a_color;gl_Position=u_mvp*vec4(a_position,1.0);}
        """
        private const val FRAGMENT="""
            #ifdef GL_ES
            precision mediump float;
            #endif
            #ifdef GL_ES
            varying mediump vec4 v_color;
            #else
            varying vec4 v_color;
            #endif
            void main(){gl_FragColor=v_color;}
        """
    }
}
