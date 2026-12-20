package com.astraquor.game.model

/**
 * The navigation archive of the "Path Home" campaign.
 * Site IDs are stable across saves and visits; fragment order never depends on
 * discovery order. The coordinate grid is fictional, not the local sector grid.
 * The scientific ledger is the only source of acquired fragments.
 */
class HomeCampaign(private val ledger:ResearchLedger){
    companion object{
        const val REQUIRED=30
        const val TITLE="Путь домой"
        const val STORY="Во время межзвёздного перехода неизвестное явление вынесло человеческую экспедицию далеко за пределы знакомого космоса. Связь с Землёй пропала, а привычные навигационные карты оказались бесполезными. Корабль М7 и его экипаж оказались в чужой галактике, населённой четырьмя цивилизациями.\n\nВ этом пространстве остались следы древней навигационной сети: чёрные дыры, кротовые норы, ионные аномалии и реликвии хранят части зашифрованного архива. По отдельности они не дают маршрута, но вместе способны восстановить положение Солнечной системы в координатах этой сети.\n\nНайдите и исследуйте все 30 источников. Соберите фрагменты, восстановите навигационный ключ и верните человечеству надежду на возвращение домой."
        const val FINALE="Все тридцать фрагментов совпали. Бортовой компьютер восстановил координаты Солнечной системы. Впервые после исчезновения экспедиция знает, где находится дом.\n\nГлавная миссия завершена. Теперь у человечества есть путь к возвращению. Вы можете продолжить свободное исследование галактики, торговлю, строительство и развитие флота."
        private val sites by lazy { GalaxyCatalog.systems.flatMap{it.researchSites}.sortedBy{it.systemId} }
        // Canonical fictional navigation key: ten digits per spatial axis.
        private const val KEY="083241067201746038910539201468"
        private val axes=listOf("X +","Y −","Z +")
    }
    var completed=false
        private set
    val progress get()=sites.count{ledger.complete(it)}
    val ready get()=sites.size==REQUIRED&&progress==REQUIRED&&!completed
    val status get()=when{
        completed->"Координаты восстановлены · миссия завершена"
        ready->"Архив полон · расшифруйте координаты"
        else->"Исследуйте аномалии и собирайте фрагменты"
    }
    fun fragmentNumber(site:ResearchSite)=sites.indexOfFirst{it.systemId==site.systemId}+1
    fun fragmentLabel(site:ResearchSite):String{
        val index=fragmentNumber(site)-1
        if(index !in 0 until REQUIRED||!ledger.complete(site))return "Фрагмент не получен"
        return "Фрагмент "+(index+1).toString().padStart(2,'0')+"/"+REQUIRED+
            " · "+axes[index/10]+" · позиция "+(index%10+1)+" · "+KEY[index]
    }
    fun coordinateRows():List<String> = axes.mapIndexed{axis,label->
        label+(0 until 10).joinToString(""){position->
            val index=axis*10+position
            if(sites.getOrNull(index)?.let{ledger.complete(it)}==true)KEY[index].toString() else "•"
        }
    }
    fun reconstruct():Boolean{
        if(!ready)return false
        completed=true
        return true
    }
    fun restore(decoded:Boolean){completed=decoded&&sites.size==REQUIRED&&progress==REQUIRED}
    fun reset(){completed=false}
    fun milestone():String?=when(progress){
        1->"Первый фрагмент: обнаружен общий навигационный код."
        10->"Треть архива собрана. Навигационная сетка начинает восстанавливаться."
        20->"Две трети архива собраны. Координаты уточняются."
        REQUIRED->"Все фрагменты получены. Откройте задания или научный архив и расшифруйте маршрут."
        else->null
    }
}
