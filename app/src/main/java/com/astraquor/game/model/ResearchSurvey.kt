package com.astraquor.game.model

import kotlin.math.*
import kotlin.random.Random

enum class ResearchKind(val title:String,val colour:Int,val radius:Double,val artifact:String,val description:String){
    BLACK_HOLE("Чёрная дыра",0xffffa45b.toInt(),12_000.0,"Гравитационный информационный кристалл","Вращающийся аккреционный диск и гравитационное поле до 30 км. Корабль компенсирует притяжение при остановке; исследуйте с безопасного расстояния 5–12 км."),
    WORMHOLE("Кротовая нора",0xff86a8ff.toInt(),8_000.0,"Фазовый информационный кристалл","Пространственная воронка. Исследуйте сигнатуру, чтобы раскрыть её парный выход в другой системе."),
    ION_STORM("Ионная аномалия",0xff7de8cb.toInt(),6_000.0,"Ионный информационный кристалл","Движущиеся облака плазмы и электрические разряды. Поле до 18 км расходует энергию, ближе 10,5 км ослабляет щиты. Спокойная зона исследования: 10,5–12 км."),
    RELIC("Древняя реликвия",0xff43ed80.toInt(),2_500.0,"Информационный кристалл реликвии","Чёрный куб из 27 сегментов. Остановитесь в 5–12 км и начните 12-секундную расшифровку. Прерывание активирует красные угловые лазеры по всем целям в радиусе 15 км. После атаки — 30 секунд охлаждения.")
}
data class ResearchSite(val systemId:Int,val kind:ResearchKind,val body:AltairSystem.Body){
    companion object{
        const val STUDY_RANGE=12_000.0
        const val SAFE_CLEARANCE=5_000.0
        const val STUDY_ENERGY=180
        /** Keep all sites outside the local station, mine and spawn zones.
         * The larger envelope also avoids existing rings and planets. */
        fun place(system:GalaxySystem,kind:ResearchKind):ResearchSite{
            val r=Random(0x41524e xor system.id*7103)
            var range=180_000.0+r.nextDouble(0.0,80_000.0)
            var angle=r.nextDouble(0.0,2*PI)
            val yFraction=r.nextDouble(-.3,.3)
            while(true){
                val body=AltairSystem.Body("Аномалия "+(system.id+1).toString().padStart(3,'0'),
                    cos(angle)*range,yFraction*range,sin(angle)*range,kind.radius,SAFE_CLEARANCE)
                if(system.bodies.all{b->
                    val d=sqrt((body.x-b.x).pow(2)+(body.y-b.y).pow(2)+(body.z-b.z).pow(2))
                    d>body.radius*2+b.radius*2.6+30_000.0
                })return ResearchSite(system.id,kind,body)
                angle+=.83;range+=15_000.0
            }
        }
    }
}
/** A persistent scientific archive. Each site has one unique reward, separate
 * from market commodities and the NPC production/repair economy. */
class ResearchLedger{
    private val discovered=mutableSetOf<Int>()
    private val studied=mutableSetOf<Int>()
    private val classified=mutableSetOf<Int>()
    fun discover(system:GalaxySystem):Int=system.researchSites.count{discovered.add(it.systemId)}
    /** A local sensor sweep must not expose remote anomaly coordinates. */
    fun discoverNear(system:GalaxySystem,pose:FlightMotion.Pose,range:Double):List<ResearchSite>{
        if(!range.isFinite()||range<=0)return emptyList()
        return system.researchSites.filter{site->
            site.body.surfaceDistance(pose)<=range&&discovered.add(site.systemId)
        }
    }
    fun known(site:ResearchSite)=site.systemId in discovered
    fun complete(site:ResearchSite)=site.systemId in studied
    fun known(system:GalaxySystem)=system.researchSites.filter{known(it)}
    /** Remote scientific analysis identifies a signature, but never completes
     * the carrier's study, artifact reward or decoder mission. */
    fun classifyFromScout(system:GalaxySystem,pose:FlightMotion.Pose):Int=
        system.researchSites.count{site->
            if(site.body.surfaceDistance(pose)>ScoutRecon.RANGE_METRES)false
            else{discovered.add(site.systemId);classified.add(site.systemId)}
        }
    fun identified(site:ResearchSite,pose:FlightMotion.Pose,resolution:Int)=complete(site)||site.systemId in classified||known(site)&&
        site.body.surfaceDistance(pose)<=TacticalSectorMap.identificationRange(resolution)
    fun canStudy(site:ResearchSite,pose:FlightMotion.Pose)=known(site)&&!complete(site)&&
        site.body.surfaceDistance(pose) in CelestialApproach.clearance(site.body)-25.0..ResearchSite.STUDY_RANGE&&abs(pose.speed)<=10
    fun finish(site:ResearchSite):Boolean=known(site)&&studied.add(site.systemId)
    internal fun clearTestStudy(site:ResearchSite):Boolean=studied.remove(site.systemId)
    val entries get()=GalaxyCatalog.systems.flatMap{it.researchSites}.filter{complete(it)}
    val signatures get()=discovered.size
    fun reset(){discovered.clear();studied.clear();classified.clear()}
    fun encode()=discovered.sorted().joinToString(";"){it.toString()+":"+when{it in studied->"2";it in classified->"3";else->"1"}}
    fun restore(value:String){
        reset()
        val valid=GalaxyCatalog.systems.flatMap{it.researchSites}.map{it.systemId}.toSet()
        value.split(';').forEach{line->
            val p=line.split(':');val id=p.firstOrNull()?.toIntOrNull()
            if(id!=null&&id in valid&&p.size==2&&p[1] in listOf("1","2","3")){
                discovered.add(id);if(p[1]=="2")studied.add(id) else if(p[1]=="3")classified.add(id)
            }
        }
    }
}
