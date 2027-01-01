package com.astraquor.game.model

class DeadSystemCampaign {
    companion object {
        const val REWARD="Технология «Эхо» · расход энергии сканера −15%"
        const val TITLE="Тайна мёртвой системы"
        private fun c(text:String,next:String)=StoryCampaign.Choice(text,next)
        private fun n(speaker:String,text:String,vararg choices:StoryCampaign.Choice)=StoryCampaign.Node(speaker,text,choices.toList())
        val nodes=mapOf(
            "start" to n("АСТРА","Капитан, после прекращения преследования мы выделили из записей необычный повторяющийся сигнал. Он идёт из системы без действующих станций. Его код совпадает с частью данных о двигателе М7.",c("Начать расследование","search")),
            "search" to StoryCampaign.Node("Адриан Кросс","Перейдите в указанную систему и активируйте сканер.",outcome="Найти источник сигнала"),
            "wreck" to n("Лея Сорен","Обнаружена сигнатура аварийного маяка. В памяти маяка сохранились координаты исследовательского архива.",c("Расшифровать координаты","archive")),
            "archive" to StoryCampaign.Node("Виктор Крамер","Приблизьтесь к координатам архива и повторите сканирование.",outcome="Восстановить архив"),
            "decision" to n("Лея Сорен","Архив подтверждает: эксперимент по перемещению между галактиками проводился задолго до нашего прибытия. Сигнатура M7 присутствует в записях.",c("Сохранить данные на M7","keep"),c("Подготовить данные для передачи учёным","share")),
            "keep" to StoryCampaign.Node("АСТРА","Архив сохранён в закрытой памяти M7.",outcome="Архив сохранён"),
            "share" to StoryCampaign.Node("АСТРА","Подготовлена научная копия архива. Оригинал сохранён на M7.",outcome="Научная копия подготовлена")
        )
    }
    var available=false
        private set
    var nodeId="start"
        private set
    var sector=""
        private set
    val current get()=nodes.getValue(nodeId)
    val completed get()=nodeId=="keep"||nodeId=="share"
    val echoUnlocked get()=completed
    val result get()=if(completed)current.outcome+" · "+REWARD else ""
    val target get()=if(nodeId=="archive")TrafficPoint(14000.0,1000.0,0.0) else TrafficPoint(0.0,0.0,0.0)
    fun owns(id:Int)=id==940000||id==940001
    val targetId get()=if(nodeId=="archive")940001 else 940000
    fun contacts(name:String):List<TrafficContact>{
        if(!available||completed||name!=sector||nodeId !in listOf("search","wreck","archive","decision"))return emptyList()
        val archive=nodeId=="archive"||nodeId=="decision"
        val point=if(archive)TrafficPoint(14000.0,1000.0,0.0) else TrafficPoint(0.0,0.0,0.0)
        return listOf(TrafficContact(if(archive)940001 else 940000,if(archive)"Заброшенный исследовательский модуль" else "Аварийный маяк · обломки",true,0,TrafficHull(60,30.0,18.0),point,0f,0f,TrafficPhase.TRANSIT,-1,"","Нет признаков активности",faction=0))
    }
    fun unlock(origin:String){
        if(available)return
        val from=GalaxyCatalog.get(origin)
        val destination=GalaxyCatalog.systems.filter{it.id!=0&&it.stations.isEmpty()}.minByOrNull{(it.x-from.x)*(it.x-from.x)+(it.y-from.y)*(it.y-from.y)}?:return
        sector=destination.name;available=true
    }
    fun choose(index:Int):Boolean{
        if(!available||completed)return false
        val next=current.choices.getOrNull(index)?.next?:return false
        nodeId=next;return true
    }
    fun scan(name:String,pose:FlightMotion.Pose,range:Double):Boolean{
        if(!available||name!=sector||nodeId !in listOf("search","archive"))return false
        if(target.distance(TrafficPoint(pose.x,pose.y,pose.z))>minOf(range,5000.0))return false
        nodeId=if(nodeId=="search")"wreck" else "decision";return true
    }
    fun encode()=listOf(available,nodeId,sector).joinToString(";")
    fun restore(value:String){val p=value.split(";");available=p.firstOrNull()=="true";nodeId=p.getOrNull(1)?.takeIf{it in nodes}?:"start";sector=p.getOrNull(2).orEmpty()}
    fun reset(){available=false;nodeId="start";sector=""}
}
