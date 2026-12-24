package com.astraquor.game.ui

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import com.astraquor.game.model.*

/** Actual local station stock, credits and service availability. */
object StationServices{
    fun show(t:Theme,anchor:View,s:GameState,changed:()->Unit){
        val station=s.dockedStation?:return
        fun click(){s.soundEvent?.invoke("interface/ui_click.ogg")}
        val market=s.localStationMarket?:return
        val sector=s.sector
        fun current()=s.sector==sector&&s.dockedStation==station
        val popup=PopupWindow(t.c)
        val frame=t.column().apply{background=t.activePanel(0xff091522.toInt(),t.orange);setPadding(t.dp(9),t.dp(6),t.dp(9),t.dp(6))}
        val title=t.row()
        title.addView(t.text(s.docking.stationName+" · "+s.docking.port?.label,14f,t.orange,true),LinearLayout.LayoutParams(0,-2,1f))
        title.addView(t.button("×"){click();popup.dismiss()},LinearLayout.LayoutParams(t.dp(36),t.dp(28)))
        frame.addView(title)
        val cash=t.text("",11f,t.gold,true);frame.addView(cash)
        val status=t.text("Стык подтверждён. Доступны местные товары и ремонт.",10f,t.cyan);frame.addView(status)
        if(market.role(station)==StationKind.SHIPYARD)
            t.addButton(frame,"ВЕРФЬ · ЗАКАЗЫ NPC"){click();if(current())ShipyardView.show(t,frame,s,sectorName=sector,station=station)}
        if(sector=="Альтаир-7")t.addButton(frame,"ОБСЛУЖИВАНИЕ NPC"){click();if(current())NpcMaintenanceView.show(t,frame,s,station)}
        val list=t.column()
        val sc=ScrollView(t.c).apply{addView(list)}
        frame.addView(sc,LinearLayout.LayoutParams(-1,0,1f))
        val footer=t.row()
        lateinit var refresh:()->Unit
        val repair=t.goldButton("РЕМОНТ"){click();val n=if(current())s.stationRepair() else 0;status.text=if(n>0)"Восстановлено "+n+" ед." else "Ремонт не требуется или нет ресурсов";changed();refresh()}
        footer.addView(repair,LinearLayout.LayoutParams(0,t.dp(33),1f))
        footer.addView(t.button("ОТСТЫКОВАТЬСЯ"){click();if(current()&&s.departDock()){changed();popup.dismiss()}},LinearLayout.LayoutParams(0,t.dp(33),1f))
        frame.addView(footer)
        data class Row(val item:CargoItem,val stock:TextView,val stockBar:ProgressBar,val hold:TextView,val holdBar:ProgressBar,val buy:Button,val sell:Button)
        fun gauge(color:Int)=ProgressBar(t.c,null,android.R.attr.progressBarStyleHorizontal).apply{
            max=10000;progressTintList=ColorStateList.valueOf(color)
            progressBackgroundTintList=ColorStateList.valueOf(0xff34404b.toInt())
        }
        fun fill(bar:ProgressBar,current:Int,capacity:Long){
            bar.progress=if(capacity<=0L)0 else (current.toLong()*10000/capacity).coerceIn(0L,10000L).toInt()
        }
        val rows=mutableListOf<Row>()
        for(item in CargoItem.values().filter{it.tradeable}){
            val row=t.row().apply{gravity=Gravity.CENTER_VERTICAL}
            row.addView(t.text(item.label,11f,t.white,true),LinearLayout.LayoutParams(0,-2,2.3f))
            val count=t.text("",9f,t.gold)
            val hold=t.text("",9f,t.cyan)
            val stockBar=gauge(t.orange);val holdBar=gauge(t.cyan)
            val gauges=t.column().apply{
                setPadding(t.dp(4),0,t.dp(8),0)
                addView(count);addView(stockBar,LinearLayout.LayoutParams(-1,t.dp(4)))
                addView(hold);addView(holdBar,LinearLayout.LayoutParams(-1,t.dp(4)))
            }
            row.addView(gauges,LinearLayout.LayoutParams(0,-2,2.2f))
            val buy=t.button("КУПИТЬ"){click();if(current())CargoTradeDialog.show(t,frame,s,item,true){n->
                status.text="Куплено "+n+" "+item.unit+" · "+item.label;changed();refresh()
            }}
            val sell=t.button("ПРОДАТЬ"){click();if(current())CargoTradeDialog.show(t,frame,s,item,false){n->
                status.text="Продано "+n+" "+item.unit+" · "+item.label;changed();refresh()
            }}
            buy.textSize=10f;sell.textSize=10f
            row.addView(buy,LinearLayout.LayoutParams(0,t.dp(34),1.5f))
            row.addView(sell,LinearLayout.LayoutParams(0,t.dp(34),1.5f))
            list.addView(row)
            rows.add(Row(item,count,stockBar,hold,holdBar,buy,sell))
        }
        refresh={
            if(!current())popup.dismiss()
            cash.text="М7: "+s.credits+" КР   ·   Станция: "+market.balance(station)+" КР   ·   Доставлено NPC: "+CargoHold.massText(market.deliveredKg)
            for(row in rows){
                val item=row.item
                val stock=market.quantity(station,item)
                val held=s.cargo[item.ordinal]
                val capacity=held.toLong()+s.cargoHold.freeUnits(item)
                row.stock.text="Склад: $stock / ${StationEconomy.LIMIT} ${item.unit}"
                row.hold.text="М7: $held / $capacity ${item.unit}"
                fill(row.stockBar,stock,StationEconomy.LIMIT.toLong())
                fill(row.holdBar,held,capacity)
                row.buy.text="КУПИТЬ · "+s.cargoBuyUnit(item)+" КР"
                row.sell.text="ПРОДАТЬ · "+s.cargoSellUnit(item)+" КР"
                row.buy.isEnabled=current()&&s.maxCargoBuy(item)>0
                row.sell.isEnabled=current()&&s.maxCargoSell(item)>0
            }
            repair.text="РЕМОНТ · "+s.stationRepairPrice+" КР / 400"
            repair.isEnabled=current()&&(s.hp<24800||s.armor<s.maxArmor)&&market.quantity(station,CargoItem.ARMOR_PANEL)>0&&s.credits>=s.stationRepairPrice
        }
        refresh()
        val viewport=android.graphics.Rect();anchor.getWindowVisibleDisplayFrame(viewport)
        popup.contentView=frame;popup.width=(viewport.width()-t.dp(28)).coerceAtLeast(t.dp(200));popup.height=(viewport.height()-t.dp(24)).coerceAtLeast(t.dp(180))
        popup.isFocusable=true;popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT));popup.elevation=t.dp(10).toFloat()
        popup.showAtLocation(anchor,Gravity.CENTER,0,0)
        s.stationTerminalOpen=true
        // NPC deliveries and service stock continue while the table is open.
        val updater=object:Runnable{override fun run(){if(popup.isShowing){refresh();frame.postDelayed(this,1000)}}}
        frame.postDelayed(updater,1000)
        popup.setOnDismissListener{s.stationTerminalOpen=false;frame.removeCallbacks(updater)}
    }
}
