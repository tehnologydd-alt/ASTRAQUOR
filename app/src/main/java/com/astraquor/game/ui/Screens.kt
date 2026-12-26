package com.astraquor.game.ui

import android.view.View
import android.widget.*
import com.astraquor.game.model.*
import com.astraquor.game.render.CivilianFleet
import com.astraquor.game.render.VektarStations
import com.astraquor.game.render.SiranStations
import com.astraquor.game.render.EliorStations
import com.astraquor.game.render.TargonStations
import com.astraquor.game.render.StationPortLayout

private class MissileCardArt(t:Theme,private val kind:Int):android.view.View(t.c){
    private val p=android.graphics.Paint(3)
    override fun onDraw(c:android.graphics.Canvas){
        super.onDraw(c)
        val scale=minOf(width/160f,height/90f)
        c.save();c.translate(width/2f,height/2f);c.scale(scale,scale);c.rotate(-23f)
        val colors=intArrayOf(0xff55dcff.toInt(),0xffffb44b.toInt(),0xffff623d.toInt(),0xffc77aff.toInt(),0xff7affdf.toInt())
        val h=floatArrayOf(8f,12f,20f,14f,18f)[kind]
        val length=floatArrayOf(64f,70f,65f,62f,54f)[kind]
        fun shape(color:Int,vararg a:Float){p.color=color;val path=android.graphics.Path();path.moveTo(a[0],a[1]);for(i in 2 until a.size step 2)path.lineTo(a[i],a[i+1]);path.close();c.drawPath(path,p)}
        shape(0xff435768.toInt(),-length,-h,-length-5,-h-13,-length+23,-h,-length+23,h,-length-5,h+13,-length,h)
        shape(0xff8495a3.toInt(),-length,-h,length-22,-h,length,0f,length-22,h,-length,h)
        shape(0xffbac6cf.toInt(),-length,-h,length-22,-h,length,0f,-length,0f)
        shape(colors[kind],length-22,-h,length,0f,length-22,h)
        p.color=colors[kind];c.drawRect(-24f,-h,-16f,h,p)
        if(kind>=3){c.drawRect(0f,-h+3,22f,h-3,p);p.color=0xff344858.toInt();for(x in 4..20 step 8)c.drawRect(x.toFloat(),-h+3,x+3f,h-3,p)}
        if(kind==2){p.color=0xff526472.toInt();c.drawRect(-10f,-h-3,26f,-h+4,p);c.drawRect(-10f,h-4,26f,h+3,p)}
        c.restore()
    }
}
private class TabletGlyph(private val kind:String,private val color:Int):android.graphics.drawable.Drawable(){
    private val p=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{style=android.graphics.Paint.Style.STROKE;strokeWidth=1.5f;strokeCap=android.graphics.Paint.Cap.ROUND;strokeJoin=android.graphics.Paint.Join.ROUND}
    override fun draw(c:android.graphics.Canvas){
        c.save();c.translate(bounds.left.toFloat(),bounds.top.toFloat());c.scale(bounds.width()/24f,bounds.height()/24f);p.color=color
        fun line(vararg v:Float){val path=android.graphics.Path();path.moveTo(v[0],v[1]);for(i in 2 until v.size step 2)path.lineTo(v[i],v[i+1]);c.drawPath(path,p)}
        fun circle(x:Float,y:Float,r:Float){c.drawCircle(x,y,r,p)}
        fun rect(x:Float,y:Float,r:Float,d:Float){c.drawRect(x,y,r,d,p)}
        when(kind){
            "Ангар"-> {line(3f,12f,12f,3f,21f,12f,21f,21f,3f,21f,3f,12f);rect(9f,13f,15f,21f)}
            "Вооружение"->{circle(12f,12f,7f);line(12f,2f,12f,8f);line(12f,16f,12f,22f);line(2f,12f,8f,12f);line(16f,12f,22f,12f)}
            "Генераторы щитов"->line(12f,3f,21f,6f,20f,14f,16f,19f,12f,22f,8f,19f,4f,14f,3f,6f,12f,3f)
            "Двигатели"->{line(8f,3f,16f,3f,19f,15f,5f,15f,8f,3f);line(8f,18f,8f,21f);line(12f,18f,12f,23f);line(16f,18f,16f,21f)}
            "Дроны"->{rect(9f,9f,15f,15f);for(x in listOf(5f,19f))for(y in listOf(5f,19f)){circle(x,y,3f);line(x,y,12f,12f)}}
            "Ангарные отсеки"->line(12f,2f,15f,10f,22f,17f,15f,16f,15f,21f,12f,19f,9f,21f,9f,16f,2f,17f,9f,10f,12f,2f)
            "Бортовой ИИ"->{line(3f,21f,3f,11f,9f,15f,9f,10f,15f,14f,15f,4f,20f,4f,21f,21f,3f,21f);line(7f,18f,9f,18f);line(13f,18f,15f,18f)}
            "Экипаж"->{circle(12f,7f,4f);line(4f,21f,4f,17f,8f,13f,16f,13f,20f,17f,20f,21f,4f,21f)}
            "Журнал"->{rect(5f,3f,20f,21f);line(8f,3f,8f,21f);line(11f,8f,17f,8f);line(11f,12f,17f,12f);line(11f,16f,17f,16f)}
            "Фракции"->{circle(12f,5f,3f);circle(5f,18f,3f);circle(19f,18f,3f);line(10f,8f,6f,15f);line(14f,8f,18f,15f);line(8f,18f,16f,18f)}
            "Карта"->{line(3f,5f,9f,3f,15f,6f,21f,4f,21f,19f,15f,21f,9f,18f,3f,20f,3f,5f);line(9f,3f,9f,18f);line(15f,6f,15f,21f)}
            "Сканер"->{circle(12f,12f,9f);circle(12f,12f,5f);line(12f,12f,19f,5f)}
            "Задания"->{rect(5f,5f,19f,22f);rect(9f,2f,15f,7f);line(8f,14f,11f,17f,16f,11f)}
            "Грузовой трюм"->{line(12f,2f,21f,7f,21f,17f,12f,22f,3f,17f,3f,7f,12f,2f);line(3f,7f,12f,12f,21f,7f);line(12f,12f,12f,22f)}
            "Сохранить"->{rect(3f,3f,21f,21f);rect(7f,3f,17f,10f);rect(7f,14f,17f,21f)}
            "Полёт"->line(12f,3f,21f,19f,12f,15f,3f,19f,12f,3f)
            else->{circle(12f,12f,7f);circle(12f,12f,3f);for(i in 0..7){c.save();c.rotate(i*45f,12f,12f);line(12f,2f,12f,5f);c.restore()}}
        };c.restore()
    }
    override fun setAlpha(alpha:Int){p.alpha=alpha}
    override fun setColorFilter(filter:android.graphics.ColorFilter?){p.colorFilter=filter}
    override fun getOpacity()=android.graphics.PixelFormat.TRANSLUCENT
}
private fun tabletButton(t:Theme,label:String,selected:Boolean=false,run:()->Unit)=t.button(label,run).apply{
    background=t.buttonSurface(t.orange,selected)
    setTextColor(android.content.res.ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled),intArrayOf()),intArrayOf(t.muted,if(selected)t.orange else t.white)))
    textSize=10f
}
private class TabletNav(private val t:Theme,private val open:(String)->Unit,private val page:String){
    private val left=listOf("Корабль" to "Ангар","Вооружение" to "Вооружение","Защита" to "Генераторы щитов","Двигатели" to "Двигатели","Журнал" to "Журнал")
    private val right=listOf("Дроны" to "Дроны","Авиация" to "Ангарные отсеки","Производство" to "Бортовой ИИ","Экипаж" to "Экипаж","Фракции" to "Фракции")
    private val lower=listOf("Карта" to "Карта","Сканер" to "Сканер","Задания" to "Задания","Трюм" to "Грузовой трюм","Настройки" to "Настройки")
    private val groups=listOf(listOf("Ангар","Модули","Улучшения","Реакторы","Инвентарь"),listOf("Вооружение","Ракеты"),listOf("Генераторы щитов","Бронепластины"),listOf("Двигатели"),listOf("Журнал"),listOf("Дроны"),listOf("Ангарные отсеки"),listOf("Бортовой ИИ","Производственные линии"),listOf("Экипаж"),listOf("Фракции"),listOf("Карта"),listOf("Сканер","Сканеры"),listOf("Задания"),listOf("Грузовой трюм","Склад"),listOf("Настройки","Полигон"))
    private val all=left+right+lower
    private val active=groups.indexOfFirst{page in it}
    fun action(label:String,dest:String,run:()->Unit)=t.button(label,run).apply{
        val selected=all.getOrNull(active)?.second==dest
        background=if(selected)t.activePanel() else t.panel()
        if(selected)setTextColor(t.orange)
        val icon=TabletGlyph(dest,t.orange);icon.setBounds(0,0,t.dp(17),t.dp(17))
        setCompoundDrawables(icon,null,null,null);compoundDrawablePadding=t.dp(3)
        textSize=10f;maxLines=1;setSingleLine(true)
    }
    private fun card(label:String,dest:String)=action(label,dest){if(page!=dest)open(dest)}
    fun side(isLeft:Boolean)=t.column().apply{
        gravity=android.view.Gravity.TOP
        (if(isLeft)this@TabletNav.left else this@TabletNav.right).forEach{(label,dest)->addView(card(label,dest),LinearLayout.LayoutParams(-1,0,1f).apply{setMargins(t.dp(1),t.dp(2),t.dp(1),t.dp(2))})}
    }
    fun bottom()=t.row().apply{
        lower.forEach{(label,dest)->addView(card(label,dest),LinearLayout.LayoutParams(0,t.compactHeight(40,34),1f).apply{setMargins(t.dp(2),t.dp(2),t.dp(2),0)})}
    }
    fun subnav():LinearLayout?{
        val group=groups.getOrNull(active)?:return null
        if(group.size<2)return null
        return t.row().apply{group.forEach{dest->addView(tabletButton(t,if(dest=="Вооружение")"Турели" else dest,dest==page){if(dest!=page)open(dest)}.apply{textSize=9f;maxLines=1},LinearLayout.LayoutParams(0,t.compactHeight(24,21),1f).apply{setMargins(t.dp(2),0,t.dp(2),t.dp(2))})}}
    }
}

class Screens(private val t:Theme,private val s:GameState,private val open:(String)->Unit,private val close:()->Unit,private val changed:()->Unit,private val resumeFlight:()->Unit,private val saveGame:()->Boolean,private val hasSave:()->Boolean,private val hasCheckpoint:()->Boolean,private val loadCheckpoint:()->Unit,private val toggleTest:()->Unit,private val testMode:Boolean,private val inspectMapContact:(Int)->Unit={},private val inspectTestAnomaly:(ResearchSite)->Unit={},private val inspectTestStation:(Int)->Unit={},private val audio:com.astraquor.game.audio.AudioManager?=null){
    private var crewChoice=0
    private var shopTab=0
    private var marketCategory="Вооружение"
    private var marketSelection=""
    private var marketFilter=0
    private var weaponChoice=0
    private var cargoTab=0
    private val equipmentChoice=mutableMapOf<String,Int>()
    private var productionChoice=0
    private var productionFilter=0
    private var journalTab="Все"
    private var moduleTab=0
    private var selectedModule=0
    private var selectedMount=0
    private var hangarDeck=0
    private var hangarCraft=1
    private var anomalyTestTab=0
    private var factionTab=0
    private var stationChoice=0
    private var stationRace=0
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
    private fun missionSpeaker(body:LinearLayout,node:StoryCampaign.Node){
        val speaker=node.speaker
        val asset=when(speaker){
            "Командир разведчика"->"mission_portraits/scout_${s.storyCampaign.scoutFaction}.webp"
            "Командир перехватчиков"->"mission_portraits/interceptor_${s.storyCampaign.interceptorFaction}.webp"
            "Командир конвоя"->"mission_portraits/representative_0.webp"
            "Командир охраны"->"mission_portraits/interceptor_1.webp"
            "Представитель фракции"->"mission_portraits/representative_1.webp"
            else->CrewMember.values().firstOrNull{it.fullName.equals(speaker,true)|| (it==CrewMember.ASTRA&&speaker.equals("АСТРА",true))}?.let{"crew/${it.name.lowercase()}.webp"}
        }
        val bitmap=asset?.let{runCatching{t.c.assets.open("art/"+it).use{stream->android.graphics.BitmapFactory.decodeStream(stream)}}.getOrNull()}
        val row=t.row()
        if(bitmap!=null)row.addView(ImageView(t.c).apply{setImageBitmap(bitmap);scaleType=ImageView.ScaleType.FIT_CENTER;contentDescription=speaker},LinearLayout.LayoutParams(t.dp(100),t.dp(100)))
        val words=t.column()
        words.addView(t.text(speaker,16f,t.cyan,true))
        words.addView(t.text(node.text,13f,t.white))
        row.addView(words,LinearLayout.LayoutParams(0,-2,1f).apply{leftMargin=t.dp(6)})
        body.addView(row)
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
    /** Hull catalogue: capacities and slots, not a particular serial's
     * installed equipment. The fleet trial can display actual sample fits. */
    private fun fleetSpecifications(parent:LinearLayout,bp:FleetBlueprint,color:Int){
        fun row(label:String,value:String){
            val line=t.row()
            line.addView(t.text(label,11f,t.muted),LinearLayout.LayoutParams(0,-2,1f))
            line.addView(t.text(value,11f,t.white,true).apply{gravity=android.view.Gravity.END},
                LinearLayout.LayoutParams(0,-2,1f))
            parent.addView(line)
        }
        row("Габариты (Д × Ш × В)","${bp.length} × ${bp.beam} × ${bp.height} м")
        row("Стыковка",bp.size.berthLabel)
        row("Маршевая скорость","${bp.cruiseSpeed} м/с")
        parent.addView(t.text(bp.role,11f,t.white))
        val title=when{
            bp.key.mining->"Рудный трюм"
            bp.cargo.freight->"Грузовой трюм"
            bp.key.civilian->"Багаж (проект)"
            else->"Служебный трюм (проект)"
        }
        row(title,if(bp.cargo.massKg==0L)"Нет" else
            CargoHold.massText(bp.cargo.massKg)+" / "+CargoHold.volumeText(bp.cargo.volumeLitres))
        if(bp.miningHeads>0)row("Добывающие лазеры",bp.miningHeads.toString())
        if(bp.miningDrones>0){
            row("Добывающий ангар","${bp.miningDrones} мест")
            row("Дроны / загрузка","${bp.miningDrones} × ${MiningFleet.CAPACITY} т")
        }
        if(bp.passengers>0)row("Пассажирские места (проект)",bp.passengers.toString())
        if(bp.flightDeck)row("Палубный ангар","Объём уточняется")

        parent.addView(t.text("ВООРУЖЕНИЕ",11f,color,true))
        row("Креплений турелей",bp.turretSlots.size.toString())
        if(bp.turretSlots.isNotEmpty()){
            row("Крепления S / M / L",MountClass.values().joinToString(" / "){bp.turrets(it).toString()})
            row("Верх / низ","${bp.upperTurrets} / ${bp.lowerTurrets}")
            val types=bp.turretSlots.groupingBy{it.standard}.eachCount()
            parent.addView(t.text(types.entries.joinToString(" · "){"${it.key.label} ×${it.value}"},10.5f,t.muted))
        }
        row("Ракетные шахты",bp.missileCells.toString())
        parent.addView(t.text("СЛОТЫ СИСТЕМ · ${bp.size.name}",11f,color,true))
        // Keep the internal map compact, two categories per row, while
        // leaving the outer page scrollable for small landscape displays.
        row("Щит / реактор","${bp.slots(FleetSystem.SHIELD)} / ${bp.slots(FleetSystem.REACTOR)}")
        row("Двигатель / броня","${bp.slots(FleetSystem.DRIVE)} / ${bp.slots(FleetSystem.ARMOR)}")
        row("Сканер / резерв сервиса","${bp.slots(FleetSystem.SCANNER)} / ${bp.slots(FleetSystem.SERVICE)}")
        row("Маршевые сопла",bp.nozzles.toString())
        parent.addView(t.text("NPC: индивидуальная комплектация по классу креплений. Пример — в полигоне.",10.5f,t.muted))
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
            val name=t.row().apply{gravity=android.view.Gravity.CENTER_VERTICAL};name.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(t.dp(26),t.dp(26)));name.addView(t.text(item.label,11f,t.white),LinearLayout.LayoutParams(0,-2,1f))
            r.addView(name,LinearLayout.LayoutParams(0,-2,2.1f))
            cell(r,qty.toString()+" "+item.unit,.85f)
            cell(r,if(warehouse)s.warehouse[i].toString()+" "+item.unit else CargoHold.volumeText(item.litres.toLong()*qty),.9f)
            if(warehouse){
                val actions=t.row();val batch=item.tradeBatch
                val out=t.button("−"+batch){if(s.transfer(i,true))update(page)}.apply{isEnabled=!s.battle&&qty>=batch&&M7Workshop.canStore(item,batch,s.warehouse);textSize=10f}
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
    /** Shared equipment browser. Only one preview and one detail panel are alive. */
    private fun <T> equipment(body:LinearLayout,page:String,types:List<T>,installed:Int,level:Int,
        label:(T)->String,price:(T)->Int,stock:(T)->Int,art:(T)->View,description:(T)->String,
        live:String,upgradeLabel:String,upgrade:()->Boolean,buy:(T)->Boolean,sell:(T)->Boolean,equip:(T)->Boolean){
        val index=equipmentChoice[page]?.coerceIn(types.indices)?:installed
        val item=types[index]
        val status=detailPanel()
        val line=t.row()
        line.addView(t.text("УСТАНОВЛЕН · "+label(types[installed]),12f,t.orange,true),LinearLayout.LayoutParams(0,-2,1f))
        line.addView(t.text("Ур. "+level.coerceIn(0,10)+"/10",10f,t.gold,true))
        status.addView(line)
        status.addView(t.text(live,11f,t.white))
        body.addView(status)
        val split=t.row().apply{gravity=android.view.Gravity.TOP}
        val list=detailPanel()
        list.addView(t.text("МОДЕЛИ",10f,t.orange,true))
        types.forEachIndexed{i,type->
            val card=t.row().apply{background=if(i==index)t.activePanel() else t.panel();setPadding(t.dp(2),0,t.dp(2),0)}
            card.addView(art(type),LinearLayout.LayoutParams(t.dp(45),t.compactHeight(31,26)))
            val labels=t.column()
            labels.addView(t.text(label(type),11f,if(i==index)t.orange else t.white,true))
            labels.addView(t.text(if(i==installed)"Установлен" else if(price(type)==0)"Штатный" else price(type).toString()+" кр. · запас "+stock(type),9f,t.muted))
            card.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
            card.setOnClickListener{equipmentChoice[page]=i;open(page)}
            list.addView(card,LinearLayout.LayoutParams(-1,t.compactHeight(43,35)).apply{bottomMargin=t.dp(2)})
        }
        val ls=ScrollView(t.c).apply{addView(list)}
        split.addView(ls,LinearLayout.LayoutParams(0,-1,1f).apply{rightMargin=t.dp(3)})
        val details=detailPanel()
        details.addView(t.text(label(item)+(if(index==installed)" · УСТАНОВЛЕН" else ""),13f,t.orange,true))
        val center=t.row().apply{gravity=android.view.Gravity.TOP}
        center.addView(art(item),LinearLayout.LayoutParams(0,t.compactHeight(110,78),1f))
        val text=t.column();text.addView(t.text(description(item),11f,t.white))
        text.addView(t.text("Цена "+price(item)+" кр. · запас "+stock(item),10f,t.gold,true))
        center.addView(text,LinearLayout.LayoutParams(0,-2,1.2f));details.addView(center)
        val spacer=View(t.c);details.addView(spacer,LinearLayout.LayoutParams(-1,0,1f))
        val actions=t.row()
        if(price(item)>0){
            val b=t.goldButton("Купить"){if(buy(item))update(page)else notice("Покупка недоступна")}.apply{isEnabled=s.credits>=price(item)}
            val sellButton=t.button("Продать"){if(sell(item))update(page)else notice("Продажа недоступна")}.apply{isEnabled=stock(item)>0}
            listOf(b,sellButton).forEach{actions.addView(it,LinearLayout.LayoutParams(0,t.compactHeight(34,29),1f))}
        }
        val mount=t.button(if(index==installed)"Установлен" else "Установить"){if(equip(item))update(page)else notice("Установка недоступна")}.apply{isEnabled=!s.battle&&index!=installed&&(price(item)==0||stock(item)>0)}
        actions.addView(mount,LinearLayout.LayoutParams(0,t.compactHeight(34,29),1f));details.addView(actions)
        details.addView(t.goldButton(upgradeLabel+" · 500 кр."){if(upgrade())update(page)}.apply{isEnabled=!s.battle&&installed!=0&&level<10&&s.credits>=500},LinearLayout.LayoutParams(-1,t.compactHeight(33,28)))
        split.addView(details,LinearLayout.LayoutParams(0,-1,1.5f))
        body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
    }
    /** Fixed landscape workspace: only the ore list scrolls, never the map or actions. */
    private fun scannerWorkspace(body:LinearLayout,page:String){
        val contacts=s.resourceContacts()
        var candidate=s.navigationContact?.id
        val compact=t.c.resources.configuration.screenHeightDp<420
        val buttonH=t.dp(if(compact)25 else 32)
        section(body,"РАЗВЕДКА СЕКТОРА",s.sector+" · "+s.scanner.label)
        val controls=t.row()
        controls.addView(t.goldButton("Сканировать · "+s.scanCost+" Э"){if(s.scan())update(page)else notice("Недостаточно энергии или активен бой")}.apply{textSize=11f;maxLines=1;isEnabled=!s.battle&&s.hp>0&&s.energy>=s.scanCost},LinearLayout.LayoutParams(0,buttonH,1.3f))
        controls.addView(t.button("Оборудование"){open("Сканеры")}.apply{textSize=10f;maxLines=1},LinearLayout.LayoutParams(0,buttonH,1f))
        controls.addView(t.button("Задания ИИ"){open("Бортовой ИИ")}.apply{textSize=10f;maxLines=1},LinearLayout.LayoutParams(0,buttonH,1f))
        controls.addView(t.button("Архив · "+s.research.entries.size){ResearchArchiveView.show(t,s,changed)}.apply{textSize=10f;maxLines=1},LinearLayout.LayoutParams(0,buttonH,1f))
        body.addView(controls)
        lateinit var renderDetails:()->Unit
        val map=ResourceSurveyMap(t,s.pose,contacts,s.navigationContact?.id){id->
            candidate=id
            if(id==null&&s.clearResourceSelection())changed()
            renderDetails()
        }
        val scale=t.row()
        fun scaleButton(label:String,weight:Float=1f,action:()->Unit):Button{
            val b=t.button(label,action).apply{textSize=10f;maxLines=1}
            scale.addView(b,LinearLayout.LayoutParams(0,buttonH,weight).apply{setMargins(t.dp(1),t.dp(1),t.dp(1),t.dp(1))})
            return b
        }
        val footer=t.text("",9f,t.muted).apply{maxLines=1}
        fun legend(){footer.text="± "+map.scaleText()+" · "+s.sector+"  |  Оранжевый: по плану ИИ · бирюзовый: прочие · серый: истощён"}
        scaleButton("−"){map.zoom(false);legend()}
        scaleButton("+"){map.zoom(true);legend()}
        val focus=scaleButton("Сектор",1.5f){map.toggleFocus();legend()}
        focus.setOnClickListener{map.toggleFocus();focus.text=if(map.sectorFocus)"Сектор" else "М7";legend()}
        scaleButton("Автомасштаб",1.5f){map.resetZoom();legend()}
        body.addView(scale)
        val split=t.row().apply{gravity=android.view.Gravity.TOP}
        split.addView(map,LinearLayout.LayoutParams(0,-1,1.45f).apply{rightMargin=t.dp(4)})
        val detail=detailPanel().apply{background=FlightChrome(0xff08131d.toInt(),t.orange,t.dp(8).toFloat(),true)}
        detail.addView(t.text("ВЫБРАННАЯ ЦЕЛЬ",11f,t.orange,true))
        val identity=t.row().apply{gravity=android.view.Gravity.CENTER_VERTICAL}
        val glyph=FrameLayout(t.c)
        identity.addView(glyph,LinearLayout.LayoutParams(t.dp(if(compact)35 else 48),t.dp(if(compact)35 else 48)))
        val labels=t.column()
        val name=t.text("",14f,t.gold,true);val distance=t.text("",10f,t.white);val bearing=t.text("",9f,t.muted)
        labels.addView(name);labels.addView(distance);labels.addView(bearing)
        identity.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
        detail.addView(identity)
        val ore=t.column()
        val scroll=ScrollView(t.c).apply{addView(ore);isFillViewport=false}
        detail.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        val pick=t.goldButton("Выбрать цель ▾"){}.apply{textSize=10f;maxLines=1}
        pick.setOnClickListener{
            val choices=contacts.map{c->NeonPopup.Entry(c.deposit.name+" · "+(c.distance/1000).toInt()+" км",""){candidate=c.deposit.id;renderDetails()}}.toMutableList()
            if(candidate!=null||s.navigationContact!=null)choices.add(0,NeonPopup.Entry("Снять цель",""){candidate=null;if(s.clearResourceSelection())changed();renderDetails()})
            if(choices.isNotEmpty())NeonPopup.show(t,pick,"МЕСТОРОЖДЕНИЯ",choices,2)
        }
        detail.addView(pick,LinearLayout.LayoutParams(-1,buttonH))
        val route=t.button("Проложить маршрут"){}.apply{textSize=10f;maxLines=1}
        val auto=t.button("Автопилот"){}.apply{textSize=10f;maxLines=1}
        route.setOnClickListener{
            val id=candidate
            if(id!=null){
                if(s.navigationContact?.id==id){candidate=null;if(s.clearResourceSelection())changed();renderDetails()}
                else if(s.markResourceTarget(id)){changed();renderDetails()}
            }
        }
        auto.setOnClickListener{
            if(s.mining.active){s.mining.recall();changed();resumeFlight()}
            else if(s.autopilot.active){s.cancelAutopilot();changed();renderDetails()}
            else if(s.canLaunchDrones){if(s.toggleMining()){changed();resumeFlight()}}
            else if(s.startAutopilot()){changed();resumeFlight()}
        }
        detail.addView(route,LinearLayout.LayoutParams(-1,buttonH))
        val actionRow=t.row()
        actionRow.addView(auto,LinearLayout.LayoutParams(0,buttonH,1.2f))
        actionRow.addView(t.button("В полёт"){resumeFlight()}.apply{textSize=10f;maxLines=1},LinearLayout.LayoutParams(0,buttonH,1f))
        detail.addView(actionRow)
        split.addView(detail,LinearLayout.LayoutParams(0,-1,1f))
        body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
        body.addView(footer,LinearLayout.LayoutParams(-1,t.dp(15)))
        renderDetails={
            val contact=contacts.firstOrNull{it.deposit.id==candidate}
            val d=contact?.deposit
            val selected=d!=null&&s.navigationContact?.id==d.id
            map.update(s.pose,contacts,s.navigationContact?.id);map.preview(candidate)
            glyph.removeAllViews();ore.removeAllViews()
            if(d==null){
                name.text=if(contacts.isEmpty())"Нет контактов" else "Цель не выбрана"
                distance.text=if(contacts.isEmpty())"Запустите сканирование" else "Выберите месторождение на карте";bearing.text=""
            }else{
                val primary=CargoItem.values()[d.mineralType]
                glyph.addView(MaterialGlyph(t,primary),FrameLayout.LayoutParams(-1,-1))
                val b=d.bearing(s.pose)
                name.text=d.name+(if(selected)" · МАРШРУТ" else "")
                distance.text="Расстояние: "+java.lang.String.format(java.util.Locale.ROOT,"%.2f км",b.distance/1000)
                bearing.text="Курс "+b.yaw.toInt()+"° · тангаж "+b.pitch.toInt()+"° · Y "+d.y.toInt()+" м"
                ore.addView(t.text(if(d.depleted)"Истощено" else if(d.readyForDrones(s.pose))"В зоне запуска дронов" else "Диаметр "+(d.radiusMetres*2).toInt()+" м",10f,t.cyan,true))
                CargoItem.values().take(6).filter{d.remaining[it.ordinal]>0}.forEach{item->
                    val row=t.row()
                    row.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(t.dp(18),t.dp(18)))
                    row.addView(t.text(item.label+" · "+s.survey.quantityText(s.sector,d.remaining[item.ordinal])+" т",10f,if((contact?.need?.get(item)?:0)>0)t.gold else t.white),LinearLayout.LayoutParams(0,-2,1f))
                    ore.addView(row)
                }
            }
            pick.isEnabled=contacts.isNotEmpty()
            route.text=if(selected)"Снять цель" else "Проложить маршрут"
            route.isEnabled=selected||d!=null&&!s.battle&&!s.mining.active&&!s.docking.locked
            auto.text=if(s.mining.active)"Отозвать дроны" else if(s.autopilot.active)"Отключить авто" else if(selected&&s.canLaunchDrones)"Выпустить дроны" else "Автопилот"
            auto.isEnabled=s.mining.active||s.autopilot.active||(selected&&(s.canLaunchDrones||s.canStartAutopilot))
            legend()
        }
        renderDetails()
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
        val prefs=t.c.getSharedPreferences("astraquor.interface",0)
        if(prefs.getBoolean("experimental",false)){
            val experimental=ExperimentalMenu(t,s,open,resumeFlight)
            if(page=="Титульный экран")return experimental.title(hasSave(),hasCheckpoint(),testMode,::startNew,loadCheckpoint,toggleTest)
            if(page=="Главное меню")return experimental.command(saveGame,testMode)
        }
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
        val tablet=if(prefs.getBoolean("experimental",false))TabletNav(t,open,page) else null
        if(tablet!=null){
            header.removeViewAt(0)
            header.addView(t.text(page.uppercase(),11f,t.orange,true),0,LinearLayout.LayoutParams(0,-2,1f))
            root.addView(FlightBrand(t),LinearLayout.LayoutParams(-1,t.dp(18)))
        }
        root.addView(header)
        val workspace=t.row().apply{gravity=android.view.Gravity.TOP}
        val rail=t.column().apply{background=t.panel();setPadding(t.dp(3),t.dp(3),t.dp(3),t.dp(3))}
        val navScroll=ScrollView(t.c).apply{addView(rail)}
        val sections=listOf("Главное меню" to "Командный центр","Ангар" to "Корабль","Модули" to "Модули","Вооружение" to "Вооружение","Бортовой ИИ" to "Производство","Грузовой трюм" to "Трюм","Склад" to "Склад","Магазин" to "Магазин","Фракции" to "Фракции","Карта" to "Карта","Сканер" to "Сканер","Инвентарь" to "Инвентарь","Экипаж" to "Экипаж","Задания" to "Задания","Журнал" to "Журнал","Настройки" to "Настройки")
        val scannerLayout=page=="Сканер"
        val visibleSections=if(scannerLayout)sections.take(11) else sections
        visibleSections.forEach{(n,label)->
            val button=if(scannerLayout)t.button(""){if(n!=page)open(n)}.apply{
                val icon=HudGlyph(t.navGlyph(n),t.orange,t.dp(18))
                icon.setBounds(0,0,t.dp(18),t.dp(18))
                setCompoundDrawables(null,icon,null,null);gravity=android.view.Gravity.CENTER
                setPadding(0,t.dp(2),0,0);contentDescription=label
            }else t.iconButton(label,t.navGlyph(n)){if(n!=page)open(n)}
            if(n==page){button.setTextColor(t.orange);button.background=t.buttonSurface(t.orange,true)}
            rail.addView(button,LinearLayout.LayoutParams(-1,if(scannerLayout)t.dp(((t.c.resources.configuration.screenHeightDp-53)/11-1).coerceIn(18,31)) else t.compactHeight(32,25)).apply{bottomMargin=t.dp(1)})
        }
        if(tablet!=null){workspace.addView(tablet.side(true),LinearLayout.LayoutParams(t.dp(116),-1))}else{
        workspace.addView(navScroll,LinearLayout.LayoutParams(t.dp(if(scannerLayout)36 else if(t.c.resources.configuration.screenWidthDp<760)104 else 128),-1))
        }
        trackScroll("navigation",navScroll)
        val body=t.column().apply{setPadding(t.dp(4),t.dp(2),t.dp(2),t.dp(3))}
        if(page in listOf("Модули","Улучшения","Карта","Ангар","Вооружение","Инвентарь","Склад","Грузовой трюм","Бортовой ИИ","Двигатели","Реакторы","Бронепластины","Генераторы щитов","Сканеры","Ракеты","Сканер")){
            workspace.addView(body,LinearLayout.LayoutParams(0,-1,1f))
        }else{
            val scroll=ScrollView(t.c).apply{isFillViewport=true;addView(body)}
            workspace.addView(scroll,LinearLayout.LayoutParams(0,-1,1f))
            trackScroll("page:"+page,scroll)
        }
        if(tablet!=null){workspace.addView(tablet.side(false),LinearLayout.LayoutParams(t.dp(116),-1));tablet.subnav()?.let{body.addView(it)}}
        root.addView(workspace,LinearLayout.LayoutParams(-1,0,1f))
        if(tablet!=null)root.addView(tablet.bottom())
        when(page){
            "Полигон"->{
                section(body,"ИСПЫТАТЕЛЬНЫЙ ПОЛИГОН",if(testMode)"Изолированное тестовое сохранение" else "Для испытаний откройте отдельный тестовый режим")
                if(!testMode){t.addButton(body,"Запустить тестовый режим",toggleTest)}
                else{
                    t.addButton(body,"ТЕСТ АНОМАЛИЙ · 30 ОБЪЕКТОВ"){open("Тест аномалий")}
                    t.addButton(body,"ТЕСТ СТАНЦИЙ ВЕКТАРОВ"){open("Тест станций Вектаров")}
                    t.addButton(body,"ТЕСТ СТАНЦИЙ СИРАНОВ"){open("Тест станций Сиранов")}
                    t.addButton(body,"ТЕСТ СТАНЦИЙ ЭЛИОРОВ"){open("Тест станций Элиоров")}
                    t.addButton(body,if(s.battle)"Продолжить тест боя" else "Начать тест боя"){if(!s.battle){s.repairForTest();s.beginBattle();changed()};resumeFlight()}
                    t.addButton(body,"Восстановить корабль"){if(s.repairForTest()){changed();notice("Восстановлено")}else notice("Сначала завершите бой")}
                    if(!s.battle)t.addButton(body,"Тест индивидуального оснащения NPC"){s.repairForTest();s.beginBattle(individual=true);changed();resumeFlight()}
                    if(!s.battle)t.addButton(body,"Тест ракет NPC"){s.repairForTest();s.beginBattle(missileTrial=true);s.combat.automatic=false;changed();resumeFlight()}
                    t.addButton(body,"Тест ремонта NPC"){
                        if(s.sector!="Альтаир-7")notice("Перейдите в Альтаир-7 для теста")
                        else {val n=s.altairWorld.testMaintenance();changed();resumeFlight();notice("Тест: повреждено кораблей "+n+" · Карта → Сервис NPC")}
                    }
                    t.addButton(body,"Тест флота Вектаров"){open("Тест флота")}
                    t.addButton(body,"Тест флота Сиранов"){open("Тест флота Сиранов")}
                    t.addButton(body,"Тест флота Таргонов"){open("Тест флота Таргонов")}
                    t.addButton(body,"Тест флота Элиоров"){open("Тест флота Элиоров")}
                    t.addButton(body,"Вернуться в основную игру",toggleTest)
                }
            }
            "Тест станций Вектаров","Тест станций Сиранов","Тест станций Элиоров"->{
                val siran=page=="Тест станций Сиранов"
                val elior=page=="Тест станций Элиоров"
                val stationSector=when{elior->OrionStations.SECTOR;siran->SiriusStations.SECTOR;else->VegaStations.SECTOR}
                val stations=when{elior->OrionStations.bodies;siran->SiriusStations.bodies;else->VegaStations.bodies}
                val purposes=when{elior->OrionStations.purposes;siran->SiriusStations.purposes;else->VegaStations.purposes}
                section(body,when{elior->"СТАНЦИИ ЭЛИОРОВ · ОРИОН";siran->"СТАНЦИИ СИРАНОВ · СИРИУС";else->"СТАНЦИИ ВЕКТАРОВ · ВЕГА"},"Осмотр в открытом космосе · отдельное тестовое сохранение")
                if(!testMode)t.addButton(body,"Запустить тестовый режим",toggleTest)
                else{
                    for((i,station) in stations.withIndex()){
                        line(body,station.name,purposes[i]+" · 6,5 км от границы",listOf("Осмотреть" to {
                            if(s.prepareStationTest(i,testMode,stationSector)){inspectTestStation(i);changed();resumeFlight()}
                            else notice("Завершите бой, расстыкуйтесь и верните аппараты в ангар")
                        }))
                    }
                    t.addButton(body,"Вернуться на полигон"){open("Полигон")}
                }
            }
            "Тест аномалий"->{
                section(body,"ТЕСТ АНОМАЛИЙ","Все 30 объектов · отдельное тестовое сохранение")
                if(!testMode)t.addButton(body,"Запустить тестовый режим",toggleTest)
                else{
                    val kinds=ResearchKind.values()
                    val labels=listOf("Чёрные дыры","Кротовые норы","Ионные","Реликвии")
                    tabs(body,labels,anomalyTestTab){anomalyTestTab=it;open(page)}
                    val kind=kinds[anomalyTestTab]
                    val sites=GalaxyCatalog.systems.flatMap{it.researchSites}.filter{it.kind==kind}.sortedBy{it.systemId}
                    body.addView(t.text(kind.title+" · "+sites.size+" объектов · кристаллы "+s.homeCampaign.progress+"/"+HomeCampaign.REQUIRED,13f,kind.colour,true))
                    body.addView(t.text("Выберите объект: корабль окажется напротив него на дистанции исследования. Повтор сбрасывает только выбранный кристалл и финальные разблокировки тестовой кампании.",10f,t.muted))
                    fun launch(site:ResearchSite,repeatStudy:Boolean){
                        if(s.prepareAnomalyTest(site,testMode,repeatStudy)){
                            inspectTestAnomaly(site);changed();resumeFlight()
                        }else notice("Завершите бой, расстыкуйтесь и верните аппараты в ангар")
                    }
                    for(site in sites){
                        val system=GalaxyCatalog.systems[site.systemId]
                        val studied=s.research.complete(site)
                        val distance=if(site.kind==ResearchKind.ION_STORM)"11,25 км" else "9 км"
                        val actions=mutableListOf<Pair<String,()->Unit>>("Перейти" to {launch(site,false)})
                        if(studied)actions.add("Повтор" to {launch(site,true)})
                        line(body,system.name+" · №"+s.homeCampaign.fragmentNumber(site),
                            distance+" · "+if(studied)"Изучено" else "Не исследовано",actions)
                    }
                    t.addButton(body,"Вернуться на полигон"){open("Полигон")}
                }
            }
            "Ангар"->{
                val split=t.row().apply{gravity=android.view.Gravity.TOP}
                val preview=detailPanel()
                preview.addView(t.text("ЛИЧНЫЙ КОРАБЛЬ · АРКОН-М7 · XL",14f,t.orange,true))
                preview.addView(ShipPreview(t,0,4,com.astraquor.game.render.ArkonM7.preview(s.turretSlots)),LinearLayout.LayoutParams(-1,0,1f))
                preview.addView(t.text("3D · вращение касанием · 950 × 320 × 180 м",10f,t.muted))
                val camera=t.row()
                smallAction(camera,"Мостик"){s.external=false;changed();resumeFlight()}
                smallAction(camera,"Внешний вид"){s.external=true;changed();resumeFlight()}
                preview.addView(camera)
                split.addView(preview,LinearLayout.LayoutParams(0,-1,1.45f).apply{rightMargin=t.dp(4)})
                val systems=detailPanel()
                systems.addView(t.text("АРКОН-М7 · УР. "+s.combatRating.level+"/100",14f,t.orange,true))
                statBar(systems,"Корпус",s.hp,24800,0xff4de7aa.toInt())
                statBar(systems,"Броня",s.armor,s.maxArmor,0xff96bfd6.toInt())
                statBar(systems,"Щит",s.shield,s.maxShield,t.shield)
                statBar(systems,"Энергия",s.energy,s.maxEnergy,t.gold)
                systems.addView(t.text("Доп. модули: "+s.installed.count{it}+" / "+Catalog.modules.size,10f,t.muted))
                val links=listOf("Палубная группа","Ангарные отсеки","Модули","Улучшения","Экипаж","Инвентарь","Грузовой трюм")
                links.chunked(2).forEach{group->val r=t.row();group.forEach{n->smallAction(r,n){open(n)}};systems.addView(r)}
                val repair=t.button("Восстановить · полигон"){if(s.repairForTest()){changed();update(page)}else notice("Сначала завершите бой")}
                systems.addView(repair,LinearLayout.LayoutParams(-1,t.compactHeight(32,26)))
                split.addView(systems,LinearLayout.LayoutParams(0,-1,1f))
                body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
            }
            "Ангарные отсеки"->{
                val bay=com.astraquor.game.render.CarrierHangar
                val scale=com.astraquor.game.render.ShipScale
                val craft=if(hangarCraft==0)com.astraquor.game.render.FighterGeometry.light else com.astraquor.game.render.FighterGeometry.heavy
                val dimensions=bay.physicalSize(craft)
                val metres=scale.sceneMetresPerUnit
                val capacity=bay.capacity(craft)
                section(body,"АВИАЦИОННЫЕ ОТСЕКИ М7","Два борта • две палубы на борт • 24 проектных места")
                tabs(body,listOf("L-F7 · 13 м","HF-7 · 25 м"),hangarCraft){hangarCraft=it;open(page)}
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
                if(prefs.getBoolean("experimental",false)){
                    fun surface(fill:Int=0xff142331.toInt())=t.panel(fill)
                    fun flat(label:String,active:Boolean=false,run:()->Unit)=tabletButton(t,label,active,run)

                    val workspace=t.row()
                    val rail=t.column()
                    val content=t.column()
                    workspace.addView(rail,LinearLayout.LayoutParams(0,-1,1f).apply{rightMargin=t.dp(4)})
                    workspace.addView(content,LinearLayout.LayoutParams(0,-1,4f))
                    body.addView(workspace,LinearLayout.LayoutParams(-1,0,1f))
                    var tab=0
                    var dossier=-1
                    fun render(){
                        rail.removeAllViews();content.removeAllViews()
                        Catalog.factions.take(4).forEachIndexed{i,f->
                            val card=t.column().apply{background=surface(if(i==racePreview)0xff30404e.toInt() else 0xff142331.toInt());setPadding(t.dp(3),t.dp(2),t.dp(3),t.dp(2));setOnClickListener{racePreview=i;dossier=-1;render()}}
                            card.addView(factionTitle(i,f.name,12f))
                            card.addView(portrait(i),LinearLayout.LayoutParams(-1,0,1f))
                            rail.addView(card,LinearLayout.LayoutParams(-1,0,1f).apply{bottomMargin=t.dp(3)})
                        }
                        val f=Catalog.factions[racePreview]
                        content.addView(factionTitle(racePreview,f.name.uppercase(),16f))
                        val tabs=t.row()
                        listOf("История","Военный флот","Гражданский","Станции").forEachIndexed{i,label->
                            tabs.addView(flat(label,i==tab){tab=i;dossier=-1;render()},LinearLayout.LayoutParams(0,t.compactHeight(32,25),1f))
                        }
                        content.addView(tabs)
                        if(tab==0){
                            val scroll=ScrollView(t.c);val info=t.column().apply{background=surface();setPadding(t.dp(6),t.dp(5),t.dp(6),t.dp(5))}
                            info.addView(t.text(f.epithet,15f,f.color,true));info.addView(t.text(f.history,13f,t.white))
                            info.addView(t.text("ОСОБЕННОСТИ",12f,t.orange,true))
                            f.traits.forEach{info.addView(t.text("• "+it,12f,t.white))}
                            info.addView(t.text("ИСТОРИЯ ВСЕЛЕННОЙ",12f,t.orange,true))
                            info.addView(t.text(Catalog.universeHistory,12f,t.white))
                            Catalog.universeTimeline.forEach{(date,event)->info.addView(t.text(date+" · "+event,11f,t.muted))}
                            scroll.addView(info);content.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
                        }else if(tab==1||tab==2){
                            val civilian=tab==2
                            fun model(i:Int)=if(civilian)ShipPreview(t,i,racePreview,CivilianFleet.preview(CivilianFleet.ships(racePreview)[i])) else ShipPreview(t,i,racePreview)
                            fun name(i:Int)=if(civilian)CivilianFleet.ships(racePreview)[i].name else f.classes[i]
                            if(dossier<0){
                                for(group in (0..5).chunked(3)){
                                    val row=t.row()
                                    group.forEach{i->
                                        val card=t.column().apply{background=surface();setPadding(t.dp(3),t.dp(2),t.dp(3),t.dp(2))}
                                        card.addView(model(i),LinearLayout.LayoutParams(-1,0,1f))
                                        card.addView(flat(name(i)){dossier=i;render()},LinearLayout.LayoutParams(-1,t.compactHeight(30,24)))
                                        row.addView(card,LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(t.dp(2),t.dp(2),t.dp(2),t.dp(2))})
                                    }
                                    content.addView(row,LinearLayout.LayoutParams(-1,0,1f))
                                }
                            }else{
                                val i=dossier
                                val row=t.row()
                                val art=t.column();art.addView(model(i),LinearLayout.LayoutParams(-1,0,1f))
                                art.addView(flat("‹ К каталогу"){dossier=-1;render()},LinearLayout.LayoutParams(-1,t.compactHeight(32,25)))
                                row.addView(art,LinearLayout.LayoutParams(0,-1,1.2f))
                                val info=t.column().apply{background=surface();setPadding(t.dp(5),t.dp(4),t.dp(5),t.dp(4))}
                                info.addView(t.text(name(i),15f,f.color,true))
                                val bp=FleetBlueprints.get(racePreview,civilian,i)
                                info.addView(t.text("Класс "+bp.size.name,12f,t.white,true))
                                fleetSpecifications(info,bp,f.color)
                                val scroll=ScrollView(t.c);scroll.addView(info)
                                row.addView(scroll,LinearLayout.LayoutParams(0,-1,1f))
                                content.addView(row,LinearLayout.LayoutParams(-1,0,1f))
                            }
                        }else{
                            if(racePreview !in 0..3){
                                content.addView(t.text("Каталог станций этой фракции пока не готов.",13f,t.muted))
                            }else{
                                val vektar=racePreview==0
                                val siran=racePreview==1
                                val elior=racePreview==3
                                val stationSector=when{elior->OrionStations.SECTOR;siran->SiriusStations.SECTOR;else->VegaStations.SECTOR}
                                val station=when{ elior->EliorStations.preview(stationChoice);siran->SiranStations.preview(stationChoice);vektar->VektarStations.preview(stationChoice);else->TargonStations.ships[stationChoice] }
                                val row=t.row()
                                val art=t.column()
                                art.addView(ShipPreview(t,stationChoice,racePreview,station,stationPreview=true),LinearLayout.LayoutParams(-1,0,1f))
                                val choices=t.row()
                                listOf("Верфь","Переработка","Торговля","Военная").forEachIndexed{i,n->choices.addView(flat(n,i==stationChoice){stationChoice=i;render()},LinearLayout.LayoutParams(0,t.compactHeight(32,25),1f))}
                                art.addView(choices);row.addView(art,LinearLayout.LayoutParams(0,-1,1.4f))
                                val info=t.column().apply{background=surface();setPadding(t.dp(5),t.dp(4),t.dp(5),t.dp(4))}
                                info.addView(t.text(station.name,15f,f.color,true))
                                if(vektar||siran||elior)info.addView(t.text("Сектор "+stationSector+" · орбитальная станция",11f,t.muted))
                                info.addView(t.text(listOf("Строительство и ремонт кораблей","Переработка сырья","Торговля ресурсами и оборудованием","Оборона системы")[stationChoice],12f,t.white))
                                val ports=when{ elior->EliorStations.ports(stationChoice);siran->SiranStations.ports(stationChoice);vektar->VektarStations.ports(stationChoice);else->StationPortLayout.ports(stationChoice) }
                                ShipSizeClass.values().forEach{size->info.addView(t.text(size.name+" · "+ports.count{it.size==size}+" мест",12f,t.white))}
                                if((vektar||siran||elior)&&testMode)info.addView(flat("Осмотреть в космосе"){if(s.prepareStationTest(stationChoice,testMode,stationSector)){inspectTestStation(stationChoice);changed();resumeFlight()}else notice("Сначала завершите активные операции")})
                                if(stationChoice==ShipyardProduction.STATION)info.addView(flat("Очередь строительства"){
                                    ShipyardView.show(t,info,s,sectorName=if(vektar||siran||elior)stationSector else "Альтаир-7",station=0)})
                                row.addView(info,LinearLayout.LayoutParams(0,-1,1f));content.addView(row,LinearLayout.LayoutParams(-1,0,1f))
                            }
                        }
                    }
                    render()
                }else{
                section(body,"РАСЫ ВСЕЛЕННОЙ ASTRAQUOR","Четыре цивилизации · 24 боевых + 24 гражданских корабля")
                tabs(body,listOf("Расы","Флот","История","Гражданский флот","Станции"),factionTab){if(it!=factionTab){factionTab=it;open(page)}}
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
                        detail.addView(t.text("ДИПЛОМАТИЧЕСКИЕ ОТНОШЕНИЯ",12f,f.color,true))
                        if(racePreview in 0..3)for(other in 0..3)if(other!=racePreview){
                            val relation=s.diplomacy.relation(racePreview,other)
                            val colour=when(relation){
                                FactionRelation.WAR->0xffff656c.toInt()
                                FactionRelation.ALLIANCE,FactionRelation.FRIENDLY->0xff56e0a1.toInt()
                                FactionRelation.TENSION->t.gold
                                else->t.muted
                            }
                            detail.addView(t.text(Catalog.factions[other].name+" · "+relation.label,12f,colour,true))
                            s.peaceTreaty(racePreview,other)?.let{treaty->
                                val result=if(treaty.winner<0)"Ничья" else if(treaty.winner==racePreview)"Победа" else "Поражение"
                                detail.addView(t.text("Последний мир: "+result+" · "+treaty.status,11f,t.muted))
                                if(treaty.total>0L){
                                    detail.addView(t.text("Выплачено: "+treaty.paid+" cr · Остаток: "+treaty.remaining+" cr экв.",11f,t.white))
                                    val lots=CargoItem.values().filter{treaty.goods[it.ordinal]>0}.joinToString(" · "){item->
                                        item.label+" "+treaty.received[item.ordinal]+"/"+treaty.goods[item.ordinal]+" "+item.unit
                                    }
                                    if(lots.isNotEmpty())detail.addView(t.text(lots,11f,t.muted))
                                    if(treaty.waived>0L)detail.addView(t.text("Списано по сроку: "+treaty.waived+" cr экв.",11f,t.muted))
                                }
                            }
                        }
                        detail.addView(t.text("КАЗНА И ТОРГОВЛЯ",12f,f.color,true))
                        detail.addView(t.text("Кредиты: "+s.factionTreasury(racePreview)+" cr · Резерв: "+s.factionTradeReserve(racePreview)+" cr",12f,t.white))
                        detail.addView(t.text("Оборот всей галактики: "+CargoHold.massText(s.factionTradeKg)+" · "+s.factionTradeCredits+" cr",11f,t.muted))
                        s.fleetCensus(racePreview)?.let{fleet->
                            detail.addView(t.text("ФЛОТ · В СТРОЮ / НАЗНАЧЕНО",12f,f.color,true))
                            if(!fleet.complete)detail.addView(t.text("Учёт систем ещё не завершён",11f,t.muted))
                            else{
                                detail.addView(t.text("Военные: "+fleet.pool(FleetRole.MILITARY).label+" · Боеготовы: "+fleet.ready+" · Патрули: "+fleet.activePatrols,11f,t.white))
                                detail.addView(t.text("Транспорт: "+fleet.pool(FleetRole.FREIGHT).label+" · Добыча: "+fleet.pool(FleetRole.MINING).label+" · Пассажирские: "+fleet.pool(FleetRole.PASSENGER).label,11f,t.white))
                                detail.addView(t.text("Логистика: "+fleet.logisticsPercent+"% · Запасы: "+fleet.industrialPercent+"%",11f,t.muted))
                            }
                        }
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
                        val bp=FleetBlueprints.get(racePreview,false,shipPreview)
                        detail.addView(t.text("Класс "+bp.size.name,13f,t.white,true))
                        fleetSpecifications(detail,bp,f.color)
                        detail.addView(t.goldButton("Личный корабль М7"){open("Ангар")},LinearLayout.LayoutParams(-1,t.dp(44)))
                        if(racePreview in 0..3)detail.addView(t.colorButton("▶ Тест флота",f.color){open(when(racePreview){1->"Тест флота Сиранов";2->"Тест флота Таргонов";3->"Тест флота Элиоров";else->"Тест флота"})},LinearLayout.LayoutParams(-1,t.dp(40)))
                        split.addView(detail,LinearLayout.LayoutParams(0,-2,2f));body.addView(split)
                    }
                    3->{
                        section(body,"ГРАЖДАНСКИЙ ФЛОТ","16 транспортных + 8 добывающих кораблей")
                        val raceRow=t.row()
                        Catalog.factions.take(4).forEachIndexed{i,f->
                            raceRow.addView(selectedButton(f.name,i==civilianRace,f.color){civilianRace=i;open(page)},LinearLayout.LayoutParams(0,t.dp(40),1f))
                        }
                        body.addView(raceRow)
                        val f=Catalog.factions[civilianRace]
                        val ship=CivilianFleet.ships(civilianRace)[civilianClass]
                        val split=t.row().apply{gravity=android.view.Gravity.TOP}
                        val left=detailPanel()
                        left.addView(ShipPreview(t,civilianClass,civilianRace,CivilianFleet.preview(ship)),LinearLayout.LayoutParams(-1,t.dp(176)))
                        left.addView(t.text("3D · вращайте модель касанием",11f,t.muted))
                        val classes=t.row()
                        for(i in 0..3){
                            classes.addView(selectedButton(CivilianFleet.label(i),i==civilianClass,f.color){civilianClass=i;open(page)},LinearLayout.LayoutParams(0,t.dp(40),1f))
                        }
                        left.addView(classes)
                        val mining=t.row()
                        for(i in CivilianFleet.MINER_T2..CivilianFleet.MINER_T3)
                            mining.addView(selectedButton(CivilianFleet.label(i),i==civilianClass,f.color){civilianClass=i;open(page)},LinearLayout.LayoutParams(0,t.dp(40),1f))
                        left.addView(mining)
                        split.addView(left,LinearLayout.LayoutParams(0,-2,3f).apply{rightMargin=t.dp(6)})
                        val detail=detailPanel()
                        detail.addView(factionTitle(civilianRace,f.name,16f))
                        detail.addView(t.text(ship.name,20f,f.color,true))
                        val bp=FleetBlueprints.get(civilianRace,true,civilianClass)
                        detail.addView(t.text("Класс "+bp.size.name,13f,t.white,true))
                        fleetSpecifications(detail,bp,f.color)
                        detail.addView(t.colorButton("▶ Полигон гражданского флота",f.color){open("Тест гражданского флота "+civilianRace)},LinearLayout.LayoutParams(-1,t.dp(42)))
                        split.addView(detail,LinearLayout.LayoutParams(0,-2,2f))
                        body.addView(split)
                    }
                    4->{
                        val race=stationRace
                        val vektar=race==0
                        val siran=race==1
                        val elior=race==3
                        val stationSector=when{elior->OrionStations.SECTOR;siran->SiriusStations.SECTOR;else->VegaStations.SECTOR}
                        val f=Catalog.factions[race]
                        val station=when{ elior->EliorStations.preview(stationChoice);siran->SiranStations.preview(stationChoice);vektar->VektarStations.preview(stationChoice);else->TargonStations.ships[stationChoice] }
                        val factions=t.row()
                        listOf(0,1,2,3).forEach{i->factions.addView(selectedButton(Catalog.factions[i].name,i==race,Catalog.factions[i].color){stationRace=i;open(page)},LinearLayout.LayoutParams(0,t.dp(40),1f))}
                        body.addView(factions)
                        val split=t.row().apply{gravity=android.view.Gravity.TOP}
                        val left=detailPanel()
                        left.addView(ShipPreview(t,stationChoice,race,station,stationPreview=true),LinearLayout.LayoutParams(-1,t.dp(176)))
                        left.addView(t.text("3D · вращайте модель касанием",11f,t.muted))
                        val choices=t.row()
                        listOf("Верфь","Переработка","Торговля","Военная база").forEachIndexed{i,n->choices.addView(selectedButton(n,i==stationChoice,f.color){stationChoice=i;open(page)}.apply{textSize=10f},LinearLayout.LayoutParams(0,t.dp(40),1f))}
                        left.addView(choices)
                        split.addView(left,LinearLayout.LayoutParams(0,-2,3f))
                        val detail=detailPanel()
                        detail.addView(factionTitle(race,f.name,16f))
                        detail.addView(t.text(station.name,18f,f.color,true))
                        detail.addView(t.text((if(vektar||siran||elior)stationSector else "Альтаир-7")+" · орбитальная станция",12f,t.white))
                        detail.addView(t.text(listOf("Строительство и ремонт кораблей","Переработка сырья и производство","Торговля ресурсами и оборудованием","Оборона системы и патрули")[stationChoice],12f,t.muted))
                        val ports=when{ elior->EliorStations.ports(stationChoice);siran->SiranStations.ports(stationChoice);vektar->VektarStations.ports(stationChoice);else->StationPortLayout.ports(stationChoice) }
                        detail.addView(t.text("Ангары S: "+ports.count{it.size==ShipSizeClass.S}+" · M: "+ports.count{it.size==ShipSizeClass.M},12f,t.white))
                        detail.addView(t.text("Доки L: "+ports.count{it.size==ShipSizeClass.L}+" · XL: "+ports.count{it.size==ShipSizeClass.XL},12f,t.white))
                        detail.addView(t.text(if(vektar||siran||elior)"Сквозные ангары · внешние доки" else "Стыковка XL · местные склады и ремонт",11f,t.muted))
                        if((vektar||siran||elior)&&testMode)t.addButton(detail,"Осмотреть в космосе"){if(s.prepareStationTest(stationChoice,testMode,stationSector)){inspectTestStation(stationChoice);changed();resumeFlight()}else notice("Сначала завершите активные операции")}
                        if(stationChoice==ShipyardProduction.STATION)t.addButton(detail,"Очередь строительства NPC"){
                            ShipyardView.show(t,detail,s,sectorName=if(vektar||siran||elior)stationSector else "Альтаир-7",station=0)}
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
            }
            "Вооружение"->{
                if(prefs.getBoolean("experimental",false)){
                    fun surface(fill:Int=0xff142331.toInt())=t.panel(fill)
                    fun flat(label:String,active:Boolean=false,run:()->Unit)=tabletButton(t,label,active,run)

                    val tabs=t.row()
                    listOf("Турели" to page,"Ракеты" to "Ракеты","Щиты" to "Генераторы щитов","Броня" to "Бронепластины","Энергия" to "Реакторы","Двигатели" to "Двигатели").forEach{(label,dest)->
                        tabs.addView(flat(label,dest==page){if(dest!=page)open(dest)},LinearLayout.LayoutParams(0,t.compactHeight(32,25),1f).apply{setMargins(t.dp(1),0,t.dp(1),t.dp(2))})
                    }
                    if(tablet==null)body.addView(tabs)
                    val content=t.column()
                    body.addView(content,LinearLayout.LayoutParams(-1,0,1f))
                    var comparing=false
                    fun render(){
                        content.removeAllViews()
                        val slot=selectedMount.coerceIn(0,WeaponLayout.classes.lastIndex)
                        val current=s.turretSlots[slot]
                        val types=TurretType.values().filter{WeaponLayout.compatible(slot,it)}.sortedBy{it.family.ordinal}
                        val choice=types[weaponChoice.coerceIn(0,types.lastIndex)]
                        fun stat(parent:LinearLayout,label:String,value:String){
                            val row=t.row();row.addView(t.text(label,11f,t.muted),LinearLayout.LayoutParams(0,-2,1f));row.addView(t.text(value,11f,t.white,true));parent.addView(row)
                        }
                        fun card(type:TurretType?,label:String):LinearLayout{
                            val panel=t.column().apply{background=surface();setPadding(t.dp(5),t.dp(4),t.dp(5),t.dp(4))}
                            panel.addView(t.text(label,11f,t.orange,true))
                            if(type==null){panel.addView(t.text("Свободное крепление",13f,t.muted));return panel}
                            panel.addView(ShipPreview(t,0,4,com.astraquor.game.render.ArkonM7.weaponPreview(type),staticImage=true),LinearLayout.LayoutParams(-1,0,1f))
                            panel.addView(t.text(type.label,13f,t.white,true))
                            val compatible=types
                            fun metric(name:String,value:Double,limit:Double,unit:String,color:Int,base:Double?,lowerBetter:Boolean=false){
                                val row=t.row()
                                row.addView(t.text(name,10f,t.muted),LinearLayout.LayoutParams(0,-2,1f))
                                val formatted=java.lang.String.format(java.util.Locale.ROOT,"%.1f",value).removeSuffix(".0")+unit
                                row.addView(t.text(formatted,10f,t.white,true))
                                if(base!=null&&base>0&&value!=base){
                                    val delta=((value/base-1)*100).toInt()
                                    val good=if(lowerBetter)value<base else value>base
                                    row.addView(t.text((if(delta>0)"+" else "")+delta+"%",9f,if(good)0xff54cba3.toInt() else 0xffff777b.toInt(),true))
                                }
                                panel.addView(row)
                                panel.addView(HudMeter(t,color,1000).apply{this.value=(value/limit.coerceAtLeast(0.001)*1000).toInt().coerceIn(0,1000)},LinearLayout.LayoutParams(-1,t.dp(4)))
                            }
                            val base=if(comparing&&label=="ДОСТУПНАЯ ЗАМЕНА")current else null
                            metric("Урон",type.damage.toDouble(),compatible.maxOf{it.damage.toDouble()},"",t.orange,base?.damage?.toDouble())
                            metric("Дальность",type.range.toDouble(),compatible.maxOf{it.range.toDouble()}," м",t.shield,base?.range?.toDouble())
                            metric("Цикл",type.interval.toDouble(),compatible.maxOf{it.interval.toDouble()}," с",0xff54cba3.toInt(),base?.interval?.toDouble(),true)
                            metric("Энергия",type.energy.toDouble(),compatible.maxOf{it.energy.toDouble()}," Э",0xffb99bef.toInt(),base?.energy?.toDouble(),true)
                            return panel
                        }
                        if(comparing){
                            val options=t.row()
                            types.forEachIndexed{i,type->options.addView(flat(type.family.label,choice==type){weaponChoice=i;render()},LinearLayout.LayoutParams(0,t.compactHeight(30,24),1f))}
                            content.addView(options)
                            val pair=t.row()
                            pair.addView(card(current,"УСТАНОВЛЕННАЯ"),LinearLayout.LayoutParams(0,-1,1f).apply{rightMargin=t.dp(3)})
                            val replacement=card(choice,"ДОСТУПНАЯ ЗАМЕНА")
                            replacement.addView(t.text("Запас: "+s.turretStock[choice.ordinal],11f,t.gold))
                            pair.addView(replacement,LinearLayout.LayoutParams(0,-1,1f))
                            content.addView(pair,LinearLayout.LayoutParams(-1,0,1f))
                            val actions=t.row()
                            actions.addView(flat("НАЗАД"){comparing=false;render()},LinearLayout.LayoutParams(0,t.compactHeight(32,26),1f))
                            actions.addView(flat("УСТАНОВИТЬ",true){if(s.equipTurret(slot,choice))update(page)}.apply{isEnabled=s.turretStock[choice.ordinal]>0&&current!=choice},LinearLayout.LayoutParams(0,t.compactHeight(32,26),1f))
                            content.addView(actions)
                        }else{
                            val split=t.row()
                            val left=t.column().apply{background=t.panel();setPadding(t.dp(3),t.dp(3),t.dp(3),t.dp(3))}
                            left.addView(t.text("АРКОН-М7 · ВЫБЕРИТЕ КРЕПЛЕНИЕ",11f,t.orange,true))
                            val preview=ShipPreview(t,0,4,com.astraquor.game.render.ArkonM7.preview(s.turretSlots))
                            preview.selectedHardpoint=slot
                            preview.occupiedHardpoints=s.turretSlots.indices.filter{s.turretSlots[it]!=null}.toSet()
                            preview.onHardpointSelected={i->selectedMount=i;weaponChoice=0;render()}
                            left.addView(preview,LinearLayout.LayoutParams(-1,0,1f))
                            val mounts=t.row()
                            WeaponLayout.classes.indices.forEach{i->mounts.addView(flat((i+1).toString()+" · "+WeaponLayout.classes[i],i==slot){selectedMount=i;weaponChoice=0;render()}.apply{if(i!=slot)setTextColor(if(s.turretSlots[i]!=null)0xff54cba3.toInt() else t.muted);textSize=9f},LinearLayout.LayoutParams(0,t.compactHeight(26,22),1f))}
                            left.addView(mounts)
                            left.addView(t.text("● Установлено   ○ Свободно   · Оранжевый — выбрано",10f,0xff54cba3.toInt()))
                            split.addView(left,LinearLayout.LayoutParams(0,-1,1.8f).apply{rightMargin=t.dp(4)})
                            val detail=card(current,"КРЕПЛЕНИЕ "+(slot+1)+" · "+WeaponLayout.classes[slot])
                            detail.addView(flat("ЗАМЕНИТЬ ТУРЕЛЬ",true){comparing=true;render()},LinearLayout.LayoutParams(-1,t.compactHeight(32,26)))
                            detail.addView(flat("СНЯТЬ"){if(s.removeTurret(slot))update(page)}.apply{isEnabled=current!=null},LinearLayout.LayoutParams(-1,t.compactHeight(29,23)))
                            split.addView(detail,LinearLayout.LayoutParams(0,-1,1f))
                            content.addView(split,LinearLayout.LayoutParams(-1,0,1f))
                            content.addView(t.text("УСТАНОВЛЕНО "+s.turretSlots.count{it!=null}+" / 9   ·   2 L / 4 M / 3 S",11f,t.muted,true))
                        }
                    }
                    render()
                }else{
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
                preview.addView(ShipPreview(t,0,4,com.astraquor.game.render.ArkonM7.weaponPreview(choice),staticImage=true),LinearLayout.LayoutParams(-1,0,1f))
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
            }
            "Ракеты"->{
                val types=MissileType.values().toList()
                val current=s.selectedMissile
                val choice=equipmentChoice[page]?.coerceIn(0,types.lastIndex)?:current.ordinal
                val item=types[choice]
                val split=t.row()
                fun column(weight:Float)=detailPanel().apply{split.addView(this,LinearLayout.LayoutParams(0,-1,weight).apply{setMargins(t.dp(2),0,t.dp(2),0)})}
                val list=column(1f)
                list.addView(t.text("БОЕПРИПАСЫ",10f,t.orange,true))
                types.forEachIndexed{i,type->
                    val card=t.row().apply{background=t.buttonSurface(t.orange,i==choice);gravity=android.view.Gravity.CENTER_VERTICAL;setOnClickListener{equipmentChoice[page]=i;open(page)}}
                    card.addView(MissileCardArt(t,i),LinearLayout.LayoutParams(0,-1,0.9f))
                    val labels=t.column().apply{gravity=android.view.Gravity.CENTER_VERTICAL}
                    labels.addView(t.text(type.label,9f,if(i==choice)t.orange else t.white,true))
                    labels.addView(t.text(s.missileTotal(type).toString()+" шт.",9f,0xff54cba3.toInt()))
                    card.addView(labels,LinearLayout.LayoutParams(0,-1,1.2f))
                    list.addView(card,LinearLayout.LayoutParams(-1,0,1f).apply{bottomMargin=t.dp(2)})
                }
                val detail=column(1.55f)
                detail.addView(t.text(item.label.uppercase(),12f,t.orange,true))
                detail.addView(MissileCardArt(t,choice),LinearLayout.LayoutParams(-1,0,1f))
                detail.addView(t.text(listOf("Перехват быстрых целей","Универсальное вооружение","Поражение крупных кораблей","Разрушение щитов","Подавление атак")[choice],9f,t.muted))
                fun metric(label:String,amount:Double,max:Double,color:Int){
                    val row=t.row();row.addView(t.text(label,9f,t.muted),LinearLayout.LayoutParams(0,-2,1f))
                    row.addView(t.text(amount.toString().removeSuffix(".0"),9f,t.white,true));detail.addView(row)
                    detail.addView(HudMeter(t,color,1000).apply{value=(amount/max.coerceAtLeast(1.0)*1000).toInt().coerceIn(0,1000)},LinearLayout.LayoutParams(-1,t.dp(3)))
                }
                metric("Урон",item.damage.toDouble(),types.maxOf{it.damage.toDouble()},t.orange)
                metric("Дальность, м",item.rangeMetres.toDouble(),types.maxOf{it.rangeMetres.toDouble()},t.shield)
                metric("Скорость, м/с",item.speedMetres.toDouble(),types.maxOf{it.speedMetres.toDouble()},0xff54cba3.toInt())
                metric("Наведение",item.guidance.toDouble(),types.maxOf{it.guidance.toDouble()},0xffb99bef.toInt())
                metric("Бонус щита",item.shieldBonus.toDouble(),types.maxOf{it.shieldBonus.toDouble()},t.shield)
                detail.addView(t.text("Резерв "+s.missileStock[item.ordinal]+" · всего "+s.missileTotal(item),9f,t.gold))
                val launch=column(1.05f)
                launch.addView(t.text("ПУСКОВОЙ БЛОК",10f,t.orange,true))
                val states=s.combat.missiles.states(s)
                for(group in states.indices.chunked(4)){
                    val row=t.row()
                    for(i in group){
                        val color=when(states[i]){MissileBay.CellState.READY->0xff54cba3.toInt();MissileBay.CellState.RELOADING->t.gold;else->t.muted}
                        row.addView(t.text((i+1).toString()+"\n"+when(states[i]){MissileBay.CellState.READY->"●";MissileBay.CellState.RELOADING->"◐";else->"○"},10f,color,true).apply{gravity=android.view.Gravity.CENTER;background=t.panel()},LinearLayout.LayoutParams(0,t.compactHeight(27,23),1f))
                    }
                    launch.addView(row)
                }
                launch.addView(t.text("Готовы "+states.count{it==MissileBay.CellState.READY}+" / "+states.size,9f,0xff54cba3.toInt()))
                fun action(label:String,active:Boolean=false,run:()->Unit)=tabletButton(t,label,active,run).apply{maxLines=1;textSize=9f}
                fun add(label:String,active:Boolean=false,run:()->Unit){launch.addView(action(label,active,run),LinearLayout.LayoutParams(-1,0,1f))}
                add(if(s.missileSalvo)"Залп до 4" else "Одиночный",s.missileSalvo){s.missileSalvo=!s.missileSalvo;update(page)}
                add(if(s.autoMissiles)"Автозапуск: ВКЛ" else "Автозапуск: ВЫКЛ",s.autoMissiles){s.autoMissiles=!s.autoMissiles;update(page)}
                if(!s.installed[1])add("Установить ПУ"){openModule(1)}
                else add(if(item==current)"Загружена" else "Загрузить",item==current){if(item!=current&&s.selectMissile(item))update(page)}
                add("Производство"){open("Бортовой ИИ")}
                add("В резерв · "+s.missilePacked(item)){if(s.transferMissiles(item,9999)>0)update(page)}
                add("Торговля · "+item.price+" кр."){android.app.AlertDialog.Builder(t.c).setTitle(item.label).setItems(arrayOf("Купить 1","Купить 8","Продать 1")){_,n->when(n){0->s.buyMissile(item);1->s.buyMissile(item,8);else->s.sellMissile(item)};update(page)}.show()}
                body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
            }
            "Реакторы"->{
                val row=t.row()
                EnergyPriority.values().forEach{p->val b=selectedButton(p.label,p==s.energyPriority){s.energyPriority=p;update(page)};b.textSize=10f;row.addView(b,LinearLayout.LayoutParams(0,t.compactHeight(32,27),1f))}
                body.addView(t.text("ПРИОРИТЕТ ЭНЕРГИИ · резерв 25% для активной системы",10f,t.gold,true));body.addView(row)
                equipment(body,page,ReactorType.values().toList(),s.reactor.ordinal,s.upgrades[4],
                    {it.label},{it.price},{s.reactorStock[it.ordinal]},{ReactorPreview(t,it)},
                    {it.role+"\nЁмкость "+it.capacity+" Э\nВыработка "+it.generation+" Э/с"},
                    "Энергия "+s.energy+" / "+s.maxEnergy+" · "+s.energyRecoveryRate+" Э/с",
                    "Выработка +10%",s::upgradeReactor,s::buyReactor,s::sellReactor,s::equipReactor)
            }
            "Двигатели"->{
                if(s.homeCampaign.blueprintUnlocked)t.addButton(body,"Дальний прыжок · "+LongRangeJumpDrive.TITLE+" · "+s.jumpRange+" переходов"){JumpDriveWorkshop.show(t,s){update(page)}}
                equipment(body,page,EngineType.values().toList(),s.engine.ordinal,s.upgrades[5],
                    {it.label},{it.price},{s.engineStock[it.ordinal]},{EnginePreview(t,it)},
                    {val p=it.profile(0);it.role+"\nВперёд "+p.forward.toInt()+" · назад "+p.reverse.toInt()+" м/с\nРазгон "+p.acceleration.toInt()+" · торможение "+p.braking.toInt()+" м/с²\nПоворот "+p.yaw.toInt()+"°/с"},
                    "Скорость "+s.flightProfile.forward.toInt()+" м/с · поворот "+s.flightProfile.yaw.toInt()+"°/с",
                    "Улучшить манёвренность",s::upgradeEngine,s::buyEngine,s::sellEngine,s::equipEngine)
            }
            "Бронепластины"->{
                equipment(body,page,ArmorPlate.values().toList(),s.armorPlate.ordinal,s.upgrades[2],
                    {it.label},{it.price},{s.armorStock[it.ordinal]},{ArmorPlatePreview(t,it)},
                    {it.role+"\nПрочность "+it.capacity+"\nСопротивление "+it.resistance+"%\nЗамена не устраняет повреждения"},
                    "Броня "+s.armor+" / "+s.maxArmor+" · сопротивление "+s.armorPlate.resistance+"%",
                    "Прочность +5%",s::upgradeArmor,s::buyArmor,s::sellArmor,s::equipArmor)
            }
            "Генераторы щитов"->{
                equipment(body,page,ShieldGenerator.values().toList(),s.shieldGenerator.ordinal,s.upgrades[3],
                    {it.label},{it.price},{s.shieldStock[it.ordinal]},{ShieldGeneratorPreview(t,it)},
                    {ShieldGeneratorPreview.role(it)+"\nЁмкость "+it.capacity+" · регенерация "+it.recovery+"/с\nЗадержка "+it.delay.toInt()+" с\n"+it.pointsPerEnergy+" щита / 1 энергии"},
                    "Щит "+s.shield+" / "+s.maxShield+" · "+s.shieldRecoveryRate+"/с",
                    "Регенерация +10%",s::upgradeShield,s::buyShield,s::sellShield,s::equipShield)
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
                        info.addView(t.text("4 штатных добывающих дрона · 10 т за рейс",13f,t.gold,true))
                        info.addView(t.text(s.mining.status,12f,t.muted))
                        action.text="Дроны";action.isEnabled=true;upgrade.text="Недоступно";upgrade.isEnabled=false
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
                    if(i==7){open("Дроны");return@setOnClickListener}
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
                section(body,"Командный состав","М7 · 8 специалистов · постоянное развитие")
                val members=CrewMember.values()
                val selected=members[crewChoice.coerceIn(0,members.lastIndex)]
                members.toList().chunked(4).forEach{group->
                    val row=t.row()
                    group.forEach{member->
                        val card=detailPanel()
                        card.addView(t.text(member.fullName,12f,if(member==selected)t.gold else t.cyan,true))
                        card.addView(t.text("Ур. "+s.crew.level(member),11f,t.white))
                        card.setOnClickListener{crewChoice=member.ordinal;update(page)}
                        row.addView(card,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(t.dp(2),t.dp(2),t.dp(2),t.dp(2))})
                    }
                    body.addView(row)
                }
                val detail=detailPanel()
                val level=s.crew.level(selected)
                val rank=listOf("Специалист","Опытный","Эксперт","Ведущий эксперт","Мастер")[(level-1)/10]
                val head=t.row()
                val portrait=ImageView(t.c).apply{
                    scaleType=ImageView.ScaleType.FIT_CENTER
                    contentDescription=selected.fullName
                    runCatching{t.c.assets.open("art/crew/"+selected.name.lowercase()+".webp").use{setImageBitmap(android.graphics.BitmapFactory.decodeStream(it))}}
                }
                head.addView(portrait,LinearLayout.LayoutParams(t.dp(110),t.dp(110)))
                val info=LinearLayout(t.c).apply{orientation=LinearLayout.VERTICAL}
                info.addView(t.text(selected.fullName,20f,t.cyan,true))
                info.addView(t.text(selected.role,13f,t.white))
                info.addView(t.text(selected.personality,12f,t.muted))
                info.addView(t.text("Уровень "+level+" / 50 · "+rank,14f,t.gold,true))
                head.addView(info,LinearLayout.LayoutParams(0,-2,1f))
                detail.addView(head)
                val floor=CrewProgress.threshold(level)
                val ceiling=CrewProgress.threshold((level+1).coerceAtMost(50))
                val progress=ProgressBar(t.c,null,android.R.attr.progressBarStyleHorizontal)
                progress.max=1000
                progress.progress=if(level==50)1000 else ((s.crew.xp(selected)-floor)*1000/(ceiling-floor)).toInt()
                detail.addView(progress,LinearLayout.LayoutParams(-1,t.dp(8)))
                detail.addView(t.text("Опыт: "+s.crew.xp(selected)+" XP"+if(level==50)" · максимум" else " / "+ceiling,12f,t.muted))
                selected.perks.forEachIndexed{index,perk->
                    val required=(index+1)*10
                    val label=when(perk.skill){
                            CrewSkill.HULL->"Прочность корпуса"
                            CrewSkill.CREW->"Опыт экипажа"
                            CrewSkill.SHIELD->"Ёмкость щита"
                            CrewSkill.RADAR->"Радиус радара"
                            CrewSkill.SCAN_SPEED->"Скорость сканирования"
                            CrewSkill.IDENTIFICATION->"Опыт распознавания"
                            CrewSkill.SCAN_RANGE->"Дальность сканирования"
                            CrewSkill.ANALYSIS->"Аналитический опыт"
                            CrewSkill.FIGHTER_LAUNCH->"Выпуск истребителей"
                            CrewSkill.FIGHTER_SHIELD->"Защита истребителей"
                            CrewSkill.FIGHTER_SPEED->"Скорость истребителей"
                            CrewSkill.FIGHTER_HULL->"Живучесть истребителей"
                            CrewSkill.FIGHTER_DAMAGE->"Урон истребителей"
                            CrewSkill.TURRET_TRACKING->"Наведение турелей"
                            CrewSkill.RELOAD->"Перезарядка"
                            CrewSkill.WEAPON_RANGE->"Дальность оружия"
                            CrewSkill.WEAPON_EFFICIENCY->"Экономия энергии оружия"
                            CrewSkill.WEAPON_DAMAGE->"Урон оружия"
                            CrewSkill.ARMOR_RESISTANCE->"Сопротивление брони"
                            CrewSkill.REPAIR->"Ремонт"
                            CrewSkill.SHIELD_RECOVERY->"Восстановление щита"
                            CrewSkill.REACTOR_EFFICIENCY->"Генерация энергии"
                            CrewSkill.RESEARCH->"Экономия энергии исследования"
                            CrewSkill.RESOURCE_ANALYSIS->"Анализ ресурсов"
                            CrewSkill.ANOMALY_RESEARCH->"Исследование аномалий"
                            CrewSkill.SCANNER_EFFICIENCY->"Экономия энергии сканера"
                            CrewSkill.TECHNOLOGY->"Технологический опыт"
                            CrewSkill.ACCELERATION->"Ускорение"
                            CrewSkill.MANEUVER->"Манёвренность"
                            CrewSkill.SPEED->"Скорость"
                            CrewSkill.ENGINE_EFFICIENCY->"Экономия энергии двигателя"
                            CrewSkill.CRUISE->"Круизная скорость"
                            CrewSkill.REFINING->"Переработка"
                            CrewSkill.MANUFACTURING->"Производство"
                            CrewSkill.MINING->"Добыча"
                            CrewSkill.PRODUCTION_EFFICIENCY->"Экономия энергии производства"
                    }
                    detail.addView(t.text("Ур. "+required+" · "+label+" +"+perk.percent+"% · "+if(level>=required)"Открыто" else "Закрыто",13f,if(level>=required)t.gold else t.muted))
                }
                body.addView(detail)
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
                val deck=t.row()
                val craft=listOf(CargoItem.MINING_DRONE to s.mining.integrity.available,CargoItem.PROBE to s.scout.integrity.available,CargoItem.REPAIR_DRONE to s.repairDrone.integrity.available,CargoItem.LIGHT_FIGHTER to s.fighters.total(FighterWing.Kind.LIGHT),CargoItem.HEAVY_FIGHTER to s.fighters.total(FighterWing.Kind.HEAVY))
                for((item,count) in craft){
                    val cell=t.row().apply{background=t.panel();setOnClickListener{open("Дроны")}}
                    cell.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(t.dp(32),t.dp(30)))
                    cell.addView(t.text("Штат · "+count,9f,t.white,true),LinearLayout.LayoutParams(0,-2,1f))
                    deck.addView(cell,LinearLayout.LayoutParams(0,t.dp(32),1f))
                }
                body.addView(deck)
                cargoTable(body,false,page)
            }
            "Производственные линии"->{
                val jobs=s.workshop.jobs
                val header=t.row()
                header.addView(t.text("М7 · "+s.workshop.activeLineCount+" / 4 линий · запрос "+s.workshop.requestedEnergyPerSecond+" Э/с",12f,t.orange,true),LinearLayout.LayoutParams(0,-2,1f))
                smallAction(header,"Заказы"){open("Бортовой ИИ")}
                smallAction(header,"Склад"){open("Грузовой трюм")}
                body.addView(header)
                body.addView(t.text("Склад · масса "+M7Workshop.warehouseMass(s.warehouse)/1000+" / 5000 т · объём "+M7Workshop.warehouseVolume(s.warehouse)/1000+" / 10000 м³",11f,t.muted))
                val labels=listOf("Переработка №1","Переработка №2","Компонентный цех","Сборочный цех")
                val detail=t.text("Выберите производственную линию",11f,t.white)
                for(rowIndex in 0..1){
                    val pair=t.row()
                    for(i in rowIndex*2..rowIndex*2+1){
                        val job=jobs[i]
                        val panel=detailPanel()
                        panel.addView(t.text("Л"+(i+1)+" · "+labels[i],12f,t.orange,true))
                        val itemRow=t.row()
                        if(job!=null)itemRow.addView(MaterialGlyph(t,job.item),LinearLayout.LayoutParams(t.dp(40),t.dp(40)))
                        itemRow.addView(t.text(job?.item?.label?:"Ожидание заказа",13f,t.white,true),LinearLayout.LayoutParams(0,-2,1f))
                        panel.addView(itemRow)
                        val progress=android.widget.ProgressBar(t.c,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;this.progress=job?.percent?:0;progressTintList=android.content.res.ColorStateList.valueOf(t.orange)}
                        panel.addView(progress,LinearLayout.LayoutParams(-1,t.dp(8)))
                        panel.addView(t.text(if(job==null)"Свободна" else job.percent.toString()+"% · "+job.secondsLeft+" с · "+job.rate.energyPerSecond+" Э/с",11f,t.gold,true))
                        smallAction(panel,if(s.workshop.isPaused(i))"Продолжить" else "Пауза"){s.workshop.togglePause(i);update(page)}
                        panel.setOnClickListener{
                            detail.text=if(job==null)labels[i]+" · нет активной партии" else job.item.label+" · "+(ProductionPlanner.recipeFor(job.item)?.inputs?.entries?.joinToString(" + "){it.key.label+" ×"+it.value}?:"")
                        }
                        pair.addView(panel,LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(t.dp(2),t.dp(2),t.dp(2),t.dp(2))})
                    }
                    body.addView(pair,LinearLayout.LayoutParams(-1,0,1f))
                }
                body.addView(detail)
                val controls=t.row()
                smallAction(controls,if(s.automaticManufacturing)"● Автозавод" else "○ Автозавод"){s.automaticManufacturing=!s.automaticManufacturing;s.workshop.wake();update(page)}
                smallAction(controls,"Пауза / пуск всех"){s.workshop.toggleAllPause();update(page)}
                smallAction(controls,"Запустить план"){s.startProductionPlan();update(page)}
                smallAction(controls,"Полёт"){resumeFlight()}
                body.addView(controls)
            }
            "Бортовой ИИ"->{
                val plan=s.refreshProductionPlan()
                val toolbar=t.row()
                if(s.homeCampaign.blueprintUnlocked)smallAction(toolbar,"Горизонт"){JumpDriveWorkshop.show(t,s){update(page)}}
                toolbar.addView(t.text(if(s.automaticCargo)"● Автологистика" else "○ Ручная логистика",11f,t.orange,true),LinearLayout.LayoutParams(0,-2,1f))
                smallAction(toolbar,"Линии"){open("Производственные линии")}
                smallAction(toolbar,"Трюм"){open("Грузовой трюм")}
                smallAction(toolbar,"Найти ресурсы"){open("Сканер")}
                body.addView(toolbar)
                val split=t.row().apply{gravity=android.view.Gravity.TOP}
                val left=detailPanel()
                left.addView(t.text("ПРОИЗВОДСТВЕННАЯ ЦЕЛЬ",12f,t.orange,true))
                val targets=ProductionPlanner.targets
                var selected=targets[productionChoice.coerceIn(0,targets.lastIndex)]
                val name=t.text(selected.label,12f,t.white,true)
                val targetHeader=t.row().apply{gravity=android.view.Gravity.CENTER_VERTICAL}
                val targetArt=FrameLayout(t.c)
                fun showTargetArt(){targetArt.removeAllViews();targetArt.addView(MaterialGlyph(t,selected),FrameLayout.LayoutParams(-1,-1))}
                showTargetArt()
                targetHeader.addView(targetArt,LinearLayout.LayoutParams(t.dp(32),t.dp(32)))
                targetHeader.addView(name,LinearLayout.LayoutParams(0,-2,1f))
                left.addView(targetHeader)
                val input=EditText(t.c).apply{
                    inputType=android.text.InputType.TYPE_CLASS_NUMBER;setSingleLine(true);setText((s.productionGoals[selected.ordinal].takeIf{it>0}?:10).toString())
                    setTextColor(t.white);textSize=13f;setPadding(t.dp(5),0,t.dp(5),0);background=t.panel();contentDescription="Целевое количество"
                }
                val edit=t.row();edit.addView(input,LinearLayout.LayoutParams(0,t.compactHeight(33,28),.6f))
                smallAction(edit,"Задать цель"){val n=input.text.toString().toIntOrNull();if(n!=null&&s.setProductionGoal(selected,n))update(page)else notice("Введите от 0 до "+ProductionPlanner.MAX_TARGET)}
                left.addView(edit)
                val recipeInfo=t.text("",10f,t.muted)
                left.addView(recipeInfo)
                val batchButton=t.button("Запустить партию"){
                    val queued=s.manufacture(selected,1)
                    if(queued>0){notice("Заказ принят: "+queued+" "+selected.unit+" · продолжите полёт");update(page)}
                    else notice("Линия занята, недоступна или не хватает материалов")
                }.apply{textSize=10f}
                left.addView(batchButton,LinearLayout.LayoutParams(-1,t.compactHeight(29,25)))
                fun refreshRecipe(){
                    val recipe=ProductionPlanner.recipeFor(selected)
                    val rate=WorkshopSchedule.rate(selected)
                    recipeInfo.text=if(recipe==null||rate==null)"" else "Партия: "+recipe.output+" "+selected.unit+" · "+rate.seconds+" с · "+rate.energyPerSecond+" Э/с\n"+recipe.inputs.entries.joinToString(" + "){it.key.label+" "+it.value}
                    batchButton.isEnabled=s.canManufacture(selected)>0
                }
                refreshRecipe()
                val filters=t.row()
                val list=t.column();val scroll=ScrollView(t.c).apply{addView(list)}
                val chips=mutableListOf<Button>()
                fun refreshItems(){
                    list.removeAllViews()
                    targets.filter{when(productionFilter){1->it.group==CargoGroup.COMPONENTS;2->it.group==CargoGroup.REFINED;3->it.group==CargoGroup.PRODUCTS;else->true}}.forEach{item->
                        val b=selectedButton(item.label,item==selected){
                            selected=item;productionChoice=targets.indexOf(item);name.text=item.label;showTargetArt()
                            input.setText((s.productionGoals[item.ordinal].takeIf{it>0}?:10).toString())
                            refreshRecipe()
                            // Repaint selection without recreating the editor.
                            list.post{refreshItems()}
                        }.apply{textSize=10.5f;gravity=android.view.Gravity.CENTER_VERTICAL or android.view.Gravity.LEFT}
                        val itemRow=t.row().apply{gravity=android.view.Gravity.CENTER_VERTICAL}
                        itemRow.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(t.dp(25),t.dp(25)))
                        itemRow.addView(b,LinearLayout.LayoutParams(0,t.compactHeight(30,26),1f))
                        list.addView(itemRow,LinearLayout.LayoutParams(-1,t.compactHeight(30,26)).apply{bottomMargin=t.dp(1)})
                    }
                    chips.forEachIndexed{i,b->b.background=t.buttonSurface(t.orange,i==productionFilter)}
                }
                listOf("Все","Детали","Материалы","Аппараты").forEachIndexed{i,label->
                    val b=t.button(label){productionFilter=i;refreshItems();scroll.scrollTo(0,0)}.apply{textSize=9f}
                    chips.add(b);filters.addView(b,LinearLayout.LayoutParams(0,t.compactHeight(29,25),1f))
                }
                left.addView(filters);left.addView(scroll,LinearLayout.LayoutParams(-1,0,1f));refreshItems()
                split.addView(left,LinearLayout.LayoutParams(0,-1,1f).apply{rightMargin=t.dp(3)})
                val right=detailPanel()
                val tasks=t.column();val tasksScroll=ScrollView(t.c).apply{addView(tasks)}
                fun title(text:String){tasks.addView(t.text(text,11f,t.orange,true))}
                fun task(item:CargoItem,value:String,remove:Boolean=false){
                    val r=t.row().apply{background=t.panel()}
                    r.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(t.dp(20),t.dp(20)))
                    r.addView(t.text(item.label,10.5f,t.white),LinearLayout.LayoutParams(0,-2,1.4f))
                    r.addView(t.text(value,10.5f,t.gold,true),LinearLayout.LayoutParams(0,-2,1f))
                    if(remove)r.addView(t.button("P"+s.productionPriorities[item.ordinal]){s.cycleProductionPriority(item);update(page)},LinearLayout.LayoutParams(t.dp(34),t.dp(25)))
                    if(remove)r.addView(t.button("×"){s.setProductionGoal(item,0);update(page)},LinearLayout.LayoutParams(t.dp(25),t.dp(25)))
                    tasks.addView(r,LinearLayout.LayoutParams(-1,t.compactHeight(32,27)).apply{bottomMargin=t.dp(1)})
                }
                title("ЦЕЛЕВОЙ ЗАПАС · P1 высший, P5 низший")
                val active=targets.filter{s.productionGoals[it.ordinal]>0}
                if(active.isEmpty())tasks.addView(t.text("Нет целей",11f,t.muted))
                active.forEach{task(it,s.productionQuantity(it).toString()+" / "+s.productionGoals[it.ordinal]+" "+it.unit,true)}
                if(s.prepareJumpDrive&&s.homeCampaign.blueprintUnlocked&&!s.homeCampaign.driveInstalled){
                    title("ЧЕРТЁЖ · ГОРИЗОНТ")
                    LongRangeJumpDrive.recipe.forEach{(item,_)->task(item,s.productionQuantity(item).toString()+" / "+s.productionTarget(item)+" "+item.unit)}
                }
                title("РЕКОМЕНДАЦИИ ИИ")
                if(plan.raw.isEmpty())tasks.addView(t.text(if(active.isEmpty()&&!s.prepareJumpDrive)"Выберите изделие слева" else "Сырьё обеспечено",11f,t.muted))
                plan.withdraw.forEach{(item,n)->task(item,"Из запасов: "+n+" "+item.unit)}
                plan.miningPriorities.forEach{(item,n)->task(item,"Добыть "+n+" · место "+minOf(n,s.cargoHold.freeUnits(item)))}
                if(plan.craft.isNotEmpty()){title("ПЕРЕРАБОТКА И СБОРКА");plan.craft.forEach{(item,n)->task(item,"Изготовить "+n+" "+item.unit)}}
                if(plan.craft.isNotEmpty()){
                    val seconds=(plan.processingMilliseconds+999)/1000
                    title("ЗАТРАТЫ ПРОИЗВОДСТВА")
                    tasks.addView(t.text("Время: "+seconds/60+" мин "+seconds%60+" с · Энергия: "+plan.processingEnergy+" Э",11f,t.white))
                    tasks.addView(t.text("Без добычи, перелётов и пауз",10f,t.muted))
                }
                if(!plan.fitsAllStages(s.cargoHold))tasks.addView(t.text("Необходима работа партиями",11f,t.gold))
                right.addView(tasksScroll,LinearLayout.LayoutParams(-1,0,1f))
                val factoryStatus=t.text(s.workshop.status(s),11f,t.gold,true)
                right.addView(factoryStatus)
                val factoryActions=t.row()
                smallAction(factoryActions,"Запустить план"){
                    if(!s.startProductionPlan())notice("Нет доступных партий. Проверьте сырьё и комплектующие")
                    else notice("План запущен · продолжите полёт")
                    update(page)
                }
                smallAction(factoryActions,if(s.automaticManufacturing)"● Автозавод" else "○ Автозавод"){
                    s.automaticManufacturing=!s.automaticManufacturing
                    s.workshop.wake()
                    update(page)
                }
                smallAction(factoryActions,"Стоп"){s.stopProduction();update(page)}
                smallAction(factoryActions,"Полёт"){resumeFlight()}
                right.addView(factoryActions)
                right.addView(t.text("Партии выполняются в полёте вне боя · меню ставит производство на паузу",10f,t.muted))
                split.addView(right,LinearLayout.LayoutParams(0,-1,1.3f))
                body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
                trackScroll("production:items:"+productionFilter,scroll);trackScroll("production:tasks",tasksScroll)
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
                tile(totals,"Масса склада",CargoHold.massText(M7Workshop.warehouseMass(s.warehouse))+" / 5000 т",t.gold)
                tile(totals,"Объём склада",CargoHold.volumeText(M7Workshop.warehouseVolume(s.warehouse))+" / 10000 м³",t.gold)
                smallAction(totals,"Настроить трюм"){open("Грузовой трюм")}
                smallAction(totals,"Производство"){open("Бортовой ИИ")}
                body.addView(totals)
                section(body,"РЕМОНТНЫЕ МАТЕРИАЛЫ","Бронепластины на складе: "+s.warehouse[CargoItem.ARMOR_PANEL.ordinal]+" шт. · автоматический ремонт аппаратов")
                val workshop=t.row()
                for((item,label) in listOf(CargoItem.STEEL to "Сталь +1",CargoItem.NICKEL_ALLOY to "Сплав +1",CargoItem.ARMOR_PANEL to "Пластины +2")){
                    workshop.addView(t.button(label){if(s.manufactureRepairMaterial(item)){notice("Заказ принят · продолжите полёт");update(page)}else notice("Линия занята или не хватает материалов")}.apply{textSize=10f;isEnabled=s.canManufacture(item)>0},LinearLayout.LayoutParams(0,t.dp(30),1f))
                }
                body.addView(workshop)
                body.addView(t.text(s.workshop.status(s),10f,t.gold))
                body.addView(t.text("2 т железной руды → 1 т стали · 2 т никелевой руды → 1 т сплава · 2 т стали + 1 т сплава → 2 пластины",9f,t.muted))
                cargoTable(body,true,page)
            }
            "Задания"->{
                HomeCampaignView.add(t,body,s){update(page)}
                section(body,"Сигнал из пустоты","Сюжетная связь · первый диалог")
                if(s.storyCampaign.discovered||s.storyCampaign.nodeId!="start"){
                body.addView(t.text("Источник сигнала: "+s.storyCampaign.encounterSector,12f,t.muted))
                if(s.storyCampaign.missionResult.isNotEmpty())body.addView(t.text(s.storyCampaign.missionResult,14f,t.gold,true))
                val dialogue=s.storyCampaign.current
                missionSpeaker(body,dialogue)
                dialogue.choices.forEachIndexed{i,choice->
                    body.addView(t.button(choice.text){if(s.storyCampaign.choose(i))update(page)})
                }
                if(dialogue.outcome.isNotEmpty())body.addView(t.text(dialogue.outcome+" · решение сохранено",12f,t.gold))

                }else body.addView(t.text("Ожидание входящего сигнала в космосе",12f,t.muted))
                section(body,ConvoyCampaign.TITLE,"Сюжетная кампания")
                if(s.convoyCampaign.result.isNotEmpty())body.addView(t.text(s.convoyCampaign.result,14f,t.gold,true))
                else if(s.convoyCampaign.escorting){body.addView(t.text("Сопровождение до станции",13f,t.gold));s.convoyCampaign.leaderId?.let{id->body.addView(t.button("Следовать за конвоем"){if(s.startShipRoute(id))update(page)})}}
                val convoy=s.convoyCampaign.current
                missionSpeaker(body,convoy)
                convoy.choices.forEachIndexed{i,choice->body.addView(t.button(choice.text){if(s.convoyCampaign.choose(i)){s.convoyCampaign.beginSearch(s.sector,s.pose);update(page)}})}
                if(s.convoyCampaign.nodeId=="search")body.addView(t.text("Сектор поиска: "+s.convoyCampaign.sector+" · найдите ионную аномалию и активируйте сканер",12f,t.gold))
                if(convoy.outcome.isNotEmpty())body.addView(t.text(convoy.outcome,12f,t.gold))
                if(s.falseWarCampaign.settled){
                    val home=s.homeCampaign
                    val voiceStatus=when{
                        s.earthCampaignCompleted->"Кампания завершена"
                        s.earthCampaignReady->"Горизонт установлен · финальная связь"
                        !s.earthSignalDecoded->"Поиск сигнала · "+s.earthSignalSector
                        !s.earthTransmissionRead->"Сигнал найден · требуется расшифровка"
                        home.driveInstalled->"Горизонт установлен · путь домой открыт"
                        home.completed->"Координаты Земли восстановлены · соберите двигатель"
                        home.ready->"Сигнал расшифрован частично · архив готов к восстановлению"
                        else->"Поиск источников сигнала · "+home.progressLabel
                    }
                    val voiceMessage=when{
                        !s.earthSignalDecoded->"АСТРА: обнаружена возможная земная сигнатура. Перейдите в систему "+s.earthSignalSector+" и активируйте сканер в пределах 5 км от координат 8000, 0, 0 м."
                        !s.earthTransmissionRead->"АСТРА: несущая частота совпадает с земным протоколом. Передача повреждена, но я могу восстановить её содержание."
                        home.driveInstalled->"АСТРА: навигационный контур стабилен. Координаты Солнечной системы восстановлены. Мы знаем дорогу домой."
                        home.completed->"АСТРА: в архиве обнаружены координаты Земли и чертёж двигателя «Горизонт». Соберите двигатель из собственных материалов."
                        home.ready->"АСТРА: все тридцать фрагментов получены. Восстановите координаты и чертёж в задании «Путь домой»."
                        else->"АСТРА: в данных пространственного эксперимента обнаружена последовательность, похожая на земной сигнал. Исследуйте аномалии и соберите все 30 информационных кристаллов. "+home.progressLabel
                    }
                    val voiceActions=mutableListOf<Pair<String,()->Unit>>("СВЯЗЬ" to {MissionUi.show(t,"Голос Земли","АСТРА",voiceMessage,close="ОК")})
                    if(s.earthSignalDecoded&&!s.earthTransmissionRead)voiceActions.add("РАСШИФРОВАТЬ" to {
                        MissionUi.show(t,"Голос Земли","Лея Сорен","Это не случайная помеха. В записи сохранился земной навигационный протокол. Эрик Вальд: сопоставим его с архивом древней сети. АСТРА: подтверждаю, все 30 кристаллов позволят восстановить координаты.",listOf("Подтвердить" to {
                            if(s.decodeEarthTransmission()){changed();update(page)}
                        }),"Позже")
                    })
                    if(s.earthCampaignReady&&!s.earthCampaignCompleted)voiceActions.add("ЗАВЕРШИТЬ" to {
                        MissionUi.show(t,"Голос Земли","Экипаж М7","АСТРА: двигатель «Горизонт» готов.\nЛея Сорен: Теперь мы знаем, где наш дом.\nЭрик Вальд: Навигационный контур стабилен.\nАдриан Кросс: М7 продолжает путь.",listOf("Завершить кампанию" to {if(s.completeEarthCampaign()){changed();update(page)}}),"Позже")
                    })
                    body.addView(MissionUi.card(t,"Голос Земли",voiceStatus,voiceActions,false))
                }
                if(s.falseWarCampaign.available){
                    val war=s.falseWarCampaign
                    val title=com.astraquor.game.model.FalseWarCampaign.TITLE
                    body.addView(MissionUi.card(t,title,war.result.ifEmpty{war.current.outcome.ifEmpty{"Входящая связь"}}+" · "+war.sector,listOf("СВЯЗЬ" to {MissionUi.dialogue(t,title,war.current){i->if(war.choose(i))update(page)}},"МИССИЯ" to {MissionUi.show(t,title,"Условия",war.current.text+"\nСистема: "+war.sector)}),false))
                }
                if(s.deadCampaign.available){
                    val dead=s.deadCampaign
                    if(dead.echoUnlocked)body.addView(t.text(com.astraquor.game.model.DeadSystemCampaign.REWARD,14f,t.gold,true))
                    body.addView(MissionUi.card(t,com.astraquor.game.model.DeadSystemCampaign.TITLE,dead.result.ifEmpty{dead.current.outcome.ifEmpty{"Входящая связь"}}+" · "+dead.sector,listOf("СВЯЗЬ" to {MissionUi.dialogue(t,com.astraquor.game.model.DeadSystemCampaign.TITLE,dead.current){i->if(dead.choose(i))update(page)}},"МИССИЯ" to {MissionUi.show(t,com.astraquor.game.model.DeadSystemCampaign.TITLE,"Условия",dead.current.text+"\nСистема: "+dead.sector+"\nКоординаты: "+dead.target.x.toInt()+", "+dead.target.y.toInt()+", "+dead.target.z.toInt()+" м")}),false))
                }
                if(s.huntCampaign.available){
                    section(body,HuntCampaign.TITLE,"Сюжетная кампания")
                    if(s.huntCampaign.result.isNotEmpty()){
                        body.addView(t.text(s.huntCampaign.result,14f,t.gold,true))
                        body.addView(t.text("Начисленная награда: "+s.huntCampaign.paidReward+" кр.",13f,t.gold))
                    }
                    val refund=s.huntCampaign.paidReward
                    body.addView(t.button("Повторить миссию"){MissionUi.show(t,HuntCampaign.TITLE,"Повтор миссии","Возврат награды: "+refund+" кр. Остальной прогресс сохранится. За новую победу начисляется 80 000 кр.",listOf("Повторить" to {if(s.credits>=refund&&s.huntCampaign.replay()){s.credits-=refund;s.storyCampaign.unread=true;update(page)}}),"Отмена")}.apply{isEnabled=s.credits>=refund})
                    if(s.huntCampaign.nodeId=="ally"&&s.huntCampaign.result.isEmpty()){
                        s.huntCampaign.prepareProtection(s.sector)
                        body.addView(t.text("Система защиты: "+s.huntCampaign.protectionSector,13f,t.cyan))
                        body.addView(t.button("Заключить соглашение о защите"){if(s.huntCampaign.acceptProtection(s.sector,s.dockedStation!=null)){s.log("Сюжет: "+s.huntCampaign.result);update(page)}}.apply{isEnabled=s.sector==s.huntCampaign.protectionSector&&s.dockedStation!=null})
                    }
                    val hunt=s.huntCampaign.current
                    missionSpeaker(body,hunt)
                    hunt.choices.forEachIndexed{i,choice->body.addView(t.button(choice.text){if(s.huntCampaign.choose(i))update(page)})}
                    if(hunt.outcome.isNotEmpty())body.addView(t.text(hunt.outcome,12f,t.gold))
                }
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
                val top=t.row();top.addView(t.text("РАЗВЕДКА СЕКТОРА",11f,t.orange,true),LinearLayout.LayoutParams(0,-2,1f))
                smallAction(top,"Карта месторождений"){open("Сканер")};body.addView(top)
                equipment(body,page,ScannerType.values().toList(),s.scanner.ordinal,s.upgrades[6],
                    {it.label},{it.price},{s.scannerStock[it.ordinal]},{ScannerPreview(t,it)},
                    {it.role+"\nЭнергия за скан: "+it.cost},
                    "Расход "+s.scanCost+" Э / скан",
                    "Снизить расход",s::upgradeScanner,s::buyScanner,s::sellScanner,s::equipScanner)
            }
            "Дроны"->{
                if(prefs.getBoolean("experimental",false)){
                    fun surface(fill:Int=0xff142331.toInt())=t.panel(fill)
                    fun flat(label:String,active:Boolean=false,run:()->Unit)=tabletButton(t,label,active,run)

                    val tabs=t.row();body.addView(tabs)
                    val content=t.column();body.addView(content,LinearLayout.LayoutParams(-1,0,1f))
                    var selected=0
                    fun render(){
                        tabs.removeAllViews();content.removeAllViews()
                        listOf("Истребители","Добывающие","Разведчики","Ремонтные").forEachIndexed{i,label->
                            tabs.addView(flat(label,i==selected){selected=i;render()},LinearLayout.LayoutParams(0,t.compactHeight(32,25),1f).apply{setMargins(t.dp(1),0,t.dp(1),t.dp(3))})
                        }
                        fun panel()=t.column().apply{background=surface();setPadding(t.dp(6),t.dp(4),t.dp(6),t.dp(4))}
                        if(selected==0){
                            val pair=t.row()
                            for(kind in FighterWing.Kind.values()){
                                val light=kind==FighterWing.Kind.LIGHT
                                val item=if(light)CargoItem.LIGHT_FIGHTER else CargoItem.HEAVY_FIGHTER
                                val card=panel()
                                card.addView(t.text(kind.label.uppercase(),13f,t.orange,true))
                                card.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(-1,0,1f))
                                card.addView(t.text(if(light)"Кинетические пулемёты" else "Лазеры + ракеты",11f,t.white))
                                val available=s.fighters.available(kind)
                                val status=t.row()
                                status.addView(t.text("ГОТОВЫ К ВЫЛЕТУ",10f,0xff54cba3.toInt(),true),LinearLayout.LayoutParams(0,-2,1f))
                                status.addView(t.text(available.toString()+" / "+FighterWing.COUNT_PER_KIND,11f,t.white,true))
                                card.addView(status)
                                card.addView(HudMeter(t,0xff54cba3.toInt(),FighterWing.COUNT_PER_KIND).apply{value=available},LinearLayout.LayoutParams(-1,t.dp(5)))
                                card.addView(t.text("В полёте: "+s.fighters.airborne(kind)+" · Потери: "+(FighterWing.COUNT_PER_KIND-s.fighters.total(kind)),10f,t.muted))
                                card.addView(t.text(s.fighters.status(kind),10f,t.muted))
                                val actions=t.row()
                                for(n in FighterWing.launchSizes+listOf(-1)){
                                    val count=if(n<0)available else n
                                    actions.addView(flat(if(n<0)"Все" else n.toString(),n==2){
                                        if(s.toggleFighters(kind,count)){changed();resumeFlight()}else notice("Вылет недоступен: проверьте путь")
                                    }.apply{isEnabled=s.canLaunchFighters(kind)&&FighterWing.validLaunchCount(count,available)},LinearLayout.LayoutParams(0,t.compactHeight(30,24),1f))
                                }
                                card.addView(actions)
                                card.addView(flat("Отозвать"){s.fighters.recall(kind);changed();resumeFlight()}.apply{isEnabled=s.fighters.airborne(kind)>0},LinearLayout.LayoutParams(-1,t.compactHeight(29,23)))
                                if(s.lostAirframes(item)>0)card.addView(flat("Пополнить · запас "+s.productionQuantity(item)){
                                    val count=s.replenishHangar(item,Int.MAX_VALUE)
                                    if(count>0){changed();render()}else notice("Нужны готовые аппараты и остановка М7")
                                }.apply{isEnabled=s.replaceableAirframes(item)>0},LinearLayout.LayoutParams(-1,t.compactHeight(29,23)))
                                pair.addView(card,LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(t.dp(2),0,t.dp(2),0)})
                            }
                            content.addView(pair,LinearLayout.LayoutParams(-1,0,1f))
                        }else{
                            val item=when(selected){1->CargoItem.MINING_DRONE;2->CargoItem.PROBE;else->CargoItem.REPAIR_DRONE}
                            val active=when(selected){1->s.mining.active;2->s.scout.active;else->s.repairDrone.active}
                            val enabled=active||when(selected){1->s.canLaunchDrones;2->s.canLaunchScout;else->s.canLaunchRepair}
                            val status=when(selected){1->s.mining.status;2->s.scout.status;else->s.repairDrone.status}
                            val pair=t.row()
                            val art=panel();art.addView(t.text(item.label.removeSuffix(" (в упаковке)"),13f,t.orange,true))
                            art.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(-1,0,1f))
                            pair.addView(art,LinearLayout.LayoutParams(0,-1,1.3f))
                            val info=panel()
                            info.addView(t.text("СОСТОЯНИЕ",12f,t.orange,true))
                            info.addView(t.text(status,12f,t.white))
                            if(selected==3){
                                info.addView(t.text("Бригада: "+s.repairDrone.integrity.available,12f,t.white))
                                info.addView(t.text("Бронепластины: "+s.warehouse[CargoItem.ARMOR_PANEL.ordinal],11f,t.muted))
                            }
                            info.addView(View(t.c),LinearLayout.LayoutParams(-1,0,1f))
                            if(s.lostAirframes(item)>0)info.addView(flat("Пополнить · запас "+s.productionQuantity(item)){
                                val count=s.replenishHangar(item,Int.MAX_VALUE)
                                if(count>0){changed();render()}else notice("Нужны готовые аппараты и остановка М7")
                            }.apply{isEnabled=s.replaceableAirframes(item)>0},LinearLayout.LayoutParams(-1,t.compactHeight(30,25)))
                            info.addView(flat(if(active)"ОТОЗВАТЬ" else "ВЫПУСТИТЬ",true){
                                val ok=when(selected){1->s.toggleMining();2->s.toggleScout();else->s.toggleRepairDrone()}
                                if(ok){changed();resumeFlight()}else notice("Вылет недоступен: проверьте позицию и путь")
                            }.apply{isEnabled=enabled},LinearLayout.LayoutParams(-1,t.compactHeight(34,27)))
                            pair.addView(info,LinearLayout.LayoutParams(0,-1,1f))
                            content.addView(pair,LinearLayout.LayoutParams(-1,0,1f))
                        }
                        val footer=t.row()
                        footer.addView(t.text("АВТОРЕМОНТ · пластин: "+s.warehouse[CargoItem.ARMOR_PANEL.ordinal],10f,0xff54cba3.toInt()),LinearLayout.LayoutParams(0,-2,2f))
                        footer.addView(flat("Производство"){open("Бортовой ИИ")},LinearLayout.LayoutParams(0,t.compactHeight(30,24),1f))
                        footer.addView(flat("3D-осмотр"){open("Палубная группа")},LinearLayout.LayoutParams(0,t.compactHeight(30,24),1f))
                        footer.addView(flat("Полёт"){resumeFlight()},LinearLayout.LayoutParams(0,t.compactHeight(30,24),1f))
                        content.addView(footer)
                    }
                    render()
                }else{
                section(body,"ПАЛУБНАЯ ГРУППА М7","Автоматический ремонт в ангаре · пластин на складе: "+s.warehouse[CargoItem.ARMOR_PANEL.ordinal])
                fun craftRow(item:CargoItem,status:String,active:Boolean,enabled:Boolean,action:()->Boolean){
                    val row=t.row().apply{background=t.panel()}
                    row.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(t.dp(56),t.dp(45)))
                    val labels=t.column()
                    labels.addView(t.text(item.label.removeSuffix(" (в упаковке)"),12f,t.orange,true))
                    labels.addView(t.text(status,10f,t.white))
                    if(s.lostAirframes(item)>0)labels.addView(t.text("Потери "+s.lostAirframes(item)+" · запас "+s.productionQuantity(item),9f,t.gold))
                    row.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
                    if(s.lostAirframes(item)>0)row.addView(t.button("Пополнить"){
                        if(s.replenishHangar(item,Int.MAX_VALUE)>0)update(page)else notice("Нужны готовые аппараты и остановка М7")
                    }.apply{isEnabled=s.replaceableAirframes(item)>0;textSize=9f},LinearLayout.LayoutParams(t.dp(84),t.dp(32)))
                    row.addView(t.button(if(active)"Отозвать" else "Выпустить"){if(action()){changed();resumeFlight()}else notice("Вылет недоступен: проверьте позицию и путь")}.apply{isEnabled=enabled},LinearLayout.LayoutParams(t.dp(90),t.dp(32)))
                    body.addView(row,LinearLayout.LayoutParams(-1,t.dp(48)))
                }
                craftRow(CargoItem.MINING_DRONE,s.mining.status,s.mining.active,s.mining.active||s.canLaunchDrones,s::toggleMining)
                craftRow(CargoItem.PROBE,s.scout.status,s.scout.active,s.scout.active||s.canLaunchScout,s::toggleScout)
                craftRow(CargoItem.REPAIR_DRONE,"Бригада: "+s.repairDrone.integrity.available+" · "+(if(s.repairDrone.active)s.repairDrone.status else if(s.hp>=24800&&s.armor>=s.maxArmor)"Корпус и броня исправны" else if(s.warehouse[CargoItem.ARMOR_PANEL.ordinal]<=0)"Нет бронепластин на складе" else s.repairDrone.status),s.repairDrone.active,s.repairDrone.active||s.canLaunchRepair,s::toggleRepairDrone)
                for(kind in FighterWing.Kind.values()){
                    val item=if(kind==FighterWing.Kind.LIGHT)CargoItem.LIGHT_FIGHTER else CargoItem.HEAVY_FIGHTER
                    val card=t.column().apply{background=t.panel();setPadding(t.dp(3),t.dp(2),t.dp(3),t.dp(2))}
                    val line=t.row()
                    line.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(t.dp(48),t.dp(36)))
                    val labels=t.column()
                    labels.addView(t.text(kind.label+" · "+(if(kind==FighterWing.Kind.LIGHT)"Кинетические пулемёты" else "Лазеры + ракеты"),11f,t.orange,true))
                    labels.addView(t.text("В ангаре "+s.fighters.available(kind)+" · вылет "+s.fighters.airborne(kind)+" · потери "+(FighterWing.COUNT_PER_KIND-s.fighters.total(kind))+" · "+s.fighters.status(kind),10f,t.white))
                    line.addView(labels,LinearLayout.LayoutParams(0,-2,1f));card.addView(line)
                    val actions=t.row()
                    for(n in FighterWing.launchSizes+listOf(-1)){
                        val count=if(n<0)s.fighters.available(kind) else n
                        val btn=t.button(if(n<0)"Все" else n.toString()){if(s.toggleFighters(kind,count)){changed();resumeFlight()}else notice("Вылет недоступен: проверьте путь")}.apply{
                            isEnabled=s.canLaunchFighters(kind)&&FighterWing.validLaunchCount(count,s.fighters.available(kind));textSize=10f
                        }
                        actions.addView(btn,LinearLayout.LayoutParams(0,t.dp(29),1f))
                    }
                    actions.addView(t.button("Отозвать"){s.fighters.recall(kind);changed();resumeFlight()}.apply{isEnabled=s.fighters.airborne(kind)>0;textSize=10f},LinearLayout.LayoutParams(0,t.dp(29),1.5f))
                    if(s.lostAirframes(item)>0)actions.addView(t.button("Пополнить"){
                        if(s.replenishHangar(item,Int.MAX_VALUE)>0)update(page)else notice("Нужны готовые аппараты и остановка М7")
                    }.apply{isEnabled=s.replaceableAirframes(item)>0;textSize=9f},LinearLayout.LayoutParams(0,t.dp(29),1.5f))
                    card.addView(actions);body.addView(card)
                }
                val links=t.row();smallAction(links,"Сканер"){open("Сканер")};smallAction(links,"Производство"){open("Бортовой ИИ")};smallAction(links,"3D-осмотр"){open("Палубная группа")};smallAction(links,"Полёт"){resumeFlight()};body.addView(links)
                }
            }
            "Сканер"->scannerWorkspace(body,page)

            "Карта"->{
                section(body,"ГАЛАКТИКА ASTRAQUOR","100 звёздных систем · дальность: "+s.jumpRange+" переходов за прыжок")
                t.addButton(body,"КАРТА ТЕКУЩЕГО СЕКТОРА · 2D / 3D"){
                    AltairMap.show(t,body,s,changed,{open("Карта")},resume=resumeFlight,inspect=inspectMapContact)
                }
                val split=t.row().apply{gravity=android.view.Gravity.TOP}
                val mapPanel=detailPanel()
                var selected=s.sector
                val details=detailPanel()
                val current=t.text("",12f,t.muted,true)
                val destination=t.text("",18f,t.cyan,true)
                val status=t.text("",13f,t.muted)
                val confirm=t.goldButton("ПРЫЖОК"){}
                details.addView(t.text("НАВИГАЦИЯ",11f,t.gold,true))
                details.addView(current);details.addView(destination);details.addView(status)
                details.addView(t.text(if(s.homeCampaign.driveInstalled)"«"+LongRangeJumpDrive.TITLE+"» · без ворот · до "+s.jumpRange+" переходов за прыжок"
                    else "Сверхсветовой двигатель · без ворот. Выберите соседнюю систему.",12f,t.muted))
                t.addButton(details,"Карта месторождений"){open("Сканер")}
                details.addView(confirm,LinearLayout.LayoutParams(-1,t.dp(44)))
                fun refreshSelection(){
                    current.text="Текущий: "+s.sector
                    destination.text=selected
                    val target=GalaxyCatalog.get(selected)
                    val sky=GalaxyEnvironment.profile(target)
                    val route=GalaxyCatalog.route(s.sector,selected)
                    val jumps=(route.size-1).coerceAtLeast(0)
                    status.text=s.galaxyOwnership.owner(selected).label+" · "+target.type.label+"\nТуманность: "+sky.style.title+"\nЗвёзд: "+target.objects.count{it.kind.stellar}+
                        " · Планет: "+target.objects.count{!it.kind.stellar&&it.kind!=CelestialKind.MOON}+
                        " · Станций: "+target.stations.size+
                        "\n"+when{
                            selected==s.sector->"Вы находитесь здесь"
                            s.inJumpRange(selected)->if(jumps==1)"Один прыжок · доступно" else "Дальний прыжок · "+jumps+" переходов · доступно"
                            else->"Прыжков: "+((jumps+s.jumpRange-1)/s.jumpRange)+" · следующий: "+(route.getOrNull(s.jumpRange)?.name?:"—")
                        }
                    confirm.isEnabled=s.canJumpTo(selected)
                    confirm.text=if(selected==s.sector)"ТЕКУЩАЯ СИСТЕМА" else if(s.inJumpRange(selected))if(jumps>1)"ДАЛЬНИЙ ПРЫЖОК" else "ПРЫЖОК" else "ВНЕ ДАЛЬНОСТИ"
                }
                val map=SectorMap(t,selected,{s.sector},s.galaxyOwnership::owner,s.jumpRange){n->selected=n;refreshSelection()}
                mapPanel.addView(map.build(),LinearLayout.LayoutParams(-1,0,1f))
                val toolsRow=t.row()
                smallAction(toolsRow,"−"){map.scaleBy(.8f)};smallAction(toolsRow,"Обзор"){map.reset()};smallAction(toolsRow,"+"){map.scaleBy(1.25f)}
                mapPanel.addView(toolsRow)
                val legend=t.row()
                GalaxyOwner.values().forEach{owner->legend.addView(t.text("● "+owner.label,9f,owner.colour),LinearLayout.LayoutParams(0,-2,1f))}
                mapPanel.addView(legend)
                mapPanel.addView(t.text("Бирюзовый контур — в дальности прыжка · оранжевый — маршрут",10f,t.muted))
                split.addView(mapPanel,LinearLayout.LayoutParams(0,-1,3f).apply{rightMargin=t.dp(6)})
                val detailScroll=ScrollView(t.c).apply{isFillViewport=true;addView(details,FrameLayout.LayoutParams(-1,-2))}
                split.addView(detailScroll,LinearLayout.LayoutParams(0,-1,2f))
                body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
                confirm.setOnClickListener{
                    if(s.changeSector(selected)){changed();resumeFlight()}else notice("Прыжок недоступен. Проверьте стыковку и возвращение палубных аппаратов.")
                }
                refreshSelection()
            }
            "Настройки"->{
                section(body,"Интерфейс","Экспериментальное меню · обратимое переключение")
                body.addView(Switch(t.c).apply{
                    text="Интерфейс 2.0";setTextColor(t.white)
                    val prefs=t.c.getSharedPreferences("astraquor.interface",0)
                    isChecked=prefs.getBoolean("experimental",false)
                    setOnCheckedChangeListener{_,enabled->
                        prefs.edit().putBoolean("experimental",enabled).apply()
                        open("Титульный экран")
                    }
                })

                fun toggle(name:String,value:Boolean,action:(Boolean)->Unit){body.addView(Switch(t.c).apply{text=name;setTextColor(t.white);isChecked=value;setOnCheckedChangeListener{_,b->action(b);changed()}})}
                section(body,"Аудио и эффекты","Параметры сохраняются локально")
                toggle("Звук",s.sound){s.sound=it};toggle("Эффекты",s.effects){s.effects=it};toggle("Компактный HUD",s.compact){s.compact=it}
                audio?.let { mixer ->
                    val bars=mutableMapOf<String,SeekBar>()
                    val values=mutableMapOf<String,TextView>()
                    val checks=mutableMapOf<String,CheckBox>()
                    val mutes=mutableMapOf<String,CheckBox>()
                    fun refreshMixer(){
                        bars.forEach{(key,bar)->
                            val v=((if(key.startsWith("cat:"))mixer.categoryVolume(key.removePrefix("cat:")) else mixer.effectVolume(key))*100).toInt()
                            bar.progress=v;values[key]?.text="${v}%"
                        }
                    }
                    fun slider(bar:SeekBar, action:(Int)->Unit){
                        bar.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                            override fun onProgressChanged(b:SeekBar?,v:Int,fromUser:Boolean){if(fromUser)action(v)}
                            override fun onStartTrackingTouch(b:SeekBar?){}
                            override fun onStopTrackingTouch(b:SeekBar?){}
                        })
                    }
                    val masterLabel=t.text("Общая громкость · ${(mixer.masterVolume()*100).toInt()}%",14f,t.cyan)
                    body.addView(masterLabel)
                    val master=SeekBar(t.c).apply{max=100;progress=(mixer.masterVolume()*100).toInt()}
                    body.addView(master)
                    slider(master){v->mixer.setMasterVolume(v/100f);masterLabel.text="Общая громкость · ${v}%"}
                    val panels=mutableListOf<LinearLayout>()
                    mixer.categories.forEach{key->
                        val panel=t.column().apply{visibility=View.GONE;setPadding(t.dp(8),t.dp(4),t.dp(8),t.dp(6))}
                        panels.add(panel)
                        val effects=mixer.effects.filter{it.category==key}
                        body.addView(t.button((mixer.categoryLabels[key]?:key)+" · "+effects.size+" ▾"){
                            val show=panel.visibility!=View.VISIBLE
                            mixer.stopPreview()
                            panels.forEach{it.visibility=View.GONE}
                            if(show)panel.visibility=View.VISIBLE
                        })
                        body.addView(panel)
                        val catKey="cat:"+key
                        val catBar=SeekBar(t.c).apply{max=100;progress=(mixer.categoryVolume(key)*100).toInt()}
                        val catValue=t.text("${catBar.progress}%",12f,t.cyan)
                        val catRow=t.row()
                        catRow.addView(t.text("Категория",12f,t.white))
                        catRow.addView(catBar,LinearLayout.LayoutParams(0,-2,1f));catRow.addView(catValue)
                        val catCheck=CheckBox(t.c).apply{setTextColor(t.white);text="Связать";isChecked=mixer.isLinked(key)}
                        catRow.addView(catCheck);checks[catKey]=catCheck
                        catCheck.setOnCheckedChangeListener{_,v->mixer.setLinked(key,v)}
                        panel.addView(catRow);bars[catKey]=catBar;values[catKey]=catValue
                        slider(catBar){v->mixer.setVolume(key,v/100f);refreshMixer();effects.firstOrNull()?.paths?.firstOrNull()?.let{mixer.preview(it)}}
                        effects.forEach{effect->
                            val header=t.row()
                            header.addView(t.text(effect.title,13f,t.white,true),LinearLayout.LayoutParams(0,-2,1f))
                            val value=t.text("${(mixer.effectVolume(effect.id)*100).toInt()}%",12f,t.cyan)
                            header.addView(value);panel.addView(header)
                            var selected=0
                            val row=t.row()
                            val play=t.button("▶"){mixer.preview(effect.paths[selected])}
                            row.addView(play,LinearLayout.LayoutParams(t.dp(44),t.dp(36)))
                            val bar=SeekBar(t.c).apply{max=100;progress=(mixer.effectVolume(effect.id)*100).toInt()}
                            row.addView(bar,LinearLayout.LayoutParams(0,-2,1f))
                            val mute=CheckBox(t.c).apply{text="Тихо";setTextColor(t.white);isChecked=mixer.effectMuted(effect.id)}
                            val link=CheckBox(t.c).apply{text="Связать";setTextColor(t.white);isChecked=mixer.effectLinked(effect.id)}
                            row.addView(mute);row.addView(link);panel.addView(row)
                            bars[effect.id]=bar;values[effect.id]=value;checks[effect.id]=link;mutes[effect.id]=mute
                            mute.setOnCheckedChangeListener{_,v->mixer.setEffectMuted(effect.id,v);mixer.preview(effect.paths[selected])}
                            link.setOnCheckedChangeListener{_,v->mixer.setEffectLinked(effect.id,v)}
                            slider(bar){v->mixer.setEffectVolume(effect.id,v/100f);refreshMixer();mixer.preview(effect.paths[selected])}
                            if(effect.paths.size>1){
                                val variants=android.widget.Spinner(t.c)
                                variants.adapter=android.widget.ArrayAdapter(t.c,android.R.layout.simple_spinner_dropdown_item,effect.paths.map{it.substringAfterLast('/').removeSuffix(".ogg")})
                                variants.onItemSelectedListener=object:android.widget.AdapterView.OnItemSelectedListener{
                                    override fun onItemSelected(parent:android.widget.AdapterView<*>?,view:View?,position:Int,id:Long){selected=position}
                                    override fun onNothingSelected(parent:android.widget.AdapterView<*>?){}
                                }
                                panel.addView(variants)
                            }
                        }
                    }
                    body.addView(t.button("Остановить прослушивание"){mixer.stopPreview()})
                    body.addView(t.button("Экспорт звукового профиля"){
                        val clipboard=t.c.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("ASTRAQUOR audio",mixer.exportProfile()))
                        notice("Звуковой профиль скопирован")
                    })
                    body.addView(t.button("Сбросить настройки звука"){
                        mixer.stopPreview()
                        mixer.categories.forEach{key->mixer.setLinked(key,false);checks["cat:"+key]?.isChecked=false}
                        mixer.categories.forEach{key->mixer.setVolume(key,if(key=="music") .45f else .75f)}
                        mixer.effects.forEach{e->mixer.setEffectLinked(e.id,false);mixer.setEffectMuted(e.id,false);mixer.setEffectVolume(e.id,1f);checks[e.id]?.isChecked=false;mutes[e.id]?.isChecked=false}
                        mixer.setMasterVolume(1f);master.progress=100;masterLabel.text="Общая громкость · 100%";refreshMixer()
                    })
                }
                section(body,"Графика","Профиль качества")
                val qualities=listOf("Низкая","Средняя","Высокая")
                tabs(body,qualities,qualities.indexOf(s.quality).coerceAtLeast(0)){s.quality=qualities[it];update(page)}
                body.addView(t.text("Настройки сохраняются автоматически.",12f,t.muted))
            }
        }
        return frame
    }
}

/** Isolated opt-in interface. Existing screens and game actions are reused. */
private class ExperimentalMenu(private val t:Theme,private val s:GameState,
    private val open:(String)->Unit,private val flight:()->Unit){
    private fun panel()=t.column().apply{
        background=t.panel(0xef101c29.toInt());setPadding(t.dp(6),t.dp(5),t.dp(6),t.dp(5))
    }
    private fun shell():Pair<FrameLayout,LinearLayout>{
        val root=FrameLayout(t.c)
        root.addView(MenuSky(t),FrameLayout.LayoutParams(-1,-1))
        val body=t.column().apply{setPadding(t.dp(5),t.dp(4),t.dp(5),t.dp(4))}
        root.addView(body,FrameLayout.LayoutParams(-1,-1))
        return root to body
    }
    private fun action(parent:LinearLayout,label:String,enabled:Boolean=true,run:()->Unit){
        parent.addView(t.button(label,run).apply{isEnabled=enabled;textSize=12f},
            LinearLayout.LayoutParams(-1,t.compactHeight(38,30)).apply{bottomMargin=t.dp(3)})
    }
    private fun column(parent:LinearLayout,weight:Float):LinearLayout{
        val content=panel()
        val scroll=ScrollView(t.c).apply{isFillViewport=true;addView(content)}
        parent.addView(scroll,LinearLayout.LayoutParams(0,-1,weight).apply{setMargins(t.dp(2),0,t.dp(2),0)})
        return content
    }
    private fun heading(parent:LinearLayout,label:String){
        parent.addView(t.text(label,14f,t.orange,true))
    }
    private fun preview(parent:LinearLayout){
        parent.addView(ShipPreview(t,0,4,com.astraquor.game.render.ArkonM7.preview(s.turretSlots)),
            LinearLayout.LayoutParams(-1,t.compactHeight(180,120)))
    }
    private fun meter(parent:LinearLayout,label:String,value:Int,max:Int,color:Int){
        parent.addView(t.text("$label  $value / $max",11f,t.white,true))
        parent.addView(HudMeter(t,color,max.coerceAtLeast(1)).apply{this.value=value},
            LinearLayout.LayoutParams(-1,t.dp(6)).apply{bottomMargin=t.dp(4)})
    }
    fun title(saved:Boolean,checkpoint:Boolean,test:Boolean,newGame:()->Unit,load:()->Unit,toggleTest:()->Unit):View{
        val root=FrameLayout(t.c)
        root.addView(MenuSky(t),FrameLayout.LayoutParams(-1,-1))
        val planet=object:View(t.c){
            private val paint=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            override fun onDraw(canvas:android.graphics.Canvas){
                val x=width*.82f;val y=height*.42f;val r=height*.36f
                if(r<=0f)return
                paint.shader=android.graphics.RadialGradient(x-r*.35f,y-r*.35f,r*1.45f,
                    intArrayOf(0xff668ca5.toInt(),0xff304d65.toInt(),0xff101e2d.toInt()),null,android.graphics.Shader.TileMode.CLAMP)
                canvas.drawCircle(x,y,r,paint);paint.shader=null
                paint.color=0x554e8cb5;paint.style=android.graphics.Paint.Style.STROKE;paint.strokeWidth=2f
                canvas.drawCircle(x,y,r,paint);paint.style=android.graphics.Paint.Style.FILL
            }
        }
        root.addView(planet,FrameLayout.LayoutParams(-1,-1))
        val ship=ShipPreview(t,0,4,com.astraquor.game.render.ArkonM7.preview(s.turretSlots))
        val logo=t.column()
        logo.addView(t.text("ASTRAQUOR",28f,t.white,true).apply{letterSpacing=.20f;includeFontPadding=false})
        logo.addView(t.text("ЭКСПЕДИЦИЯ ЧЕЛОВЕЧЕСТВА",10f,t.orange,true).apply{letterSpacing=.12f})
        val info=t.column().apply{background=t.panel(0xe60b1420.toInt());setPadding(t.dp(8),t.dp(4),t.dp(8),t.dp(4))}
        info.addView(t.text(if(test)"ПОЛИГОН" else "ТЕКУЩАЯ ЭКСПЕДИЦИЯ",10f,t.orange,true))
        info.addView(t.text("Аркон-М7",15f,t.white,true))
        info.addView(t.text(if(saved)s.sector+" · Корпус "+(s.hp*100/24800)+"%" else "Новая экспедиция",11f,t.muted))
        val nav=t.row()
        fun button(label:String,enabled:Boolean=true,primary:Boolean=false,run:()->Unit){
            nav.addView(t.button(label,run).apply{
                isEnabled=enabled;textSize=11f;maxLines=1
                if(primary){background=t.buttonSurface(t.orange,true);setTextColor(t.orange)}
            },LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(t.dp(2),0,t.dp(2),0)})
        }
        button("ПРОДОЛЖИТЬ",saved,true){open("Главное меню")}
        button("НОВАЯ ИГРА",run=newGame)
        button("ЗАГРУЗИТЬ",checkpoint,run=load)
        button(if(test)"ВЫХОД" else "ПОЛИГОН",run=toggleTest)
        button("НАСТРОЙКИ"){open("Настройки")}
        root.addView(ship,FrameLayout.LayoutParams(1,1))
        root.addView(logo,FrameLayout.LayoutParams(-2,-2))
        root.addView(info,FrameLayout.LayoutParams(-2,-2))
        root.addView(nav,FrameLayout.LayoutParams(1,1))
        root.addOnLayoutChangeListener{_,left,top,right,bottom,oldLeft,oldTop,oldRight,oldBottom->
            val w=right-left;val h=bottom-top
            if(w<=0||h<=0||(w==oldRight-oldLeft&&h==oldBottom-oldTop))return@addOnLayoutChangeListener
            fun place(v:View,x:Float,y:Float,ww:Float,hh:Float){
                v.layoutParams=FrameLayout.LayoutParams(if(ww<0)-2 else (w*ww).toInt(),if(hh<0)-2 else (h*hh).toInt()).apply{
                    leftMargin=(w*x).toInt();topMargin=(h*y).toInt()
                }
            }
            place(ship,.28f,.19f,.40f,.65f)
            place(logo,.06f,.065f,-1f,-1f)
            place(info,.032f,.675f,.30f,-1f)
            place(nav,.03f,.875f,.94f,.085f)
        }
        return root
    }
    fun command(save:()->Boolean,test:Boolean):View{
        val (root,body)=shell()
        fun surface(fill:Int=0xff101b28.toInt(),edge:Int=0xffb46d30.toInt())=t.panel(fill,edge)
        fun flat(label:String,selected:Boolean=false,run:()->Unit)=tabletButton(t,label,selected,run).apply{maxLines=1}
        fun strip(items:List<Pair<String,()->Unit>>,selected:Int=-1):LinearLayout{
            val row=t.row()
            items.forEachIndexed{i,item->row.addView(flat(item.first,i==selected,item.second),
                LinearLayout.LayoutParams(0,t.compactHeight(34,25),1f).apply{setMargins(t.dp(1),t.dp(2),t.dp(1),t.dp(2))})}
            return row
        }
        val tablet=TabletNav(t,open,"Главное меню")
        fun card(label:String,page:String)=t.iconButton(label,t.navGlyph(page)){open(page)}.apply{background=t.panel();textSize=11f;maxLines=2}
        fun side(items:List<Pair<String,String>>)=t.column().apply{
            items.forEach{(label,page)->addView(card(label,page),LinearLayout.LayoutParams(-1,0,1f).apply{setMargins(t.dp(2),t.dp(2),t.dp(2),t.dp(2))})}
        }
        val header=t.row().apply{background=t.panel()}
        header.addView(tablet.action("Полёт","Полёт",flight),LinearLayout.LayoutParams(t.dp(88),t.compactHeight(30,25)))
        header.addView(t.text(s.sector+" · "+s.credits+" кр.",10f,t.gold),LinearLayout.LayoutParams(0,-2,1f))
        header.addView(tablet.action("Сохранить","Сохранить"){save();Unit},LinearLayout.LayoutParams(t.dp(100),t.compactHeight(30,25)))
        body.addView(FlightBrand(t),LinearLayout.LayoutParams(-1,t.dp(18)))
        body.addView(header)
        val workspace=t.row().apply{gravity=android.view.Gravity.TOP}
        workspace.addView(tablet.side(true),LinearLayout.LayoutParams(t.dp(116),-1))
        val ship=t.column().apply{background=surface();setPadding(t.dp(5),t.dp(4),t.dp(5),t.dp(4))}
        heading(ship,"АРКОН-М7")
        ship.addView(t.text("ФЛАГМАН · XL · УРОВЕНЬ "+s.combatRating.level+"/100",10f,t.muted))
        ship.addView(ShipPreview(t,0,4,com.astraquor.game.render.ArkonM7.preview(s.turretSlots)),LinearLayout.LayoutParams(-1,0,1f))
        ship.addView(t.text("ИНТЕРАКТИВНАЯ 3D-МОДЕЛЬ",9f,t.muted))
        workspace.addView(ship,LinearLayout.LayoutParams(0,-1,1.4f).apply{rightMargin=t.dp(4)})
        val right=t.column()
        val scroll=ScrollView(t.c).apply{isFillViewport=true;addView(right)}
        val stats=t.column().apply{background=surface();setPadding(t.dp(4),t.dp(3),t.dp(4),t.dp(3))}
        heading(stats,"СОСТОЯНИЕ СИСТЕМ")
        fun status(label:String,value:Int,max:Int,color:Int){
            val line=t.row()
            line.addView(t.text(label,10f,t.white),LinearLayout.LayoutParams(0,-2,1f))
            line.addView(t.text(((value.toLong()*100/max.coerceAtLeast(1)).coerceIn(0,100)).toString()+"%",10f,color))
            stats.addView(line)
            stats.addView(HudMeter(t,color,max.coerceAtLeast(1)).apply{this.value=value},LinearLayout.LayoutParams(-1,t.dp(4)))
        }
        status("Корпус",s.hp,24800,0xff50cda3.toInt())
        status("Броня",s.armor,s.maxArmor,t.gold)
        status("Щиты",s.shield,s.maxShield,t.shield)
        status("Энергия",s.energy,s.maxEnergy,0xffb99bef.toInt())
        right.addView(stats)
        fun tiles(items:List<Triple<String,String,String>>){
            val row=t.row()
            items.forEach{item->
                val tile=t.column().apply{background=surface(0xff142331.toInt());setPadding(t.dp(3),t.dp(3),t.dp(3),t.dp(3));setOnClickListener{open(item.third)}}
                tile.addView(t.text(item.first,9f,t.orange,true))
                tile.addView(t.text(item.second,10f,t.white).apply{maxLines=2})
                row.addView(tile,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(t.dp(1),t.dp(2),t.dp(1),0)})
            }
            right.addView(row)
        }
        tiles(listOf(Triple("ТРЮМ",CargoHold.massText(s.cargoHold.massKg),"Грузовой трюм"),Triple("ПРОИЗВОДСТВО",s.productionGoals.count{it>0}.toString()+" целей","Бортовой ИИ")))
        tiles(listOf(Triple("АНГАР","Аппараты","Дроны"),Triple("ТЕКУЩАЯ ЦЕЛЬ",s.navigationContact?.name?:"Не выбрана","Сканер")))
        if(test)right.addView(t.text("ТЕСТОВЫЙ РЕЖИМ",9f,t.gold,true))
        workspace.addView(scroll,LinearLayout.LayoutParams(0,-1,1f))
        workspace.addView(tablet.side(false),LinearLayout.LayoutParams(t.dp(116),-1))
        body.addView(workspace,LinearLayout.LayoutParams(-1,0,1f))
        body.addView(tablet.bottom())

        return root
    }
}
