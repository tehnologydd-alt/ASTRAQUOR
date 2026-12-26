package com.astraquor.game.ui

import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.astraquor.game.render.FleetTrial
import com.astraquor.game.render.FleetTrialPath
import com.astraquor.game.render.RaceFleet
import com.astraquor.game.render.CivilianFleet

/** Transparent central viewport; test controls do not mutate player state. */
class FleetTrialView(private val t:Theme,private val trial:FleetTrial,exit:()->Unit):FrameLayout(t.c){
    private val title=t.text("",15f,t.cyan,true)
    private val phase=t.text("",12f,t.white,true)
    private val arms=t.text("",11f,t.white,true)
    private val fit=t.text("",11f,t.white)
    private val configuration=t.button("Комплект: штатный"){trial.nextConfiguration();refresh()}
    private val speed=t.text("",12f,t.gold,true)
    private val shipCount=if(trial.snapshot()?.civilian==true)CivilianFleet.COUNT else 6
    private val maxProgress=shipCount*250
    private val progress=HudMeter(t,when(trial.snapshot()?.faction){1->0xff54dfff.toInt();2->0xffffc873.toInt();3->0xffb58cff.toInt();else->0xffff656c.toInt()},maxProgress)
    private val pause=t.button("Пауза"){trial.togglePause();refresh()}
    private val next=t.button("Следующий"){trial.next();refresh()}
    private val inspect=t.button("Вид: авто"){trial.cycleInspection();refresh()}
    private val updater=object:Runnable{
        override fun run(){refresh();postDelayed(this,120)}
    }
    init{
        val header=t.column().apply{
            background=t.panel();setPadding(t.dp(6),t.dp(3),t.dp(6),t.dp(4))
        }
        val line=t.row()
        line.addView(title,LinearLayout.LayoutParams(0,-2,1f))
        line.addView(t.button("Выйти из теста"){exit()},LinearLayout.LayoutParams(t.dp(118),t.dp(38)))
        header.addView(line)
        val telemetry=t.row()
        telemetry.addView(phase,LinearLayout.LayoutParams(0,-2,1f))
        telemetry.addView(speed)
        header.addView(telemetry)
        header.addView(arms)
        header.addView(fit)
        header.addView(progress,LinearLayout.LayoutParams(-1,t.dp(5)))
        addView(header,LayoutParams(-1,-2,Gravity.TOP).apply{setMargins(t.dp(6),t.dp(5),t.dp(6),0)})
        val footer=t.row().apply{
            background=t.panel();setPadding(t.dp(4),t.dp(3),t.dp(4),t.dp(3))
        }
        footer.addView(pause,LinearLayout.LayoutParams(0,t.dp(40),1f))
        footer.addView(next,LinearLayout.LayoutParams(0,t.dp(40),1f))
        footer.addView(inspect,LinearLayout.LayoutParams(0,t.dp(40),1f))
        footer.addView(configuration,LinearLayout.LayoutParams(0,t.dp(40),1.2f))
        footer.addView(t.button("Начать заново"){trial.restart();refresh()},LinearLayout.LayoutParams(0,t.dp(40),1f))
        addView(footer,LayoutParams(-1,-2,Gravity.BOTTOM).apply{setMargins(t.dp(6),0,t.dp(6),t.dp(5))})
        refresh()
    }
    private fun refresh(){
        val f=trial.snapshot()?:return
        val fleet=if(f.civilian)CivilianFleet.ships(f.faction) else RaceFleet.ships(f.faction)
        title.text=(if(f.civilian)"ГРАЖДАНСКИЙ ПОЛИГОН" else "ПОЛИГОН")+"  /  "+(f.index+1)+"/"+shipCount+"  ·  "+fleet[f.index].name
        phase.text=if(f.finished)"Тест завершён · "+shipCount+" из "+shipCount else
            (if(f.paused)"Пауза · " else "")+(if(fleet[f.index].miningHeads.isNotEmpty()&&f.sample.time in 6f..9f)"Проверка добывающих лазеров" else f.sample.phase)+" · "+f.sample.time.toInt()+"/25 с"
        run{
            val ship=fleet[f.index]
            val top=ship.hardpoints.count{!it.inverted}
            val bottom=ship.hardpoints.count{it.inverted}
            val side=if(f.sample.time>=12.5f&&bottom>0)"НИЗ" else "ВЕРХ"
            arms.text="Турели: верх $top · низ $bottom   |   Шахты: ${ship.missileCells.size}/4   |   Проверка: $side"+if(ship.miningHeads.isNotEmpty())" · Добывающих лазеров: ${ship.miningHeads.size}" else if(ship.miningHangar!=null){
                val flights=com.astraquor.game.model.NpcMiningDroneOps.flights(f.sample.time.toDouble(),window=FleetTrialPath.DURATION.toDouble())
                " · ДРОНЫ ${flights.count{it.phase!=com.astraquor.game.model.MiningFleet.Phase.DOCKED}} / ${ship.miningHangar.berths.size} в полёте"
            }else ""
        }
        configuration.text=if(f.configuration==0)"Комплект: штатный" else "Комплект ${f.configuration}"
        fit.text=f.loadout?.let{"Ур. "+it.combatRating.level+"  |  "+it.summary()+"  |  "+it.systemsSummary()+"  |  "+"Двиг.: "+it.drives.joinToString(" / "){d->d.label}+" · Щиты: "+it.shields.joinToString(" / "){d->d.label}+" · Реакторы: "+it.reactors.joinToString(" / "){d->d.label}}?:"Штатный образец · выберите комплект NPC"
        speed.text="Тяга "+(f.sample.speed*100/900)+"%"
        progress.value=if(f.finished)maxProgress else ((f.index*FleetTrialPath.DURATION+f.sample.time)*10).toInt()
        inspect.text=when(f.inspection){
            FleetTrial.Inspection.AUTO->"Вид: авто"
            FleetTrial.Inspection.TOP->"Вид: сверху"
            FleetTrial.Inspection.BOTTOM->"Вид: снизу"
        }
        pause.text=if(f.paused)"Продолжить" else "Пауза"
        pause.isEnabled=!f.finished;next.isEnabled=!f.finished
    }
    override fun onAttachedToWindow(){super.onAttachedToWindow();removeCallbacks(updater);post(updater)}
    override fun onDetachedFromWindow(){removeCallbacks(updater);super.onDetachedFromWindow()}
}

