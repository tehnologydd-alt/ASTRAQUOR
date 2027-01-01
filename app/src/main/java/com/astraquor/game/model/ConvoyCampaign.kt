package com.astraquor.game.model

/** Independent second campaign. Decisions are not flight mission completion. */
class ConvoyCampaign {
    companion object {
        const val TITLE="Исчезнувший конвой"
        const val CIVILIAN_FACTION=0
        const val GUARD_FACTION=1
        private fun c(text:String,next:String)=StoryCampaign.Choice(text,next)
        private fun n(speaker:String,text:String,vararg choices:StoryCampaign.Choice)=StoryCampaign.Node(speaker,text,choices.toList())
        val nodes=mapOf(
            "start" to n("АСТРА","Капитан, получен запрос на поиск пропавшего грузового конвоя. В сопроводительных данных упоминается пространственное оборудование. Возможно, оно связано с нашим перемещением. Последний сигнал поступил из области ионного облака.",c("Принять запрос","search"),c("Уточнить сведения","briefing"),c("Отложить","deferred")),
            "briefing" to n("Нора Хейл","Три грузовых корабля исчезли с торгового маршрута. В манифесте одного из них обнаружены закрытые позиции.",c("Начать поиск","search"),c("Отложить","deferred")),
            "deferred" to n("АСТРА","Координаты запроса сохранены.",c("Возобновить поиск","search")),
            "search" to StoryCampaign.Node("Адриан Кросс","Готов к поиску последнего сигнала.",outcome="Найти пропавший конвой"),
            "contact" to n("Командир конвоя","Нас удерживают вооружённые корабли. Они требуют передать груз.",c("Освободить конвой","rescue"),c("Начать переговоры","negotiate"),c("Выяснить происхождение груза","cargo")),
            "cargo" to n("Лея Сорен","В контейнерах обнаружены следы необычной пространственной технологии.",c("Защитить груз","rescue"),c("Запросить документы","expose"),c("Забрать груз","seize")),
            "negotiate" to n("Командир охраны","Мы проверяем законность перевозки экспериментального оборудования. Передайте копию манифеста: если данные подтвердятся, конвой сможет продолжить путь.",c("Предложить копию манифеста","agreement"),c("Отказаться и освободить конвой силой","rescue"),c("Проверить документы","expose")),
            "agreement" to StoryCampaign.Node("Эрик Вальд","Охрана согласилась отступить. Сопроводим грузовые корабли.",outcome="Мирное сопровождение"),
            "rescue" to StoryCampaign.Node("Кира Восс","Подготовлю вооружение.",outcome="Освобождение конвоя"),
            "expose" to n("Лея Сорен","Манифест подтверждает перевозку компонентов пространственного эксперимента. Сигнатура напоминает двигатель M7.",c("Сохранить копию и сопроводить конвой","evidence"),c("Передать копию охране","agreement"),c("Защитить груз силой","rescue")),
            "evidence" to StoryCampaign.Node("Лея Сорен","Копия сохранена в архиве M7. Охрана согласилась пропустить корабли после проверки.",outcome="Доставка доказательств"),
            "seize" to n("Нора Хейл","Командир конвоя согласен передать экспериментальный контейнер в обмен на безопасное сопровождение.",c("Принять условия","cargoDeal"),c("Отказаться от груза","negotiate")),
            "cargoDeal" to StoryCampaign.Node("Нора Хейл","Контейнер будет передан после доставки конвоя.",outcome="Сопровождение за груз")
        )
    }
    var sector=""
        private set
    private var anchor=TrafficPoint(0.0,0.0,0.0)
    fun beginSearch(name:String,pose:FlightMotion.Pose){
        if(nodeId!="search"||sector.isNotEmpty())return
        val candidates=GalaxyCatalog.systems.filter{system->system.researchSites.any{it.kind==ResearchKind.ION_STORM}}
        val origin=GalaxyCatalog.systems.firstOrNull{it.name==name}
        val system=candidates.minByOrNull{if(origin==null)0.0 else (it.x-origin.x)*(it.x-origin.x)+(it.y-origin.y)*(it.y-origin.y)}?:return
        val body=system.researchSites.first{it.kind==ResearchKind.ION_STORM}.body
        sector=system.name
        anchor=TrafficPoint(body.x+body.radius+2500.0,body.y,body.z)
    }
    fun scan(name:String,pose:FlightMotion.Pose,range:Double):Boolean{
        if(nodeId!="search"||name!=sector||anchor.distance(TrafficPoint(pose.x,pose.y,pose.z))>range)return false
        return discoverConvoy()
    }
    var result=""
        private set
    var escorting=false
        private set
    private var destination:TrafficPoint?=null
    val leaderId get()=(920000..920002).firstOrNull{ship(it).hullFraction>0f}
    val deliveryActive get()=nodeId in listOf("rescue","agreement","evidence","cargoDeal")
    val evidenceRecovered get()=nodeId=="evidence"&&result.startsWith("Конвой доставлен")
    val cargoRecovered get()=nodeId=="cargoDeal"&&result.startsWith("Конвой доставлен")
    private var travelSpeed=0.0
    fun advance(name:String,dt:Double,player:TrafficPoint,station:TrafficPoint?,cruise:Boolean=false):Int{
        if(name!=sector||!deliveryActive||result.isNotEmpty())return 0
        val survivors=(920000..920002).count{ship(it).hullFraction>0f}
        if(survivors==0){result="Конвой уничтожен";return 0}
        if(nodeId=="rescue"&&(920003..920004).any{ship(it).hullFraction>0f})return 0
        escorting=true
        if(destination==null)destination=station
        val target=destination?:return 0
        val delta=target-anchor
        val ion=GalaxyCatalog.get(sector).researchSites.firstOrNull{it.kind==ResearchKind.ION_STORM}?.body
        val outsideIon=ion==null||anchor.distance(TrafficPoint(ion.x,ion.y,ion.z))>ion.radius+IonStormField.RANGE
        val desired=if(cruise&&outsideIon&&delta.length()>12000.0&&player.distance(anchor)<7000.0)minOf(2400.0,300.0+(delta.length()-12000.0)*.12) else 300.0
        travelSpeed+=(desired-travelSpeed).coerceIn(-600.0*dt,300.0*dt)
        if(delta.length()>1500.0)anchor+=delta.unit()*minOf(travelSpeed*dt.coerceIn(0.0,0.1),delta.length()-1500.0) else travelSpeed=0.0
        if(anchor.distance(target)<=1501.0&&player.distance(anchor)<=5000.0){val reward=survivors*(if(nodeId=="cargoDeal")10000 else 20000);result="Конвой доставлен: "+survivors+"/3 · "+reward+" cr"+when(nodeId){"evidence"->" · архив эксперимента";"cargoDeal"->" · экспериментальный контейнер";else->""};return reward}
        return 0
    }
    private val fleet=mutableMapOf<Int,NpcMaintenance>()
    fun owns(id:Int)=id in 920000..920004
    private fun ship(id:Int)=fleet.getOrPut(id){val civilian=id<920003;NpcMaintenance(NpcShipyard.commission(id,FleetHullKey(if(civilian)0 else 1,civilian,0)))}
    fun hostileToPlayer(id:Int)=nodeId=="rescue"&&id in 920003..920004&&ship(id).hullFraction>0f
    internal fun drainSolarShield(id:Int,amount:Int):Int=if(owns(id))ship(id).drainShield(amount) else 0
    fun damage(id:Int,amount:Int):Boolean=owns(id)&&amount>0&&ship(id).hullFraction>0f&&ship(id).damage(amount)
    fun encodeFleet()=(920000..920004).joinToString("|"){ship(it).encode()}
    fun restoreFleet(value:String){fleet.clear();value.split("|").forEachIndexed{i,v->if(i<5&&v.isNotEmpty())ship(920000+i).restore(v)}}
    fun contacts(name:String):List<TrafficContact>{
        if(result.isNotEmpty()||name!=sector||sector.isEmpty()||nodeId in listOf("start","offered","briefing","deferred","search"))return emptyList()
        return (0..4).filter{ship(920000+it).hullFraction>0f&&(it<3||!deliveryActive||nodeId=="rescue")}.map{i->
            val civilian=i<3
            val faction=if(civilian)CIVILIAN_FACTION else GUARD_FACTION
            val m=ship(920000+i);val fit=m.fit
            TrafficContact(920000+i,if(civilian)"Грузовой корабль "+(i+1) else "Охрана конвоя "+(i-2),civilian,0,TrafficHull(60,30.0,18.0),anchor+TrafficPoint((i%3-1)*700.0,0.0,if(civilian)0.0 else 1800.0),0f,0f,TrafficPhase.TRANSIT,-1,"",if(escorting&&civilian)"Сопровождение" else "Остановка",loadout=fit,faction=faction,hullFraction=m.hullFraction,armorPoints=m.armor,shieldPoints=m.shield,missileMask=m.missileMask,velocity=if(escorting&&destination!=null&&anchor.distance(destination!!)>1500.0)(destination!!-anchor).unit()*travelSpeed else NpcFlight.ZERO).withTravelHeading()
        }
    }
    fun encodeLocation()=listOf(sector,anchor.x,anchor.y,anchor.z,escorting,result,destination?.let{listOf(it.x,it.y,it.z).joinToString(",")}?:"").joinToString(";")
    fun restoreLocation(value:String){val p=value.split(";");if(p.size<4)return;val x=p[1].toDoubleOrNull()?:return;val y=p[2].toDoubleOrNull()?:return;val z=p[3].toDoubleOrNull()?:return;if(!x.isFinite()||!y.isFinite()||!z.isFinite())return;sector=p[0];anchor=TrafficPoint(x,y,z);escorting=p.getOrNull(4)=="true";result=p.getOrNull(5).orEmpty();destination=p.getOrNull(6)?.split(",")?.mapNotNull{it.toDoubleOrNull()}?.takeIf{it.size==3&&it.all{n->n.isFinite()}}?.let{TrafficPoint(it[0],it[1],it[2])}}
    var nodeId="start"
        private set
    val current get()=nodes.getValue(if(nodeId=="offered")"start" else nodeId)
    val offered get()=nodeId!="start"||result.isNotEmpty()
    fun offer():Boolean{if(offered)return false;nodeId="offered";return true}
    fun choose(index:Int):Boolean {
        val next=current.choices.getOrNull(index)?.next?:return false
        if(next !in nodes)return false
        nodeId=next
        return true
    }
    fun discoverConvoy():Boolean {
        if(nodeId!="search")return false
        nodeId="contact"
        return true
    }
    fun restore(value:String){nodeId=value.takeIf{it in nodes||it=="offered"}?:"start"}
    fun reset(){travelSpeed=0.0;result="";escorting=false;destination=null;fleet.clear();nodeId="start";sector="";anchor=TrafficPoint(0.0,0.0,0.0)}
}
