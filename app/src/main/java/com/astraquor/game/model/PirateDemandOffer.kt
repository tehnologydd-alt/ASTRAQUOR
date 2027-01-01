package com.astraquor.game.model

import kotlin.random.Random

/** A concrete, saved negotiation; changing cargo or reopening the window never rerolls it. */
data class PirateDemandOffer(val encounter:Int,val speakerId:Int,val faction:Int,val variant:Int,
    val kind:Kind,val amount:Int,val item:CargoItem?,val phrase:Int){
    enum class Kind { CREDITS, RESOURCES, COMPONENTS, INTEL }
    val portrait get()=DialoguePortraits.pirate(faction,variant)
    val portraitKey get()=faction*2+variant
    val amountKey get()=amountKey(kind,item)
    val requested:String get()=when(kind){
        Kind.CREDITS->"$amount кр."
        Kind.INTEL->"$amount науч. оч."
        else->"${item?.label} — $amount ${item?.unit}"
    }
    val button:String get()=when(kind){
        Kind.CREDITS->"Заплатить выкуп"
        Kind.INTEL->"Передать данные"
        else->"Передать груз"
    }
    val message:String get()=when(kind){
        Kind.CREDITS->listOf(
            "М7, переведите $amount кредитов, и мы оставим вас в покое. Откажетесь — откроем огонь.",
            "Не вынуждайте нас тратить боеприпасы. $amount кредитов — и можете лететь дальше.",
            "За проход через эту зону мы берём $amount кредитов. Решайте, капитан."
        )
        Kind.RESOURCES->listOf(
            "Нам нужно сырьё. Передайте указанную партию, и мы разойдёмся без боя.",
            "У вас на борту подходящие ресурсы. Отдайте часть запасов, иначе заберём их сами.",
            "Не интересуют нас ваши кредиты. Выгрузите ресурсы, которые мы запросили."
        )
        Kind.COMPONENTS->listOf(
            "Нашим кораблям нужны детали. Передайте комплектующие, и мы не станем вас преследовать.",
            "Мы перехватили данные о вашем грузе. Отдайте указанную партию деталей.",
            "Плату возьмём оборудованием и деталями. Передайте груз — и можете продолжать путь."
        )
        Kind.INTEL->listOf(
            "Деньги нам не нужны. Передайте часть научных данных вашего корабля, и мы уйдём.",
            "Нашему объединению нужны результаты разведки. Передайте запрошенные научные данные.",
            "Предлагаем обмен: ваши научные данные в обмен на свободный проход."
        )
    }[phrase]+"\n\nТребование: "+requested
    fun encode()=listOf(encounter,speakerId,faction,variant,kind.ordinal,amount,item?.ordinal?:-1,phrase).joinToString(":")
    companion object{
        val amountSlots get()=CargoItem.values().size+2
        fun amountKey(kind:Kind,item:CargoItem?)=when(kind){Kind.CREDITS->0;Kind.INTEL->1;else->requireNotNull(item).ordinal+2}
        fun restore(raw:String?):PirateDemandOffer?=runCatching{
            val a=raw.orEmpty().split(':').map{it.toInt()}
            require(a.size==8&&a[0]>0&&a[1]>=0&&a[2] in 0..3&&a[3] in 0..1&&a[5]>0&&a[7] in 0..2)
            val kind=Kind.values()[a[4]]
            val item=CargoItem.values().getOrNull(a[6])
            require((kind==Kind.RESOURCES||kind==Kind.COMPONENTS)==(item!=null))
            PirateDemandOffer(a[0],a[1],a[2],a[3],kind,a[5],item,a[7])
        }.getOrNull()
        fun choose(encounter:Int,speakers:List<Pair<Int,Int>>,lastPortrait:Int,lastKind:Int,available:IntArray,science:Int,random:Random,lastAmounts:IntArray=IntArray(amountSlots)):PirateDemandOffer{
            val choices=speakers.flatMap{(id,faction)->(0..1).map{Triple(id,faction,it)}}
            val speaker=(choices.filter{it.second*2+it.third!=lastPortrait}.ifEmpty{choices}).random(random)
            fun lots(components:Boolean)=CargoItem.values().filter{item->
                item.tradeable&&item.price>0&&item!=CargoItem.LEGACY_COMPONENTS&&
                    (if(components)item.group==CargoGroup.COMPONENTS else item.group.ordinal<=CargoGroup.REFINED.ordinal)&&
                    available.getOrElse(item.ordinal){0}>0
            }
            val raw=lots(false);val components=lots(true)
            val kinds=mutableListOf(Kind.CREDITS)
            if(raw.isNotEmpty())kinds.add(Kind.RESOURCES)
            if(components.isNotEmpty())kinds.add(Kind.COMPONENTS)
            // Keep a reserve for research; never touch unique campaign crystals.
            if(science>=10)kinds.add(Kind.INTEL)
            val kind=kinds.filter{it.ordinal!=lastKind}.ifEmpty{kinds}.random(random)
            val item=when(kind){Kind.RESOURCES->raw.random(random);Kind.COMPONENTS->components.random(random);else->null}
            val options=when(kind){
                Kind.CREDITS->(1500..6500 step 250).toList()
                Kind.INTEL->(1..minOf(2,science-8)).toList()
                else->{
                    val lot=requireNotNull(item)
                    val upper=minOf((available[lot.ordinal]/4).coerceAtLeast(1),
                        (4000/lot.price).coerceAtLeast(1),(12000/lot.kg).coerceAtLeast(1))
                    (1..upper).toList()
                }
            }
            val previous=lastAmounts.getOrElse(amountKey(kind,item)){0}
            val amount=options.filter{it!=previous}.ifEmpty{options}.random(random)
            return PirateDemandOffer(encounter,speaker.first,speaker.second,speaker.third,kind,amount,item,(encounter-1)%3)
        }
    }
}
