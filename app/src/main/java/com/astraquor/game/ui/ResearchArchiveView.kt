package com.astraquor.game.ui

import android.app.AlertDialog
import com.astraquor.game.model.*

/** Campaign collection, independent of the finite production inventory. */
object ResearchArchiveView{
    fun show(t:Theme,s:GameState){
        val text=buildString{
            append("Обнаружено сигнатур: "+s.research.signatures+"\nАртефактов в коллекции: "+s.research.entries.size)
            append("\n\nТекущий сектор: "+s.sector)
            val local=s.research.known(s.currentSystem)
            if(local.isEmpty())append("\nСигнатуры не обнаружены. Выполните сканирование.")
            for(site in local)append("\n"+s.researchTitle(site)+" · "+s.researchStatus(site))
            append("\n\nНАХОДКИ")
            if(s.research.entries.isEmpty())append("\nПока пусто.")
            for(site in s.research.entries){
                val system=GalaxyCatalog.systems[site.systemId]
                append("\n\n"+site.kind.artifact+"\n"+system.name+" · "+site.kind.title+"\n"+site.kind.description)
            }
        }
        AlertDialog.Builder(t.c).setTitle("Научный архив").setMessage(text).setPositiveButton("Закрыть",null).show()
    }
}
