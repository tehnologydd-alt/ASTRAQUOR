package com.astraquor.game.ui

import android.widget.LinearLayout
import android.widget.Button
import android.widget.TextView
import android.widget.ImageView
import com.astraquor.game.model.*

/** A single live research slot; time only advances with the simulation. */
internal object TechnologyLabUi{
    fun render(t:Theme,s:GameState,body:LinearLayout,changed:()->Unit){
        if(!s.prologue.active){
            body.addView(t.text("Все технологии доступны",16f,t.gold,true))
            body.addView(t.text("В старой кампании и испытательном режиме технологические ограничения не применяются.",12f,t.white))
            return
        }
        val lab=s.technology
        val header=t.text("",13f,t.gold,true)
        val status=t.text("",11f,t.white,true)
        body.addView(header);body.addView(status)
        val meter=HudMeter(t,t.gold,100)
        body.addView(meter,LinearLayout.LayoutParams(-1,t.dp(5)).apply{bottomMargin=t.dp(4)})
        body.addView(t.text("Научные очки (ОН) · первое сканирование системы: +2 · первый контакт: +2 · исследование аномалии: +4 · трофеи первых пиратов: +3 · успешная сюжетная миссия: +2 (один раз). Кристаллы «Пути домой» сохраняются.",10.5f,t.muted))
        data class Card(val track:TechTrack,val rank:TextView,val description:TextView,val action:Button)
        val cards=mutableListOf<Card>()
        for(group in TechTrack.values().toList().chunked(3)){
            val row=t.row()
            for(track in group){
                val card=t.column().apply{background=menuSurface(t);setPadding(t.dp(5),t.dp(4),t.dp(5),t.dp(4))}
                val heading=t.row().apply{gravity=android.view.Gravity.CENTER_VERTICAL}
                val icon=ImageView(t.c).apply{
                    setImageDrawable(TabletGlyph(when(track){
                        TechTrack.WEAPONS->"Исследование оружия"
                        TechTrack.DEFENSE->"Генераторы щитов"
                        TechTrack.PROPULSION->"Двигатели"
                        TechTrack.ENERGY->"Реактор исследования"
                        TechTrack.SENSORS->"Модуль исследования"
                        TechTrack.AVIATION->"Ангарные отсеки"
                    },t.gold))
                    scaleType=ImageView.ScaleType.FIT_CENTER
                }
                heading.addView(icon,LinearLayout.LayoutParams(t.dp(32),t.dp(32)).apply{rightMargin=t.dp(5)})
                val titles=t.column()
                titles.addView(t.text(track.label,12f,t.gold,true))
                val rank=t.text("",10.5f,t.white,true);titles.addView(rank)
                heading.addView(titles,LinearLayout.LayoutParams(0,-2,1f));card.addView(heading)
                val detail=t.text("",10.5f,t.white);card.addView(detail,LinearLayout.LayoutParams(-1,0,1f))
                val action=tabletButton(t,"Изучить"){if(s.startTechnology(track))changed()}.tutorial("research:"+track.name)
                card.addView(action,LinearLayout.LayoutParams(-1,t.compactHeight(35,30)))
                cards.add(Card(track,rank,detail,action))
                row.addView(card,LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(t.dp(2),t.dp(2),t.dp(2),t.dp(2))})
            }
            body.addView(row,LinearLayout.LayoutParams(-1,0,1f))
        }
        fun refresh(){
            header.text="ЛАБОРАТОРИЯ М7 · Научные очки: "+lab.data+" · один проект одновременно"
            val active=lab.active
            status.text=when{
                !s.prologue.laboratoryUnlocked->"Лаборатория начнёт работу после первого столкновения с пиратами."
                active==null->"Выберите направление исследования."
                else->active.label+" · уровень "+(lab.level(active)+1)+" · "+kotlin.math.ceil((lab.duration(active)-lab.elapsed).coerceAtLeast(0f)).toInt()+" с"+if(s.workshopReady)"" else " · пауза"
            }
            meter.value=if(active==null)0 else (lab.elapsed/lab.duration(active)*100).toInt().coerceIn(0,100)
            cards.forEach{c->
                val level=lab.level(c.track)
                c.rank.text="Уровень "+level+" / "+c.track.maxLevel
                c.description.text=when{
                    level>=c.track.maxLevel->"Все чертежи направления изучены."
                    level==1->c.track.second
                    else->c.track.third
                }
                c.action.text=when{
                    level>=c.track.maxLevel->"Изучено"
                    active==c.track->"Исследование идёт"
                    else->"Изучить · "+lab.cost(c.track)+" ОН · "+lab.duration(c.track).toInt()+" с"
                }
                c.action.isEnabled=s.canStartTechnology(c.track)
            }
        }
        refresh();WorkshopLineUi.watch(body,::refresh)
    }
}
