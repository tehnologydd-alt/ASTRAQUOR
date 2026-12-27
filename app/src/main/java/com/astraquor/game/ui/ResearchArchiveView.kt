package com.astraquor.game.ui

import android.app.AlertDialog
import com.astraquor.game.model.*

/** Campaign collection, independent of the finite production inventory. */
object ResearchArchiveView{
    fun show(t:Theme,s:GameState,changed:()->Unit={}){
        val mission=s.homeCampaign
        val text=buildString{
            append("ПУТЬ ДОМОЙ · "+mission.progressLabel+" кристаллов\n"+mission.status)
            append("\n"+mission.coordinateRows().joinToString("\n"))
            append("\n\nЧертёж · "+mission.progress+"/"+HomeCampaign.REQUIRED+"\n"+mission.blueprintRows().joinToString("\n"))
            if(mission.blueprintUnlocked)append("\nЧертёж «"+LongRangeJumpDrive.TITLE+"» восстановлен"+if(mission.driveInstalled)" · установлен" else " · доступен в производстве")
            append("\n\nОбнаружено сигнатур: "+s.research.signatures+"\nКристаллов в коллекции: "+s.research.entries.size)
            append("\n\nТекущий сектор: "+s.sector)
            val local=s.research.known(s.currentSystem)
            if(local.isEmpty())append("\nСигнатуры не обнаружены. Выполните сканирование.")
            for(site in local)append("\n"+s.researchTitle(site)+" · "+s.researchStatus(site))
            append("\n\nНАХОДКИ · номера кристаллов не являются счётчиком")
            if(s.research.entries.isEmpty())append("\nПока пусто.")
            for(site in s.research.entries.sortedBy{mission.fragmentNumber(it)}){
                val system=GalaxyCatalog.systems[site.systemId]
                append("\n\n"+mission.fragmentLabel(site)+"\n"+site.kind.artifact+"\n"+system.name+" · "+site.kind.title+"\n"+site.kind.description)
            }
        }
        val content=t.column()
        content.addView(t.text("ГОРИЗОНТ · ЧЕРТЁЖ "+mission.progress+"/30",14f,t.gold,true))
        val acquired=s.research.entries.map{mission.fragmentNumber(it)}.toSet()
        content.addView(HorizonBlueprintView(t,acquired),android.widget.LinearLayout.LayoutParams(-1,t.dp(126)))
        content.addView(t.text("Информационные кристаллы",12f,t.gold,true))
        for(row in 0..2){
            val cells=t.row()
            for(col in 1..10){
                val number=row*10+col
                val have=number in acquired
                cells.addView(t.text(if(have)"◆ "+number else "◇ "+number,10f,if(have)0xff70e5a8.toInt() else t.muted,true).apply{gravity=android.view.Gravity.CENTER;background=t.panel()},android.widget.LinearLayout.LayoutParams(0,t.dp(25),1f))
            }
            content.addView(cells)
        }
        content.addView(t.text(text,11f,t.white))
        when{
            mission.ready->GameInfoDialog.show(t,"Научный архив",content,"Расшифровать"){if(s.reconstructHomeRoute()){changed();HomeCampaignView.finale(t,s)}}
            mission.completed->GameInfoDialog.show(t,"Научный архив",content,"Чертёж"){JumpDriveWorkshop.show(t,s,changed)}
            else->GameInfoDialog.show(t,"Научный архив",content)
        }
    }
}
