package com.astraquor.game.render

import com.astraquor.game.model.*
import kotlin.math.*

/** A read-only observation camera over the actual production event timelines.
 * Neither the campaign position nor the saved clock is changed. */
internal class CelestialTrial{
    enum class Mode(val label:String){COMET("Комета"),RAIN("Метеорный дождь"),IMPACT("Падение астероида"),SOLAR("Солнечная вспышка"),PLANET("Планеты"),WEATHER("Погода"),NEBULA("Туманность"),QUASAR("Квазар"),PULSAR("Пульсар"),REMNANT("Сверхновая"),BINARY("Двойные звёзды")}
    data class Frame(val mode:Mode,val time:Double,val elapsed:Double,val duration:Double,
        val pose:FlightMotion.Pose,val focus:TrafficPoint,val title:String,val status:String,val paused:Boolean,
        val cometKind:CelestialEvents.CometKind?=null,val cometCount:Int?=null,val nebula:CosmicRegions.Nebula?=null,val quasar:CosmicRegions.Quasar?=null,val pulsar:CosmicRegions.Pulsar?=null,val sector:String="Альтаир-7")
    private val system=GalaxyCatalog.systems.first()
    private val planets=system.objects.filter{!it.kind.stellar}
    private val timeline=CelestialEvents.Timeline()
    private data class Clip(val start:Double,val duration:Double,val target:GalaxyBody?=null,val normal:TrafficPoint=TrafficPoint(0.0,0.0,1.0))
    private val clips=mutableMapOf<Mode,Clip>()
    private var active=false
    private var mode=Mode.COMET
    private var elapsed=0.0
    private var solarDose=0
    private var paused=false
    private var planetIndex=0
    private var nebulaIndex=0
    private var quasarIndex=0
    private var pulsarIndex=0
    private var remnantIndex=0
    private var binaryIndex=0
    private val pulsarSystems by lazy{GalaxyCatalog.systems.filter{CosmicRegions.pulsar(it.id)!=null}}
    private val remnantSystems by lazy{GalaxyCatalog.systems.filter{CosmicRegions.remnant(it.id)!=null}}
    private val binarySystems by lazy{GalaxyCatalog.systems.filter{it.type==SystemType.BINARY}}
    private val weatherPlanets=planets.filter{obj->PlanetWeather.profile(system.id,system.objects.indexOf(obj),obj.kind).let{it.storm>0f||it.aurora>0f}}
    private var weatherIndex=weatherPlanets.indexOfFirst{it.kind==CelestialKind.TERRESTRIAL}.coerceAtLeast(0)
    private var rate=1.0
    private var cometEclipse=false
    private var cometKind=CelestialEvents.CometKind.ICE
    private var cometCount=1
    private val eclipse by lazy { timeline.eclipsePreview(system) }
    private fun centre(b:AltairSystem.Body)=TrafficPoint(b.x,b.y,b.z)
    private fun cross(a:TrafficPoint,b:TrafficPoint)=TrafficPoint(a.y*b.z-a.z*b.y,a.z*b.x-a.x*b.z,a.x*b.y-a.y*b.x)
    private fun clip(m:Mode):Clip{
        if(m==Mode.COMET&&cometEclipse)eclipse?.let{return Clip(it.start,it.duration)}
        if(m==Mode.PLANET){
            val obj=planets[planetIndex];val i=system.objects.indexOf(obj)
            val p=PlanetAppearance.profile(system.id,i,obj.kind)
            val weather=PlanetWeather.profile(system.id,i,obj.kind)
            if(obj.kind==CelestialKind.VOLCANIC||obj.kind==CelestialKind.ROCK&&weather.atmosphere>0f)
                return Clip(PlanetGeology.previewStart(p.seed,obj.kind==CelestialKind.ROCK)+.1,28.0)
        }
        return clips.getOrPut(m){
        when(m){
            Mode.COMET->{
                val start=(0..1000).first{timeline.sample(system,it*.25,previewCount=1).comet?.opacity?.let{a->a>.99f}==true}*.25
                Clip(start,24.0)
            }
            Mode.RAIN,Mode.IMPACT->{
                val major=m==Mode.IMPACT
                val start=(0..10000).first{tick->timeline.sample(system,tick*.25).meteors.any{it.major==major&&it.elapsed in .01..1.0&&it.opacity>.01f}}*.25
                val event=timeline.sample(system,start).meteors.first{it.major==major&&it.elapsed in .01..1.0&&it.opacity>.01f}
                Clip(start,if(major)27.0 else 24.0,system.objects.first{it.body==event.body},event.normal)
            }
            Mode.SOLAR->{
                val start=checkNotNull(SolarStorms.nextFlareStart(system)){"Observation system has no normal stellar flare source"}
                Clip(start,55.0)
            }
            Mode.PLANET->Clip(0.0,28.0)
            Mode.WEATHER->Clip(0.0,54.0)
            Mode.NEBULA->Clip(0.0,40.0)
            Mode.QUASAR->Clip(0.0,40.0)
            Mode.PULSAR->Clip(0.0,32.0)
            Mode.REMNANT->Clip(0.0,40.0)
            Mode.BINARY->Clip(0.0,40.0)
        }
    }
    }
    @Synchronized fun start(){cometKind=CelestialEvents.CometKind.ICE;cometCount=1;cometEclipse=false;active=true;mode=Mode.COMET;elapsed=0.0;solarDose=0;paused=false;rate=1.0;planetIndex=0}
    @Synchronized fun stop(){active=false}
    @Synchronized fun select(value:Mode){cometEclipse=false;mode=value;elapsed=0.0;solarDose=0;paused=false}
    @Synchronized fun replay(){elapsed=0.0;solarDose=0;paused=false}
    @Synchronized fun togglePause(){paused=!paused}
    @Synchronized fun toggleSlow(){rate=if(rate==1.0).35 else 1.0}
    @Synchronized fun slow()=rate<1.0
    @Synchronized fun hasCometEclipse()=eclipse!=null
    @Synchronized fun isCometEclipse()=cometEclipse
    @Synchronized fun toggleCometEclipse(){if(mode==Mode.COMET&&eclipse!=null){cometEclipse=!cometEclipse;elapsed=0.0;paused=false}}
    @Synchronized fun nextCometKind(){if(mode==Mode.COMET){val kinds=CelestialEvents.CometKind.values();cometKind=kinds[(cometKind.ordinal+1)%kinds.size]}}
    @Synchronized fun nextCometCount(){if(mode==Mode.COMET)cometCount=cometCount%3+1}
    @Synchronized fun nextNebula(){if(mode==Mode.NEBULA){nebulaIndex=(nebulaIndex+1)%CosmicRegions.Gas.values().size;elapsed=0.0;paused=false}}
    @Synchronized fun nextRemnant(){if(mode==Mode.REMNANT){remnantIndex=(remnantIndex+1)%remnantSystems.size;elapsed=0.0;paused=false}}
    @Synchronized fun nextBinary(){if(mode==Mode.BINARY){binaryIndex=(binaryIndex+1)%binarySystems.size;elapsed=0.0;paused=false}}
    @Synchronized fun nextPulsar(){if(mode==Mode.PULSAR){pulsarIndex=(pulsarIndex+1)%3;elapsed=0.0;paused=false}}
    @Synchronized fun nextQuasar(){if(mode==Mode.QUASAR){quasarIndex=1-quasarIndex;elapsed=0.0;paused=false}}
    @Synchronized fun nextPlanet(){if(mode==Mode.WEATHER){weatherIndex=(weatherIndex+1)%weatherPlanets.size}else{planetIndex=(planetIndex+1)%planets.size;mode=Mode.PLANET};elapsed=0.0;solarDose=0;paused=false}
    @Synchronized fun advance(dt:Float):Frame?{
        if(!active)return null
        if(!paused){
            val step=dt.coerceIn(0f,.1f)*rate
            elapsed+=step
            if(elapsed>clip(mode).duration){elapsed=0.0;solarDose=0}
            else if(mode==Mode.SOLAR){
                // A separate reference point at the inhabited sector centre.
                // The observation camera itself is not a damageable vessel.
                val events=SolarStorms.sample(system,clip(mode).start+elapsed)
                val point=TrafficPoint(0.0,0.0,0.0)
                solarDose+=events.sumOf{SolarStorms.shieldDrain(it.exposure(point),step)}
            }
        }
        return snapshot()
    }
    @Synchronized fun snapshot():Frame?{
        if(!active)return null
        val clip=clip(mode)
        val time=if(mode==Mode.BINARY)BinaryOrbit.period(binarySystems[binaryIndex])*elapsed/clip.duration else clip.start+elapsed
        var observer=TrafficPoint(0.0,0.0,0.0)
        var focus=observer
        var title=mode.label
        var status=""
        var nebula:CosmicRegions.Nebula?=null
        var quasar:CosmicRegions.Quasar?=null
        var pulsar:CosmicRegions.Pulsar?=null
        var sector=system.name
        when(mode){
            Mode.PULSAR->{
                val target=pulsarSystems[pulsarIndex];sector=target.name
                val star=target.objects.first{it.kind.stellar}.body
                val p=CosmicRegions.pulsar(target.id)!!
                focus=centre(star)
                val side=TrafficPoint(-p.bearing.z,0.0,p.bearing.x).unit()
                observer=focus+(side+TrafficPoint(0.0,.26,0.0)).unit()*(star.radius*24.0)
                title="Пульсар · "+target.name
                status="Нейтронная звезда · вращение магнитных полюсов · "+(pulsarIndex+1)+"/3"
            }
            Mode.REMNANT->{
                val target=remnantSystems[remnantIndex];sector=target.name
                val field=CosmicRegions.remnant(target.id)!!
                focus=field.centre
                val angle=elapsed/clip.duration*1.25
                observer=focus+TrafficPoint(cos(angle),.18,sin(angle)).unit()*(field.radius*3.1)
                title="Остаток сверхновой · "+target.name
                status="Разорванная газовая оболочка вокруг звёздного остатка · "+(remnantIndex+1)+"/"+remnantSystems.size
            }
            Mode.BINARY->{
                val target=binarySystems[binaryIndex];sector=target.name
                val stars=BinaryOrbit.at(target,0.0).objects.filter{it.kind.stellar}
                val a=centre(stars[0].body);val b=centre(stars[1].body)
                val axis=(b-a).unit();val side=cross(axis,TrafficPoint(0.0,1.0,0.0)).unit()
                focus=BinaryOrbit.centre(target)?:(a+b)*.5
                // Fixed observation point: apparent motion comes from both stars.
                observer=focus+(side+TrafficPoint(0.0,.75,0.0)).unit()*(a.distance(b)*2.35)
                title="Двойная звезда · "+target.name
                status=stars.joinToString(" + "){it.kind.label}+" · Орбита (ускорено) · "+(binaryIndex+1)+"/"+binarySystems.size
            }
            Mode.QUASAR->{
                quasar=CosmicRegions.previewQuasar(quasarIndex)
                observer=TrafficPoint(0.0,0.0,0.0)
                focus=TrafficPoint(0.0,0.0,100_000.0)
                title=if(quasarIndex==0)"Квазар · золотой диск" else "Квазар · фиолетовый диск"
                status="Далёкое активное ядро галактики · аккреция и плазменные струи"
            }
            Mode.NEBULA->{
                val field=CosmicRegions.Nebula(0,CosmicRegions.Gas.values()[nebulaIndex],TrafficPoint(0.0,0.0,350_000.0),200_000.0,0x12345+nebulaIndex)
                nebula=field
                observer=field.centre+TrafficPoint(field.radius*.18,0.0,field.radius*(-2.7+4.2*elapsed/clip.duration))
                focus=observer+TrafficPoint(0.0,0.0,100_000.0)
                title=field.gas.label
                status=(if(field.density(observer)>0.0)"Внутри облака" else "Вне облака")+" · ослабление сенсоров "+((1.0-field.sensorFactor(observer))*100).toInt()+"%"
            }
            Mode.COMET->{
                val group=timeline.sample(system,time,cometKind,cometCount).comets
                val c=group.first()
                val side=cross(c.antiSun,TrafficPoint(0.0,1.0,0.0)).unit()
                val centre=group.fold(TrafficPoint(0.0,0.0,0.0)){sum,member->sum+member.position}*(1.0/group.size)
                focus=centre+c.antiSun*(c.tailLength*.30)
                observer=focus+side*(78_000.0+(group.size-1)*38_000.0)+TrafficPoint(0.0,18_000.0,0.0)
                status=c.kind.label+" · "+group.size+" комет"
                if(cometEclipse)eclipse?.let{e->
                    observer=e.observer;focus=centre(e.body)
                    title="Комета · "+e.body.name
                    status="Естественное прохождение за планетой · "+c.kind.label+" · "+group.size+" комет"
                }
            }
            Mode.RAIN,Mode.IMPACT->{
                val body=requireNotNull(clip.target).body
                val normal=clip.normal
                val side=cross(normal,TrafficPoint(0.0,1.0,0.0)).unit()
                focus=centre(body)+normal*(body.radius*.30)
                observer=centre(body)+normal*(body.radius*2.4+48_000.0)+side*(body.radius*.45)
                val meteors=timeline.sample(system,time).meteors.filter{it.body==body&&it.major==(mode==Mode.IMPACT)}
                title=mode.label+" · "+body.name
                status=when{
                    meteors.any{it.flash>.02f}->"Столкновение · вспышка на поверхности"
                    meteors.any{it.opacity>.02f}->"Сближение с планетой"
                    else->"Завершение события"
                }
            }
            Mode.SOLAR->{
                val e=SolarStorms.sample(system,time).firstOrNull()
                val star=system.objects.first{it.kind.stellar}.body
                val inward=(centre(star)*(-1.0)).unit()
                val side=cross(inward,TrafficPoint(0.0,1.0,0.0)).unit()
                val axis=(inward*.78+side*.63+(e?.waveAxis?:TrafficPoint(0.0,1.0,0.0))*.50).unit()
                focus=centre(star)
                val distance=max(star.radius*4.0,(e?.radius?:0.0)*1.70)
                observer=focus+axis*distance
                title="Солнечная вспышка · "+star.name
                status=if(e?.launched==true)"Радиационный фронт" else "Выброс плазмы"
                status+=" · Тест щитов в центре: S "+(6000-solarDose).coerceAtLeast(0)+" / M7 "+(31000-solarDose).coerceAtLeast(0)+" / XL "+(72500-solarDose).coerceAtLeast(0)
            }
            Mode.WEATHER->{
                val obj=weatherPlanets[weatherIndex];val b=obj.body
                val weather=PlanetWeather.profile(system.id,system.objects.indexOf(obj),obj.kind)
                val star=system.objects.first{it.kind.stellar}.body
                val sun=(centre(star)-centre(b)).unit()
                val side=cross(sun,TrafficPoint(0.0,1.0,0.0)).unit()
                val angle=elapsed/clip.duration*2.0*PI
                val observerDir=(sun*(-.72*cos(angle))+side*sin(angle)+TrafficPoint(0.0,.60,0.0)).unit()
                focus=centre(b);observer=focus+observerDir*(b.radius*2.75)
                title=b.name+" · "+obj.kind.label
                status=listOfNotNull(if(weather.storm>0f)"Грозовая активность" else null,if(weather.aurora>0f)"Полярные сияния" else null).joinToString(" · ")+" · "+(weatherIndex+1)+"/"+weatherPlanets.size
            }
            Mode.PLANET->{
                val obj=planets[planetIndex];val b=obj.body
                val star=system.objects.first{it.kind.stellar}.body
                val sun=(centre(star)-centre(b)).unit()
                val side=cross(sun,TrafficPoint(0.0,1.0,0.0)).unit()
                val angle=elapsed/clip.duration*2.0*PI
                val vector=(sun*cos(angle)+side*sin(angle)+TrafficPoint(0.0,.26,0.0)).unit()
                focus=centre(b)
                observer=focus+vector*(b.radius*2.9)
                title=b.name+" · "+obj.kind.label
                val i=system.objects.indexOf(obj)
                val p=PlanetAppearance.profile(system.id,i,obj.kind)
                val atmo=PlanetWeather.profile(system.id,i,obj.kind).atmosphere
                val activity=PlanetGeology.activity(p.seed,obj.kind,atmo,time)
                status=(if(activity!=null)if(activity.dust)"Пылевая буря" else "Вулканическая активность" else "Поверхность, рельеф и атмосфера")+" · "+(planetIndex+1)+"/"+planets.size
            }
        }
        return Frame(mode,time,elapsed,clip.duration,FlightMotion.Pose(x=observer.x,y=observer.y,z=observer.z),focus,title,status,paused,
            if(mode==Mode.COMET)cometKind else null,if(mode==Mode.COMET)cometCount else null,nebula,quasar,pulsar,sector)
    }
}
