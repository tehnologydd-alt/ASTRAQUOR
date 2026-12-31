package com.astraquor.game.model

/** Opening objectives are independent from the six existing campaigns.
 * A missing save key intentionally means an older, unrestricted campaign. */
class PrologueProgress {
    enum class Stage(val title:String,val speaker:String,val briefing:String,val objective:String) {
        LEGACY("","","",""),
        INTRO("Неизвестная галактика","АСТРА","Капитан, переход завершился аварийно. Знакомых созвездий нет. Мы находимся в неизвестной галактике, в системе без зарегистрированного владельца. Корпус и броня повреждены. Наш приоритет — выжить, восстановить М7 и найти путь домой.\n\nОткройте командный центр → «Задания» → «Путь домой». Здесь отображаются текущий этап обучения и главная миссия. «Доклад экипажа» позволяет повторить инструкции.","Подтвердите доклад АСТРЫ."),
        REPAIR("Аварийный ремонт","Виктор Крамер","Капитан, уцелел один ремонтный дрон. На складе есть аварийный запас бронепластин. \n1. В режиме полёта нажмите «СТОП» и дождитесь остановки М7.\n2. Откройте командный центр → «Дроны» → «Ремонтные».\n3. Нажмите «ВЫПУСТИТЬ». Дрон начнёт ремонт корпуса, расходуя бронепластины со склада.\n4. Дождитесь восстановления первых 600 единиц корпуса.","Восстановите не менее 600 единиц корпуса."),
        SCAN("Разведка системы","Лея Сорен","У нас нет достоверной карты местности. \n1. Откройте командный центр → «Карта» → «Ресурсы».\n2. Нажмите «Скан» (расход энергии указан на кнопке). Месторождения появятся на карте.\n3. Для дополнительной разведки: «Дроны» → «Разведчики» → «ВЫПУСТИТЬ».\nАСТРА рассчитает материалы и выделит подходящие месторождения золотым цветом.","Выполните сканирование системы."),
        MINE("Первые ресурсы","Нора Хейл","Нам понадобится сырьё для восстановления корабля. \n1. Откройте «Карта» → «Ресурсы». АСТРА отметит подходящее месторождение.\n2. Выберите золотую метку, при необходимости нажмите «Отметить цель», затем «Лететь к цели».\n3. После остановки откройте «Дроны» → «Добывающие» → «ВЫПУСТИТЬ» или нажмите «Выпустить дроны» на карте ресурсов.\n4. Дрон доставит руду в трюм. Первые 10 тонн завершат этап добычи; продолжайте собирать сырьё по плану АСТРЫ.","Доставьте в трюм не менее 10 тонн руды."),
        RESTORE("Восстановление М7","Виктор Крамер","Теперь мы можем обеспечить себя материалами. \n1. Откройте «Производство» → «План ИИ». АСТРА рассчитала запас бронепластин.\n2. Проверьте недостающее сырьё. Добудьте железную и никелевую руду через «Карта» → «Ресурсы».\n3. Нажмите «Запустить план», когда есть материалы. Мастерская изготовит сталь, никелевый сплав и пластины. В «Линии» виден ход работы.\n4. Остановите М7 → «Дроны» → «Ремонтные» → «ВЫПУСТИТЬ». Повторяйте до полного восстановления корпуса и брони.","Восстановите корпус и броню до 100%."),
        READY("Корабль восстановлен","АСТРА","Основные повреждения устранены. Мы готовы покинуть систему. Откройте «Карта» → «Галактика», выберите доступную соседнюю систему и используйте переход. Изучайте системы сканером и ищите признаки разумной жизни. Наша главная цель остаётся прежней: вернуться домой.","Продолжайте главную миссию «Путь домой».")
    }
    companion object {
        const val START_SECTOR="Персей"
        const val REPAIR_POINTS=600
        const val MINED_TARGET=10
        const val START_PLATES=12
        fun initialHull(maxHull:Int)=maxHull*75/100
        fun repairPlates(hullDeficit:Int,armorDeficit:Int,bonus:Int):Int{
            val hull=(RepairDrone.HULL_POINTS*(100+bonus)/100).coerceAtLeast(1)
            val armor=(RepairDrone.ARMOR_POINTS*(100+bonus)/100).coerceAtLeast(1)
            return ((hullDeficit.coerceAtLeast(0)+hull-1)/hull+(armorDeficit.coerceAtLeast(0)+armor-1)/armor).coerceAtMost(ProductionPlanner.MAX_TARGET)
        }
    }
    var stage=Stage.LEGACY
        private set
    var briefingPending=false
        private set
    val active get()=stage!=Stage.LEGACY
    fun start(){stage=Stage.INTRO;briefingPending=true}
    fun acknowledge(){
        if(!briefingPending)return
        briefingPending=false
        if(stage==Stage.INTRO){stage=Stage.REPAIR;briefingPending=true}
    }
    fun advance(hp:Int,maxHull:Int,armor:Int,maxArmor:Int,scanned:Boolean,mined:Int):Boolean{
        if(briefingPending||hp<=0)return false
        val next=when(stage){
            Stage.REPAIR->if(hp>=initialHull(maxHull)+REPAIR_POINTS)Stage.SCAN else null
            Stage.SCAN->if(scanned)Stage.MINE else null
            Stage.MINE->if(mined>=MINED_TARGET)Stage.RESTORE else null
            Stage.RESTORE->if(hp>=maxHull&&armor>=maxArmor)Stage.READY else null
            else->null
        }?:return false
        stage=next;briefingPending=true;return true
    }
    fun encode()=stage.name+":"+if(briefingPending)"1" else "0"
    fun restore(value:String?){
        val parts=value?.split(':').orEmpty()
        stage=Stage.values().firstOrNull{it.name==parts.firstOrNull()}?:Stage.LEGACY
        briefingPending=active&&parts.getOrNull(1)=="1"
        if(stage==Stage.INTRO)briefingPending=true
    }
}
