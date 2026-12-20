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
        const val STORY="Во время межзвёздного перехода неизвестное явление вынесло человеческую экспедицию далеко за пределы знакомого космоса. Связь с Землёй пропала, а привычные навигационные карты оказались бесполезными. Корабль М7 и его экипаж оказались в чужой галактике, населённой четырьмя цивилизациями.\n\nВ этом пространстве остались следы древней навигационной сети: чёрные дыры, кротовые норы, ионные аномалии и реликвии хранят информационные кристаллы. Каждый содержит часть координат и часть чертежа древнего сверхсветового двигателя. Только полный архив позволит восстановить положение Солнечной системы и технологию дальнего прыжка.\n\nНайдите и исследуйте все 30 источников. Соберите кристаллы, расшифруйте единый архив и верните человечеству надежду на возвращение домой."
        const val FINALE="Все тридцать кристаллов совпали. Бортовой компьютер восстановил координаты Солнечной системы и чертёж дальнего прыжкового двигателя «Горизонт». Впервые после исчезновения экспедиция знает, где находится дом.\n\nГлавная миссия завершена. Соберите двигатель из собственных материалов: после монтажа он позволит преодолевать до десяти межсекторных переходов за один прыжок. Свободная игра продолжается."
        private val sites by lazy { GalaxyCatalog.systems.flatMap{it.researchSites}.sortedBy{it.systemId} }
        // Canonical fictional navigation key: ten digits per spatial axis.
        private const val KEY="083241067201746038910539201468"
        private val axes=listOf("X +","Y −","Z +")
    }
    var completed=false
        private set
    var driveInstalled=false
        private set
    val blueprintUnlocked get()=completed
    val jumpRange get()=if(driveInstalled)LongRangeJumpDrive.RANGE else 1
    val progress get()=sites.count{ledger.complete(it)}
    val progressLabel get()="Собрано: "+progress+" из "+REQUIRED
    val ready get()=sites.size==REQUIRED&&progress==REQUIRED&&!completed
    val status get()=when{
        completed->"Координаты и чертёж восстановлены · миссия завершена"
        ready->"Архив полон · расшифруйте координаты и чертёж"
        else->"Исследуйте аномалии и собирайте кристаллы"
    }
    fun fragmentNumber(site:ResearchSite)=sites.indexOfFirst{it.systemId==site.systemId}+1
    fun fragmentLabel(site:ResearchSite):String{
        val index=fragmentNumber(site)-1
        if(index !in 0 until REQUIRED||!ledger.complete(site))return "Фрагмент не получен"
        return "Кристалл №"+(index+1).toString().padStart(2,'0')+" (номер в архиве)"+
            " · "+axes[index/10]+" · позиция "+(index%10+1)+" · "+KEY[index]+
            " · фрагмент чертежа "+(index+1).toString().padStart(2,'0')
    }
    fun coordinateRows():List<String> = axes.mapIndexed{axis,label->
        label+(0 until 10).joinToString(""){position->
            val index=axis*10+position
            if(sites.getOrNull(index)?.let{ledger.complete(it)}==true)KEY[index].toString() else "•"
        }
    }
    /** Each acquired crystal contains a matching fragment of the technical archive.
     * No complete recipe or extended range is unlocked until final decoding. */
    fun blueprintRows():List<String> = listOf("Поле","Навигация","Энергия").mapIndexed{axis,label->
        label+"  "+(0 until 10).joinToString(" "){position->
            if(sites.getOrNull(axis*10+position)?.let{ledger.complete(it)}==true)"◆" else "·"
        }
    }
    fun canAssemble(cargo:IntArray,warehouse:IntArray)=blueprintUnlocked&&!driveInstalled&&
        LongRangeJumpDrive.hasMaterials(cargo,warehouse)
    fun assemble(cargo:IntArray,warehouse:IntArray):Boolean{
        if(!canAssemble(cargo,warehouse))return false
        if(!LongRangeJumpDrive.consume(cargo,warehouse))return false
        driveInstalled=true
        return true
    }
    fun reconstruct():Boolean{
        if(!ready)return false
        completed=true
        return true
    }
    fun restore(decoded:Boolean,installed:Boolean=false){
        completed=decoded&&sites.size==REQUIRED&&progress==REQUIRED
        driveInstalled=completed&&installed
    }
    fun reset(){completed=false;driveInstalled=false}
    fun milestone():String?=when(progress){
        1->"Первый кристалл: найдены координатный код и фрагмент древнего двигателя."
        10->"Треть архива собрана. Восстанавливаются навигационная сетка и схема двигателя."
        20->"Две трети архива собраны. Координаты и технология уточняются."
        REQUIRED->"Все 30 кристаллов получены. Откройте задания или научный архив и расшифруйте архив."
        else->null
    }
}
