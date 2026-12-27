package com.astraquor.game.ui

import android.app.Dialog
import android.widget.LinearLayout
import com.astraquor.game.model.*

internal object WorkshopLineUi{
    fun time(seconds:Double):String=String.format(java.util.Locale.ROOT,"%.1f с",kotlin.math.ceil(seconds*10)/10).replace('.',',')
    fun show(theme:Theme,s:GameState,index:Int,label:String){
        val t=theme.forMenu();val d=Dialog(t.c);val root=MaterialRequirementsUi.root(t)
        val data=s.workshop.inspect(s,index);val job=s.workshop.jobs[index]
        root.addView(t.text("Линия "+(index+1)+" · "+label,15f,t.white,true))
        val row=t.row()
        data.item?.let{row.addView(MaterialGlyph(t,it),LinearLayout.LayoutParams(t.dp(48),t.dp(48)))}
        val title=t.column()
        title.addView(t.text(data.item?.label?:"Нет заказа",13f,t.white,true))
        title.addView(t.text(data.state+" · "+data.reason,10.5f,t.gold,true))
        row.addView(title,LinearLayout.LayoutParams(0,-2,1f))
        root.addView(row)
        if(data.item!=null){
            root.addView(t.text("Партия: "+(job?.percent?:0)+"% · осталось "+time(data.remaining),11f,t.white,true))
            root.addView(HudMeter(t,t.orange,100).apply{value=job?.percent?:0},LinearLayout.LayoutParams(-1,t.dp(5)))
            if(job!=null)root.addView(t.text("Партий осталось: "+job.remainingBatches+" · обработка заказа: "+time(data.totalRemaining),10f,t.muted))
            val rate=WorkshopSchedule.rate(data.item)
            if(rate!=null)root.addView(t.text("Расход при работе: "+rate.energyPerSecond+" Э/с",10f,t.muted))
            root.addView(t.text("МАТЕРИАЛЫ НА СЛЕДУЮЩУЮ ПАРТИЮ",10f,t.gold,true))
            MaterialRequirementsUi.addLedger(t,root,data.materials)
        }
        root.addView(tabletButton(t,"Закрыть"){d.dismiss()},LinearLayout.LayoutParams(-1,t.compactHeight(30,27)).apply{topMargin=t.dp(5)})
        MaterialRequirementsUi.open(t,root,d)
    }
}
