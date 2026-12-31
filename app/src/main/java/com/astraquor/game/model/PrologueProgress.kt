package com.astraquor.game.model

/** Opening objectives are independent from the six existing campaigns.
 * A missing save key intentionally means an older, unrestricted campaign. */
class PrologueProgress {
    enum class Stage(val title:String,val speaker:String,val briefing:String,val objective:String) {
        LEGACY("","","",""),
        INTRO("Неизвестная галактика","АСТРА","Капитан, переход завершился аварийно. Знакомых созвездий нет. Мы находимся в неизвестной галактике, в системе без зарегистрированного владельца. Корпус и броня повреждены. Наш приоритет — выжить, восстановить М7 и найти путь домой.","Подтвердите доклад АСТРЫ."),
        REPAIR("Аварийный ремонт","Виктор Крамер","Капитан, уцелел один ремонтный дрон. На складе есть аварийный запас бронепластин. Остановите корабль и выпустите ремонтный аппарат. Начнём с восстановления повреждённого корпуса.","Восстановите не менее 600 единиц корпуса."),
        SCAN("Разведка системы","Лея Сорен","У нас нет достоверной карты местности. Активируйте сканер М7. Для дополнительной разведки можно выпустить уцелевший разведывательный дрон.","Выполните сканирование системы."),
        MINE("Первые ресурсы","Нора Хейл","Нам понадобится сырьё для восстановления корабля. Выберите обнаруженное месторождение, подлетите к нему, остановитесь и выпустите добывающий дрон.","Доставьте в трюм не менее 10 тонн руды."),
        RESTORE("Восстановление М7","Виктор Крамер","Теперь мы можем обеспечить себя материалами. Переработайте руду в мастерской, изготовьте бронепластины и продолжите ремонт корпуса и брони.","Восстановите корпус и броню до 100%."),
        READY("Корабль восстановлен","АСТРА","Основные повреждения устранены. Мы готовы покинуть систему. Изучайте соседние системы и ищите признаки разумной жизни. Наша главная цель остаётся прежней: вернуться домой.","Продолжайте главную миссию «Путь домой».")
    }
    companion object {
        const val START_SECTOR="Персей"
        const val REPAIR_POINTS=600
        const val MINED_TARGET=10
        const val START_PLATES=12
        fun initialHull(maxHull:Int)=maxHull*75/100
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
