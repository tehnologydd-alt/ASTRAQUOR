package com.astraquor.game.ui

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import com.astraquor.game.model.*

/** Read-only dispatcher console. NPC orders are autonomous; no funds or
 * inventory controls here can accidentally purchase a ship for M7. */
object ShipyardView{
    fun show(t:Theme,anchor:View,s:GameState,onClose:(()->Unit)?=null,sectorName:String=s.sector,station:Int?=null){
        val system=GalaxyCatalog.find(sectorName)?:return
        val legacy=sectorName=="Альтаир-7"&&(station==null||station==ShipyardProduction.STATION)
        val popup=PopupWindow(t.c)
        val frame=t.column().apply{
            background=t.activePanel(0xff091522.toInt(),t.orange)
            setPadding(t.dp(8),t.dp(5),t.dp(8),t.dp(5))
        }
        val header=t.row()
        header.addView(t.text("ВЕРФЬ · "+sectorName.uppercase(),15f,t.orange,true),LinearLayout.LayoutParams(0,-2,1f))
        header.addView(t.button("×"){popup.dismiss()},LinearLayout.LayoutParams(t.dp(36),t.dp(28)))
        frame.addView(header)
        val overview=t.text("",12f,t.white,true);frame.addView(overview)
        val list=t.column()
        val sc=ScrollView(t.c).apply{addView(list)}
        frame.addView(sc,LinearLayout.LayoutParams(-1,0,1f))
        val status=t.text("",11f,t.muted)
        frame.addView(status)
        var fingerprint=""
        fun refresh(){
            val yard=s.altairWorld.shipyard
            val market=s.altairWorld.market
            val jobs=if(legacy)yard.orders else emptyList()
            val replacements=s.replacementOrders(sectorName,station)
            val local=s.replacementStock(sectorName)
            fun missing(j:ReplacementOrder)=if(j.phase!=ReplacementPhase.WAITING||local==null)emptyMap()
                else j.recipe.total.mapValues{(item,n)->(n-local.quantity(j.station,item)).coerceAtLeast(0)}.filterValues{it>0}
            val waiting=(if(legacy)yard.waiting else 0)+replacements.count{it.phase==ReplacementPhase.WAITING}
            val building=(if(legacy)yard.building else 0)+replacements.count{it.phase in listOf(ReplacementPhase.HULL,ReplacementPhase.SYSTEMS)}
            val ready=(if(legacy)yard.ready.size else 0)+replacements.count{it.phase==ReplacementPhase.READY||it.phase==ReplacementPhase.TRANSFER}
            overview.text="Ожидают: $waiting   ·   В работе: $building   ·   Готовы / перегон: $ready"
            status.text="Заказы своей фракции · расход материалов · восполнение потерь"
            val current=jobs.joinToString(";"){j->
                "${j.serial}:${j.phase}:${(j.progress*100).toInt()}:${yard.missing(j,market)}:${s.trafficContacts.firstOrNull{it.id==j.serial}?.let{it.status+it.station}}"
            }+"|"+replacements.joinToString(";"){j->
                "${j.loss.slot}:${j.phase}:${(j.progress*100).toInt()}:${j.elapsed.toInt()}:${missing(j)}"
            }
            if(current==fingerprint&&list.childCount>0)return
            fingerprint=current
            val oldScroll=sc.scrollY
            list.removeAllViews()
            if(jobs.isEmpty()&&replacements.isEmpty()){
                list.addView(t.text("Нет активных заказов. Новые заказы поступают после потерь флота.",12f,t.muted))
            }
            for(j in jobs){
                val fit=j.loadout
                val missing=yard.missing(j,market)
                val card=t.column().apply{
                    background=t.panel();setPadding(t.dp(6),t.dp(4),t.dp(6),t.dp(4))
                }
                val row=t.row()
                row.addView(t.text("№${j.serial} · ${j.name} · ${fit.size.name}",12f,t.white,true),LinearLayout.LayoutParams(0,-2,1f))
                row.addView(t.text(j.phase.label,11f,if(j.phase==YardPhase.DEPLOYED)0xff38e99e.toInt() else t.gold,true))
                card.addView(row)
                val progress=HudMeter(t,t.orange,100).apply{value=(j.progress*100).toInt()}
                card.addView(progress,LinearLayout.LayoutParams(-1,t.dp(5)))
                card.addView(t.text(fit.summary()+" · ракетные шахты "+fit.missiles.size,11f,t.white))
                card.addView(t.text(fit.systemsSummary(),10.5f,t.muted))
                val mats=j.recipe.total.entries.joinToString(" · "){"${it.key.label} ${it.value} ${it.key.unit}"}
                val details=when(j.phase){
                    YardPhase.WAITING->if(missing.isEmpty())"Материалы доступны · очередь" else
                        "Не хватает: "+missing.entries.joinToString(" · "){"${it.key.label} ${it.value} ${it.key.unit}"}
                    YardPhase.HULL,YardPhase.SYSTEMS->"Зарезервировано: "+mats
                    YardPhase.READY->"Комплект установлен · ожидает свободного "+if(fit.size.internal)"ангара" else "дока"
                    YardPhase.DEPLOYED->s.trafficContacts.takeIf{s.sector=="Альтаир-7"}.orEmpty().firstOrNull{it.id==j.serial}?.let{"Маршрут: "+it.status+" · "+AltairSystem.stations[it.station].name}?: "Передан в секторный флот"
                }
                card.addView(t.text(details,10.5f,if(missing.isNotEmpty())t.gold else t.muted))
                list.addView(card,LinearLayout.LayoutParams(-1,-2).apply{topMargin=t.dp(4)})
            }
            for(j in replacements){
                val fit=j.fit
                val shortage=missing(j)
                val card=t.column().apply{background=t.panel();setPadding(t.dp(6),t.dp(4),t.dp(6),t.dp(4))}
                val row=t.row()
                row.addView(t.text("Замена №${j.loss.slot} · ${FleetBlueprints.get(fit.key.faction,fit.key.civilian,fit.key.index).name}",12f,t.white,true),
                    LinearLayout.LayoutParams(0,-2,1f))
                row.addView(t.text(j.phase.label,11f,t.gold,true))
                card.addView(row)
                card.addView(HudMeter(t,t.orange,100).apply{value=(j.progress*100).toInt()},LinearLayout.LayoutParams(-1,t.dp(5)))
                card.addView(t.text((if(fit.key.civilian)"Гражданский" else "Военный")+" · "+fit.size.name+
                    " · Назначение: "+GalaxyCatalog.systems[j.loss.home].name,11f,t.white))
                val details=when(j.phase){
                    ReplacementPhase.WAITING->if(local==null)"Склад ещё не загружен" else if(shortage.isEmpty())"Материалы доступны · очередь"
                        else "Не хватает: "+shortage.entries.joinToString(" · "){"${it.key.label} ${it.value} ${it.key.unit}"}
                    ReplacementPhase.HULL,ReplacementPhase.SYSTEMS->"Зарезервировано: "+j.recipe.total.entries.joinToString(" · "){"${it.key.label} ${it.value} ${it.key.unit}"}
                    ReplacementPhase.TRANSFER->"Перегон: осталось ${(j.transferSeconds-j.elapsed).toInt().coerceAtLeast(0)} с"
                    ReplacementPhase.READY->"Готов · ожидает свободный порт назначения"
                }
                card.addView(t.text(details,10.5f,if(shortage.isNotEmpty())t.gold else t.muted))
                list.addView(card,LinearLayout.LayoutParams(-1,-2).apply{topMargin=t.dp(4)})
            }
            sc.post{sc.scrollTo(0,oldScroll)}
        }
        refresh()
        val viewport=android.graphics.Rect();anchor.getWindowVisibleDisplayFrame(viewport)
        popup.contentView=frame
        popup.width=(viewport.width()-t.dp(24)).coerceAtLeast(t.dp(200))
        popup.height=(viewport.height()-t.dp(24)).coerceAtLeast(t.dp(180))
        popup.isFocusable=true;popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT));popup.elevation=t.dp(10).toFloat()
        popup.showAtLocation(anchor,Gravity.CENTER,0,0)
        val updater=object:Runnable{override fun run(){if(popup.isShowing){refresh();frame.postDelayed(this,1000)}}}
        frame.postDelayed(updater,1000)
        popup.setOnDismissListener{frame.removeCallbacks(updater);onClose?.invoke()}
    }
}
