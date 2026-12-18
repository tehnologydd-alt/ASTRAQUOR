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
    private val sunLight=DirectionalLight().set(1f,.91f,.79f,-.4f,-.2f,-1f)
    private val light=Environment().apply {
        set(ColorAttribute(ColorAttribute.AmbientLight,.12f,.13f,.17f,1f))
        add(sunLight)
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
    // Continuous 3D value noise avoids longitude seams and polar stretching.
    private fun hash(x:Int,y:Int,z:Int):Float{
        var h=x*73856093 xor y*19349663 xor z*83492791
        h=(h xor (h ushr 13))*1274126177
        return ((h xor (h ushr 16)) and 65535)/32767.5f-1f
    }
    private fun terrain(x:Float,y:Float,z:Float):Float{
        val ix=floor(x).toInt();val iy=floor(y).toInt();val iz=floor(z).toInt()
        fun smooth(v:Float)=v*v*(3f-2f*v)
        val a=smooth(x-ix);val b=smooth(y-iy);val c=smooth(z-iz)
        fun mix(u:Float,v:Float,t:Float)=u+(v-u)*t
        fun layer(k:Int)=mix(mix(hash(ix,iy,k),hash(ix+1,iy,k),a),mix(hash(ix,iy+1,k),hash(ix+1,iy+1,k),a),b)
        return mix(layer(iz),layer(iz+1),c)
    }
    private fun fbm(x:Float,y:Float,z:Float):Float{
        var f=1f;var a=.55f;var n=0f
        repeat(5){n+=terrain(x*f,y*f,z*f)*a;f*=2.03f;a*=.48f}
        return n
    }
    private fun texture(kind:Int):Texture {
        val p=Pixmap(2048,1024,Pixmap.Format.RGBA8888)
        for(y in 0 until p.height){
            val b=(y+.5f)/p.height*PI.toFloat();val ny=cos(b);val sb=sin(b)
            for(x in 0 until p.width){
                val a=(x+.5f)/p.width*2f*PI.toFloat()
                val nx=cos(a)*sb;val nz=sin(a)*sb
                val n=fbm(nx*3.4f+12f,ny*3.4f,nz*3.4f)
                val detail=terrain(nx*95f,ny*95f,nz*95f)
                val ridge=abs(terrain(nx*17f+n*2f,ny*17f,nz*17f))
                val c=when(kind){
                    0->{
                        val lava=(1f-ridge*22f).coerceIn(0f,1f)*(.5f+n).coerceIn(0f,1f)
                        val rock=.13f+n*.12f+detail*.035f
                        Color(rock+lava*.85f,rock*.78f+lava*.27f,rock*.67f+lava*.025f,1f)
                    }
                    1->{
                        val coast=n+.035f
                        val ice=abs(ny)>.86f+n*.15f
                        val cloud=((fbm(nx*8f+32f,ny*8f,nz*8f)-.12f)*4f).coerceIn(0f,.94f)
                        val land=if(ice)Color(.82f,.87f,.9f,1f) else if(coast<0f)Color(.018f,.09f+(.13f+coast).coerceAtLeast(0f)*.7f,.23f+(.15f+coast).coerceAtLeast(0f),1f)
                        else if(coast<.035f)Color(.45f,.43f,.27f,1f)
                        else if(coast>.26f)Color(.48f+detail*.10f,.43f,.36f,1f)
                        else Color(.18f+abs(ny)*.22f+detail*.05f,.32f+detail*.08f,.13f,1f)
                        land.lerp(Color(.94f,.95f,.97f,1f),cloud)
                    }
                    2->{
                        val warp=fbm(nx*7f,ny*16f,nz*7f)
                        val v=(.5f+.32f*sin(ny*42f+warp*5f)+.12f*sin(ny*110f+warp*9f)+detail*.04f).coerceIn(0f,1f)
                        Color(.40f+v*.46f,.25f+v*.47f,.16f+v*.44f,1f)
                    }
                    3->{
                        val crack=(1f-ridge*25f).coerceIn(0f,1f)
                        Color(.57f+n*.30f-crack*.28f,.72f+n*.23f-crack*.21f,.83f+n*.19f-crack*.12f,1f)
                    }
                    else->{
                        val crater=abs(terrain(nx*25f,ny*25f,nz*25f))
                        val v=.36f+n*.24f+detail*.08f-(1f-crater*4f).coerceIn(0f,1f)*.10f
                        Color(v,v*.96f,v*.89f,1f)
                    }
                }
                p.drawPixel(x,y,Color.rgba8888(c.clamp()))
            }
        }
        val t=Texture(p,true);p.dispose();t.setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear);textures.add(t);return t
    }
    private fun add(kind:Int,x:Float,y:Float,z:Float,r:Float,spin:Float){
        val mat=if(kind==5)Material(ColorAttribute.createDiffuse(1f,.77f,.38f,1f),ColorAttribute.createEmissive(1f,.65f,.22f,1f))
            else Material(TextureAttribute.createDiffuse(texture(kind)))
        val m=ModelBuilder().createSphere(2f,2f,2f,96,64,mat,attrs);models.add(m)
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
        val hull=builder.part("armor",GL20.GL_TRIANGLES,a,Material(ColorAttribute.createDiffuse(.44f,.47f,.49f,1f)))
        val dark=builder.part("structure",GL20.GL_TRIANGLES,a,Material(ColorAttribute.createDiffuse(.11f,.14f,.17f,1f)))
        val trim=builder.part("trim",GL20.GL_TRIANGLES,a,Material(ColorAttribute.createDiffuse(.65f,.38f,.12f,1f)))
        val light=builder.part("lights",GL20.GL_TRIANGLES,a,Material(ColorAttribute.createDiffuse(.95f,.60f,.21f,1f),ColorAttribute.createEmissive(.85f,.35f,.07f,1f)))
        val glass=builder.part("windows",GL20.GL_TRIANGLES,a,Material(ColorAttribute.createDiffuse(.16f,.32f,.42f,1f),ColorAttribute.createEmissive(.08f,.22f,.32f,1f)))
        fun armored(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float){
            val cut=min(w,h)*.24f
            val outline=listOf(
                -w/2+cut to -h/2, w/2-cut to -h/2,
                w/2 to -h/2+cut,w/2 to h/2-cut,
                w/2-cut to h/2,-w/2+cut to h/2,
                -w/2 to h/2-cut,-w/2 to -h/2+cut)
            fun v(i:Int,zz:Float,k:Float):Vector3{
                val q=outline[i%8];return Vector3(x+q.first*k,y+q.second*k,z+zz)
            }
            fun face(a:Vector3,b:Vector3,c:Vector3,d:Vector3){
                val n=b.cpy().sub(a).crs(c.cpy().sub(a)).nor()
                hull.rect(a,b,c,d,n)
            }
            for(i in 0..7){
                val j=(i+1)%8
                face(v(j,-d*.38f,1f),v(i,-d*.38f,1f),v(i,d*.38f,1f),v(j,d*.38f,1f))
                face(v(j,-d*.5f,.76f),v(i,-d*.5f,.76f),v(i,-d*.38f,1f),v(j,-d*.38f,1f))
                face(v(j,d*.38f,1f),v(i,d*.38f,1f),v(i,d*.5f,.76f),v(j,d*.5f,.76f))
                face(Vector3(x,y,z-d*.5f),v(j,-d*.5f,.76f),v(i,-d*.5f,.76f),Vector3(x,y,z-d*.5f))
                face(Vector3(x,y,z+d*.5f),v(i,d*.5f,.76f),v(j,d*.5f,.76f),Vector3(x,y,z+d*.5f))
            }
        }
        fun module(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float){
            armored(x,y,z,w,h,d)
            for(side in listOf(-1f,1f)){
                for(i in 0..4){
                    val zz=z+d*((i+.5f)/5f-.5f)
                    hull.box(x,y+side*(h*.5f+.008f),zz,w*.64f,.025f,d*.175f)
                    dark.box(x+side*w*.49f,y,zz,.025f,h*.44f,d*.055f)
                    light.box(x+side*(w*.5f+.016f),y+h*.18f,zz,.018f,.028f,d*.10f)
                }
            }
        }
        fun dock(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float){
            dark.box(x,y-h*.5f,z,w,.065f,d)
            dark.box(x,y+h*.5f,z,w,.065f,d)
            for(side in listOf(-1f,1f)){
                hull.box(x+side*w*.5f,y,z,.07f,h,d)
                for(i in 0..5)light.box(x+side*(w*.5f-.045f),y-h*.36f,z+d*(i/5f-.5f),.025f,.025f,.045f)
            }
            dark.box(x,y,z-d*.5f,w,h,.07f)
            trim.box(x,y+h*.5f,z+d*.5f,w,.085f,.06f)
            dark.box(x,y-h*.5f-.04f,z+d*.72f,w*1.18f,.09f,d*.48f)
            for(side in listOf(-1f,1f)){
                armored(x+side*w*.57f,y,z+d*.36f,.13f,h*1.25f,.30f)
                for(i in 0..5)light.box(x+side*w*.49f,y-h*.5f+.012f,z+d*(.51f+i*.065f),.035f,.012f,.025f)
            }
        }
        when(kind){
            0->{
                module(0f,0f,-.48f,1.18f,.30f,.38f)
                for(side in listOf(-1f,1f)){
                    module(side*.65f,0f,.12f,.28f,.28f,1.48f)
                    for(i in 0..3){
                        val z=-.35f+i*.32f
                        hull.box(side*.47f,.25f,z,.40f,.10f,.10f)
                        dark.box(side*.65f,.40f,z,.10f,.34f,.10f)
                        light.box(side*.45f,.30f,z,.035f,.035f,.07f)
                    }
                }
                dock(0f,0f,.24f,.76f,.44f,1.02f)
            }
            1->{
                module(0f,0f,0f,.72f,.38f,1.15f)
                for(side in listOf(-1f,1f)){
                    module(side*.54f,-.06f,0f,.34f,.28f,.95f)
                    for(i in -1..1){
                        val z=i*.30f
                        hull.box(side*.54f,.28f,z,.24f,.48f,.23f)
                        dark.box(side*.54f,.55f,z,.18f,.09f,.18f)
                        trim.box(side*.54f,.40f,z,.26f,.045f,.25f)
                        dark.box(side*.30f,.12f,z,.38f,.10f,.10f)
                    }
                }
                dock(0f,-.10f,.66f,.40f,.24f,.30f)
            }
            2->{
                module(0f,0f,0f,.58f,.30f,1.25f)
                for(side in listOf(-1f,1f)){
                    dark.box(side*.48f,0f,0f,.48f,.14f,1.12f)
                    for(i in -1..1){
                        module(side*.53f,.04f,i*.36f,.34f,.26f,.29f)
                        trim.box(side*.53f,.19f,i*.36f,.34f,.03f,.045f)
                    }
                    dock(side*.52f,-.20f,.30f,.34f,.20f,.52f)
                }
                module(0f,.26f,-.25f,.42f,.22f,.48f)
            }
            else->{
                module(0f,0f,0f,.82f,.42f,1.35f)
                for(side in listOf(-1f,1f)){
                    module(side*.53f,0f,0f,.36f,.34f,.88f)
                    for(i in -1..1){
                        val z=i*.30f
                        hull.box(side*.53f,.25f,z,.23f,.14f,.23f)
                        dark.box(side*.53f,.34f,z,.15f,.07f,.29f)
                        hull.box(side*.53f,.36f,z+.20f,.06f,.06f,.28f)
                    }
                }
                dock(0f,-.10f,.72f,.45f,.26f,.34f)
                hull.box(0f,.37f,-.36f,.38f,.26f,.38f)
            }
        }
        armored(0f,.28f,-.44f,.38f,.20f,.32f)
        for(side in listOf(-1f,1f)){
            armored(side*.46f,-.24f,-.24f,.20f,.30f,.38f)
            for(i in 0..5)dark.box(side*.46f,-.39f,-.38f+i*.052f,.15f,.035f,.022f)
        }
        for(i in -2..2)glass.box(i*.055f,.30f,-.287f,.038f,.042f,.015f)
        dark.box(0f,.48f,-.44f,.035f,.25f,.035f)
        light.box(0f,.62f,-.44f,.065f,.04f,.065f)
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
            val ray=b.direction.cpy().sub(bodies.first().direction).nor()
            inverse?.transform(ray);batch.flush();sunLight.direction.set(ray)
            batch.render(b.instance,light)
        }
        batch.flush()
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
