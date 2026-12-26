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
    private fun panel()=t.column().apply{background=menuSurface(t);setPadding(t.dp(5),t.dp(4),t.dp(5),t.dp(4))}
    private fun glyph(name:String):View=t.text(name,22f,t.orange,true).apply{gravity=Gravity.CENTER;background=t.panel(0xff101116.toInt())}
    private fun delta(new:Int,old:Int)=(new-old).let{if(it>=0)"+"+it else it.toString()}
    private fun inventory(category:String):List<Item> = when(category){
        "Вооружение"->TurretType.values().map{m->Item("turret_"+m.name,m.label,"Урон "+m.damage+" · "+m.mount.name,
            "Дальность "+m.range.toInt()+" м\nЦикл "+m.interval+" с\nЭнергия "+m.energy+"\nНаведение "+m.slew.toInt()+"°/с",m.price,{s.turretStock[m.ordinal]},{s.turretSlots.any{it==m}},
            {ShipPreview(t,0,4,ArkonM7.weaponPreview(m),staticImage=true)},{s.buyTurret(m)},link="Вооружение",comparison=WeaponLayout.classes.indices.firstOrNull{WeaponLayout.compatible(it,m)}?.let{i->s.turretSlots[i]?.let{"Урон "+delta(m.damage,it.damage)+" · энергия "+delta(m.energy,it.energy)}}?:"Свободный совместимый слот")}
        "Ракеты"->listOf(Item("launcher","Ракетная система","8 пусковых шахт","Установка системы запуска",Catalog.price(1),{s.stock[1]},{s.installed[1]},{t.image("card1")},{s.buy(1)},equip={s.install(1)},link="Ракеты"))+
            MissileType.values().map{m->Item("missile_"+m.name,m.label,"Урон "+m.damage,"Дальность "+m.rangeMetres.toInt()+" м\nСкорость "+m.speedMetres.toInt()+" м/с\nНаведение "+m.guidance+"\nБонус по щиту "+m.shieldBonus+"\n"+if(m.jam)"Подавление атак" else "Боекомплект М7",m.price,{s.missileStock[m.ordinal]},{s.selectedMissile==m},{MissileCardArt(t,m.ordinal)},{s.buyMissile(m)},{s.sellMissile(m)},{s.selectMissile(m)},"Ракеты")}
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
    fun build(category:String,key:String,filter:Int,selectCategory:(String)->Unit,selectItem:(String)->Unit,selectFilter:(Int)->Unit,flight:(()->Unit)?=null):View{
        val root=FrameLayout(t.c);root.addView(MenuSky(t),FrameLayout.LayoutParams(-1,-1))
        val layout=t.column().apply{background=menuSurface(t,root=true);setPadding(t.dp(4),t.dp(4),t.dp(4),t.dp(4))}
        root.addView(layout,FrameLayout.LayoutParams(-1,-1))
        val nav=TabletNav(t,open,"Магазин",flight)
        layout.addView(nav.header(s.credits,back),LinearLayout.LayoutParams(-1,t.compactHeight(42,35)))
        val outer=t.row().apply{gravity=Gravity.TOP}
        outer.addView(nav.side(true),LinearLayout.LayoutParams(nav.railWidth,-1))
        val centerHost=t.column().apply{background=menuSurface(t);setPadding(t.dp(4),t.dp(3),t.dp(4),t.dp(3))}
        centerHost.addView(t.text("Торговый зал",16f,t.white,true))
        nav.subnav()?.let{centerHost.addView(it)}
        categories.chunked(6).forEach{group->
            val row=t.row()
            group.forEach{n->row.addView(tabletButton(t,if(n=="Истребители")"Авиация" else n,n==category){selectCategory(n)}.apply{textSize=10f},LinearLayout.LayoutParams(0,t.compactHeight(29,25),1f).apply{setMargins(t.dp(1),0,t.dp(1),t.dp(2))})}
            centerHost.addView(row)
        }
        val workspace=t.row().apply{gravity=Gravity.TOP}
        val center=panel()
        val tabs=t.row();listOf("Все","В наличии","Доступно").forEachIndexed{i,n->
            tabs.addView(tabletButton(t,n,i==filter){selectFilter(i)},LinearLayout.LayoutParams(0,t.compactHeight(28,24),1f))
        };center.addView(tabs)
        val items=inventory(category).filter{when(filter){1->it.owned()>0||it.installed();2->it.buy!=null&&s.credits>=it.price&&(it.canBuy?.invoke()?:true);else->true}}
        val selected=items.firstOrNull{it.key==key}?:items.firstOrNull()
        val goods=t.column()
        val gs=ScrollView(t.c).apply{addView(goods)}
        items.forEach{item->
            val card=t.row().apply{background=menuSurface(t,item==selected);setPadding(t.dp(2),t.dp(2),t.dp(2),t.dp(2));setOnClickListener{selectItem(item.key)}}
            card.addView(item.art(),LinearLayout.LayoutParams(t.dp(43),-1))
            val name=t.column().apply{gravity=Gravity.CENTER_VERTICAL}
            name.addView(t.text(item.name,11f,t.white,true).apply{maxLines=2})
            name.addView(t.text(if(item.installed())"Установлено" else item.owned().toString()+" в наличии",10f,t.muted))
            card.addView(name,LinearLayout.LayoutParams(0,-1,1f))
            card.addView(t.text(if(item.price>0)item.price.toString()+" кр." else "Каталог",11f,t.gold,true),LinearLayout.LayoutParams(-2,-2))
            goods.addView(card,LinearLayout.LayoutParams(-1,t.compactHeight(40,34)).apply{bottomMargin=t.dp(2)})
        }
        if(items.isEmpty())goods.addView(t.text("Нет товаров по выбранному фильтру",12f,t.muted))
        center.addView(gs,LinearLayout.LayoutParams(-1,0,1f));center.addView(t.text("Позиций: "+items.size,10f,t.muted))
        trackScroll("market:"+category+":"+filter,gs)
        workspace.addView(center,LinearLayout.LayoutParams(0,-1,1.15f).apply{rightMargin=t.dp(4)})
        val details=panel();val ds=ScrollView(t.c).apply{addView(details)}
        if(selected!=null){
            val item=selected
            details.addView(t.text(item.name,14f,t.orange,true))
            val preview=item.art()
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
        workspace.addView(ds,LinearLayout.LayoutParams(0,-1,1f))
        centerHost.addView(workspace,LinearLayout.LayoutParams(-1,0,1f).apply{topMargin=t.dp(3);bottomMargin=t.dp(2)})
        outer.addView(centerHost,LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(t.dp(3),t.dp(3),t.dp(3),t.dp(3))})
        outer.addView(nav.side(false),LinearLayout.LayoutParams(nav.railWidth,-1))
        layout.addView(outer,LinearLayout.LayoutParams(-1,0,1f));layout.addView(nav.bottom())
        return root
    }
}
