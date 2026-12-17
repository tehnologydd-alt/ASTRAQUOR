package com.astraquor.game.ui

import android.view.View
import android.widget.*
import com.astraquor.game.model.*
import com.astraquor.game.render.CivilianFleet

class Screens(private val t:Theme,private val s:GameState,private val open:(String)->Unit,private val close:()->Unit,private val changed:()->Unit,private val resumeFlight:()->Unit,private val saveGame:()->Boolean,private val hasSave:()->Boolean,private val hasCheckpoint:()->Boolean,private val loadCheckpoint:()->Unit,private val toggleTest:()->Unit,private val testMode:Boolean){
    private var shopTab=0
    private var marketCategory="Вооружение"
    private var marketSelection=""
    private var marketFilter=0
    private var weaponChoice=0
    private var cargoTab=0
    private var journalTab="Все"
    private var moduleTab=0
    private var selectedModule=0
    private var selectedMount=0
    private var hangarDeck=0
    private var hangarCraft=1
    private var factionTab=0
    private var civilianRace=0
    private var civilianClass=0
    private var racePreview=s.faction
    private var shipPreview=s.shipClass
    private val racePortraits by lazy {
        t.c.assets.open("art/race_portraits.jpg").use{stream->
            android.graphics.BitmapFactory.decodeStream(stream)?.let{bitmap->
                (0..3).map{i->android.graphics.Bitmap.createBitmap(bitmap,i*bitmap.width/4,0,bitmap.width/4,bitmap.height)}
            }?:emptyList()
        }
    }
    private fun factionTitle(index:Int,value:String,size:Float)=t.text(
        if(index in 0..3)value else Catalog.factions[index].symbol+"  "+value,size,Catalog.factions[index].color,true
    ).apply{
        if(index in 0..3){
            val badge=VektarBadge(Catalog.factions[index].color,index)
            badge.setBounds(0,0,t.dp(24),t.dp(24))
            setCompoundDrawables(badge,null,null,null)
            compoundDrawableTintList=android.content.res.ColorStateList.valueOf(Catalog.factions[index].color)
            compoundDrawablePadding=t.dp(5)
        }
    }
    private fun portrait(i:Int)=ImageView(t.c).apply{
        scaleType=ImageView.ScaleType.FIT_CENTER
        racePortraits.getOrNull(i)?.let{setImageBitmap(it)}
        contentDescription="Портрет представителя расы "+Catalog.factions[i].name
    }
    private fun previewFleet(i:Int){
        racePreview=i
        shipPreview=if(i==s.faction)s.shipClass else 0
        factionTab=1
        open("Фракции")
    }
    private val scrollPositions=mutableMapOf<String,Int>()
    private val visibleScrolls=mutableMapOf<String,ScrollView>()
    private var revealModule=false
    private var revealShopItem:Int?=null
    fun rememberScrolls(){
        visibleScrolls.forEach{(key,view)->scrollPositions[key]=view.scrollY}
        visibleScrolls.clear()
    }
    private fun trackScroll(key:String,view:ScrollView){
        visibleScrolls[key]=view
        val position=scrollPositions[key]?:0
        view.post{view.scrollTo(0,position)}
    }
    private fun reveal(view:ScrollView,child:View){
        view.post{
            val bounds=android.graphics.Rect()
            child.getDrawingRect(bounds)
            view.offsetDescendantRectToMyCoords(child,bounds)
            view.scrollTo(0,(bounds.top-view.height/4).coerceAtLeast(0))
        }
    }
    private fun openModule(i:Int){
        if(i==6){open("Сканеры");return}
        if(i==8){open("Грузовой трюм");return}
        if(i==4){open("Реакторы");return}
        if(i==5){open("Двигатели");return}
        if(i==2){open("Бронепластины");return}
        if(i==3){open("Генераторы щитов");return}
        selectedModule=i;moduleTab=0;revealModule=true;open("Модули")
    }
    private fun openShopFor(i:Int){
        if(i==6){open("Сканеры");return}
        if(i==8){open("Грузовой трюм");return}
        if(i==4){open("Реакторы");return}
        if(i==5){open("Двигатели");return}
        if(i==2){open("Бронепластины");return}
        if(i==3){open("Генераторы щитов");return}
        marketCategory=when(i){0->"Вооружение";1->"Ракеты";2->"Броня";3->"Щиты";4->"Реакторы";5->"Двигатели";6->"Сканеры";else->"Оборудование"}
        marketSelection="";marketFilter=0;open("Магазин")
    }
    private fun statBar(parent:LinearLayout,name:String,value:Int,maxValue:Int,color:Int){
        val label=t.row()
        label.addView(t.text(name,12f,t.muted),LinearLayout.LayoutParams(0,-2,1f))
        label.addView(t.text("$value / $maxValue",11f,color,true))
        parent.addView(label)
        parent.addView(HudMeter(t,color,maxValue).apply{this.value=value;contentDescription=name+": "+value+" / "+maxValue},LinearLayout.LayoutParams(-1,t.dp(6)))
    }
    private fun detailPanel()=t.column().apply{
        background=t.panel(0xff0b1420.toInt());setPadding(t.dp(5),t.dp(3),t.dp(5),t.dp(3))
    }
    private fun selectedButton(name:String,selected:Boolean,color:Int=t.cyan,action:()->Unit)=t.button(name,action).apply{
        if(selected){background=t.buttonSurface(color,true);setTextColor(color)}
    }
    private fun section(parent:LinearLayout,title:String,subtitle:String){
        parent.addView(t.text(title,13f,t.orange,true))
        parent.addView(t.text(subtitle,10.5f,t.muted))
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
            if(i==selected){button.setTextColor(t.cyan);button.background=t.buttonSurface(t.cyan,true)}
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
    private fun smallAction(parent:LinearLayout,label:String,run:()->Unit){
        parent.addView(t.button(label,run).apply{textSize=10.5f;maxLines=2},LinearLayout.LayoutParams(0,t.compactHeight(32,26),1f).apply{setMargins(t.dp(1),t.dp(1),t.dp(1),t.dp(1))})
    }
    private fun cargoSummary(parent:LinearLayout){
        val r=t.row()
        fun summary(label:String,value:Long,max:Long,format:(Long)->String){
            val card=detailPanel()
            card.addView(t.text(label+" · "+format(value)+" / "+format(max),11f,t.white,true))
            card.addView(HudMeter(t,t.orange,1000).apply{this.value=(value*1000/max).coerceIn(0,1000).toInt()},LinearLayout.LayoutParams(-1,t.dp(5)))
            r.addView(card,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(t.dp(1),t.dp(1),t.dp(1),t.dp(1))})
        }
        summary("Объём",s.cargoHold.volumeLitres,CargoHold.VOLUME_LIMIT,CargoHold::volumeText)
        summary("Масса",s.cargoHold.massKg,CargoHold.MASS_LIMIT,CargoHold::massText)
        parent.addView(r)
    }
    private fun cargoTable(parent:LinearLayout,warehouse:Boolean,page:String){
        val filter=t.row()
        listOf("Сырьё","Материалы","Компоненты","Изделия","В наличии").forEachIndexed{i,label->
            val b=selectedButton(label,cargoTab==i){cargoTab=i;open(page)}.apply{textSize=10f}
            filter.addView(b,LinearLayout.LayoutParams(0,t.compactHeight(30,25),1f))
        }
        parent.addView(filter)
        fun cell(row:LinearLayout,label:String,weight:Float,head:Boolean=false){row.addView(t.text(label,if(head)10f else 11f,if(head)t.orange else t.white,head).apply{maxLines=2},LinearLayout.LayoutParams(0,-2,weight))}
        val table=t.column()
        val head=t.row().apply{background=t.panel(0xff101a25.toInt())}
        cell(head,"Материал",2.1f,true);cell(head,"На борту",.85f,true);cell(head,if(warehouse)"Склад" else "Объём",.9f,true);cell(head,if(warehouse)"Перемещение" else "Масса",if(warehouse)1.45f else .9f,true)
        parent.addView(head)
        val items=CargoItem.values().filter{item->when(cargoTab){0->item.group.ordinal<6;1->item.group==CargoGroup.REFINED;2->item.group==CargoGroup.COMPONENTS;3->item.group==CargoGroup.PRODUCTS;else->s.cargo[item.ordinal]>0||(warehouse&&s.warehouse[item.ordinal]>0)}}
        items.forEach{item->
            val i=item.ordinal;val qty=s.cargo[i];val r=t.row().apply{background=t.panel(0xff0b1420.toInt())}
            val name=t.row();name.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(t.dp(21),t.dp(21)));name.addView(t.text(item.label,11f,t.white),LinearLayout.LayoutParams(0,-2,1f))
            r.addView(name,LinearLayout.LayoutParams(0,-2,2.1f))
            cell(r,qty.toString()+" "+item.unit,.85f)
            cell(r,if(warehouse)s.warehouse[i].toString()+" "+item.unit else CargoHold.volumeText(item.litres.toLong()*qty),.9f)
            if(warehouse){
                val actions=t.row();val batch=item.tradeBatch
                val out=t.button("−"+batch){if(s.transfer(i,true))update(page)}.apply{isEnabled=!s.battle&&qty>=batch;textSize=10f}
                val inc=t.button("+"+batch){if(s.transfer(i,false))update(page)}.apply{isEnabled=!s.battle&&s.warehouse[i]>=batch&&s.cargoHold.canAdd(item,batch);textSize=10f}
                listOf(out,inc).forEach{actions.addView(it,LinearLayout.LayoutParams(0,t.compactHeight(29,24),1f))}
                r.addView(actions,LinearLayout.LayoutParams(0,-2,1.45f))
            }else cell(r,CargoHold.massText(item.kg.toLong()*qty),.9f)
            table.addView(r,LinearLayout.LayoutParams(-1,t.compactHeight(33,27)).apply{bottomMargin=t.dp(1)})
        }
        if(items.isEmpty())table.addView(t.text("Нет запасов в этой категории",11f,t.muted))
        val scroll=ScrollView(t.c).apply{addView(table)}
        parent.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        trackScroll("cargo:"+page+":"+cargoTab,scroll)
    }
    private fun startNew(){
        val start={
            s.newGame();racePreview=s.faction;shipPreview=s.shipClass;selectedMount=0;selectedModule=0
            changed();open("Главное меню")
        }
        if(hasSave())android.app.AlertDialog.Builder(t.c).setTitle("Начать новую экспедицию?")
            .setMessage("Текущий автосейв будет заменён. Отдельное ручное сохранение останется доступным.")
            .setNegativeButton("Отмена",null).setPositiveButton("Начать"){_,_->start()}.show()
        else start()
    }
    fun build(page:String):View {
        val menu=NeonMenu(t,s,open,close,changed,resumeFlight)
        if(page=="Титульный экран")return menu.title(hasSave(),hasCheckpoint(),testMode,::startNew,loadCheckpoint,toggleTest)
        if(page=="Главное меню")return menu.command(saveGame,testMode)
        if(page=="Магазин"){
            return MarketScreen(t,s,open,close,changed,::trackScroll).build(marketCategory,marketSelection,marketFilter,
                {category->marketCategory=category;marketSelection="";marketFilter=0;open(page)},
                {key->marketSelection=key;open(page)},
                {filter->marketFilter=filter;marketSelection="";open(page)})
        }
        val frame=FrameLayout(t.c);frame.addView(MenuSky(t),FrameLayout.LayoutParams(-1,-1))
        val root=t.column().apply { background=t.panel(0xf208101a.toInt(),t.orange);setPadding(t.dp(5),t.dp(3),t.dp(5),t.dp(3));isClickable=true }
        frame.addView(root,FrameLayout.LayoutParams(-1,-1))
        val header=t.row()
        header.addView(t.text("ASTRAQUOR  /  "+page.uppercase(),14f,t.orange,true),LinearLayout.LayoutParams(0,-2,1f))
        val creditsLabel=t.text("КР "+s.credits,13f,t.gold,true)
        header.addView(creditsLabel)
        header.addView(t.button("‹ Назад",close),LinearLayout.LayoutParams(t.dp(72),t.dp(34)))
        root.addView(header)
        val workspace=t.row().apply{gravity=android.view.Gravity.TOP}
        val rail=t.column().apply{background=t.panel();setPadding(t.dp(3),t.dp(3),t.dp(3),t.dp(3))}
        val navScroll=ScrollView(t.c).apply{addView(rail)}
        val sections=listOf("Главное меню" to "Командный центр","Ангар" to "Корабль","Модули" to "Модули","Вооружение" to "Вооружение","Бортовой ИИ" to "Производство","Грузовой трюм" to "Трюм","Склад" to "Склад","Магазин" to "Магазин","Фракции" to "Фракции","Карта" to "Карта","Сканер" to "Сканер","Инвентарь" to "Инвентарь","Экипаж" to "Экипаж","Задания" to "Задания","Журнал" to "Журнал","Настройки" to "Настройки")
        sections.forEach{(n,label)->
            val button=t.iconButton(label,t.navGlyph(n)){if(n!=page)open(n)}
            if(n==page){button.setTextColor(t.orange);button.background=t.buttonSurface(t.orange,true)}
            rail.addView(button,LinearLayout.LayoutParams(-1,t.compactHeight(32,25)).apply{bottomMargin=t.dp(1)})
        }
        workspace.addView(navScroll,LinearLayout.LayoutParams(t.dp(if(t.c.resources.configuration.screenWidthDp<760)104 else 128),-1))
        trackScroll("navigation",navScroll)
        val body=t.column().apply{setPadding(t.dp(4),t.dp(2),t.dp(2),t.dp(3))}
        if(page in listOf("Модули","Улучшения","Карта","Ангар","Вооружение","Инвентарь","Склад","Грузовой трюм")){
            workspace.addView(body,LinearLayout.LayoutParams(0,-1,1f))
        }else{
            val scroll=ScrollView(t.c).apply{isFillViewport=true;addView(body)}
            workspace.addView(scroll,LinearLayout.LayoutParams(0,-1,1f))
            trackScroll("page:"+page,scroll)
        }
        root.addView(workspace,LinearLayout.LayoutParams(-1,0,1f))
        when(page){
            "Полигон"->{
                section(body,"ИСПЫТАТЕЛЬНЫЙ ПОЛИГОН",if(testMode)"Изолированное тестовое сохранение" else "Для испытаний откройте отдельный тестовый режим")
                if(!testMode){t.addButton(body,"Запустить тестовый режим",toggleTest)}
                else{
                    t.addButton(body,if(s.battle)"Продолжить тест боя" else "Начать тест боя"){if(!s.battle){s.repairForTest();s.beginBattle();changed()};resumeFlight()}
                    t.addButton(body,"Восстановить корабль"){if(s.repairForTest()){changed();notice("Восстановлено")}else notice("Сначала завершите бой")}
                    t.addButton(body,"Тест флота Вектаров"){open("Тест флота")}
                    t.addButton(body,"Тест флота Сиранов"){open("Тест флота Сиранов")}
                    t.addButton(body,"Тест флота Таргонов"){open("Тест флота Таргонов")}
                    t.addButton(body,"Тест флота Элиоров"){open("Тест флота Элиоров")}
                    t.addButton(body,"Вернуться в основную игру",toggleTest)
                }
            }
            "Ангар"->{
                val split=t.row().apply{gravity=android.view.Gravity.TOP}
                val preview=detailPanel()
                preview.addView(t.text("ЛИЧНЫЙ КОРАБЛЬ · АРКОН-М7",14f,t.orange,true))
                preview.addView(ShipPreview(t,0,4,com.astraquor.game.render.ArkonM7.preview(s.turretSlots)),LinearLayout.LayoutParams(-1,0,1f))
                preview.addView(t.text("3D · вращение касанием · 950 × 320 × 180 м",10f,t.muted))
                val camera=t.row()
                smallAction(camera,"Мостик"){s.external=false;changed();resumeFlight()}
                smallAction(camera,"Внешний вид"){s.external=true;changed();resumeFlight()}
                preview.addView(camera)
                split.addView(preview,LinearLayout.LayoutParams(0,-1,1.45f).apply{rightMargin=t.dp(4)})
                val systems=detailPanel()
                systems.addView(t.text("АРКОН-М7 · НОСИТЕЛЬ",14f,t.orange,true))
                statBar(systems,"Корпус",s.hp,24800,0xff4de7aa.toInt())
                statBar(systems,"Броня",s.armor,s.maxArmor,0xff96bfd6.toInt())
                statBar(systems,"Щит",s.shield,s.maxShield,t.shield)
                statBar(systems,"Энергия",s.energy,s.maxEnergy,t.gold)
                systems.addView(t.text("Доп. модули: "+s.installed.count{it}+" / "+Catalog.modules.size,10f,t.muted))
                val links=listOf("Грузовой трюм","Ангарные отсеки","Модули","Улучшения","Экипаж","Инвентарь")
                links.chunked(2).forEach{group->val r=t.row();group.forEach{n->smallAction(r,n){open(n)}};systems.addView(r)}
                val repair=t.button("Восстановить · полигон"){if(s.repairForTest()){changed();update(page)}else notice("Сначала завершите бой")}
                systems.addView(repair,LinearLayout.LayoutParams(-1,t.compactHeight(32,26)))
                split.addView(systems,LinearLayout.LayoutParams(0,-1,1f))
                body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
            }
            "Ангарные отсеки"->{
                val bay=com.astraquor.game.render.CarrierHangar
                val scale=com.astraquor.game.render.ShipScale
                val craft=com.astraquor.game.render.VektarFleet.ships[hangarCraft]
                val dimensions=bay.physicalSize(craft)
                val metres=scale.sceneMetresPerUnit
                val capacity=bay.capacity(craft)
                section(body,"АВИАЦИОННЫЕ ОТСЕКИ М7","Два борта • две палубы на борт • 24 проектных места")
                tabs(body,listOf("Разведчик 18 м","Истребитель 28 м"),hangarCraft){hangarCraft=it;open(page)}
                tabs(body,listOf("Нижняя палуба","Верхняя палуба"),hangarDeck){hangarDeck=it;open(page)}
                val split=t.row()
                val preview=detailPanel()
                preview.addView(ShipPreview(t,0,4,com.astraquor.game.render.ArkonM7.hangarDeckPreview(hangarDeck,craft)),LinearLayout.LayoutParams(-1,t.dp(210)))
                preview.addView(t.text("3D-разрез одной палубы • реальные пропорции аппаратов",11f,t.muted))
                split.addView(preview,LinearLayout.LayoutParams(0,-2,3f))
                val info=detailPanel()
                info.addView(t.text(craft.name+" · "+craft.lengthMeters+" м",17f,t.cyan,true))
                fun f(n:Float)=java.lang.String.format(java.util.Locale.ROOT,"%.1f",n)
                info.addView(t.text("Аппарат (Д × Ш × В): "+f(dimensions.z)+" × "+f(dimensions.x)+" × "+f(dimensions.y)+" м",12f,t.white))
                info.addView(t.text("Место (Д × Ш × В): "+f(bay.length*metres)+" × "+f(bay.width*metres)+" × "+f(bay.clearanceHeight(hangarDeck)*metres)+" м",12f,t.white))
                info.addView(t.text("Вместимость по габаритам: "+capacity+" / 24",15f,if(capacity==24)t.cyan else t.gold,true))
                info.addView(t.text(if(bay.fits(craft,hangarDeck))"Габариты подходят с зазором 1 м" else "Габариты не подходят",12f,t.muted))
                info.addView(t.text("Это проверка парковочных мест. Запуск, посадка, лифты и покупка эскадрилий ещё не подключены.",11f,t.muted))
                split.addView(info,LinearLayout.LayoutParams(0,-2,2f))
                body.addView(split)
                t.addButton(body,"Назад в ангар"){open("Ангар")}
            }
            "Фракции"->{
                section(body,"РАСЫ ВСЕЛЕННОЙ ASTRAQUOR","Четыре цивилизации · 24 боевых + 16 гражданских кораблей")
                tabs(body,listOf("Расы","Флот","История","Гражданский флот"),factionTab){if(it!=factionTab){factionTab=it;open(page)}}
                when(factionTab){
                    0->{
                        val row=t.row().apply{gravity=android.view.Gravity.TOP}
                        Catalog.factions.forEachIndexed{i,f->
                            val card=detailPanel().apply{background=t.activePanel(0xff091e30.toInt(),f.color);setPadding(t.dp(5),t.dp(5),t.dp(5),t.dp(5))}
                            card.addView(factionTitle(i,f.name.uppercase(),14f))
                            card.addView(portrait(i),LinearLayout.LayoutParams(-1,t.dp(84)))
                            card.addView(t.text(f.epithet,12f,f.color,true))
                            card.addView(t.text(f.geometry,11f,t.muted))
                            card.addView(t.colorButton("Подробнее",f.color){racePreview=i;open(page)},LinearLayout.LayoutParams(-1,t.dp(36)))
                            row.addView(card,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(t.dp(2),t.dp(3),t.dp(2),t.dp(3))})
                        }
                        body.addView(row)
                        val f=Catalog.factions[racePreview]
                        val detail=detailPanel().apply{background=t.activePanel(0xff091e30.toInt(),f.color)}
                        val title=t.row()
                        title.addView(factionTitle(racePreview,f.name,18f),LinearLayout.LayoutParams(0,-2,1f))

                        detail.addView(title)
                        detail.addView(t.text(f.history,13f,t.white))
                        detail.addView(t.text("ОСОБЕННОСТИ",12f,f.color,true))
                        f.traits.forEach{detail.addView(t.text("• "+it,12f,t.white))}
                        detail.addView(t.colorButton("Посмотреть флот",f.color){previewFleet(racePreview)},LinearLayout.LayoutParams(-1,t.dp(42)))
                        body.addView(detail)
                        val history=detailPanel()
                        history.addView(t.text("КРАТКАЯ ИСТОРИЯ ВСЕЛЕННОЙ",14f,t.cyan,true))
                        history.addView(t.text(Catalog.universeHistory,12f,t.white))
                        t.addButton(history,"Хронология"){factionTab=2;open(page)}
                        body.addView(history,LinearLayout.LayoutParams(-1,-2).apply{topMargin=t.dp(5)})
                    }
                    1->{
                        val r=t.row()
                        Catalog.factions.forEachIndexed{i,f->
                            r.addView(selectedButton(f.name,i==racePreview,f.color){if(i!=racePreview){racePreview=i;shipPreview=if(i==s.faction)s.shipClass else 0;open(page)}},LinearLayout.LayoutParams(0,t.dp(40),1f).apply{setMargins(t.dp(2),0,t.dp(2),0)})
                        };body.addView(r)
                        val f=Catalog.factions[racePreview]
                        val split=t.row().apply{gravity=android.view.Gravity.TOP}
                        val fleet=detailPanel()
                        if(racePreview in 0..3){
                            fleet.addView(ShipPreview(t,shipPreview,racePreview),LinearLayout.LayoutParams(-1,t.dp(160)))
                            fleet.addView(t.text("Вращайте модель касанием",11f,t.muted))
                        }else fleet.addView(t.image("fleet"+racePreview),LinearLayout.LayoutParams(-1,t.dp(160)))
                        f.classes.chunked(3).forEachIndexed{group,items->
                            val row=t.row()
                            items.forEachIndexed{index,n->
                                val i=group*3+index
                                row.addView(selectedButton((i+1).toString().padStart(2,'0')+" · "+n,i==shipPreview,f.color){shipPreview=i;open(page)},LinearLayout.LayoutParams(0,t.dp(44),1f).apply{setMargins(t.dp(2),t.dp(2),t.dp(2),0)})
                            };fleet.addView(row)
                        }
                        split.addView(fleet,LinearLayout.LayoutParams(0,-2,3f).apply{rightMargin=t.dp(6)})
                        val detail=detailPanel()
                        detail.addView(factionTitle(racePreview,f.name,16f))
                        detail.addView(t.text(f.classes[shipPreview],20f,f.color,true))
                        detail.addView(t.text(f.geometry,13f,t.white))
                        detail.addView(t.text("Класс "+(shipPreview+1)+" из "+f.classes.size,12f,t.muted))
                        detail.addView(t.text(if(racePreview in 0..3)"3D · "+com.astraquor.game.render.RaceFleet.ships(racePreview)[shipPreview].lengthMeters+" м (концепт) · баланс позже" else "Концепт флота · 3D-модели и баланс позже.",12f,t.muted))
                        detail.addView(t.text("Корабль фракции · только просмотр и испытание",12f,t.muted))
                        detail.addView(t.goldButton("Личный корабль М7"){open("Ангар")},LinearLayout.LayoutParams(-1,t.dp(44)))
                        if(racePreview in 0..3)detail.addView(t.colorButton("▶ Тест флота",f.color){open(when(racePreview){1->"Тест флота Сиранов";2->"Тест флота Таргонов";3->"Тест флота Элиоров";else->"Тест флота"})},LinearLayout.LayoutParams(-1,t.dp(40)))
                        split.addView(detail,LinearLayout.LayoutParams(0,-2,2f));body.addView(split)
                    }
                    3->{
                        section(body,"ГРАЖДАНСКИЙ ФЛОТ","16 транспортных кораблей · четыре класса каждой расы")
                        val raceRow=t.row()
                        Catalog.factions.take(4).forEachIndexed{i,f->
                            raceRow.addView(selectedButton(f.name,i==civilianRace,f.color){civilianRace=i;open(page)},LinearLayout.LayoutParams(0,t.dp(40),1f))
                        }
                        body.addView(raceRow)
                        val f=Catalog.factions[civilianRace]
                        val ship=CivilianFleet.ships(civilianRace)[civilianClass]
                        val split=t.row().apply{gravity=android.view.Gravity.TOP}
                        val left=detailPanel()
                        left.addView(ShipPreview(t,civilianClass,civilianRace,ship),LinearLayout.LayoutParams(-1,t.dp(176)))
                        left.addView(t.text("3D · вращайте модель касанием",11f,t.muted))
                        val classes=t.row()
                        CivilianFleet.roles.forEachIndexed{i,name->
                            classes.addView(selectedButton("T"+(i+1)+" "+name,i==civilianClass,f.color){civilianClass=i;open(page)},LinearLayout.LayoutParams(0,t.dp(43),1f))
                        }
                        left.addView(classes)
                        split.addView(left,LinearLayout.LayoutParams(0,-2,3f).apply{rightMargin=t.dp(6)})
                        val detail=detailPanel()
                        detail.addView(factionTitle(civilianRace,f.name,16f))
                        detail.addView(t.text(ship.name,20f,f.color,true))
                        detail.addView(t.text("Длина "+ship.lengthMeters+" м · гражданский",13f,t.white))
                        detail.addView(t.text(CivilianFleet.descriptions[civilianClass],12f,t.muted))
                        detail.addView(t.text("Без боевых турелей и ракетных шахт",12f,t.muted))
                        detail.addView(t.colorButton("▶ Полигон гражданского флота",f.color){open("Тест гражданского флота "+civilianRace)},LinearLayout.LayoutParams(-1,t.dp(42)))
                        split.addView(detail,LinearLayout.LayoutParams(0,-2,2f))
                        body.addView(split)
                    }
                    2->{
                        val history=detailPanel()
                        history.addView(t.text("ЭПОХА АСТРАКВОРА",18f,t.cyan,true))
                        history.addView(t.text(Catalog.universeHistory,13f,t.white))
                        body.addView(history)
                        section(body,"КЛЮЧЕВЫЕ ВЕХИ","Галактическая хронология")
                        Catalog.universeTimeline.forEach{(date,event)->
                            val row=detailPanel()
                            row.addView(t.text("◆ "+date,14f,t.gold,true))
                            row.addView(t.text(event,13f,t.white))
                            body.addView(row,LinearLayout.LayoutParams(-1,-2).apply{topMargin=t.dp(3)})
                        }
                    }
                }
            }
            "Вооружение"->{
                val slot=selectedMount.coerceIn(0,WeaponLayout.classes.lastIndex)
                val current=s.turretSlots[slot]
                val top=t.row()
                top.addView(t.text("9 КРЕПЛЕНИЙ · 2 L / 4 M / 3 S",12f,t.orange,true),LinearLayout.LayoutParams(0,-2,1f))
                top.addView(t.button("Ракеты · "+s.missileCells.count{it!=null}+"/8"){open("Ракеты")},LinearLayout.LayoutParams(t.dp(104),t.compactHeight(32,26)))
                body.addView(top)
                WeaponLayout.classes.indices.chunked(3).forEach{group->
                    val row=t.row()
                    group.forEach{i->
                        val b=selectedButton((i+1).toString()+" · "+WeaponLayout.classes[i]+" · "+(s.turretSlots[i]?.label?:"Пусто"),slot==i){selectedMount=i;weaponChoice=0;open(page)}
                        b.textSize=10.5f;row.addView(b,LinearLayout.LayoutParams(0,t.compactHeight(30,25),1f).apply{setMargins(t.dp(1),t.dp(1),t.dp(1),t.dp(1))})
                    };body.addView(row)
                }
                val currentRow=t.row()
                currentRow.addView(t.text("СЛОТ "+(slot+1)+" · "+(current?.label?:"Свободен"),12f,t.gold,true),LinearLayout.LayoutParams(0,-2,1f))
                currentRow.addView(t.button("Снять"){if(s.removeTurret(slot))update(page)}.apply{isEnabled=current!=null},LinearLayout.LayoutParams(t.dp(65),t.compactHeight(29,25)))
                body.addView(currentRow)
                val types=TurretType.values().filter{WeaponLayout.compatible(slot,it)}.sortedBy{it.family.ordinal}
                val choice=types[weaponChoice.coerceIn(0,types.lastIndex)]
                val options=t.row()
                types.forEachIndexed{i,type->val b=selectedButton(type.family.label,choice==type){weaponChoice=i;open(page)};b.textSize=10f;options.addView(b,LinearLayout.LayoutParams(0,t.compactHeight(29,25),1f))}
                body.addView(options)
                val split=t.row().apply{gravity=android.view.Gravity.TOP}
                val preview=detailPanel()
                preview.addView(ShipPreview(t,0,4,com.astraquor.game.render.ArkonM7.weaponPreview(choice)),LinearLayout.LayoutParams(-1,0,1f))
                split.addView(preview,LinearLayout.LayoutParams(0,-1,1f))
                val info=detailPanel()
                info.addView(t.text(choice.label+" · "+choice.mount.barrels+" ств.",13f,t.orange,true))
                val stat=t.row();stat.addView(t.text("Урон "+choice.damage+"\nЦикл "+choice.interval+" с",11f,t.white),LinearLayout.LayoutParams(0,-2,1f));stat.addView(t.text("Энергия "+choice.energy+"\nДальность "+choice.range.toInt()+" м",11f,t.white),LinearLayout.LayoutParams(0,-2,1f));info.addView(stat)
                info.addView(t.text("Запас "+s.turretStock[choice.ordinal],11f,t.gold,true))
                val buttons=t.row()
                val buy=t.goldButton("Купить "+choice.price){if(s.buyTurret(choice))update(page)}.apply{isEnabled=s.credits>=choice.price}
                val equip=t.button("Установить"){if(s.equipTurret(slot,choice))update(page)}.apply{isEnabled=s.turretStock[choice.ordinal]>0&&current!=choice}
                listOf(buy,equip).forEach{buttons.addView(it,LinearLayout.LayoutParams(0,t.compactHeight(32,26),1f))}
                info.addView(buttons);split.addView(info,LinearLayout.LayoutParams(0,-1,1.35f))
                body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
            }
            "Ракеты"->{
                section(body,"ПУСКОВЫЕ ШАХТЫ М7","8 шахт · автоматическая загрузка выбранного типа · резерв")
                val selected=s.selectedMissile
                val controls=t.row()
                t.addButton(controls,if(s.missileSalvo)"Режим: залп до 4" else "Режим: одиночный"){s.missileSalvo=!s.missileSalvo;update(page)}
                t.addButton(controls,if(s.autoMissiles)"Автозапуск: ВКЛ" else "Автозапуск: ВЫКЛ"){s.autoMissiles=!s.autoMissiles;update(page)}
                body.addView(controls)
                if(!s.installed[1])t.addButton(body,"Установить систему запуска"){openModule(1)}
                body.addView(t.text("Выбранный тип: "+selected.label+" · в шахтах "+s.missileCells.count{it==selected}+" · резерв "+s.missileStock[selected.ordinal],14f,t.gold,true))
                s.missileCells.indices.chunked(4).forEach{group->
                    val row=t.row()
                    group.forEach{i->
                        val card=detailPanel()
                        card.addView(t.text("ШАХТА "+(i+1),12f,t.cyan,true))
                        card.addView(t.text(s.missileCells[i]?.label?:"Пусто",13f,t.white))
                        card.addView(t.text(if(s.missileCells[i]!=null)"Заряжена" else "Ожидает загрузки",11f,t.muted))
                        row.addView(card,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(t.dp(2),t.dp(2),t.dp(2),t.dp(2))})
                    }
                    body.addView(row)
                }
                body.addView(t.text("В бою: выберите тип и нажмите ПУСК. Шахты автоматически пополняются из резерва.",12f,t.muted))
                section(body,"БОЕКОМПЛЕКТ","Выберите тип ракеты и приобретите боеприпасы")
                MissileType.values().forEach{type->
                    val card=detailPanel()
                    card.addView(t.text(type.label+" · "+type.price+" кр.",15f,t.cyan,true))
                    card.addView(t.text("Урон "+type.damage+(if(type.shieldBonus>0)" · бонус по щиту "+type.shieldBonus else "")+(if(type.jam)" · подавление атак" else "")+" · резерв "+s.missileStock[type.ordinal],12f,t.white))
                    val buttons=t.row()
                    t.addButton(buttons,if(selected==type)"Выбрано" else "Выбрать и загрузить"){if(s.selectMissile(type))update(page)}
                    t.addButton(buttons,"Купить 1"){if(s.buyMissile(type))update(page)}
                    t.addButton(buttons,"Купить 8"){if(s.buyMissile(type,8))update(page)}
                    t.addButton(buttons,"Продать 1"){if(s.sellMissile(type))update(page)}
                    card.addView(buttons);body.addView(card)
                }
            }
            "Реакторы"->{
                section(body,"ЭНЕРГЕТИЧЕСКИЕ РЕАКТОРЫ М7","Общий энергозапас · автоматическое восстановление")
                val current=s.reactor
                val panel=detailPanel()
                panel.addView(t.text("УСТАНОВЛЕН: "+current.label,16f,t.cyan,true))
                panel.addView(ReactorPreview(t,current),LinearLayout.LayoutParams(-1,t.dp(108)))
                statBar(panel,"Энергия",s.energy,s.maxEnergy,t.gold)
                panel.addView(t.text("Выработка "+s.energyRecoveryRate+" ед./с · модернизация "+s.upgrades[4].coerceIn(0,10)+"/10",13f,t.white))
                panel.addView(t.goldButton("Увеличить выработку +10% базовой · 500 кр."){if(s.upgradeReactor())update(page)}.apply{isEnabled=!s.battle&&current!=ReactorType.BASIC&&s.upgrades[4]<10&&s.credits>=500})
                panel.addView(t.text("Приоритет: "+s.energyPriority.label,14f,t.cyan,true))
                panel.addView(t.text("При активной системе приоритет резервирует для неё нижние 25% энергозапаса. Баланс оставляет общий доступ.",12f,t.muted))
                EnergyPriority.values().forEach{priority->
                    t.addButton(panel,(if(s.energyPriority==priority)"● " else "○ ")+priority.label){s.energyPriority=priority;update(page)}
                }
                body.addView(panel)
                ReactorType.values().forEach{type->
                    val card=detailPanel();val product=t.row();val stats=t.column()
                    card.addView(t.text(type.label+(if(type==current)" · УСТАНОВЛЕН" else ""),15f,t.cyan,true))
                    product.addView(ReactorPreview(t,type),LinearLayout.LayoutParams(t.dp(142),t.dp(100)).apply{rightMargin=t.dp(8)})
                    product.addView(stats,LinearLayout.LayoutParams(0,-2,1f))
                    stats.addView(t.text(type.role,12f,t.cyan,true))
                    stats.addView(t.text("Ёмкость "+type.capacity+" · выработка "+type.generation+" ед./с",13f,t.white))
                    stats.addView(t.text("Цена "+type.price+" кр. · в запасе "+s.reactorStock[type.ordinal],12f,t.gold))
                    card.addView(product)
                    val row=t.row()
                    if(type!=ReactorType.BASIC){
                        row.addView(t.goldButton("Купить"){if(s.buyReactor(type))update(page)}.apply{isEnabled=s.credits>=type.price},LinearLayout.LayoutParams(0,t.dp(44),1f))
                        row.addView(t.button("Продать"){if(s.sellReactor(type))update(page)}.apply{isEnabled=s.reactorStock[type.ordinal]>0},LinearLayout.LayoutParams(0,t.dp(44),1f))
                    }
                    row.addView(t.button(if(type==current)"Установлен" else "Установить"){if(s.equipReactor(type))update(page)}.apply{isEnabled=!s.battle&&type!=current&&(type==ReactorType.BASIC||s.reactorStock[type.ordinal]>0)},LinearLayout.LayoutParams(0,t.dp(44),1f))
                    card.addView(row);body.addView(card)
                }
            }
            "Двигатели"->{
                section(body,"ДВИГАТЕЛИ М7","Тяга, разгон, торможение и угловая скорость")
                val current=s.engine;val live=s.flightProfile
                val panel=detailPanel()
                panel.addView(t.text("УСТАНОВЛЕН: "+current.label,16f,t.cyan,true))
                panel.addView(EnginePreview(t,current),LinearLayout.LayoutParams(-1,t.dp(108)))
                panel.addView(t.text("Вперёд "+live.forward.toInt()+" м/с · назад "+live.reverse.toInt()+" м/с",13f,t.white))
                panel.addView(t.text("Разгон "+live.acceleration.toInt()+" м/с² · торможение "+live.braking.toInt()+" м/с² · поворот "+live.yaw.toInt()+"°/с",13f,t.white))
                panel.addView(t.text("Уровень модернизации "+s.upgrades[5].coerceIn(0,10)+"/10",12f,t.gold))
                panel.addView(t.goldButton("Улучшить разгон и манёвренность · 500 кр."){if(s.upgradeEngine())update(page)}.apply{isEnabled=!s.battle&&current!=EngineType.BASIC&&s.upgrades[5]<10&&s.credits>=500})
                body.addView(panel)
                EngineType.values().forEach{type->
                    val card=detailPanel();val stats=t.column();val product=t.row();val profile=type.profile(0)
                    card.addView(t.text(type.label+(if(type==current)" · УСТАНОВЛЕН" else ""),15f,t.cyan,true))
                    product.addView(EnginePreview(t,type),LinearLayout.LayoutParams(t.dp(142),t.dp(100)).apply{rightMargin=t.dp(8)})
                    product.addView(stats,LinearLayout.LayoutParams(0,-2,1f))
                    stats.addView(t.text(type.role,12f,t.cyan,true))
                    stats.addView(t.text("Скорость "+profile.forward.toInt()+" м/с · разгон "+profile.acceleration.toInt()+" м/с²",13f,t.white))
                    stats.addView(t.text("Поворот "+profile.yaw.toInt()+"°/с · торможение "+profile.braking.toInt()+" м/с²",12f,t.white))
                    stats.addView(t.text("Цена "+type.price+" кр. · в запасе "+s.engineStock[type.ordinal],12f,t.gold))
                    card.addView(product)
                    val row=t.row()
                    if(type!=EngineType.BASIC){
                        row.addView(t.goldButton("Купить"){if(s.buyEngine(type))update(page)}.apply{isEnabled=s.credits>=type.price},LinearLayout.LayoutParams(0,t.dp(44),1f))
                        row.addView(t.button("Продать"){if(s.sellEngine(type))update(page)}.apply{isEnabled=s.engineStock[type.ordinal]>0},LinearLayout.LayoutParams(0,t.dp(44),1f))
                    }
                    row.addView(t.button(if(type==current)"Установлен" else "Установить"){if(s.equipEngine(type))update(page)}.apply{isEnabled=!s.battle&&type!=current&&(type==EngineType.BASIC||s.engineStock[type.ordinal]>0)},LinearLayout.LayoutParams(0,t.dp(44),1f))
                    card.addView(row);body.addView(card)
                }
            }
            "Бронепластины"->{
                section(body,"БРОНЕПЛАСТИНЫ М7","Второй рубеж защиты · принимает урон после щита")
                val current=s.armorPlate
                val panel=detailPanel()
                panel.addView(t.text("УСТАНОВЛЕНО: "+current.label,16f,t.cyan,true))
                panel.addView(ArmorPlatePreview(t,current),LinearLayout.LayoutParams(-1,t.dp(108)))
                statBar(panel,"Броня",s.armor,s.maxArmor,t.gold)
                panel.addView(t.text("Сопротивление: "+current.resistance+"% · модернизация "+s.upgrades[2].coerceIn(0,10)+"/10",13f,t.white))
                panel.addView(t.text("Замена и модернизация не восстанавливают повреждения. Ремонт на полигоне в ангаре; экипаж будет подключён отдельно.",12f,t.muted))
                panel.addView(t.goldButton("Усилить прочность +5% базовой · 500 кр."){if(s.upgradeArmor())update(page)}.apply{isEnabled=!s.battle&&current!=ArmorPlate.BASIC&&s.upgrades[2]<10&&s.credits>=500})
                body.addView(panel)
                ArmorPlate.values().forEach{type->
                    val card=detailPanel()
                    card.addView(t.text(type.label+(if(type==current)" · УСТАНОВЛЕНО" else ""),15f,t.cyan,true))
                    val product=t.row()
                    product.addView(ArmorPlatePreview(t,type),LinearLayout.LayoutParams(t.dp(142),t.dp(100)).apply{rightMargin=t.dp(8)})
                    val stats=t.column()
                    product.addView(stats,LinearLayout.LayoutParams(0,-2,1f))
                    stats.addView(t.text(type.role,12f,t.cyan,true))
                    stats.addView(t.text("Базовая прочность "+type.capacity+" · сопротивление "+type.resistance+"%",13f,t.white))
                    stats.addView(t.text("Цена "+type.price+" кр. · в запасе "+s.armorStock[type.ordinal],12f,t.gold))
                    card.addView(product)
                    val row=t.row()
                    if(type!=ArmorPlate.BASIC){
                        row.addView(t.goldButton("Купить"){if(s.buyArmor(type))update(page)}.apply{isEnabled=s.credits>=type.price},LinearLayout.LayoutParams(0,t.dp(44),1f))
                        row.addView(t.button("Продать"){if(s.sellArmor(type))update(page)}.apply{isEnabled=s.armorStock[type.ordinal]>0},LinearLayout.LayoutParams(0,t.dp(44),1f))
                    }
                    row.addView(t.button(if(type==current)"Установлено" else "Установить"){if(s.equipArmor(type))update(page)}.apply{isEnabled=!s.battle&&type!=current&&(type==ArmorPlate.BASIC||s.armorStock[type.ordinal]>0)},LinearLayout.LayoutParams(0,t.dp(44),1f))
                    card.addView(row);body.addView(card)
                }
            }
            "Генераторы щитов"->{
                section(body,"ГЕНЕРАТОРЫ ЩИТОВ М7","Автоматическое восстановление после последнего попадания")
                val current=s.shieldGenerator
                val installed=detailPanel()
                installed.addView(t.text("УСТАНОВЛЕН: "+current.label,16f,t.cyan,true))
                installed.addView(ShieldGeneratorPreview(t,current),LinearLayout.LayoutParams(-1,t.dp(108)))
                statBar(installed,"Щит",s.shield,s.maxShield,t.shield)
                installed.addView(t.text("Регенерация "+s.shieldRecoveryRate+" ед./с · задержка "+current.delay.toInt()+" с · "+current.pointsPerEnergy+" щита / 1 энергии",13f,t.white))
                installed.addView(t.text("Модернизация системы: "+s.upgrades[3].coerceIn(0,10)+"/10",12f,t.gold))
                installed.addView(t.goldButton("Улучшить регенерацию +10% базовой · 500 кр."){if(s.upgradeShield())update(page)}.apply{isEnabled=!s.battle&&current!=ShieldGenerator.BASIC&&s.upgrades[3]<10&&s.credits>=500})
                body.addView(installed)
                ShieldGenerator.values().forEach{type->
                    val card=detailPanel()
                    card.addView(t.text(type.label+(if(type==current)" · УСТАНОВЛЕН" else ""),15f,t.cyan,true))
                    val product=t.row()
                    product.addView(ShieldGeneratorPreview(t,type),LinearLayout.LayoutParams(t.dp(142),t.dp(100)).apply{rightMargin=t.dp(8)})
                    val stats=t.column()
                    stats.addView(t.text(ShieldGeneratorPreview.role(type),12f,t.cyan,true))
                    card.addView(product)
                    product.addView(stats,LinearLayout.LayoutParams(0,-2,1f))
                    stats.addView(t.text("Ёмкость "+type.capacity+" · регенерация "+type.recovery+" ед./с · задержка "+type.delay.toInt()+" с",13f,t.white))
                    stats.addView(t.text("Энергия при восстановлении: "+String.format(java.util.Locale.ROOT,"%.1f",type.recovery.toFloat()/type.pointsPerEnergy)+" ед./с",12f,t.muted))
                    stats.addView(t.text("Цена "+type.price+" кр. · в инвентаре "+s.shieldStock[type.ordinal],12f,t.gold))
                    val row=t.row()
                    if(type!=ShieldGenerator.BASIC){
                        row.addView(t.goldButton("Купить"){if(s.buyShield(type))update(page)}.apply{isEnabled=s.credits>=type.price},LinearLayout.LayoutParams(0,t.dp(44),1f))
                        row.addView(t.button("Продать"){if(s.sellShield(type))update(page)}.apply{isEnabled=s.shieldStock[type.ordinal]>0},LinearLayout.LayoutParams(0,t.dp(44),1f))
                    }
                    row.addView(t.button(if(type==current)"Установлен" else "Установить"){if(s.equipShield(type))update(page)}.apply{isEnabled=!s.battle&&type!=current&&(type==ShieldGenerator.BASIC||s.shieldStock[type.ordinal]>0)},LinearLayout.LayoutParams(0,t.dp(44),1f))
                    card.addView(row);body.addView(card)
                }
            }
            "Модули","Улучшения"->{
                val upgrading=page=="Улучшения"
                body.addView(t.text(if(upgrading)"МОДЕРНИЗАЦИЯ СИСТЕМ" else "ОСНАЩЕНИЕ КОРАБЛЯ",13f,t.cyan,true))
                val installedLabel=t.text("",12f,t.muted)
                body.addView(installedLabel)
                val filters=t.row()
                body.addView(filters)
                val split=t.row().apply{gravity=android.view.Gravity.TOP}
                val list=detailPanel()
                val listScroll=ScrollView(t.c).apply{
                    isFillViewport=false
                    isVerticalScrollBarEnabled=true
                    isSmoothScrollingEnabled=true
                    addView(list,FrameLayout.LayoutParams(-1,-2))
                }
                split.addView(listScroll,LinearLayout.LayoutParams(0,-1,1f).apply{rightMargin=t.dp(6)})
                val detail=detailPanel()
                // Only the module list scrolls during ordinary browsing. The right
                // text area may scroll independently on very short displays.
                val info=t.column()
                val infoScroll=ScrollView(t.c).apply{isFillViewport=false;addView(info,FrameLayout.LayoutParams(-1,-2))}
                detail.addView(infoScroll,LinearLayout.LayoutParams(-1,0,1f))
                val action=t.colorButton("",0xff48e4a0.toInt()){}
                val upgrade=t.goldButton("Повысить уровень"){}
                val trade=t.button("Торговая станция"){openShopFor(selectedModule)}
                val actionsRow=t.row()
                listOf(action,upgrade,trade).forEachIndexed{i,button->
                    actionsRow.addView(button,LinearLayout.LayoutParams(0,t.compactHeight(34,28),1f).apply{if(i<2)rightMargin=t.dp(4)})
                }
                detail.addView(actionsRow,LinearLayout.LayoutParams(-1,-2))
                split.addView(detail,LinearLayout.LayoutParams(0,-1,1f))
                body.addView(split,LinearLayout.LayoutParams(-1,0,1f))

                val moduleButtons=mutableMapOf<Int,Button>()
                val filterButtons=mutableListOf<Button>()
                fun visibleModules()=Catalog.modules.indices.filter{i->(moduleTab==0||moduleTab==(if(i<2)1 else if(i<4)2 else 3))}
                fun refreshListSelection(){
                    moduleButtons.forEach{(i,button)->
                        val selected=i==selectedModule
                        button.text=when(i){0->"Турели · 9 креплений";2->"Броня · "+s.armorPlate.label;3->"Щит · "+s.shieldGenerator.label;4->"Реактор · "+s.reactor.label;5->"Двигатель · "+s.engine.label;6->"Сканер · "+s.scanner.label;else->(if(s.installed[i])"● " else "○ ")+Catalog.modules[i]}
                        button.isSelected=selected
                        button.background=t.buttonSurface(t.cyan,selected)
                        button.setTextColor(if(selected)t.cyan else t.white)
                    }
                    installedLabel.text="Установлено: "+s.installed.count{it}+" / "+Catalog.modules.size
                    creditsLabel.text="КР "+s.credits
                }
                fun refreshDetail(){
                    val i=selectedModule;val n=Catalog.modules[i]
                    info.removeAllViews()
                    info.addView(t.text("СЛОТ "+(i+1).toString().padStart(2,'0'),12f,t.muted,true))
                    info.addView(t.text(n,14f,t.cyan,true))
                    if(i==0){
                        info.addView(t.text("9 креплений · 2 L / 4 M / 3 S",12f,t.white))
                        info.addView(t.text("Установлено "+s.turretSlots.count{it!=null}+" / 9",13f,t.gold,true))
                        action.text="Вооружение";action.isEnabled=true;upgrade.text="Настроить";upgrade.isEnabled=true
                        infoScroll.scrollTo(0,0);return
                    }
                    if(i==3){
                        info.addView(ShieldGeneratorPreview(t,s.shieldGenerator),LinearLayout.LayoutParams(-1,t.compactHeight(90,65)))
                        info.addView(t.text(s.shieldGenerator.label+" · "+s.shield+" / "+s.maxShield,13f,t.shield,true))
                        action.text="Генераторы";action.isEnabled=true;upgrade.text="Модернизация";upgrade.isEnabled=true
                        infoScroll.scrollTo(0,0);return
                    }
                    if(i==6){
                        info.addView(ScannerPreview(t,s.scanner),LinearLayout.LayoutParams(-1,t.compactHeight(90,65)))
                        info.addView(t.text(s.scanner.label+" · "+s.scanCost+" энергии / скан",14f,t.gold,true))
                        action.text="Сканеры";action.isEnabled=true;upgrade.text="Модернизация";upgrade.isEnabled=true
                        infoScroll.scrollTo(0,0);return
                    }
                    if(i==8){
                        info.addView(t.text(CargoHold.volumeText(s.cargoHold.volumeLitres)+" / "+CargoHold.volumeText(CargoHold.VOLUME_LIMIT),14f,t.cyan,true))
                        info.addView(t.text(CargoHold.massText(s.cargoHold.massKg)+" / "+CargoHold.massText(CargoHold.MASS_LIMIT),13f,t.gold,true))
                        action.text="Настроить трюм";action.isEnabled=true;upgrade.text="Настройки";upgrade.isEnabled=true
                        infoScroll.scrollTo(0,0);return
                    }
                    if(i==7){
                        info.addView(t.text("Добывающие дроны будут подключены после сканеров и месторождений.",13f,t.muted))
                        action.text="Недоступно";action.isEnabled=false;upgrade.text="Недоступно";upgrade.isEnabled=false
                        infoScroll.scrollTo(0,0);return
                    }
                    if(i==4){
                        info.addView(ReactorPreview(t,s.reactor),LinearLayout.LayoutParams(-1,t.compactHeight(90,65)))
                        info.addView(t.text(s.reactor.label+" · "+s.energyRecoveryRate+" ед./с",14f,t.gold,true))
                        action.text="Реакторы";action.isEnabled=true;upgrade.text="Модернизация";upgrade.isEnabled=true
                        infoScroll.scrollTo(0,0);return
                    }
                    if(i==5){
                        info.addView(EnginePreview(t,s.engine),LinearLayout.LayoutParams(-1,t.compactHeight(90,65)))
                        info.addView(t.text(s.engine.label+" · "+s.flightProfile.forward.toInt()+" м/с",14f,t.gold,true))
                        action.text="Двигатели";action.isEnabled=true;upgrade.text="Модернизация";upgrade.isEnabled=true
                        infoScroll.scrollTo(0,0);return
                    }
                    if(i==2){
                        info.addView(ArmorPlatePreview(t,s.armorPlate),LinearLayout.LayoutParams(-1,t.compactHeight(90,65)))
                        info.addView(t.text(s.armorPlate.label+" · "+s.armor+" / "+s.maxArmor,14f,t.gold,true))
                        action.text="Бронепластины";action.isEnabled=true;upgrade.text="Модернизация";upgrade.isEnabled=true
                        infoScroll.scrollTo(0,0);return
                    }
                    if(i<2)info.addView(t.image("card"+i),LinearLayout.LayoutParams(-1,t.dp(52)))
                    info.addView(t.text(if(s.installed[i])"● Установлен" else "○ Свободный слот",14f,if(s.installed[i])0xff4de7aa.toInt() else t.muted,true))
                    info.addView(t.text("В инвентаре: "+s.stock[i],13f,t.white))
                    info.addView(t.text("Уровень: "+s.upgrades[i],13f,t.gold,true))
                    info.addView(t.text("Тестовые параметры. Балансировка позднее.",12f,t.muted))
                    infoScroll.scrollTo(0,0)
                    action.text=if(s.installed[i])"Снять модуль" else "Установить модуль"
                    action.background=t.buttonSurface(if(s.installed[i])0xffff9c36.toInt() else 0xff48e4a0.toInt())
                    action.isEnabled=s.installed[i]||s.stock[i]>0
                    upgrade.text="Повысить уровень\n500 кр."
                    upgrade.isEnabled=s.credits>=500&&s.installed[i]
                }
                fun rebuildList(){
                    val visible=visibleModules()
                    if(selectedModule !in visible)selectedModule=visible.first()
                    list.removeAllViews();moduleButtons.clear()
                    visible.forEach{i->
                        val button=t.button(Catalog.modules[i]){
                            selectedModule=i
                            // Do not reopen the page or replace the list on selection.
                            refreshListSelection();refreshDetail()
                        }
                        moduleButtons[i]=button
                        list.addView(button,LinearLayout.LayoutParams(-1,t.compactHeight(34,28)).apply{bottomMargin=t.dp(3)})
                    }
                    filterButtons.forEachIndexed{i,button->
                        button.isSelected=i==moduleTab
                        button.background=t.buttonSurface(t.cyan,i==moduleTab)
                        button.setTextColor(if(i==moduleTab)t.cyan else t.white)
                    }
                    refreshListSelection();refreshDetail()
                    listScroll.scrollTo(0,0)
                }
                listOf("Все","Оружие","Защита","Системы").forEachIndexed{i,n->
                    val button=t.button(n){if(moduleTab!=i){moduleTab=i;rebuildList()}}
                    filterButtons.add(button)
                    filters.addView(button,LinearLayout.LayoutParams(0,t.compactHeight(34,28),1f).apply{setMargins(t.dp(2),t.dp(2),t.dp(2),t.dp(2))})
                }
                action.setOnClickListener{
                    val i=selectedModule
                    if(i==0){open("Вооружение");return@setOnClickListener}
                    if(i==3){open("Генераторы щитов");return@setOnClickListener}
                    if(i==6){open("Сканеры");return@setOnClickListener}
                    if(i==8){open("Грузовой трюм");return@setOnClickListener}
                    if(i==7)return@setOnClickListener
                    if(i==4){open("Реакторы");return@setOnClickListener}
                    if(i==5){open("Двигатели");return@setOnClickListener}
                    if(i==2){open("Бронепластины");return@setOnClickListener}
                    if(s.installed[i])s.remove(i) else s.install(i)
                    changed()
                    refreshListSelection();refreshDetail()
                }
                upgrade.setOnClickListener{
                    val i=selectedModule
                    if(i==0){open("Вооружение");return@setOnClickListener}
                    if(i==3){open("Генераторы щитов");return@setOnClickListener}
                    if(i==6){open("Сканеры");return@setOnClickListener}
                    if(i==8){open("Грузовой трюм");return@setOnClickListener}
                    if(i==7)return@setOnClickListener
                    if(i==4){open("Реакторы");return@setOnClickListener}
                    if(i==5){open("Двигатели");return@setOnClickListener}
                    if(i==2){open("Бронепластины");return@setOnClickListener}
                    if(s.credits>=500&&s.installed[i]){
                        s.credits-=500;s.upgrades[i]++
                        s.log("Торговля: улучшен "+Catalog.modules[i])
                        changed()
                        refreshListSelection();refreshDetail()
                    }
                }
                rebuildList()
                trackScroll("equipment:"+page,listScroll)
                if(revealModule){moduleButtons[selectedModule]?.let{reveal(listScroll,it)};revealModule=false}
            }
            "Экипаж"->{
                section(body,"Командный состав","5 штатных ролей • управление экипажем будет подключено на этапе механики")
                val roles=listOf("Капитан" to "Командование","Пилот" to "Маневрирование","Инженер" to "Обслуживание систем","Оператор систем" to "Вооружение и защита","Навигатор" to "Маршрут и сканирование")
                roles.chunked(2).forEachIndexed{groupIndex,group->
                    val r=t.row().apply{gravity=android.view.Gravity.TOP}
                    group.forEachIndexed{index,(n,d)->
                        val card=detailPanel()
                        card.addView(t.text("ПОСТ "+(groupIndex*2+index+1).toString().padStart(2,'0'),11f,t.muted,true))
                        card.addView(t.text(n,18f,t.cyan,true))
                        card.addView(t.text(d,13f,t.white))
                        card.addView(t.text("Штатная роль · концепт",11f,t.gold))
                        r.addView(card,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(t.dp(3),t.dp(3),t.dp(3),t.dp(3))})
                    }
                    if(group.size==1)r.addView(View(t.c),LinearLayout.LayoutParams(0,1,1f))
                    body.addView(r)
                }
            }
            "Инвентарь"->{
                cargoSummary(body)
                val reserve=t.row()
                smallAction(reserve,"Ракеты "+s.missileStock.sum()){open("Ракеты")}
                smallAction(reserve,"Щиты "+s.shieldStock.sum()){open("Генераторы щитов")}
                smallAction(reserve,"Броня "+s.armorStock.sum()){open("Бронепластины")}
                smallAction(reserve,"Реакторы "+s.reactorStock.sum()){open("Реакторы")}
                body.addView(reserve)
                val reserve2=t.row()
                smallAction(reserve2,"Двигатели "+s.engineStock.sum()){open("Двигатели")}
                smallAction(reserve2,"Сканеры "+s.scannerStock.sum()){open("Сканеры")}
                smallAction(reserve2,"Турели "+s.turretStock.sum()){open("Вооружение")}
                smallAction(reserve2,"Трюм"){open("Грузовой трюм")}
                body.addView(reserve2)
                cargoTable(body,false,page)
            }
            "Бортовой ИИ"->{
                section(body,"БОРТОВОЙ ИИ · ПРОИЗВОДСТВО","Укажите желаемый запас изделий, а не количество сырья")
                val plan=s.refreshProductionPlan()
                val mode=detailPanel()
                mode.addView(t.text(if(s.automaticCargo)"● Трюм: автоматическое распределение" else "○ Трюм: ручное распределение",14f,t.cyan,true))
                t.addButton(mode,"Настройки трюма"){open("Грузовой трюм")}
                var selected=ProductionPlanner.targets.first()
                val input=EditText(t.c).apply{
                    inputType=android.text.InputType.TYPE_CLASS_NUMBER;setSingleLine(true);setText("10");setTextColor(t.white)
                    contentDescription="Желаемый запас изделий"
                }
                val choose=t.button(selected.label){}
                choose.setOnClickListener{
                    android.app.AlertDialog.Builder(t.c).setTitle("Выберите изделие")
                        .setItems(ProductionPlanner.targets.map{it.label}.toTypedArray()){_,index->
                            selected=ProductionPlanner.targets[index];choose.text=selected.label
                            input.setText(s.productionGoals[selected.ordinal].takeIf{it>0}?.toString()?:"10")
                        }.show()
                }
                mode.addView(choose,LinearLayout.LayoutParams(-1,t.dp(44)))
                val edit=t.row()
                edit.addView(input,LinearLayout.LayoutParams(0,t.dp(44),1f))
                edit.addView(t.goldButton("Задать цель"){val n=input.text.toString().toIntOrNull();if(n!=null&&s.setProductionGoal(selected,n))update(page)else notice("Введите количество от 0 до "+ProductionPlanner.MAX_TARGET)},LinearLayout.LayoutParams(0,t.dp(44),1f))
                mode.addView(edit);body.addView(mode)
                section(body,"ЦЕЛЕВОЙ ЗАПАС","Можно задать несколько изделий одновременно")
                ProductionPlanner.targets.filter{s.productionGoals[it.ordinal]>0}.forEach{item->
                    line(body,item.label,"На борту "+s.cargo[item.ordinal]+" / "+s.productionGoals[item.ordinal]+" "+item.unit,listOf("Убрать цель" to {s.setProductionGoal(item,0);update(page)}))
                }
                section(body,"ЗАДАНИЯ ИИ","Приоритеты рассчитываются по дефициту с учётом склада")
                t.addButton(body,"Найти нужные ресурсы"){open("Сканер")}
                if(plan.raw.isEmpty()&&plan.craft.isEmpty()&&plan.withdraw.isEmpty())body.addView(t.text(if(s.productionGoals.any{it>0})"Целевые запасы уже обеспечены" else "Задайте хотя бы одну цель",13f,t.muted))
                if(plan.withdraw.isNotEmpty()){
                    body.addView(t.text("ЗАБРАТЬ СО СКЛАДА",13f,t.gold,true))
                    plan.withdraw.forEach{(item,n)->line(body,item.label,n.toString()+" "+item.unit+" · доступно на складе")}
                }
                if(plan.raw.isNotEmpty()){
                    body.addView(t.text("ПРИОРИТЕТ ДОБЫЧИ",13f,t.cyan,true))
                    plan.miningPriorities.forEachIndexed{i,(item,n)->
                        val free=s.cargoHold.freeUnits(item)
                        line(body,(i+1).toString()+". "+item.label,"Не хватает "+n+" "+item.unit+" · принять сейчас "+minOf(n,free)+" "+item.unit)
                    }
                }
                if(plan.craft.isNotEmpty()){
                    body.addView(t.text("ПЛАН ПЕРЕРАБОТКИ И СБОРКИ",13f,t.cyan,true))
                    plan.craft.forEach{(item,n)->line(body,item.label,"Изготовить "+n+" "+item.unit)}
                }
                if(!plan.fitsAllStages(s.cargoHold))body.addView(t.text("Все этапы одновременно не помещаются: необходимы партии. Существующий груз сохранён.",13f,t.gold,true))
                body.addView(t.text("Сейчас ИИ планирует по чертежам. Реальная переработка, дроны и карта месторождений ещё не подключены.",12f,t.muted))
            }
            "Грузовой трюм"->{
                val hold=s.cargoHold;s.refreshProductionPlan()
                cargoSummary(body)
                val controls=t.row()
                smallAction(controls,if(s.automaticCargo)"● Авто · ИИ" else "Авто · ИИ"){s.automaticCargo=true;s.refreshProductionPlan();update(page)}
                smallAction(controls,if(!s.automaticCargo)"● Ручной" else "Ручной"){s.automaticCargo=false;update(page)}
                smallAction(controls,"Цели ИИ"){open("Бортовой ИИ")}
                body.addView(controls)
                val draft=hold.allocation()
                val status=t.text("Распределено "+draft.sum()+"%",11f,t.gold,true)
                val save=t.goldButton("Применить"){if(hold.configure(draft))update(page)else notice("Груз не помещается")}
                val list=t.column();val scroll=ScrollView(t.c).apply{addView(list)}
                val header=t.row()
                header.addView(t.text("Отсек",10f,t.orange,true),LinearLayout.LayoutParams(0,-2,1.55f))
                header.addView(t.text("Занято / лимит",10f,t.orange,true),LinearLayout.LayoutParams(0,-2,1.25f))
                header.addView(t.text("Доля",10f,t.orange,true),LinearLayout.LayoutParams(0,-2,1f))
                list.addView(header)
                CargoGroup.values().forEach{group->
                    val i=group.ordinal;val r=t.row().apply{background=t.panel(0xff0b1420.toInt())}
                    r.addView(t.text(group.label,11f,t.white),LinearLayout.LayoutParams(0,-2,1.55f))
                    val used=t.text(CargoHold.volumeText(hold.groupVolume(group))+" / "+CargoHold.volumeText(CargoHold.VOLUME_LIMIT*draft[i]/100),10f,t.muted)
                    r.addView(used,LinearLayout.LayoutParams(0,-2,1.25f))
                    val share=t.text(draft[i].toString()+"%",10f,t.gold,true)
                    if(s.automaticCargo){
                        r.addView(HudMeter(t,t.orange,100).apply{value=draft[i]},LinearLayout.LayoutParams(0,t.dp(5),.7f))
                    }else{
                        val bar=SeekBar(t.c).apply{max=100;progress=draft[i];contentDescription=group.label}
                        r.addView(bar,LinearLayout.LayoutParams(0,t.compactHeight(28,24),.7f))
                        bar.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                            override fun onStartTrackingTouch(bar:SeekBar){}
                            override fun onStopTrackingTouch(bar:SeekBar){}
                            override fun onProgressChanged(bar:SeekBar,progress:Int,fromUser:Boolean){if(fromUser){draft[i]=progress;share.text=progress.toString()+"%";used.text=CargoHold.volumeText(hold.groupVolume(group))+" / "+CargoHold.volumeText(CargoHold.VOLUME_LIMIT*progress/100);status.text="Распределено "+draft.sum()+"%";save.isEnabled=hold.canConfigure(draft)}}
                        })
                    }
                    r.addView(share,LinearLayout.LayoutParams(t.dp(30),-2))
                    list.addView(r,LinearLayout.LayoutParams(-1,t.compactHeight(31,23)).apply{bottomMargin=t.dp(1)})
                }
                body.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
                val foot=t.row();foot.addView(status,LinearLayout.LayoutParams(0,-2,1f))
                if(!s.automaticCargo){save.isEnabled=hold.canConfigure(draft);foot.addView(save,LinearLayout.LayoutParams(t.dp(100),t.compactHeight(30,25)));smallAction(foot,"Отмена"){update(page)}}
                else if(!s.productionPlan().fitsAllStages(hold))foot.addView(t.text("Производство партиями",10f,t.gold))
                body.addView(foot)
            }
            "Склад"->{
                val totals=t.row()
                tile(totals,"На борту",CargoHold.massText(s.cargoHold.massKg))
                tile(totals,"На складе",CargoHold.massText(CargoItem.values().sumOf{it.kg.toLong()*s.warehouse[it.ordinal]}),t.gold)
                smallAction(totals,"Настроить трюм"){open("Грузовой трюм")}
                body.addView(totals)
                cargoTable(body,true,page)
            }
            "Задания"->{
                section(body,"Контракты","Завершено: "+s.claimed.count{it}+" / 3")
                val values=listOf(s.kills,if(s.scanned)1 else 0,s.mined)
                val targets=listOf(1,1,500)
                val summary=t.row()
                tile(summary,"Активные",targets.indices.count{!s.claimed[it]&&values[it]<targets[it]}.toString())
                tile(summary,"К получению",targets.indices.count{!s.claimed[it]&&values[it]>=targets[it]}.toString(),t.gold)
                tile(summary,"Завершённые",s.claimed.count{it}.toString(),0xff59e4ab.toInt())
                body.addView(summary)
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
                    bottom.addView(t.goldButton(if(s.claimed[i])"Получено" else "Получить"){if(!s.claimed[i]&&complete){s.claimed[i]=true;s.credits+=500;s.log("Полёт: задание выполнено");update(page)}}.apply{isEnabled=complete&&!s.claimed[i]},LinearLayout.LayoutParams(t.dp(110),t.dp(42)))
                    card.addView(bottom)
                    body.addView(card,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=t.dp(5)})
                }
            }
            "Журнал"->{
                section(body,"Бортовой журнал","Последние записи • "+s.journal.size)
                val filters=listOf("Все","Бой","Торговля","Полёт")
                tabs(body,filters,filters.indexOf(journalTab).coerceAtLeast(0)){journalTab=filters[it];open(page)}
                val records=s.journal.filter{journalTab=="Все"||it.startsWith(journalTab)}
                body.addView(t.text("Событий: "+records.size+"  /  "+s.journal.size,12f,t.muted))
                if(records.isEmpty())body.addView(t.text("Нет записей в этой категории",13f,t.muted))
                records.forEach{entry->
                    val type=entry.substringBefore(":")
                    val color=when(type){"Бой"->0xffff656c.toInt();"Торговля"->t.gold;else->t.cyan}
                    val row=t.row().apply{background=t.panel(0xff102637.toInt());setPadding(t.dp(5),t.dp(6),t.dp(5),t.dp(6))}
                    row.addView(View(t.c).apply{setBackgroundColor(color)},LinearLayout.LayoutParams(t.dp(3),t.dp(30)).apply{rightMargin=t.dp(5)})
                    row.addView(t.text("● "+type,12f,color,true),LinearLayout.LayoutParams(t.dp(90),-2))
                    row.addView(t.text(entry.substringAfter(":").trim(),13f,t.white),LinearLayout.LayoutParams(0,-2,1f))
                    body.addView(row,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=t.dp(4)})
                }
            }
            "Сканеры"->{
                section(body,"СКАНЕРЫ М7","Обнаружение месторождений во всём текущем секторе")
                val current=s.scanner
                val panel=detailPanel()
                panel.addView(t.text("УСТАНОВЛЕН: "+current.label,15f,t.cyan,true))
                panel.addView(ScannerPreview(t,current),LinearLayout.LayoutParams(-1,t.dp(100)))
                panel.addView(t.text("Стоимость сканирования: "+s.scanCost+" энергии · "+current.role,13f,t.white))
                panel.addView(t.goldButton("Снизить расход энергии · 500 кр."){if(s.upgradeScanner())update(page)}.apply{isEnabled=!s.battle&&current!=ScannerType.BASIC&&s.upgrades[6]<10&&s.credits>=500})
                t.addButton(panel,"Открыть сканер"){open("Сканер")}
                body.addView(panel)
                ScannerType.values().forEach{type->
                    val card=detailPanel();val product=t.row();val stats=t.column()
                    card.addView(t.text(type.label+(if(type==current)" · УСТАНОВЛЕН" else ""),14f,t.cyan,true))
                    product.addView(ScannerPreview(t,type),LinearLayout.LayoutParams(t.dp(142),t.dp(100)))
                    product.addView(stats,LinearLayout.LayoutParams(0,-2,1f))
                    stats.addView(t.text(type.role,12f,t.white))
                    stats.addView(t.text("Расход "+type.cost+" · цена "+type.price+" кр. · в запасе "+s.scannerStock[type.ordinal],12f,t.gold))
                    card.addView(product)
                    val row=t.row()
                    if(type!=ScannerType.BASIC){
                        row.addView(t.goldButton("Купить"){if(s.buyScanner(type))update(page)}.apply{isEnabled=s.credits>=type.price},LinearLayout.LayoutParams(0,t.dp(44),1f))
                        row.addView(t.button("Продать"){if(s.sellScanner(type))update(page)}.apply{isEnabled=s.scannerStock[type.ordinal]>0},LinearLayout.LayoutParams(0,t.dp(44),1f))
                    }
                    row.addView(t.button(if(type==current)"Установлен" else "Установить"){if(s.equipScanner(type))update(page)}.apply{isEnabled=!s.battle&&type!=current&&(type==ScannerType.BASIC||s.scannerStock[type.ordinal]>0)},LinearLayout.LayoutParams(0,t.dp(44),1f))
                    card.addView(row);body.addView(card)
                }
            }
            "Сканер"->{
                section(body,"РАЗВЕДКА СЕКТОРА",s.sector+" · "+s.scanner.label)
                val controls=t.row()
                controls.addView(t.goldButton("Сканировать · "+s.scanCost+" Э"){if(s.scan())update(page)else notice("Недостаточно энергии или активен бой")}.apply{isEnabled=!s.battle&&s.hp>0&&s.energy>=s.scanCost},LinearLayout.LayoutParams(0,t.dp(44),1f))
                controls.addView(t.button("Оборудование"){open("Сканеры")},LinearLayout.LayoutParams(0,t.dp(44),1f))
                controls.addView(t.button("Задания ИИ"){open("Бортовой ИИ")},LinearLayout.LayoutParams(0,t.dp(44),1f))
                body.addView(controls)
                val contacts=s.resourceContacts()
                val map=ResourceSurveyMap(t,s.pose,contacts,s.navigationContact?.id){id->
                    if(s.survey.select(s.sector,id)){update(page)}
                }
                body.addView(map,LinearLayout.LayoutParams(-1,t.dp(230)))
                body.addView(t.text("Карта X/Z · Y указан в карточке · золото: ресурсы по заданию ИИ",12f,t.muted))
                if(contacts.isEmpty())body.addView(t.text("Не исследовано. Запустите сканирование сектора.",14f,t.muted))
                else{
                    val nav=s.navigationContact
                    if(nav!=null){
                        val b=nav.bearing(s.pose)
                        val row=t.row()
                        row.addView(t.goldButton("Продолжить полёт · "+b.distance.toInt()+" м"){resumeFlight()},LinearLayout.LayoutParams(0,t.dp(44),1f))
                        row.addView(t.button("Снять маршрут"){s.survey.clearSelection(s.sector);update(page)},LinearLayout.LayoutParams(0,t.dp(44),1f))
                        body.addView(row)
                    }
                    contacts.forEachIndexed{index,contact->
                        val d=contact.deposit;val card=detailPanel()
                        val selected=s.navigationContact?.id==d.id
                        card.addView(t.text((if(contact.useful>0)"ПРИОРИТЕТ "+(index+1)+" · " else "")+d.name+(if(selected)" · МАРШРУТ" else ""),14f,if(contact.useful>0)t.gold else t.cyan,true))
                        card.addView(t.text("X "+d.x.toInt()+" · Y "+d.y.toInt()+" · Z "+d.z.toInt()+" · "+contact.distance.toInt()+" м",12f,t.white))
                        card.addView(t.text("Астероид · диаметр "+(d.radiusMetres*2).toInt()+" м · до поверхности "+d.surfaceDistance(s.pose).toInt()+" м",12f,t.muted))
                        card.addView(t.text(if(d.depleted)"Месторождение истощено" else if(d.readyForDrones(s.pose))"В зоне запуска · остановка подтверждена" else "Зона запуска: "+d.safetyRadius.toInt()+"–"+d.droneRange.toInt()+" м от центра · скорость до 10 м/с",12f,if(d.readyForDrones(s.pose))t.cyan else t.muted))
                        CargoItem.values().take(6).forEach{item->
                            val amount=d.remaining[item.ordinal]
                            if(amount>0){
                                val need=contact.need[item]?:0
                                val shown=s.survey.quantityText(s.sector,amount)
                                card.addView(t.text(item.label+" · "+shown+" т"+(if(need>0)" · нужно "+need+" т" else ""),12f,if(need>0)t.gold else t.muted))
                            }
                        }
                        if(contact.useful>0&&contact.deliverable==0)card.addView(t.text("Нет свободной вместимости для нужного сырья",12f,t.gold))
                        t.addButton(card,if(selected)"Маршрут выбран" else "Проложить маршрут"){if(s.survey.select(s.sector,d.id))update(page)}
                        body.addView(card)
                    }
                }
                body.addView(t.text("Астероиды видимы в полёте. Защитное торможение предотвращает пересечение корпуса. Добывающие дроны подключаются следующим этапом.",12f,t.muted))
            }
            "Карта"->{
                section(body,"НАВИГАЦИОННАЯ СЕТЬ","Карта секторов · тестовая схема")
                val split=t.row().apply{gravity=android.view.Gravity.TOP}
                val mapPanel=detailPanel()
                var selected=s.sector
                val details=detailPanel()
                val current=t.text("",12f,t.muted,true)
                val destination=t.text("",18f,t.cyan,true)
                val status=t.text("",13f,t.muted)
                val confirm=t.goldButton("Выбрать сектор"){}
                details.addView(t.text("НАВИГАЦИЯ",11f,t.gold,true))
                details.addView(current);details.addView(destination);details.addView(status)
                details.addView(t.text("Переход между секторами пока тестовый. Внутри сектора доступны реальные координаты.",12f,t.muted))
                t.addButton(details,"Карта месторождений"){open("Сканер")}
                details.addView(confirm,LinearLayout.LayoutParams(-1,t.dp(44)))
                fun refreshSelection(){
                    current.text="Текущий: "+s.sector
                    destination.text=selected
                    status.text=if(selected==s.sector)"● Текущий сектор" else "○ Выбран для перехода"
                    confirm.isEnabled=selected!=s.sector&&!s.battle
                }
                val map=SectorMap(t,selected){n->selected=n;refreshSelection()}
                mapPanel.addView(map.build(),LinearLayout.LayoutParams(-1,0,1f))
                mapPanel.addView(t.text("● Выбранный сектор   ○ Доступный сектор",11f,t.muted))
                split.addView(mapPanel,LinearLayout.LayoutParams(0,-1,3f).apply{rightMargin=t.dp(6)})
                val detailScroll=ScrollView(t.c).apply{isFillViewport=true;addView(details,FrameLayout.LayoutParams(-1,-2))}
                split.addView(detailScroll,LinearLayout.LayoutParams(0,-1,2f))
                body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
                confirm.setOnClickListener{
                    if(s.changeSector(selected)){changed();refreshSelection()}
                }
                refreshSelection()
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
        return frame
    }
}
