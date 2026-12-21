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
import com.astraquor.game.model.GalaxyCatalog
import com.astraquor.game.model.GalaxySystem
import com.astraquor.game.model.GalaxyEnvironment
import com.astraquor.game.model.SkyProfile
import com.astraquor.game.model.CelestialKind
import com.astraquor.game.model.FlightMotion
import com.astraquor.game.model.VegaStations
import com.astraquor.game.model.SiriusStations
import com.astraquor.game.model.OrionStations
import com.astraquor.game.model.StationGuide
import com.astraquor.game.model.PortSignal

/** Distant celestial layer. Independent of local combat coordinates. */
internal class AltairSky {
    private val batch=ModelBatch()
    private val researchVisuals=ResearchVisuals()
    private val reliefShader=PlanetSurfaceShader.create()
    private val reliefBatch=reliefShader?.let{ModelBatch(PlanetSurfaceShader.Provider(it))}
    private val coronaShader=SolarCoronaShader.create()
    private val coronaBatch=coronaShader?.let{ModelBatch(SolarCoronaShader.Provider(it))}
    private val planetTextures=mutableMapOf<Int,Texture>()
    private val models=mutableListOf<Model>()
    private val textures=mutableListOf<Texture>()
    private val camera=PerspectiveCamera()
    private val sunLight=DirectionalLight().set(1f,.91f,.79f,-.4f,-.2f,-1f)
    private val light=Environment().apply {
        set(ColorAttribute(ColorAttribute.AmbientLight,.12f,.13f,.17f,1f))
        add(sunLight)
    }
    private data class Body(val instance:ModelInstance,val celestial:AltairSystem.Body,val radius:Float,val spin:Float,val kind:Int=-1,val phase:Float=0f)
    private fun skyRadius(body:AltairSystem.Body)=(body.radius/AltairSystem.METRES_PER_SKY_UNIT).toFloat()
    private val bodies=mutableListOf<Body>()
    private val rings=mutableListOf<Body>()
    private val halos=mutableListOf<Body>()
    private lateinit var nebula:ModelInstance
    private lateinit var originalNebulaTexture:Texture
    private var activeNebulaTexture:Texture?=null
    private var photosphereModel:Model?=null
    private fun stellarModel():Model=photosphereModel?:run{
        val tile=SectorBackdrop.photosphere();textures.add(tile)
        val material=Material(TextureAttribute.createDiffuse(tile),ColorAttribute.createDiffuse(Color.WHITE))
        val model=ModelBuilder().createSphere(2f,2f,2f,144,96,material,attrs)
        models.add(model);photosphereModel=model;model
    }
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
        // The highest contrast coast/cloud texture benefits from more source
        // texels. Other materials retain their memory-conscious 2K tiles.
        val width=if(kind==1)3072 else 2048
        val p=Pixmap(width,width/2,Pixmap.Format.RGBA8888)
        p.setBlending(Pixmap.Blending.None)
        val impacts=if(kind==4||kind==0)PlanetCraters.height(p.width,p.height,12341+kind*711) else null
        fun blend(a:Float,b:Float,v:Float):Float{
            val t=((v-a)/(b-a)).coerceIn(0f,1f)
            return t*t*(3f-2f*t)
        }
        for(y in 0 until p.height){
            val b=(y+.5f)/p.height*PI.toFloat();val ny=cos(b);val sb=sin(b)
            for(x in 0 until p.width){
                val a=(x+.5f)/p.width*2f*PI.toFloat()
                val nx=cos(a)*sb;val nz=sin(a)*sb
                val n=fbm(nx*3.4f+12f,ny*3.4f,nz*3.4f)
                // Fine variation is pigment only. It must not displace every patch of the surface.
                val detail=terrain(nx*72f,ny*72f,nz*72f)
                val grain=terrain(nx*150f+7f,ny*150f,nz*150f)
                val ridge=abs(terrain(nx*17f+n*2f,ny*17f,nz*17f))
                val crater=impacts?.get(y*p.width+x)?:0f
                var elevation=.5f
                val c=when(kind){
                    0->{
                        val core=PlanetRelief.channelCore(ridge)
                        val channel=PlanetRelief.channelTrough(ridge)
                        val lava=core*(.5f+n).coerceIn(0f,1f)
                        val rock=.18f+n*.12f+detail*.025f+grain*.006f+crater*.18f-channel*.045f
                        elevation=PlanetRelief.volcanic(n,crater,channel,core)
                        Color(rock+lava*.78f,rock*.78f+lava*.25f,rock*.67f+lava*.025f,1f)
                    }
                    1->{
                        val coastalDetail=terrain(nx*28f+9f,ny*28f,nz*28f)
                        val coast=n+.035f+coastalDetail*.014f+detail*.004f
                        val ice=blend(.825f,.89f,abs(ny)-n*.15f+coastalDetail*.012f)
                        val cloudField=fbm(nx*8f+32f,ny*8f,nz*8f)+
                            terrain(nx*38f+32f,ny*38f,nz*38f)*.055f+detail*.016f
                        val cloud=blend(.075f,.34f,cloudField)*.92f
                        // Blend shelf, shore and biome over continuous fields.
                        // Do not quantize an entire coastline into 1-texel steps.
                        val ocean=Color(.018f,.075f,.19f,1f)
                        ocean.lerp(Color(.055f,.23f,.30f,1f),blend(-.18f,-.008f,coast))
                        val shore=Color(.43f,.40f,.25f,1f)
                        val inland=Color(.16f+abs(ny)*.21f+detail*.035f,.30f+coastalDetail*.06f+detail*.035f,.115f+grain*.008f,1f)
                        inland.lerp(Color(.46f+detail*.035f,.41f,.34f,1f),blend(.19f,.32f,coast)*.80f)
                        shore.lerp(inland,blend(.003f,.055f,coast))
                        val land=ocean.lerp(shore,blend(-.006f,.012f,coast))
                        // Relief still follows altitude; ocean and clouds are not bumps.
                        val mountain=PlanetRelief.mountain(coast.coerceAtLeast(0f),terrain(nx*15f,ny*15f,nz*15f))*blend(.0f,.05f,coast)
                        elevation=PlanetRelief.terrestrial(coast,mountain)
                        land.lerp(Color(.51f,.47f,.40f,1f),mountain*.55f)
                        land.lerp(Color(.82f,.87f,.9f,1f),ice)
                        land.lerp(Color(.91f,.93f,.95f,1f),cloud)
                    }
                    2->{
                        val warp=fbm(nx*7f,ny*16f,nz*7f)
                        val v=(.5f+.32f*sin(ny*42f+warp*5f)+.12f*sin(ny*110f+warp*9f)+detail*.04f).coerceIn(0f,1f)
                        elevation=PlanetRelief.GAS_HEIGHT
                        Color(.40f+v*.46f,.25f+v*.47f,.16f+v*.44f,1f)
                    }
                    3->{
                        val core=PlanetRelief.channelCore(ridge)
                        val trough=PlanetRelief.channelTrough(ridge)
                        // The broad shallow walls and dark narrow floor share the same
                        // continuous fault line. The ice plates themselves stay smooth.
                        elevation=PlanetRelief.ice(n,trough,core)
                        val frost=n*.11f+detail*.012f+grain*.003f
                        Color(.62f+frost-trough*.075f-core*.18f,
                            .73f+frost-trough*.052f-core*.14f,
                            .83f+frost-trough*.032f-core*.085f,1f)
                    }
                    else->{
                        val strata=terrain(nx*21f,ny*21f,nz*21f)
                        val v=.46f+n*.14f+strata*.025f+detail*.025f+grain*.007f+crater*.24f
                        elevation=PlanetRelief.airless(n,crater)
                        Color(v,v*.96f,v*.89f,1f)
                    }
                }
                c.a=elevation.coerceIn(.03f,.97f)
                p.drawPixel(x,y,Color.rgba8888(c.clamp()))
            }
        }
        val t=Texture(p,true);p.dispose();t.setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear)
        t.setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.ClampToEdge);textures.add(t);return t
    }
    private fun add(kind:Int,body:AltairSystem.Body,spin:Float){
        val mat=if(kind==5)Material(ColorAttribute.createDiffuse(1f,.77f,.38f,1f),ColorAttribute.createEmissive(1f,.65f,.22f,1f))
            else Material("PLANET_"+kind,TextureAttribute.createDiffuse(planetTextures.getOrPut(kind){texture(kind)}))
        val m=ModelBuilder().createSphere(2f,2f,2f,144,96,mat,attrs);models.add(m)
        bodies.add(Body(ModelInstance(m),body,skyRadius(body),spin,kind))
    }
    private fun ring(body:AltairSystem.Body,innerRatio:Float,outerRatio:Float,color:Color){
        val inner=skyRadius(body)*innerRatio;val outer=skyRadius(body)*outerRatio
        val builder=ModelBuilder();builder.begin()
        val mat=Material(ColorAttribute.createDiffuse(color),ColorAttribute.createEmissive(color.r*.35f,color.g*.35f,color.b*.35f,1f),IntAttribute.createCullFace(GL20.GL_NONE),BlendingAttribute(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA,color.a))
        val part=builder.part("ring",GL20.GL_TRIANGLES,(VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal).toLong(),mat)
        for(i in 0 until 128){
            val a=i*2f*PI.toFloat()/128f;val b=(i+1)*2f*PI.toFloat()/128f
            part.rect(Vector3(cos(a)*inner,0f,sin(a)*inner),Vector3(cos(b)*inner,0f,sin(b)*inner),Vector3(cos(b)*outer,0f,sin(b)*outer),Vector3(cos(a)*outer,0f,sin(a)*outer),Vector3.Y)
        }
        val model=builder.end();models.add(model);rings.add(Body(ModelInstance(model),body,1f,0f))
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
    private fun halo(body:AltairSystem.Body,radiusRatio:Float,color:Color,solar:Boolean=false,filaments:Boolean=false){
        val p=Pixmap(256,256,Pixmap.Format.RGBA8888)
        for(j in 0 until 256)for(i in 0 until 256){
            val dx=(i-127.5f)/127.5f;val dy=(j-127.5f)/127.5f;val d=sqrt(dx*dx+dy*dy)
            var a=if(solar) exp(-max(0f,d-.34f)*7f)*(1f-d).coerceIn(0f,1f)*.85f
                else exp(-abs(d-.79f)*24f)*(1f-d).coerceIn(0f,1f)*1.9f
            if(solar&&filaments){
                val angle=atan2(dy,dx)
                val rays=(.5f+.5f*sin(angle*13f+sin(angle*5f)*2f)).pow(3)
                val plume=exp(-max(0f,d-.34f)*(5f+5f*(1f-rays)))*rays*.37f
                val arcRadius=.365f+.055f*(.5f+.5f*sin(angle*5f+sin(angle*3f)))
                val arc=exp(-((d-arcRadius)/.016f).pow(2))*(.5f+.5f*sin(angle*9f)).pow(6)*.60f
                a=(a*.74f+plume+arc)*(1f-d).coerceIn(0f,1f)
            }
            p.drawPixel(i,j,Color.rgba8888(color.r,color.g,color.b,a.coerceIn(0f,1f)))
        }
        val t=Texture(p);p.dispose();t.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear);textures.add(t)
        val mat=Material(TextureAttribute.createDiffuse(t),ColorAttribute.createEmissive(color.r*.35f,color.g*.35f,color.b*.35f,1f),BlendingAttribute(GL20.GL_SRC_ALPHA,GL20.GL_ONE,1f),IntAttribute.createCullFace(GL20.GL_NONE),DepthTestAttribute(GL20.GL_LEQUAL,false))
        val m=ModelBuilder().createRect(-1f,-1f,0f,1f,-1f,0f,1f,1f,0f,-1f,1f,0f,0f,0f,1f,mat,attrs);models.add(m)
        halos.add(Body(ModelInstance(m),body,skyRadius(body)*radiusRatio,0f,if(solar)5 else -1))
    }
    private val stationInstances=mutableListOf<ModelInstance>()
    private val stationHolograms=mutableListOf<ModelInstance>()
    // Instantiate the Vektar models only on first entry; reuse across visits.
    private val vektarStationInstances by lazy{List(4){station(it,vektar=true)}}
    private val vektarStationHolograms by lazy{List(4){station(it,hologram=true,vektar=true)}}
    private val eliorStationInstances by lazy{List(4){station(it,elior=true)}}
    private val eliorStationHolograms by lazy{List(4){station(it,hologram=true,elior=true)}}
    private val siranStationInstances by lazy{List(4){station(it,siran=true)}}
    private val siranStationHolograms by lazy{List(4){station(it,hologram=true,siran=true)}}
    private val vektarLight=Environment().apply{
        set(ColorAttribute(ColorAttribute.AmbientLight,.26f,.28f,.32f,1f))
        add(sunLight)
        add(DirectionalLight().set(.32f,.38f,.48f,.8f,-.3f,.7f))
    }
    private fun station(kind:Int,hologram:Boolean=false,vektar:Boolean=false,siran:Boolean=false,elior:Boolean=false):ModelInstance{
        val builder=ModelBuilder();builder.begin()
        val attrs=(VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal).toLong()
        val ship=when{
            elior->if(hologram)EliorStations.holograms[kind] else EliorStations.ships[kind]
            siran->if(hologram)SiranStations.holograms[kind] else SiranStations.ships[kind]
            vektar->if(hologram)VektarStations.holograms[kind] else VektarStations.ships[kind]
            else->if(hologram)TargonStations.holograms[kind] else TargonStations.ships[kind]
        }
        for((key,faces) in ship.faces.groupBy{it.surface to it.stationGuide}){
            val (surface,guide)=key
            val materialId=guide?.materialId?:surface.name
            val c=Color(((surface.rgb shr 16) and 255)/255f,((surface.rgb shr 8) and 255)/255f,(surface.rgb and 255)/255f,1f)
            val mat=Material(materialId,ColorAttribute.createDiffuse(c))
            if(surface.emissive)mat.set(ColorAttribute.createEmissive(c))
            if(guide!=null||surface==VektarFleet.Surface.MARK)mat.set(ColorAttribute.createDiffuse(0f,0f,0f,1f))
            if(surface==VektarFleet.Surface.STATION_ENTRY){
                mat.set(ColorAttribute.createDiffuse(0f,0f,0f,1f))
                mat.set(ColorAttribute.createEmissive(.06f,.95f,.025f,1f))
            }
            if(surface==VektarFleet.Surface.TARGON_LIGHT){
                mat.set(ColorAttribute.createDiffuse(0f,0f,0f,1f))
                mat.set(ColorAttribute.createEmissive(1f,.40f,.045f,1f))
            }
            if(surface in listOf(VektarFleet.Surface.STATION_FIELD,VektarFleet.Surface.STATION_RIPPLE,VektarFleet.Surface.STATION_BEAM)){
                val alpha=when(surface){
                    VektarFleet.Surface.STATION_BEAM->.065f
                    VektarFleet.Surface.STATION_RIPPLE->.64f
                    else->.46f
                }
                mat.set(BlendingAttribute(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA,alpha))
                mat.set(DepthTestAttribute(GL20.GL_LEQUAL, false))
                mat.set(IntAttribute.createCullFace(GL20.GL_NONE))
            }else if((vektar||siran||elior)&&hologram){
                mat.set(BlendingAttribute(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA,.94f))
                mat.set(DepthTestAttribute(GL20.GL_LEQUAL,false))
                mat.set(IntAttribute.createCullFace(GL20.GL_NONE))
            }else{
                mat.set(DepthTestAttribute(GL20.GL_LEQUAL,true))
                if(vektar||siran||elior)mat.set(IntAttribute.createCullFace(GL20.GL_NONE))
            }
            // LibGDX mesh indices are 16-bit. Start a new builder before
            // accumulated vertices can exceed the supported index range.
            for((index,chunk) in faces.chunked(3000).withIndex()){
                val meshBuilder=com.badlogic.gdx.graphics.g3d.utils.MeshBuilder()
                val isBeam=surface==VektarFleet.Surface.STATION_BEAM
                meshBuilder.begin(if(isBeam) attrs or VertexAttributes.Usage.ColorUnpacked.toLong() else attrs,GL20.GL_TRIANGLES)
                val part=meshBuilder.part(materialId+"-"+index,GL20.GL_TRIANGLES)
                for(f in chunk){
                    val n=f.normal()
                    fun vertex(p:Vector3):com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder.VertexInfo{
                        val v=com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder.VertexInfo().setPos(p).setNor(n)
                        if(isBeam){
                            val layout=when{ elior->EliorStations.projectorLayout(kind);siran->SiranStations.projectorLayout(kind);vektar->VektarStations.projectorLayout(kind);else->TargonStations.projectorLayout(kind) }
                            val fade=((layout.beamEnd-p.y)/(layout.beamEnd-layout.base)).coerceIn(0f,1f)
                            v.setCol(1f,1f,1f,fade)
                        }
                        return v
                    }
                    meshBuilder.triangle(vertex(f.a),vertex(f.b),vertex(f.c))
                }
                meshBuilder.end()
                builder.part(part,mat)
            }
        }
        val m=builder.end();models.add(m);return ModelInstance(m)
    }
    private val originalBodies=mutableListOf<Body>()
    private val originalRings=mutableListOf<Body>()
    private val originalHalos=mutableListOf<Body>()
    private val starHalos=mutableMapOf<CelestialKind,Body>()
    private var system:GalaxySystem=GalaxyCatalog.get("Альтаир-7")
    private var profile:SkyProfile=GalaxyEnvironment.profile(system)
    init {
        repeat(4){stationInstances.add(station(it));stationHolograms.add(station(it,true))}
        originalNebulaTexture=cloudTexture()
        val skyMat=Material(TextureAttribute.createDiffuse(originalNebulaTexture),IntAttribute.createCullFace(GL20.GL_NONE))
        val sky=ModelBuilder().createSphere(2f,2f,2f,48,32,skyMat,attrs);models.add(sky);nebula=ModelInstance(sky)
        val p=AltairSystem.planets
        halo(p[0],3f,Color(1f,.53f,.13f,1f),true,true)
        halo(p[2],1.28f,Color(.22f,.62f,1f,1f))
        halo(p[4],1.28f,Color(.92f,.68f,.39f,1f))
        halo(p[5],1.28f,Color(.38f,.68f,1f,1f))
        add(5,p[0],0f)
        add(0,p[1],.6f)
        add(1,p[2],.5f)
        add(4,p[3],.2f)
        add(2,p[4],.8f)
        ring(p[4],19f/15f,23f/15f,Color(.65f,.53f,.37f,.68f))
        ring(p[4],24f/15f,29f/15f,Color(.78f,.65f,.48f,.48f))
        ring(p[4],30f/15f,34f/15f,Color(.46f,.39f,.31f,.32f))
        add(3,p[5],.4f)
        add(4,p[6],.2f)
        originalBodies.addAll(bodies);originalRings.addAll(rings);originalHalos.addAll(halos)
        for((kind,colour) in listOf(CelestialKind.STAR to Color(1f,.58f,.16f,1f),CelestialKind.BLUE_STAR to Color(.44f,.72f,1f,1f),
            CelestialKind.RED_STAR to Color(1f,.23f,.12f,1f),CelestialKind.WHITE_STAR to Color(.82f,.89f,1f,1f))){
            halo(p[0],3f,colour,true,true);starHalos[kind]=halos.removeAt(halos.lastIndex)
        }
    }
    /** Only the active system is instantiated. Planet textures, meshes and ring
     * geometry are shared across all 100 systems, rather than loading a galaxy into GL. */
    fun selectSector(name:String){
        val next=GalaxyCatalog.get(name)
        if(next.id==system.id)return
        system=next;profile=GalaxyEnvironment.profile(next);bodies.clear();rings.clear();halos.clear();time=0f
        val previous=activeNebulaTexture
        activeNebulaTexture=if(next.id==0)null else SectorBackdrop.create(profile)
        val panorama=activeNebulaTexture?:originalNebulaTexture
        nebula.materials[0].set(TextureAttribute.createDiffuse(panorama))
        previous?.dispose()
        if(next.id==0){bodies.addAll(originalBodies);rings.addAll(originalRings);halos.addAll(originalHalos);return}
        for(obj in next.objects){
            val kind=obj.kind;val body=obj.body;val template=originalBodies.first{it.kind==kind.texture}
            val instance=ModelInstance(if(kind.stellar)stellarModel() else template.instance.model)
            if(kind.stellar){
                val c=kind.colour
                val r=((c ushr 16) and 255)/255f;val g=((c ushr 8) and 255)/255f;val b=(c and 255)/255f
                for(mat in instance.materials){
                    (mat.get(ColorAttribute.Diffuse) as? ColorAttribute)?.color?.set(r,g,b,1f)
                    (mat.get(ColorAttribute.Emissive) as? ColorAttribute)?.color?.set(r,g,b,1f)
                }
            }
            bodies.add(Body(instance,body,skyRadius(body),if(kind.stellar).16f else template.spin,kind.texture,obj.phase))
            if(kind.stellar){
                val h=starHalos.getValue(kind)
                halos.add(Body(ModelInstance(h.instance.model),body,skyRadius(body)*3f,0f,5,obj.phase))
            }else{
                val h=when(kind){CelestialKind.TERRESTRIAL->originalHalos[1];CelestialKind.GAS->originalHalos[2];CelestialKind.ICE->originalHalos[3];else->null}
                if(h!=null)halos.add(Body(ModelInstance(h.instance.model),body,skyRadius(body)*1.28f,0f))
            }
            if(obj.rings)for(ring in originalRings){
                rings.add(Body(ModelInstance(ring.instance.model),body,skyRadius(body)/skyRadius(ring.celestial),0f))
            }
        }
    }
    private var time=0f
    fun drawNebula(source:PerspectiveCamera,inverse:Quaternion?){
        camera.fieldOfView=source.fieldOfView;camera.viewportWidth=source.viewportWidth;camera.viewportHeight=source.viewportHeight
        camera.near=1f;camera.far=500f;camera.position.setZero();camera.direction.set(source.direction);camera.up.set(source.up);camera.update()
        nebula.transform.idt();if(inverse!=null)nebula.transform.rotate(inverse)
        nebula.transform.rotate(Vector3.Y,profile.yaw).rotate(Vector3.X,profile.pitch).rotate(Vector3.Z,profile.roll).scale(350f,350f,350f)
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthMask(true);batch.begin(camera);batch.render(nebula);batch.end();Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT)
    }
    fun draw(source:PerspectiveCamera,inverse:Quaternion?,pose:FlightMotion.Pose,relicState:com.astraquor.game.model.RelicDecoder.Visual?=null){
        time=(time+Gdx.graphics.deltaTime.coerceIn(0f,.05f))%7200f
        camera.fieldOfView=source.fieldOfView;camera.viewportWidth=source.viewportWidth;camera.viewportHeight=source.viewportHeight
        // Include the scaled rings and stellar corona, even at the remote edge of the sector.
        camera.near=1f;camera.far=max(500f,(system.celestialBodies.maxOf{it.distance(pose)+it.radius*3.0}/AltairSystem.METRES_PER_SKY_UNIT).toFloat()+20f);camera.position.setZero()
        camera.direction.set(source.direction);camera.up.set(source.up);camera.update()
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthMask(true)
        fun relative(b:Body):Vector3 {
            val unit=AltairSystem.METRES_PER_SKY_UNIT
            return Vector3(((b.celestial.x-pose.x)/unit).toFloat(),((b.celestial.y-pose.y)/unit).toFloat(),((b.celestial.z-pose.z)/unit).toFloat())
        }
        val luminous=system.objects.filter{it.kind.stellar}
        for(b in bodies){
            val pos=relative(b);inverse?.transform(pos)
            b.instance.transform.idt().translate(pos)
            if(inverse!=null)b.instance.transform.rotate(inverse)
            b.instance.transform.rotate(Vector3.Y,time*b.spin+(if(system.id==0){if(b.celestial==AltairSystem.planets.last())137f else 0f}else b.phase)).scale(b.radius,b.radius,b.radius)
            val star=luminous.minByOrNull{obj->(obj.body.x-b.celestial.x).pow(2)+(obj.body.y-b.celestial.y).pow(2)+(obj.body.z-b.celestial.z).pow(2)}!!
            val sun=star.body
            val ray=Vector3((b.celestial.x-sun.x).toFloat(),(b.celestial.y-sun.y).toFloat(),(b.celestial.z-sun.z).toFloat()).nor()
            inverse?.transform(ray);sunLight.direction.set(ray)
            val tint=GalaxyEnvironment.colour(star.kind)
            if(system.id==0)sunLight.color.set(1f,.91f,.79f,1f) else sunLight.color.set(tint.r,tint.g,tint.b,1f)
            if(b.kind!=5&&reliefBatch!=null&&reliefShader!=null){
                reliefShader.sun.set(ray).scl(-1f)
                if(system.id==0)reliefShader.sunTint.set(.91f,.90f,.86f)
                else reliefShader.sunTint.set(.32f+.59f*tint.r,.32f+.59f*tint.g,.32f+.59f*tint.b)
                reliefBatch.begin(camera);reliefBatch.render(b.instance);reliefBatch.end()
            }else{
                batch.begin(camera)
                if(b.kind==5&&system.id!=0)batch.render(b.instance) else batch.render(b.instance,light)
                batch.end()
            }
        }
        batch.begin(camera)
        for(b in rings){
            val pos=relative(b);inverse?.transform(pos)
            b.instance.transform.idt().translate(pos)
            if(inverse!=null)b.instance.transform.rotate(inverse)
            b.instance.transform.rotate(Vector3.Z,22f).rotate(Vector3.X,18f).scale(b.radius,b.radius,b.radius)
            batch.render(b.instance,light)
        }
        for(b in halos){
            val pos=relative(b);inverse?.transform(pos)
            val normal=pos.cpy().nor().scl(-1f)
            // A close sphere's apparent limb expands faster than a flat disk.
            // Match the tangent silhouette so atmosphere stays at its rim.
            val distance=pos.len();val r=skyRadius(b.celestial)
            val correction=if(distance>r)distance/sqrt((distance*distance-r*r).coerceAtLeast(1f)) else 1f
            val size=b.radius*correction
            b.instance.transform.idt().translate(pos).rotate(Vector3.Z,normal)
            if(b.kind==5&&coronaBatch==null){
                // Older GPUs still get a smooth, visible pulse without a custom shader.
                val motion=SolarCoronaMotion.sample(time,b.phase)
                b.instance.transform.rotate(Vector3.Z,motion.rotationDegrees)
                b.instance.transform.scale(size*motion.scale,size*motion.scale,size*motion.scale)
                for(mat in b.instance.materials)(mat.get(BlendingAttribute.Type) as? BlendingAttribute)?.opacity=motion.opacity
            }else b.instance.transform.scale(size,size,size)
            if(b.kind!=5||coronaBatch==null)batch.render(b.instance)
        }
        batch.end()
        // The animated solar coronas share one shader, with an independent phase
        // per star. Planetary atmospheres keep their existing appearance.
        if(coronaBatch!=null&&coronaShader!=null){
            for(b in halos)if(b.kind==5){
                val motion=SolarCoronaMotion.sample(time,b.phase)
                coronaShader.cycle=motion.cycle;coronaShader.seed=motion.seed
                coronaBatch.begin(camera);coronaBatch.render(b.instance);coronaBatch.end()
            }
        }
        researchVisuals.draw(batch,camera,system.researchSites,pose,inverse,time,relicState)
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT)
    }
    /** Hit regions use the very same cameras and scales as the rendered
     * objects. Sky objects use the origin-centred sky camera; stations the
     * flight camera, including the external orbit and cockpit look. */
    fun navigationMarks(source:PerspectiveCamera,pose:FlightMotion.Pose,local:Boolean,w:Float,h:Float):List<com.astraquor.game.model.TargetMark>{
        if(w<=5f||h<=5f)return emptyList()
        val inverse=if(local)pose.rotation().conjugate() else null
        return system.bodies.mapIndexed{id,body->
            val sky=id<system.planets.size||body in system.researchBodies
            val cam=if(sky)camera else source
            val unit=if(sky)AltairSystem.METRES_PER_SKY_UNIT else ShipScale.sceneMetresPerUnit.toDouble()
            val pos=Vector3(((body.x-pose.x)/unit).toFloat(),((body.y-pose.y)/unit).toFloat(),((body.z-pose.z)/unit).toFloat())
            inverse?.transform(pos)
            val delta=pos.cpy().sub(cam.position)
            val right=cam.direction.cpy().crs(cam.up).nor()
            val up=right.cpy().crs(cam.direction).nor()
            val forward=delta.dot(cam.direction)
            val bearing=com.astraquor.game.model.TargetNavigation.bearing(delta.dot(right),delta.dot(up),forward)
            val radius=(body.radius/unit).toFloat()
            var visible=forward>cam.near&&forward<cam.far+radius
            if(local&&visible){
                if(delta.z<=.0001f)visible=false else{
                    val hit=source.position.cpy().mulAdd(delta,(ArkonBridge.WINDOW_Z-source.position.z)/delta.z)
                    visible=hit.y in 2f..4.12f&&abs(hit.x)<=7.55f
                }
            }
            val screen=if(visible)cam.project(pos.cpy(),0f,0f,w,h) else Vector3(-1f,-1f,-1f)
            val onScreen=visible&&screen.x in 0f..w&&screen.y in 0f..h&&screen.z in 0f..1f
            // A perspective sphere's tangent outline is larger than the
            // diameter at its centre when close. Keep small targets tappable.
            val tangent=if(forward>radius&&radius>0f)radius*forward/sqrt((forward*forward-radius*radius).coerceAtLeast(.0001f)) else radius
            val rx=if(onScreen)abs(cam.project(pos.cpy().mulAdd(right,tangent),0f,0f,w,h).x-screen.x).coerceIn(5f,w) else 5f
            val ry=if(onScreen)abs(cam.project(pos.cpy().mulAdd(up,tangent),0f,0f,w,h).y-screen.y).coerceIn(5f,h) else 5f
            val metres=AltairSystem.navigationDistance(body,pose).coerceAtMost(Int.MAX_VALUE.toDouble()).toInt()
            com.astraquor.game.model.TargetMark(id,if(onScreen)screen.x/w else .5f,if(onScreen)1f-screen.y/h else .5f,
                rx/w,ry/h,metres.toFloat(),edge=!onScreen,dx=bearing.x,dy=bearing.y,rear=bearing.rear,name=body.name,metres=metres)
        }
    }
    // Stations share the flight camera and depth buffer, not the sky camera.
    fun drawStations(source:PerspectiveCamera,inverse:Quaternion?,pose:FlightMotion.Pose,metresPerUnit:Float,signals:Map<Triple<Int,Boolean,Int>,PortSignal> = emptyMap()){
        if(system.stations.isEmpty())return
        val vektar=system.stationFaction==0
        val siran=system.stationFaction==1
        val elior=system.stationFaction==3
        val stations=when{ elior->eliorStationInstances;siran->siranStationInstances;vektar->vektarStationInstances;else->stationInstances }
        val signs=when{ elior->eliorStationHolograms;siran->siranStationHolograms;vektar->vektarStationHolograms;else->stationHolograms }
        val hulls=when{ elior->EliorStations.ships;siran->SiranStations.ships;vektar->VektarStations.ships;else->TargonStations.ships }
        val stationLight=if(vektar||siran||elior)vektarLight else light
        batch.begin(source)
        system.stations.forEachIndexed{i,b->
            val kind=system.stationKind(i).ordinal
            val unit=metresPerUnit
            val pos=Vector3(((b.x-pose.x)/unit).toFloat(),((b.y-pose.y)/unit).toFloat(),((b.z-pose.z)/unit).toFloat())
            inverse?.transform(pos)
            val instance=stations[kind]
            instance.transform.idt().translate(pos)
            if(inverse!=null)instance.transform.rotate(inverse)
            val size=(b.radius/unit).toFloat()/hulls[kind].radius
            instance.transform.rotate(Vector3.Y,kind*37f).scale(size,size,size)
            for(mat in instance.materials){
                val guide=StationGuide.fromMaterialId(mat.id)
                if(guide!=null){
                    val signal=signals[guide.key(i)]?:PortSignal.IDLE
                    val rgb=signal.colour(guide).rgb
                    (mat.get(ColorAttribute.Emissive) as? ColorAttribute)?.color?.set(
                        ((rgb shr 16) and 255)/255f,((rgb shr 8) and 255)/255f,(rgb and 255)/255f,1f)
                }
                if(mat.id==VektarFleet.Surface.STATION_FIELD.name||mat.id==VektarFleet.Surface.STATION_RIPPLE.name){
                    val ripple=mat.id==VektarFleet.Surface.STATION_RIPPLE.name
                    val wave=sin(time*1.8f+i*.7f)
                    val blend=mat.get(BlendingAttribute.Type) as? BlendingAttribute
                    blend?.opacity=if(ripple).60f+.09f*wave else .46f+.035f*wave
                    val emissive=mat.get(ColorAttribute.Emissive) as? ColorAttribute
                    emissive?.color?.set(.22f+.04f*wave,.65f+.08f*wave,1f,1f)
                }
            }
            batch.render(instance,stationLight)
            val holo=signs[kind]
            val layout=when{ elior->EliorStations.projectorLayout(kind);siran->SiranStations.projectorLayout(kind);vektar->VektarStations.projectorLayout(kind);else->TargonStations.projectorLayout(kind) }
            holo.transform.set(instance.transform).translate(layout.x,layout.signY,layout.z)
            // Face the viewer; gently oscillate rather than expose mirrored text.
            val hp=Vector3();holo.transform.getTranslation(hp)
            val signScale=size*(if(vektar||siran||elior)1.30f else 1f)
            holo.transform.idt().translate(hp).rotate(Vector3.Y,atan2(source.position.x-hp.x,source.position.z-hp.z)*180f/PI.toFloat()+sin(time*.7f)*18f).scale(signScale,signScale,signScale)
            if(vektar||siran||elior)for(mat in holo.materials){
                (mat.get(BlendingAttribute.Type) as? BlendingAttribute)?.opacity=.91f+.07f*sin(time*1.4f+i*.6f)
            }
            batch.render(holo,stationLight)
        }
        batch.end()
    }
    fun dispose(){batch.dispose();reliefBatch?.dispose();coronaBatch?.dispose();researchVisuals.dispose();models.forEach{it.dispose()};activeNebulaTexture?.dispose();activeNebulaTexture=null;textures.forEach{it.dispose()}}
}
