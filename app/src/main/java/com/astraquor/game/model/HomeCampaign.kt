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
        const val FINALE="Все тридцать кристаллов совпали. Бортовой компьютер восстановил координаты Солнечной системы и чертёж дальнего прыжкового двигателя «Горизонт». Впервые после исчезновения экспедиция знает, где находится дом.\n\nАСТРА: Координаты подтверждены. Солнечная система найдена.\nЛея Сорен: Земля... Наконец-то.\nЭрик Вальд: Чертёж «Горизонта» готов. Теперь нам нужны материалы.\nАдриан Кросс: Мы не забудем тех, кто помог нам здесь. Но теперь у М7 есть дорога домой.\n\nГлавная миссия завершена. Соберите двигатель из собственных материалов: после монтажа он позволит преодолевать до десяти межсекторных переходов за один прыжок. Свободная игра продолжается."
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
    private val discoveryLines=listOf(
        "Сигнал повторяется через равные интервалы. Это не похоже на естественный шум.",
        "В спектре есть узкая полоса, словно кто-то оставил маяк.",
        "Гравитационные измерения расходятся с картой.",
        "Сигнатура меняется при нашем приближении.",
        "На фоне помех выделяется последовательность импульсов.",
        "Датчики фиксируют необычную поляризацию.",
        "В этом районе нарушена синхронизация часов.",
        "Сигнал содержит устойчивую фазовую метку.",
        "Похоже, источник связан с древней сетью.",
        "Эта сигнатура отличается от фонового излучения.",
        "В данных заметен повторяющийся геометрический рисунок.",
        "Сканер обнаружил локальное искажение пространства.",
        "Сигнал напоминает навигационный ориентир.",
        "Частота дрейфует, но структура сохраняется.",
        "В шуме скрыта последовательность чисел.",
        "Источник реагирует на изменение частоты сканера.",
        "Наблюдаем необычную задержку отражённого сигнала.",
        "Сигнатура имеет несколько независимых компонентов.",
        "Датчики регистрируют устойчивый энергетический след.",
        "Возможна связь с межзвёздной системой отсчёта.",
        "Сигнал повторяет часть известного протокола.",
        "В пространстве обнаружена область фазового сдвига.",
        "Излучение несёт признаки искусственной модуляции.",
        "Сканер выделил скрытый канал передачи.",
        "Источник сохраняет стабильность вопреки помехам.",
        "Похоже, здесь записана часть навигационной сетки.",
        "Обнаружена необычная корреляция между датчиками.",
        "Сигнал содержит контрольную последовательность.",
        "В данных прослеживается древний стандарт кодирования.",
        "Эта сигнатура может дополнить наш архив координат."
    )
    private val studyLines=listOf(
        "Первый анализ показывает, что код не случаен.",
        "Выделена опорная частота для сверки архива.",
        "Уточнена модель пространственного искажения.",
        "Получена поправка к фазовой синхронизации.",
        "Импульсная последовательность сохранена.",
        "Поляризационная карта добавлена в архив.",
        "Восстановлена поправка к измерению времени.",
        "Фазовая метка успешно прочитана.",
        "Обнаружена ссылка на навигационный узел.",
        "Фоновый шум отделён от полезных данных.",
        "Геометрический шаблон переведён в числовой код.",
        "Записана модель локального поля.",
        "Извлечён навигационный параметр.",
        "Компенсирован частотный дрейф.",
        "Числовая последовательность проверена.",
        "Получена характеристика отклика источника.",
        "Измерена задержка распространения.",
        "Компоненты сигнала разделены.",
        "Энергетическая сигнатура занесена в базу.",
        "Уточнена система отсчёта.",
        "Протокол сопоставлен с архивными данными.",
        "Фазовый сдвиг учтён в расчётах.",
        "Модуляция успешно декодирована.",
        "Скрытый канал прочитан.",
        "Контроль стабильности пройден.",
        "Фрагмент сетки сохранён.",
        "Корреляция измерений подтверждена.",
        "Контрольная сумма совпала.",
        "Формат древнего кода определён.",
        "Навигационный фрагмент успешно восстановлен."
    )
    fun discoveryDialogue(site:ResearchSite):String{
        val i=fragmentNumber(site)-1
        if(i !in discoveryLines.indices)return ""
        return listOf("АСТРА","Лея Сорен","Эрик Вальд","Адриан Кросс")[i%4]+": "+discoveryLines[i]+"\nАСТРА: сигнатура «"+site.kind.title+"» внесена в журнал."
    }
    fun studyDialogue(site:ResearchSite):String{
        val i=fragmentNumber(site)-1
        if(i !in studyLines.indices)return ""
        return listOf("Лея Сорен","Эрик Вальд","Адриан Кросс","АСТРА")[i%4]+": "+studyLines[i]+"\nАСТРА: "+fragmentLabel(site)
    }
    fun milestone():String?=when(progress){
        1->"Лея Сорен: Это не просто запись. В кристалле два независимых слоя данных.\nЭрик Вальд: Один описывает координаты, второй — устройство генератора поля.\nАСТРА: Подтверждаю. Остальные фрагменты могут восстановить оба архива.\nАдриан Кросс: Тогда у нас появился маршрут. Продолжаем поиски."
        10->"АСТРА: Десять кристаллов объединены. Треть архива восстановлена.\nЛея Сорен: Эти узлы образуют единую сеть, а не отдельные маяки.\nЭрик Вальд: Схема двигателя начинает обретать форму, но без остальных частей запуск невозможен.\nАдриан Кросс: Значит, продолжаем. Теперь мы знаем, что ищем."
        20->"Эрик Вальд: Двадцать фрагментов. Контуры навигации и генератора согласуются.\nЛея Сорен: Мы уже можем исключить тысячи ложных координат.\nАСТРА: Для точного определения Солнечной системы необходимы оставшиеся десять кристаллов.\nАдриан Кросс: Не будем рисковать на последнем отрезке. Проверяем каждый источник."
        REQUIRED->"АСТРА: Все тридцать кристаллов получены. Контрольные последовательности совпадают.\nЭрик Вальд: Чертёж полный. Осталось восстановить исходную конфигурацию.\nЛея Сорен: Возможно, через несколько минут мы узнаем, где Земля.\nАдриан Кросс: АСТРА, подготовь архив к расшифровке.\nАСТРА: Готово. Откройте задание «Путь домой» или научный архив."
        else->null
    }
}
