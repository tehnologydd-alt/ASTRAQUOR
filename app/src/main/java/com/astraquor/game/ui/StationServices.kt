package com.astraquor.game.ui

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.*
import com.astraquor.game.model.*

/** Actual local stock and quotes, with the same categories as the M7 cargo hold. */
object StationServices{
    fun show(theme:Theme,anchor:View,s:GameState,changed:()->Unit){
        if(s.stationTerminalOpen)return
        val t=theme.forMenu()
        val station=s.dockedStation?:return
        val market=s.localStationMarket?:return
        val sector=s.sector
        val faction=s.currentSystem.stationFaction
        val green=0xff70e5a8.toInt();val red=0xffff777d.toInt()
        fun click(){s.soundEvent?.invoke("interface/ui_click.ogg")}
        fun current()=s.sector==sector&&s.dockedStation==station
        val popup=PopupWindow(t.c)
        val frame=t.column().apply{
            background=menuSurface(t,root=true);setPadding(t.dp(8),t.dp(6),t.dp(8),t.dp(6))
            isFocusableInTouchMode=true
        }
        val title=t.row()
        val titleText=if(faction!=null)Catalog.factions[faction].name+" · "+s.docking.stationName else s.docking.stationName
        title.addView(t.text("ТОРГОВЫЙ ЗАЛ · "+titleText,15f,t.gold,true),LinearLayout.LayoutParams(0,-2,1f))
        title.addView(tabletButton(t,"×"){click();popup.dismiss()},LinearLayout.LayoutParams(t.dp(44),t.compactHeight(32,28)))
        frame.addView(title)
        val finance=t.row()
        val cash=t.text("",11f,t.gold,true);finance.addView(cash,LinearLayout.LayoutParams(0,-2,1f))
        val access=t.text("",11f,t.muted,true);finance.addView(access)
        frame.addView(finance)
        lateinit var refresh:()->Unit
        lateinit var showList:()->Unit
        val permit=t.goldButton("Получить разрешение на торговлю"){
            click()
            if(current()&&faction!=null&&s.requestFactionTradePermit(faction)){changed();refresh()}
        }
        frame.addView(permit,LinearLayout.LayoutParams(-1,t.compactHeight(32,28)))
        val status=t.text("",10.5f,t.muted);status.visibility=View.GONE;frame.addView(status)
        fun report(message:String){status.text=message;status.visibility=View.VISIBLE}
        val service=t.row()
        if(market.role(station)==StationKind.SHIPYARD)
            service.addView(tabletButton(t,"Верфь · заказы NPC"){click();if(current())ShipyardView.show(t,frame,s,sectorName=sector,station=station)},LinearLayout.LayoutParams(0,t.compactHeight(30,26),1f))
        if(sector=="Альтаир-7")service.addView(t.text("Обслуживание NPC · автоматически",10.5f,t.muted),LinearLayout.LayoutParams(0,-2,1f))
        if(service.childCount>0)frame.addView(service)
        val items=CargoItem.values().toList()
        var category=TradeCategory.ALL
        var scope=0
        var selected:CargoItem?=items.firstOrNull()
        val tabs=t.row();frame.addView(tabs)
        val controls=t.row()
        val search=EditText(t.c).apply{
            hint="Поиск товара";setSingleLine(true);textSize=11.5f;setTextColor(t.white);setHintTextColor(t.muted)
            setPadding(t.dp(6),0,t.dp(6),0);background=menuSurface(t)
            imeOptions=android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH or android.view.inputmethod.EditorInfo.IME_FLAG_NO_EXTRACT_UI
            contentDescription="Поиск товара по названию или описанию"
        }
        controls.addView(search,LinearLayout.LayoutParams(0,t.compactHeight(32,28),1.35f))
        val scopes=t.row()
        controls.addView(scopes,LinearLayout.LayoutParams(0,-2,1.65f).apply{leftMargin=t.dp(3)})
        frame.addView(controls,LinearLayout.LayoutParams(-1,-2).apply{topMargin=t.dp(2);bottomMargin=t.dp(3)})
        val pair=t.row().apply{gravity=Gravity.TOP}
        val listPanel=t.column().apply{background=menuSurface(t);setPadding(t.dp(5),t.dp(3),t.dp(5),t.dp(3))}
        val catalogLabel=t.text("Каталог",10f,t.muted,true);listPanel.addView(catalogLabel)
        fun profileCategories(accepts:(CargoItem)->Boolean)=TradeCategory.values()
            .filter{it!=TradeCategory.ALL&&items.any{item->it.contains(item)&&accepts(item)}}
            .joinToString(", "){it.label.lowercase(java.util.Locale.forLanguageTag("ru"))}
            .ifEmpty{"—"}
        val profile=t.text("Профиль · закупка: "+profileCategories(s::stationRegularBuyer)+
            " · продажа: "+profileCategories(s::stationSells),10f,t.gold)
        listPanel.addView(profile)
        val header=t.row()
        fun head(label:String,w:Float){header.addView(t.text(label,9.5f,t.gold,true),LinearLayout.LayoutParams(0,-2,w))}
        head("ТОВАР",2.3f);head("К продаже",1f);head("М7",.8f);head("Купить",.9f);head("Продать",.9f)
        listPanel.addView(header)
        val list=t.column();val sc=ScrollView(t.c).apply{addView(list)}
        listPanel.addView(sc,LinearLayout.LayoutParams(-1,0,1f))
        pair.addView(listPanel,LinearLayout.LayoutParams(0,-1,1.65f).apply{rightMargin=t.dp(5)})
        val detail=t.column().apply{background=menuSurface(t);setPadding(t.dp(6),t.dp(4),t.dp(6),t.dp(4))}
        val name=t.text("",15f,t.white,true);detail.addView(name)
        val group=t.text("",10f,t.gold,true);detail.addView(group)
        val art=FrameLayout(t.c);detail.addView(art,LinearLayout.LayoutParams(-1,0,1f))
        val description=t.text("",10.5f,t.muted).apply{maxLines=3};detail.addView(description)
        val stock=t.text("",11f,t.white,true);detail.addView(stock)
        val hold=t.text("",11f,t.white);detail.addView(hold)
        val quote=t.text("",11f,t.gold,true);detail.addView(quote)
        val availability=t.text("",10.5f,t.muted);detail.addView(availability)
        fun trade(buy:Boolean){
            click();if(!current())return
            val item=selected?:return
            CargoTradeDialog.show(t,frame,s,item,buy){n->
                report((if(buy)"Куплено " else "Продано ")+n+" "+item.unit+" · "+item.label)
                changed();refresh()
            }
        }
        val actions=t.row()
        val buy=t.goldButton("Купить"){trade(true)}
        val sell=tabletButton(t,"Продать"){trade(false)}
        for(b in listOf(buy,sell))actions.addView(b,LinearLayout.LayoutParams(0,t.compactHeight(35,30),1f).apply{setMargins(t.dp(1),t.dp(2),t.dp(1),0)})
        detail.addView(actions);pair.addView(detail,LinearLayout.LayoutParams(0,-1,1f))
        frame.addView(pair,LinearLayout.LayoutParams(-1,0,1f))
        val footer=t.row()
        val repair=t.goldButton("Ремонт"){
            click();val n=if(current())s.stationRepair() else 0
            report(if(n>0)"Восстановлено "+n+" ед." else "Ремонт не требуется или нет ресурсов")
            changed();refresh()
        }
        footer.addView(repair,LinearLayout.LayoutParams(0,t.compactHeight(34,29),1f))
        footer.addView(tabletButton(t,"Отстыковаться"){click();if(current()&&s.departDock()){changed();popup.dismiss()}},LinearLayout.LayoutParams(0,t.compactHeight(34,29),1f))
        frame.addView(footer)
        data class Row(val item:CargoItem,val stock:TextView,val held:TextView,val buy:TextView,val sell:TextView)
        val rows=mutableListOf<Row>()
        fun filtered()=items.filter{item->
            category.contains(item)&&TradeCategory.matches(item,search.text.toString())&&when(scope){
                1->s.stationSells(item)&&market.availableForSale(station,item)>0
                2->item.tradeable&&s.cargo[item.ordinal]>0
                else->s.stationSells(item)||s.stationRegularBuyer(item)||(s.stationBuys(item)&&s.cargo[item.ordinal]>0)
            }
        }
        fun updateArt(){
            val item=selected
            name.text=item?.label?:"Товар не выбран"
            group.text=item?.let{TradeCategory.of(it).label}.orEmpty()
            description.text=item?.description.orEmpty()
            art.removeAllViews()
            if(item!=null)art.addView(MaterialGlyph(t,item),FrameLayout.LayoutParams(-1,-1))
        }
        fun drawFilters(){
            tabs.removeAllViews()
            TradeCategory.values().forEach{c->tabs.addView(tabletButton(t,c.label,c==category){
                click();category=c;drawFilters();showList();sc.scrollTo(0,0);refresh()
            },LinearLayout.LayoutParams(0,t.compactHeight(31,27),if(c==TradeCategory.COMPONENTS)1.35f else 1f))}
            scopes.removeAllViews()
            listOf("К продаже","Сдать из трюма").forEachIndexed{i,label->
                val filter=i+1
                scopes.addView(tabletButton(t,label,filter==scope){click();scope=if(scope==filter)0 else filter;drawFilters();showList();sc.scrollTo(0,0);refresh()},
                    LinearLayout.LayoutParams(0,t.compactHeight(32,28),1f))
            }
        }
        showList={
            val visible=filtered()
            catalogLabel.text="Каталог · "+visible.size+" поз. · "+when(scope){1->"К продаже";2->"Сдать из трюма";else->"Профиль станции"}
            if(selected==null||visible.none{it==selected})selected=visible.firstOrNull()
            list.removeAllViews();rows.clear()
            visible.forEach{item->
                val row=t.row().apply{background=menuSurface(t,item==selected);setOnClickListener{click();selected=item;showList();refresh()}}
                val left=t.row()
                left.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(t.dp(33),t.dp(32)))
                left.addView(t.text(item.label,11f,if(item==selected)t.gold else t.white,true).apply{maxLines=2},LinearLayout.LayoutParams(0,-2,1f))
                row.addView(left,LinearLayout.LayoutParams(0,-2,2.3f))
                fun value(w:Float,color:Int):TextView=t.text("",10.5f,color,true).also{row.addView(it,LinearLayout.LayoutParams(0,-2,w))}
                val count=value(1f,t.white);val held=value(.8f,t.white);val buyPrice=value(.9f,t.gold);val sellPrice=value(.9f,green)
                list.addView(row,LinearLayout.LayoutParams(-1,t.compactHeight(40,35)).apply{bottomMargin=t.dp(2)})
                rows.add(Row(item,count,held,buyPrice,sellPrice))
            }
            if(visible.isEmpty())list.addView(t.text(if(scope==2&&category==TradeCategory.ALL&&search.text.isBlank())
                "В трюме нет торговых товаров. Запасы для продажи перенесите со склада в трюм." else "Нет товаров по выбранным условиям",12f,t.muted))
            updateArt()
        }
        refresh={
            if(!current())popup.dismiss()
            cash.text="М7: "+s.credits+" кр. · Станция: "+market.balance(station)+" кр."
            val tradeAccess=s.playerStationTradeAccess
            access.text="Торговля: "+tradeAccess.label+if(s.playerStationDiscount>0)" · скидка до "+s.playerStationDiscount+"%" else ""
            access.setTextColor(if(tradeAccess==TradeAccess.OPEN)green else if(tradeAccess==TradeAccess.REQUIRED)t.gold else red)
            permit.visibility=if(tradeAccess==TradeAccess.REQUIRED)View.VISIBLE else View.GONE
            permit.isEnabled=current()&&faction!=null&&s.canContactFaction(faction)
            permit.text=if(faction!=null&&s.canContactFaction(faction))"Получить разрешение на торговлю" else "Разрешение оформляется в секторе фракции"
            if(filtered()!=rows.map{it.item})showList()
            rows.forEach{row->
                val item=row.item
                val qty=if(s.stationSells(item))market.availableForSale(station,item) else 0
                row.stock.text=if(s.stationSells(item))qty.toString()+" "+item.unit else "—"
                row.stock.setTextColor(if(qty>0&&s.stationSells(item))green else t.muted)
                row.held.text=s.cargo[item.ordinal].toString()+" "+item.unit
                row.buy.text=if(s.stationSells(item)&&qty>0)s.cargoBuyUnit(item).toString() else "—"
                row.sell.text=when{
                    !s.stationBuys(item)->"Не закупает"
                    s.stationRegularBuyer(item)->s.cargoSellUnit(item).toString()
                    else->s.cargoSellUnit(item).toString()+" · выкуп"
                }
                row.sell.setTextColor(when{
                    !s.stationBuys(item)->t.muted
                    s.stationRegularBuyer(item)->green
                    else->t.gold
                })
            }
            val item=selected
            if(item==null){
                stock.text="";hold.text="";quote.text="";availability.text=""
                buy.text="Купить";sell.text="Продать";buy.isEnabled=false;sell.isEnabled=false
            }else{
                val quantity=market.quantity(station,item)
                val held=s.cargo[item.ordinal]
                stock.text=if(s.stationSells(item))"Запас: "+quantity+" · резерв: "+market.protectedStock(station,item)+" · к продаже: "+market.availableForSale(station,item)+" "+item.unit else "Станция не продаёт этот товар"
                hold.text="В трюме: "+held+" "+item.unit+" · Склад: "+s.warehouse[item.ordinal]+" "+item.unit
                quote.text=if(item.tradeable){
                    val base=market.buyPrice(item);val actual=s.cargoBuyUnit(item)
                    (if(s.stationSells(item))"Купить: "+actual+" кр." else "Не продаётся")+" · "+
                        (if(s.stationBuys(item))(if(s.stationRegularBuyer(item))"Продать: " else "Выкуп: ")+s.cargoSellUnit(item)+" кр." else "Не закупается")+" / "+item.unit+
                        (if(actual>0&&actual<base)" · выгода "+(base-actual)+" кр." else "")
                }else "Только бортовое производство / оснащение"
                val maxBuy=s.maxCargoBuy(item);val maxSell=s.maxCargoSell(item)
                availability.text=when{
                    !item.tradeable->"Торговля этим изделием не предусмотрена"
                    tradeAccess!=TradeAccess.OPEN->tradeAccess.label
                    s.battle->"Торговля недоступна в бою"
                    !s.stationBuys(item)&&held>0->"Товар вне профиля станции. Здесь не закупается. Продайте на торговой станции."
                    held==0&&s.warehouse[item.ordinal]>0->"Для продажи перенесите товар со склада в трюм."
                    held>0&&s.stationBuys(item)&&maxSell==0&&s.unreservedPacked(item)==0L->"Груз зарезервирован для производства или контракта."
                    held>0&&s.stationBuys(item)&&maxSell==0&&market.room(station,item)==0->"Нет места на складе станции."
                    held>0&&s.stationBuys(item)&&maxSell==0&&market.balance(station)<s.cargoSellUnit(item)->"Недостаточно кредитов у станции."
                    s.stationBuys(item)&&!s.stationRegularBuyer(item)->"Вне профиля · выкуп "+s.cargoSellUnit(item)+" вместо "+market.sellPrice(item)+" кр./"+item.unit+" · продать: "+maxSell+" "+item.unit
                    !s.stationSells(item)->"Только закупка · продать: "+maxSell+" "+item.unit
                    market.availableForSale(station,item)==0->"Резерв защищён · продать можно: "+maxSell+" "+item.unit
                    else->"Доступно купить: "+maxBuy+" · продать: "+maxSell+" "+item.unit
                }
                buy.text="Купить";sell.text="Продать"
                buy.isEnabled=current()&&maxBuy>0;sell.isEnabled=current()&&maxSell>0
            }
            repair.text="Ремонт · "+s.stationRepairPrice+" кр. / 400"
            repair.isEnabled=current()&&s.playerStationAllowed&&(s.hp<s.maxHull||s.armor<s.maxArmor)&&market.availableForSale(station,CargoItem.ARMOR_PANEL)>0&&s.credits>=s.stationRepairPrice
        }
        search.addTextChangedListener(object:TextWatcher{
            override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){showList();sc.scrollTo(0,0);refresh()}
            override fun afterTextChanged(s:Editable?){}
        })
        drawFilters();showList();refresh()
        val viewport=android.graphics.Rect();anchor.getWindowVisibleDisplayFrame(viewport)
        popup.contentView=frame;popup.width=(viewport.width()-t.dp(28)).coerceAtLeast(t.dp(200));popup.height=(viewport.height()-t.dp(24)).coerceAtLeast(t.dp(180))
        popup.isFocusable=true;popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT));popup.elevation=t.dp(10).toFloat()
        popup.softInputMode=android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN
        popup.showAtLocation(anchor,Gravity.CENTER,0,0);frame.requestFocus()
        s.stationTerminalOpen=true
        val updater=object:Runnable{override fun run(){if(popup.isShowing){refresh();frame.postDelayed(this,1000)}}}
        frame.postDelayed(updater,1000)
        popup.setOnDismissListener{s.stationTerminalOpen=false;frame.removeCallbacks(updater)}
    }
}
