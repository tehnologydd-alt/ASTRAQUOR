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
            "contact" to Node("Командир разведчика","Мы перевозим данные о пространственном эксперименте. Помогите нам добраться до станции.",listOf(c("Что за эксперимент?","secret"),c("Согласен помочь","protect"),c("Обсудим вознаграждение","pay"))),
            "secret" to Node("Командир разведчика","В архиве есть энергетическая сигнатура, похожая на сигнатуру вашего двигателя.",listOf(c("Защитить разведчика","protect"),c("Запросить объяснение у военных","military"))),
            "pay" to Node("Командир разведчика","Предлагаю 30 000 кредитов после доставки на станцию.",listOf(c("Принять предложение","contract"),c("Отказаться","leave"))),
            "military" to Node("Командир перехватчиков","Разведчик похитил секретные материалы. Не вмешивайтесь в операцию.",listOf(c("Поддержать перехватчиков","deal"),c("Выслушать разведчика","contact"),c("Защитить разведчика","protect"))),
            "protect" to Node("Кира Восс","Подготовлю вооружение. Ожидаю приказа.",outcome="Выбрана защита разведчика"),
            "contract" to Node("Нора Хейл","Условия контракта записаны.",outcome="Выбрано платное сопровождение"),
            "deal" to Node("Эрик Вальд","Решение принято. Зафиксирую условия сотрудничества.",outcome="Выбрана сторона перехватчиков"),
            "leave" to Node("АСТРА","Канал закрыт. Координаты сигнала сохранены.",outcome="Выбран нейтралитет")
        )
    }
    var encounterSector=""
        private set
    var encounterId=-1
        private set
    val discovered get()=encounterSector.isNotEmpty()
    fun detect(sector:String,pose:FlightMotion.Pose,contacts:List<TrafficContact>):Boolean {
        if(discovered||nodeId!="start")return false
        val contact=contacts.filter{!it.civilian&&it.hullFraction>0f&&it.phase==TrafficPhase.TRANSIT&&it.distance(pose)<=20000.0}.minByOrNull{it.distance(pose)}?:return false
        encounterSector=sector
        encounterId=contact.id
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
    fun reset(){nodeId="start";encounterSector="";encounterId=-1}
}
