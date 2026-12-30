package com.astraquor.game.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3
import kotlin.math.*
import kotlin.random.Random

/** Residual plasma leaves actual sampled surface points of M7.
 * A single bounded dynamic mesh contains the small sparks and soft wisps.
 * No simulated emitters, textures, or per-frame allocation of particles. */
internal class HyperspaceExitParticles{
    private data class Seed(val start:Vector3,val drift:Vector3,val delay:Float,val life:Float,val size:Float,val tint:Float,val wisp:Boolean)
    private val radius=ArkonM7.flightHull.radius
    private val seeds:List<Seed>
    private val mesh=Mesh(false,COUNT*6,0,VertexAttribute.Position(),VertexAttribute.ColorUnpacked(),VertexAttribute.TexCoords(0))
    private val vertices=FloatArray(COUNT*6*9)
    private val shader=ShaderProgram(VERT,FRAG)
    private val centre=Vector3()
    private val motion=Vector3()
    private val right=Vector3()
    private val up=Vector3()
    private val point=Vector3()
    private var used=0
    init{
        val rng=Random(64179)
        val faces=ArkonM7.flightHull.faces
        seeds=List(COUNT){i->
            val f=faces[rng.nextInt(faces.size)]
            val u=rng.nextFloat();val v=rng.nextFloat()
            val a=if(u+v>1f)1f-u else u;val b=if(u+v>1f)1f-v else v
            val p=f.a.cpy().scl(1f-a-b).mulAdd(f.b,a).mulAdd(f.c,b)
            val radial=Vector3(p.x,p.y,0f)
            if(radial.len2()<.0001f)radial.set(1f,0f,0f)
            radial.nor()
            p.mulAdd(radial,radius*.015f)
            val wisp=i<52
            val drift=radial.scl(radius*(.40f+rng.nextFloat()*.92f))
            drift.z=-radius*(.85f+rng.nextFloat()*2.4f)
            Seed(p,drift,rng.nextFloat()*.12f,.72f+rng.nextFloat()*.28f,
                radius*(if(wisp).13f+rng.nextFloat()*.19f else .008f+rng.nextFloat()*.020f),rng.nextFloat(),wisp)
        }
        if(!shader.isCompiled)Gdx.app.error("HyperspaceExit",shader.log)
    }
    private fun vertex(x:Float,y:Float,r:Float,g:Float,b:Float,alpha:Float){
        point.set(centre).mulAdd(right,x).mulAdd(up,y)
        vertices[used++]=point.x;vertices[used++]=point.y;vertices[used++]=point.z
        vertices[used++]=r;vertices[used++]=g;vertices[used++]=b;vertices[used++]=alpha
        vertices[used++]=x;vertices[used++]=y
    }
    fun draw(cam:PerspectiveCamera,ship:Matrix4,progress:Float){
        if(!shader.isCompiled||progress>=1f)return
        used=0
        for(seed in seeds){
            val age=(progress-seed.delay)/seed.life
            if(age<0f||age>=1f)continue
            val fade=(1f-age).pow(if(seed.wisp)1.5f else 1.1f)
            val envelope=(age/.055f).coerceIn(0f,1f)
            val travel=age*(.75f+.25f*age)
            centre.set(seed.start).mulAdd(seed.drift,travel)
            centre.x+=radius*.055f*sin(age*9f+seed.tint*6f)*age
            centre.y+=radius*.05f*cos(age*7f+seed.tint*8f)*age
            centre.mul(ship)
            // Use camera-facing quads. A spark has a long axis along
            // its projected velocity; the soft wisps expand as they disperse.
            motion.set(seed.drift).rot(ship)
            motion.mulAdd(cam.direction,-motion.dot(cam.direction))
            if(motion.len2()<.0001f)motion.set(cam.up)
            if(seed.wisp){
                right.set(cam.direction).crs(cam.up).nor().scl(seed.size*(.75f+age*1.5f))
                up.set(cam.up).nor().scl(seed.size*(.65f+age*1.1f))
            }else{
                up.set(motion).nor().scl(seed.size*(1.8f+age*2.1f))
                right.set(cam.direction).crs(up).nor().scl(seed.size)
            }
            val r=.24f+seed.tint*.44f
            val g=if(seed.wisp).30f+seed.tint*.23f else .56f+seed.tint*.27f
            val b=1f
            val alpha=fade*envelope*(if(seed.wisp).39f else .92f)
            vertex(-1f,-1f,r,g,b,alpha);vertex(1f,-1f,r,g,b,alpha);vertex(1f,1f,r,g,b,alpha)
            vertex(-1f,-1f,r,g,b,alpha);vertex(1f,1f,r,g,b,alpha);vertex(-1f,1f,r,g,b,alpha)
        }
        if(used==0)return
        val gl=Gdx.gl
        gl.glEnable(GL20.GL_DEPTH_TEST);gl.glDepthFunc(GL20.GL_LEQUAL);gl.glDepthMask(false)
        gl.glDisable(GL20.GL_CULL_FACE);gl.glEnable(GL20.GL_BLEND);gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE)
        mesh.setVertices(vertices,0,used)
        shader.bind();shader.setUniformMatrix("u_proj",cam.combined)
        mesh.render(shader,GL20.GL_TRIANGLES,0,used/9)
        gl.glDepthMask(true);gl.glDisable(GL20.GL_BLEND)
    }
    fun dispose(){mesh.dispose();shader.dispose()}
    companion object{
        private const val COUNT=138
        private const val VERT="""
            attribute vec3 a_position;
            attribute vec4 a_color;
            attribute vec2 a_texCoord0;
            uniform mat4 u_proj;
            varying mediump vec4 v_colour;
            varying mediump vec2 v_uv;
            void main(){v_colour=a_color;v_uv=a_texCoord0;gl_Position=u_proj*vec4(a_position,1.0);}
        """
        private const val FRAG="""
            #ifdef GL_ES
            precision mediump float;
            #endif
            varying mediump vec4 v_colour;
            varying mediump vec2 v_uv;
            void main(){
                float d=dot(v_uv,v_uv);
                float soft=exp(-d*3.8)*(1.0-smoothstep(.60,1.0,d));
                float detail=.76+.24*sin(v_uv.x*7.0+sin(v_uv.y*9.0)*2.0);
                gl_FragColor=vec4(v_colour.rgb,v_colour.a*soft*detail);
            }
        """
    }
}
