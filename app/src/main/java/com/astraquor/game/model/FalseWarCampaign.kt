package com.astraquor.game.model

class FalseWarCampaign {
    companion object {
        const val TITLE="Война по ошибке"
        private fun c(text:String,next:String)=StoryCampaign.Choice(text,next)
        private fun n(speaker:String,text:String,vararg choices:StoryCampaign.Choice)=StoryCampaign.Node(speaker,text,choices.toList())
        val nodes=mapOf(
            "start" to n("АСТРА","Перехвачено сообщение об уничтожении дипломатического транспорта. Стороны обвиняют друг друга. Однако код атакующего совпадает с механизмом подмены сигнатур, найденным в архиве мёртвой системы. Необходимо выяснить, кто действительно несёт ответственность.",c("Изучить доказательства","evidence"),c("Не вмешиваться","neutralEarly")),
            "evidence" to n("Лея Сорен","Записи указывают на подмену идентификатора атакующего корабля. Необходимо проверить аварийный регистратор транспорта.",c("Начать поиск","search")),
            "search" to StoryCampaign.Node("Адриан Кросс","Перейдите в указанную систему и просканируйте аварийный регистратор с расстояния до 5 км.",outcome="Найти регистратор"),
            "decision" to n("Эрик Вальд","Регистратор подтверждает подмену. Мы можем раскрыть доказательства обеим сторонам, передать их только одной стороне или сохранить нейтралитет.",c("Раскрыть обеим сторонам","peace"),c("Передать одной стороне","side"),c("Сохранить нейтралитет","neutral")),
            "peace" to StoryCampaign.Node("АСТРА","Доказательства переданы обеим сторонам.",outcome="Раскрыта провокация"),
            "side" to StoryCampaign.Node("АСТРА","Данные переданы первой стороне по закрытому каналу.",outcome="Выбрана односторонняя передача"),
            "sideB" to StoryCampaign.Node("АСТРА","Данные переданы второй стороне по закрытому каналу.",outcome="Выбрана односторонняя передача"),
            "neutralEarly" to StoryCampaign.Node("АСТРА","Мы не будем вмешиваться. Причина инцидента остаётся непроверенной.",outcome="Нейтралитет"),
            "neutral" to StoryCampaign.Node("АСТРА","M7 сохраняет нейтралитет.",outcome="Нейтралитет")
        )
    }
    var available=false
        private set
    var nodeId="start"
        private set
    var sector=""
        private set
    var a=0
        private set
    var b=1
        private set
    var settled=false
        private set
    val current get()=if(nodeId=="decision")nodes.getValue(nodeId).copy(choices=listOf(
        cDecision("Раскрыть обеим сторонам","peace"),
        cDecision("Передать данные: "+Catalog.factions[a].name,"side"),
        cDecision("Сохранить нейтралитет","neutral"),
        cDecision("Передать данные: "+Catalog.factions[b].name,"sideB")
    )) else nodes.getValue(nodeId)
    private fun cDecision(text:String,next:String)=StoryCampaign.Choice(text,next)
    val completed get()=nodeId in listOf("peace","side","sideB","neutral","neutralEarly")
    val result get()=if(completed)current.outcome else ""
    fun unlock(origin:String,diplomacy:FactionDiplomacy){
        if(available)return
        val pairs=(0..3).flatMap{x->(x+1..3).map{y->x to y}}
        val pair=pairs.firstOrNull{diplomacy.relation(it.first,it.second)==FactionRelation.WAR}?:pairs.firstOrNull{diplomacy.relation(it.first,it.second)==FactionRelation.TENSION}?:pairs.first()
        a=pair.first;b=pair.second
        val from=GalaxyCatalog.get(origin)
        sector=GalaxyCatalog.systems.filter{it.stationFaction==a||it.stationFaction==b}.minByOrNull{(it.x-from.x)*(it.x-from.x)+(it.y-from.y)*(it.y-from.y)}?.name?:origin
        available=true
    }
    fun choose(i:Int):Boolean{if(!available||completed)return false;nodeId=current.choices.getOrNull(i)?.next?:return false;return true}
    fun scan(name:String,pose:FlightMotion.Pose,range:Double):Boolean{
        if(!available||nodeId!="search"||name!=sector||TrafficPoint(8000.0,0.0,0.0).distance(TrafficPoint(pose.x,pose.y,pose.z))>minOf(range,5000.0))return false
        nodeId="decision";return true
    }
    fun contacts(name:String)=if(available&&nodeId=="search"&&name==sector)listOf(TrafficContact(950000,"Аварийный регистратор дипломатов",true,0,TrafficHull(60,30.0,18.0),TrafficPoint(8000.0,0.0,0.0),0f,0f,TrafficPhase.TRANSIT,-1,"","Нет признаков активности",faction=a)) else emptyList()
    fun settle(diplomacy:FactionDiplomacy):Int{
        if(!completed||settled)return 0
        settled=true
        if(nodeId=="peace"){val old=diplomacy.relation(a,b);if(old==FactionRelation.WAR||old==FactionRelation.TENSION)diplomacy.set(a,b,FactionRelation.TRUCE);return 60000}
        if(nodeId in listOf("side","sideB")){if(diplomacy.relation(a,b)!=FactionRelation.WAR)diplomacy.set(a,b,FactionRelation.TENSION);return 40000}
        return 0
    }
    fun encode()=listOf(available,nodeId,sector,a,b,settled).joinToString(";")
    fun restore(value:String){val p=value.split(";");available=p.firstOrNull()=="true";nodeId=p.getOrNull(1)?.takeIf{it in nodes}?:"start";sector=p.getOrNull(2).orEmpty();a=p.getOrNull(3)?.toIntOrNull()?.coerceIn(0,3)?:0;b=p.getOrNull(4)?.toIntOrNull()?.coerceIn(0,3)?:1;settled=p.getOrNull(5)=="true"}
    fun reset(){restore("")}
}
