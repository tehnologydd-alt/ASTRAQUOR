package com.astraquor.game.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.g3d.*
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.attributes.BlendingAttribute
import com.badlogic.gdx.graphics.g3d.attributes.IntAttribute
import com.badlogic.gdx.graphics.g3d.attributes.DepthTestAttribute
import com.badlogic.gdx.graphics.g3d.attributes.TextureAttribute
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight
import com.badlogic.gdx.graphics.g3d.utils.ModelBuilder
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.math.Quaternion
import kotlin.math.*
import com.astraquor.game.model.AltairSystem
import com.astraquor.game.model.FlightMotion

/** Distant celestial layer. Independent of local combat coordinates. */
internal class AltairSky {
    private val batch=ModelBatch()
    private val models=mutableListOf<Model>()
    private val textures=mutableListOf<Texture>()
    private val camera=PerspectiveCamera()
    private val light=Environment().apply {
        set(ColorAttribute(ColorAttribute.AmbientLight,.12f,.13f,.17f,1f))
        add(DirectionalLight().set(1f,.84f,.63f,-.4f,-.2f,-1f))
    }
    private data class Body(val instance:ModelInstance,val direction:Vector3,val radius:Float,val spin:Float)
    private val bodies=mutableListOf<Body>()
    private val rings=mutableListOf<Body>()
    private val halos=mutableListOf<Body>()
    private lateinit var nebula:ModelInstance
    private val attrs=(VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal or VertexAttributes.Usage.TextureCoordinates).toLong()
    private fun noise(x:Float,y:Float,z:Float):Float {
        return (sin(x*7.1f+sin(z*4.3f))*cos(y*8.2f+z*3.1f)*.5f+
            sin(x*19f+y*13f+z*11f)*.22f+cos(x*41f-z*31f+y*17f)*.10f)
    }
    private fun texture(kind:Int):Texture {
        val p=Pixmap(512,256,Pixmap.Format.RGBA8888)
        for(y in 0 until p.height)for(x in 0 until p.width){
            val a=x.toFloat()/p.width*2f*PI.toFloat()
            val b=y.toFloat()/p.height*PI.toFloat()
            val nx=cos(a)*sin(b);val ny=cos(b);val nz=sin(a)*sin(b)
            val n=noise(nx,ny,nz)
            val c=when(kind){
                0->if(n>.18f)Color(.78f,.29f,.09f,1f) else Color(.25f+n*.12f,.17f,.13f,1f)
                1->if(abs(ny)>.88f||noise(nx*2f,ny*2f,nz*2f)>.48f)Color(.83f,.88f,.91f,1f) else if(n>.03f)Color(.29f+n*.24f,.43f,.23f,1f) else Color(.055f,.22f,.40f-n*.15f,1f)
                2->{val v=.5f+.5f*sin(ny*36f+n*2f);Color(.49f+v*.35f,.31f+v*.34f,.20f+v*.29f,1f)}
                3->Color(.42f+n*.25f,.62f+n*.23f,.76f+n*.20f,1f)
                else->Color(.40f+n*.25f,.39f+n*.25f,.36f+n*.25f,1f)
            }
            p.drawPixel(x,y,Color.rgba8888(c))
        }
        val t=Texture(p,true);p.dispose();t.setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear);textures.add(t);return t
    }
    private fun add(kind:Int,x:Float,y:Float,z:Float,r:Float,spin:Float){
        val mat=if(kind==5)Material(ColorAttribute.createDiffuse(1f,.77f,.38f,1f),ColorAttribute.createEmissive(1f,.65f,.22f,1f))
            else Material(TextureAttribute.createDiffuse(texture(kind)))
        val m=ModelBuilder().createSphere(2f,2f,2f,48,32,mat,attrs);models.add(m)
        bodies.add(Body(ModelInstance(m),Vector3(x,y,z).nor(),r,spin))
    }
    private fun ring(x:Float,y:Float,z:Float,inner:Float,outer:Float,color:Color){
        val builder=ModelBuilder();builder.begin()
        val mat=Material(ColorAttribute.createDiffuse(color),ColorAttribute.createEmissive(color.r*.35f,color.g*.35f,color.b*.35f,1f),IntAttribute.createCullFace(GL20.GL_NONE),BlendingAttribute(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA,color.a))
        val part=builder.part("ring",GL20.GL_TRIANGLES,(VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal).toLong(),mat)
        for(i in 0 until 128){
            val a=i*2f*PI.toFloat()/128f;val b=(i+1)*2f*PI.toFloat()/128f
            part.rect(Vector3(cos(a)*inner,0f,sin(a)*inner),Vector3(cos(b)*inner,0f,sin(b)*inner),Vector3(cos(b)*outer,0f,sin(b)*outer),Vector3(cos(a)*outer,0f,sin(a)*outer),Vector3.Y)
        }
        val model=builder.end();models.add(model);rings.add(Body(ModelInstance(model),Vector3(x,y,z).nor(),1f,0f))
    }
    private fun cloudTexture():Texture {
        val p=Pixmap(1024,512,Pixmap.Format.RGBA8888)
        for(y in 0 until p.height)for(x in 0 until p.width){
            val a=x.toFloat()/p.width*2f*PI.toFloat();val b=y.toFloat()/p.height*PI.toFloat()
            val nx=cos(a)*sin(b);val ny=cos(b);val nz=sin(a)*sin(b)
            val band=exp(-abs(ny+.22f*sin(a*2f))*5f)
            val n=(.52f+noise(nx*.55f,ny*.55f,nz*.55f)*.65f+noise(nx*2f,ny*2f,nz*2f)*.22f).coerceIn(0f,1f)
            val v=band*n*n
            val warm=(.5f+.5f*sin(a+1.2f))
            p.drawPixel(x,y,Color.rgba8888(.008f+v*(.10f+warm*.19f),.012f+v*.105f,.024f+v*(.25f-warm*.13f),1f))
        }
        val t=Texture(p,true);p.dispose();t.setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear);textures.add(t);return t
    }
    private fun halo(x:Float,y:Float,z:Float,r:Float,color:Color,solar:Boolean=false){
        val p=Pixmap(256,256,Pixmap.Format.RGBA8888)
        for(j in 0 until 256)for(i in 0 until 256){
            val dx=(i-127.5f)/127.5f;val dy=(j-127.5f)/127.5f;val d=sqrt(dx*dx+dy*dy)
            val a=if(solar) exp(-max(0f,d-.34f)*7f)*(1f-d).coerceIn(0f,1f)*.85f
                else exp(-abs(d-.79f)*24f)*(1f-d).coerceIn(0f,1f)*1.9f
            p.drawPixel(i,j,Color.rgba8888(color.r,color.g,color.b,a.coerceIn(0f,1f)))
        }
        val t=Texture(p);p.dispose();t.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);textures.add(t)
        val mat=Material(TextureAttribute.createDiffuse(t),ColorAttribute.createEmissive(color.r*.35f,color.g*.35f,color.b*.35f,1f),BlendingAttribute(GL20.GL_SRC_ALPHA,GL20.GL_ONE,1f),IntAttribute.createCullFace(GL20.GL_NONE),DepthTestAttribute(GL20.GL_LEQUAL,false))
        val m=ModelBuilder().createRect(-1f,-1f,0f,1f,-1f,0f,1f,1f,0f,-1f,1f,0f,0f,0f,1f,mat,attrs);models.add(m)
        halos.add(Body(ModelInstance(m),Vector3(x,y,z).nor(),r,0f))
    }
    private val stationInstances=mutableListOf<ModelInstance>()
    private fun station(kind:Int):ModelInstance{
        val builder=ModelBuilder();builder.begin()
        val a=(VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal).toLong()
        val armor=Material(ColorAttribute.createDiffuse(.42f,.45f,.48f,1f))
        val dark=Material(ColorAttribute.createDiffuse(.15f,.18f,.21f,1f))
        val gold=Material(ColorAttribute.createDiffuse(.9f,.47f,.12f,1f),ColorAttribute.createEmissive(.8f,.28f,.035f,1f))
        val hull=builder.part("armor",GL20.GL_TRIANGLES,a,armor)
        val frame=builder.part("frame",GL20.GL_TRIANGLES,a,dark)
        val lights=builder.part("lights",GL20.GL_TRIANGLES,a,gold)
        hull.box(0f,0f,0f,.65f,.34f,1.15f)
        frame.box(0f,0f,0f,1.55f,.15f,.30f)
        for(side in listOf(-1f,1f)){
            hull.box(side*.58f,0f,0f,.34f,.27f,if(kind==0)1.55f else .85f)
            for(i in -2..2){
                frame.box(side*.58f,.17f,i*.14f,.29f,.07f,.055f)
                lights.box(side*.76f,.02f,i*.14f,.025f,.07f,.065f)
            }
            if(kind==0)frame.box(side*.83f,.12f,0f,.09f,.35f,1.5f)
            if(kind==1)hull.box(side*.4f,.36f,0f,.23f,.52f,.25f)
            if(kind==2)hull.box(side*.46f,-.22f,.28f,.4f,.24f,.42f)
            if(kind==3)frame.box(side*.52f,.24f,.35f,.18f,.18f,.65f)
        }
        hull.box(0f,.24f,-.32f,.38f,.20f,.38f)
        lights.box(0f,.34f,-.32f,.30f,.025f,.23f)
        val m=builder.end();models.add(m);return ModelInstance(m)
    }
    init {
        repeat(4){stationInstances.add(station(it))}
        val skyMat=Material(TextureAttribute.createDiffuse(cloudTexture()),IntAttribute.createCullFace(GL20.GL_NONE))
        val sky=ModelBuilder().createSphere(2f,2f,2f,48,32,skyMat,attrs);models.add(sky);nebula=ModelInstance(sky)
        halo(-.65f,.22f,1f,21f,Color(1f,.53f,.13f,1f),true)
        halo(.40f,.12f,1f,11.3f,Color(.22f,.62f,1f,1f))
        halo(-.65f,.35f,-1f,7.6f,Color(.38f,.68f,1f,1f))
        add(5,-.65f,.22f,1f,7f,0f)
        add(0,-.92f,-.19f,.62f,3f,.6f)
        add(1,.40f,.12f,1f,9f,.5f)
        add(4,.58f,.19f,1f,1.7f,.2f)
        add(2,1f,-.24f,-.45f,15f,.8f)
        ring(1f,-.24f,-.45f,19f,23f,Color(.65f,.53f,.37f,.68f))
        ring(1f,-.24f,-.45f,24f,29f,Color(.78f,.65f,.48f,.48f))
        ring(1f,-.24f,-.45f,30f,34f,Color(.46f,.39f,.31f,.32f))
        add(3,-.65f,.35f,-1f,6f,.4f)
        add(4,-.8f,.46f,-1f,1.4f,.2f)
    }
    private var time=0f
    fun drawNebula(source:PerspectiveCamera,inverse:Quaternion?){
        camera.fieldOfView=source.fieldOfView;camera.viewportWidth=source.viewportWidth;camera.viewportHeight=source.viewportHeight
        camera.near=1f;camera.far=500f;camera.position.setZero();camera.direction.set(source.direction);camera.up.set(source.up);camera.update()
        nebula.transform.idt();if(inverse!=null)nebula.transform.rotate(inverse);nebula.transform.scale(350f,350f,350f)
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthMask(true);batch.begin(camera);batch.render(nebula);batch.end();Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT)
    }
    fun draw(source:PerspectiveCamera,inverse:Quaternion?,pose:FlightMotion.Pose){
        time=(time+Gdx.graphics.deltaTime.coerceIn(0f,.05f))%7200f
        camera.fieldOfView=source.fieldOfView;camera.viewportWidth=source.viewportWidth;camera.viewportHeight=source.viewportHeight
        camera.near=.05f;camera.far=100000f;camera.position.setZero()
        camera.direction.set(source.direction);camera.up.set(source.up);camera.update()
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthMask(true)
        fun relative(b:Body):Vector3 {
            val unit=AltairSystem.METRES_PER_SKY_UNIT
            return b.direction.cpy().scl(AltairSystem.SKY_DISTANCE).sub((pose.x/unit).toFloat(),(pose.y/unit).toFloat(),(pose.z/unit).toFloat())
        }
        batch.begin(camera)
        for(b in bodies){
            val pos=relative(b);inverse?.transform(pos)
            b.instance.transform.idt().translate(pos)
            if(inverse!=null)b.instance.transform.rotate(inverse)
            b.instance.transform.rotate(Vector3.Y,time*b.spin).scale(b.radius,b.radius,b.radius)
            batch.render(b.instance,light)
        }
        AltairSystem.stations.forEachIndexed{i,b->
            val unit=AltairSystem.METRES_PER_SKY_UNIT
            val pos=Vector3(((b.x-pose.x)/unit).toFloat(),((b.y-pose.y)/unit).toFloat(),((b.z-pose.z)/unit).toFloat())
            inverse?.transform(pos)
            val instance=stationInstances[i]
            instance.transform.idt().translate(pos)
            if(inverse!=null)instance.transform.rotate(inverse)
            val size=(b.radius/unit).toFloat()
            instance.transform.rotate(Vector3.Y,i*37f).scale(size,size,size)
            batch.render(instance,light)
        }
        for(b in rings){
            val pos=relative(b);inverse?.transform(pos)
            b.instance.transform.idt().translate(pos)
            if(inverse!=null)b.instance.transform.rotate(inverse)
            b.instance.transform.rotate(Vector3.Z,22f).rotate(Vector3.X,18f)
            batch.render(b.instance,light)
        }
        for(b in halos){
            val pos=relative(b);inverse?.transform(pos)
            val normal=pos.cpy().nor().scl(-1f)
            b.instance.transform.idt().translate(pos).rotate(Vector3.Z,normal).scale(b.radius,b.radius,b.radius)
            batch.render(b.instance)
        }
        batch.end()
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT)
    }
    fun dispose(){batch.dispose();models.forEach{it.dispose()};textures.forEach{it.dispose()}}
}
