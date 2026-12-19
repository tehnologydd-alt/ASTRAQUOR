package com.astraquor.game.ui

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
        val market=s.altairWorld.market
        val popup=PopupWindow(t.c)
        val frame=t.column().apply{background=t.activePanel(0xff091522.toInt(),t.orange);setPadding(t.dp(9),t.dp(6),t.dp(9),t.dp(6))}
        val title=t.row()
        title.addView(t.text(s.docking.stationName+" · "+s.docking.port?.label,14f,t.orange,true),LinearLayout.LayoutParams(0,-2,1f))
        title.addView(t.button("×"){popup.dismiss()},LinearLayout.LayoutParams(t.dp(36),t.dp(28)))
        frame.addView(title)
        val cash=t.text("",11f,t.gold,true);frame.addView(cash)
        val status=t.text("Стык подтверждён. Доступны местные товары и ремонт.",10f,t.cyan);frame.addView(status)
        val list=t.column()
        val sc=ScrollView(t.c).apply{addView(list)}
        frame.addView(sc,LinearLayout.LayoutParams(-1,0,1f))
        val footer=t.row()
        lateinit var refresh:()->Unit
        val repair=t.goldButton("РЕМОНТ"){val n=s.stationRepair();status.text=if(n>0)"Восстановлено "+n+" ед." else "Ремонт не требуется или нет ресурсов";changed();refresh()}
        footer.addView(repair,LinearLayout.LayoutParams(0,t.dp(33),1f))
        footer.addView(t.button("ОТСТЫКОВАТЬСЯ"){if(s.departDock()){changed();popup.dismiss()}},LinearLayout.LayoutParams(0,t.dp(33),1f))
        frame.addView(footer)
        data class Row(val item:CargoItem,val stock:TextView,val buy:Button,val sell:Button)
        val rows=mutableListOf<Row>()
        for(item in CargoItem.values().filter{it.tradeable}){
            val row=t.row().apply{gravity=Gravity.CENTER_VERTICAL}
            row.addView(t.text(item.label,11f,t.white,true),LinearLayout.LayoutParams(0,-2,2.3f))
            val count=t.text("",10f,t.muted)
            row.addView(count,LinearLayout.LayoutParams(0,-2,1.6f))
            val buy=t.button("КУПИТЬ"){if(s.dockedStation==station)CargoTradeDialog.show(t,frame,s,item,true){n->
                status.text="Куплено "+n+" "+item.unit+" · "+item.label;changed();refresh()
            }}
            val sell=t.button("ПРОДАТЬ"){if(s.dockedStation==station)CargoTradeDialog.show(t,frame,s,item,false){n->
                status.text="Продано "+n+" "+item.unit+" · "+item.label;changed();refresh()
            }}
            buy.textSize=10f;sell.textSize=10f
            row.addView(buy,LinearLayout.LayoutParams(0,t.dp(34),1.5f))
            row.addView(sell,LinearLayout.LayoutParams(0,t.dp(34),1.5f))
            list.addView(row)
            rows.add(Row(item,count,buy,sell))
        }
        refresh={
            cash.text="М7: "+s.credits+" КР   ·   Станция: "+market.balance(station)+" КР   ·   Доставлено NPC: "+CargoHold.massText(market.deliveredKg)
            for(row in rows){
                val item=row.item
                row.stock.text="Склад "+market.quantity(station,item)+" / М7 "+s.cargo[item.ordinal]+" "+item.unit
                row.buy.text="КУПИТЬ · "+s.cargoBuyUnit(item)+"/"+item.unit
                row.sell.text="ПРОДАТЬ · "+s.cargoSellUnit(item)+"/"+item.unit
                row.buy.isEnabled=s.dockedStation==station&&s.maxCargoBuy(item)>0
                row.sell.isEnabled=s.dockedStation==station&&s.maxCargoSell(item)>0
            }
            repair.text="РЕМОНТ · "+s.stationRepairPrice+" КР / 400"
            repair.isEnabled=(s.hp<24800||s.armor<s.maxArmor)&&market.quantity(station,CargoItem.ARMOR_PANEL)>0&&s.credits>=s.stationRepairPrice
        }
        refresh()
        val viewport=android.graphics.Rect();anchor.getWindowVisibleDisplayFrame(viewport)
        popup.contentView=frame;popup.width=(viewport.width()-t.dp(28)).coerceAtLeast(t.dp(200));popup.height=(viewport.height()-t.dp(24)).coerceAtLeast(t.dp(180))
        popup.isFocusable=true;popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT));popup.elevation=t.dp(10).toFloat()
        popup.showAtLocation(anchor,Gravity.CENTER,0,0)
        // NPC deliveries and service stock continue while the table is open.
        val updater=object:Runnable{override fun run(){if(popup.isShowing){refresh();frame.postDelayed(this,1000)}}}
        frame.postDelayed(updater,1000)
        popup.setOnDismissListener{frame.removeCallbacks(updater)}
    }
}
