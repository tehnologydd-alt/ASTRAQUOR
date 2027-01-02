package com.astraquor.game.render

import com.astraquor.game.model.NpcLoadout
import com.astraquor.game.model.EngineType
import com.astraquor.game.model.GalaxyCatalog
import com.astraquor.game.model.GalaxySystem
import com.astraquor.game.model.GalaxyEnvironment
import com.astraquor.game.model.SkyProfile
import com.astraquor.game.model.SkyRgb
import com.astraquor.game.model.SolarField
import com.astraquor.game.model.SolarRay
import com.badlogic.gdx.math.Quaternion
import com.astraquor.game.model.SectorTraffic
import com.astraquor.game.model.TrafficContact
import com.astraquor.game.model.TrafficPhase
import com.astraquor.game.model.TargetMark
import com.astraquor.game.model.ContactInsignia
import com.astraquor.game.FlightCrashReport
import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.*
import com.badlogic.gdx.graphics.g3d.*
import com.badlogic.gdx.graphics.g3d.attributes.ColorAttribute
import com.badlogic.gdx.graphics.g3d.environment.DirectionalLight
import com.badlogic.gdx.graphics.g3d.environment.PointLight
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3
import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.max

class SpaceScene:ApplicationAdapter(){
    val fleetTrial=FleetTrial()
    internal val celestialTrial=CelestialTrial()
    private var celestialTrialRendered=false
    val deckGallery=DeckGallery()
    private val galleryInstances=mutableMapOf<DeckGallery.Craft,ModelInstance>()
    @Volatile var mode=0
    @Volatile var faction=0
    @Volatile var shipClass=0
    @Volatile var heading=0
    @Volatile var speed=0
    @Volatile var effects=true
    @Volatile var playerEngine=EngineType.BASIC
    @Volatile var horizonInstalled=false
    private val playerExhaustTint=Color()
    @Volatile var telemetry=ArkonBridge.Telemetry()
    @Volatile var lookZoom=1f
    @Volatile var lookYaw=0f
    @Volatile var lookElevation=ViewLook.CHASE_ELEVATION
    @Volatile var closeCombatView=false
    @Volatile var hullTurning=false
    @Volatile var hullPitching=false
    private var externalElevation=ViewLook.CHASE_ELEVATION
    private var externalDistanceFactor=3.10f
    private var externalOpticalZoom=1f
    @Volatile private var targetPose=com.astraquor.game.model.FlightMotion.Pose()
    private val poseTimeline=FlightPoseTimeline()
    private var framePose=com.astraquor.game.model.FlightMotion.Pose()
    private var frameSector:String?=null
    private val shieldField=ShieldField.State()
    private var shieldVisual=ShieldField.Visual()
    var pose:com.astraquor.game.model.FlightMotion.Pose
        get()=framePose
        set(value){targetPose=value;poseTimeline.push(sector,value,System.nanoTime())}
    private var bridge:ArkonBridge?=null
    @Volatile var resourceWaypoint:com.astraquor.game.model.ResourceWaypoint?=null
    @Volatile var resourceMark:com.astraquor.game.model.WaypointProjection?=null
    @Volatile var asteroidMarks:List<TargetMark> = emptyList()
        private set
    @Volatile var miningTargetId=-1
    @Volatile var miningDrones:List<com.astraquor.game.model.MiningDroneSnapshot> = emptyList()
    @Volatile var scoutDrones:List<com.astraquor.game.model.MiningDroneSnapshot> = emptyList()
    @Volatile var fighterFlights:List<com.astraquor.game.model.FighterWing.Snapshot> = emptyList()
    @Volatile var fighterShots:List<com.astraquor.game.model.FighterWing.Shot> = emptyList()
    private val flightFighterInstances=mutableMapOf<Int,ModelInstance>()
    private var fighterGrain:Texture?=null
    private val fighterModels=mutableMapOf<DeckGallery.Craft,Model>()
    private var droneGrain:Texture?=null
    private var dronePlume:Model?=null
    private val dronePlumes=mutableListOf<ModelInstance>()
    private lateinit var droneLight:Environment
    @Volatile var repairFlights:List<com.astraquor.game.model.RepairDrone.Snapshot> = emptyList()
    private val repairInstances=mutableMapOf<Int,ModelInstance>()
    private var repairModel:Model?=null
    private var repairGrain:Texture?=null
    private var scoutModel:Model?=null
    private val scoutInstances=mutableMapOf<Int,ModelInstance>()
    private var miningDroneModel:Model?=null
    private val miningDroneInstances=mutableMapOf<Int,ModelInstance>()
    private val npcMiningDroneInstances=mutableMapOf<Int,ModelInstance>()
    @Volatile var asteroids:List<com.astraquor.game.model.AsteroidSnapshot> = emptyList()
    private val asteroidModels=mutableMapOf<Int,Model>()
    private val asteroidMaterials=mutableMapOf<Int,AsteroidModel.Maps>()
    private val asteroidNear=mutableMapOf<Int,Boolean>()
    private val asteroidInstances=mutableMapOf<Int,ModelInstance>()
    private var pirateBaseModel:Model?=null
    private var pirateBaseInstance:ModelInstance?=null
    @Volatile var combatTargets:List<com.astraquor.game.model.CombatTarget> = emptyList()
    @Volatile var combatPulses:List<com.astraquor.game.model.BattleDirector.Pulse> = emptyList()
    @Volatile var combatImpacts:List<com.astraquor.game.model.BattleDirector.Impact> = emptyList()
    @Volatile var hullDamage:List<com.astraquor.game.model.HullDamage.Spot> = emptyList()
    private var combatVisuals:CombatVisuals?=null
    @Volatile var targetMarks:List<com.astraquor.game.model.TargetMark> = emptyList()
    @Volatile var celestialMarks:List<TargetMark> = emptyList()
        private set
    private val practiceTargets=mutableMapOf<Int,ModelInstance>()
    private val practiceModels=mutableMapOf<Int,Model>()
    @Volatile var militaryAims:Map<Int,List<com.astraquor.game.model.TurretRig.Aim>> = emptyMap()
    @Volatile var turretAim:List<com.astraquor.game.model.TurretRig.Aim> = emptyList()
    @Volatile var launchLids:List<Float> = emptyList()
    @Volatile var missileLauncherInstalled=false
    @Volatile var missileLaunchFx:List<com.astraquor.game.model.MissileBay.LaunchFx> = emptyList()
    @Volatile var missileFlights:List<com.astraquor.game.model.MissileBay.Projectile> = emptyList()
    @Volatile var playerDestroyed=false
    @Volatile var shipExplosions:List<com.astraquor.game.model.ShipExplosion> = emptyList()
    @Volatile var missileExplosions:List<com.astraquor.game.model.MissileExplosion> = emptyList()
    private var lidModel:Model?=null
    private var blankLidModel:Model?=null
    private val blankLidInstances=mutableListOf<ModelInstance>()
    private var missileModel:Model?=null
    private val lidInstances=mutableListOf<ModelInstance>()
    @Volatile var turretLoadout:List<com.astraquor.game.model.TurretType?> = com.astraquor.game.model.WeaponLayout.defaults
    private val weaponModels=mutableMapOf<com.astraquor.game.model.TurretType,Pair<Model,Model>>()
    private val weaponInstances=mutableMapOf<Int,Triple<com.astraquor.game.model.TurretType,ModelInstance,ModelInstance>>()
    private lateinit var bridgeCamera:PerspectiveCamera
    private lateinit var bridgeInteriorCamera:PerspectiveCamera
    private var bridgeHull:ModelInstance?=null
    private lateinit var bridgeEnvironment:Environment
    private var skyTravel=0f
    private val skyPoint=Vector3()
    private val flightDust=FlightDust(count=480)
    private val dustPoint=Vector3()
    private val dustTail=Vector3()
    private val dustOffset=Vector3()
    private var dustVisible=false
    private var dustSector:String?=null
    private val bridgeStars=Array(1300){Vector3()}.also{points->
        val rng=kotlin.random.Random(109)
        points.forEach{p->p.set(rng.nextFloat()*2f-1f,rng.nextFloat()*2f-1f,rng.nextFloat()*2f-1f).nor().scl(110f+rng.nextFloat()*25f)}
    }
    private data class FlightStar(val point:Vector3,val colour:SkyRgb,val radius:Float)
    private var visualSystem=GalaxyCatalog.get("Альтаир-7")
    private var skyProfile=GalaxyEnvironment.profile(visualSystem)
    private var sectorStars=emptyList<FlightStar>()
    private var solarField:SolarField?=null
    private val flightLights=Array(3){DirectionalLight()}
    private val droneLights=Array(3){DirectionalLight()}
    private val lightDir=Vector3()
    private fun selectSky(system:GalaxySystem){
        if(system.id==visualSystem.id)return
        visualSystem=system;skyProfile=GalaxyEnvironment.profile(system);skyTravel=0f
        sectorStars=if(system.id==0)emptyList() else GalaxyEnvironment.stars(skyProfile).map{star->
            val p=Vector3(star.x,star.y,star.z).rotate(Vector3.Z,skyProfile.roll)
                .rotate(Vector3.X,skyProfile.pitch).rotate(Vector3.Y,skyProfile.yaw)
            FlightStar(p,star.colour,star.radius)
        }
        // Unique asteroid meshes belong only to the active sector. Never keep
        // two LOD meshes for every system ever visited on the phone.
        asteroidInstances.clear();asteroidNear.clear()
        asteroidModels.values.forEach{it.dispose()};asteroidModels.clear()
        // Sector-local instances own transforms, not the shared meshes.
        trafficInstances.clear()
        npcMiningDroneInstances.clear()
        cargoInstances.clear();frameCargo.clear();nearCargo.clear();nearCargoIds.clear()
        practiceTargets.clear()
        trafficDrawContacts.clear();trafficDyingIds.clear();trafficLiveIds.clear();combatLiveIds.clear()
        npcExhausts.keys.removeAll{it.first>=SectorTraffic.FIRST_ID}
        weaponInstances.keys.removeAll{it>=1_000_000+(1000+SectorTraffic.FIRST_ID)*64}
        trafficRenderSector=system.name
        trimWarmRocks()
    }
    private fun drawSectorStars(w:Float,h:Float,cam:PerspectiveCamera,inverse:Quaternion?){
        for(star in sectorStars){
            skyPoint.set(star.point);inverse?.transform(skyPoint)
            if(projectedStar.set(skyPoint).sub(cam.position).dot(cam.direction)<=0f)continue
            altairSky.warpBackgroundStar(skyPoint,cam)
            cam.project(skyPoint,0f,0f,w,h)
            if(skyPoint.z in 0f..1f&&skyPoint.x in 0f..w&&skyPoint.y in 0f..h){
                val c=star.colour;stars.setColor(c.r,c.g,c.b,1f)
                stars.circle(skyPoint.x,skyPoint.y,star.radius,6)
            }
        }
    }
    private fun originalLights(){
        flightLights[0].set(.95f,.95f,1f,-.5f,-1f,-.6f)
        flightLights[1].set(.43f,.22f,.26f,.8f,.1f,.65f)
        flightLights[2].set(.45f,.52f,.64f,.2f,-.6f,.8f)
        droneLights[0].set(.87f,.84f,.80f,-.55f,-1f,-.45f)
        droneLights[1].set(.45f,.48f,.52f,.8f,-.35f,.7f)
        droneLights[2].set(.25f,.27f,.30f,.1f,.4f,-1f)
        (environment.get(ColorAttribute.AmbientLight) as ColorAttribute).color.set(.31f,.32f,.37f,1f)
        (droneLight.get(ColorAttribute.AmbientLight) as ColorAttribute).color.set(.39f,.39f,.40f,1f)
    }
    private fun updateSunlight(flight:Boolean,local:Boolean){
        // The original system and fleet test keep their approved studio lighting.
        if(!flight||visualSystem.id==0){
            if(solarField!=null){solarField=null;originalLights()}
            return
        }
        val p=pose
        val field=GalaxyEnvironment.sunlight(com.astraquor.game.model.BinaryOrbit.at(visualSystem,celestialEventTime),p.x,p.y,p.z,skyProfile)
        solarField=field
        val inverse=if(local)p.rotation().conjugate() else null
        fun setRay(light:DirectionalLight,ray:SolarRay,gain:Float){
            lightDir.set(-ray.x,-ray.y,-ray.z);inverse?.transform(lightDir)
            val c=ray.colour;val f=(ray.strength*gain).coerceIn(0f,1.30f)
            light.set(c.r*f,c.g*f,c.b*f,lightDir.x,lightDir.y,lightDir.z)
        }
        val primary=field.rays.firstOrNull()?:return
        setRay(flightLights[0],primary,.86f);setRay(droneLights[0],primary,.80f)
        val secondary=field.rays.getOrNull(1)
        if(secondary!=null){setRay(flightLights[1],secondary,.63f);setRay(droneLights[1],secondary,.55f)}
        else{
            flightLights[1].set(.22f,.23f,.27f,.8f,.1f,.65f)
            droneLights[1].set(.25f,.26f,.30f,.8f,-.35f,.7f)
        }
        flightLights[2].set(.24f,.29f,.37f,.2f,-.6f,.8f)
        droneLights[2].set(.20f,.22f,.28f,.1f,.4f,-1f)
        val c=field.ambient
        (environment.get(ColorAttribute.AmbientLight) as ColorAttribute).color.set(c.r*.36f,c.g*.36f,c.b*.36f,1f)
        (droneLight.get(ColorAttribute.AmbientLight) as ColorAttribute).color.set(c.r*.43f,c.g*.43f,c.b*.43f,1f)
    }
    private lateinit var modelBatch:ModelBatch
    private lateinit var surfaceBatch:ModelBatch
    private lateinit var surfaceProvider:VektarSurfaceShader.Provider
    private var scorchTexture:HullScorchTexture?=null
    private var glowPass:VektarGlow?=null
    private var surfaceFailed=false
    private var metalTexture:Texture?=null
    private var civilianVektarTexture:Texture?=null
    private var civilianSiranTexture:Texture?=null
    private var civilianTargonTexture:Texture?=null
    private var civilianEliorTexture:Texture?=null
    private var siranArtTexture:Texture?=null
    private var targonArtTexture:Texture?=null
    private var eliorArtTexture:Texture?=null
    private var arkonArtTexture:Texture?=null
    private var expeditionTexture:Texture?=null
    private val exhaustModels=mutableMapOf<Int,Model>()
    private var exhausts=emptyList<ModelInstance>()
    private var activeExhaustKey=-1
    private lateinit var camera:PerspectiveCamera
    private lateinit var environment:Environment
    private val engineGlow=PointLight()
    private val glowPosition=Vector3()
    @Volatile var sector="Альтаир-7"
    @Volatile var settledWorlds=false
    private lateinit var altairSky:AltairSky
    private lateinit var planetRings:PlanetRingVisual
    private lateinit var stars:ShapeRenderer
    private val starData=FloatArray(300).also{a->val r=kotlin.random.Random(41);for(i in a.indices)a[i]=r.nextFloat()}
    private val models=mutableMapOf<Int,Model>()
    private var current:ModelInstance?=null
    private var currentIndex=-1
    private var cameraYaw=0f
    private var cameraPitch=0f
    private var externalYaw=0f
    private var externalHeading:Float?=null
    private var externalFollowPitch:Float?=null
    private val externalHorizon=CameraHorizon()
    private var enginePhase=0f
    @Volatile var cruiseIntensity=0f
    @Volatile var wormholeIntensity=0f
    @Volatile var celestialEventTime=0.0
    @Volatile var solarShieldStress=0f
    @Volatile var relicVisual:com.astraquor.game.model.RelicDecoder.Visual?=null
    private var wormholeVisual=0f
    private var cruiseVisual=0f
    private var cruiseTime=0f
    private var miningClock=0f
    // Immutable contacts provided by the game simulation, independent of FPS.
    @Volatile var trafficActive=false
    @Volatile var storyHostiles:Set<Int> = emptySet()
    @Volatile var playerAllies:Set<Int> = emptySet()
    @Volatile var trafficContacts:List<TrafficContact> = emptyList()
    @Volatile var stationSignals:Map<Triple<Int,Boolean,Int>,com.astraquor.game.model.PortSignal> = emptyMap()
    @Volatile var trafficAims:Map<Int,List<com.astraquor.game.model.TurretRig.Aim>> = emptyMap()
    private val trafficInstances=mutableMapOf<Int,ModelInstance>()
    private var trafficRenderSector=""
    private val npcExhausts=mutableMapOf<Pair<Int,Int>,List<ModelInstance>>()
    private var cruiseTunnel:CruiseTunnel?=null
    private val trialStars=Array(240){Vector3()}.also{points->
        val r=kotlin.random.Random(87)
        points.forEach{it.set((r.nextFloat()-.5f)*52f,(r.nextFloat()-.5f)*34f,(r.nextFloat()-.5f)*52f+5f)}
    }
    private val projectedStar=Vector3()
    private val trialTarget=Vector3()
    private fun drawTrialSpace(w:Float,h:Float,radius:Float,warp:Boolean=false){
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        stars.projectionMatrix=Matrix4().setToOrtho2D(0f,0f,w,h)
        stars.begin(ShapeRenderer.ShapeType.Filled)
        trialStars.forEachIndexed{i,point->
            projectedStar.set(point).scl(radius)
            if(warp)altairSky.warpBackgroundStar(projectedStar,camera)
            camera.project(projectedStar,0f,0f,w,h)
            if(projectedStar.z in 0f..1f&&projectedStar.x in 0f..w&&projectedStar.y in 0f..h){
                val bright=i%13==0
                stars.setColor(if(bright).46f else .31f,if(bright).83f else .39f,if(bright)1f else .58f,1f)
                stars.circle(projectedStar.x,projectedStar.y,if(bright)2.1f else 1f,6)
            }
        }
        stars.end()
    }
    private fun drawPlayerSpace(w:Float,h:Float,cam:PerspectiveCamera){
        if(inHyperspace){jumpBackground(w,h,cam);return}
        altairSky.drawNebula(cam,null,pose,celestialEventTime)
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        stars.projectionMatrix=Matrix4().setToOrtho2D(0f,0f,w,h)
        stars.begin(ShapeRenderer.ShapeType.Filled)
        val oldFar=cam.far;cam.far=250f;cam.update()
        if(visualSystem.id!=0)drawSectorStars(w,h,cam,null) else for(i in bridgeStars.indices){
            skyPoint.set(bridgeStars[i])
            altairSky.warpBackgroundStar(skyPoint,cam)
            cam.project(skyPoint,0f,0f,w,h)
            if(skyPoint.z in 0f..1f&&skyPoint.x in 0f..w&&skyPoint.y in 0f..h){
                stars.setColor(.55f,.68f,.86f,1f)
                stars.circle(skyPoint.x,skyPoint.y,if(i%9==0)1.65f else .75f,8)
            }
        }
        drawNavigationRefs(w,h,cam,false)
        stars.end();cam.far=oldFar;cam.update()
        altairSky.drawLocalNebula(cam,null,pose,celestialEventTime)
        altairSky.draw(cam,null,pose,relicVisual,celestialEventTime,cityLights=settledWorlds)
        drawJumpPortal(w,h,cam)
    }
    private fun drawCruiseTunnel(cam:PerspectiveCamera,local:Boolean){
        if(!effects||maxOf(cruiseVisual,wormholeVisual)<.015f)return
        val tunnel=cruiseTunnel?:CruiseTunnel().also{cruiseTunnel=it}
        val worm=wormholeVisual>=.015f
        tunnel.draw(cam,if(local)null else pose.rotation(),ArkonM7.ship.radius,if(worm)wormholeVisual else cruiseVisual,cruiseTime,worm)
    }
    /** Render in the same world frame as the stars, then let the normal
     * scene geometry and cockpit occlude the dust. No camera motion is injected. */
    private fun drawNavigationRefs(w:Float,h:Float,cam:PerspectiveCamera,local:Boolean){
        if(!effects||!dustVisible||playerDestroyed||maxOf(cruiseVisual,wormholeVisual)>.08f)return
        val inverse=if(local)pose.rotation().conjugate() else null
        val radius=ArkonM7.ship.radius
        val drift=flightDust.drift.len()
        val pixelScale=(h/540f).coerceIn(.7f,3f)
        dustOffset.set(flightDust.drift)
        if(drift>.008f)dustOffset.scl(-(.045f+drift*.12f).coerceAtMost(1.1f)/drift)
        else dustOffset.setZero()
        for(i in flightDust.points.indices){
            val ref=flightDust.points[i]
            val distance=ref.len()
            if(distance<3.8f||distance>17.8f)continue
            val fade=minOf(((distance-3.8f)/2f).coerceIn(0f,1f),((17.8f-distance)/3f).coerceIn(0f,1f))
            val strength=fade*(if(i%7==0).92f else .60f)*(.65f+drift.coerceIn(0f,1f)*.35f)
            if(strength<.04f)continue
            dustPoint.set(ref).scl(radius);inverse?.transform(dustPoint)
            if(projectedStar.set(dustPoint).sub(cam.position).dot(cam.direction)<radius*.8f)continue
            cam.project(dustPoint,0f,0f,w,h)
            if(dustPoint.z !in 0f..1f||dustPoint.x !in 0f..w||dustPoint.y !in 0f..h)continue
            if(drift>.008f){
                dustTail.set(ref).add(dustOffset).scl(radius);inverse?.transform(dustTail)
                if(projectedStar.set(dustTail).sub(cam.position).dot(cam.direction)>radius*.8f){
                    cam.project(dustTail,0f,0f,w,h)
                    val dx=dustTail.x-dustPoint.x;val dy=dustTail.y-dustPoint.y
                    val length=kotlin.math.sqrt(dx*dx+dy*dy)
                    if(length.isFinite()&&length>.7f){
                        val scale=minOf(1f,17f*pixelScale/length)
                        stars.setColor(.38f*strength,.55f*strength,.68f*strength,1f)
                        stars.rectLine(dustPoint.x,dustPoint.y,dustPoint.x+dx*scale,dustPoint.y+dy*scale,.65f*pixelScale)
                    }
                }
            }
            stars.setColor(.57f*strength,.71f*strength,.82f*strength,1f)
            stars.circle(dustPoint.x,dustPoint.y,(if(i%7==0)1.25f else .80f)*pixelScale,5)
        }
    }
    override fun create(){
        modelBatch=ModelBatch()
        surfaceProvider=VektarSurfaceShader.Provider{solarField}
        surfaceBatch=ModelBatch(surfaceProvider)
        glowPass=VektarGlow()
        camera=PerspectiveCamera(46f,Gdx.graphics.width.toFloat(),Gdx.graphics.height.toFloat()).apply{near=.5f;far=80f}
        environment=Environment().apply{
            set(ColorAttribute(ColorAttribute.AmbientLight,.31f,.32f,.37f,1f))
            flightLights.forEach{add(it)}
            add(engineGlow)
        }
        droneLight=Environment().apply{
            set(ColorAttribute(ColorAttribute.AmbientLight,.39f,.39f,.40f,1f))
            droneLights.forEach{add(it)}
        }
        originalLights()
        bridgeCamera=PerspectiveCamera(ArkonBridge.FOV,1f,1f)
        bridgeInteriorCamera=PerspectiveCamera(ArkonBridge.FOV,1f,1f)
        bridgeEnvironment=Environment().apply{
            set(ColorAttribute(ColorAttribute.AmbientLight,.24f,.28f,.34f,1f))
            add(DirectionalLight().set(.60f,.72f,.88f,-.3f,-.8f,.4f))
            add(DirectionalLight().set(.38f,.26f,.15f,.6f,-.3f,-.7f))
            add(PointLight().set(.09f,.38f,.65f,0f,1.5f,-.2f,3.0f))
            add(PointLight().set(.70f,.31f,.075f,0f,4.15f,2.5f,4.0f))
        }
        stars=ShapeRenderer()
        altairSky=AltairSky()
        planetRings=PlanetRingVisual()
        // Prepare the persistent player hull before the first flight frame.
        val metal=VektarModel.createMetalTexture().also{metalTexture=it}
        val art=VektarModel.createArkonTexture().also{arkonArtTexture=it}
        val expedition=expeditionTexture?:VektarModel.createExpeditionTexture().also{expeditionTexture=it}
        models[24]=VektarModel.create(ArkonM7.flightHull,metal,null,null,null,art,null,expedition)
        bridgeHull=ModelInstance(models.getValue(24))
        bridge=ArkonBridge()
        exhaustModels[4]=VektarExhaust.create(true,false,false)
        lidModel=VektarModel.create(ArkonM7.launchLid,metal)
        blankLidModel=VektarModel.create(ArkonM7.launchBlank,metal)
        missileModel=VektarModel.create(ArkonM7.missile,metal)
        miningDroneModel=MiningDroneModel.create(droneTexture())
        scoutModel=ScoutDroneModel.create(droneTexture())
        repairModel=FighterMaterials.create(DroneGeometry.repair,FighterMaterials.texture().also{repairGrain=it})
        val grain=FighterMaterials.texture().also{fighterGrain=it}
        fighterModels[DeckGallery.Craft.LIGHT]=FighterMaterials.create(FighterGeometry.light,grain)
        fighterModels[DeckGallery.Craft.HEAVY]=FighterMaterials.create(FighterGeometry.heavy,grain)
        dronePlume=VektarExhaust.create(blue=true)
    }
    private fun renderVektar(w:Float,h:Float,trial:FleetTrial.Frame?=null,loadingOnly:Boolean=false,sceneTarget:VektarGlow?=null){
        val jump=jumpTransit?.takeIf{trial==null&&it.cinematic}
        val race=trial?.faction?:4
        val engine=if(trial==null)playerEngine else EngineType.BASIC
        val horizon=trial==null&&horizonInstalled
        val rgb=if(horizon)0xeaf6ff else engine.exhaustRgb
        val tint=playerExhaustTint.set(((rgb shr 16)and 255)/255f,((rgb shr 8)and 255)/255f,(rgb and 255)/255f,1f)
        val exhaustKey=if(horizon)20 else if(trial==null)10+engine.ordinal else race
        val ships=if(trial==null)listOf(ArkonM7.flightHull) else if(trial.civilian)CivilianFleet.ships(race) else RaceFleet.ships(race)
        val index=(trial?.index?:0).coerceIn(0,ships.lastIndex)
        val key=if(trial?.civilian==true)100+race*CivilianFleet.COUNT+index else race*6+index
        if(currentIndex!=key){
            val metal=metalTexture?:VektarModel.createMetalTexture().also{metalTexture=it}
            val art=if(race==1)siranArtTexture?:VektarModel.createSiranTexture().also{siranArtTexture=it} else null
            val targonArt=if(race==2)targonArtTexture?:VektarModel.createTargonTexture().also{targonArtTexture=it} else null
            val eliorArt=if(race==3)eliorArtTexture?:VektarModel.createEliorTexture().also{eliorArtTexture=it} else null
            val arkonArt=if(race==4)arkonArtTexture?:VektarModel.createArkonTexture().also{arkonArtTexture=it} else null
            val civilianArt=if(trial?.civilian==true)when(race){
                0->civilianVektarTexture?:VektarModel.createCivilianTexture(1).also{civilianVektarTexture=it}
                1->civilianSiranTexture?:VektarModel.createCivilianTexture(2).also{civilianSiranTexture=it}
                2->civilianTargonTexture?:VektarModel.createCivilianTexture(3).also{civilianTargonTexture=it}
                3->civilianEliorTexture?:VektarModel.createCivilianTexture(4).also{civilianEliorTexture=it}
                else->null
            }else null
            val expedition=if(trial==null)expeditionTexture?:VektarModel.createExpeditionTexture().also{expeditionTexture=it}else null
            val model=models.getOrPut(key){VektarModel.create(if(trial==null)ships[index] else if(trial.civilian)CivilianFleet.hull(ships[index],index) else MilitaryArmament.hull(ships[index]),metal,art,targonArt,eliorArt,arkonArt,civilianArt,expedition)}
            current=ModelInstance(model);currentIndex=key
            exhausts=emptyList()
        }
        val ship=ships[index]
        val dt=Gdx.graphics.deltaTime.coerceIn(0f,.1f)
        val flightSpeed=trial?.sample?.speed?:jump?.flightSpeed?:kotlin.math.abs(pose.speed)
        val showEffects=trial!=null||effects
        if(trial==null){
            externalYaw=if(jump!=null)jump.cameraYaw else ViewLook.approachOrbit(externalYaw,lookYaw,dt)
            externalElevation=if(jump!=null)jump.cameraElevation else ViewLook.approachElevation(externalElevation,lookElevation,dt)
            val goal=if(closeCombatView)2.70f else 3.10f
            val ease=1f-kotlin.math.exp(-12f*dt)
            externalDistanceFactor+=(goal-externalDistanceFactor)*ease
            externalOpticalZoom+=(lookZoom.coerceIn(.45f,1.65f)-externalOpticalZoom)*ease
            enginePhase=(enginePhase+dt*(3f+flightSpeed.coerceIn(0,900)/180f))%(2f*kotlin.math.PI.toFloat())
        }
        val phase=trial?.sample?.let{it.time*(3f+it.speed/180f)}?:enginePhase
        val output=VektarEngineLight.output(flightSpeed,phase,showEffects)
        current?.materials?.forEach{material->
            if(material.id=="ARKON_EXHAUST_RING"&&trial==null){
                (material.get(ColorAttribute.Diffuse) as? ColorAttribute)?.color?.set(tint)
                (material.get(ColorAttribute.Emissive) as? ColorAttribute)?.color?.set(tint)
            }else if(material.id=="ENGINE"||material.id=="SIRAN_ENGINE"||material.id=="TARGON_ENGINE"||material.id=="ELIOR_ENGINE"||material.id=="ARKON_ENGINE"){
                val diffuse=material.get(ColorAttribute.Diffuse) as? ColorAttribute
                val emissive=material.get(ColorAttribute.Emissive) as? ColorAttribute
                if(trial==null){
                    fun hot(component:Float,mix:Float)=(component+(1f-component)*mix)*output
                    val diffuseMix=if(engine==EngineType.HEAVY).08f else .28f
                    val emissiveMix=if(engine==EngineType.HEAVY).12f else .48f
                    diffuse?.color?.set(hot(tint.r,diffuseMix),hot(tint.g,diffuseMix),hot(tint.b,diffuseMix),1f)
                    emissive?.color?.set(hot(tint.r,emissiveMix),hot(tint.g,emissiveMix),hot(tint.b,emissiveMix),1f)
                }else if(race==1||race==4){
                    diffuse?.color?.set(.38f*output,.80f*output,output,1f)
                    emissive?.color?.set(.54f*output,.90f*output,output,1f)
                }else if(race==2){
                    diffuse?.color?.set(output,.74f*output,.30f*output,1f)
                    emissive?.color?.set(output,.88f*output,.55f*output,1f)
                }else if(race==3){
                    diffuse?.color?.set(.77f*output,.35f*output,output,1f)
                    emissive?.color?.set(.87f*output,.53f*output,output,1f)
                }else{
                    diffuse?.color?.set(output,.50f*output,.38f*output,1f)
                    emissive?.color?.set(output,.70f*output,.54f*output,1f)
                }
            }
        }
        camera.viewportWidth=w;camera.viewportHeight=h
        camera.fieldOfView=if(trial==null)ViewLook.opticalFov(46f,externalOpticalZoom) else 46f
        if(trial==null){
            camera.near=.5f;camera.far=max(180f*ShipScale.worldToScene,200000f/ShipScale.sceneMetresPerUnit)
            val distance=ArkonM7.ship.radius*externalDistanceFactor
            // Low stern view (10° by default), centered horizontally, hull
            // below the optical center to keep the forward view clear.
            val flightPose=pose
            val attitude=flightPose.rotation()
            // Follow the actual bow in heading and pitch. Keep the camera
            // roll independent so the left/right hull bank remains visible.
            val angles=com.astraquor.game.model.FlightAttitude.angles(attitude,flightPose.heading.toFloat())
            val cameraHeading=externalHeading?.let{ViewLook.approachFollowHeading(it,angles.heading,dt,hullTurning)}?:angles.heading
            val followPitch=externalFollowPitch?.let{ViewLook.approachFollowPitch(it,angles.pitch,dt,hullPitching)}?:angles.pitch
            externalHeading=cameraHeading;externalFollowPitch=followPitch
            val follow=ViewLook.followFrame(cameraHeading,followPitch)
            ViewLook.orbitOffset(camera.position,distance,externalYaw,externalElevation)
            com.astraquor.game.model.FlightAttitude.transformVector(follow,camera.position)
            ViewLook.orbitDirection(camera.direction,externalYaw,externalElevation,if(jump!=null)3f else 0f)
            com.astraquor.game.model.FlightAttitude.transformVector(follow,camera.direction)
            // Keep the screen horizon independent of pitch, bank and orbit angle.
            externalHorizon.update(camera.direction,dt,camera.up)
            if(jump==null)ViewLook.frameBelowCentre(camera.direction,camera.up,camera.fieldOfView,externalOpticalZoom,closeCombatView)
            camera.update()
            traceCamera(camera,"external")
            current?.transform?.idt()?.rotate(attitude)
            drawPlayerSpace(w,h,camera)
            projectResourceWaypoint(camera,w,h,false)
        }else{
            val q=trial.sample
            val radius=ship.radius
            // Translate the ship in world space, and follow it with a camera
            // that makes one orbit during the trial. Stars stay world-fixed.
            trialTarget.set(q.x*radius,q.y*radius,q.z*radius)
            val orbit=.6f+q.time/FleetTrialPath.DURATION*2f*kotlin.math.PI.toFloat()
            val distance=radius*2.85f
            camera.far=radius*90f
            // The military test deliberately inspects both decks. Keep a
            // high view for the first half and smoothly move below for the second.
            val elevation=if(ship.miningHangar!=null) -.30f else if(trial.civilian||ship.hardpoints.none{it.inverted}) .44f
                else .72f*cos(q.time/FleetTrialPath.DURATION*kotlin.math.PI.toFloat())
            val orientation=Matrix4().rotate(0f,1f,0f,q.yaw).rotate(1f,0f,0f,q.pitch).rotate(0f,0f,1f,q.roll)
            current?.transform?.set(orientation)?.setTranslation(trialTarget)
            if(trial.inspection==FleetTrial.Inspection.AUTO){
                camera.position.set(trialTarget).add(sin(orbit)*distance,distance*elevation,cos(orbit)*distance)
                camera.up.set(0f,1f,0f)
            }else{
                // Hull-relative plan view: bow stays at screen top even
                // while testing pitch and bank, so mirrored rows are easy
                // to compare visually. No change to the normal flight camera.
                val side=if(trial.inspection==FleetTrial.Inspection.TOP)1f else -1f
                camera.position.set(trialTarget).add(Vector3(0f,side*distance*1.12f,0f).rot(orientation))
                camera.up.set(0f,0f,1f).rot(orientation)
            }
            camera.lookAt(trialTarget);camera.update()
            drawTrialSpace(w,h,radius)
        }
        val transform=current?.transform
        if(transform!=null&&ship.nozzles.isNotEmpty()){
            glowPosition.set(0f,0f,ship.nozzles.map{it.z}.average().toFloat()-.12f*ship.radius).mul(transform)
            val intensity=if(showEffects)output*ship.radius*ship.radius*.45f else 0f
            if(trial==null)engineGlow.set(tint.r,tint.g,tint.b,glowPosition,intensity)
            else if(race==1||race==4)engineGlow.set(.025f,.55f,1f,glowPosition,intensity)
            else if(race==2)engineGlow.set(1f,.50f,.06f,glowPosition,intensity)
            else if(race==3)engineGlow.set(.64f,.12f,1f,glowPosition,intensity)
            else engineGlow.set(1f,.055f,.025f,glowPosition,intensity)
        }
        // Restore the actual render target, not the display dimensions:
        // bloom's offscreen scene is only 80% of the screen.
        if(sceneTarget!=null)sceneTarget.restoreSceneTarget()
        else Gdx.gl.glViewport(0,0,w.toInt(),h.toInt())
        Gdx.gl.glColorMask(true,true,true,true)
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST)
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0)
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glDisable(GL20.GL_BLEND)
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT)
        if(trial==null&&!inHyperspace){
            planetRings.draw(camera,visualSystem,pose,false)
            altairSky.drawLocalEvents(camera,null,pose,celestialEventTime)
            if(visualSystem.stations.isNotEmpty())altairSky.drawStations(camera,null,pose,ShipScale.sceneMetresPerUnit,stationSignals)
        }
        // The dedicated shader is used only for opaque ship geometry.
        // Keep a working default renderer on devices rejecting the shader.
        if(trial==null)current?.let{tintShield(it)}
        val showHull=trial!=null||!playerDestroyed||shipExplosions.any{it.player&&it.retainHull}
        if(showHull&&!surfaceFailed){
            surfaceProvider.scorchMask=if(trial==null)playerScorchMask() else null
            surfaceBatch.begin(camera)
            try{current?.let{surfaceBatch.render(it,environment)}}
            catch(e:RuntimeException){surfaceFailed=true;Gdx.app.error("Vektar","Surface shader fallback",e)}
            finally{surfaceBatch.end();surfaceProvider.scorchMask=null}
        }
        if(showHull&&surfaceFailed){
            modelBatch.begin(camera)
            current?.let{modelBatch.render(it,environment)}
            modelBatch.end()
        }
        if(trial!=null){
            val transform=current?.transform
            if(transform!=null){
                modelBatch.begin(camera)
                val mounted=ship.copy(hardpoints=ship.hardpoints.mapIndexed{i,m->
                    val type=trial.loadout?.weapon(m.id)?:m.type?:CivilianFleet.weapons(index).getOrNull(i)
                    m.copy(type=type,y=m.y+if(trial.civilian).04f else 0f)
                })
                val weapons=FleetWeaponTrial.sample(mounted,trial.sample.time,ship,if(trial.civilian)index else null)
                renderMilitaryTurrets(9000+race*6+index,mounted,transform,weapons.aims,trial.sample.time)
                modelBatch.end()
                if(weapons.traces.isNotEmpty()){
                    val fx=combatVisuals?:CombatVisuals().also{combatVisuals=it}
                    fx.drawFleetTrial(camera,transform,weapons.traces)
                }
                if(ship.miningHangar!=null){
                    drawNpcMiningWing(camera,ship,transform,-100-race,trial.sample.time.toDouble(),null,null,false,FleetTrialPath.DURATION.toDouble())
                }
                if(ship.miningHeads.isNotEmpty()&&trial.sample.time in 6f..9f){
                    val fx=combatVisuals?:CombatVisuals().also{combatVisuals=it}
                    fx.drawIndustrialBeams(camera,ship.miningHeads.map{head->
                        head.cpy().mul(transform) to head.cpy().add(0f,0f,ship.radius*1.3f).mul(transform)
                    },trial.sample.time)
                }
            }
        }
        if(trial==null){
            if(!inHyperspace){modelBatch.begin(camera);renderAsteroids(camera,false);renderMiningDrones(camera,false);modelBatch.end()}
            if(showHull&&!loadingOnly){renderPlayerTurrets(camera);renderLaunchLids(camera)}
        }
        if(trial==null&&!inHyperspace){
            modelBatch.begin(camera);renderEnemies(camera,w,h,false);modelBatch.end()
            if(telemetry.battle||missileFlights.isNotEmpty()||missileLaunchFx.isNotEmpty()||missileExplosions.isNotEmpty())renderMissiles(camera,false)
        }
        if(trial==null&&!inHyperspace)drawShieldField(camera,false)
        if(trial==null&&!inHyperspace&&(telemetry.battle||combatImpacts.isNotEmpty()||combatPulses.isNotEmpty()))drawCombatPulses(camera,false)
        if(trial==null&&!inHyperspace){drawHullDamage(camera,false);drawMiningEffects(camera,false);drawShipExplosions(camera,false);drawCargoTeleport(camera,false)}
        if(showEffects&&(!playerDestroyed||trial!=null)){
            val shipTransform=current?.transform
            if(shipTransform!=null){
                if(activeExhaustKey!=exhaustKey||exhausts.size!=ship.nozzles.size){
                    val fx=exhaustModels.getOrPut(exhaustKey){
                        VektarExhaust.create(race==1||race==4,race==2,race==3,
                            tint=if(trial==null)tint else null,orangeCore=trial==null&&engine==EngineType.HEAVY,prismatic=horizon)
                    }
                    exhausts=ship.nozzles.map{ModelInstance(fx)}
                    activeExhaustKey=exhaustKey
                }
                val length=VektarExhaust.length(flightSpeed,phase)*ship.radius*.43f*(1f+if(trial==null)cruiseVisual*.75f else 0f)
                modelBatch.begin(camera)
                ship.nozzles.forEachIndexed{i,n->
                    val plume=exhausts[i]
                    val heavyTargon=race==2&&index>=3
                    val width=n.radius*VektarExhaust.width(flightSpeed)*(1f+if(trial==null)cruiseVisual*.24f else 0f)
                    plume.transform.set(shipTransform).translate(n.x,n.y,n.z)
                        .scale(width*(if(heavyTargon)1.20f else 1f),width,length*(if(heavyTargon)1.08f else 1f))
                    modelBatch.render(plume)
                }
                modelBatch.end()
            }
        }
        if(trial==null&&!inHyperspace)altairSky.drawNebulaForeground()
        if(trial==null){if(!inHyperspace&&jump==null)drawCruiseTunnel(camera,false);jumpExit(camera,current?.transform)}
    }
    private fun renderLaunchLids(cam:PerspectiveCamera,shipTransform:Matrix4?=current?.transform){
        val transform=shipTransform?:return
        val metal=metalTexture?:return
        val installed=missileLauncherInstalled
        val model=if(installed)lidModel?:VektarModel.create(ArkonM7.launchLid,metal).also{lidModel=it}
            else blankLidModel?:VektarModel.create(ArkonM7.launchBlank,metal).also{blankLidModel=it}
        val instances=if(installed)lidInstances else blankLidInstances
        val cells=ArkonM7.launchCells
        if(instances.size!=cells.size){instances.clear();cells.forEach{instances.add(ModelInstance(model))}}
        val lids=launchLids
        modelBatch.begin(cam)
        cells.forEachIndexed{i,c->
            val part=instances[i]
            part.transform.set(transform).translate(c.x,c.y+.105f,c.z-.215f)
                .rotate(Vector3.X,if(installed)-(lids.getOrNull(i)?:0f) else 0f)
            modelBatch.render(part,environment)
        }
        modelBatch.end()
    }
    private fun drawShipExplosions(cam:PerspectiveCamera,local:Boolean){
        val bursts=shipExplosions
        if(!effects||bursts.isEmpty())return
        val fx=combatVisuals?:CombatVisuals().also{combatVisuals=it}
        fx.drawShipExplosions(cam,pose,local,bursts)
    }
    private val missileRenderPool=ArrayList<ModelInstance>()
    private val missilePosition=Vector3()
    private val missileDirection=Vector3()
    private val missileRotation=com.badlogic.gdx.math.Quaternion()
    private fun renderMissiles(cam:PerspectiveCamera,local:Boolean){
        val flights=missileFlights
        val explosions=missileExplosions
        if(flights.isEmpty())while(missileRenderPool.size>32)missileRenderPool.removeAt(missileRenderPool.lastIndex)
        if(flights.isEmpty()&&missileLaunchFx.isEmpty()&&explosions.isEmpty())return
        if(flights.isNotEmpty()){
        val metal=metalTexture?:VektarModel.createMetalTexture().also{metalTexture=it}
        val model=missileModel?:VektarModel.create(ArkonM7.missile,metal).also{missileModel=it}
        // Each renderable needs its own transform until ModelBatch.end().
        val p=pose
        modelBatch.begin(cam)
        val inverse=if(local)p.rotation().conjugate() else null
        val px=ShipScale.fromMetres(p.x);val py=ShipScale.fromMetres(p.y);val pz=ShipScale.fromMetres(p.z)
        var used=0
        for(f in flights){
            val v=missilePosition.set(f.x-px,f.y-py,f.z-pz).scl(ShipScale.worldToScene)
            inverse?.transform(v)
            if(!cam.frustum.sphereInFrustum(v,f.type.visualScale*3f))continue
            val dir=missileDirection.set(f.dx,f.dy,f.dz)
            inverse?.transform(dir)
            val instance=if(used<missileRenderPool.size)missileRenderPool[used] else ModelInstance(model).also{missileRenderPool.add(it)}
            used++
            instance.transform.idt().translate(v).rotate(missileRotation.setFromCross(Vector3.Z,dir)).scale(f.type.visualScale,f.type.visualScale,f.type.visualScale)
            modelBatch.render(instance,environment)
        }
        modelBatch.end()
        while(missileRenderPool.size>maxOf(32,used))missileRenderPool.removeAt(missileRenderPool.lastIndex)
        }
        if(effects){
            val fx=combatVisuals?:CombatVisuals().also{combatVisuals=it}
            fx.drawMissiles(cam,pose,local,missileLaunchFx,flights,explosions)
        }
    }
    private fun renderPlayerTurrets(cam:PerspectiveCamera,shipTransform:Matrix4?=current?.transform){
        val transform=shipTransform?:return
        val metal=metalTexture?:return
        val mounts=ArkonM7.flightHull.hardpoints
        val aims=turretAim
        val layout=turretLoadout
        modelBatch.begin(cam)
        mounts.forEachIndexed{i,m->
            val type=layout.getOrNull(i)?:return@forEachIndexed
            val models=weaponModels.getOrPut(type){
                VektarModel.create(ArkonM7.head(type),metal,arkonArt=arkonArtTexture) to
                    VektarModel.create(ArkonM7.guns(type),metal,arkonArt=arkonArtTexture)
            }
            val item=weaponInstances[i]?.takeIf{it.first==type}?:Triple(type,ModelInstance(models.first),ModelInstance(models.second)).also{weaponInstances[i]=it}
            val a=aims.getOrNull(i)
            val h=item.second;val b=item.third
            h.transform.set(transform).translate(m.x,m.y+com.astraquor.game.model.TurretRig.PIVOT,m.z)
                .rotate(Vector3.Y,a?.yaw?:0f)
            b.transform.set(h.transform).rotate(Vector3.X,-(a?.pitch?:0f))
            h.transform.scale(m.radius,m.radius,m.radius)
            b.transform.translate(0f,0f,-(a?.recoil?:0f)*m.radius)
            b.transform.scale(m.radius,m.radius,m.radius)
            modelBatch.render(h,environment);modelBatch.render(b,environment)
        }
        modelBatch.end()
    }
    private fun enemyPosition(t:com.astraquor.game.model.CombatTarget,local:Boolean):Vector3{
        val p=pose
        val v=Vector3(t.x-ShipScale.fromMetres(p.x),t.y-ShipScale.fromMetres(p.y),t.z-ShipScale.fromMetres(p.z)).scl(ShipScale.worldToScene)
        if(local)p.rotation().conjugate().transform(v)
        return v
    }
    // The same encounter is rendered in both cameras; positions are not respawned on a view change.
    private val rockPosition=Vector3()
    private val rockRight=Vector3()
    private val rockDelta=Vector3()
    private val rockProjected=Vector3()
    private val rockEdgeX=Vector3()
    private val rockEdgeY=Vector3()
    private fun projectAsteroidMarks(cam:PerspectiveCamera,w:Float,h:Float,local:Boolean){
        val p=pose
        val unit=ShipScale.sceneMetresPerUnit
        val inverse=if(local)p.rotation().conjugate() else null
        val right=rockRight.set(cam.direction).crs(cam.up).nor()
        asteroidMarks=asteroids.mapNotNull{rock->
            val pos=rockPosition.set(((rock.x-p.x)/unit).toFloat(),((rock.y-p.y)/unit).toFloat(),((rock.z-p.z)/unit).toFloat())
            inverse?.transform(pos)
            val radius=rock.radiusMetres/unit
            if(!cam.frustum.sphereInFrustum(pos,radius*1.05f))return@mapNotNull null
            val delta=rockDelta.set(pos).sub(cam.position)
            if(delta.dot(cam.direction)<=0f)return@mapNotNull null
            if(local&&!ArkonBridge.throughWindow(delta))return@mapNotNull null
            val c=cam.project(rockProjected.set(pos),0f,0f,w,h)
            if(c.z !in 0f..1f||c.x !in 0f..w||c.y !in 0f..h)return@mapNotNull null
            val rx=cam.project(rockEdgeX.set(pos).mulAdd(right,radius),0f,0f,w,h)
            val ry=cam.project(rockEdgeY.set(pos).mulAdd(cam.up,radius),0f,0f,w,h)
            TargetMark(rock.id,c.x/w,1f-c.y/h,kotlin.math.abs(rx.x-c.x)/w,kotlin.math.abs(ry.y-c.y)/h,delta.len2(),name="Месторождение",metres=(delta.len()*unit).toInt())
        }
    }
    private fun projectResourceWaypoint(cam:PerspectiveCamera,w:Float,h:Float,local:Boolean){
        projectAsteroidMarks(cam,w,h,local)
        val target=resourceWaypoint
        if(target==null){resourceMark=null;return}
        val player=pose
        val unit=ShipScale.sceneMetresPerUnit
        val position=Vector3(((target.x-player.x)/unit).toFloat(),((target.y-player.y)/unit).toFloat(),((target.z-player.z)/unit).toFloat())
        val metres=(position.len()*unit).toInt()
        if(local)player.rotation().conjugate().transform(position)
        val delta=position.cpy().sub(cam.position)
        val right=cam.direction.cpy().crs(cam.up).nor()
        val forward=delta.dot(cam.direction)
        val bearing=com.astraquor.game.model.TargetNavigation.bearing(delta.dot(right),delta.dot(cam.up),forward)
        var visible=forward>0f
        if(local&&visible)visible=ArkonBridge.throughWindow(delta)
        // Direction is still valid far beyond the render distance: use a point
        // on the same ray inside the clip range, not the clipped asteroid mesh.
        val screen=cam.project(cam.position.cpy().mulAdd(delta,if(delta.len()>cam.far*.8f)cam.far*.8f/delta.len() else 1f),0f,0f,w,h)
        val onScreen=visible&&screen.x in 0f..w&&screen.y in 0f..h&&screen.z in 0f..1f
        val mark=com.astraquor.game.model.TargetMark(target.id,if(onScreen)screen.x/w else .5f,if(onScreen)1f-screen.y/h else .5f,.012f,.024f,delta.len2(),edge=!onScreen,dx=bearing.x,dy=bearing.y,rear=bearing.rear,name=target.name,metres=metres)
        resourceMark=com.astraquor.game.model.WaypointProjection(target,mark)
    }
    private fun droneTexture()=droneGrain?:DroneMaterials.texture().also{droneGrain=it}
    private fun renderMiningDrones(cam:PerspectiveCamera,local:Boolean){
        for(snapshot in repairFlights){
            val service=snapshot.flight
            val model=repairModel?:FighterMaterials.create(DroneGeometry.repair,repairGrain?:FighterMaterials.texture().also{repairGrain=it}).also{repairModel=it}
            val instance=repairInstances.getOrPut(service.id){ModelInstance(model)}
            instance.transform.set(serviceTransform(service,DroneGeometry.repair,cam,local))
            modelBatch.render(instance,droneLight)
        }
        for(scout in scoutDrones){
            val model=scoutModel?:ScoutDroneModel.create(droneTexture()).also{scoutModel=it}
            val instance=scoutInstances.getOrPut(scout.id){ModelInstance(model)}
            instance.transform.set(serviceTransform(scout,DroneGeometry.scout,cam,local))
            modelBatch.render(instance,droneLight)
        }
        for(f in fighterFlights){
            val c=if(f.kind==com.astraquor.game.model.FighterWing.Kind.LIGHT)DeckGallery.Craft.LIGHT else DeckGallery.Craft.HEAVY
            val model=fighterModels.getOrPut(c){
                val grain=fighterGrain?:FighterMaterials.texture().also{fighterGrain=it}
                FighterMaterials.create(if(c==DeckGallery.Craft.LIGHT)FighterGeometry.light else FighterGeometry.heavy,grain)
            }
            val d=f.flight
            val instance=flightFighterInstances.getOrPut(d.id){ModelInstance(model)}
            instance.transform.set(fighterTransform(f,cam,local))
            modelBatch.render(instance,droneLight)
        }
        val drones=miningDrones
        if(drones.isEmpty())return
        val model=miningDroneModel?:MiningDroneModel.create(droneTexture()).also{miningDroneModel=it}
        for(drone in drones){
            val instance=miningDroneInstances.getOrPut(drone.id){ModelInstance(model)}
            instance.transform.set(serviceTransform(drone,DroneGeometry.mining,cam,local))
            modelBatch.render(instance,droneLight)
        }
    }
    // Prepare sector meshes outside ModelBatch and before clearing the frame.
    @Volatile var neighbourAsteroids:Map<String,List<com.astraquor.game.model.AsteroidSnapshot>> = emptyMap()
    private data class WarmRockKey(val sector:String,val id:Int,val mineral:Int,val depleted:Boolean,val lod:Int)
    private val warmRocks=linkedMapOf<WarmRockKey,Model>()
    private var warmRockCursor=0
    private var nextRockWarm=0L
    private fun trimWarmRocks(){
        val allowed=GalaxyCatalog.neighbours(visualSystem.name).map{it.name}.toSet()+visualSystem.name
        val iterator=warmRocks.entries.iterator()
        while(iterator.hasNext()){
            val entry=iterator.next()
            if(entry.key.sector !in allowed){entry.value.dispose();iterator.remove()}
        }
    }
    private fun warmNeighbourRock(){
        val now=android.os.SystemClock.elapsedRealtime()
        if(now<nextRockWarm)return
        nextRockWarm=now+250L
        val runtime=Runtime.getRuntime()
        val reserve=runtime.maxMemory()-(runtime.totalMemory()-runtime.freeMemory())
        if(reserve<maxOf(96L*1024*1024,runtime.maxMemory()/4)){
            warmRocks.values.forEach{it.dispose()};warmRocks.clear();return
        }
        if(warmRocks.size>=24)return
        val neighbours=GalaxyCatalog.neighbours(visualSystem.name)
        if(neighbours.isEmpty())return
        val snapshots=neighbourAsteroids
        for(offset in neighbours.indices){
            val index=(warmRockCursor+offset)%neighbours.size
            val name=neighbours[index].name
            for(rock in snapshots[name].orEmpty()){
                val key=WarmRockKey(name,rock.id,rock.mineralType,rock.depleted,0)
                if(key in warmRocks)continue
                val maps=asteroidMaterials.getOrPut(if(rock.depleted)6 else rock.mineralType){AsteroidModel.createMaps(rock.mineralType,rock.depleted)}
                warmRocks[key]=AsteroidModel.create(rock.id,rock.mineralType,rock.depleted,maps,false)
                warmRockCursor=(index+1)%neighbours.size
                return
            }
        }
    }
    private val asteroidLiveKeys=HashSet<Int>()
    private var nextAsteroidPrune=0L
    private fun prepareAsteroids(){
        val started=System.nanoTime()
        val budgetNs=4_000_000L
        if(visualSystem.pirateBase!=null&&pirateBaseModel==null){
            val maps=asteroidMaterials.getOrPut(6){AsteroidModel.createMaps(0,true)}
            val model=AsteroidModel.create(com.astraquor.game.model.PirateBase.ROCK_SEED,0,true,maps,true,pirateBase=true)
            pirateBaseModel=model
            pirateBaseInstance=ModelInstance(model)
            return
        }
        val rocks=asteroids
        val now=android.os.SystemClock.elapsedRealtime()
        if(now>=nextAsteroidPrune){
            nextAsteroidPrune=now+1000L
            asteroidLiveKeys.clear()
            for(rock in rocks){
                val key=rock.id*4+(if(rock.depleted)2 else 0)
                asteroidLiveKeys.add(key);asteroidLiveKeys.add(key+1)
            }
            val entries=asteroidModels.entries.iterator()
            while(entries.hasNext()){
                val entry=entries.next()
                if(entry.key !in asteroidLiveKeys){
                    asteroidInstances.remove(entry.key)
                    warmedMeshes.remove(entry.value)
                    entry.value.dispose();entries.remove()
                }
            }
        }
        // Build the visible fallback LOD first, then refine nearby rocks.
        // One indivisible mesh build may exceed the soft frame budget.
        for(lod in 0..1){
            for(rock in rocks){
                val key=rock.id*4+(if(rock.depleted)2 else 0)+lod
                if(asteroidInstances.containsKey(key))continue
                val mineralKey=if(rock.depleted)6 else rock.mineralType
                val maps=asteroidMaterials.getOrPut(mineralKey){AsteroidModel.createMaps(rock.mineralType,rock.depleted)}
                val model=asteroidModels.getOrPut(key){warmRocks.remove(WarmRockKey(visualSystem.name,rock.id,rock.mineralType,rock.depleted,lod))?:AsteroidModel.create(rock.id,rock.mineralType,rock.depleted,maps,lod==1)}
                asteroidInstances.getOrPut(key){ModelInstance(model)}
                if(System.nanoTime()-started>=budgetNs)return
            }
        }
    }
    private fun renderAsteroids(cam:PerspectiveCamera,local:Boolean){
        val p=pose
        val inverse=if(local)p.rotation().conjugate() else null
        val unit=ShipScale.sceneMetresPerUnit
        val base=visualSystem.pirateBase
        val baseInstance=pirateBaseInstance
        if(base!=null&&baseInstance!=null){
            val position=rockPosition.set(((base.x-p.x)/unit).toFloat(),((base.y-p.y)/unit).toFloat(),((base.z-p.z)/unit).toFloat())
            inverse?.transform(position)
            val scale=(base.radius/unit).toFloat()
            if(cam.frustum.sphereInFrustum(position,scale)){
                baseInstance.transform.idt().translate(position)
                if(inverse!=null)baseInstance.transform.rotate(inverse)
                baseInstance.transform.scale(scale,scale,scale)
                modelBatch.render(baseInstance,environment)
            }
        }
        for(rock in asteroids){
            val position=rockPosition.set(((rock.x-p.x)/unit).toFloat(),((rock.y-p.y)/unit).toFloat(),((rock.z-p.z)/unit).toFloat())
            inverse?.transform(position)
            val scale=rock.radiusMetres/unit
            // Model radii are unit sized; never exaggerate the actual collision size.
            if(!cam.frustum.sphereInFrustum(position,scale*1.05f))continue
            val metres=position.dst(cam.position)*unit
            val near=metres<if(asteroidNear[rock.id]==true)4500f else 3500f
            asteroidNear[rock.id]=near
            val key=rock.id*4+(if(rock.depleted)2 else 0)+(if(near)1 else 0)
            val instance=asteroidInstances[key]?:asteroidInstances[key xor 1]?:continue
            instance.transform.idt().translate(position)
            if(inverse!=null)instance.transform.rotate(inverse)
            instance.transform.rotate(Vector3.Y,rock.id*37f).rotate(Vector3.X,rock.id*19f).scale(scale,scale,scale)
            modelBatch.render(instance,environment)
        }
    }
    /** The traffic hulls share the actual flight depth buffer and world
     * coordinate system, including the inverse bridge attitude. */
    private fun renderNpcExhaust(id:Int,race:Int,transform:Matrix4,ship:VektarFleet.Ship,speed:Int){
        if(speed<=0||ship.nozzles.isEmpty())return
        val fx=exhaustModels.getOrPut(race){VektarExhaust.create(race==1||race==4,race==2,race==3)}
        val key=id to race
        val jets=npcExhausts[key]?.takeIf{it.size==ship.nozzles.size}?:ship.nozzles.map{ModelInstance(fx)}.also{npcExhausts[key]=it}
        val length=VektarExhaust.length(speed,miningClock*8f+id)*ship.radius*.43f
        ship.nozzles.forEachIndexed{i,n->
            val width=n.radius*VektarExhaust.width(speed)
            val jet=jets[i]
            jet.transform.set(transform).translate(n.x,n.y,n.z).scale(width,width,length)
            modelBatch.render(jet)
        }
    }
    /** One bearing and one elevation assembly per real military hardpoint.
     * The same pivot, inversion and scale are used by catalogue and muzzle math. */
    private fun renderMilitaryTurrets(id:Int,ship:VektarFleet.Ship,transform:Matrix4,
        aims:List<com.astraquor.game.model.TurretRig.Aim>?,clock:Float,loadout:NpcLoadout?=null){
        val metal=metalTexture?:return
        for((i,m) in ship.hardpoints.withIndex()){
            val type=loadout?.weapon(m.id)?:m.type?:continue
            val models=weaponModels.getOrPut(type){
                VektarModel.create(ArkonM7.head(type),metal,arkonArt=arkonArtTexture) to
                    VektarModel.create(ArkonM7.guns(type),metal,arkonArt=arkonArtTexture)
            }
            val key=1_000_000+id*64+i
            val item=weaponInstances[key]?.takeIf{it.first==type}
                ?:Triple(type,ModelInstance(models.first),ModelInstance(models.second)).also{weaponInstances[key]=it}
            val a=aims?.getOrNull(i)
            val yaw=a?.yaw?: (55f*sin(clock*.70f+i*.7f))
            val pitch=a?.pitch?: (8f+8f*sin(clock*.52f+i))
            item.second.transform.set(transform).translate(m.x,m.y,m.z)
            if(m.inverted)item.second.transform.rotate(Vector3.Z,180f)
            item.second.transform.rotate(Vector3.Y,yaw)
            item.third.transform.set(item.second.transform).rotate(Vector3.X,-pitch)
            item.third.transform.translate(0f,0f,-(a?.recoil?:0f)*m.radius)
            item.second.transform.scale(m.radius,m.radius,m.radius)
            item.third.transform.scale(m.radius,m.radius,m.radius)
            modelBatch.render(item.second,droneLight);modelBatch.render(item.third,droneLight)
        }
    }
    private var lastSceneMemoryReport=0L
    private fun reportSceneMemory(){
        if(!com.astraquor.game.MemoryDiagnostics.active)return
        val now=android.os.SystemClock.elapsedRealtime()
        if(now-lastSceneMemoryReport<2000L)return
        lastSceneMemoryReport=now
        com.astraquor.game.MemoryDiagnostics.sceneSnapshot =
            com.astraquor.game.MemoryDiagnostics.SceneSnapshot(models.size,trafficInstances.size,
                asteroidModels.size,asteroidInstances.size,weaponModels.size,weaponInstances.size,
                warmedMeshes.size)
    }
    private var lastNeighbourFleetWarm=0L
    private fun warmNeighbourFleet():Boolean{
        val now=android.os.SystemClock.elapsedRealtime()
        if(now-lastNeighbourFleetWarm<1000L)return false
        val r=Runtime.getRuntime()
        if(r.maxMemory()-(r.totalMemory()-r.freeMemory())<maxOf(64L*1024*1024,r.maxMemory()/5))return false
        val factions=(listOf(visualSystem)+GalaxyCatalog.neighbours(visualSystem.name))
            .mapNotNull{it.stationFaction}.filter{it in 0..3}.distinct()
        for(index in 0 until maxOf(6,CivilianFleet.COUNT)){
            for(race in factions){
                for(civilian in listOf(false,true)){
                    if(index >= (if(civilian)CivilianFleet.COUNT else RaceFleet.ships(race).size))continue
                    if(trafficModelKey(civilian,index,race) !in models){
                        lastNeighbourFleetWarm=now
                        trafficModel(civilian,index,race)
                        return true
                    }
                }
            }
        }
        return false
    }
    private fun trafficModelKey(civilian:Boolean,index:Int,race:Int,derelictId:Int?=null,pirate:Boolean=false)=
        derelictId?:((if(pirate)2000 else 0)+(if(civilian)100+race*CivilianFleet.COUNT+index else race*6+index))
    private fun trafficModel(civilian:Boolean,index:Int,race:Int,derelictId:Int?=null,pirate:Boolean=false):Model{
        val key=trafficModelKey(civilian,index,race,derelictId,pirate)
        val ship=AltairTraffic.ship(civilian,index,race)
        return models.getOrPut(key){
                    if(derelictId!=null)DerelictModel.create(derelictId==940001) else {
                    val metal=metalTexture?:VektarModel.createMetalTexture().also{metalTexture=it}
                    val siranArt=if(race==1)siranArtTexture?:VektarModel.createSiranTexture().also{siranArtTexture=it} else null
                    val targonArt=if(race==2)targonArtTexture?:VektarModel.createTargonTexture().also{targonArtTexture=it} else null
                    val eliorArt=if(race==3)eliorArtTexture?:VektarModel.createEliorTexture().also{eliorArtTexture=it} else null
                    val civilianArt=if(civilian)when(race){
                        0->civilianVektarTexture?:VektarModel.createCivilianTexture(1).also{civilianVektarTexture=it}
                        1->civilianSiranTexture?:VektarModel.createCivilianTexture(2).also{civilianSiranTexture=it}
                        2->civilianTargonTexture?:VektarModel.createCivilianTexture(3).also{civilianTargonTexture=it}
                        3->civilianEliorTexture?:VektarModel.createCivilianTexture(4).also{civilianEliorTexture=it}
                        else->null
                    }else null
                    val liveHull=if(civilian)CivilianFleet.hull(ship,index) else MilitaryArmament.hull(ship)
                    VektarModel.create(if(pirate)PirateLivery.apply(liveHull) else liveHull,metal,siranArt,targonArt,eliorArt,null,civilianArt)
                    }
                }
    }
    private fun weaponModel(type:com.astraquor.game.model.TurretType):Pair<Model,Model>{
        val metal=requireNotNull(metalTexture)
        return weaponModels.getOrPut(type){
            VektarModel.create(ArkonM7.head(type),metal,arkonArt=arkonArtTexture) to
                VektarModel.create(ArkonM7.guns(type),metal,arkonArt=arkonArtTexture)
        }
    }
    private var preparedFlightRequest=-1
    private var preparedFrames=0
    private var warmupRequest=-1
    // Weak keys keep disposed sector meshes eligible for GC. Upload VBOs and
    // compile lighting variants before releasing the interactive flight cover.
    private val warmedMeshes=java.util.WeakHashMap<Model,Boolean>()
    private val warmCamera by lazy { PerspectiveCamera(46f,32f,32f).apply{
        near=.1f;far=1000f;position.set(0f,12f,40f);lookAt(0f,0f,0f);update()
    } }
    private fun warmFlightGpu(w:Int,h:Int):Boolean{
        val candidates=models.values+weaponModels.values.flatMap{listOf(it.first,it.second)}+
            exhaustModels.values+asteroidModels.values+fighterModels.values+
            listOfNotNull(lidModel,blankLidModel,missileModel,miningDroneModel,scoutModel,repairModel,dronePlume,cargoModel,pirateBaseModel)
        val model=candidates.firstOrNull{it !in warmedMeshes}?:return true
        warmModelGpu(model,w,h)
        return false
    }
    private fun warmModelGpu(model:Model,w:Int,h:Int){
        val instance=ModelInstance(model)
        Gdx.gl.glViewport(0,0,32,32)
        try{
            modelBatch.begin(warmCamera)
            try{
                modelBatch.render(instance,environment)
                modelBatch.render(instance,droneLight)
                if(model in exhaustModels.values||model===dronePlume)modelBatch.render(instance)
            }finally{modelBatch.end()}
        }finally{Gdx.gl.glViewport(0,0,w,h)}
        warmedMeshes[model]=true
    }
    private var nextBackgroundGpuWarm=0L
    private fun warmBackgroundGpu(w:Int,h:Int):Boolean{
        val now=android.os.SystemClock.elapsedRealtime()
        if(now<nextBackgroundGpuWarm)return false
        val model=warmRocks.values.firstOrNull{it !in warmedMeshes}
            ?:models.values.firstOrNull{it !in warmedMeshes}
            ?:return false
        nextBackgroundGpuWarm=now+250L
        warmModelGpu(model,w,h)
        return true
    }
    /** At most one ship/weapon asset per GL frame. Initial loading covers all
     * contacts in the sector's render range and all possible pirate hulls. */
    private fun prepareFlightModels(initial:Boolean):Boolean{
        if(initial){
            if(combatVisuals==null){combatVisuals=CombatVisuals();return false}
            for(type in com.astraquor.game.model.TurretType.values())if(type !in weaponModels){weaponModel(type);return false}
            for(race in 0..3)if(race !in exhaustModels){
                exhaustModels[race]=VektarExhaust.create(race==1,race==2,race==3);return false
            }
        }
        for(enemy in combatTargets+shipExplosions.filter{it.retainHull}.mapNotNull{it.combat}){
            if(enemy.faction !in 0..3)continue
            val index=enemy.shipClass.coerceIn(0,5)
            if(trafficModelKey(false,index,enemy.faction) !in models){trafficModel(false,index,enemy.faction);return false}
        }
        val contacts=trafficContacts+shipExplosions.filter{it.retainHull}.mapNotNull{it.traffic}
        for(c in contacts.asSequence().filter{it.distance(pose)<=45_000.0}.filter{c->
            trafficModelKey(c.civilian,c.modelIndex,c.faction,c.id.takeIf{it in 940000..940001||it==950000},c.pirate) !in models
        }.sortedBy{it.distance(pose)}){
            val derelict=c.id.takeIf{it in 940000..940001||it==950000}
            if(trafficModelKey(c.civilian,c.modelIndex,c.faction,derelict,c.pirate) !in models){
                trafficModel(c.civilian,c.modelIndex,c.faction,derelict,c.pirate);return false
            }
        }
        if(initial)for(race in 0..3)for(index in 1..2){
            if(trafficModelKey(false,index,race) !in models){trafficModel(false,index,race);return false}
        }
        return true
    }
    private val trafficLiveIds=HashSet<Int>()
    private val combatLiveIds=HashSet<Int>()
    private val trafficDyingIds=HashSet<Int>()
    private val trafficDrawContacts=ArrayList<com.astraquor.game.model.TrafficContact>()
    private val trafficRight=Vector3()
    private val trafficPosition=Vector3()
    private val trafficDelta=Vector3()
    private val trafficProjected=Vector3()
    private val trafficEdge=Vector3()
    private fun renderTraffic(cam:PerspectiveCamera,w:Float,h:Float,local:Boolean,marks:MutableList<TargetMark>){
        reportSceneMemory()
        if(!trafficActive)return
        val dyingIds=trafficDyingIds;dyingIds.clear()
        val contacts=trafficDrawContacts;contacts.clear()
        for(explosion in shipExplosions)if(explosion.retainHull)explosion.traffic?.let{dyingIds.add(it.id)}
        for(contact in trafficContacts)if(contact.id !in dyingIds)contacts.add(contact)
        for(explosion in shipExplosions)if(explosion.retainHull)explosion.traffic?.let{contacts.add(it)}
        if(trafficRenderSector!=sector){
            trafficRenderSector=sector
            // Reuse shared meshes, discard departed sector's per-ship GL instances.
            trafficInstances.clear()
            npcExhausts.keys.removeAll{it.first>=SectorTraffic.FIRST_ID}
            weaponInstances.keys.removeAll{it>=1_000_000+(1000+SectorTraffic.FIRST_ID)*64}
        }
        val liveTraffic=trafficLiveIds;liveTraffic.clear()
        for(contact in contacts)liveTraffic.add(contact.id)
        trafficInstances.keys.retainAll(liveTraffic)
        val liveCombat=combatLiveIds;liveCombat.clear()
        for(enemy in combatTargets)liveCombat.add(enemy.id)
        for(explosion in shipExplosions)explosion.combat?.let{liveCombat.add(it.id)}
        npcExhausts.keys.removeAll{it.first !in liveTraffic&&it.first !in liveCombat}
        weaponInstances.keys.removeAll{key->key>=1_000_000&&((key-1_000_000)/64).let{id->id !in liveCombat&&id-1000 !in liveTraffic}}
        val player=pose
        val unit=ShipScale.sceneMetresPerUnit
        val inverse=if(local)player.rotation().conjugate() else null
        val right=trafficRight.set(cam.direction).crs(cam.up).nor()
        for(contact in contacts){
            val distance=contact.distance(player).toFloat()
            if(distance>45_000f)continue
            val position=trafficPosition.set(((contact.position.x-player.x)/unit).toFloat(),
                ((contact.position.y-player.y)/unit).toFloat(),((contact.position.z-player.z)/unit).toFloat())
            inverse?.transform(position)
            val delta=trafficDelta.set(position).sub(cam.position)
            val forward=delta.dot(cam.direction)
            if(forward<=0f)continue
            val ship=AltairTraffic.ship(contact.civilian,contact.modelIndex,contact.faction)
            val scale=ShipScale.visualScale(ship)
            val derelict=contact.id in 940000..940001||contact.id==950000
            val boundsRadius=if(derelict)contact.hull.length.toFloat()/unit else ship.radius*scale
            if(!cam.frustum.sphereInFrustum(position,boundsRadius))continue
            // Keep the physical scale even at ports; distant targets are
            // discoverable with neutral HUD contacts, not enlarged hulls.
            val key=trafficModelKey(contact.civilian,contact.modelIndex,contact.faction,contact.id.takeIf{derelict},contact.pirate)
            if((distance<18_000f||contact.hull.length/distance.coerceAtLeast(1f)*h>2f)&&models.containsKey(key)){
                val model=models.getValue(key)
                val instance=trafficInstances[contact.id]?.takeIf{it.model===model}?:ModelInstance(model).also{trafficInstances[contact.id]=it}
                val centre=AltairTraffic.centre(contact.civilian,contact.modelIndex,contact.faction)
                instance.transform.idt().translate(position)
                if(inverse!=null)instance.transform.rotate(inverse)
                instance.transform.rotate(contact.rotation())
                if(derelict)instance.transform.scale(1f/unit,1f/unit,1f/unit) else instance.transform.scale(scale,scale,scale).translate(-centre.x,-centre.y,-centre.z)
                modelBatch.render(instance,droneLight)
                // Details smaller than 20 screen pixels only add draw calls; hull and markers stay visible.
                val projectedPixels=boundsRadius*2f*h/(2f*forward.coerceAtLeast(.01f)*kotlin.math.tan(cam.fieldOfView*kotlin.math.PI.toFloat()/360f))
                if(!derelict&&contact.id !in dyingIds&&projectedPixels>=32f){
                if(contact.civilian){
                    val mounts=ship.copy(hardpoints=ship.hardpoints.mapIndexed{i,m->
                        m.copy(type=contact.loadout?.weapon(m.id)?:CivilianFleet.weapons(contact.modelIndex).getOrNull(i),y=m.y+.04f)
                    })
                    renderMilitaryTurrets(1000+contact.id,mounts,instance.transform,trafficAims[contact.id],miningClock)
                }else renderMilitaryTurrets(1000+contact.id,ship,instance.transform,trafficAims[contact.id],miningClock,contact.loadout)
                val jetSpeed=if(contact.waiting)0 else when(contact.phase){
                    TrafficPhase.SERVICE,TrafficPhase.MINING->0
                    TrafficPhase.DEPARTURE->650
                    TrafficPhase.TRANSIT->900
                    TrafficPhase.APPROACH->420
                }
                renderNpcExhaust(contact.id,contact.faction,instance.transform,ship,jetSpeed)
                }
            }
            if(contact.id in dyingIds)continue
            if(contact.phase==TrafficPhase.SERVICE&&contact.hull.size.internal)continue
            if(local&&!ArkonBridge.throughWindow(delta))continue
            val projected=cam.project(trafficProjected.set(position),0f,0f,w,h)
            if(projected.z !in 0f..1f||projected.x !in 0f..w||projected.y !in 0f..h)continue
            val edge=cam.project(trafficEdge.set(position).mulAdd(right,boundsRadius*.8f),0f,0f,w,h)
            val radius=kotlin.math.abs(edge.x-projected.x).coerceIn(h*.009f,h*.028f)
            marks.add(TargetMark(contact.id,projected.x/w,1f-projected.y/h,radius/w,radius/h,delta.len2(),
                name=contact.name,metres=distance.toInt(),faction=contact.faction,insignia=ContactInsignia.forTraffic(contact.faction,contact.pirate),
                unitName=contact.hull.size.name+" · "+contact.status,neutral=contact.id !in storyHostiles&&contact.id !in playerAllies,allied=contact.id in playerAllies&&contact.id !in storyHostiles,hullFraction=contact.defenseFraction,shieldFraction=contact.shieldFraction))
        }
    }
    @Volatile var wreckContacts:List<com.astraquor.game.model.WreckField.Wreck> = emptyList()
    @Volatile var wreckMarks:List<TargetMark> = emptyList()
        private set
    private val wreckVisuals=WreckVisuals()
    private var frameWrecks:List<com.astraquor.game.model.WreckField.Wreck> = emptyList()
    @Volatile var cargoTeleports:List<com.astraquor.game.model.CargoDebris.Teleport> = emptyList()
    @Volatile var cargoContacts:List<com.astraquor.game.model.CargoDebris.Contact> = emptyList()
    @Volatile var cargoMarks:List<TargetMark> = emptyList()
        private set
    private var cargoModel:Model?=null
    private val cargoInstances=mutableMapOf<Int,ModelInstance>()
    private var cargoModelFailed=false
    private val frameCargo=ArrayList<com.astraquor.game.model.CargoDebris.Contact>(128)
    private val nearCargo=ArrayList<com.astraquor.game.model.CargoDebris.Contact>(128)
    private val nearCargoIds=HashSet<Int>()
    private val cargoPosition=Vector3()
    private val cargoDelta=Vector3()
    private val cargoProjected=Vector3()
    // Prepare GPU resources before a ModelBatch is active. Keep allocation bounded
    // independently of how many persistent cargo records remain in the save.
    private fun prepareCargo(forceModel:Boolean=false){
        val p=pose;val sectorId=GalaxyCatalog.get(sector).id
        frameCargo.clear();nearCargo.clear();nearCargoIds.clear()
        val playerPoint=com.astraquor.game.model.TrafficPoint(p.x,p.y,p.z)
        if(trafficActive)for(contact in cargoContacts){
            if(contact.sector!=sectorId)continue
            frameCargo.add(contact)
            if(contact.position.distance(playerPoint)<=5000.0){
                nearCargo.add(contact);nearCargoIds.add(contact.id)
            }
            if(frameCargo.size>=128)break
        }
        val near=nearCargo
        cargoInstances.keys.retainAll(nearCargoIds)
        if((near.isEmpty()&&!forceModel)||cargoModelFailed)return
        try{
            val mesh=cargoModel?:run{
                val b=com.badlogic.gdx.graphics.g3d.utils.ModelBuilder()
                val attrs=(VertexAttributes.Usage.Position or VertexAttributes.Usage.Normal).toLong()
                b.begin()
                b.part("shell",GL20.GL_TRIANGLES,attrs,Material(ColorAttribute.createDiffuse(Color(0x586571ff)))).box(0f,0f,0f,28f,17f,42f)
                val trim=b.part("frame",GL20.GL_TRIANGLES,attrs,Material(ColorAttribute.createDiffuse(Color(0xb88436ff.toInt()))))
                for(z in listOf(-18f,18f)){trim.box(0f,0f,z,30f,19f,3f)}
                b.part("beacon",GL20.GL_TRIANGLES,attrs,Material(ColorAttribute.createDiffuse(Color(0xffb64fff.toInt())),ColorAttribute.createEmissive(Color(0xff9a20ff.toInt())))).box(0f,9f,0f,6f,2f,7f)
                b.end().also{cargoModel=it}
            }
            for(c in near)cargoInstances.getOrPut(c.id){ModelInstance(mesh)}
        }catch(e:RuntimeException){
            cargoModelFailed=true;cargoInstances.clear()
            FlightCrashReport.optionalFailure("cargo mesh",e)
            Gdx.app.error("CargoDebris","3D cargo unavailable; markers retained",e)
        }
    }
    private fun renderCargo(cam:PerspectiveCamera,w:Float,h:Float,local:Boolean){
        val p=pose
        val unit=ShipScale.sceneMetresPerUnit
        val inverse=if(local)p.rotation().conjugate() else null
        val contacts=frameCargo
        val marks=mutableListOf<TargetMark>()
        for(c in contacts){
            val pos=cargoPosition.set(((c.position.x-p.x)/unit).toFloat(),((c.position.y-p.y)/unit).toFloat(),((c.position.z-p.z)/unit).toFloat())
            val distance=pos.len()*unit
            inverse?.transform(pos)
            val delta=cargoDelta.set(pos).sub(cam.position)
            if(delta.dot(cam.direction)<=0f||local&&!ArkonBridge.throughWindow(delta))continue
            if(distance<=5000f&&cam.frustum.sphereInFrustum(pos,30f/unit)){
                val instance=cargoInstances[c.id]
                if(instance!=null){
                instance.transform.idt().translate(pos)
                if(inverse!=null)instance.transform.rotate(inverse)
                instance.transform.rotate(Vector3.Y,(c.id*47%360).toFloat()).scale(1f/unit,1f/unit,1f/unit)
                modelBatch.render(instance,droneLight)
                }
            }
            val q=cam.project(cargoProjected.set(pos),0f,0f,w,h)
            if(q.z in 0f..1f&&q.x in 0f..w&&q.y in 0f..h)marks.add(TargetMark(c.id,q.x/w,1f-q.y/h,15f/w,15f/h,delta.len2(),name="Груз",metres=distance.toInt(),neutral=true))
        }
        cargoMarks=marks
    }
    private val enemyDying=ArrayList<com.astraquor.game.model.CombatTarget>()
    private val enemyDraw=ArrayList<com.astraquor.game.model.CombatTarget>()
    private val enemyDyingIds=HashSet<Int>()
    private val enemyLiveIds=HashSet<Int>()
    private val enemyRight=Vector3()
    private val enemyDelta=Vector3()
    private val enemyProjected=Vector3()
    private val enemyEdge=Vector3()
    private fun renderEnemies(cam:PerspectiveCamera,w:Float,h:Float,local:Boolean){
        val marks=mutableListOf<com.astraquor.game.model.TargetMark>()
        val dying=enemyDying;dying.clear()
        val dyingIds=enemyDyingIds;dyingIds.clear()
        val liveIds=enemyLiveIds;liveIds.clear()
        val draw=enemyDraw;draw.clear()
        for(explosion in shipExplosions)if(explosion.retainHull)explosion.combat?.let{dying.add(it);dyingIds.add(it.id);liveIds.add(it.id)}
        for(enemy in combatTargets){liveIds.add(enemy.id);if(enemy.id !in dyingIds)draw.add(enemy)}
        draw.addAll(dying)
        practiceTargets.keys.retainAll(liveIds)
        val right=enemyRight.set(cam.direction).crs(cam.up).nor()
        if(telemetry.battle||dying.isNotEmpty()){
            for(enemy in draw){
                if(enemy.hp<=0&&enemy.id !in dyingIds)continue
                val ship=ShipScale.ship(enemy.faction,enemy.shipClass)
                val physicalScale=ShipScale.visualScale(ship)
                val key=enemy.faction*6+enemy.shipClass
                val m=if(enemy.faction in 0..3)models[trafficModelKey(false,enemy.shipClass.coerceIn(0,5),enemy.faction)] else practiceModels.getOrPut(key){
                    val metal=metalTexture?:VektarModel.createMetalTexture().also{metalTexture=it}
                    val art=if(enemy.faction==1)siranArtTexture?:VektarModel.createSiranTexture().also{siranArtTexture=it} else null
                    val targonArt=if(enemy.faction==2)targonArtTexture?:VektarModel.createTargonTexture().also{targonArtTexture=it} else null
                    val eliorArt=if(enemy.faction==3)eliorArtTexture?:VektarModel.createEliorTexture().also{eliorArtTexture=it} else null
                    val arkonArt=if(enemy.faction==4)arkonArtTexture?:VektarModel.createArkonTexture().also{arkonArtTexture=it} else null
                    VektarModel.create(MilitaryArmament.hull(ship),metal,art,targonArt,eliorArt,arkonArt)
                }
                val position=enemyPosition(enemy,local)
                val delta=enemyDelta.set(position).sub(cam.position)
                val forward=delta.dot(cam.direction)
                val distance=position.len()*ShipScale.sceneMetresPerUnit
                val magnification=ShipScale.combatMagnification(distance,forward*ShipScale.sceneMetresPerUnit,ship.lengthMeters.toFloat(),cam.fieldOfView)
                val scale=physicalScale*magnification
                // Markers retain off-screen bearings but invisible geometry,
                // turrets and exhausts must not submit draw calls.
                if(m!=null&&cam.frustum.sphereInFrustum(position,ship.radius*scale*1.2f)){
                    val target=practiceTargets[enemy.id]?.takeIf{it.model===m}?:ModelInstance(m).also{practiceTargets[enemy.id]=it}
                    target.transform.idt().translate(position)
                    if(local)target.transform.rotate(pose.rotation().conjugate())
                    target.transform.rotate(enemy.rotation()).scale(scale,scale,scale)
                    modelBatch.render(target,environment)
                    if(enemy.id !in dyingIds){
                        val pixels=ship.radius*scale*h/(forward.coerceAtLeast(.01f)*kotlin.math.tan(cam.fieldOfView*kotlin.math.PI.toFloat()/360f))
                        if(pixels>=32f)renderMilitaryTurrets(enemy.id,ship,target.transform,militaryAims[enemy.id],miningClock,enemy.loadout)
                        if(pixels>=18f)renderNpcExhaust(enemy.id,enemy.faction,target.transform,ship,750)
                    }
                }
                if(enemy.id in dyingIds)continue
                val bearing=com.astraquor.game.model.TargetNavigation.bearing(delta.dot(right),delta.dot(cam.up),forward)
                val metres=distance.toInt()
                var visible=forward>0f
                if(local&&visible)visible=ArkonBridge.throughWindow(delta)
                if(visible){
                    val projected=cam.project(enemyProjected.set(position),0f,0f,w,h)
                    if(projected.z in 0f..1f&&projected.x in 0f..w&&projected.y in 0f..h){
                        val edge=cam.project(enemyEdge.set(position).mulAdd(right,ship.radius*scale*.8f),0f,0f,w,h)
                        val radius=kotlin.math.abs(edge.x-projected.x).coerceIn(h*.009f,h*.029f)
                        marks.add(com.astraquor.game.model.TargetMark(enemy.id,projected.x/w,1f-projected.y/h,radius/w,radius/h,delta.len2(),
                            dx=bearing.x,dy=bearing.y,name=enemy.name,metres=metres,faction=enemy.faction,unitName=ship.name,hullFraction=enemy.defenseFraction,shieldFraction=enemy.shieldFraction))
                        continue
                    }
                }
                // Even outside the frustum, behind the camera, or outside the
                // bridge window, retain an actionable camera-relative bearing.
                marks.add(com.astraquor.game.model.TargetMark(enemy.id,.5f,.5f,0f,0f,delta.len2(),
                    edge=true,dx=bearing.x,dy=bearing.y,rear=bearing.rear,name=enemy.name,metres=metres,faction=enemy.faction,unitName=ship.name,hullFraction=enemy.defenseFraction,shieldFraction=enemy.shieldFraction))
            }
        }
        for(f in fighterFlights){
            val d=f.flight;val unit=ShipScale.sceneMetresPerUnit
            val pos=Vector3(d.x,d.y,d.z).scl(1f/unit)
            if(!local)pose.rotation().transform(pos)
            val delta=enemyDelta.set(pos).sub(cam.position)
            val forward=delta.dot(cam.direction)
            val bearing=com.astraquor.game.model.TargetNavigation.bearing(delta.dot(right),delta.dot(cam.up),forward)
            val p=cam.project(enemyProjected.set(pos),0f,0f,w,h)
            var visible=forward>0f&&p.z in 0f..1f&&p.x in 0f..w&&p.y in 0f..h
            if(local&&visible)visible=ArkonBridge.throughWindow(delta)
            // No off-screen ally cards.
            if(!visible)continue
            val label=f.kind.label+"-"+(d.id%100+1)
            val ship=if(f.kind==com.astraquor.game.model.FighterWing.Kind.LIGHT)FighterGeometry.light else FighterGeometry.heavy
            val factor=ShipScale.combatMagnification(pos.len()*unit,forward*unit,ship.lengthMeters.toFloat(),cam.fieldOfView)
            val edge=cam.project(enemyEdge.set(pos).mulAdd(right,ship.radius*ShipScale.visualScale(ship)*factor*.8f),0f,0f,w,h)
            val radius=kotlin.math.abs(edge.x-p.x).coerceIn(h*.009f,h*.029f)
            marks.add(com.astraquor.game.model.TargetMark(1000+d.id,p.x/w,1f-p.y/h,radius/w,radius/h,delta.len2(),
                name=label,metres=(pos.len()*unit).toInt(),allied=true,faction=4,insignia=ContactInsignia.PLAYER,unitName=if(f.kind==com.astraquor.game.model.FighterWing.Kind.LIGHT)"Лёгкий истребитель" else "Тяжёлый истребитель",hullFraction=(f.hull.toFloat()/f.maxHull).coerceIn(0f,1f)))
        }
        fun markDrone(d:com.astraquor.game.model.MiningDroneSnapshot,ship:VektarFleet.Ship,id:Int,label:String){
            if(d.hull<=0)return
            val unit=ShipScale.sceneMetresPerUnit
            val pos=Vector3(d.x,d.y,d.z).scl(1f/unit)
            if(!local)pose.rotation().transform(pos)
            val delta=pos.cpy().sub(cam.position)
            val forward=delta.dot(cam.direction)
            if(forward<=0f)return
            if(local&&!ArkonBridge.throughWindow(delta))return
            val p=cam.project(pos.cpy(),0f,0f,w,h)
            if(p.z !in 0f..1f||p.x !in 0f..w||p.y !in 0f..h)return
            val right=cam.direction.cpy().crs(cam.up).nor()
            val mag=ShipScale.droneMagnification(pos.len()*unit,forward*unit,ship.lengthMeters.toFloat(),cam.fieldOfView,d.drilling,d.launching)
            val edge=cam.project(pos.cpy().mulAdd(right,ship.radius/unit*mag*.8f),0f,0f,w,h)
            val radius=kotlin.math.abs(edge.x-p.x).coerceIn(h*.009f,h*.029f)
            marks.add(com.astraquor.game.model.TargetMark(id,p.x/w,1f-p.y/h,radius/w,radius/h,delta.len2(),name=label,
                metres=(pos.len()*unit).toInt(),allied=true,faction=4,insignia=ContactInsignia.PLAYER,unitName=ship.name,hullFraction=(d.hull.toFloat()/d.maxHull.coerceAtLeast(1)).coerceIn(0f,1f)))
        }
        for(d in miningDrones)markDrone(d,DroneGeometry.mining,2000+d.id,"Добыча-"+(d.id+1))
        scoutDrones.forEach{markDrone(it,DroneGeometry.scout,2100+it.id,"Разведчик-"+(it.id+1))}
        for(r in repairFlights)markDrone(r.flight,DroneGeometry.repair,2200+r.flight.id,"Ремонт-"+(r.flight.id+1))
        FlightCrashReport.renderStage="NPC traffic rendering"
        renderTraffic(cam,w,h,local,marks)
        FlightCrashReport.renderStage="cargo rendering"
        renderCargo(cam,w,h,local)
        wreckMarks=if(trafficActive)wreckVisuals.draw(modelBatch,cam,droneLight,frameWrecks,pose,GalaxyCatalog.get(sector).id,local,w,h) else emptyList()
        FlightCrashReport.renderStage="flight effects"
        targetMarks=marks.toList()
        celestialMarks=if(trafficActive)altairSky.navigationMarks(cam,pose,local,w,h) else emptyList()
    }
    private fun droneJets(transform:Matrix4,ship:VektarFleet.Ship,power:Float,phase:Float,offset:Int):Int{
        if(power<=0f)return offset
        val model=dronePlume?:VektarExhaust.create(blue=true).also{dronePlume=it}
        var index=offset
        for((i,n) in ship.nozzles.withIndex()){
            while(dronePlumes.size<=index)dronePlumes.add(ModelInstance(model))
            val jet=dronePlumes[index++]
            val pulse=1f+.075f*sin(phase*16f+i*1.7f)
            val width=n.radius*(.86f+.20f*power)
            val length=n.radius*(1.6f+7.0f*power)*pulse
            jet.transform.set(transform).translate(n.x,n.y,n.z).scale(width,width,length)
            modelBatch.render(jet)
        }
        return index
    }
    private fun fighterTransform(f:com.astraquor.game.model.FighterWing.Snapshot,cam:PerspectiveCamera,local:Boolean):Matrix4{
        val d=f.flight;val unit=ShipScale.sceneMetresPerUnit
        val ship=if(f.kind==com.astraquor.game.model.FighterWing.Kind.LIGHT)FighterGeometry.light else FighterGeometry.heavy
        val p=Vector3(d.x,d.y,d.z).scl(1f/unit)
        val q=f.rotation()
        if(!local){val attitude=pose.rotation();attitude.transform(p);q.mulLeft(attitude)}
        val depth=p.cpy().sub(cam.position).dot(cam.direction)*unit
        val magnification=ShipScale.combatMagnification(p.len()*unit,depth,ship.lengthMeters.toFloat(),cam.fieldOfView)
        val scale=ShipScale.visualScale(ship)*magnification
        return Matrix4().translate(p).rotate(q).scale(scale,scale,scale)
    }
    private fun serviceTransform(d:com.astraquor.game.model.MiningDroneSnapshot,ship:VektarFleet.Ship,cam:PerspectiveCamera,local:Boolean):Matrix4{
        val unit=ShipScale.sceneMetresPerUnit
        val p=Vector3(d.x,d.y,d.z).scl(1f/unit)
        val orientation=com.badlogic.gdx.math.Quaternion().setFromCross(Vector3.Z,Vector3(d.dx,d.dy,d.dz).nor())
        if(!local){val q=pose.rotation();q.transform(p);orientation.mulLeft(q)}
        val depth=p.cpy().sub(cam.position).dot(cam.direction)*unit
        val scale=ShipScale.droneMagnification(p.len()*unit,depth,ship.lengthMeters.toFloat(),cam.fieldOfView,d.drilling,d.launching)/unit
        return Matrix4().translate(p).rotate(orientation).scale(scale,scale,scale)
    }
    /** Render the same four native 12 m mining models at true scale. The
     * bay coordinate is shared with the mesh and preview, including parking.
     * A drone travels down its own unobstructed lane, works at the rock,
     * then backs into that lane. Flight time is owned by the simulation. */
    private fun drawNpcMiningWing(cam:PerspectiveCamera,carrier:VektarFleet.Ship,parent:Matrix4,id:Int,
        elapsed:Double,stop:Double?,rock:com.astraquor.game.model.AsteroidSnapshot?,local:Boolean,
        window:Double=com.astraquor.game.model.NpcMiningDroneOps.WINDOW){
        val bay=carrier.miningHangar?:return
        val drone=DroneGeometry.mining
        val nativePerMetre=carrier.longitudinalSpan/carrier.lengthMeters
        val ratio=nativePerMetre*drone.lengthMeters/drone.longitudinalSpan
        val droneCentre=CarrierHangar.bounds(drone).center
        // GL model is already shared with the player's drones, not duplicated.
        val model=miningDroneModel?:MiningDroneModel.create(droneTexture()).also{miningDroneModel=it}
        val wing=com.astraquor.game.model.NpcMiningDroneOps.flights(elapsed,stop,window)
        val beams=mutableListOf<Pair<Vector3,Vector3>>()
        val jets=mutableListOf<Matrix4>()
        val inverse=if(local)pose.rotation().conjugate() else null
        val unit=ShipScale.sceneMetresPerUnit
        val centre=rock?.let{
            val v=Vector3(((it.x-pose.x)/unit).toFloat(),((it.y-pose.y)/unit).toFloat(),((it.z-pose.z)/unit).toFloat())
            inverse?.transform(v);v
        }
        val parentInverse=parent.cpy().inv()
        modelBatch.begin(cam)
        for(flight in wing){
            val berth=bay.berths[flight.id]
            // Maintain the original straight lane beyond the hull bow, not
            // merely beyond the relocated hangar mouth under the belly.
            val mouth=bay.departurePoint(flight.id,nativePerMetre)
            val mouthWorld=mouth.cpy().mul(parent)
            val impact=if(rock!=null&&centre!=null){
                val normal=mouthWorld.cpy().sub(centre).nor()
                val worldNormal=normal.cpy()
                if(local)pose.rotation().transform(worldNormal)
                worldNormal.rotate(Vector3.Y,-rock.id*37f).rotate(Vector3.X,-rock.id*19f)
                centre.cpy().mulAdd(normal,(rock.radiusMetres*AsteroidModel.radial(worldNormal,rock.id)+2f)/unit)
            }else mouth.cpy().add(0f,0f,carrier.radius*.95f).mul(parent)
            val end=impact.cpy().mul(parentInverse)
            val direction=end.cpy().sub(mouth).nor()
            val work=end.cpy().mulAdd(direction,-nativePerMetre*11f)
            val lane=mouth.cpy().sub(berth)
            val segment=work.cpy().sub(mouth)
            val laneLength=lane.len()
            val total=laneLength+segment.len()
            val travel=when(flight.phase){
                com.astraquor.game.model.MiningFleet.Phase.DOCKED->0f
                com.astraquor.game.model.MiningFleet.Phase.OUTBOUND->flight.progress
                com.astraquor.game.model.MiningFleet.Phase.DRILL->1f
                com.astraquor.game.model.MiningFleet.Phase.RETURN->1f-flight.progress
            }*total
            val pos=if(travel<=laneLength)berth.cpy().mulAdd(lane.nor(),travel)
                else mouth.cpy().mulAdd(segment.nor(),travel-laneLength)
            // Use a fixed +Z alignment inside the bay; turn smoothly outside.
            val blend=((travel-laneLength)/(nativePerMetre*16f)).coerceIn(0f,1f)
            val dir=Vector3.Z.cpy().lerp(direction,blend).nor()
            val rotation=com.badlogic.gdx.math.Quaternion().setFromCross(Vector3.Z,dir)
            val matrix=parent.cpy().translate(pos).rotate(rotation).scale(ratio,ratio,ratio)
                .translate(-droneCentre.x,-droneCentre.y,-droneCentre.z)
            val instance=npcMiningDroneInstances.getOrPut(id*8+flight.id){ModelInstance(model)}
            instance.transform.set(matrix)
            modelBatch.render(instance,droneLight)
            if(flight.phase==com.astraquor.game.model.MiningFleet.Phase.OUTBOUND||
                flight.phase==com.astraquor.game.model.MiningFleet.Phase.RETURN)jets.add(matrix)
            if(flight.phase==com.astraquor.game.model.MiningFleet.Phase.DRILL&&(rock==null||!rock.depleted)){
                for(side in listOf(-1f,1f)){
                    val tip=Vector3(side*3.25f,-.83f,7.45f).mul(matrix)
                    beams.add(tip to impact.cpy())
                }
            }
        }
        modelBatch.end()
        if((id<0||effects)&&jets.isNotEmpty()){
            modelBatch.begin(cam);var offset=0
            for(matrix in jets)offset=droneJets(matrix,drone,.7f,miningClock,offset)
            modelBatch.end()
        }
        if((id<0||effects)&&beams.isNotEmpty()){
            val fx=combatVisuals?:CombatVisuals().also{combatVisuals=it}
            fx.drawIndustrialBeams(cam,beams,miningClock)
        }
    }
    private val drillingScratch=ArrayList<com.astraquor.game.model.MiningDroneSnapshot>()
    private fun drawMiningEffects(cam:PerspectiveCamera,local:Boolean){
        if(trafficActive){
            val unit=ShipScale.sceneMetresPerUnit
            val inverse=if(local)pose.rotation().conjugate() else null
            fun position(x:Double,y:Double,z:Double):Vector3{
                val p=Vector3(((x-pose.x)/unit).toFloat(),((y-pose.y)/unit).toFloat(),((z-pose.z)/unit).toFloat())
                inverse?.transform(p);return p
            }
            for(c in trafficContacts.filter{it.civilian&&CivilianFleet.isMiner(it.modelIndex)&&it.modelIndex==CivilianFleet.MINER_T3&&it.distance(pose)<18_000.0}){
                val ship=AltairTraffic.ship(true,c.modelIndex,c.faction)
                val centre=AltairTraffic.centre(true,c.modelIndex,c.faction)
                val p=position(c.position.x,c.position.y,c.position.z)
                val transform=Matrix4().translate(p)
                if(inverse!=null)transform.rotate(inverse)
                val scale=ShipScale.visualScale(ship)
                transform.rotate(c.rotation()).scale(scale,scale,scale).translate(-centre.x,-centre.y,-centre.z)
                val rock=if(c.phase==TrafficPhase.MINING)asteroids.firstOrNull{it.id==c.mineId} else null
                val bound=if(rock!=null)position(rock.x,rock.y,rock.z) else p
                if(!cam.frustum.sphereInFrustum(p.cpy().lerp(bound,.5f),p.dst(bound)*.5f+1500f/unit))continue
                val elapsed=if(rock!=null)c.miningElapsed else -1.0
                drawNpcMiningWing(cam,ship,transform,c.id,elapsed,c.droneStopElapsed,rock,local)
            }
            val beams=if(!effects)emptyList() else trafficContacts.filter{it.miningActive&&it.distance(pose)<45_000.0}.flatMap{c->
                val rock=asteroids.firstOrNull{it.id==c.mineId&&!it.depleted}?:return@flatMap emptyList<Pair<Vector3,Vector3>>()
                val ship=AltairTraffic.ship(c.civilian,c.modelIndex,c.faction)
                val centre=AltairTraffic.centre(c.civilian,c.modelIndex,c.faction)
                val p=position(c.position.x,c.position.y,c.position.z)
                val transform=Matrix4().translate(p)
                if(inverse!=null)transform.rotate(inverse)
                val scale=ShipScale.visualScale(ship)
                transform.rotate(c.rotation()).scale(scale,scale,scale).translate(-centre.x,-centre.y,-centre.z)
                val target=position(rock.x,rock.y,rock.z)
                if(!cam.frustum.sphereInFrustum(p.cpy().lerp(target,.5f),p.dst(target)*.5f+rock.radiusMetres/unit))return@flatMap emptyList<Pair<Vector3,Vector3>>()
                ship.miningHeads.map{head->
                    val origin=head.cpy().mul(transform)
                    val normal=origin.cpy().sub(target).nor()
                    val worldNormal=normal.cpy()
                    if(local)pose.rotation().transform(worldNormal)
                    worldNormal.rotate(Vector3.Y,-rock.id*37f).rotate(Vector3.X,-rock.id*19f)
                    val surface=target.cpy().mulAdd(normal,(rock.radiusMetres*AsteroidModel.radial(worldNormal,rock.id)+2f)/unit)
                    origin to surface
                }
            }
            if(beams.isNotEmpty()){
                val fx=combatVisuals?:CombatVisuals().also{combatVisuals=it}
                fx.drawIndustrialBeams(cam,beams,miningClock)
            }
        }
        if(!effects)return
        val drones=miningDrones
        val scouts=scoutDrones
        val services=repairFlights
        if(drones.isEmpty()&&scouts.isEmpty()&&fighterFlights.isEmpty()&&services.isEmpty()&&fighterShots.isEmpty())return
        val unit=ShipScale.sceneMetresPerUnit
        val attitude=pose.rotation()
        fun transform(d:com.astraquor.game.model.MiningDroneSnapshot):Matrix4{
            val p=Vector3(d.x,d.y,d.z).scl(1f/unit)
            val dir=Vector3(d.dx,d.dy,d.dz)
            if(!local){attitude.transform(p);attitude.transform(dir)}
            return Matrix4().translate(p).rotate(com.badlogic.gdx.math.Quaternion().setFromCross(Vector3.Z,dir.nor())).scale(1f/unit,1f/unit,1f/unit)
        }
        modelBatch.begin(cam)
        var offset=0
        for(d in drones)if(!d.drilling)offset=droneJets(serviceTransform(d,DroneGeometry.mining,cam,local),DroneGeometry.mining,if(d.launching)1f else .76f,miningClock+d.id,offset)
        for(scout in scouts)offset=droneJets(serviceTransform(scout,DroneGeometry.scout,cam,local),DroneGeometry.scout,if(scout.launching)1f else .88f,miningClock,offset)
        for(f in fighterFlights)offset=droneJets(fighterTransform(f,cam,local),if(f.kind==com.astraquor.game.model.FighterWing.Kind.LIGHT)FighterGeometry.light else FighterGeometry.heavy,if(f.flight.launching)1.5f else .85f,miningClock+f.flight.id,offset)
        for(snapshot in services){
            val d=snapshot.flight
            offset=droneJets(serviceTransform(d,DroneGeometry.repair,cam,local),DroneGeometry.repair,if(d.drilling).38f else 1.8f,miningClock+d.id,offset)
        }
        modelBatch.end()
        if(fighterShots.isNotEmpty()||fighterFlights.isNotEmpty()){
            val fx=combatVisuals?:CombatVisuals().also{combatVisuals=it}
            fx.drawFighterWing(cam,pose,local,fighterFlights,fighterShots,miningClock)
        }
        if(services.isNotEmpty()){
            val fx=combatVisuals?:CombatVisuals().also{combatVisuals=it}
            fx.drawRepairCrew(cam,pose,local,services,miningClock)
        }
        val drilling=drillingScratch;drilling.clear()
        for(drone in drones)if(drone.drilling)drilling.add(drone)
        if(drilling.isNotEmpty()){
            val fx=combatVisuals?:CombatVisuals().also{combatVisuals=it}
            fx.drawMining(cam,pose,local,drilling,asteroids.firstOrNull{it.id==miningTargetId},miningClock)
        }
    }
    private fun drawCargoTeleport(cam:PerspectiveCamera,local:Boolean){
        val events=cargoTeleports
        if(!effects||!trafficActive||events.isEmpty())return
        val fx=combatVisuals?:CombatVisuals().also{combatVisuals=it}
        fx.drawCargoTeleports(cam,pose,local,GalaxyCatalog.get(sector).id,events)
    }
    private fun tintShield(hull:ModelInstance){
        val data=telemetry
        val rgb=data.shieldRgb
        val gain=if(data.shield>0&&!playerDestroyed)1f else .075f
        val r=((rgb shr 16) and 255)/255f*gain
        val g=((rgb shr 8) and 255)/255f*gain
        val b=(rgb and 255)/255f*gain
        for(material in hull.materials)if(material.id.endsWith("ARKON_SHIELD")){
            (material.get(ColorAttribute.Diffuse) as? ColorAttribute)?.color?.set(r,g,b,1f)
            (material.get(ColorAttribute.Emissive) as? ColorAttribute)?.color?.set(r,g,b,1f)
        }
    }
    private fun drawShieldField(cam:PerspectiveCamera,local:Boolean){
        if(!effects||playerDestroyed||shieldVisual.alpha<=.001f)return
        val fx=combatVisuals?:CombatVisuals().also{combatVisuals=it}
        fx.drawShieldField(cam,pose,local,telemetry.shieldRgb,shieldVisual)
    }
    private fun drawCombatPulses(cam:PerspectiveCamera,local:Boolean){
        if(!effects||(combatPulses.isEmpty()&&combatImpacts.isEmpty()))return
        val fx=combatVisuals?:CombatVisuals().also{combatVisuals=it}
        fx.draw(cam,pose,local,combatTargets,combatPulses,combatImpacts,trafficContacts,telemetry.shieldRgb)
    }
    private fun playerScorchMask():Texture?{
        val marks=hullDamage
        if(!effects||marks.isEmpty()){scorchTexture?.update(emptyList());return null}
        return (scorchTexture?:HullScorchTexture().also{scorchTexture=it}).update(marks)
    }
    private fun drawHullDamage(cam:PerspectiveCamera,local:Boolean){
        val marks=hullDamage
        if(!effects||marks.isEmpty())return
        val fx=combatVisuals?:CombatVisuals().also{combatVisuals=it}
        fx.drawHullDamage(cam,pose,local,marks,turretLoadout,miningClock)
    }
    private fun renderBridge(w:Float,h:Float){
        val cockpit=bridge?:ArkonBridge().also{bridge=it}
        val data=telemetry
        cockpit.update(data)
        val cam=bridgeCamera
        cam.viewportWidth=w;cam.viewportHeight=h;cam.near=.18f;cam.far=max(180f*ShipScale.worldToScene,200000f/ShipScale.sceneMetresPerUnit)
        // Cockpit retains its own fixed lens; the exterior pinch changes
        // only the common exterior projection, including all celestial marks.
        cam.fieldOfView=ArkonBridge.FOV
        cam.position.set(0f,ArkonBridge.HULL_EYE_Y,ArkonBridge.HULL_EYE_Z)
        cameraYaw=ViewLook.approach(cameraYaw,lookYaw,Gdx.graphics.deltaTime)
        cameraPitch=ViewLook.approachHeadPitch(cameraPitch,lookElevation,Gdx.graphics.deltaTime)
        cam.up.set(0f,1f,0f);cam.direction.set(0f,-ArkonBridge.LOOK_DOWN,1f).nor().rotate(Vector3.X,-cameraPitch).rotate(Vector3.Y,-cameraYaw);cam.normalizeUp();cam.update()
        traceCamera(cam,"cockpit")
        projectResourceWaypoint(cam,w,h,true)
        // Star directions remain fixed in space as heading changes. Speed
        // produces a bounded parallax effect, not a claim of sector physics.
        if(inHyperspace){jumpBackground(w,h)}else{
        altairSky.drawNebula(cam,pose.rotation().conjugate(),pose,celestialEventTime)
        skyTravel=((skyTravel+Gdx.graphics.deltaTime.coerceAtMost(.05f)*data.speed*.004f)%35f+35f)%35f
        Gdx.gl.glDisable(GL20.GL_DEPTH_TEST)
        stars.projectionMatrix=Matrix4().setToOrtho2D(0f,0f,w,h)
        stars.begin(ShapeRenderer.ShapeType.Filled)
        val inverse=pose.rotation().conjugate()
        if(visualSystem.id!=0)drawSectorStars(w,h,cam,inverse) else for(i in bridgeStars.indices){
            skyPoint.set(bridgeStars[i])
            skyPoint.z-=skyTravel*.10f
            inverse.transform(skyPoint)
            if(skyPoint.dot(cam.direction)<8f)continue
            altairSky.warpBackgroundStar(skyPoint,cam)
            cam.project(skyPoint,0f,0f,w,h)
            if(skyPoint.z in 0f..1f&&skyPoint.x in 0f..w&&skyPoint.y in 0f..h){
                val bright=i%9==0
                stars.setColor(if(bright).72f else .44f,if(bright).86f else .56f,1f,1f)
                stars.circle(skyPoint.x,skyPoint.y,if(bright)1.65f else .75f,6)
            }
        }
        drawNavigationRefs(w,h,cam,true)
        stars.end()
        altairSky.drawLocalNebula(cam,inverse,pose,celestialEventTime)
        altairSky.draw(cam,inverse,pose,relicVisual,celestialEventTime,cityLights=settledWorlds)
        }
        Gdx.gl.glViewport(0,0,w.toInt(),h.toInt())
        Gdx.gl.glColorMask(true,true,true,true)
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST)
        Gdx.gl.glActiveTexture(GL20.GL_TEXTURE0)
        Gdx.gl.glDisable(GL20.GL_BLEND)
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT)
        if(!inHyperspace){
        planetRings.draw(cam,visualSystem,pose,true)
        altairSky.drawLocalEvents(cam,pose.rotation().conjugate(),pose,celestialEventTime)
        if(visualSystem.stations.isNotEmpty())altairSky.drawStations(cam,pose.rotation().conjugate(),pose,ShipScale.sceneMetresPerUnit,stationSignals)
        }
        // Actual flight hull, mounted turrets and animated launch lids in ship-local coordinates.
        val hull=bridgeHull
        hull?.let{tintShield(it)}
        engineGlow.set(0f,0f,0f,glowPosition,0f)
        modelBatch.begin(cam)
        if(!inHyperspace){renderAsteroids(cam,true);renderMiningDrones(cam,true);renderEnemies(cam,w,h,true)}
        if(hull!=null&&surfaceFailed)modelBatch.render(hull,environment)
        modelBatch.end()
        if(hull!=null&&!surfaceFailed){
            surfaceProvider.scorchMask=playerScorchMask()
            surfaceBatch.begin(cam)
            try{surfaceBatch.render(hull,environment)}
            catch(e:RuntimeException){surfaceFailed=true;Gdx.app.error("Vektar","Surface shader fallback",e)}
            finally{surfaceBatch.end();surfaceProvider.scorchMask=null}
            if(surfaceFailed){modelBatch.begin(cam);modelBatch.render(hull,environment);modelBatch.end()}
        }
        if(hull!=null){
            renderPlayerTurrets(cam,hull.transform)
            renderLaunchLids(cam,hull.transform)
        }
        if(!inHyperspace){
        if(data.battle||missileFlights.isNotEmpty()||missileLaunchFx.isNotEmpty()||missileExplosions.isNotEmpty())renderMissiles(cam,true)
        drawShieldField(cam,true)
        if(data.battle||combatImpacts.isNotEmpty()||combatPulses.isNotEmpty())drawCombatPulses(cam,true)
        drawHullDamage(cam,true)
        drawShipExplosions(cam,true)
        drawCargoTeleport(cam,true)
        drawMiningEffects(cam,true)
        altairSky.drawNebulaForeground()
        drawCruiseTunnel(cam,true)
        }
        jumpExit(cam,hull?.transform)
        // Interior has its own meter-like scale but shares exterior lens and look direction.
        // Depth-only clear ensures the physical window frame and crew occlude the exterior.
        val inside=bridgeInteriorCamera
        inside.viewportWidth=w;inside.viewportHeight=h;inside.near=.12f;inside.far=30f
        inside.fieldOfView=cam.fieldOfView
        inside.position.set(0f,ArkonBridge.EYE_Y,ArkonBridge.EYE_Z)
        inside.direction.set(cam.direction);inside.up.set(cam.up);inside.update()
        Gdx.gl.glDepthMask(true);Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDisable(GL20.GL_BLEND);Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT)
        modelBatch.begin(inside);modelBatch.render(cockpit.instance,bridgeEnvironment);modelBatch.end()
    }
    private fun renderDeckGallery(w:Float,h:Float,f:DeckGallery.Frame){
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glClearColor(.005f,.009f,.018f,1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
        val r=f.craft.radius
        val sample=if(f.testing)FleetTrialPath.sample(f.seconds) else null
        val position=if(sample==null)Vector3() else Vector3(sample.x*r,sample.y*r,sample.z*r)
        val yaw=if(f.testing).6f+f.seconds/FleetTrialPath.DURATION*6.283185f else f.yaw
        val pitch=if(f.testing).38f else f.pitch
        val distance=r*3.1f/f.zoom
        camera.viewportWidth=w;camera.viewportHeight=h;camera.far=r*100f;camera.fieldOfView=46f
        camera.position.set(position).add(sin(yaw)*cos(pitch)*distance,sin(pitch)*distance,cos(yaw)*cos(pitch)*distance)
        camera.up.set(0f,1f,0f);camera.lookAt(position);camera.update()
        drawTrialSpace(w,h,r)
        if(!f.craft.ready)return
        val model=when(f.craft){
            DeckGallery.Craft.MINER->miningDroneModel?:MiningDroneModel.create(droneTexture()).also{miningDroneModel=it}
            DeckGallery.Craft.SCOUT->scoutModel?:ScoutDroneModel.create(droneTexture()).also{scoutModel=it}
            DeckGallery.Craft.REPAIR->repairModel?:FighterMaterials.create(DroneGeometry.repair,repairGrain?:FighterMaterials.texture().also{repairGrain=it}).also{repairModel=it}
            DeckGallery.Craft.LIGHT,DeckGallery.Craft.HEAVY->fighterModels.getOrPut(f.craft){
                val grain=fighterGrain?:FighterMaterials.texture().also{fighterGrain=it}
                FighterMaterials.create(if(f.craft==DeckGallery.Craft.LIGHT)FighterGeometry.light else FighterGeometry.heavy,grain)
            }
        }
        val instance=galleryInstances.getOrPut(f.craft){ModelInstance(model)}
        instance.transform.idt().translate(position)
        if(sample!=null)instance.transform.rotate(0f,1f,0f,sample.yaw).rotate(1f,0f,0f,sample.pitch).rotate(0f,0f,1f,sample.roll)
        engineGlow.set(0f,0f,0f,position,0f)
        Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
        Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
        Gdx.gl.glClear(GL20.GL_DEPTH_BUFFER_BIT)
        modelBatch.begin(camera)
        modelBatch.render(instance,droneLight)
        modelBatch.end()
        if(effects){
            val ship=when(f.craft){
                DeckGallery.Craft.MINER->DroneGeometry.mining
                DeckGallery.Craft.SCOUT->DroneGeometry.scout
                DeckGallery.Craft.LIGHT->FighterGeometry.light
                DeckGallery.Craft.HEAVY->FighterGeometry.heavy
                DeckGallery.Craft.REPAIR->DroneGeometry.repair
            }
            val power=if(sample==null).18f else sample.speed.coerceIn(0,900)/900f
            modelBatch.begin(camera)
            droneJets(instance.transform,ship,power,if(f.testing)f.seconds else 0f,0)
            modelBatch.end()
        }
    }
    @Volatile var menuOnly=true
    @Volatile var flightFrameRequest=0
    @Volatile var jumpRequest=-1
    @Volatile var jumpEnteredRequest=-1
    @Volatile var jumpExitedRequest=-1
    @Volatile var jumpDestinationReadyRequest=-1
    @Volatile var jumpPhase=""
    private var jumpPreparedDestination=-1
    private var activeJumpRequest=-1
    private var jumpTransit:HyperspaceTransit?=null
    private var hyperspace:HyperspaceVisual?=null
    private var exitPlasma:HyperspaceExitParticles?=null
    private val inHyperspace get()=jumpTransit?.phase==HyperspaceTransit.Phase.TUNNEL
    private fun jumpBackground(w:Float,h:Float,cam:PerspectiveCamera?=null){
        val transit=jumpTransit?:return
        val visual=hyperspace?:HyperspaceVisual().also{hyperspace=it}
        // The dark vanishing opening lies ahead of the actual bow. It
        // shifts with the tracking camera, rather than locking to the screen.
        val ahead=if(cam!=null){
            val p=pose.rotation().transform(Vector3(0f,0f,ArkonM7.ship.radius*5.2f))
            cam.project(p,0f,0f,w,h)
        }else null
        val x=if(ahead!=null)(ahead.x/w*2f-1f).coerceIn(-.78f,.78f)else 0f
        val y=if(ahead!=null)(ahead.y/h*2f-1f+.12f).coerceIn(-.30f,.46f)else .12f
        visual.draw(w,h,transit.seconds,originX=x,originY=y)
    }
    private fun drawJumpPortal(w:Float,h:Float,cam:PerspectiveCamera){
        val transit=jumpTransit?:return
        // A stationary portal in front of the bow grows as the ship accelerates.
        // The render pose travels through the origin sector, not the destination.
        if(transit.phase==HyperspaceTransit.Phase.EXIT){
            val t=(transit.phaseSeconds/.55f).coerceIn(0f,1f)
            if(t<1f){
                val centre=cam.project(Vector3(),0f,0f,w,h)
                val visual=hyperspace?:HyperspaceVisual().also{hyperspace=it}
                visual.draw(w,h,transit.seconds,exit=t,originX=centre.x/w*2f-1f,originY=centre.y/h*2f-1f,
                    portalRadius=1.25f*(1f-t)+.15f,portalStrength=(1f-t)*(1f-t))
            }
            return
        }
        if(!transit.departing)return
        val radius=ArkonM7.ship.radius
        val distance=radius*(10f-9.5f*transit.travel)
        val centre=pose.rotation().transform(Vector3(0f,0f,distance))
        val edge=centre.cpy().mulAdd(cam.direction.cpy().crs(cam.up).nor(),radius*2.7f)
        cam.project(centre,0f,0f,w,h);cam.project(edge,0f,0f,w,h)
        val x=(centre.x/w*2f-1f).coerceIn(-.8f,.8f)
        val y=(centre.y/h*2f-1f).coerceIn(-.7f,.7f)
        val normalRadius=(kotlin.math.abs(edge.x-centre.x)/h*2f).coerceAtLeast(.025f)
        val opening=(.06f+.94f*transit.charge*transit.charge)
        val engulf=(transit.entry-.62f).coerceAtLeast(0f)/.38f
        val size=normalRadius*opening+engulf*engulf*4.5f
        val visual=hyperspace?:HyperspaceVisual().also{hyperspace=it}
        visual.draw(w,h,transit.seconds,originX=x,originY=y,portalRadius=size,portalStrength=(transit.charge*2.4f).coerceIn(0f,1f))
    }
    private fun jumpExit(cam:PerspectiveCamera,transform:Matrix4?){
        val transit=jumpTransit?:return
        if(transit.phase==HyperspaceTransit.Phase.EXIT&&transform!=null){
            val plasma=exitPlasma?:HyperspaceExitParticles().also{exitPlasma=it}
            plasma.draw(cam,transform,transit.exit)
        }
    }
    private fun drawLoadingTunnel(w:Float,h:Float){
        if(!inHyperspace)return
        Gdx.gl.glViewport(0,0,w.toInt(),h.toInt());Gdx.gl.glDepthMask(true)
        Gdx.gl.glClearColor(.025f,.055f,.13f,1f);Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
        // Even when the destination still needs fleet/VBO preparation,
        // the already available player hull stays in the tracking shot.
        updateSunlight(false,false)
        renderVektar(w,h,loadingOnly=true)
    }
    @Volatile var flightFrameReady=0
    private var frameReportAt=0L
    private var framePeak=0.0
    private var frameSlow=0
    private var frameCount=0
    private var timedJumpNs=0L
    private val jumpStageTimes=linkedMapOf<String,Double>()
    private inline fun <T> jumpStage(name:String,work:()->T):T{
        if(!com.astraquor.game.MemoryDiagnostics.active)return work()
        val jump=com.astraquor.game.MemoryDiagnostics.jumpSnapshot
        if(jump==null||jump.to!=sector||jump.firstFrameMs!=null)return work()
        if(timedJumpNs!=jump.startedNs){timedJumpNs=jump.startedNs;jumpStageTimes.clear()}
        val start=System.nanoTime()
        try{return work()}finally{
            jumpStageTimes[name]=(jumpStageTimes[name]?:0.0)+(System.nanoTime()-start)/1_000_000.0
        }
    }
    private fun reportJumpFrame(){
        if(!com.astraquor.game.MemoryDiagnostics.active)return
        val jump=com.astraquor.game.MemoryDiagnostics.jumpSnapshot?:return
        if(jump.to==sector&&jump.firstFrameMs==null){
            com.astraquor.game.MemoryDiagnostics.jumpSnapshot=jump.copy(firstFrameMs=(System.nanoTime()-jump.startedNs)/1_000_000.0,renderStages=if(timedJumpNs==jump.startedNs)jumpStageTimes.toMap() else emptyMap())
        }
    }
    private fun reportFrameTiming(){
        if(!com.astraquor.game.MemoryDiagnostics.active){frameReportAt=0L;framePeak=0.0;frameSlow=0;frameCount=0;return}
        val ms=Gdx.graphics.deltaTime.toDouble()*1000.0
        if(!ms.isFinite())return
        framePeak=maxOf(framePeak,ms);frameCount++
        if(ms>33.333)frameSlow++
        val now=android.os.SystemClock.elapsedRealtime()
        if(now-frameReportAt<2000L)return
        frameReportAt=now
        com.astraquor.game.MemoryDiagnostics.frameSnapshot=com.astraquor.game.MemoryDiagnostics.FrameSnapshot(
            Gdx.graphics.framesPerSecond,ms,lastRenderMs,lastPrepareMs,lastSceneMs,lastCompositeMs,framePeak,frameSlow,frameCount,sector)
        framePeak=0.0;frameSlow=0;frameCount=0
    }
    private var lastRenderMs=0.0
    private var lastPrepareMs=0.0
    private var lastSceneMs=0.0
    private var lastCompositeMs=0.0
    private fun traceCamera(cam:PerspectiveCamera,kind:String){
        if(!CameraDiagnostics.enabled)return
        val raw=targetPose
        val frame=framePose
        fun vec(v:Vector3)=listOf(v.x,v.y,v.z)
        fun sample(p:com.astraquor.game.model.FlightMotion.Pose)=listOf(p.x,p.y,p.z,p.qx,p.qy,p.qz,p.qw,p.heading,p.pitch,p.roll,p.speed,p.thrust)
        CameraDiagnostics.record(org.json.JSONObject().apply{
            put("timeNs",System.nanoTime());put("mode",kind);put("sector",sector)
            put("dt",Gdx.graphics.deltaTime.toDouble());put("fps",Gdx.graphics.framesPerSecond)
            put("renderMs",lastRenderMs);put("prepareMs",lastPrepareMs);put("sceneMs",lastSceneMs);put("compositeMs",lastCompositeMs)
            put("trafficCount",trafficContacts.size);put("combatCount",combatTargets.size);put("pulseCount",combatPulses.size);put("missileCount",missileFlights.size)
            put("rawPose",org.json.JSONArray(sample(raw)));put("framePose",org.json.JSONArray(sample(frame)))
            put("position",org.json.JSONArray(vec(cam.position)));put("direction",org.json.JSONArray(vec(cam.direction)));put("up",org.json.JSONArray(vec(cam.up)))
            put("look",org.json.JSONArray(listOf(lookYaw,lookElevation,lookZoom)))
            put("orbit",org.json.JSONArray(listOf(externalYaw,externalElevation,externalDistanceFactor,externalOpticalZoom)))
            put("follow",org.json.JSONArray(listOf(externalHeading,externalFollowPitch)))
            val targetAngles=com.astraquor.game.model.FlightAttitude.angles(frame.rotation(),frame.heading.toFloat())
            put("followTarget",org.json.JSONArray(listOf(targetAngles.heading,targetAngles.pitch)))
            put("followError",org.json.JSONArray(listOf(
                externalHeading?.let{ViewLook.wrap(targetAngles.heading-it)},
                externalFollowPitch?.let{targetAngles.pitch-it})))
            put("turning",hullTurning);put("pitching",hullPitching);put("fov",cam.fieldOfView.toDouble())
        }.toString())
    }
    private fun renderCelestialTrial(w:Float,h:Float,f:CelestialTrial.Frame){
        altairSky.selectSector(f.sector)
        Gdx.gl.glColorMask(true,true,true,true);Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST)
        Gdx.gl.glViewport(0,0,w.toInt(),h.toInt());Gdx.gl.glDepthMask(true)
        Gdx.gl.glClearColor(.005f,.009f,.018f,1f);Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
        camera.viewportWidth=w;camera.viewportHeight=h;camera.fieldOfView=53f;camera.near=.5f;camera.far=250f
        camera.position.setZero();camera.up.set(Vector3.Y)
        val delta=f.focus-com.astraquor.game.model.TrafficPoint(f.pose.x,f.pose.y,f.pose.z)
        camera.direction.set(delta.x.toFloat(),delta.y.toFloat(),delta.z.toFloat()).nor()
        if(kotlin.math.abs(camera.direction.y)>.98f)camera.up.set(Vector3.Z)
        camera.normalizeUp();camera.update()
        altairSky.drawNebula(camera,null,f.pose,f.time)
        drawTrialSpace(w,h,100f,true)
        if(f.nebula!=null||f.mode==CelestialTrial.Mode.REMNANT)altairSky.drawLocalNebula(camera,null,f.pose,f.time,f.nebula)
        f.quasar?.let{altairSky.drawQuasarPreview(camera,it,f.time)}
        f.pulsar?.let{altairSky.drawPulsarPreview(camera,it,f.time)}
        altairSky.draw(camera,null,f.pose,null,f.time,f.cometKind,f.cometCount)
        if(f.nebula!=null||f.mode==CelestialTrial.Mode.REMNANT)altairSky.drawNebulaForeground()
    }
    override fun render(){
        FlightCrashReport.renderStage="frame start"
        val started=System.nanoTime()
        val request=flightFrameRequest
        val w=Gdx.graphics.width.toFloat();val h=Gdx.graphics.height.toFloat()
        if(w<=0||h<=0)return
        celestialTrial.advance(Gdx.graphics.deltaTime)?.let{celestialTrialRendered=true;dustVisible=false;renderCelestialTrial(w,h,it);return}
        if(celestialTrialRendered){celestialTrialRendered=false;altairSky.selectSector(visualSystem.name)}
        deckGallery.advance(Gdx.graphics.deltaTime)?.let{dustVisible=false;updateSunlight(false,false);renderDeckGallery(w,h,it);return}
        val trial=fleetTrial.advance(Gdx.graphics.deltaTime)
        if(menuOnly&&trial==null){
            frameSector=null;dustVisible=false
            Gdx.gl.glClearColor(.02f,.035f,.055f,1f)
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
            return
        }
        if(activeJumpRequest!=request){
            activeJumpRequest=request
            jumpTransit=if(jumpRequest==request)HyperspaceTransit() else null
            jumpPhase=jumpTransit?.phase?.name?:""
        }
        val transit=jumpTransit
        // Source warmup and destination warmup are separate barriers even
        // though the UI retains the same jump request throughout.
        if(transit!=null&&jumpDestinationReadyRequest==request&&jumpPreparedDestination!=request){
            jumpPreparedDestination=request
            preparedFlightRequest=-1;warmupRequest=-1
        }
        if(transit?.phase==HyperspaceTransit.Phase.TUNNEL&&jumpDestinationReadyRequest!=request){
            jumpEnteredRequest=request
            transit.advance(Gdx.graphics.deltaTime,false)
            drawLoadingTunnel(w,h);return
        }
        reportFrameTiming()
        val fxDt=Gdx.graphics.deltaTime.coerceIn(0f,.05f)
        val target=poseTimeline.sample(sector,System.nanoTime())?:targetPose
        shieldVisual=shieldField.update(telemetry.shield,telemetry.maxShield,fxDt,frameSector!=sector||trial!=null,if(trial==null)solarShieldStress else 0f)
        if(frameSector!=sector){frameSector=sector;framePose=target;externalHeading=null;externalFollowPitch=null;externalHorizon.reset()}
        else framePose=target
        if(trial==null&&transit?.departing==true){
            val offset=target.rotation().transform(Vector3(0f,0f,ArkonM7.ship.radius*9.5f*transit.travel)).scl(ShipScale.sceneMetresPerUnit)
            framePose=target.copy(x=target.x+offset.x,y=target.y+offset.y,z=target.z+offset.z)
        }
        if(trial==null&&effects&&!playerDestroyed){
            if(!dustVisible||frameSector!=dustSector){flightDust.reset();dustSector=frameSector}
            dustVisible=true
            flightDust.advance(framePose,fxDt,ArkonM7.ship.radius*ShipScale.sceneMetresPerUnit)
        }else dustVisible=false
        miningClock=(miningClock+fxDt)%1000f
        val fxGoal=if(trial==null&&effects&&!telemetry.battle)cruiseIntensity.coerceIn(0f,1f) else 0f
        cruiseVisual+=(fxGoal-cruiseVisual)*(1f-kotlin.math.exp(-5f*fxDt))
        if(cruiseVisual<.005f)cruiseVisual=0f
        val wormGoal=if(trial==null&&effects&&!telemetry.battle)wormholeIntensity.coerceIn(0f,1f) else 0f
        wormholeVisual+=(wormGoal-wormholeVisual)*(1f-kotlin.math.exp(-8f*fxDt))
        if(wormholeVisual<.005f)wormholeVisual=0f
        cruiseTime=(cruiseTime+fxDt*(.5f+maxOf(cruiseVisual,wormholeVisual)*3f))%1000f
        if(trial!=null){resourceMark=null;asteroidMarks=emptyList()}
        if(trial==null){
            FlightCrashReport.renderStage="sector sky and asteroids"
            val name=sector
            jumpStage("sector_cleanup"){selectSky(GalaxyCatalog.get(name))}
            jumpStage("sky_select"){altairSky.selectSector(name)}
            if(inHyperspace)altairSky.advanceJumpLoading()
            if(transit!=null){
                val was=transit.phase
                val ready=preparedFlightRequest==request&&(transit.departing||jumpDestinationReadyRequest==request&&altairSky.jumpBaseReady)
                transit.advance(Gdx.graphics.deltaTime,ready)
                jumpPhase=transit.phase.name
                if(was!=transit.phase&&transit.phase==HyperspaceTransit.Phase.TUNNEL){
                    jumpEnteredRequest=request
                    drawLoadingTunnel(w,h);return
                }
                if(was==HyperspaceTransit.Phase.TUNNEL&&transit.phase==HyperspaceTransit.Phase.EXIT){
                    jumpExitedRequest=request
                    // Restore the player's own camera on the first destination
                    // frame; the residual particles continue independently.
                    externalYaw=lookYaw;externalElevation=lookElevation
                    externalOpticalZoom=lookZoom.coerceIn(.45f,1.65f)
                    externalDistanceFactor=if(closeCombatView)2.70f else 3.10f
                }
            }
            jumpStage("asteroid_prepare"){prepareAsteroids()}
            FlightCrashReport.renderStage="cargo preparation"
            jumpStage("cargo_prepare"){prepareCargo(forceModel=preparedFlightRequest!=request)}
            frameWrecks=wreckContacts.filter{wreck->shipExplosions.none{it.retainHull&&kotlin.math.abs(it.x-wreck.position.x)<1.0&&kotlin.math.abs(it.y-wreck.position.y)<1.0&&kotlin.math.abs(it.z-wreck.position.z)<1.0}}
            wreckVisuals.prepare(frameWrecks,pose)
            FlightCrashReport.renderStage="ship and weapon preparation"
            if(warmupRequest!=request){warmupRequest=request;preparedFrames=0}
            val initial=preparedFlightRequest!=request
            val ready=jumpStage("fleet_prepare"){prepareFlightModels(initial)}
            if(initial&&!ready){drawLoadingTunnel(w,h);return}
            if(initial){
                FlightCrashReport.renderStage="GPU warmup"
                if(!jumpStage("gpu_warmup"){warmFlightGpu(w.toInt(),h.toInt())}){drawLoadingTunnel(w,h);return}
                preparedFlightRequest=request
            }else if(ready&&!telemetry.battle&&lastRenderMs<25.0){
                FlightCrashReport.renderStage="neighbour station warmup"
                if(!warmBackgroundGpu(w.toInt(),h.toInt())&&!altairSky.warmNeighbourStation()){
                    FlightCrashReport.renderStage="neighbour fleet warmup"
                    warmNeighbourFleet()
                    warmNeighbourRock()
                }
            }
        }
        val isShip=trial!=null||mode==1||jumpTransit?.cinematic==true
        updateSunlight(trial==null,!isShip)
        val glow=if(isShip&&(trial!=null||effects))glowPass else null
        Gdx.gl.glColorMask(true,true,true,true)
        Gdx.gl.glDisable(GL20.GL_SCISSOR_TEST)
        Gdx.gl.glViewport(0,0,w.toInt(),h.toInt())
        val offscreen=glow?.begin(w.toInt(),h.toInt())==true
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glClearColor(.005f,.009f,.018f,1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
        val sceneStarted=System.nanoTime()
        lastPrepareMs=(sceneStarted-started)/1_000_000.0
        if(isShip){
            // Publish a complete snapshot once per combat frame, never an interim empty list.
            if(trial!=null){targetMarks=emptyList();celestialMarks=emptyList();cargoMarks=emptyList();wreckMarks=emptyList()}
            FlightCrashReport.renderStage="external flight rendering"
            try{jumpStage("external_render"){renderVektar(w,h,trial,sceneTarget=if(offscreen)glow else null)}}
            finally{
                val sceneEnded=System.nanoTime()
                lastSceneMs=(sceneEnded-sceneStarted)/1_000_000.0
                if(offscreen)glow?.end(w.toInt(),h.toInt(),trial==null||trial.faction==1,trial?.faction==2,trial?.faction==3)
                val ended=System.nanoTime()
                lastCompositeMs=(ended-sceneEnded)/1_000_000.0;lastRenderMs=(ended-started)/1_000_000.0
            }
            if(trial==null&&jumpTransit?.cinematic!=true){reportJumpFrame();if(++preparedFrames>=2)flightFrameReady=request}
            return
        }
        FlightCrashReport.renderStage="bridge rendering"
        jumpStage("bridge_render"){renderBridge(w,h)}
        val ended=System.nanoTime()
        lastSceneMs=(ended-sceneStarted)/1_000_000.0;lastCompositeMs=0.0;lastRenderMs=(ended-started)/1_000_000.0
        if(jumpTransit?.cinematic!=true){reportJumpFrame();if(++preparedFrames>=2)flightFrameReady=request}
    }
    override fun dispose(){
        cargoInstances.clear();cargoModel?.dispose();cargoModel=null;cargoModelFailed=false;frameCargo.clear();nearCargo.clear();nearCargoIds.clear();drillingScratch.clear();cargoContacts=emptyList();cargoMarks=emptyList();cargoTeleports=emptyList();wreckVisuals.dispose();frameWrecks=emptyList();wreckContacts=emptyList();wreckMarks=emptyList()
        trafficInstances.clear();npcExhausts.clear();trafficContacts=emptyList()
        bridgeHull=null
        warmedMeshes.clear();models.values.forEach{it.dispose()};models.clear()
        pirateBaseModel?.dispose();pirateBaseModel=null;pirateBaseInstance=null
        asteroidModels.values.forEach{it.dispose()};asteroidModels.clear();asteroidInstances.clear();asteroidNear.clear()
        warmRocks.values.forEach{it.dispose()};warmRocks.clear();neighbourAsteroids=emptyMap()
        asteroidMaterials.values.forEach{it.dispose()};asteroidMaterials.clear()
        galleryInstances.clear()
        repairInstances.clear();repairModel?.dispose();repairModel=null
        repairGrain?.dispose();repairGrain=null
        flightFighterInstances.clear()
        fighterModels.values.forEach{it.dispose()};fighterModels.clear()
        fighterGrain?.dispose();fighterGrain=null
        dronePlumes.clear();dronePlume?.dispose();dronePlume=null
        droneGrain?.dispose();droneGrain=null
        scoutModel?.dispose();scoutModel=null;scoutInstances.clear()
        miningDroneModel?.dispose();miningDroneModel=null;miningDroneInstances.clear();npcMiningDroneInstances.clear()
        metalTexture?.dispose();metalTexture=null
        civilianVektarTexture?.dispose();civilianVektarTexture=null
        civilianSiranTexture?.dispose();civilianSiranTexture=null
        civilianTargonTexture?.dispose();civilianTargonTexture=null
        civilianEliorTexture?.dispose();civilianEliorTexture=null
        siranArtTexture?.dispose();siranArtTexture=null
        targonArtTexture?.dispose();targonArtTexture=null
        eliorArtTexture?.dispose();eliorArtTexture=null
        arkonArtTexture?.dispose();arkonArtTexture=null
        expeditionTexture?.dispose();expeditionTexture=null
        exhausts=emptyList();exhaustModels.values.forEach{it.dispose()};exhaustModels.clear()
        bridge?.dispose();bridge=null
        practiceModels.values.forEach{it.dispose()};practiceModels.clear();practiceTargets.clear();targetMarks=emptyList();celestialMarks=emptyList()
        weaponModels.values.forEach{(h,b)->h.dispose();b.dispose()};weaponModels.clear();weaponInstances.clear()
        lidModel?.dispose();lidModel=null;lidInstances.clear()
        blankLidModel?.dispose();blankLidModel=null;blankLidInstances.clear()
        missileRenderPool.clear();missileModel?.dispose();missileModel=null
        combatVisuals?.dispose();combatVisuals=null
        scorchTexture?.dispose();scorchTexture=null
        modelBatch.dispose();surfaceBatch.dispose();glowPass?.dispose();cruiseTunnel?.dispose();hyperspace?.dispose();exitPlasma?.dispose();stars.dispose();altairSky.dispose();planetRings.dispose()
    }
}



