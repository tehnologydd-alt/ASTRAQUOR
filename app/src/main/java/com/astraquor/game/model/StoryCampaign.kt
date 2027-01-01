package com.astraquor.game.model

/** Persistent dialogue graph. Terminal nodes record a decision, not a completed flight mission. */
class StoryCampaign {
    data class Person(val name:String,val role:String)
    data class Choice(val text:String,val next:String)
    data class Node(val speaker:String,val text:String,val choices:List<Choice> = emptyList(),val outcome:String="")
    companion object {
        val crew=listOf(Person("Эрик Вальд","Старший офицер"),Person("Кира Восс","Офицер вооружения"),Person("Виктор Крамер","Главный инженер"),Person("Лея Сорен","Научный офицер"),Person("Адриан Кросс","Штурман"),Person("Нора Хейл","Офицер снабжения"),Person("АСТРА","Бортовой ИИ"))
        private fun c(text:String,next:String)=Choice(text,next)
        val nodes=mapOf(
            "start" to Node("АСТРА","Перехвачен сигнал бедствия. Разведчик сообщает о повреждении двигателей. Три военных контакта приближаются к нему.",listOf(c("Связаться с разведчиком","contact"),c("Запросить объяснение у военных","military"),c("Не вмешиваться","leave"))),
            "contact" to Node("Командир разведчика","Мы перевозим данные о пространственном эксперименте. Двигатель повреждён, перехватчики не дают уйти. Помогите нам выбраться из опасной зоны.",listOf(c("Что за эксперимент?","secret"),c("Согласен помочь","protect"),c("Обсудим вознаграждение","pay"))),
            "secret" to Node("Командир разведчика","В архиве есть энергетическая сигнатура, похожая на сигнатуру вашего двигателя.",listOf(c("Защитить разведчика","protect"),c("Запросить объяснение у военных","military"))),
            "pay" to Node("Командир разведчика","Предлагаю 40 000 кредитов после доставки на станцию.",listOf(c("Принять предложение","contract"),c("Отказаться","leave"))),
            "military" to Node("Командир перехватчиков","Разведчик вывез материалы закрытого пространственного эксперимента. Мы обязаны вернуть их. Не вмешивайтесь в операцию.",listOf(c("Поддержать перехватчиков","deal"),c("Выслушать разведчика","contact"),c("Защитить разведчика","protect"))),
            "protect" to Node("Кира Восс","Подготовлю вооружение. Ожидаю приказа.",outcome="Выбрана защита разведчика"),
            "contract" to Node("Нора Хейл","Условия контракта записаны.",outcome="Выбрано платное сопровождение"),
            "deal" to Node("Эрик Вальд","Решение принято. Зафиксирую условия сотрудничества.",outcome="Выбрана сторона перехватчиков"),
            "leave" to Node("АСТРА","Канал закрыт. Даже если мы не вмешаемся, сигнатура сигнала может пригодиться в поисках пути домой.",outcome="Выбран нейтралитет")
        )
    }
    var encounterSector=""
        private set
    var encounterId=-1
        private set
    private var anchor=TrafficPoint(0.0,0.0,0.0)
    private var sourceFaction=0
    val interceptorFaction get()=sourceFaction
    val scoutFaction get()=(sourceFaction+1)%4
    private val health=intArrayOf(450,1000,1000,1000)
    private val systems=mutableMapOf<Int,NpcMaintenance>()
    private fun system(i:Int):NpcMaintenance=systems.getOrPut(i){
        val faction=if(i==0)(sourceFaction+1)%4 else sourceFaction
        val fit=NpcShipyard.commission(ids.first+i,FleetHullKey(faction,false,0))
        NpcMaintenance(fit).also{m->m.restore(listOf(0,fit.maxHull*health[i]/1000,if(i==0)0 else fit.maxArmor,if(i==0)0 else fit.maxShield,0,0,0,0,0,0,0,m.missileMask,NpcMaintenance.SAVE_VERSION).joinToString(","))}
    }
    fun launchMissile(id:Int,cell:Int):MissileType?=if(owns(id))system(id-ids.first).launchMissile(cell) else null
    private var escortDestination:TrafficPoint?=null
    private var elapsed=0.0
    var missionResult=""
        private set
    private val ids=910000..910003
    fun owns(id:Int)=id in ids
    fun hostileToPlayer(id:Int)=missionResult.isEmpty()&&when(nodeId){"protect","contract"->id in (ids.first+1)..ids.last;"deal"->id==ids.first;else->false}
    fun hostile(a:TrafficContact,b:TrafficContact)=nodeId in listOf("protect","contract")&&elapsed>=75.0&&owns(a.id)&&owns(b.id)&&((a.id==ids.first)!=(b.id==ids.first))
    fun contacts(sector:String):List<TrafficContact>{
        if(!discovered||sector!=encounterSector||nodeId=="leave"||missionResult.isNotEmpty())return emptyList()
        return health.indices.filter{health[it]>0}.map{i->
            val scout=i==0
            val faction=if(scout)(sourceFaction+1)%4 else sourceFaction
            val point=anchor+TrafficPoint(if(scout)0.0 else (i-2)*900.0,0.0,if(scout)0.0 else (3000.0-elapsed*35.0).coerceAtLeast(450.0))
            val course=escortDestination?.minus(anchor)?:NpcFlight.ZERO
            val travelling=nodeId in listOf("protect","contract")&&course.length()>1500.0
            val drift=if(travelling)course.unit()*65.0 else NpcFlight.ZERO
            val closing=if(!scout&&nodeId in listOf("protect","contract","deal")&&elapsed*35.0<2550.0)TrafficPoint(0.0,0.0,-35.0) else NpcFlight.ZERO
            val velocity=drift+closing
            val m=system(i)
            val fit=m.fit
            TrafficContact(ids.first+i,if(scout)"Разведчик · сигнал бедствия" else "Перехватчик "+i,false,0,TrafficHull(60,30.0,18.0),point,NpcFlight.yaw(course),NpcFlight.pitch(course),TrafficPhase.TRANSIT,-1,"",if(scout)"Двигатель повреждён" else "Перехват",loadout=fit,hullFraction=m.hullFraction,faction=faction,armorPoints=m.armor,shieldPoints=m.shield,missileMask=m.missileMask,velocity=velocity).withTravelHeading()
        }
    }
    /** Resolve only while the player is present. Reward is emitted once. */
    fun advance(sector:String,dt:Double,player:TrafficPoint,destination:TrafficPoint?):Int{
        if(!discovered||sector!=encounterSector||missionResult.isNotEmpty())return 0
        if(nodeId=="leave"){missionResult="Сигнал оставлен без ответа";return 0}
        if(health[0]<=0){missionResult=if(nodeId=="deal")"Разведчик уничтожен" else "Задание провалено: разведчик уничтожен";return 0}
        if(nodeId !in listOf("protect","contract","deal"))return 0
        val step=dt.coerceIn(0.0,0.1)
        health.indices.filter{health[it]>0}.forEach{system(it).recover(step)}
        elapsed+=step
        if(nodeId=="deal"){
            if(elapsed>=15.0){missionResult="Разведчик передан перехватчикам"}
            return 0
        }
        if(escortDestination==null)escortDestination=destination
        val fixedDestination=escortDestination
        if(fixedDestination!=null){
            val delta=fixedDestination-anchor
            if(delta.length()>1500.0)anchor+=delta.unit()*minOf(65.0*step,delta.length()-1500.0)
        }

        if(health[0]<=0){missionResult="Задание провалено: разведчик уничтожен";return 0}
        if(player.distance(anchor)<=5000.0&&(health.drop(1).all{it<=0}||(fixedDestination!=null&&anchor.distance(fixedDestination)<=1501.0))){
            missionResult=if(nodeId=="contract")"Сопровождение завершено · 40 000 cr" else "Разведчик спасён · благодарность 30 000 cr"
            return if(nodeId=="contract")40000 else 30000
        }
        return 0
    }
    internal fun drainSolarShield(id:Int,amount:Int):Int{
        if(!owns(id))return 0
        val i=id-ids.first
        return if(health[i]>0)system(i).drainShield(amount) else 0
    }
    fun damage(id:Int,amount:Int):Boolean{
        if(!owns(id)||amount<=0)return false
        val i=id-ids.first
        if(health[i]<=0)return false
        val m=system(i)
        val destroyed=m.damage(amount)
        health[i]=if(destroyed)0 else (m.hullFraction*1000).toInt().coerceAtLeast(1)
        return destroyed
    }
    fun encodeFleet()=listOf(anchor.x,anchor.y,anchor.z,sourceFaction).joinToString(",")+";"+health.joinToString(",")+";"+elapsed+";"+missionResult+";"+health.indices.joinToString("|"){system(it).encode()}+";"+unread+";"+(escortDestination?.let{listOf(it.x,it.y,it.z).joinToString(",")}?:"")
    fun restoreFleet(value:String){
        val parts=value.split(";")
        val p=parts.getOrNull(0)?.split(",")?:return
        val h=parts.getOrNull(1)?.split(",")?:return
        if(p.size!=4||h.size!=4)return
        val xyz=p.take(3).map{it.toDoubleOrNull()?.takeIf{n->n.isFinite()}?:return}
        anchor=TrafficPoint(xyz[0],xyz[1],xyz[2])
        sourceFaction=p[3].toIntOrNull()?.coerceIn(0,3)?:0
        elapsed=parts.getOrNull(2)?.toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0.0}?:0.0
        missionResult=parts.getOrNull(3).orEmpty()
        unread=parts.getOrNull(5)=="true"
        escortDestination=parts.getOrNull(6)?.split(",")?.mapNotNull{it.toDoubleOrNull()?.takeIf{n->n.isFinite()}}?.takeIf{it.size==3}?.let{TrafficPoint(it[0],it[1],it[2])}
        h.forEachIndexed{i,v->health[i]=v.toIntOrNull()?.coerceIn(0,1000)?:health[i]}
        systems.clear()
        parts.getOrNull(4)?.split("|")?.forEachIndexed{i,v->if(i in health.indices)system(i).restore(v)}
    }
    var unread=false
    val discovered get()=encounterSector.isNotEmpty()
    fun detect(sector:String,pose:FlightMotion.Pose,contacts:List<TrafficContact>):Boolean {
        if(discovered||nodeId!="start")return false
        val contact=contacts.filter{!it.civilian&&it.hullFraction>0f&&it.phase==TrafficPhase.TRANSIT&&it.distance(pose)<=20000.0}.minByOrNull{it.distance(pose)}?:return false
        unread=true
        encounterSector=sector
        encounterId=contact.id
        anchor=TrafficPoint(pose.x+6000.0,pose.y+1000.0,pose.z)
        sourceFaction=contact.faction.coerceIn(0,3)
        systems.clear()
        return true
    }
    fun restoreEncounter(sector:String,id:Int){encounterSector=sector;encounterId=id}
    var nodeId="start"
        private set
    val current get()=nodes.getValue(nodeId)
    fun choose(index:Int):Boolean {
        val next=current.choices.getOrNull(index)?.next ?: return false
        if(next !in nodes)return false
        nodeId=next
        return true
    }
    fun restore(value:String){nodeId=value.takeIf{it in nodes}?:"start"}
    fun reset(){escortDestination=null;unread=false;systems.clear();nodeId="start";encounterSector="";encounterId=-1;anchor=TrafficPoint(0.0,0.0,0.0);sourceFaction=0;elapsed=0.0;missionResult="";health[0]=450;for(i in 1..3)health[i]=1000}
}
