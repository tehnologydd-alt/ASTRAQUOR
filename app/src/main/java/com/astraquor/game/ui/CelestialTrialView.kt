package com.astraquor.game.ui

import android.view.Gravity
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.astraquor.game.render.CelestialTrial

/** Transparent overlay on the same sky renderer used in live flight. */
internal class CelestialTrialView(private val t:Theme,private val trial:CelestialTrial,exit:()->Unit):FrameLayout(t.c){
    private val title=t.text("",15f,t.gold,true)
    private val status=t.text("",12f,t.white)
    private val clock=t.text("",11f,t.cyan,true)
    private val pause=t.button("Пауза"){trial.togglePause();refresh()}
    private val speed=t.button("Скорость ×1"){trial.toggleSlow();refresh()}
    private val nextPlanet=t.button("Следующая планета"){when(trial.snapshot()?.mode){CelestialTrial.Mode.COMET->trial.toggleCometEclipse();CelestialTrial.Mode.NEBULA->trial.nextNebula();CelestialTrial.Mode.QUASAR->trial.nextQuasar();CelestialTrial.Mode.PULSAR->trial.nextPulsar();CelestialTrial.Mode.REMNANT->trial.nextRemnant();CelestialTrial.Mode.BINARY->trial.nextBinary();else->trial.nextPlanet()};refresh()}
    private val nextKind=t.button("Тип кометы"){trial.nextCometKind();refresh()}
    private val nextCount=t.button("Группа: 1"){trial.nextCometCount();refresh()}
    private val updater=object:Runnable{
        override fun run(){refresh();postDelayed(this,150)}
    }
    init{
        val header=t.column().apply{background=t.panel();setPadding(t.dp(8),t.dp(4),t.dp(8),t.dp(4))}
        val row=t.row()
        row.addView(title,LinearLayout.LayoutParams(0,-2,1f))
        row.addView(t.button("Выход"){exit()},LinearLayout.LayoutParams(t.dp(100),t.dp(37)))
        header.addView(row)
        val info=t.row()
        info.addView(status,LinearLayout.LayoutParams(0,-2,1f))
        info.addView(clock)
        header.addView(info)
        addView(header,LayoutParams(-1,-2,Gravity.TOP).apply{setMargins(t.dp(6),t.dp(5),t.dp(6),0)})
        val footer=t.column().apply{background=t.panel();setPadding(t.dp(5),t.dp(4),t.dp(5),t.dp(4))}
        for(group in CelestialTrial.Mode.values().toList().chunked(6)){
            val modes=t.row()
            for(m in group){
                modes.addView(t.button(m.label){trial.select(m);refresh()},LinearLayout.LayoutParams(0,t.dp(34),1f).apply{setMargins(t.dp(2),0,t.dp(2),0)})
            }
            footer.addView(modes)
        }
        val controls=t.row()
        controls.addView(pause,LinearLayout.LayoutParams(0,t.dp(37),1f))
        controls.addView(t.button("Повтор"){trial.replay();refresh()},LinearLayout.LayoutParams(0,t.dp(37),1f))
        controls.addView(speed,LinearLayout.LayoutParams(0,t.dp(37),1f))
        controls.addView(nextPlanet,LinearLayout.LayoutParams(0,t.dp(37),1f))
        controls.addView(nextKind,LinearLayout.LayoutParams(0,t.dp(37),1f))
        controls.addView(nextCount,LinearLayout.LayoutParams(0,t.dp(37),1f))
        footer.addView(controls)
        addView(footer,LayoutParams(-1,-2,Gravity.BOTTOM).apply{setMargins(t.dp(6),0,t.dp(6),t.dp(5))})
        refresh()
    }
    private fun refresh(){
        val f=trial.snapshot()?:return
        title.text=f.title;status.text=f.status
        clock.text="${f.elapsed.toInt()} / ${f.duration.toInt()} с · ${f.sector}"
        pause.text=if(f.paused)"Продолжить" else "Пауза"
        speed.text=if(trial.slow())"Скорость ×0.35" else "Скорость ×1"
        nextKind.visibility=if(f.mode==CelestialTrial.Mode.COMET)android.view.View.VISIBLE else android.view.View.GONE
        nextCount.visibility=nextKind.visibility
        nextKind.text=f.cometKind?.label?:"Тип кометы"
        nextCount.text="Группа: "+(f.cometCount?:1)
        nextPlanet.isEnabled=f.mode==CelestialTrial.Mode.REMNANT||f.mode==CelestialTrial.Mode.BINARY||f.mode==CelestialTrial.Mode.PULSAR||f.mode==CelestialTrial.Mode.QUASAR||f.mode==CelestialTrial.Mode.NEBULA||f.mode==CelestialTrial.Mode.PLANET||f.mode==CelestialTrial.Mode.WEATHER||(f.mode==CelestialTrial.Mode.COMET&&trial.hasCometEclipse())
        nextPlanet.text=if(f.mode==CelestialTrial.Mode.REMNANT||f.mode==CelestialTrial.Mode.BINARY)"Следующая система" else if(f.mode==CelestialTrial.Mode.PULSAR)"Следующий пульсар" else if(f.mode==CelestialTrial.Mode.QUASAR)"Следующий квазар" else if(f.mode==CelestialTrial.Mode.NEBULA)"Следующий цвет" else if(f.mode==CelestialTrial.Mode.COMET){if(trial.isCometEclipse())"Облёт кометы" else "За планетой"} else "Следующая планета"
    }
    override fun onAttachedToWindow(){super.onAttachedToWindow();post(updater)}
    override fun onDetachedFromWindow(){removeCallbacks(updater);super.onDetachedFromWindow()}
}
