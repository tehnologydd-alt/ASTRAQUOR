package com.astraquor.game.model

class HuntCampaign {
    companion object {
        const val TITLE="Охота за M7"
        private fun c(text:String,next:String)=StoryCampaign.Choice(text,next)
        private fun n(speaker:String,text:String,vararg choices:StoryCampaign.Choice)=StoryCampaign.Node(speaker,text,choices.toList())
        val nodes=mapOf(
            "start" to n("АСТРА","Перехвачен запрос на идентификацию M7. Военные интересуются сигнатурой нашего двигателя.",c("Открыть канал связи","offer"),c("Не отвечать","refuse")),
            "offer" to n("Представитель фракции","Мы предлагаем вознаграждение за доступ к техническим данным вашего двигателя.",c("Уточнить условия","terms"),c("Отказать","refuse"),c("Искать союзника","ally")),
            "terms" to n("Виктор Крамер","Полный доступ позволит им воспроизвести нашу технологию. Предлагаю передать только обезличенные результаты измерений.",c("Предложить ограниченные данные","limited"),c("Отказаться","refuse")),
            "limited" to n("Представитель фракции","Нам необходимы полные чертежи. Ваше предложение недостаточно.",c("Прекратить переговоры","refuse"),c("Искать защиту","ally")),
            "refuse" to StoryCampaign.Node("Кира Восс","Зафиксированы признаки подготовки перехвата. Рекомендую боевую готовность.",outcome="Подготовиться к перехвату"),
            "ally" to StoryCampaign.Node("Эрик Вальд","Нужно найти дружественную фракцию, готовую гарантировать безопасность M7.",outcome="Найти союзника")
        )
    }
    var nodeId="start"
        private set
    var available=false
        private set
    val current get()=nodes.getValue(nodeId)
    fun unlock(){available=true}
    fun choose(index:Int):Boolean{
        if(!available)return false
        val next=current.choices.getOrNull(index)?.next?:return false
        if(next !in nodes)return false
        nodeId=next
        return true
    }
    fun restore(value:String){val p=value.split(";");available=p.firstOrNull()=="true";nodeId=p.getOrNull(1)?.takeIf{it in nodes}?:"start"}
    fun encode()="$available;$nodeId"
    fun reset(){available=false;nodeId="start"}
}
