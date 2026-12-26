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
    fun show(theme:Theme,anchor:View,s:GameState,changed:()->Unit){
        val t=theme.forMenu()
        val station=s.dockedStation?:return
        fun click(){s.soundEvent?.invoke("interface/ui_click.ogg")}
        val market=s.localStationMarket?:return
        val sector=s.sector
        fun current()=s.sector==sector&&s.dockedStation==station
        val popup=PopupWindow(t.c)
        val frame=t.column().apply{background=menuSurface(t,root=true);setPadding(t.dp(8),t.dp(6),t.dp(8),t.dp(6))}
        val title=t.row()
        title.addView(t.text("ТОРГОВЫЙ ЗАЛ · "+s.docking.stationName,15f,t.gold,true),LinearLayout.LayoutParams(0,-2,1f))
        title.addView(tabletButton(t,"×"){click();popup.dismiss()},LinearLayout.LayoutParams(t.dp(44),t.compactHeight(32,28)))
        frame.addView(title)
        val cash=t.text("",11f,t.gold,true);frame.addView(cash)
        val status=t.text("Стык подтверждён. Доступны местные товары и ремонт.",11f,0xff70e5a8.toInt());frame.addView(status)
        val service=t.row()
        if(market.role(station)==StationKind.SHIPYARD)
            service.addView(tabletButton(t,"Верфь · заказы NPC"){click();if(current())ShipyardView.show(t,frame,s,sectorName=sector,station=station)},LinearLayout.LayoutParams(0,t.compactHeight(31,27),1f))
        if(sector=="Альтаир-7")service.addView(tabletButton(t,"Обслуживание NPC"){click();if(current())NpcMaintenanceView.show(t,frame,s,station)},LinearLayout.LayoutParams(0,t.compactHeight(31,27),1f))
        if(service.childCount>0)frame.addView(service)
        val items=CargoItem.values().filter{it.tradeable}
        var category=0
        var selected=items.first()
        val tabs=t.row();frame.addView(tabs)
        val pair=t.row().apply{gravity=Gravity.TOP}
        val listPanel=t.column().apply{background=menuSurface(t);setPadding(t.dp(5),t.dp(3),t.dp(5),t.dp(3))}
        val header=t.row()
        header.addView(t.text("ТОВАР",10f,t.gold,true),LinearLayout.LayoutParams(0,-2,1.6f))
        header.addView(t.text("Станция",10f,t.muted),LinearLayout.LayoutParams(0,-2,1f))
        header.addView(t.text("Цена",10f,t.muted),LinearLayout.LayoutParams(0,-2,.8f))
        listPanel.addView(header)
        val list=t.column();val sc=ScrollView(t.c).apply{addView(list)}
        listPanel.addView(sc,LinearLayout.LayoutParams(-1,0,1f))
        pair.addView(listPanel,LinearLayout.LayoutParams(0,-1,1.25f).apply{rightMargin=t.dp(5)})
        val detail=t.column().apply{background=menuSurface(t);setPadding(t.dp(6),t.dp(4),t.dp(6),t.dp(4))}
        val name=t.text("",16f,t.white,true);detail.addView(name)
        val art=FrameLayout(t.c);detail.addView(art,LinearLayout.LayoutParams(-1,0,1f))
        val description=t.text("",11f,t.muted);detail.addView(description)
        val stock=t.text("",12f,t.white,true);detail.addView(stock)
        val stockBar=ProgressBar(t.c,null,android.R.attr.progressBarStyleHorizontal).apply{max=1000;progressTintList=ColorStateList.valueOf(t.gold)}
        detail.addView(stockBar,LinearLayout.LayoutParams(-1,t.dp(5)))
        val hold=t.text("",11f,t.white);detail.addView(hold)
        val heldBar=ProgressBar(t.c,null,android.R.attr.progressBarStyleHorizontal).apply{max=1000;progressTintList=ColorStateList.valueOf(t.shield)}
        detail.addView(heldBar,LinearLayout.LayoutParams(-1,t.dp(5)))
        lateinit var refresh:()->Unit
        lateinit var showList:()->Unit
        fun trade(buy:Boolean){
            click();if(!current())return
            val item=selected
            CargoTradeDialog.show(t,frame,s,item,buy){n->
                status.text=(if(buy)"Куплено " else "Продано ")+n+" "+item.unit+" · "+item.label;changed();refresh()
            }
        }
        val actions=t.row()
        val buy=t.goldButton("Купить"){trade(true)}
        val sell=tabletButton(t,"Продать"){trade(false)}
        for(b in listOf(buy,sell))actions.addView(b,LinearLayout.LayoutParams(0,t.compactHeight(35,30),1f).apply{setMargins(t.dp(1),t.dp(2),t.dp(1),0)})
        detail.addView(actions);pair.addView(detail,LinearLayout.LayoutParams(0,-1,1f))
        frame.addView(pair,LinearLayout.LayoutParams(-1,0,1f))
        val footer=t.row()
        val repair=t.goldButton("Ремонт"){click();val n=if(current())s.stationRepair() else 0;status.text=if(n>0)"Восстановлено "+n+" ед." else "Ремонт не требуется или нет ресурсов";changed();refresh()}
        footer.addView(repair,LinearLayout.LayoutParams(0,t.compactHeight(34,29),1f))
        footer.addView(tabletButton(t,"Отстыковаться"){click();if(current()&&s.departDock()){changed();popup.dismiss()}},LinearLayout.LayoutParams(0,t.compactHeight(34,29),1f))
        frame.addView(footer)
        data class Row(val item:CargoItem,val stock:TextView,val price:TextView)
        val rows=mutableListOf<Row>()
        fun filtered()=items.filter{when(category){1->it.group.ordinal<6;2->it.group==CargoGroup.REFINED;3->it.group==CargoGroup.COMPONENTS;4->it.group==CargoGroup.PRODUCTS;else->true}}
        fun updateArt(){name.text=selected.label;description.text=selected.description;art.removeAllViews();art.addView(MaterialGlyph(t,selected),FrameLayout.LayoutParams(-1,-1))}
        showList={
            tabs.removeAllViews()
            listOf("Все","Сырьё","Материалы","Компоненты","Изделия").forEachIndexed{index,label->tabs.addView(tabletButton(t,label,index==category){category=index;filtered().firstOrNull()?.let{selected=it};showList();sc.scrollTo(0,0);refresh()},LinearLayout.LayoutParams(0,t.compactHeight(30,26),1f))}
            list.removeAllViews();rows.clear()
            filtered().forEach{item->
                val row=t.row().apply{background=menuSurface(t,item==selected);setOnClickListener{selected=item;showList();refresh()}}
                val left=t.row();left.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(t.dp(32),t.dp(30)));left.addView(t.text(item.label,11f,t.white,true).apply{maxLines=2},LinearLayout.LayoutParams(0,-2,1f))
                row.addView(left,LinearLayout.LayoutParams(0,-2,1.6f))
                val count=t.text("",11f,t.white);val price=t.text("",11f,t.gold,true)
                row.addView(count,LinearLayout.LayoutParams(0,-2,1f));row.addView(price,LinearLayout.LayoutParams(0,-2,.8f))
                list.addView(row,LinearLayout.LayoutParams(-1,t.compactHeight(36,31)).apply{bottomMargin=t.dp(2)})
                rows.add(Row(item,count,price))
            }
            updateArt()
        }
        fun fill(bar:ProgressBar,value:Int,max:Long){bar.progress=if(max<=0L)0 else (value.toLong()*1000/max).coerceIn(0L,1000L).toInt()}
        refresh={
            if(!current())popup.dismiss()
            cash.text="М7: "+s.credits+" кр. · Станция: "+market.balance(station)+" кр. · Доставлено NPC: "+CargoHold.massText(market.deliveredKg)
            rows.forEach{row->row.stock.text=market.quantity(station,row.item).toString()+" "+row.item.unit;row.price.text=s.cargoBuyUnit(row.item).toString()+" кр."}
            val quantity=market.quantity(station,selected)
            val held=s.cargo[selected.ordinal];val capacity=held.toLong()+s.cargoHold.freeUnits(selected)
            stock.text="На станции: "+quantity+" "+selected.unit
            hold.text="В трюме: "+held+" / "+capacity+" "+selected.unit
            fill(stockBar,quantity,StationEconomy.LIMIT.toLong());fill(heldBar,held,capacity)
            buy.text="Купить · "+s.cargoBuyUnit(selected)+" кр."
            sell.text="Продать · "+s.cargoSellUnit(selected)+" кр."
            buy.isEnabled=current()&&s.maxCargoBuy(selected)>0;sell.isEnabled=current()&&s.maxCargoSell(selected)>0
            repair.text="Ремонт · "+s.stationRepairPrice+" кр. / 400"
            repair.isEnabled=current()&&(s.hp<24800||s.armor<s.maxArmor)&&market.quantity(station,CargoItem.ARMOR_PANEL)>0&&s.credits>=s.stationRepairPrice
        }
        showList();refresh()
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
