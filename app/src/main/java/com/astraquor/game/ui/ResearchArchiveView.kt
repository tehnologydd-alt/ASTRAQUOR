package com.astraquor.game.ui

import android.app.AlertDialog
import com.astraquor.game.model.*

/** Campaign collection, independent of the finite production inventory. */
object ResearchArchiveView{
    fun show(t:Theme,s:GameState,changed:()->Unit={}){
        val mission=s.homeCampaign
        val text=buildString{
            append("ПУТЬ ДОМОЙ · "+mission.progress+"/"+HomeCampaign.REQUIRED+" фрагментов\n"+mission.status)
            append("\n"+mission.coordinateRows().joinToString("\n"))
            append("\n\nОбнаружено сигнатур: "+s.research.signatures+"\nАртефактов в коллекции: "+s.research.entries.size)
            append("\n\nТекущий сектор: "+s.sector)
            val local=s.research.known(s.currentSystem)
            if(local.isEmpty())append("\nСигнатуры не обнаружены. Выполните сканирование.")
            for(site in local)append("\n"+s.researchTitle(site)+" · "+s.researchStatus(site))
            append("\n\nНАХОДКИ")
            if(s.research.entries.isEmpty())append("\nПока пусто.")
            for(site in s.research.entries.sortedBy{mission.fragmentNumber(it)}){
                val system=GalaxyCatalog.systems[site.systemId]
                append("\n\n"+mission.fragmentLabel(site)+"\n"+site.kind.artifact+"\n"+system.name+" · "+site.kind.title+"\n"+site.kind.description)
            }
        }
        val dialog=AlertDialog.Builder(t.c).setTitle("Научный архив").setMessage(text).setPositiveButton("Закрыть",null)
        if(mission.ready)dialog.setNeutralButton("Расшифровать"){_,_->
            if(s.reconstructHomeRoute()){changed();HomeCampaignView.finale(t,s)}
        }
        else if(mission.completed)dialog.setNeutralButton("Итог"){_,_->HomeCampaignView.finale(t,s)}
        dialog.show()
    }
}
