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
    private data class Step(val page:String,val message:String,val keys:List<String>)
    private fun step(page:String,message:String,vararg keys:String)=Step(page,message,keys.toList())
    private fun wait(message:String)=step("",message)
    private fun mining(s:GameState):Step=when{
        s.mining.active->wait("Добывающие дроны работают. Дождитесь доставки руды.")
        s.autopilot.active->wait("М7 следует к месторождению. Дождитесь остановки.")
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
        if(!s.prologue.active||s.prologue.briefingPending||s.hp<=0)return null
        val plates=CargoItem.ARMOR_PANEL.ordinal
        return when(s.prologue.stage){
            Stage.REPAIR->if(!s.prologue.tutorialTasksSeen)step("Задания","Откройте «Задания» → «Путь домой».","task-home") else repair(s)
            Stage.SCAN->step("Сканер","Откройте «Карта» → «Ресурсы» и нажмите «Скан».","scan")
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
                s.mining.active->step("Дроны","Отзовите добывающие дроны перед прыжком.","drone-launch:1","drone-tab:1")
                s.scout.active->step("Дроны","Отзовите разведчиков перед прыжком.","drone-launch:2","drone-tab:2")
                s.repairDrone.active->step("Дроны","Отзовите ремонтных дронов перед прыжком.","drone-launch:3","drone-tab:3")
                s.sector==PrologueProgress.START_SECTOR->step("Карта","Откройте «Карта» → «Галактика», выберите соседнюю систему и нажмите «ПРЫЖОК».","jump","galaxy-map")
                else->wait("Исследуйте систему и установите связь с местной цивилизацией.")
            }
            else->null
        }
    }
    private fun parent(page:String)=when(page){
        "Сканер","Карта"->"Карта сектора"
        "План производства","Лаборатория"->"Бортовой ИИ"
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
    fun attach(root:FrameLayout,t:Theme,s:GameState,page:String,top:()->Int={t.dp(5)}){
        val banner=hint(t,page)
        root.addView(banner,FrameLayout.LayoutParams(-2,-2,Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply{
            topMargin=top().coerceAtLeast(0)
        })
        watch(root,banner,t,s,page,top)
    }
    private fun find(root:View,key:String):View?{
        if(!root.isShown)return null
        if(root.tag=="astra-guide:"+key&&root.isEnabled)return root
        if(root is ViewGroup)for(i in 0 until root.childCount){
            find(root.getChildAt(i),key)?.let{return it}
        }
        return null
    }
    private fun watch(root:FrameLayout,hint:TextView,t:Theme,s:GameState,page:String,top:()->Int){
        var marked:View?=null
        var previous:Drawable?=null
        fun clear(){
            marked?.foreground=previous
            marked=null;previous=null
        }
        fun refresh(){
            val instruction=if(root.isShown)objective(s) else null
            if(instruction==null){clear();hint.visibility=View.GONE;return}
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
            val lp=hint.layoutParams as FrameLayout.LayoutParams
            val y=top().coerceAtLeast(0)
            if(lp.topMargin!=y){lp.topMargin=y;hint.layoutParams=lp}
            if(hint.visibility!=View.VISIBLE)hint.visibility=View.VISIBLE
        }
        WorkshopLineUi.watch(root,::refresh)
    }
}
