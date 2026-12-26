package com.astraquor.game.ui

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import com.astraquor.game.model.*

/** Read-only fleet maintenance monitor; no player purchases or actions. */
object NpcMaintenanceView{
    fun show(t:Theme,anchor:View,s:GameState,station:Int?=null){
        val popup=PopupWindow(t.c)
        val frame=t.column().apply{
            background=t.activePanel(0xff091522.toInt(),t.orange)
            setPadding(t.dp(8),t.dp(5),t.dp(8),t.dp(5))
        }
        val header=t.row()
        header.addView(t.text("ОБСЛУЖИВАНИЕ ФЛОТА NPC",14f,t.orange,true),LinearLayout.LayoutParams(0,-2,1f))
        header.addView(t.button("×"){popup.dismiss()},LinearLayout.LayoutParams(t.dp(36),t.dp(28)))
        frame.addView(header)
        val info=t.text("",11f,t.white,true);frame.addView(info)
        val list=t.column()
        val scroll=ScrollView(t.c).apply{addView(list)}
        frame.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        var signature=""
        fun refresh(){
            val ships=s.trafficContacts.filter{station==null||it.station==station}
            info.text="Кораблей: "+ships.size+" · Требуют ремонта: "+ships.count{it.platesNeeded>0}+
                " · Модернизаций: "+ships.sumOf{it.upgrades}
            val current=ships.joinToString(";"){c->"${c.id}:${c.status}:${c.hullFraction}:${c.armorPoints}:${c.shieldPoints}:${c.upgrades}:${c.station}:${c.platesNeeded}:${c.repairedPoints}"}
            if(signature==current&&list.childCount>0)return
            signature=current
            val old=scroll.scrollY;list.removeAllViews()
            if(ships.isEmpty())list.addView(t.text("В этом секторе пока нет активных кораблей.",12f,t.muted))
            for(c in ships.sortedWith(compareByDescending<TrafficContact>{it.platesNeeded>0}.thenBy{it.id})){
                val fit=c.loadout?:continue
                val card=t.column().apply{background=t.panel();setPadding(t.dp(6),t.dp(4),t.dp(6),t.dp(4))}
                val title=t.row()
                title.addView(t.text(c.name+" · "+c.hull.size.name+" · Ур. "+fit.combatRating.level,12f,t.white,true),LinearLayout.LayoutParams(0,-2,1f))
                title.addView(t.text(c.status,11f,if(c.platesNeeded>0)t.gold else t.cyan,true))
                card.addView(title)
                val percent=(c.hullFraction*100).toInt()
                card.addView(t.text("Корпус $percent% · Броня ${c.armorPoints}/${fit.maxArmor} · Щит ${c.shieldPoints}/${fit.maxShield}",11f,t.white))
                card.addView(HudMeter(t,if(percent<70)t.gold else t.cyan,100).apply{value=percent},LinearLayout.LayoutParams(-1,t.dp(5)))
                card.addView(t.text((s.currentSystem.stations.getOrNull(c.station)?.name?:"Станция")+" · "+c.portLabel+" · "+(if(c.civilian)"Гражданский" else "Военный"),10f,t.muted))
                card.addView(t.text("Восстановлено: ${c.repairedPoints} ед. · Модернизаций: ${c.upgrades}"+
                    if(c.platesNeeded>0)" · Нужно бронепластин: ${c.platesNeeded}" else "",10f,t.muted))
                card.addView(t.text(fit.summary()+" · "+fit.systemsSummary(),10f,t.muted))
                val demand=NpcRefits.next(fit)
                if(demand!=null)card.addView(t.text("Следующее улучшение: "+demand.label+" · "+demand.materials.entries.joinToString(" / "){it.key.label+" ×"+it.value},10f,t.muted))
                list.addView(card,LinearLayout.LayoutParams(-1,-2).apply{topMargin=t.dp(4)})
            }
            scroll.post{scroll.scrollTo(0,old)}
        }
        refresh()
        val viewport=android.graphics.Rect();anchor.getWindowVisibleDisplayFrame(viewport)
        popup.contentView=frame;popup.width=(viewport.width()-t.dp(24)).coerceAtLeast(t.dp(200))
        popup.height=(viewport.height()-t.dp(24)).coerceAtLeast(t.dp(180))
        popup.isFocusable=true;popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT));popup.elevation=t.dp(10).toFloat()
        popup.showAtLocation(anchor,Gravity.CENTER,0,0)
        val updater=object:Runnable{override fun run(){if(popup.isShowing){refresh();frame.postDelayed(this,1000)}}}
        frame.postDelayed(updater,1000);popup.setOnDismissListener{frame.removeCallbacks(updater)}
    }
}
