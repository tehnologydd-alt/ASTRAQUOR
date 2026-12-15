package com.astraquor.game.ui

import android.view.View
import android.widget.*
import com.astraquor.game.model.*

class Screens(private val t:Theme,private val s:GameState,private val open:(String)->Unit,private val close:()->Unit,private val changed:()->Unit){
    private var shopTab=0
    private var journalTab="Все"
    private fun notice(text:String){Toast.makeText(t.c,text,Toast.LENGTH_SHORT).show()}
    private fun update(page:String){changed();open(page)}
    private fun line(parent:LinearLayout,title:String,detail:String,buttons:List<Pair<String,()->Unit>> = emptyList()){
        val r=t.row().apply { background=t.panel(0xff102637.toInt()) }
        val labels=t.column()
        labels.addView(t.text(title,14f,t.cyan,true));labels.addView(t.text(detail,12f,t.muted))
        r.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
        buttons.forEach { (n,a)->r.addView(t.button(n,a),LinearLayout.LayoutParams(t.dp(104),t.dp(42))) }
        parent.addView(r,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=t.dp(4)})
    }
    private fun art(parent:LinearLayout,name:String){parent.addView(t.image(name),LinearLayout.LayoutParams(-1,t.dp(150)))}
    fun build(page:String):View {
        val root=t.column().apply { background=t.panel(0xfc061523.toInt(),t.cyan);setPadding(t.dp(8),t.dp(6),t.dp(8),t.dp(6));isClickable=true }
        val header=t.row()
        header.addView(t.text(page.uppercase(),18f,t.cyan,true),LinearLayout.LayoutParams(0,-2,1f))
        header.addView(t.text("КР "+s.credits,13f,t.gold,true))
        header.addView(t.button("Назад",close),LinearLayout.LayoutParams(t.dp(86),t.dp(40)))
        root.addView(header)
        val scroll=ScrollView(t.c);val body=t.column();scroll.addView(body)
        root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        when(page){
            "Главное меню"->{
                art(body,"ship")
                body.addView(t.text("ASTRAQUOR  /  КОМАНДНЫЙ ЦЕНТР",17f,t.cyan,true))
                Catalog.pages.chunked(4).forEach { items->val r=t.row();items.forEach { p->t.addButton(r,p){open(p)} };body.addView(r) }
                t.addButton(body,"Продолжить полёт",close)
            }
            "Ангар"->{
                art(body,"ship")
                line(body,Catalog.factions[s.faction].classes[s.shipClass],"Корпус "+s.hp+"  ·  Щит "+s.shield+"  ·  Энергия "+s.energy)
                val r=t.row();listOf("Фракции","Модули","Улучшения","Магазин","Инвентарь").forEach{p->t.addButton(r,p){open(p)}};body.addView(r)
            }
            "Фракции"->{
                val r=t.row()
                Catalog.factions.forEachIndexed { i,f->t.addButton(r,f.name){s.faction=i;s.shipClass=0;update(page)} };body.addView(r)
                val f=Catalog.factions[s.faction]
                body.addView(t.text(f.geometry,15f,f.color,true))
                art(body,"fleet"+s.faction)
                f.classes.forEachIndexed { i,n->line(body,n,if(i==s.shipClass)"Выбран" else "Концепт класса",listOf("Выбрать" to {s.shipClass=i;update(page)})) }
            }
            "Модули","Улучшения"->{
                Catalog.modules.forEachIndexed { i,n->
                    val action:()->Unit={
                        if(page=="Улучшения"){if(s.credits>=500&&s.installed[i]){s.credits-=500;s.upgrades[i]++;s.log("Торговля: улучшен "+n)}else notice("Требуется установленный модуль и 500 кр.")}
                        else if(s.installed[i])s.remove(i) else if(!s.install(i))notice("Модуль отсутствует в инвентаре")
                        update(page)
                    }
                    line(body,n,"Склад: "+s.stock[i]+"  ·  "+if(s.installed[i])"Установлен / ур. "+s.upgrades[i] else "Свободный слот",listOf((if(page=="Улучшения")"Улучшить" else if(s.installed[i])"Снять" else "Установить") to action))
                }
            }
            "Экипаж"->listOf("Капитан","Пилот","Инженер","Оператор систем","Навигатор").forEach{line(body,it,"Штатная роль · механика экипажа на следующем этапе")}
            "Магазин"->{
                val tabs=t.row();listOf("Оружие","Оборудование","Ресурсы","Корабли").forEachIndexed{i,n->t.addButton(tabs,if(i==shopTab)"• "+n else n){shopTab=i;open(page)}};body.addView(tabs)
                body.addView(t.text("Тестовые цены · баланс позднее",12f,t.gold))
                when(shopTab){
                    0,1->Catalog.modules.forEachIndexed{i,n->if((i<2)==(shopTab==0))line(body,n,"Цена "+Catalog.price(i)+" кр.",listOf("Купить" to {if(!s.buy(i))notice("Недостаточно кредитов");update(page)}))}
                    2->Catalog.resources.forEachIndexed{i,n->line(body,n,"Трюм "+s.cargo[i],listOf("Купить 10" to {if(s.credits>=100){s.credits-=100;s.cargo[i]+=10};update(page)},"Продать 10" to {if(s.cargo[i]>=10){s.cargo[i]-=10;s.credits+=100};update(page)}))}
                    3->Catalog.factions.forEachIndexed{i,f->line(body,f.name,f.classes.joinToString(" · "),listOf("Каталог" to {s.faction=i;s.shipClass=0;update("Фракции")}))}
                }
            }
            "Инвентарь"->{
                Catalog.resources.forEachIndexed{i,n->line(body,n,s.cargo[i].toString()+" т")}
                Catalog.modules.forEachIndexed{i,n->line(body,n,"В наличии "+s.stock[i],listOf("Модули" to {open("Модули")}))}
            }
            "Склад"->Catalog.resources.forEachIndexed{i,n->line(body,n,"Трюм "+s.cargo[i]+" т  ·  Склад "+s.warehouse[i]+" т",listOf("Сдать 10" to {s.transfer(i,true);update(page)},"Забрать 10" to {s.transfer(i,false);update(page)}))}
            "Задания"->{
                val values=listOf(s.kills,if(s.scanned)1 else 0,s.mined);val targets=listOf(1,1,500)
                listOf("Пиратская активность","Исследование сектора","Добыча ресурсов").forEachIndexed{i,n->line(body,n,if(s.claimed[i])"Завершено" else values[i].toString()+" / "+targets[i],listOf("Награда" to {if(!s.claimed[i]&&values[i]>=targets[i]){s.claimed[i]=true;s.credits+=500;s.log("Полёт: задание выполнено")}else notice("Награда недоступна");update(page)}))}
            }
            "Журнал"->{
                val r=t.row();listOf("Все","Бой","Торговля","Полёт").forEach{n->t.addButton(r,if(n==journalTab)"• "+n else n){journalTab=n;open(page)}};body.addView(r)
                s.journal.filter{journalTab=="Все"||it.startsWith(journalTab)}.forEach{line(body,it,"Локальная запись")}
            }
            "Карта"->{
                body.addView(t.text("НАВИГАЦИОННАЯ СЕТЬ / "+s.sector,16f,t.cyan,true))
                Catalog.sectors.forEach{n->line(body,n,if(s.sector==n)"Выбранный сектор" else "Доступный сектор",listOf("Цель" to {s.sector=n;s.log("Полёт: выбран "+n);update(page)}))}
            }
            "Настройки"->{
                fun toggle(name:String,value:Boolean,action:(Boolean)->Unit){body.addView(Switch(t.c).apply{text=name;setTextColor(t.white);isChecked=value;setOnCheckedChangeListener{_,b->action(b);changed()}})}
                toggle("Звук",s.sound){s.sound=it};toggle("Эффекты",s.effects){s.effects=it};toggle("Компактный HUD",s.compact){s.compact=it}
                body.addView(t.text("Громкость",14f,t.cyan))
                body.addView(SeekBar(t.c).apply{max=100;progress=s.volume;setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{override fun onProgressChanged(bar:SeekBar?,v:Int,fromUser:Boolean){s.volume=v};override fun onStartTrackingTouch(bar:SeekBar?){};override fun onStopTrackingTouch(bar:SeekBar?){changed()}})})
                val r=t.row();listOf("Низкая","Средняя","Высокая").forEach{n->t.addButton(r,if(s.quality==n)"• "+n else n){s.quality=n;update(page)}};body.addView(r)
                body.addView(t.text("Настройки сохранены. Звуковой движок и уровни качества будут подключены после UI.",12f,t.muted))
            }
        }
        return root
    }
}
