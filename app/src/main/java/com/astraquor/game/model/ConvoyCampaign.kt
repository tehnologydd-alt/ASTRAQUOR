package com.astraquor.game.model

/** Independent second campaign. Decisions are not flight mission completion. */
class ConvoyCampaign {
    companion object {
        const val TITLE="Исчезнувший конвой"
        private fun c(text:String,next:String)=StoryCampaign.Choice(text,next)
        private fun n(speaker:String,text:String,vararg choices:StoryCampaign.Choice)=StoryCampaign.Node(speaker,text,choices.toList())
        val nodes=mapOf(
            "start" to n("АСТРА","Получен запрос на поиск пропавшего грузового конвоя. Последний сигнал поступил из области ионного облака.",c("Принять запрос","search"),c("Уточнить сведения","briefing"),c("Отложить","deferred")),
            "briefing" to n("Нора Хейл","Три грузовых корабля исчезли с торгового маршрута. В манифесте одного из них обнаружены закрытые позиции.",c("Начать поиск","search"),c("Отложить","deferred")),
            "deferred" to n("АСТРА","Координаты запроса сохранены.",c("Возобновить поиск","search")),
            "search" to StoryCampaign.Node("Адриан Кросс","Готов к поиску последнего сигнала.",outcome="Найти пропавший конвой"),
            "contact" to n("Командир конвоя","Нас удерживают вооружённые корабли. Они требуют передать груз.",c("Освободить конвой","rescue"),c("Начать переговоры","negotiate"),c("Выяснить происхождение груза","cargo")),
            "cargo" to n("Лея Сорен","В контейнерах обнаружены следы необычной пространственной технологии.",c("Защитить груз","rescue"),c("Запросить документы","expose"),c("Забрать груз","seize")),
            "negotiate" to StoryCampaign.Node("Эрик Вальд","Попробуем добиться освобождения без боя.",outcome="Переговоры"),
            "rescue" to StoryCampaign.Node("Кира Восс","Подготовлю вооружение.",outcome="Освобождение конвоя"),
            "expose" to StoryCampaign.Node("Лея Сорен","Нужны доказательства происхождения груза.",outcome="Расследование"),
            "seize" to StoryCampaign.Node("Нора Хейл","Фиксирую решение капитана.",outcome="Захват груза")
        )
    }
    var nodeId="start"
        private set
    val current get()=nodes.getValue(nodeId)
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
    fun restore(value:String){nodeId=value.takeIf{it in nodes}?:"start"}
    fun reset(){nodeId="start"}
}
