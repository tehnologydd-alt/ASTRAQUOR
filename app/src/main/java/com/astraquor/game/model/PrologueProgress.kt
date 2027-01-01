package com.astraquor.game.model

/** Opening objectives are independent from the six existing campaigns.
 * A missing save key intentionally means an older, unrestricted campaign. */
class PrologueProgress {
    enum class Stage(val title:String,val speaker:String,val briefing:String,val objective:String) {
        LEGACY("","","",""),
        INTRO("Неизвестная галактика","АСТРА","Капитан, переход завершился аварийно. Знакомых созвездий нет. Мы находимся в неизвестной галактике, в системе без зарегистрированного владельца. Корабль неподвижен. Корпус и броня повреждены. Наш приоритет — выжить, восстановить М7 и найти путь домой.\n\nОткройте командный центр → «Задания» → «Путь домой». Здесь отображаются текущий этап обучения и главная миссия. «Доклад экипажа» позволяет повторить инструкции.","Подтвердите доклад АСТРЫ."),
        REPAIR("Аварийный ремонт","Виктор Крамер","Капитан, уцелел один ремонтный дрон. На складе есть аварийный запас бронепластин. \n1. М7 неподвижен после перехода. Если вы уже начали движение, нажмите «СТОП».\n2. Откройте командный центр → «Дроны» → «Ремонтные».\n3. Нажмите «ВЫПУСТИТЬ». Дрон начнёт ремонт корпуса, расходуя бронепластины со склада.\n4. Дождитесь восстановления первых 600 единиц корпуса.","Восстановите не менее 600 единиц корпуса."),
        SCAN("Разведка системы","Лея Сорен","У нас нет достоверной карты местности. \n1. Откройте командный центр → «Карта» → «Ресурсы».\n2. Нажмите «Скан» (расход энергии указан на кнопке). На карте появятся только месторождения в радиусе радара М7.\n3. Для разведки дальних районов: «Дроны» → «Разведчики» → «ВЫПУСТИТЬ». Разведчик обследует систему в полёте. Можно также перелететь в новый район и снова выполнить сканирование.\nАСТРА рассчитает материалы и выделит подходящие месторождения золотым цветом.","Выполните сканирование системы."),
        MINE("Первые ресурсы","Нора Хейл","Нам понадобится сырьё для восстановления корабля. \n1. Откройте «Карта» → «Ресурсы». АСТРА отметит подходящее разведанное месторождение. Если нужного сырья нет, выпустите разведчика или смените район и повторите сканирование.\n2. Выберите золотую метку, при необходимости нажмите «Отметить цель», затем «Лететь к цели».\n3. После остановки откройте «Дроны» → «Добывающие» → «ВЫПУСТИТЬ» или нажмите «Выпустить дроны» на карте ресурсов.\n4. Дрон доставит руду в трюм. После первых 10 тонн продолжайте добычу по плану АСТРЫ. Если поступит сигнал бедствия, вы можете помочь разведчику.","Доставьте в трюм не менее 10 тонн руды."),
        PIRATES("Первый налёт","Кира Восс","Капитан, в этом районе могут действовать пираты. Держите вооружение готовым: неизвестные контакты могут потребовать груз или атаковать.\n1. Подтвердите доклад и вернитесь в «Полёт».\n2. Нажмите «СТОП»; при необходимости отзовите добывающий дрон.\n3. Выберите красную цель на радаре или в пространстве. Включите «АВТООГОНЬ». Используйте установленные турели; при необходимости — ракеты.\n4. Уничтожьте налётчика. После боя мы проверим его груз.","Отразите нападение пирата."),
        SALVAGE("Трофеи первого боя","Эрик Вальд","Капитан, налёт отражён. Мы не можем долго находиться на одном месте: сигнал боя могли принять другие пираты. Нам нужно ускорить восстановление М7.\n\nАСТРА обнаружила груз с бронепластинами, рудой и деталями для дронов.\n1. Остановитесь в пределах 5 км от контейнера.\n2. В полёте откройте список целей → «Груз в космосе». Выберите контейнер и нажмите «Собрать выбранные».\n3. Откройте «Трюм» → «Детали» → «Бронепластина». Выберите количество и нажмите «На склад», чтобы обеспечить ремонтного дрона запасом.\n4. Из трофейных компонентов изготовим второй добывающий дрон: «Производство» → «Чертежи» → «Изделия» → «Добывающий дрон». Выберите одну партию, нажмите «Изготовить». После завершения в «Дроны» → «Добывающие» нажмите «Пополнить». АСТРА проведёт вас по шагам.","Соберите трофейный груз."),
        RESTORE("Восстановление М7","Виктор Крамер","Теперь мы можем обеспечить себя материалами. \n1. Откройте «Производство» → «План ИИ». АСТРА рассчитала запас бронепластин.\n2. Проверьте недостающее сырьё. Добудьте железную и никелевую руду через «Карта» → «Ресурсы».\n3. Нажмите «Запустить план», когда есть материалы. Мастерская изготовит сталь, никелевый сплав и пластины. В «Линии» виден ход работы.\n4. Дождитесь, пока мастерская закончит обеспеченную материалами серию бронепластин. В это время АСТРА проведёт обзор командного центра. Затем остановите М7 → «Дроны» → «Ремонтные» → «ВЫПУСТИТЬ». Повторяйте до полного восстановления корпуса и брони.","Восстановите корпус и броню до 100%."),
        READY("В неизвестность","АСТРА","Основные повреждения устранены. М7 готов к межзвёздному перелёту.\n1. Отзовите все дроны и истребители и дождитесь их возвращения в ангар.\n2. Откройте командный центр → «Карта» → «Галактика». Серые метки — неисследованные соседние системы, бирюзовый контур — доступность прыжка.\n3. Выберите соседнюю систему и нажмите «ПРЫЖОК». После прибытия откроются её сведения и новые соседи.\n4. Используйте «Карта» → «Ресурсы» → «Скан», чтобы найти месторождения и сигнатуры поблизости. Для дальних районов используйте разведчики. Если обнаружим цивилизацию, постараемся установить связь.\n5. Научные данные поступают в «Производство» → «Лаборатория». Выберите направление, чтобы изучить новые технологии М7.","Совершите прыжок и установите первый контакт с цивилизацией."),
        COMPLETE("Первый контакт установлен","АСТРА","Мы установили связь с местной цивилизацией. Теперь изучайте галактику, разрешения, задания фракций и аномалии. Наша главная цель — найти путь домой.","Продолжайте главную миссию «Путь домой».")
    }
    companion object {
        const val START_SECTOR="Персей"
        const val REPAIR_POINTS=600
        const val MINED_TARGET=10
        const val PIRATE_FALLBACK_SECONDS=900.0
        const val PIRATE_WAIT_SECONDS=45.0
        const val START_PLATES=12
        const val TOUR_STOPS=14
        fun initialHull(maxHull:Int)=maxHull*75/100
        fun repairPlates(hullDeficit:Int,armorDeficit:Int,bonus:Int):Int{
            val hull=(RepairDrone.HULL_POINTS*(100+bonus)/100).coerceAtLeast(1)
            val armor=(RepairDrone.ARMOR_POINTS*(100+bonus)/100).coerceAtLeast(1)
            return ((hullDeficit.coerceAtLeast(0)+hull-1)/hull+(armorDeficit.coerceAtLeast(0)+armor-1)/armor).coerceAtMost(ProductionPlanner.MAX_TARGET)
        }
    }
    var tourIndex=0
        private set
    var miningDroneLessonDone=false
        private set
    var miningDroneLineSeen=false
        private set
    fun advanceTour(expected:Int):Boolean{
        if(!active||briefingPending||stage !in listOf(Stage.REPAIR,Stage.SCAN,Stage.MINE,Stage.RESTORE)||tourIndex!=expected||tourIndex>=TOUR_STOPS)return false
        tourIndex++;return true
    }
    fun markMiningDroneLineSeen():Boolean{
        if(!active||miningDroneLineSeen||miningDroneLessonDone)return false
        miningDroneLineSeen=true;return true
    }
    fun completeMiningDroneLesson():Boolean{
        if(!active||miningDroneLessonDone)return false
        miningDroneLessonDone=true;return true
    }
    var tutorialTasksSeen=false
        private set
    fun markTutorialTasksSeen():Boolean{
        if(stage!=Stage.REPAIR||tutorialTasksSeen)return false
        tutorialTasksSeen=true;return true
    }
    var stage=Stage.LEGACY
        private set
    var briefingPending=false
        private set
    var pirateLootId:Int?=null
        private set
    var pirateSalvaged=false
        private set
    private var pirateIntroduced=false
    var pirateWaitUntil:Double?=null
        private set
    val acceptsFirstPirate get()=!pirateSalvaged&&pirateLootId==null&&stage in listOf(Stage.MINE,Stage.PIRATES,Stage.RESTORE)
    fun beginPirateWait(now:Double):Boolean{
        if(stage!=Stage.PIRATES||pirateWaitUntil!=null)return false
        pirateWaitUntil=now+PIRATE_WAIT_SECONDS;return true
    }
    fun pirateFallbackDue(now:Double)=stage==Stage.PIRATES&&pirateWaitUntil?.let{now>=it}==true
    fun raidReady(storyResolved:Boolean,storyEngaged:Boolean,now:Double)=
        storyResolved||(!storyEngaged&&now>=PIRATE_FALLBACK_SECONDS)
    val laboratoryUnlocked get()=navigationUnlocked||stage==Stage.SALVAGE||stage==Stage.RESTORE
    val active get()=stage!=Stage.LEGACY
    private val visited=linkedSetOf<String>()
    private val contacted=linkedSetOf<Int>()
    val navigationUnlocked get()=!active||stage==Stage.READY||stage==Stage.COMPLETE
    fun visit(name:String):Boolean=active&&GalaxyCatalog.find(name)!=null&&visited.add(name)
    fun visited(name:String)=!active||name in visited
    fun visibleSystems(current:String):Set<String>{
        if(!active)return GalaxyCatalog.systems.mapTo(linkedSetOf()){it.name}
        val result=linkedSetOf<String>();val sources=visited+current
        for(name in sources){result.add(name);GalaxyCatalog.neighbours(name).forEach{result.add(it.name)}}
        return result
    }
    fun factionKnown(faction:Int)=!active||faction in contacted
    fun contact(faction:Int):Boolean{
        if(!active||!navigationUnlocked||faction !in 0..3||!contacted.add(faction))return false
        if(stage==Stage.READY){stage=Stage.COMPLETE;briefingPending=false}
        return true
    }
    fun start(){tourIndex=0;miningDroneLessonDone=false;miningDroneLineSeen=false;tutorialTasksSeen=false;visited.clear();contacted.clear();pirateLootId=null;pirateSalvaged=false;pirateIntroduced=false;pirateWaitUntil=null;stage=Stage.INTRO;briefingPending=true;visit(START_SECTOR)}
    fun acknowledge(){
        if(!briefingPending)return
        briefingPending=false
        if(stage==Stage.INTRO){stage=Stage.REPAIR;briefingPending=true}
    }
    fun pirateDefeated(lootId:Int?):Boolean{
        if(!acceptsFirstPirate)return false
        pirateLootId=lootId;pirateSalvaged=lootId==null;pirateIntroduced=true
        stage=Stage.SALVAGE;briefingPending=true;return true
    }
    fun pirateLootCollected(id:Int):Boolean{
        if(id!=pirateLootId||pirateSalvaged)return false
        pirateSalvaged=true;return true
    }
    fun advance(hp:Int,maxHull:Int,armor:Int,maxArmor:Int,scanned:Boolean,mined:Int,pirateReady:Boolean=true):Boolean{
        if(briefingPending||hp<=0)return false
        val next=when(stage){
            Stage.REPAIR->if(hp>=initialHull(maxHull)+REPAIR_POINTS)Stage.SCAN else null
            Stage.SCAN->if(scanned)Stage.MINE else null
            Stage.MINE->if(mined>=MINED_TARGET&&pirateReady)Stage.PIRATES else null
            Stage.SALVAGE->if(pirateSalvaged)Stage.RESTORE else null
            Stage.RESTORE->if(hp>=maxHull&&armor>=maxArmor)Stage.READY else if(!pirateIntroduced&&mined>=MINED_TARGET&&pirateReady)Stage.PIRATES else null
            else->null
        }?:return false
        stage=next;if(next==Stage.PIRATES)pirateIntroduced=true;briefingPending=true;return true
    }
    fun encode()=stage.name+":"+(if(briefingPending)"1" else "0")+":"+visited.mapNotNull{GalaxyCatalog.find(it)?.id}.sorted().joinToString(",")+":"+contacted.sorted().joinToString(",")+":"+(pirateLootId?:-1)+":"+(if(pirateSalvaged)1 else 0)+":"+(if(pirateIntroduced)1 else 0)+":"+(pirateWaitUntil?:-1.0)+":"+(if(tutorialTasksSeen)1 else 0)+":"+tourIndex+":"+(if(miningDroneLessonDone)1 else 0)+":"+(if(miningDroneLineSeen)1 else 0)
    fun restore(value:String?){
        val parts=value?.split(':').orEmpty()
        stage=Stage.values().firstOrNull{it.name==parts.firstOrNull()}?:Stage.LEGACY
        briefingPending=active&&parts.getOrNull(1)=="1"
        pirateLootId=parts.getOrNull(4)?.toIntOrNull()?.takeIf{it>0}
        pirateSalvaged=parts.getOrNull(5)=="1"
        pirateIntroduced=parts.getOrNull(6)=="1"||stage==Stage.PIRATES||stage==Stage.SALVAGE
        pirateWaitUntil=parts.getOrNull(7)?.toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0.0}
        tutorialTasksSeen=parts.getOrNull(8)?.let{it=="1"}?: (stage!=Stage.INTRO&&stage!=Stage.REPAIR)
        tourIndex=parts.getOrNull(9)?.toIntOrNull()?.coerceIn(0,TOUR_STOPS)?:0
        miningDroneLessonDone=parts.getOrNull(10)=="1"
        miningDroneLineSeen=parts.getOrNull(11)=="1"
        visited.clear();contacted.clear()
        if(active){
            visit(START_SECTOR)
            parts.getOrNull(2)?.split(',')?.mapNotNull{it.toIntOrNull()}?.forEach{GalaxyCatalog.systems.getOrNull(it)?.let{system->visit(system.name)}}
            parts.getOrNull(3)?.split(',')?.mapNotNull{it.toIntOrNull()}?.filter{it in 0..3}?.let{contacted.addAll(it)}
        }
        if(stage==Stage.INTRO)briefingPending=true
    }
}
