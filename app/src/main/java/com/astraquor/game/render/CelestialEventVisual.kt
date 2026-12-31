package com.astraquor.game.render

import com.astraquor.game.model.*
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.g3d.*
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight
import com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Quaternion
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Real world-space trajectories with an inexpensive, shared mesh for all
 * soft trails, comae and impact flashes. Five lazily cached comet nuclei and one reusable meteor core. */
internal class CelestialEventVisual {
    private val timeline=CelestialEvents.Timeline()
    private var lastSector=-1
    private var lastTime=Double.NaN
    private var frame=CelestialEvents.Frame(null,emptyList())
    private var lastKind:CelestialEvents.CometKind?=null
    private var lastCount:Int?=null
    private val mesh=Mesh(false,32768,0,VertexAttribute.Position(),VertexAttribute.ColorUnpacked())
    private val shader=ShaderProgram(VERTEX,FRAGMENT)
    private val data=FloatArray(32768*7)
    private var used=0
    private val batch=ModelBatch()
    private val cometModels=mutableMapOf<CelestialEvents.CometKind,Model>()
    private val cometInstances=mutableMapOf<CelestialEvents.CometKind,ModelInstance>()
    private var rockModel:Model?=null
    private var rockInstance:ModelInstance?=null
    private val sun=DirectionalLight().set(1f,.91f,.79f,-1f,-.2f,0f)
    private val light=Environment().apply{
        set(ColorAttribute(ColorAttribute.AmbientLight,.31f,.34f,.39f,1f));add(sun)
    }
    init{if(!shader.isCompiled)Gdx.app.error("CelestialEvents",shader.log)}
    private fun core(ice:Boolean,kind:CelestialEvents.CometKind=CelestialEvents.CometKind.ICE):Model{
        val b=ModelBuilder();b.begin()
        val colour=if(ice)tint(kind.nucleus) else Color(.42f,.34f,.29f,1f)
        val attrs=(VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal).toLong()
        val part=b.part("nucleus",GL20.GL_TRIANGLES,attrs,Material(ColorAttribute.createDiffuse(colour)))
        val rows=12;val sides=18
        val points=Array(rows+1){i->Array(sides+1){j->
            val theta=PI.toFloat()*i/rows;val phi=2f*PI.toFloat()*j/sides
            val d=Vector3(sin(theta)*cos(phi),cos(theta),sin(theta)*sin(phi))
            val p=d.cpy().scl(AsteroidModel.radial(d,if(ice)261+kind.ordinal*17 else 262))
            if(ice)p.scl(kind.shape.toFloat(),(1.0/sqrt(kind.shape)*.92).toFloat(),1f)
            MeshPartBuilder.VertexInfo().setPos(p).setNor(d)
        }}
        for(i in 0 until rows)for(j in 0 until sides){
            val a=points[i][j];val c=points[i][j+1];val d=points[i+1][j+1];val e=points[i+1][j]
            if(i>0)part.triangle(a,c,e)
            if(i<rows-1)part.triangle(c,d,e)
        }
        return b.end()
    }
    private fun nucleus(ice:Boolean,kind:CelestialEvents.CometKind=CelestialEvents.CometKind.ICE):ModelInstance{
        if(ice)return cometInstances.getOrPut(kind){ModelInstance(cometModels.getOrPut(kind){core(true,kind)})}
        if(rockInstance==null){val m=core(false);rockModel=m;rockInstance=ModelInstance(m)}
        return requireNotNull(rockInstance)
    }
    private fun sample(system:GalaxySystem,time:Double,kind:CelestialEvents.CometKind?,count:Int?):CelestialEvents.Frame{
        if(lastSector!=system.id||lastTime!=time||lastKind!=kind||lastCount!=count){
            lastSector=system.id;lastTime=time;lastKind=kind;lastCount=count;frame=timeline.sample(system,time,kind,count)
        }
        return frame
    }
    private fun vertex(p:Vector3,c:Color,a:Float){
        data[used++]=p.x;data[used++]=p.y;data[used++]=p.z
        data[used++]=c.r;data[used++]=c.g;data[used++]=c.b;data[used++]=a.coerceIn(0f,1f)
    }
    private fun quad(a:Vector3,b:Vector3,c:Vector3,d:Vector3,tint:Color,aa:Float,ab:Float,ac:Float,ad:Float){
        if(used+42>data.size)return
        vertex(a,tint,aa);vertex(b,tint,ab);vertex(c,tint,ac)
        vertex(a,tint,aa);vertex(c,tint,ac);vertex(d,tint,ad)
    }
    private fun ribbon(cam:PerspectiveCamera,points:List<Vector3>,widths:FloatArray,alphas:FloatArray,tint:Color){
        val offsets=floatArrayOf(-1f,-.68f,-.36f,0f,.36f,.68f,1f)
        val fade=floatArrayOf(0f,.12f,.48f,1f,.48f,.12f,0f)
        var previousSide:Vector3?=null
        val sides=points.indices.map{i->
            val tangent=points[minOf(i+1,points.lastIndex)].cpy().sub(points[maxOf(i-1,0)])
            val side=tangent.crs(cam.position.cpy().sub(points[i])).nor()
            if(side.len2()<.001f)side.set(cam.direction).crs(cam.up).nor()
            if(previousSide?.dot(side)?.let{it<0f}==true)side.scl(-1f)
            previousSide=side
            side
        }
        // Adjacent strips use identical vertices at each join.
        val edges=points.indices.map{i->Array(offsets.size){k->points[i].cpy().mulAdd(sides[i],widths[i]*offsets[k])}}
        for(i in 0 until points.lastIndex)for(k in 0 until offsets.lastIndex)
            quad(edges[i][k],edges[i][k+1],edges[i+1][k+1],edges[i+1][k],
                tint,alphas[i]*fade[k],alphas[i]*fade[k+1],alphas[i+1]*fade[k+1],alphas[i+1]*fade[k])
    }
    private fun glow(cam:PerspectiveCamera,p:Vector3,r:Float,tint:Color,opacity:Float){
        if(r<=0f||opacity<=.001f)return
        val right=cam.direction.cpy().crs(cam.up).nor();val up=cam.up.cpy().nor()
        val radii=floatArrayOf(0f,.12f,.36f,.68f,1f)
        val fade=floatArrayOf(1f,.88f,.36f,.065f,0f)
        fun v(i:Int,j:Int):Vector3{
            val a=j*2f*PI.toFloat()/20f
            return p.cpy().mulAdd(right,cos(a)*r*radii[i]).mulAdd(up,sin(a)*r*radii[i])
        }
        for(i in 0 until radii.lastIndex)for(j in 0 until 20)
            quad(v(i,j),v(i,j+1),v(i+1,j+1),v(i+1,j),tint,opacity*fade[i],opacity*fade[i],opacity*fade[i+1],opacity*fade[i+1])
    }
    private fun shock(p:Vector3,normal:Vector3,r:Float,opacity:Float,tint:Color){
        val u=normal.cpy().crs(if(abs(normal.y)>.9f)Vector3.X else Vector3.Y).nor()
        val v=normal.cpy().crs(u).nor()
        fun ring(j:Int,f:Float):Vector3{
            val angle=j*2f*PI.toFloat()/32f
            return p.cpy().mulAdd(u,cos(angle)*r*f).mulAdd(v,sin(angle)*r*f)
        }
        for(j in 0 until 32){
            quad(ring(j,.80f),ring(j+1,.80f),ring(j+1,.94f),ring(j,.94f),tint,0f,0f,opacity,opacity)
            quad(ring(j,.94f),ring(j+1,.94f),ring(j+1,1.06f),ring(j,1.06f),tint,opacity,opacity,0f,0f)
        }
    }
    fun draw(cam:PerspectiveCamera,system:GalaxySystem,pose:FlightMotion.Pose,inverse:Quaternion?,time:Double,local:Boolean,kind:CelestialEvents.CometKind?=null,count:Int?=null){
        val events=sample(system,time,kind,count)
        val origin=TrafficPoint(pose.x,pose.y,pose.z)
        val unit=if(local)ShipScale.sceneMetresPerUnit.toDouble() else AltairSystem.METRES_PER_SKY_UNIT
        fun direction(p:TrafficPoint):Vector3{
            val v=Vector3(p.x.toFloat(),p.y.toFloat(),p.z.toFloat())
            if(inverse!=null)FlightAttitude.transformVector(inverse,v)
            return v
        }
        fun point(p:TrafficPoint)=direction((p-origin)*(1.0/unit))
        val comets=events.comets.filter{
            val distance=it.position.distance(origin)
            (distance<LOCAL_RANGE)==local && distance/unit<cam.far+it.tailLength*2/unit && distance<1_450_000.0
        }
        if(comets.isEmpty()&&(local||events.meteors.isEmpty()))return
        used=0
        // Opaque cores share the lighting and the ordinary depth buffer.
        batch.begin(cam)
        for(comet in comets){
            val p=point(comet.position)
            val radius=(comet.radius/unit).toFloat()
            if(cam.frustum.sphereInFrustum(p,radius*1.7f)){
                val instance=nucleus(true,comet.kind)
                instance.transform.idt().translate(p).rotate(Vector3.Y,comet.spin).rotate(Vector3.X,comet.spin*.27f).scale(radius,radius,radius)
                sun.direction.set(direction(comet.antiSun)).nor()
                batch.render(instance,light)
            }
        }
        if(!local)for(m in events.meteors)if(m.major&&m.opacity>.001f){
            val p=point(m.position);val r=(m.radius/unit).toFloat()
            if(cam.frustum.sphereInFrustum(p,r*1.3f)){
                val instance=nucleus(false)
                instance.transform.idt().translate(p).rotate(Vector3.Y,(time*48.0%360).toFloat()).scale(r,r,r)
                val star=system.objects.firstOrNull{it.kind.stellar}?.body
                if(star!=null)sun.direction.set(direction(m.position-TrafficPoint(star.x,star.y,star.z))).nor()
                batch.render(instance,light)
            }
        }
        batch.end()
        if(!shader.isCompiled)return
        for(comet in comets){
            val p=point(comet.position)
            // A modest, continuous distance correction keeps the comet legible
            // in free flight without enlarging its physical nucleus or trajectory.
            val distance=comet.position.distance(origin)
            val boost=CometVisibility.scale(distance)
            val visibility=(1.0-((distance-1_000_000.0)/450_000.0).coerceIn(0.0,1.0)).let{(it*it*(3.0-2.0*it)).toFloat()}
            val tail=comet.tailLength*1.18
            val ion=tint(comet.kind.ion)
            val dustTint=tint(comet.kind.dust)
            val coreTint=ion.cpy().lerp(Color.WHITE,.32f)
            val extent=(tail/unit).toFloat()
            val middle=point(comet.position+comet.antiSun*(tail*.45))
            if(cam.frustum.sphereInFrustum(middle,extent*.92f)){
                glow(cam,p,(comet.radius*7.0*boost/unit).toFloat(),ion,comet.opacity*visibility*.77f)
                // The bright coma lies just in front of the nucleus, not behind
                // its opaque depth, while remaining occluded by other bodies.
                val front=p.cpy().mulAdd(cam.position.cpy().sub(p).nor(),(comet.radius*1.25/unit).toFloat())
                glow(cam,front,(comet.radius*2.8*boost/unit).toFloat(),coreTint,comet.opacity*visibility*.82f)
                val backwards=comet.velocity.unit()*(-1.0)
                // A broad dusty tail and a narrower, brighter ion stream
                // have independent soft falloff and no hard outline.
                for(dust in listOf(false,true)){
                    val divisions=44
                    val positions=ArrayList<Vector3>(divisions+1)
                    val widths=FloatArray(divisions+1);val alphas=FloatArray(divisions+1)
                    for(i in 0..divisions){
                        val t=i.toDouble()/divisions
                        val bend=if(dust)tail*.39*comet.kind.bend*t*t else tail*.035*comet.kind.bend*t*t
                        val length=tail*(if(dust).74 else 1.0)*t
                        positions.add(point(comet.position+comet.antiSun*length+backwards*bend))
                        widths[i]=(((comet.radius*(if(dust)1.8 else 1.0)+tail*(if(dust).104 else .042)*t)/unit)*boost*comet.kind.width).toFloat()
                        alphas[i]=(comet.opacity*visibility*(1.0-t).pow(1.0)*(if(dust).49 else .82)*
                            (.97+.03*sin(t*19.0-time*.65))).toFloat()
                    }
                    ribbon(cam,positions,widths,alphas,if(dust)dustTint else ion)
                    if(!dust){
                        val spine=FloatArray(widths.size){widths[it]*.30f}
                        val light=FloatArray(alphas.size){alphas[it]*.34f}
                        ribbon(cam,positions,spine,light,coreTint)
                    }
                }
            }
        }
        if(!local)for(m in events.meteors){
            if(m.flash>0f){
                val r=m.impactRadius
                val p=point(m.position+m.normal*max(45.0,m.body.radius*.002))
                val extent=((r*(.25+.75*(m.elapsed/(if(m.major)7.0 else 3.0)).coerceIn(0.0,1.0)))/unit).toFloat()
                if(!cam.frustum.sphereInFrustum(p,extent*1.5f))continue
                glow(cam,p,extent*(if(m.major)1.1f else .74f),FIRE,m.flash*.70f)
                glow(cam,p,extent*.38f,WHITE,m.flash*.88f)
                shock(p,direction(m.normal).nor(),extent,m.flash*.46f,FIRE)
            }else if(m.opacity>.001f){
                val p=point(m.position);val trail=point(m.trail)
                val width=(m.radius/unit).toFloat()
                val centre=p.cpy().lerp(trail,.5f)
                if(!cam.frustum.sphereInFrustum(centre,p.dst(trail)*.6f+width*5))continue
                val altitude=m.position.distance(TrafficPoint(m.body.x,m.body.y,m.body.z))-m.body.radius
                val heat=if(m.atmosphere)(1.0-altitude/(m.body.radius*.19)).coerceIn(0.0,1.0).toFloat() else .22f
                val colour=if(heat>.25f)FIRE else DUST
                ribbon(cam,listOf(p,p.cpy().lerp(trail,.28f),trail),
                    floatArrayOf(width*.7f,width*(2.4f+heat*2),width*3),
                    floatArrayOf(m.opacity*(.48f+heat*.5f),m.opacity*.42f,0f),colour)
                glow(cam,p,width*(1.8f+heat*4),colour,m.opacity*(.5f+heat*.35f))
                glow(cam,p,width*.92f,WHITE,m.opacity*.85f)
            }
        }
        if(used==0)return
        val gl=Gdx.gl
        gl.glEnable(GL20.GL_DEPTH_TEST);gl.glDepthFunc(GL20.GL_LEQUAL);gl.glDepthMask(false)
        gl.glDisable(GL20.GL_CULL_FACE);gl.glEnable(GL20.GL_BLEND)
        gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE)
        shader.bind();shader.setUniformMatrix("u_projView",cam.combined)
        mesh.setVertices(data,0,used);mesh.render(shader,GL20.GL_TRIANGLES,0,used/7)
        gl.glDepthMask(true);gl.glDisable(GL20.GL_BLEND)
    }
    fun dispose(){batch.dispose();mesh.dispose();shader.dispose();cometModels.values.forEach{it.dispose()};rockModel?.dispose()}
    companion object{
        private const val LOCAL_RANGE=26_000.0
        private fun tint(rgb:Int)=Color(((rgb shr 16) and 255)/255f,((rgb shr 8) and 255)/255f,(rgb and 255)/255f,1f)
        private val WHITE=Color(1f,.96f,.86f,1f)
        private val DUST=Color(.71f,.68f,.55f,1f)
        private val FIRE=Color(1f,.39f,.09f,1f)
        private const val VERTEX="""
            attribute vec3 a_position;
            attribute vec4 a_color;
            uniform mat4 u_projView;
            #ifdef GL_ES
            varying mediump vec4 v_color;
            #else
            varying vec4 v_color;
            #endif
            void main(){v_color=a_color;gl_Position=u_projView*vec4(a_position,1.0);}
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
