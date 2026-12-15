package com.astraquor.game.ui

import android.view.View
import android.widget.*
import com.astraquor.game.model.*

class Screens(private val t:Theme,private val s:GameState,private val open:(String)->Unit,private val close:()->Unit,private val changed:()->Unit,private val resumeFlight:()->Unit){
    private var shopTab=0
    private var journalTab="Все"
    private var moduleTab=0
    private fun section(parent:LinearLayout,title:String,subtitle:String){
        parent.addView(t.text(title,15f,t.cyan,true))
        parent.addView(t.text(subtitle,12f,t.muted))
    }
    private fun tile(parent:LinearLayout,title:String,value:String,color:Int=t.cyan){
        val card=t.column().apply{background=t.panel(0xff102637.toInt(),color);setPadding(t.dp(6),t.dp(4),t.dp(6),t.dp(4))}
        card.addView(t.text(title,11f,t.muted))
        card.addView(t.text(value,17f,color,true))
        parent.addView(card,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(t.dp(3),t.dp(3),t.dp(3),t.dp(3))})
    }
    private fun tabs(parent:LinearLayout,names:List<String>,selected:Int,select:(Int)->Unit){
        val row=t.row()
        names.forEachIndexed{i,n->
            val button=t.button(n){select(i)}
            if(i==selected){button.setTextColor(t.cyan);button.background=t.panel(0xff174052.toInt(),t.cyan)}
            row.addView(button,LinearLayout.LayoutParams(0,t.dp(44),1f).apply{setMargins(t.dp(2),t.dp(2),t.dp(2),t.dp(2))})
        }
        parent.addView(row)
    }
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
        val workspace=t.row().apply{gravity=android.view.Gravity.TOP}
        val rail=t.column().apply{background=t.panel();setPadding(t.dp(3),t.dp(3),t.dp(3),t.dp(3))}
        val navScroll=ScrollView(t.c).apply{addView(rail)}
        (listOf("Главное меню")+Catalog.pages).forEach{n->
            val button=t.button(if(n=="Главное меню")"Меню" else n){if(n!=page)open(n)}
            if(n==page){button.setTextColor(t.cyan);button.background=t.panel(0xff174052.toInt(),t.cyan)}
            rail.addView(button,LinearLayout.LayoutParams(-1,t.dp(44)).apply{bottomMargin=t.dp(3)})
        }
        workspace.addView(navScroll,LinearLayout.LayoutParams(t.dp(112),-1))
        val scroll=ScrollView(t.c).apply{isFillViewport=true}
        val body=t.column().apply{setPadding(t.dp(8),t.dp(2),t.dp(2),t.dp(6))}
        scroll.addView(body)
        workspace.addView(scroll,LinearLayout.LayoutParams(0,-1,1f))
        root.addView(workspace,LinearLayout.LayoutParams(-1,0,1f))
        when(page){
            "Главное меню"->{
                section(body,"ASTRAQUOR  /  КОМАНДНЫЙ ЦЕНТР",s.sector+"  •  Системы корабля онлайн")
                val overview=t.row()
                tile(overview,"Кредиты",s.credits.toString(),t.gold)
                tile(overview,"Трюм",s.cargo.sum().toString()+" т")
                tile(overview,"Задачи",s.claimed.count{it}.toString()+"/3")
                body.addView(overview)
                Catalog.pages.chunked(3).forEach { items->val r=t.row();items.forEach { p->t.addButton(r,p){open(p)} };body.addView(r) }
                t.addButton(body,"Продолжить полёт",resumeFlight)
            }
            "Ангар"->{
                val f=Catalog.factions[s.faction]
                section(body,f.classes[s.shipClass],f.name+"  /  "+f.geometry)
                val split=t.row().apply{gravity=android.view.Gravity.TOP}
                val preview=t.column().apply{background=t.panel(0xff091b29.toInt(),f.color)}
                preview.addView(t.image(if(s.faction==0)"ship" else "fleet"+s.faction),LinearLayout.LayoutParams(-1,t.dp(156)))
                preview.addView(t.text("Концепт • 3D модель после утверждения UI",11f,t.muted))
                split.addView(preview,LinearLayout.LayoutParams(0,-2,1f))
                val systems=t.column()
                listOf("Корпус" to s.hp,"Броня" to s.armor,"Щит" to s.shield,"Энергия" to s.energy).chunked(2).forEach{pair->
                    val r=t.row();pair.forEach{(n,v)->tile(r,n,v.toString(),f.color)};systems.addView(r)
                }
                systems.addView(t.text("Модули: "+s.installed.count{it}+"/"+Catalog.modules.size,12f,t.muted))
                split.addView(systems,LinearLayout.LayoutParams(0,-2,1f))
                body.addView(split)
                listOf("Фракции","Модули","Улучшения","Экипаж","Магазин","Инвентарь").chunked(3).forEach{group->val r=t.row();group.forEach{n->t.addButton(r,n){open(n)}};body.addView(r)}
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
                section(body,if(page=="Модули")"Оснащение корабля" else "Модернизация систем","Установлено: "+s.installed.count{it}+" / "+Catalog.modules.size+"  •  Тестовые параметры")
                tabs(body,listOf("Все","Оружие","Защита","Системы"),moduleTab){moduleTab=it;open(page)}
                Catalog.modules.forEachIndexed { i,n->
                    val category=if(i<2)1 else if(i<4)2 else 3
                    if(moduleTab!=0&&moduleTab!=category)return@forEachIndexed
                    val action:()->Unit={
                        if(page=="Улучшения"){if(s.credits>=500&&s.installed[i]){s.credits-=500;s.upgrades[i]++;s.log("Торговля: улучшен "+n)}else notice("Требуется установленный модуль и 500 кр.")}
                        else if(s.installed[i])s.remove(i) else if(!s.install(i))notice("Модуль отсутствует в инвентаре")
                        update(page)
                    }
                    line(body,n,"Склад: "+s.stock[i]+"  ·  "+if(s.installed[i])"Установлен / ур. "+s.upgrades[i] else "Свободный слот",listOf((if(page=="Улучшения")"Улучшить" else if(s.installed[i])"Снять" else "Установить") to action))
                }
            }
            "Экипаж"->{
                section(body,"Командный состав","5 штатных ролей • управление экипажем будет подключено на этапе механики")
                val roles=listOf("Капитан" to "Командование","Пилот" to "Маневрирование","Инженер" to "Обслуживание систем","Оператор систем" to "Вооружение и защита","Навигатор" to "Маршрут и сканирование")
                roles.chunked(2).forEach{group->val r=t.row();group.forEach{(n,d)->tile(r,n,d)};if(group.size==1)r.addView(View(t.c),LinearLayout.LayoutParams(0,1,1f));body.addView(r)}
            }
            "Магазин"->{
                section(body,"Торговая станция","Кредиты: "+s.credits+"  •  Тестовые цены")
                tabs(body,listOf("Оружие","Оборудование","Ресурсы","Корабли"),shopTab){shopTab=it;open(page)}
                when(shopTab){
                    0,1->Catalog.modules.forEachIndexed{i,n->if((i<2)==(shopTab==0))line(body,n,"Цена "+Catalog.price(i)+" кр.",listOf("Купить" to {if(!s.buy(i))notice("Недостаточно кредитов");update(page)}))}
                    2->Catalog.resources.forEachIndexed{i,n->line(body,n,"Трюм "+s.cargo[i],listOf("Купить 10" to {if(s.credits>=100){s.credits-=100;s.cargo[i]+=10};update(page)},"Продать 10" to {if(s.cargo[i]>=10){s.cargo[i]-=10;s.credits+=100};update(page)}))}
                    3->Catalog.factions.forEachIndexed{i,f->line(body,f.name,f.classes.joinToString(" · "),listOf("Каталог" to {s.faction=i;s.shipClass=0;update("Фракции")}))}
                }
            }
            "Инвентарь"->{
                section(body,"Грузовой отсек","Ресурсы на борту")
                val r=t.row();Catalog.resources.forEachIndexed{i,n->tile(r,n,s.cargo[i].toString()+" т")};body.addView(r)
                section(body,"Оборудование","Модули в инвентаре")
                Catalog.modules.forEachIndexed{i,n->line(body,n,"В наличии "+s.stock[i],listOf("Модули" to {open("Модули")}))}
            }
            "Склад"->{
                section(body,"Логистика","Перемещение ресурсов между трюмом и складом по 10 т")
                val totals=t.row()
                tile(totals,"На борту",s.cargo.sum().toString()+" т")
                tile(totals,"На складе",s.warehouse.sum().toString()+" т",t.gold)
                body.addView(totals)
                Catalog.resources.forEachIndexed{i,n->
                    val actions=mutableListOf<Pair<String,()->Unit>>()
                    if(s.cargo[i]>=10)actions.add("Сдать 10" to {s.transfer(i,true);update(page)})
                    if(s.warehouse[i]>=10)actions.add("Забрать 10" to {s.transfer(i,false);update(page)})
                    line(body,n,"Трюм: "+s.cargo[i]+" т  •  Склад: "+s.warehouse[i]+" т",actions)
                }
            }
            "Задания"->{
                section(body,"Контракты","Завершено: "+s.claimed.count{it}+" / 3")
                val values=listOf(s.kills,if(s.scanned)1 else 0,s.mined)
                val targets=listOf(1,1,500)
                listOf("Пиратская активность","Исследование сектора","Добыча ресурсов").forEachIndexed{i,n->
                    val complete=values[i]>=targets[i]
                    val color=if(s.claimed[i])0xff59e4ab.toInt() else if(complete)t.gold else t.cyan
                    val card=t.column().apply{background=t.panel(0xff102637.toInt(),color);setPadding(t.dp(6),t.dp(5),t.dp(6),t.dp(5))}
                    val title=t.row()
                    title.addView(t.text(n,14f,color,true),LinearLayout.LayoutParams(0,-2,1f))
                    title.addView(t.text(if(s.claimed[i])"Получено" else if(complete)"Готово" else "В работе",12f,color,true))
                    card.addView(title)
                    card.addView(ProgressBar(t.c,null,android.R.attr.progressBarStyleHorizontal).apply{
                        max=targets[i];progress=values[i].coerceAtMost(targets[i])
                        progressTintList=android.content.res.ColorStateList.valueOf(color)
                    },LinearLayout.LayoutParams(-1,t.dp(8)))
                    val bottom=t.row()
                    bottom.addView(t.text(values[i].coerceAtMost(targets[i]).toString()+" / "+targets[i]+"  •  500 кр.",12f,t.muted),LinearLayout.LayoutParams(0,-2,1f))
                    bottom.addView(t.button("Получить"){if(!s.claimed[i]&&complete){s.claimed[i]=true;s.credits+=500;s.log("Полёт: задание выполнено");update(page)}}.apply{isEnabled=complete&&!s.claimed[i]},LinearLayout.LayoutParams(t.dp(110),t.dp(42)))
                    card.addView(bottom)
                    body.addView(card,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=t.dp(5)})
                }
            }
            "Журнал"->{
                section(body,"Бортовой журнал","Последние записи • "+s.journal.size)
                val filters=listOf("Все","Бой","Торговля","Полёт")
                tabs(body,filters,filters.indexOf(journalTab).coerceAtLeast(0)){journalTab=filters[it];open(page)}
                val records=s.journal.filter{journalTab=="Все"||it.startsWith(journalTab)}
                if(records.isEmpty())body.addView(t.text("Нет записей в этой категории",13f,t.muted))
                records.forEach{entry->
                    val type=entry.substringBefore(":")
                    val color=when(type){"Бой"->0xffff656c.toInt();"Торговля"->t.gold;else->t.cyan}
                    val row=t.row().apply{background=t.panel(0xff102637.toInt());setPadding(t.dp(5),t.dp(4),t.dp(5),t.dp(4))}
                    row.addView(t.text("● "+type,12f,color,true),LinearLayout.LayoutParams(t.dp(90),-2))
                    row.addView(t.text(entry.substringAfter(":").trim(),13f,t.white),LinearLayout.LayoutParams(0,-2,1f))
                    body.addView(row,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=t.dp(4)})
                }
            }
            "Карта"->{
                section(body,"Навигационная сеть", "Выбранный сектор: "+s.sector+" • Схема интерфейса")
                body.addView(SectorMap(t,s.sector){n->if(n!=s.sector){s.sector=n;s.log("Полёт: выбран "+n);update(page)}}.build(),LinearLayout.LayoutParams(-1,t.dp(192)))
                body.addView(t.text("● Активный сектор     ○ Доступный сектор",12f,t.muted))
                body.addView(t.text("Выбор сектора пока меняет локальное состояние. Реальные перелёты будут подключены на этапе игровой механики.",12f,t.muted))
            }
            "Настройки"->{
                fun toggle(name:String,value:Boolean,action:(Boolean)->Unit){body.addView(Switch(t.c).apply{text=name;setTextColor(t.white);isChecked=value;setOnCheckedChangeListener{_,b->action(b);changed()}})}
                section(body,"Аудио и эффекты","Параметры сохраняются локально")
                toggle("Звук",s.sound){s.sound=it};toggle("Эффекты",s.effects){s.effects=it};toggle("Компактный HUD",s.compact){s.compact=it}
                body.addView(t.text("Громкость",14f,t.cyan))
                body.addView(SeekBar(t.c).apply{max=100;progress=s.volume;setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{override fun onProgressChanged(bar:SeekBar?,v:Int,fromUser:Boolean){s.volume=v};override fun onStartTrackingTouch(bar:SeekBar?){};override fun onStopTrackingTouch(bar:SeekBar?){changed()}})})
                section(body,"Графика","Профиль качества")
                val qualities=listOf("Низкая","Средняя","Высокая")
                tabs(body,qualities,qualities.indexOf(s.quality).coerceAtLeast(0)){s.quality=qualities[it];update(page)}
                body.addView(t.text("Настройки сохранены. Звуковой движок и уровни качества будут подключены после UI.",12f,t.muted))
            }
        }
        return root
    }
}
