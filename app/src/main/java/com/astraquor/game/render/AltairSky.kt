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
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.ArrayDeque
import com.astraquor.game.model.SolarStorms
import com.astraquor.game.model.BinaryOrbit
import com.astraquor.game.model.TrafficPoint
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
import com.astraquor.game.model.PlanetRingField

/** Distant celestial layer. Independent of local combat coordinates. */
internal class AltairSky {
    private val batch=ModelBatch()
    private val ringBandShader=PlanetRingBandShader.create()
    private val ringBandBatch=ringBandShader?.let{ModelBatch(PlanetRingBandShader.Provider(it))}
    private val researchVisuals=ResearchVisuals()
    private val celestialEvents=CelestialEventVisual()
    private val solarStorms=SolarStormVisual()
    private val planetWeather=PlanetWeatherVisual()
    private val weatherProfiles=mutableMapOf<Pair<Int,Int>,com.astraquor.game.model.PlanetWeather.Profile>()
    private val blackHoleLens=BlackHoleLens()
    private val localNebula=NebulaVolume()
    private val quasarVisual=QuasarVisual()
    private val pulsarVisual=PulsarVisual()
    private val reliefShader=PlanetSurfaceShader.create()
    private val reliefBatch=reliefShader?.let{ModelBatch(PlanetSurfaceShader.Provider(it))}
    private val coronaShader=SolarCoronaShader.create()
    private val coronaBatch=coronaShader?.let{ModelBatch(SolarCoronaShader.Provider(it))}
    private val atmosphereShader=PlanetAtmosphereShader.create()
    private val atmosphereBatch=atmosphereShader?.let{ModelBatch(PlanetAtmosphereShader.Provider(it))}
    // Small permanent placeholder maps; one detailed generation job at a time.
    // All Pixmap/GL creation and disposal stays on the render thread.
    private val planetTextures=mutableMapOf<Int,Texture>()
    private val sectorTextures=mutableListOf<Texture>()
    private data class TileRequest(val body:Body,val detail:Boolean,val near:Boolean=false)
    private val pendingPlanets=ArrayDeque<TileRequest>()
    private val warmCache=PlanetWarmCache()
    private data class WarmRequest(val system:Int,val profile:PlanetAppearance.Profile,val detail:Boolean=false)
    private val warmQueue=ArrayDeque<WarmRequest>()
    private var warming:Future<*>?=null
    private fun prepareWarmQueue(){
        warming?.cancel(true);warming=null;warmQueue.clear()
        warmCache.retain(system.name)
        val neighbours=GalaxyCatalog.neighbours(system.name)
        // Round robin: every neighbour receives its first planet before the next round.
        val requests=neighbours.map{s->s.objects.mapIndexedNotNull{i,b->
            if(b.kind.stellar)null else WarmRequest(s.id,PlanetAppearance.profile(s.id,i,b.kind))
        }}
        for(i in 0 until (requests.maxOfOrNull{it.size}?:0))
            for(list in requests)list.getOrNull(i)?.let{warmQueue.add(it)}
        for(i in 0 until (requests.maxOfOrNull{it.size}?:0))
            for(list in requests)list.getOrNull(i)?.let{warmQueue.add(it.copy(detail=true))}
    }
    private var jumpLoading=false
    val jumpBaseReady get()=generation?.first?.detail!=false&&pendingPlanets.none{!it.detail}
    fun advanceJumpLoading(){
        jumpLoading=true;pumpPlanets();pumpWarm();reportMemory()
    }
    private fun pumpWarm(){
        if(generation!=null||(if(jumpLoading)pendingPlanets.any{!it.detail} else pendingPlanets.isNotEmpty()))return
        if(warming?.isDone==false)return
        warming=null
        val request=warmQueue.pollFirst()?:return
        warming=planetWorker.submit {
            val p=request.profile
            val width=if(request.detail)1024 else 256
            val cloud=0 // live shader: no per-world baked cloud map
            if(!warmCache.contains(p,width,cloud)&&warmCache.canFit(width,cloud)){
                val maps=PlanetMaps.generate(p,width,cloud)
                if(!Thread.currentThread().isInterrupted)warmCache.offer(request.system,p,width,cloud,maps)
            }
        }
    }
    private val planetWorker=Executors.newSingleThreadExecutor{task->
        Thread(task,"Planet texture generator").apply{isDaemon=true;priority=Thread.MIN_PRIORITY}
    }
    private var generation:Pair<TileRequest,Future<PlanetMaps.Maps>>?=null
    private var nearAttempt:Body?=null
    private var nearBody:Body?=null
    private var nearTile:Texture?=null
    private fun clearNear(){
        nearBody?.let{b->b.surfaceTile?.let{b.instance.materials[0].set(TextureAttribute.createDiffuse(it))}}
        nearTile?.let{sectorTextures.remove(it);it.dispose()}
        nearBody=null;nearTile=null;nearAttempt=null
    }
    private fun pumpNearPlanet(pose:FlightMotion.Pose){
        if(generation!=null||pendingPlanets.isNotEmpty())return
        val candidate=bodies.filter{it.appearance!=null&&it.surfaceTile!=null&&
            it.celestial.surfaceDistance(pose)<it.celestial.radius*2.0+35_000.0}
            .minByOrNull{it.celestial.surfaceDistance(pose)}
        if(candidate===nearAttempt)return
        clearNear()
        if(candidate==null)return
        val runtime=Runtime.getRuntime()
        val headroom=runtime.maxMemory()-(runtime.totalMemory()-runtime.freeMemory())
        val width=PlanetAppearance.nearWidth(headroom)
        if(width<=1024)return
        nearAttempt=candidate
        warming?.cancel(true);warming=null
        val p=requireNotNull(candidate.appearance)
        generation=TileRequest(candidate,true,true) to planetWorker.submit<PlanetMaps.Maps>{
            PlanetMaps.generate(p,width,0)
        }
    }
    private var cloudShell:Model?=null
    private val models=mutableListOf<Model>()
    private val textures=mutableListOf<Texture>()
    private val camera=PerspectiveCamera()
    private val sunLight=DirectionalLight().set(1f,.91f,.79f,-.4f,-.2f,-1f)
    private val light=Environment().apply {
        set(ColorAttribute(ColorAttribute.AmbientLight,.12f,.13f,.17f,1f))
        add(sunLight)
    }
    private data class Body(val instance:ModelInstance,val celestial:AltairSystem.Body,val radius:Float,val spin:Float,val kind:Int=-1,val phase:Float=0f,
        var appearance:PlanetAppearance.Profile?=null,var weather:ModelInstance?=null,
        var surfaceTile:Texture?=null)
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
    private fun upload(tile:PlanetMaps.Tile):Texture{
        val p=Pixmap(tile.width,tile.height,Pixmap.Format.RGBA8888)
        try{
            val buffer=p.pixels
            buffer.put(tile.rgba)
            buffer.position(0)
            val t=Texture(p,true)
            t.setFilter(Texture.TextureFilter.MipMapLinearLinear,Texture.TextureFilter.Linear)
            t.setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.ClampToEdge)
            return t
        }finally{p.dispose()}
    }
    private fun fallback(kind:Int):Texture=planetTextures.getOrPut(kind){
        val type=CelestialKind.values().first{it.texture==kind}
        upload(PlanetMaps.generate(PlanetAppearance.profile(0,kind,type),256,0).surface).also{textures.add(it)}
    }
    private fun shell():Model=cloudShell?:run{
        // A tiny shared random lattice, not an image of clouds. Both
        // weather fields are synthesized and advected entirely in the shader.
        val lattice=Pixmap(128,128,Pixmap.Format.RGBA8888)
        lattice.setBlending(Pixmap.Blending.None)
        for(y in 0 until 128)for(x in 0 until 128){
            var h=x*374761393+y*668265263
            h=(h xor (h ushr 13))*1274126177
            val n=(h xor (h ushr 16)) and 255
            lattice.drawPixel(x,y,(n shl 24) or (n shl 16) or (n shl 8) or 255)
        }
        val t=try{Texture(lattice,false)}finally{lattice.dispose()}
        t.setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear)
        t.setWrap(Texture.TextureWrap.Repeat,Texture.TextureWrap.Repeat)
        textures.add(t)
        val mat=Material("PLANET_WEATHER",TextureAttribute.createDiffuse(t),ColorAttribute.createDiffuse(Color.WHITE),
            BlendingAttribute(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA,1f),
            DepthTestAttribute(GL20.GL_LEQUAL,false),IntAttribute.createCullFace(GL20.GL_BACK))
        ModelBuilder().createSphere(2f,2f,2f,96,64,mat,attrs).also{models.add(it);cloudShell=it}
    }
    private fun preparePlanets(){
        generation?.second?.cancel(true);generation=null
        clearNear()
        prepareWarmQueue()
        pendingPlanets.clear()
        sectorTextures.forEach{it.dispose()};sectorTextures.clear()
        // Preserve the original catalog objects and their navigation IDs.
        val planets=mutableListOf<Body>()
        system.objects.forEachIndexed{i,obj->
            if(obj.kind.stellar)return@forEachIndexed
            val b=bodies[i]
            val p=PlanetAppearance.profile(system.id,i,obj.kind)
            b.appearance=p
            b.surfaceTile=null
            b.instance.materials[0].set(TextureAttribute.createDiffuse(fallback(b.kind)))
            b.weather=if(p.cloudy&&atmosphereShader!=null)ModelInstance(shell()) else null
            planets.add(b)
        }
        // Give every body its individual map quickly, then refine to full 2K.
        val ordered=planets.sortedByDescending{it.appearance?.cloudy==true}
        ordered.forEach{pendingPlanets.add(TileRequest(it,false))}
        ordered.forEach{pendingPlanets.add(TileRequest(it,true))}
        startPlanet()
    }
    private fun startPlanet(){
        val request=pendingPlanets.pollFirst()?:return
        val p=requireNotNull(request.body.appearance)
        generation=request to planetWorker.submit<PlanetMaps.Maps>{
            val width=if(request.detail)1024 else 256
            val cloud=0 // live shader: no per-world baked cloud map
            warmCache.take(p,width,cloud)?:PlanetMaps.generate(p,width,cloud)
        }
    }
    private var lastMemoryReport=0L
    private fun reportMemory(){
        if(!com.astraquor.game.MemoryDiagnostics.active)return
        val now=android.os.SystemClock.elapsedRealtime()
        if(now-lastMemoryReport<2000L)return
        lastMemoryReport=now
        var bytes=0L
        for(t in sectorTextures)bytes+=t.width.toLong()*t.height*4*4/3
        val cache=warmCache.stats()
        com.astraquor.game.MemoryDiagnostics.warmSnapshot =
            com.astraquor.game.MemoryDiagnostics.WarmSnapshot(cache.entries,cache.bytes,cache.budget,cache.systems,
                warmQueue.size,warming?.isDone==false)
        com.astraquor.game.MemoryDiagnostics.skySnapshot =
            com.astraquor.game.MemoryDiagnostics.SkySnapshot(
                sectorTextures.size,textures.size,models.size,pendingPlanets.size,
                generation!=null,bytes)
    }
    private fun pumpPlanets(){
        val job=generation?:run{if(!jumpLoading||pendingPlanets.firstOrNull()?.detail==false)startPlanet();return}
        if(!job.second.isDone)return
        generation=null
        try{
            val maps=job.second.get()
            val body=job.first.body
            val surface=upload(maps.surface)
            sectorTextures.add(surface)
            body.instance.materials[0].set(TextureAttribute.createDiffuse(surface))
            if(job.first.near){
                nearBody=body;nearTile=surface
            }else{
                body.surfaceTile?.let{sectorTextures.remove(it);it.dispose()}
                body.surfaceTile=surface
            }
        }catch(e:Exception){
            Gdx.app.error("Altair","Planet detail generation failed; using small fallback",e)
        }
        if(!jumpLoading||pendingPlanets.firstOrNull()?.detail==false)startPlanet()
    }
    private fun add(kind:Int,body:AltairSystem.Body,spin:Float){
        val mat=if(kind==5)Material(ColorAttribute.createDiffuse(1f,.77f,.38f,1f),ColorAttribute.createEmissive(1f,.65f,.22f,1f))
            else Material("PLANET_"+kind,TextureAttribute.createDiffuse(fallback(kind)))
        val m=ModelBuilder().createSphere(2f,2f,2f,144,96,mat,attrs);models.add(m)
        bodies.add(Body(ModelInstance(m),body,skyRadius(body),spin,kind))
    }
    private fun ring(body:AltairSystem.Body,color:Color){
        val builder=ModelBuilder();builder.begin()
        val mat=Material(ColorAttribute.createDiffuse(color),IntAttribute.createCullFace(GL20.GL_NONE),
            BlendingAttribute(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA,color.a),DepthTestAttribute(GL20.GL_LEQUAL,false))
        val part=builder.part("ring",GL20.GL_TRIANGLES,(VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal or VertexAttributes.Usage.ColorUnpacked).toLong(),mat)
        val rows=64;val sides=120
        val vertices=Array(rows+1){k->
            val ratio=PlanetRingField.DUST_INNER+(PlanetRingField.DUST_OUTER-PlanetRingField.DUST_INNER)*k/rows
            val r=skyRadius(body)*ratio.toFloat()
            Array(sides+1){i->
                val angle=i*2f*PI.toFloat()/sides
                val tint=(.91f+.06f*sin(ratio.toFloat()*27f)+.03f*sin(angle*7f+ratio.toFloat()*17f)).coerceIn(.75f,1f)
                val alpha=(PlanetRingField.dustDensity(ratio)*(.95+.05*sin(angle*9.0+ratio*27))).toFloat()
                com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder.VertexInfo().setPos(cos(angle)*r,0f,sin(angle)*r)
                    .setNor(0f,1f,0f).setCol(tint,tint,tint,alpha)
            }
        }
        for(k in 0 until rows)for(i in 0 until sides)
            part.rect(vertices[k][i],vertices[k][i+1],vertices[k+1][i+1],vertices[k+1][i])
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
    private data class StationAsset(val faction:Int,val kind:Int,val hologram:Boolean)
    private val stationAssets=mutableMapOf<StationAsset,ModelInstance>()
    private fun stationAsset(faction:Int,kind:Int,hologram:Boolean):ModelInstance{
        val key=StationAsset(faction.coerceIn(0,3),kind,hologram)
        return stationAssets.getOrPut(key){
            station(kind,hologram,vektar=key.faction==0,siran=key.faction==1,elior=key.faction==3)
        }
    }
    private var lastStationWarm=0L
    fun warmNeighbourStation():Boolean{
        val now=android.os.SystemClock.elapsedRealtime()
        if(now-lastStationWarm<1000L)return false
        val r=Runtime.getRuntime()
        if(r.maxMemory()-(r.totalMemory()-r.freeMemory())<maxOf(64L*1024*1024,r.maxMemory()/5))return false
        for(s in listOf(system)+GalaxyCatalog.neighbours(system.name)){
            for(i in s.stations.indices){
                val kind=s.stationKind(i).ordinal
                for(holo in listOf(false,true)){
                    val key=StationAsset((s.stationFaction?:2).coerceIn(0,3),kind,holo)
                    if(key !in stationAssets){
                        lastStationWarm=now
                        stationAsset(key.faction,kind,holo)
                        return true
                    }
                }
            }
        }
        return false
    }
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
            if(guide!=null){
                mat.set(BlendingAttribute(GL20.GL_SRC_ALPHA,GL20.GL_ONE,0f))
                mat.set(DepthTestAttribute(GL20.GL_LEQUAL,false))
                mat.set(IntAttribute.createCullFace(GL20.GL_NONE))
            }else if(surface in listOf(VektarFleet.Surface.STATION_FIELD,VektarFleet.Surface.STATION_RIPPLE,VektarFleet.Surface.STATION_BEAM)){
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
                meshBuilder.begin(if(isBeam||guide!=null) attrs or VertexAttributes.Usage.ColorUnpacked.toLong() else attrs,GL20.GL_TRIANGLES)
                val part=meshBuilder.part(materialId+"-"+index,GL20.GL_TRIANGLES)
                for(f in chunk){
                    val n=f.normal()
                    fun vertex(p:Vector3,alpha:Float=1f):com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder.VertexInfo{
                        val v=com.badlogic.gdx.graphics.g3d.utils.MeshPartBuilder.VertexInfo().setPos(p).setNor(n)
                        if(guide!=null)v.setCol(1f,1f,1f,alpha)
                        if(isBeam){
                            val layout=when{ elior->EliorStations.projectorLayout(kind);siran->SiranStations.projectorLayout(kind);vektar->VektarStations.projectorLayout(kind);else->TargonStations.projectorLayout(kind) }
                            val fade=((layout.beamEnd-p.y)/(layout.beamEnd-layout.base)).coerceIn(0f,1f)
                            v.setCol(1f,1f,1f,fade)
                        }
                        return v
                    }
                    meshBuilder.triangle(vertex(f.a,f.guideAlpha?.get(0)?:1f),vertex(f.b,f.guideAlpha?.get(1)?:1f),vertex(f.c,f.guideAlpha?.get(2)?:1f))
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
    private var renderedSystem=system
    private var profile:SkyProfile=GalaxyEnvironment.profile(system)
    init {
        // Station assets are shared and created individually on demand.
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
        ring(p[4],Color(.67f,.60f,.50f,.59f))
        add(3,p[5],.4f)
        add(4,p[6],.2f)
        originalBodies.addAll(bodies);originalRings.addAll(rings);originalHalos.addAll(halos)
        for((kind,colour) in listOf(CelestialKind.STAR to Color(1f,.58f,.16f,1f),CelestialKind.BLUE_STAR to Color(.44f,.72f,1f,1f),
            CelestialKind.RED_STAR to Color(1f,.23f,.12f,1f),CelestialKind.WHITE_STAR to Color(.82f,.89f,1f,1f))){
            halo(p[0],3f,colour,true,true);starHalos[kind]=halos.removeAt(halos.lastIndex)
        }
        // Terrestrial planets now use an actual sphere, not the old disk halo.
        halos.remove(originalHalos[1])
        preparePlanets()
    }
    /** Only the active system owns detailed textures. Shared meshes and small
     * placeholders survive jumps; detailed maps are streamed in and released. */
    fun selectSector(name:String){
        val next=GalaxyCatalog.get(name)
        if(next.id==system.id)return
        localStationInstances.clear();localStationHolograms.clear()
        system=next;renderedSystem=next;profile=GalaxyEnvironment.profile(next);bodies.clear();rings.clear();halos.clear();time=0f
        val previous=activeNebulaTexture
        activeNebulaTexture=if(next.id==0)null else SectorBackdrop.create(profile)
        val panorama=activeNebulaTexture?:originalNebulaTexture
        nebula.materials[0].set(TextureAttribute.createDiffuse(panorama))
        previous?.dispose()
        if(next.id==0){
            bodies.addAll(originalBodies);rings.addAll(originalRings)
            halos.addAll(originalHalos.filterIndexed{i,_->i!=1})
            preparePlanets();return
        }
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
                val h=when(kind){CelestialKind.GAS->originalHalos[2];CelestialKind.ICE->originalHalos[3];else->null}
                if(h!=null)halos.add(Body(ModelInstance(h.instance.model),body,skyRadius(body)*1.28f,0f))
            }
            if(obj.rings)for(ring in originalRings){
                rings.add(Body(ModelInstance(ring.instance.model),body,skyRadius(body)/skyRadius(ring.celestial),0f))
            }
        }
        preparePlanets()
    }
    private var time=0f
    private var planetTime=0.0
    fun drawLocalNebula(source:PerspectiveCamera,inverse:Quaternion?,pose:FlightMotion.Pose,eventTime:Double,preview:com.astraquor.game.model.CosmicRegions.Nebula?=null){
        localNebula.draw(source,inverse,pose,preview?:com.astraquor.game.model.CosmicRegions.nebula(system.id)?:com.astraquor.game.model.CosmicRegions.remnant(system.id),eventTime)
        if(preview==null){
            quasarVisual.draw(source,inverse,com.astraquor.game.model.CosmicRegions.quasar(system.id),eventTime)
        }
    }
    fun drawQuasarPreview(source:PerspectiveCamera,q:com.astraquor.game.model.CosmicRegions.Quasar,time:Double){quasarVisual.draw(source,null,q,time,true)}
    fun drawPulsarPreview(source:PerspectiveCamera,p:com.astraquor.game.model.CosmicRegions.Pulsar,time:Double){pulsarVisual.draw(source,null,p,time,true)}
    fun drawNebulaForeground(){localNebula.foreground()}
    fun drawNebula(source:PerspectiveCamera,inverse:Quaternion?,pose:FlightMotion.Pose,eventTime:Double=0.0){
        camera.fieldOfView=source.fieldOfView;camera.viewportWidth=source.viewportWidth;camera.viewportHeight=source.viewportHeight
        camera.near=1f;camera.far=500f;camera.position.setZero();camera.direction.set(source.direction);camera.up.set(source.up);camera.update()
        nebula.transform.idt();if(inverse!=null)nebula.transform.rotate(inverse)
        nebula.transform.rotate(Vector3.Y,profile.yaw).rotate(Vector3.X,profile.pitch).rotate(Vector3.Z,profile.roll).scale(350f,350f,350f)
        blackHoleLens.prepare(system.researchSites,pose,inverse,camera)
        solarStorms.prepareWarp(pose,inverse,SolarStorms.sample(BinaryOrbit.at(system,eventTime),eventTime))
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthMask(true)
        if(!blackHoleLens.drawPanorama(camera,nebula,activeNebulaTexture?:originalNebulaTexture)){
            batch.begin(camera);batch.render(nebula);batch.end()
        }
        Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT)
    }
    fun warpBackgroundStar(point:Vector3,source:PerspectiveCamera){
        blackHoleLens.warpStar(point,source);solarStorms.warpStar(point,source)
    }
    fun draw(source:PerspectiveCamera,inverse:Quaternion?,pose:FlightMotion.Pose,relicState:com.astraquor.game.model.RelicDecoder.Visual?=null,eventTime:Double=0.0,cometKind:com.astraquor.game.model.CelestialEvents.CometKind?=null,cometCount:Int?=null,cityLights:Boolean=system.initialOwner.hasSettledWorlds){
        val dt=Gdx.graphics.deltaTime.coerceIn(0f,.05f)
        time=(time+dt)%7200f
        planetTime+=dt.toDouble()
        jumpLoading=false
        pumpPlanets()
        pumpNearPlanet(pose)
        pumpWarm()
        reportMemory()
        camera.fieldOfView=source.fieldOfView;camera.viewportWidth=source.viewportWidth;camera.viewportHeight=source.viewportHeight
        renderedSystem=BinaryOrbit.at(system,eventTime)
        // Include the scaled rings and stellar corona, even at the remote edge of the sector.
        camera.near=1f;camera.far=max(500f,(renderedSystem.celestialBodies.maxOf{it.distance(pose)+it.radius*3.0}/AltairSystem.METRES_PER_SKY_UNIT).toFloat()+20f);camera.position.setZero()
        val storms=SolarStorms.sample(renderedSystem,eventTime)
        val origin=TrafficPoint(pose.x,pose.y,pose.z)
        for(storm in storms)if(storm.launched&&storm.opacity>.003f){
            val extent=(storm.centre.distance(origin)+storm.radius+storm.width)/AltairSystem.METRES_PER_SKY_UNIT
            camera.far=max(camera.far,extent.toFloat()+20f)
        }
        camera.direction.set(source.direction);camera.up.set(source.up);camera.update()
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST);Gdx.gl.glDepthMask(true)
        val luminous=renderedSystem.objects.filter{it.kind.stellar}
        fun resolved(b:Body)=if(b.kind==5)luminous.firstOrNull{it.body.name==b.celestial.name}?.body?:b.celestial else b.celestial
        fun relative(b:Body):Vector3 {
            val unit=AltairSystem.METRES_PER_SKY_UNIT
            val c=resolved(b)
            return Vector3(((c.x-pose.x)/unit).toFloat(),((c.y-pose.y)/unit).toFloat(),((c.z-pose.z)/unit).toFloat())
        }
        val localPulsar=com.astraquor.game.model.CosmicRegions.pulsar(system.id)
        val compactStar=localPulsar!=null||com.astraquor.game.model.CosmicRegions.remnant(system.id)!=null
        fun nearestStar(b:Body)=luminous.minByOrNull{obj->(obj.body.x-b.celestial.x).pow(2)+(obj.body.y-b.celestial.y).pow(2)+(obj.body.z-b.celestial.z).pow(2)}!!
        fun lightRay(b:Body,sun:AltairSystem.Body):Vector3{
            val ray=Vector3((b.celestial.x-sun.x).toFloat(),(b.celestial.y-sun.y).toFloat(),(b.celestial.z-sun.z).toFloat()).nor()
            inverse?.transform(ray)
            return ray
        }
        for(b in bodies){
            val pos=relative(b);inverse?.transform(pos)
            if(!camera.frustum.sphereInFrustum(pos,b.radius*1.05f))continue
            b.instance.transform.idt().translate(pos)
            if(inverse!=null)b.instance.transform.rotate(inverse)
            val phase=if(system.id==0){if(b.celestial==AltairSystem.planets.last())137f else 0f}else b.phase
            if(b.kind==2&&rings.any{it.celestial==b.celestial}){
                b.instance.transform.rotate(Vector3.Z,PlanetRingField.TILT_Z).rotate(Vector3.X,PlanetRingField.TILT_X)
            }else b.instance.transform.rotate(Vector3.Z,b.appearance?.tilt?:0f)
            b.instance.transform.rotate(Vector3.Y,(planetTime*b.spin%360.0).toFloat()+phase).scale(b.radius,b.radius,b.radius)
            val star=nearestStar(b)
            val ray=lightRay(b,star.body)
            sunLight.direction.set(ray)
            val tint=GalaxyEnvironment.colour(star.kind)
            if(system.id==0)sunLight.color.set(1f,.91f,.79f,1f) else sunLight.color.set(tint.r,tint.g,tint.b,1f)
            if(b.kind!=5&&reliefBatch!=null&&reliefShader!=null){
                reliefShader.sun.set(ray).scl(-1f)
                reliefShader.lavaTime=((planetTime*.42)%(2.0*PI)).toFloat()
                reliefShader.gasTime=planetTime.toFloat()
                reliefShader.citySeed=((b.appearance?.seed?:0) and 4095)*.037f
                reliefShader.cityEnabled=if(cityLights&&b.kind==1)1f else 0f
                if(system.id==0)reliefShader.sunTint.set(.91f,.90f,.86f)
                else reliefShader.sunTint.set(.32f+.59f*tint.r,.32f+.59f*tint.g,.32f+.59f*tint.b)
                val secondary=luminous.firstOrNull{it!=star}
                reliefShader.secondStrength=0f
                if(secondary!=null){
                    reliefShader.secondSun.set(lightRay(b,secondary.body)).scl(-1f)
                    val other=GalaxyEnvironment.colour(secondary.kind)
                    reliefShader.secondTint.set(.32f+.59f*other.r,.32f+.59f*other.g,.32f+.59f*other.b)
                    fun flux(obj:com.astraquor.game.model.GalaxyBody):Double{
                        val q=obj.body
                        val distance=((q.x-b.celestial.x).pow(2)+(q.y-b.celestial.y).pow(2)+(q.z-b.celestial.z).pow(2)).coerceAtLeast(1.0)
                        return q.radius*q.radius/distance
                    }
                    reliefShader.secondStrength=(.65*flux(secondary)/flux(star)).coerceIn(.07,.80).toFloat()
                    reliefShader.sunTint.scl(1f-.35f*reliefShader.secondStrength)
                }
                reliefBatch.begin(camera);reliefBatch.render(b.instance);reliefBatch.end()
            }else{
                batch.begin(camera)
                if(b.kind==5&&system.id!=0)batch.render(b.instance) else batch.render(b.instance,light)
                batch.end()
            }
        }
        if(localPulsar!=null){
            val star=bodies.firstOrNull{it.kind==5}
            if(star!=null)pulsarVisual.draw(camera,inverse,localPulsar,eventTime,localPosition=relative(star),localRadius=star.radius)
        }
        // Draw transparent shells after all opaque planets so their silhouettes
        // are depth-correct, even when one world passes behind another.
        for(b in bodies.filter{it.weather!=null}.sortedByDescending{it.celestial.distance(pose)}){
            val weather=b.weather?:continue
            val p=b.appearance?:continue
            val pos=relative(b);inverse?.transform(pos)
            if(!camera.frustum.sphereInFrustum(pos,b.radius*1.05f))continue
            weather.transform.idt().translate(pos)
            if(inverse!=null)weather.transform.rotate(inverse)
            val r=b.radius*1.012f
            weather.transform.rotate(Vector3.Z,p.tilt)
                .rotate(Vector3.Y,b.phase+PlanetAppearance.cloudRotation(p,b.spin-p.wind*.4f,planetTime)).scale(r,r,r)
            val star=nearestStar(b)
            val ray=lightRay(b,star.body)
            val tint=GalaxyEnvironment.colour(star.kind)
            if(atmosphereBatch!=null&&atmosphereShader!=null){
                atmosphereShader.sun.set(ray).scl(-1f)
                atmosphereShader.cloudPhase=((planetTime*.018)%(2.0*PI)).toFloat()
                atmosphereShader.cloudSeed=(p.seed and 1023)*.031f
                atmosphereShader.cloudBias=p.cloudBias
                atmosphereShader.starTint.set(.32f+.68f*tint.r,.32f+.68f*tint.g,.32f+.68f*tint.b)
                atmosphereShader.atmosphere.set(((p.atmosphere ushr 16) and 255)/255f,((p.atmosphere ushr 8) and 255)/255f,(p.atmosphere and 255)/255f)
                atmosphereBatch.begin(camera);atmosphereBatch.render(weather);atmosphereBatch.end()
            }else{
                sunLight.direction.set(ray);sunLight.color.set(tint.r,tint.g,tint.b,1f)
                batch.begin(camera);batch.render(weather,light);batch.end()
            }
        }
        val recentTime=(eventTime-12.0).coerceAtLeast(0.0)
        val recentStorms=storms+SolarStorms.sample(BinaryOrbit.at(system,recentTime),recentTime)
        for(b in bodies){
            val index=system.objects.indexOfFirst{it.body==b.celestial}
            if(index<0)continue
            val obj=system.objects[index]
            if(obj.kind.stellar||obj.kind==com.astraquor.game.model.CelestialKind.MOON)continue
            val p=weatherProfiles.getOrPut(system.id to index){com.astraquor.game.model.PlanetWeather.profile(system.id,index,obj.kind)}
            if(p.atmosphere<=0f&&obj.kind!=com.astraquor.game.model.CelestialKind.VOLCANIC)continue
            val pos=relative(b);inverse?.transform(pos)
            if(!camera.frustum.sphereInFrustum(pos,b.radius*1.22f))continue
            val rotation=inverse?.cpy()?:Quaternion()
            if(b.kind==2&&rings.any{it.celestial==b.celestial})
                rotation.mul(Quaternion().setFromAxis(Vector3.Z,PlanetRingField.TILT_Z)).mul(Quaternion().setFromAxis(Vector3.X,PlanetRingField.TILT_X))
            else rotation.mul(Quaternion().setFromAxis(Vector3.Z,b.appearance?.tilt?:0f))
            val polarRotation=rotation.cpy()
            rotation.mul(Quaternion().setFromAxis(Vector3.Y,(planetTime*b.spin%360.0).toFloat()+b.phase))
            val sun=lightRay(b,nearestStar(b).body).scl(-1f)
            val boost=com.astraquor.game.model.PlanetWeather.solarBoost(recentStorms,TrafficPoint(b.celestial.x,b.celestial.y,b.celestial.z))
            planetWeather.draw(camera,pos,b.radius,p,rotation,polarRotation,sun,eventTime,planetTime,boost,obj.kind)
            b.appearance?.let{planetWeather.drawGeology(camera,pos,b.radius,it.seed,obj.kind,p.atmosphere,rotation,sun,eventTime)}
        }
        val ringBatch=ringBandBatch?:batch
        ringBatch.begin(camera)
        for(b in rings){
            val pos=relative(b);inverse?.transform(pos)
            if(!camera.frustum.sphereInFrustum(pos,skyRadius(b.celestial)*PlanetRingField.DUST_OUTER.toFloat()))continue
            b.instance.transform.idt().translate(pos)
            if(inverse!=null)b.instance.transform.rotate(inverse)
            b.instance.transform.rotate(Vector3.Z,PlanetRingField.TILT_Z).rotate(Vector3.X,PlanetRingField.TILT_X).scale(b.radius,b.radius,b.radius)
            ringBatch.render(b.instance,light)
        }
        ringBatch.end()
        batch.begin(camera)
        for(b in halos){
            if(compactStar&&b.kind==5)continue
            val pos=relative(b);inverse?.transform(pos)
            val normal=pos.cpy().nor().scl(-1f)
            // A close sphere's apparent limb expands faster than a flat disk.
            // Match the tangent silhouette so atmosphere stays at its rim.
            val distance=pos.len();val r=skyRadius(b.celestial)
            val correction=if(distance>r)distance/sqrt((distance*distance-r*r).coerceAtLeast(1f)) else 1f
            val size=b.radius*correction
            if(!camera.frustum.sphereInFrustum(pos,size*1.5f))continue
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
        // per star. Terrestrial weather is rendered by its own sphere above.
        if(coronaBatch!=null&&coronaShader!=null){
            for(b in halos)if(b.kind==5&&!compactStar){
                val pos=relative(b);inverse?.transform(pos)
                if(!camera.frustum.sphereInFrustum(pos,b.radius*2f))continue
                val motion=SolarCoronaMotion.sample(time,b.phase)
                coronaShader.cycle=motion.cycle;coronaShader.seed=motion.seed
                coronaBatch.begin(camera);coronaBatch.render(b.instance);coronaBatch.end()
            }
        }
        researchVisuals.draw(batch,camera,system.researchSites,pose,inverse,time,relicState)
        solarStorms.draw(camera,pose,inverse,storms)
        celestialEvents.draw(camera,renderedSystem,pose,inverse,eventTime,false,cometKind,cometCount)
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT)
    }
    fun drawLocalEvents(source:PerspectiveCamera,inverse:Quaternion?,pose:FlightMotion.Pose,eventTime:Double){
        celestialEvents.draw(source,BinaryOrbit.at(system,eventTime),pose,inverse,eventTime,true)
    }
    /** Hit regions use the very same cameras and scales as the rendered
     * objects. Sky objects use the origin-centred sky camera; stations the
     * flight camera, including the external orbit and cockpit look. */
    fun navigationMarks(source:PerspectiveCamera,pose:FlightMotion.Pose,local:Boolean,w:Float,h:Float):List<com.astraquor.game.model.TargetMark>{
        if(w<=5f||h<=5f)return emptyList()
        val inverse=if(local)pose.rotation().conjugate() else null
        return renderedSystem.bodies.mapIndexed{id,body->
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
    private val stationPosition=Vector3()
    private val stationHoloPosition=Vector3()
    private val localStationInstances=mutableMapOf<Int,ModelInstance>()
    private val localStationHolograms=mutableMapOf<Int,ModelInstance>()
    private fun localStation(index:Int,kind:Int,hologram:Boolean):ModelInstance{
        val cache=if(hologram)localStationHolograms else localStationInstances
        return cache.getOrPut(index){ModelInstance(stationAsset(system.stationFaction?:2,kind,hologram).model)}
    }
    fun drawStations(source:PerspectiveCamera,inverse:Quaternion?,pose:FlightMotion.Pose,metresPerUnit:Float,signals:Map<Triple<Int,Boolean,Int>,PortSignal> = emptyMap()){
        if(system.stations.isEmpty())return
        val vektar=system.stationFaction==0
        val siran=system.stationFaction==1
        val elior=system.stationFaction==3
        val hulls=when{ elior->EliorStations.ships;siran->SiranStations.ships;vektar->VektarStations.ships;else->TargonStations.ships }
        val stationLight=if(vektar||siran||elior)vektarLight else light
        batch.begin(source)
        system.stations.forEachIndexed{i,b->
            val kind=system.stationKind(i).ordinal
            val unit=metresPerUnit
            val pos=stationPosition.set(((b.x-pose.x)/unit).toFloat(),((b.y-pose.y)/unit).toFloat(),((b.z-pose.z)/unit).toFloat())
            inverse?.transform(pos)
            // Conservative bound includes docking structures and overhead signs.
            // No mesh/material updates or draw calls for an invisible station.
            if(!source.frustum.sphereInFrustum(pos,(b.radius/unit).toFloat()*2.5f))return@forEachIndexed
            val instance=localStation(i,kind,false)
            instance.transform.idt().translate(pos)
            if(inverse!=null)instance.transform.rotate(inverse)
            val size=(b.radius/unit).toFloat()/hulls[kind].radius
            instance.transform.rotate(Vector3.Y,kind*37f).scale(size,size,size)
            for(mat in instance.materials){
                val guide=StationGuide.fromMaterialId(mat.id)
                if(guide!=null){
                    val signal=signals[guide.key(i)]?:PortSignal.IDLE
                    val rgb=signal.displayColour(guide).rgb
                    val brightness=signal.intensity(guide,time)
                    (mat.get(BlendingAttribute.Type) as? BlendingAttribute)?.opacity=brightness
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
            // Skip extinguished beacons entirely, including their halo and depth.
            // The two lights at each step share one material and one mesh.
            for(node in instance.nodes)for(part in node.parts){
                if(part.material.id.startsWith("STATION_GUIDE_"))
                    part.enabled=((part.material.get(BlendingAttribute.Type) as? BlendingAttribute)?.opacity?:0f)>.001f
            }
            batch.render(instance,stationLight)
            val holo=localStation(i,kind,true)
            val layout=when{ elior->EliorStations.projectorLayout(kind);siran->SiranStations.projectorLayout(kind);vektar->VektarStations.projectorLayout(kind);else->TargonStations.projectorLayout(kind) }
            holo.transform.set(instance.transform).translate(layout.x,layout.signY,layout.z)
            // Face the viewer; gently oscillate rather than expose mirrored text.
            val hp=stationHoloPosition;holo.transform.getTranslation(hp)
            val signScale=size*(if(vektar||siran||elior)1.30f else 1f)
            holo.transform.idt().translate(hp).rotate(Vector3.Y,atan2(source.position.x-hp.x,source.position.z-hp.z)*180f/PI.toFloat()+sin(time*.7f)*18f).scale(signScale,signScale,signScale)
            if(vektar||siran||elior)for(mat in holo.materials){
                (mat.get(BlendingAttribute.Type) as? BlendingAttribute)?.opacity=.91f+.07f*sin(time*1.4f+i*.6f)
            }
            batch.render(holo,stationLight)
        }
        batch.end()
    }
    fun dispose(){
        generation?.second?.cancel(true);generation=null;clearNear();pendingPlanets.clear();warming?.cancel(true);warmQueue.clear();planetWorker.shutdownNow();warmCache.clear()
        localStationInstances.clear();localStationHolograms.clear()
        batch.dispose();ringBandBatch?.dispose();reliefBatch?.dispose();coronaBatch?.dispose();atmosphereBatch?.dispose();researchVisuals.dispose();celestialEvents.dispose();solarStorms.dispose();planetWeather.dispose();weatherProfiles.clear();blackHoleLens.dispose();localNebula.dispose();quasarVisual.dispose();pulsarVisual.dispose()
        models.forEach{it.dispose()};sectorTextures.forEach{it.dispose()};sectorTextures.clear()
        activeNebulaTexture?.dispose();activeNebulaTexture=null;textures.forEach{it.dispose()}
    }
}
