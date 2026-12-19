package com.astraquor.game.ui

import android.view.View
import android.view.Gravity
import android.widget.*
import com.astraquor.game.model.*
import com.astraquor.game.render.ArkonM7

/** Unified catalogue: one category rail, compact cards and one live detail pane.
 * Every action uses the existing inventory and equipment APIs. */
class MarketScreen(private val t:Theme,private val s:GameState,private val open:(String)->Unit,
    private val back:()->Unit,private val changed:()->Unit,private val trackScroll:(String,ScrollView)->Unit){
    private data class Item(val key:String,val name:String,val info:String,val detail:String,val price:Int,
        val owned:()->Int,val installed:()->Boolean={false},val art:()->View,
        val buy:(()->Boolean)?=null,val sell:(()->Boolean)?=null,val equip:(()->Boolean)?=null,
        val link:String?=null,val comparison:String="",val canBuy:(()->Boolean)?=null,val canSell:(()->Boolean)?=null,val sellLabel:String="Продать",val cargoItem:CargoItem?=null)
    private val categories=listOf("Вооружение","Ракеты","Щиты","Реакторы","Двигатели","Броня","Дроны","Истребители","Сканеры","Ресурсы","Оборудование","Фракции")
    private val compact=t.c.resources.configuration.screenHeightDp<420
    private val bh=if(compact)25 else 32
    private fun panel()=t.column().apply{background=t.panel(0xf008101a.toInt());setPadding(t.dp(4),t.dp(4),t.dp(4),t.dp(4))}
    private fun glyph(name:String):View=t.text(name,22f,t.orange,true).apply{gravity=Gravity.CENTER;background=t.panel(0xff101116.toInt())}
    private fun delta(new:Int,old:Int)=(new-old).let{if(it>=0)"+"+it else it.toString()}
    private fun inventory(category:String):List<Item> = when(category){
        "Вооружение"->TurretType.values().map{m->Item("turret_"+m.name,m.label,"Урон "+m.damage+" · "+m.mount.name,
            "Дальность "+m.range.toInt()+" м\nЦикл "+m.interval+" с\nЭнергия "+m.energy+"\nНаведение "+m.slew.toInt()+"°/с",m.price,{s.turretStock[m.ordinal]},{s.turretSlots.any{it==m}},
            {t.image("card0")},{s.buyTurret(m)},link="Вооружение",comparison=WeaponLayout.classes.indices.firstOrNull{WeaponLayout.compatible(it,m)}?.let{i->s.turretSlots[i]?.let{"Урон "+delta(m.damage,it.damage)+" · энергия "+delta(m.energy,it.energy)}}?:"Свободный совместимый слот")}
        "Ракеты"->listOf(Item("launcher","Ракетная система","8 пусковых шахт","Установка системы запуска",Catalog.price(1),{s.stock[1]},{s.installed[1]},{t.image("card1")},{s.buy(1)},equip={s.install(1)},link="Ракеты"))+
            MissileType.values().map{m->Item("missile_"+m.name,m.label,"Урон "+m.damage,"Бонус по щиту "+m.shieldBonus+"\n"+if(m.jam)"Подавление атак" else "Боекомплект М7",m.price,{s.missileStock[m.ordinal]},{s.selectedMissile==m},{glyph("▰  "+m.label.take(1))},{s.buyMissile(m)},{s.sellMissile(m)},{s.selectMissile(m)},"Ракеты")}
        "Щиты"->ShieldGenerator.values().map{m->Item("shield_"+m.name,m.label,"Щит "+m.capacity+" · "+m.recovery+"/с","Ёмкость "+m.capacity+"\nРегенерация "+m.recovery+" ед./с\nЗадержка "+m.delay.toInt()+" с\n"+m.pointsPerEnergy+" щита / энергия",m.price,{s.shieldStock[m.ordinal]},{s.shieldGenerator==m},{ShieldGeneratorPreview(t,m)},
            if(m==ShieldGenerator.BASIC)null else {{s.buyShield(m)}},if(m==ShieldGenerator.BASIC)null else {{s.sellShield(m)}},{s.equipShield(m)},"Генераторы щитов","Ёмкость "+delta(m.capacity,s.maxShield)+" · реген. "+delta(m.recovery,s.shieldRecoveryRate))}
        "Реакторы"->ReactorType.values().map{m->Item("reactor_"+m.name,m.label,""+m.capacity+" Э · "+m.generation+"/с",m.role+"\nЁмкость "+m.capacity+"\nВыработка "+m.generation+" ед./с",m.price,{s.reactorStock[m.ordinal]},{s.reactor==m},{ReactorPreview(t,m)},
            if(m==ReactorType.BASIC)null else {{s.buyReactor(m)}},if(m==ReactorType.BASIC)null else {{s.sellReactor(m)}},{s.equipReactor(m)},"Реакторы","Ёмкость "+delta(m.capacity,s.maxEnergy)+" · выработка "+delta(m.generation,s.energyRecoveryRate))}
        "Двигатели"->EngineType.values().map{m->val p=m.profile(0);Item("engine_"+m.name,m.label,p.forward.toInt().toString()+" м/с · "+p.yaw.toInt()+"°/с",m.role+"\nСкорость "+p.forward.toInt()+" м/с\nРазгон "+p.acceleration.toInt()+" м/с²\nТорможение "+p.braking.toInt()+" м/с²",m.price,{s.engineStock[m.ordinal]},{s.engine==m},{EnginePreview(t,m)},
            if(m==EngineType.BASIC)null else {{s.buyEngine(m)}},if(m==EngineType.BASIC)null else {{s.sellEngine(m)}},{s.equipEngine(m)},"Двигатели","Скорость "+delta(p.forward.toInt(),s.flightProfile.forward.toInt())+" м/с · поворот "+delta(p.yaw.toInt(),s.flightProfile.yaw.toInt())+"°/с")}
        "Броня"->ArmorPlate.values().map{m->Item("armor_"+m.name,m.label,m.capacity.toString()+" · "+m.resistance+"%",m.role+"\nПрочность "+m.capacity+"\nСопротивление "+m.resistance+"%",m.price,{s.armorStock[m.ordinal]},{s.armorPlate==m},{ArmorPlatePreview(t,m)},
            if(m==ArmorPlate.BASIC)null else {{s.buyArmor(m)}},if(m==ArmorPlate.BASIC)null else {{s.sellArmor(m)}},{s.equipArmor(m)},"Бронепластины","Прочность "+delta(m.capacity,s.maxArmor)+" · сопротивление "+delta(m.resistance,s.armorPlate.resistance)+" п.п.")}
        "Сканеры"->ScannerType.values().map{m->Item("scanner_"+m.name,m.label,m.cost.toString()+" Э / скан",m.role+"\nРасход "+m.cost+" энергии",m.price,{s.scannerStock[m.ordinal]},{s.scanner==m},{ScannerPreview(t,m)},
            if(m==ScannerType.BASIC)null else {{s.buyScanner(m)}},if(m==ScannerType.BASIC)null else {{s.sellScanner(m)}},{s.equipScanner(m)},"Сканеры")}
        "Ресурсы"->CargoItem.values().filter{it.tradeable}.map{m->Item("cargo_"+m.name,m.label,"Цена за 1 "+m.unit,
            m.description+"\nМасса "+CargoHold.massText(m.kg.toLong())+"\nОбъём "+CargoHold.volumeText(m.litres.toLong())+
                "\nМожно принять "+s.cargoHold.freeUnits(m)+" "+m.unit,
            s.cargoBuyUnit(m),{s.cargo[m.ordinal]},art={MaterialGlyph(t,m)},buy={s.buyCargo(m,1)},sell={s.sellCargo(m,1)},
            link="Грузовой трюм",canBuy={s.maxCargoBuy(m)>0},canSell={s.maxCargoSell(m)>0},cargoItem=m)}
        "Оборудование"->listOf(0,9,10).map{i->Item("module_"+i,Catalog.modules[i],"Слот "+(i+1),"Модуль корабля · установка через оборудование",Catalog.price(i),{s.stock[i]},{s.installed[i]},{glyph("▣")},{s.buy(i)},equip={s.install(i)},link="Модули")}
        "Дроны","Истребители"->(if(category=="Дроны")listOf(CargoItem.MINING_DRONE,CargoItem.REPAIR_DRONE,CargoItem.PROBE) else listOf(CargoItem.LIGHT_FIGHTER,CargoItem.HEAVY_FIGHTER)).map{m->
            val count=when(m){CargoItem.MINING_DRONE->s.mining.integrity.available;CargoItem.REPAIR_DRONE->s.repairDrone.integrity.available;CargoItem.PROBE->s.scout.integrity.available;CargoItem.LIGHT_FIGHTER->s.fighters.total(FighterWing.Kind.LIGHT);else->s.fighters.total(FighterWing.Kind.HEAVY)}
            val info=when(m){CargoItem.MINING_DRONE->"Добыча · 10 т / рейс";CargoItem.REPAIR_DRONE->"Ремонт · 90 м/с";CargoItem.PROBE->"Разведка · 180 м/с";CargoItem.LIGHT_FIGHTER->"L-F7 · кинетика";else->"HF-7 · лазеры + ракеты"}
            Item("future_"+m.name,m.label.removeSuffix(" (в упаковке)"),info,"Штатных аппаратов: "+count+"\nВ упаковке: "+s.cargo[m.ordinal]+"\nПроизводство: планирование по чертежу",0,{s.cargo[m.ordinal]}, {count>0}, art={MaterialGlyph(t,m)},link="Дроны")
        }
        "Фракции"->Catalog.factions.mapIndexed{i,f->Item("faction_"+i,f.name,f.geometry,f.epithet+"\n"+f.classes.joinToString(" · "),0,{0},art={t.text(f.symbol,28f,f.color,true).apply{gravity=Gravity.CENTER}},link="Фракции")}
        else->emptyList()
    }
    fun build(category:String,key:String,filter:Int,selectCategory:(String)->Unit,selectItem:(String)->Unit,selectFilter:(Int)->Unit):View{
        val root=FrameLayout(t.c);root.addView(MenuSky(t),FrameLayout.LayoutParams(-1,-1))
        val layout=t.column().apply{setPadding(t.dp(4),t.dp(4),t.dp(4),t.dp(4))}
        root.addView(layout,FrameLayout.LayoutParams(-1,-1))
        val header=t.row().apply{background=t.panel()}
        header.addView(t.iconButton("‹","menu",back),LinearLayout.LayoutParams(t.dp(40),t.dp(bh)))
        header.addView(t.text("ASTRAQUOR / МАГАЗИН И КАТАЛОГ",14f,t.orange,true),LinearLayout.LayoutParams(0,-2,1f))
        val balance=t.text(s.credits.toString()+" кр.",12f,t.gold,true);header.addView(balance);layout.addView(header)
        val workspace=t.row().apply{gravity=Gravity.TOP}
        val rail=panel()
        val railScroll=ScrollView(t.c).apply{addView(rail)}
        categories.forEach{n->val b=t.iconButton(n,when(n){"Щиты"->"shield";"Реакторы"->"bolt";"Броня"->"armor";"Двигатели"->"up";"Сканеры"->"radar";"Ресурсы"->"box";"Фракции","Дроны","Истребители"->"fleet";"Оборудование"->"gear";else->"battle"}){selectCategory(n)}.apply{textSize=11f;maxLines=1;if(n==category)background=t.buttonSurface(t.orange,true)}
            rail.addView(b,LinearLayout.LayoutParams(-1,t.dp(bh)).apply{bottomMargin=t.dp(2)})}
        workspace.addView(railScroll,LinearLayout.LayoutParams(t.dp(if(compact)100 else 128),-1))
        trackScroll("market:rail",railScroll)
        val center=panel()
        val tabs=t.row();listOf("Все","В наличии","Доступно").forEachIndexed{i,n->
            tabs.addView(t.button(n){selectFilter(i)}.apply{textSize=10f;if(i==filter)background=t.buttonSurface(t.orange,true)},LinearLayout.LayoutParams(0,t.dp(bh),1f))
        };center.addView(tabs)
        val items=inventory(category).filter{when(filter){1->it.owned()>0||it.installed();2->it.buy!=null&&s.credits>=it.price&&(it.canBuy?.invoke()?:true);else->true}}
        val selected=items.firstOrNull{it.key==key}?:items.firstOrNull()
        val goods=t.column()
        val gs=ScrollView(t.c).apply{addView(goods)}
        val columns=if(t.c.resources.configuration.screenWidthDp>=940)3 else 2
        items.chunked(columns).forEach{group->
            val row=t.row().apply{gravity=Gravity.TOP}
            group.forEach{item->
                val card=panel().apply{if(item==selected)background=t.activePanel(0xff38220e.toInt(),t.orange)}
                card.addView(item.art(),LinearLayout.LayoutParams(-1,t.dp(if(compact)42 else 60)))
                card.addView(t.text(item.name,11f,t.white,true).apply{maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END})
                card.addView(t.text(item.info,10f,t.muted).apply{maxLines=2})
                val value=if(item.key.startsWith("future_"))"Штатный аппарат" else if(item.installed())"Установлено" else if(item.price>0)item.price.toString()+" кр."+(item.cargoItem?.let{"/"+it.unit}?:"") else "Каталог"
                card.addView(t.text(value,11f,t.gold,true))
                card.setOnClickListener{selectItem(item.key)}
                card.addView(t.button("Подробнее"){selectItem(item.key)}.apply{textSize=10f},LinearLayout.LayoutParams(-1,t.compactHeight(26,22)))
                row.addView(card,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(t.dp(2),t.dp(2),t.dp(2),t.dp(2))})
            }
            repeat(columns-group.size){row.addView(View(t.c),LinearLayout.LayoutParams(0,1,1f))}
            goods.addView(row)
        }
        if(items.isEmpty())goods.addView(t.text("Нет товаров по выбранному фильтру",12f,t.muted))
        center.addView(gs,LinearLayout.LayoutParams(-1,0,1f));center.addView(t.text("Позиций: "+items.size,10f,t.muted))
        trackScroll("market:"+category+":"+filter,gs)
        workspace.addView(center,LinearLayout.LayoutParams(0,-1,2.3f).apply{leftMargin=t.dp(4);rightMargin=t.dp(4)})
        val details=panel();val ds=ScrollView(t.c).apply{addView(details)}
        if(selected!=null){
            val item=selected
            details.addView(t.text(item.name,14f,t.orange,true))
            val preview=if(item.key.startsWith("turret_"))TurretType.values().firstOrNull{"turret_"+it.name==item.key}?.let{ShipPreview(t,0,4,ArkonM7.weaponPreview(it))}?:item.art() else item.art()
            details.addView(preview,LinearLayout.LayoutParams(-1,t.dp(if(compact)60 else 90)))
            details.addView(t.text("ХАРАКТЕРИСТИКИ",10f,t.gold,true))
            details.addView(t.text(item.detail,11f,t.white))
            details.addView(t.text((if(item.key.startsWith("future_"))"В трюме: " else "В наличии: ")+item.owned()+(if(item.installed()&&!item.key.startsWith("future_"))" · установлено" else ""),11f,t.gold))
            if(item.comparison.isNotEmpty()){details.addView(t.text("СРАВНЕНИЕ С УСТАНОВЛЕННЫМ",10f,t.orange,true));details.addView(t.text(item.comparison,11f,t.white))}
            fun action(label:String,enabled:Boolean,primary:Boolean=false,run:()->Boolean){
                val b=(if(primary)t.goldButton(label){if(run()){changed();selectItem(item.key)}else Toast.makeText(t.c,"Действие недоступно",Toast.LENGTH_SHORT).show()} else t.button(label){if(run()){changed();selectItem(item.key)}else Toast.makeText(t.c,"Действие недоступно",Toast.LENGTH_SHORT).show()}).apply{isEnabled=enabled;textSize=11f}
                details.addView(b,LinearLayout.LayoutParams(-1,t.dp(bh)))
            }
            val cargoItem=item.cargoItem
            if(cargoItem!=null){
                val buy=t.goldButton("Купить · "+s.cargoBuyUnit(cargoItem)+" кр./"+cargoItem.unit){
                    CargoTradeDialog.show(t,root,s,cargoItem,true){changed();selectItem(item.key)}
                }.apply{isEnabled=s.maxCargoBuy(cargoItem)>0;textSize=11f}
                val sell=t.button("Продать · "+s.cargoSellUnit(cargoItem)+" кр./"+cargoItem.unit){
                    CargoTradeDialog.show(t,root,s,cargoItem,false){changed();selectItem(item.key)}
                }.apply{isEnabled=s.maxCargoSell(cargoItem)>0;textSize=11f}
                details.addView(buy,LinearLayout.LayoutParams(-1,t.dp(bh)))
                details.addView(sell,LinearLayout.LayoutParams(-1,t.dp(bh)))
            }else{
                item.buy?.let{action("Купить · "+item.price+" кр.",s.credits>=item.price&&(item.canBuy?.invoke()?:true),true,it)}
                item.equip?.let{action("Установить / выбрать",!s.battle&&!item.installed()&&(item.owned()>0||item.price==0),false,it)}
                item.sell?.let{action(item.sellLabel,item.owned()>0&&!s.battle&&(item.canSell?.invoke()?:true),false,it)}
            }
            item.link?.let{link->t.addButton(details,"Открыть систему"){open(link)}}
        }else details.addView(t.text("Выберите товар",12f,t.muted))
        workspace.addView(ds,LinearLayout.LayoutParams(0,-1,1.25f))
        layout.addView(workspace,LinearLayout.LayoutParams(-1,0,1f).apply{topMargin=t.dp(4);bottomMargin=t.dp(4)})
        layout.addView(t.text(if(selected==null)"КАТАЛОГ" else "СРАВНЕНИЕ  ·  "+(selected.comparison.ifEmpty{selected.info}),11f,t.gold,true).apply{background=t.panel();maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END})
        return root
    }
}
