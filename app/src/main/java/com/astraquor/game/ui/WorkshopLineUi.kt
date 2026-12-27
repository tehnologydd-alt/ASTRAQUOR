package com.astraquor.game.ui

import android.app.Dialog
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import com.astraquor.game.model.*

internal object WorkshopLineUi{
    val green=0xff70e5a8.toInt()
    fun time(seconds:Double):String=String.format(java.util.Locale.ROOT,"%.1f с",kotlin.math.ceil(seconds*10)/10).replace('.',',')
    fun color(t:Theme,state:String)=if(state=="В работе"||state=="Готова")green else if(state=="Свободна")t.muted else t.gold

    /** UI polling is attached to its view, never to the simulation. Closing a
     * page or dialog cancels its callbacks without affecting production. */
    fun watch(view:View,refresh:()->Unit){
        val task=object:Runnable{
            override fun run(){
                if(!view.isAttachedToWindow)return
                if(view.isShown)refresh()
                view.postDelayed(this,250L)
            }
        }
        view.addOnAttachStateChangeListener(object:View.OnAttachStateChangeListener{
            override fun onViewAttachedToWindow(v:View){v.removeCallbacks(task);v.post(task)}
            override fun onViewDetachedFromWindow(v:View){v.removeCallbacks(task)}
        })
        if(view.isAttachedToWindow)view.post(task)
    }
    fun show(theme:Theme,s:GameState,index:Int,label:String){
        val t=theme.forMenu();val d=Dialog(t.c);val root=MaterialRequirementsUi.root(t)
        root.addView(t.text("Линия "+(index+1)+" · "+label,15f,t.white,true))
        val row=t.row()
        val art=FrameLayout(t.c)
        row.addView(art,LinearLayout.LayoutParams(t.dp(48),t.dp(48)))
        val title=t.column()
        val name=t.text("",13f,t.white,true)
        val status=t.text("",10.5f,t.gold,true)
        title.addView(name);title.addView(status)
        row.addView(title,LinearLayout.LayoutParams(0,-2,1f))
        root.addView(row)
        val details=t.column()
        val progress=t.text("",11f,t.white,true)
        val meter=HudMeter(t,t.orange,100)
        val batches=t.text("",10f,t.muted)
        val energy=t.text("",10f,t.muted)
        val ledger=t.column()
        details.addView(progress)
        details.addView(meter,LinearLayout.LayoutParams(-1,t.dp(5)))
        details.addView(batches);details.addView(energy)
        details.addView(t.text("МАТЕРИАЛЫ НА СЛЕДУЮЩУЮ ПАРТИЮ",10f,t.gold,true))
        details.addView(ledger)
        root.addView(details)
        var lastItem:CargoItem?=null
        var oldMaterials:List<M7Workshop.MaterialAvailability>?=null
        fun refresh(){
            val data=s.workshop.inspect(s,index);val job=s.workshop.jobs[index]
            val item=data.item
            name.text=item?.label?:"Нет заказа"
            status.text=data.state+" · "+data.reason
            status.setTextColor(color(t,data.state))
            if(lastItem!=item){
                lastItem=item;art.removeAllViews()
                if(item!=null)art.addView(MaterialGlyph(t,item),FrameLayout.LayoutParams(-1,-1))
            }
            art.visibility=if(item==null)View.GONE else View.VISIBLE
            details.visibility=if(item==null)View.GONE else View.VISIBLE
            if(item!=null){
                progress.text="Партия: "+(job?.percent?:0)+"% · осталось "+time(data.remaining)
                meter.value=job?.percent?:0
                batches.visibility=if(job==null)View.GONE else View.VISIBLE
                batches.text=if(job==null)"" else "Партий осталось: "+job.remainingBatches+" · обработка заказа: "+time(data.totalRemaining)
                energy.text="Расход при работе: "+(WorkshopSchedule.rate(item)?.energyPerSecond?:0)+" Э/с"
                if(oldMaterials!=data.materials){
                    oldMaterials=data.materials
                    ledger.removeAllViews()
                    MaterialRequirementsUi.addLedger(t,ledger,data.materials)
                }
            }
        }
        refresh()
        root.addView(tabletButton(t,"Закрыть"){d.dismiss()},LinearLayout.LayoutParams(-1,t.compactHeight(30,27)).apply{topMargin=t.dp(5)})
        MaterialRequirementsUi.open(t,root,d)
        watch(root,::refresh)
    }
}
