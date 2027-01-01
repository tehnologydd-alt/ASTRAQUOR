package com.astraquor.game.ui

import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.view.Gravity
import android.widget.FrameLayout
import android.view.ViewGroup
import android.widget.TextView
import com.astraquor.game.model.*
import com.astraquor.game.model.PrologueProgress.Stage

/** Only the opening campaign is guided. The actual simulation, not a timer or a
 * second mission counter, determines whether an action has succeeded. */
internal fun <T:View> T.tutorial(key:String):T=apply{tag="astra-guide:"+key}

internal object TutorialCoach{
    private data class Step(val page:String,val message:String,val keys:List<String>,val tour:Boolean=false)
    private val tourStops=listOf(
        "Ангар" to "Корабль: состояние М7, модули, улучшения, реакторы и запасы оснащения.",
        "Вооружение" to "Вооружение: турели, пусковые установки и ракеты. Пустые места закрыты заглушками.",
        "Генераторы щитов" to "Защита: генераторы щитов, броня и их модернизация.",
        "Двигатели" to "Двигатели: скорость, манёвренность и параметры движения М7.",
        "Дроны" to "Дроны: запуск, отзыв, состояние и пополнение добывающих, разведчиков и ремонтников.",
        "Ангарные отсеки" to "Авиация: палубные истребители, осмотр и модернизация класса.",
        "Бортовой ИИ" to "Производство: чертежи, план ИИ, линии, переработка и лаборатория.",
        "Экипаж" to "Экипаж: специалисты, их опыт и бонусы к системам М7.",
        "Фракции" to "Фракции: сведения, репутация и разрешения появятся после контакта.",
        "Карта сектора" to "Карта: объекты сектора, соседние системы, ресурсы и сканеры.",
        "Задания" to "Задания: «Путь домой», сюжетные миссии, контракты и доклады экипажа.",
        "Грузовой трюм" to "Трюм: сырьё и грузы. Склад: материалы и изделия. Отсеки: распределение места.",
        "Журнал" to "Журнал: события экспедиции. База данных: сведения и 3D-осмотр объектов.",
        "Настройки" to "Настройки: звук, управление и параметры игры. Сохранение — на главной."
    )
    private fun tour(s:GameState,waitingForPlates:Boolean=false):Step?{
        if(s.battle||s.pirateDemand||s.wormhole.active||s.pose.speed!=0||s.autopilot.active)return null
        if(s.prologue.stage !in listOf(Stage.REPAIR,Stage.SCAN,Stage.MINE,Stage.RESTORE))return null
        if(!waitingForPlates&&!s.mining.active&&!s.repairDrone.active&&s.workshop.jobs.none{it!=null})return null
        val index=s.prologue.tourIndex
        val stop=tourStops.getOrNull(index)?:return null
        return Step(stop.first,"Обзор М7 "+(index+1)+"/"+tourStops.size+" · "+stop.second,listOf("tour-next"),true)
    }
    private fun droneLesson(s:GameState):Step?{
        if(!s.miningDroneLessonPending)return null
        val item=CargoItem.MINING_DRONE
        if(s.unreservedPacked(item)>0){
            if(s.mining.active)return step("Дроны","Новый дрон готов. Отзовите добывающих, чтобы пополнить их группу.","drone-launch:1","drone-tab:1")
            if(s.replaceableAirframes(item)>0)return step("Дроны","Добывающие → «Пополнить»: разместите новый дрон в свободном ангаре.","drone-replenish","drone-tab:1")
            if(s.pose.speed!=0||s.autopilot.active)return step("Полёт","Остановите М7, чтобы разместить новый дрон в ангаре.","stop")
            return null
        }
        if(s.miningDroneJobActive){
            if(!s.prologue.miningDroneLineSeen)return step("Производственные линии","Откройте «Производство» → «Линии»: сборка нового дрона займёт время.")
            return null
        }
        if(s.canManufacture(item)>0)return step("Бортовой ИИ","Чертежи → Изделия → Добывающий дрон. Выберите 1 партию и нажмите «Изготовить».","drone-batch","drone-build","drone-recipe","drone-recipe-category")
        return null
    }
    private fun step(page:String,message:String,vararg keys:String)=Step(page,message,keys.toList())
    private fun wait(message:String)=step("",message)
    private fun mining(s:GameState):Step=when{
        s.mining.active->wait("Добывающие дроны работают. Дождитесь доставки руды.")
        s.autopilot.active->wait("М7 следует к месторождению. Дождитесь остановки.")
        (s.navigationContact==null||s.navigationContact?.depleted==true)&&s.recommendedRepairDeposit()==null&&s.scout.active->
            wait("Разведчик исследует удалённые участки. Новые месторождения появятся на карте.")
        (s.navigationContact==null||s.navigationContact?.depleted==true)&&s.recommendedRepairDeposit()==null&&s.canLaunchScout&&s.survey.known(s.sector).size<s.survey.all(s.sector).size->
            step("Дроны","Сканер охватывает только радар М7. Откройте «Разведчики» и нажмите «ВЫПУСТИТЬ».","drone-tab:2","drone-launch:2")
        s.navigationContact==null&&s.survey.known(s.sector).isEmpty()->
            step("Полёт","Переместитесь в другой район системы, остановитесь и выполните местное сканирование.","scan")
        s.navigationContact==null->step("Сканер","Выберите золотую метку нужного месторождения.", "resource-mark","resource-map","resource-pick")
        s.canLaunchDrones->step("Сканер","Выпустите добывающие дроны через карту ресурсов.","resource-auto")
        else->step("Сканер","Нажмите «Лететь к цели». После остановки выпустите дроны.","resource-auto","resource-mark","resource-map")
    }
    private fun repair(s:GameState):Step=when{
        s.repairDrone.active->wait("Ремонтный дрон работает. Следите за корпусом и запасом пластин.")
        s.pose.speed!=0||s.autopilot.active->step("Полёт","Остановите М7 перед запуском ремонтного дрона.","stop")
        s.canLaunchRepair->step("Дроны","Откройте «Ремонтные» и нажмите «ВЫПУСТИТЬ».","drone-launch:3","drone-tab:3")
        else->wait("Проверьте наличие ремонтного дрона и бронепластин на складе.")
    }
    private fun objective(s:GameState):Step?{
        if(!s.prologue.active||s.prologue.stage==Stage.COMPLETE||s.prologue.briefingPending||s.hp<=0)return null
        val plates=CargoItem.ARMOR_PANEL.ordinal
        if(s.pirateDemand)return step("Полёт","Откройте входящую связь пиратов.","pirate-demand","target-tab:0")
        if(s.battle&&s.prologue.stage!=Stage.PIRATES)return step("Полёт","Завершите бой. Обучение продолжится после угрозы.","auto-fire")
        // A production run can have many two-plate batches. Preserve the
        // current tour until no useful follow-up batch can proceed.
        if(s.repairProductionPending)
            return tour(s,waitingForPlates=true)?:wait("Мастерская готовит запас бронепластин. После завершения производства выпустите ремонтный дрон.")
        // Ore arrives in small deliveries. If the workshop temporarily runs
        // out of feedstock while mining continues, don't interrupt the tour
        // for an incomplete repair reserve either.
        val plateStock=s.warehouse[plates].toLong()+s.cargo[plates]
        if(s.prologue.stage==Stage.RESTORE&&s.mining.active&&plateStock>0&&plateStock<s.prologueRepairPlates)
            tour(s)?.let{return it}
        val primary=when(s.prologue.stage){
            Stage.REPAIR->if(!s.prologue.tutorialTasksSeen)step("Задания","Откройте «Задания» → «Путь домой».","task-home") else repair(s)
            Stage.SCAN->step("Сканер","Откройте «Карта» → «Ресурсы» и нажмите «Скан». Откроется область в пределах радара М7.","scan")
            Stage.MINE->mining(s)
            Stage.PIRATES->when{
                s.pirateDemand->step("Полёт","Откройте входящую связь пиратов.","pirate-demand","target-tab:0")
                s.battle&&!s.combat.automatic->step("Полёт","Выберите красную цель и включите «АВТООГОНЬ».","auto-fire")
                s.battle->wait("Отразите налёт. Следите за состоянием корабля.")
                else->wait("Следите за радаром и продолжайте добычу: возможен налёт пиратов.")
            }
            Stage.SALVAGE->when{
                s.pose.speed>100->step("Полёт","Остановите М7 для телепортации груза.","stop")
                s.debrisInTeleportRange().isEmpty()->step("Полёт","Приблизьтесь к трофейному контейнеру на 5 км.","target-tab:0")
                else->step("Полёт","Откройте «ГРУЗ В КОСМОСЕ» и соберите трофеи.","salvage","target-tab:0")
            }
            Stage.RESTORE->when{
                s.battle->wait("Сначала завершите бой.")
                !s.repairDrone.active&&s.warehouse[plates]>0&&s.canLaunchRepair->repair(s)
                s.warehouse[plates]==0&&s.maxTransfer(plates,true)>0->
                    step("Грузовой трюм","Выберите бронепластины, задайте количество и нажмите «На склад».","plates-quantity","plates-transfer","plates-row","cargo-components")
                droneLesson(s)!=null->droneLesson(s)
                s.technology.active==null&&TechTrack.values().all{s.technology.level(it)==1}&&TechTrack.values().any{s.canStartTechnology(it)}->
                    step("Лаборатория","Откройте лабораторию и выберите первое доступное исследование.",*TechTrack.values().filter{s.canStartTechnology(it)}.map{"research:"+it.name}.toTypedArray())
                s.repairDrone.active&&s.warehouse[plates]>0->wait("Ремонт продолжается. Дождитесь восстановления либо займитесь производством.")
                s.warehouse[plates]>0->repair(s)
                s.maxTransfer(plates,true)>0->
                    step("Грузовой трюм","Выберите бронепластины, задайте количество и нажмите «На склад».","plates-quantity","plates-transfer","plates-row","cargo-components")
                s.workshop.jobs.any{it!=null}->wait("Мастерская работает. Проверьте очередь в разделе «Линии».")
                s.canStartProductionPlan()->step("План производства","Откройте «Производство» → «План ИИ» и запустите план.","start-plan")
                else->mining(s)
            }
            Stage.READY->when{
                droneLesson(s)!=null->droneLesson(s)
                s.mining.active->step("Дроны","Отзовите добывающие дроны перед прыжком.","drone-launch:1","drone-tab:1")
                s.scout.active->step("Дроны","Отзовите разведчиков перед прыжком.","drone-launch:2","drone-tab:2")
                s.repairDrone.active->step("Дроны","Отзовите ремонтных дронов перед прыжком.","drone-launch:3","drone-tab:3")
                s.sector==PrologueProgress.START_SECTOR->step("Карта","Откройте «Карта» → «Галактика», выберите соседнюю систему и нажмите «ПРЫЖОК».","jump","galaxy-map")
                else->wait("Исследуйте систему и установите связь с местной цивилизацией.")
            }
            else->null
        }
        return if(primary?.page=="")tour(s)?:primary else primary
    }
    private fun parent(page:String)=when(page){
        "Сканер","Карта"->"Карта сектора"
        "План производства","Лаборатория","Производственные линии"->"Бортовой ИИ"
        else->page
    }
    fun popupLabel(s:GameState):String?=objective(s)?.page?.let{when(parent(it)){
        "Дроны"->"Палубная группа"
        "Карта сектора"->"Карта"
        "Задания","Грузовой трюм","Бортовой ИИ"->parent(it)
        else->null
    }}
    fun outline(t:Theme)=GradientDrawable().apply{
        setColor(0x16ffe097)
        cornerRadius=t.dp(5).toFloat()
        setStroke(t.dp(3),0xffffe097.toInt())
    }
    /** This banner lives directly in the frame, above the layout, never in
     * a weighted column. It must not resize the flight or tablet workspace. */
    private fun hint(t:Theme,page:String)=t.text("",10f,0xffffe097.toInt(),true).apply{
        background=GradientDrawable().apply{
            setColor(0xf20b1722.toInt())
            cornerRadius=t.dp(6).toFloat()
            setStroke(t.dp(1),0xffbd8648.toInt())
        }
        setPadding(t.dp(8),t.dp(4),t.dp(8),t.dp(4))
        gravity=Gravity.CENTER
        maxWidth=t.dp((t.c.resources.configuration.screenWidthDp*(if(page=="Полёт") .42f else .34f)).toInt().coerceIn(160,360))
        maxLines=3
        ellipsize=android.text.TextUtils.TruncateAt.END
        isClickable=false
        isLongClickable=false
        isFocusable=false
        elevation=t.dp(4).toFloat()
        visibility=View.GONE
    }
    fun attach(root:FrameLayout,t:Theme,s:GameState,page:String,onAdvance:()->Unit={},top:()->Int={t.dp(5)}){
        val banner=hint(t,page)
        val wrap=t.row().apply{gravity=Gravity.CENTER;visibility=View.GONE;elevation=t.dp(4).toFloat()}
        val next=tabletButton(t,"Далее ›",true){
            val step=objective(s)
            if(step?.tour==true&&step.page==page&&s.prologue.advanceTour(s.prologue.tourIndex))onAdvance()
        }.apply{tutorial("tour-next");visibility=View.GONE}
        wrap.addView(banner,android.widget.LinearLayout.LayoutParams(-2,-2))
        wrap.addView(next,android.widget.LinearLayout.LayoutParams(t.dp(68),t.compactHeight(29,25)))
        root.addView(wrap,FrameLayout.LayoutParams(-2,-2,Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply{
            topMargin=top().coerceAtLeast(0)
        })
        watch(root,wrap,banner,next,t,s,page,top)
    }
    private fun find(root:View,key:String):View?{
        if(!root.isShown)return null
        if(root.tag=="astra-guide:"+key&&root.isEnabled)return root
        if(root is ViewGroup)for(i in 0 until root.childCount){
            find(root.getChildAt(i),key)?.let{return it}
        }
        return null
    }
    private fun watch(root:FrameLayout,wrap:ViewGroup,hint:TextView,tourNext:View,t:Theme,s:GameState,page:String,top:()->Int){
        var marked:View?=null
        var previous:Drawable?=null
        fun clear(){
            marked?.foreground=previous
            marked=null;previous=null
        }
        fun refresh(){
            val instruction=if(root.isShown)objective(s) else null
            if(instruction==null){clear();wrap.visibility=View.GONE;hint.visibility=View.GONE;tourNext.visibility=View.GONE;return}
            wrap.visibility=View.VISIBLE
            hint.visibility=View.VISIBLE
            tourNext.visibility=if(instruction.tour&&page==instruction.page)View.VISIBLE else View.GONE
            val keys=when{
                instruction.page.isEmpty()->emptyList()
                page==instruction.page->instruction.keys
                page=="Полёт"->listOf("menu")
                instruction.page=="Полёт"->listOf("flight")
                else->listOf("nav:"+instruction.page,"nav:"+parent(instruction.page))
            }
            val next=keys.firstNotNullOfOrNull{find(root,it)}
            if(marked!==next){
                clear()
                if(next!=null){
                    marked=next;previous=next.foreground
                    next.foreground=outline(t)
                    if(!next.getGlobalVisibleRect(Rect()))next.post{
                        if(marked===next)next.requestRectangleOnScreen(Rect(0,0,next.width,next.height),true)
                    }
                }
            }
            val prefix=if(next!=null)"АСТРА  ›  " else "АСТРА  ·  "
            val message=prefix+instruction.message
            if(hint.text.toString()!=message)hint.text=message
            val lp=wrap.layoutParams as FrameLayout.LayoutParams
            val y=top().coerceAtLeast(0)
            if(lp.topMargin!=y){lp.topMargin=y;wrap.layoutParams=lp}
        }
        WorkshopLineUi.watch(root,::refresh)
    }
}
