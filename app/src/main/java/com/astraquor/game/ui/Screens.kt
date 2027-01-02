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

internal class MissileCardArt(t:Theme,private val kind:Int):android.view.View(t.c){
    private val p=android.graphics.Paint(3)
    override fun onDraw(c:android.graphics.Canvas){
        super.onDraw(c)
        drawMissileCard(c,width,height,kind,p)
    }
}
internal fun drawMissileCard(c:android.graphics.Canvas,width:Int,height:Int,kind:Int,p:android.graphics.Paint){
        if(width<=0||height<=0)return
        val scale=minOf(width/160f,height/90f)
        c.save();c.translate(width/2f,height/2f);c.scale(scale,scale);c.rotate(-23f)
        val colors=intArrayOf(0xff55dcff.toInt(),0xffffb44b.toInt(),0xffff623d.toInt(),0xffc77aff.toInt(),0xff7affdf.toInt())
        val h=floatArrayOf(6f,10f,18f,12f,15f)[kind]
        val length=floatArrayOf(68f,70f,61f,59f,52f)[kind]
        fun shape(color:Int,vararg a:Float){
            p.shader=null;p.color=color;val path=android.graphics.Path();path.moveTo(a[0],a[1]);for(i in 2 until a.size step 2)path.lineTo(a[i],a[i+1]);path.close();c.drawPath(path,p)
        }
        val shade=0xff354958.toInt()
        when(kind){
            0->shape(shade,-length,-h,-length-3,-h-10,-length+18,-h,-length+18,h,-length-3,h+10,-length,h)
            1->shape(shade,-length+5,-h,-length+5,-h-14,-length+30,-h,-length+30,h,-length+5,h+14,-length+5,h)
            2->shape(shade,-length,-h,-length-3,-h-10,-length+32,-h,-length+32,h,-length-3,h+10,-length,h)
            3->shape(shade,-length,-h,-length+8,-h-12,-length+27,-h,-length+27,h,-length+8,h+12,-length,h)
            else->shape(shade,-25f,-h,-18f,-h-11,19f,-h-11,32f,-h,32f,h,19f,h+11,-18f,h+11,-25f,h)
        }
        val nose=floatArrayOf(25f,22f,17f,26f,20f)[kind]
        val body=android.graphics.Path().apply{moveTo(-length,-h);lineTo(length-nose,-h);lineTo(length,0f);lineTo(length-nose,h);lineTo(-length,h);close()}
        p.shader=android.graphics.LinearGradient(0f,-h,0f,h,intArrayOf(0xffdbe4e8.toInt(),0xff8096a5.toInt(),0xff314451.toInt(),0xff617886.toInt()),null,android.graphics.Shader.TileMode.CLAMP)
        c.drawPath(body,p);p.shader=null
        shape(colors[kind],length-nose,-h,length,0f,length-nose,h)
        p.color=0xff23343f.toInt();c.drawRect(-length,-h,-length+8,h,p)
        p.color=colors[kind];c.drawRect(-length+8,-h+1,-length+12,h-1,p)
        p.color=colors[kind];c.drawRect(-24f,-h,-17f,h,p)
        if(kind==2){
            shape(0xff687d8c.toInt(),-13f,-h-3,22f,-h-3,29f,-h+5,-15f,-h+5)
            shape(0xff43596b.toInt(),-13f,h+3,22f,h+3,29f,h-5,-15f,h-5)
        }else if(kind==3){
            p.color=0xff27213a.toInt();c.drawRoundRect(-12f,-h+1,28f,h-1,3f,3f,p)
            p.color=colors[kind];for(x in -8..24 step 8)c.drawRect(x.toFloat(),-h+2,x+3f,h-2,p)
        }else if(kind==4){
            shape(colors[kind],-18f,-h-9,18f,-h-9,27f,-h,-25f,-h)
            shape(0xff4ba99e.toInt(),-18f,h+9,18f,h+9,27f,h,-25f,h)
            p.color=0xff1a3138.toInt();c.drawRect(-5f,-h,4f,h,p)
        }
        c.restore()
}
internal class TabletGlyph(private val kind:String,private val color:Int):android.graphics.drawable.Drawable(){
    private val p=android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply{style=android.graphics.Paint.Style.STROKE;strokeWidth=1.5f;strokeCap=android.graphics.Paint.Cap.ROUND;strokeJoin=android.graphics.Paint.Join.ROUND}
    override fun draw(c:android.graphics.Canvas){
        c.save();c.translate(bounds.left.toFloat(),bounds.top.toFloat());c.scale(bounds.width()/24f,bounds.height()/24f);p.color=color
        fun line(vararg v:Float){val path=android.graphics.Path();path.moveTo(v[0],v[1]);for(i in 2 until v.size step 2)path.lineTo(v[i],v[i+1]);c.drawPath(path,p)}
        fun circle(x:Float,y:Float,r:Float){c.drawCircle(x,y,r,p)}
        fun rect(x:Float,y:Float,r:Float,d:Float){c.drawRect(x,y,r,d,p)}
        when(kind){
            "Ангар"-> {line(3f,12f,12f,3f,21f,12f,21f,21f,3f,21f,3f,12f);rect(9f,13f,15f,21f)}
            "Наука"->{line(9f,3f,15f,3f);line(10f,3f,10f,9f,4f,19f,5f,21f,19f,21f,20f,19f,14f,9f,14f,3f);line(7f,15f,17f,15f);circle(10f,18f,1f);circle(14f,17f,1f)}
            "Исследование оружия"->{rect(3f,18f,21f,21f);line(6f,18f,6f,12f,9f,9f,16f,9f,19f,12f,19f,18f);rect(10f,5f,13f,12f);rect(15f,3f,18f,12f)}
            "Реактор исследования"->{circle(12f,12f,9f);line(13f,4f,7f,13f,12f,13f,11f,20f,17f,10f,12f,10f,13f,4f)}
            "Модуль исследования"->{rect(6f,6f,18f,18f);rect(9f,9f,15f,15f);for(i in listOf(8f,12f,16f)){line(i,2f,i,6f);line(i,18f,i,22f);line(2f,i,6f,i);line(18f,i,22f,i)}}
            "Вооружение"->{circle(12f,12f,7f);line(12f,2f,12f,8f);line(12f,16f,12f,22f);line(2f,12f,8f,12f);line(16f,12f,22f,12f)}
            "Генераторы щитов"->line(12f,3f,21f,6f,20f,14f,16f,19f,12f,22f,8f,19f,4f,14f,3f,6f,12f,3f)
            "Двигатели"->{line(8f,3f,16f,3f,19f,15f,5f,15f,8f,3f);line(8f,18f,8f,21f);line(12f,18f,12f,23f);line(16f,18f,16f,21f)}
            "Дроны"->{rect(9f,9f,15f,15f);for(x in listOf(5f,19f))for(y in listOf(5f,19f)){circle(x,y,3f);line(x,y,12f,12f)}}
            "Ангарные отсеки"->line(12f,2f,15f,10f,22f,17f,15f,16f,15f,21f,12f,19f,9f,21f,9f,16f,2f,17f,9f,10f,12f,2f)
            "Бортовой ИИ"->{line(3f,21f,3f,11f,9f,15f,9f,10f,15f,14f,15f,4f,20f,4f,21f,21f,3f,21f);line(7f,18f,9f,18f);line(13f,18f,15f,18f)}
            "Экипаж"->{circle(12f,7f,4f);line(4f,21f,4f,17f,8f,13f,16f,13f,20f,17f,20f,21f,4f,21f)}
            "Журнал"->{rect(5f,3f,20f,21f);line(8f,3f,8f,21f);line(11f,8f,17f,8f);line(11f,12f,17f,12f);line(11f,16f,17f,16f)}
            "Фракции"->{circle(12f,5f,3f);circle(5f,18f,3f);circle(19f,18f,3f);line(10f,8f,6f,15f);line(14f,8f,18f,15f);line(8f,18f,16f,18f)}
            "Карта","Карта сектора"->{line(3f,5f,9f,3f,15f,6f,21f,4f,21f,19f,15f,21f,9f,18f,3f,20f,3f,5f);line(9f,3f,9f,18f);line(15f,6f,15f,21f)}
            "Звезда"->{circle(12f,12f,4f);for(i in 0..7){val a=i*Math.PI/4;line(12f+7f*kotlin.math.cos(a).toFloat(),12f+7f*kotlin.math.sin(a).toFloat(),12f+10f*kotlin.math.cos(a).toFloat(),12f+10f*kotlin.math.sin(a).toFloat())}}
            "Планета"->{circle(12f,12f,7f);c.save();c.rotate(-30f,12f,12f);c.drawOval(1f,9f,23f,15f,p);c.restore()}
            "Станция"->{rect(8f,8f,16f,16f);rect(2f,9f,6f,15f);rect(18f,9f,22f,15f);line(6f,12f,8f,12f);line(16f,12f,18f,12f);line(12f,2f,12f,8f);line(12f,16f,12f,22f)}
            "Туманность"->{c.drawOval(3f,7f,14f,17f,p);c.drawOval(10f,4f,21f,14f,p);circle(18f,18f,2f)}
            "Система"->{circle(12f,12f,9f);circle(12f,12f,3f);circle(19f,6f,2f)}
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
/** Menu-only surfaces: the flight HUD keeps its existing theme. */
internal fun menuSurface(t:Theme,selected:Boolean=false,root:Boolean=false):android.graphics.drawable.Drawable =
    android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR,
        if(root)intArrayOf(0xff101c29.toInt(),0xff080e15.toInt()) else if(selected)intArrayOf(0xff483020.toInt(),0xff261d19.toInt()) else intArrayOf(0xff172737.toInt(),0xff101a25.toInt())).apply{
        cornerRadius=t.dp(5).toFloat()
        setStroke(t.dp(1),if(selected||root)0xffb7834f.toInt() else 0xff304453.toInt())
    }
internal fun tabletButton(t:Theme,label:String,selected:Boolean=false,run:()->Unit)=t.button(label,run).apply{
    background=android.graphics.drawable.StateListDrawable().apply{
        addState(intArrayOf(-android.R.attr.state_enabled),t.panel(0xff151b24.toInt(),0xff31424d.toInt()))
        addState(intArrayOf(android.R.attr.state_pressed),menuSurface(t,true))
        addState(intArrayOf(),menuSurface(t,selected))
    }
    setTextColor(android.content.res.ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled),intArrayOf()),intArrayOf(0xff82929f.toInt(),if(selected)0xffffb96d.toInt() else t.white)))
    textSize=11f; setPadding(t.dp(3),0,t.dp(3),0);maxLines=2
}
internal fun scienceBalance(t:Theme,s:GameState)=t.text(s.technology.data.toString()+" ОН",13f,t.cyan,true).apply{
    val glyph=TabletGlyph("Наука",t.cyan);glyph.setBounds(0,0,t.dp(16),t.dp(16))
    setCompoundDrawables(glyph,null,null,null);compoundDrawablePadding=t.dp(3)
    setPadding(0,0,t.dp(10),0);maxLines=1
    contentDescription="Научные очки: "+s.technology.data
    WorkshopLineUi.watch(this){
        val value=s.technology.data.toString()+" ОН"
        if(text.toString()!=value){text=value;contentDescription="Научные очки: "+s.technology.data}
    }
}
internal class TabletNav(private val t:Theme,private val open:(String)->Unit,private val page:String,private val flight:(()->Unit)?=null,private val state:GameState?=null){
    private val left=listOf("Корабль" to "Ангар","Вооружение" to "Вооружение","Защита" to "Генераторы щитов","Двигатели" to "Двигатели","Журнал" to "Журнал")
    private val right=listOf("Дроны" to "Дроны","Авиация" to "Ангарные отсеки","Производство" to "Бортовой ИИ","Экипаж" to "Экипаж","Фракции" to "Фракции")
    private val lower=listOf("Карта" to "Карта сектора","Задания" to "Задания","Трюм" to "Грузовой трюм","Настройки" to "Настройки")
    private val groups=listOf(listOf("Ангар","Модули","Улучшения","Реакторы","Инвентарь"),listOf("Вооружение","Ракеты"),listOf("Генераторы щитов","Бронепластины"),listOf("Двигатели"),listOf("Журнал","База данных"),listOf("Дроны"),listOf("Ангарные отсеки","Палубная группа","Модернизация авиации"),listOf("Бортовой ИИ","План производства","Производственные линии","Переработка","Лаборатория"),listOf("Экипаж"),listOf("Фракции"),listOf("Карта сектора","Карта","Сканер","Сканеры"),listOf("Задания"),listOf("Грузовой трюм","Склад","Распределение трюма"),listOf("Настройки","Звук","Звуковые эффекты","Управление","Полигон"))
    private val all=left+right+lower
    private val active=groups.indexOfFirst{page in it}
    private fun short(dest:String)=when(dest){
        "Вооружение"->"Турели";"Генераторы щитов"->"Щиты";"Бронепластины"->"Броня";"Бортовой ИИ"->"Чертежи";"План производства"->"План ИИ";"Производственные линии"->"Линии";"Ангарные отсеки"->"Отсеки";"Палубная группа"->"3D-осмотр";"Модернизация авиации"->"Модернизация";"Грузовой трюм"->"Трюм";"Распределение трюма"->"Отсеки";"Магазин"->"Торговля";"Звуковые эффекты"->"Эффекты";"Карта сектора"->"Сектор";"Карта"->"Галактика";"Сканер"->"Ресурсы";"Сканеры"->"Сканеры";else->dest
    }
    val railWidth get()=t.dp((t.c.resources.configuration.screenWidthDp*.115f).toInt().coerceIn(70,104))
    fun action(label:String,dest:String,run:()->Unit)=tabletButton(t,label,all.getOrNull(active)?.second==dest,run).apply{
        tutorial("nav:$dest")
        val icon=TabletGlyph(dest,0xffffb96d.toInt());icon.setBounds(0,0,t.dp(15),t.dp(15))
        setCompoundDrawables(icon,null,null,null);compoundDrawablePadding=t.dp(3)
        textSize=10.5f;maxLines=2
    }
    private fun card(label:String,dest:String,vertical:Boolean)=badge(action(label,dest){if(page!=dest)open(dest)}.apply{
        if(vertical){
            val icon=TabletGlyph(dest,0xffffb96d.toInt());icon.setBounds(0,0,t.dp(22),t.dp(22))
            setCompoundDrawables(null,icon,null,null);compoundDrawablePadding=t.dp(4)
            gravity=android.view.Gravity.CENTER;setPadding(t.dp(2),t.dp(4),t.dp(2),t.dp(3))
        }
    },dest,true)
    private fun badge(button:View,dest:String,aggregate:Boolean):View{
        val s=state?:return button
        val frame=FrameLayout(t.c);frame.addView(button,FrameLayout.LayoutParams(-1,-1))
        val dot=View(t.c).apply{background=android.graphics.drawable.GradientDrawable().apply{shape=android.graphics.drawable.GradientDrawable.OVAL;setColor(0xffff454b.toInt())};isClickable=false;importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO}
        frame.addView(dot,FrameLayout.LayoutParams(t.dp(7),t.dp(7),android.view.Gravity.TOP or android.view.Gravity.END).apply{topMargin=t.dp(5);rightMargin=t.dp(5)})
        val pages=if(aggregate)groups.firstOrNull{dest in it}?:listOf(dest) else listOf(dest)
        fun refresh(){dot.visibility=if(pages.any{s.commandNews(it)})View.VISIBLE else View.GONE}
        refresh();WorkshopLineUi.watch(frame,::refresh);return frame
    }
    fun side(isLeft:Boolean)=t.column().apply{
        (if(isLeft)this@TabletNav.left else this@TabletNav.right).forEach{(label,dest)->addView(card(label,dest,true),LinearLayout.LayoutParams(-1,0,1f).apply{setMargins(t.dp(1),t.dp(2),t.dp(1),t.dp(2))})}
    }
    fun bottom()=t.row().apply{
        lower.forEach{(label,dest)->addView(card(label,dest,false),LinearLayout.LayoutParams(0,t.compactHeight(37,30),1f).apply{setMargins(t.dp(2),t.dp(3),t.dp(2),0)})}
        flight?.let{resume->addView(t.goldButton("▶ Полёт",resume).apply{textSize=11f;tutorial("flight")},LinearLayout.LayoutParams(0,t.compactHeight(37,30),1.1f).apply{setMargins(t.dp(2),t.dp(3),t.dp(2),0)})}
    }
    fun subnav():LinearLayout?{
        val group=groups.getOrNull(active)?:return null
        if(group.size<2)return null
        return t.row().apply{group.forEach{dest->addView(badge(tabletButton(t,short(dest),dest==page){if(dest!=page)open(dest)}.tutorial("nav:$dest"),dest,false),LinearLayout.LayoutParams(0,t.compactHeight(31,26),1f).apply{setMargins(t.dp(1),0,t.dp(1),t.dp(3))})}}
    }
    fun header(credits:Int,back:()->Unit,save:(()->Unit)?=null,creditView:TextView?=null,sector:String="",scienceView:TextView?=null)=t.row().apply{
        background=menuSurface(t);setPadding(t.dp(5),0,t.dp(3),0)
        val brand=t.column().apply{
            gravity=android.view.Gravity.CENTER_VERTICAL
            addView(t.text("ASTRAQUOR",16f,0xffffb96d.toInt(),true).apply{letterSpacing=.12f})
            addView(t.text("АРКОН-М7  /  КОМАНДНЫЙ ИНТЕРФЕЙС",8f,0xff94aab9.toInt()).apply{maxLines=1})
            setOnClickListener{if(page!="Главное меню")open("Главное меню")}
        }
        addView(brand,LinearLayout.LayoutParams(0,-1,0.9f))
        val section=t.column().apply{
            gravity=android.view.Gravity.CENTER_VERTICAL
            val title=when(page){"Вооружение"->"Турели";"Генераторы щитов"->"Щиты";"Бронепластины"->"Броня";"Главное меню"->"Командный центр";"Магазин"->"Торговый зал";"Карта"->"Галактика";"Сканер"->"Разведка ресурсов";"Бортовой ИИ"->"Производство · Чертежи";"План производства"->"Производство · План ИИ";"Производственные линии"->"Производство · Линии";"Переработка"->"Производство · Переработка";"Лаборатория"->"М7 · Лаборатория";else->page}
            addView(t.text(title,15f,t.white,true).apply{maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END})
            addView(t.text("Местонахождение: система "+sector,9f,0xff94aab9.toInt()).apply{maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END;if(android.os.Build.VERSION.SDK_INT>=26)setAutoSizeTextTypeUniformWithConfiguration(7,9,1,android.util.TypedValue.COMPLEX_UNIT_SP)})
        }
        addView(section,LinearLayout.LayoutParams(0,-1,1.45f))
        scienceView?.let{addView(it,LinearLayout.LayoutParams(-2,-2))}
        addView(creditView?:t.text("◈ "+credits+" кр.",13f,t.gold,true),LinearLayout.LayoutParams(-2,-2))
        save?.let{action->addView(tabletButton(t,"Сохранить",false,action),LinearLayout.LayoutParams(t.dp(76),-1))}
        addView(tabletButton(t,"Главная"){open("Главное меню")},LinearLayout.LayoutParams(t.dp(65),-1))
        addView(tabletButton(t,"Назад",false,back),LinearLayout.LayoutParams(t.dp(59),-1))
    }
}

class Screens(private val t:Theme,private val s:GameState,private val open:(String)->Unit,private val close:()->Unit,private val changed:()->Unit,private val resumeFlight:()->Unit,private val saveGame:()->Boolean,private val hasSave:()->Boolean,private val hasCheckpoint:()->Boolean,private val loadCheckpoint:()->Unit,private val toggleTest:()->Unit,private val testMode:Boolean,private val inspectMapContact:(Int)->Unit={},private val inspectTestAnomaly:(ResearchSite)->Unit={},private val inspectTestStation:(Int)->Unit={},private val audio:com.astraquor.game.audio.AudioManager?=null,private val startNewCampaign:()->Unit={s.newGame();changed();open("Главное меню")}){
    private var crewChoice=0
    private var crewDossierTab=0
    private var missionChoice=0
    private var missionArchiveDetail=false
    private var contractFilter=0
    private var cargoChoice=0
    private var audioCategory=0
    private var droneTab=0
    private var weaponChoice=0
    private var cargoTab=0
    private var warehouseTab=4
    private var warehouseChoice=0
    private val equipmentChoice=mutableMapOf<String,Int>()
    private var recyclingChoice:M7Recycling.Key?=null
    private var productionChoice=0
    private var productionFilter=0
    private val productionPages=mutableMapOf<String,Int>()
    private var journalTab="Все"
    private var objectGroup=0
    private var objectChoice=0
    private var moduleTab=0
    private var selectedModule=0
    private var selectedMount=0
    private var hangarDeck=0
    private var hangarCraft=1
    private var anomalyTestTab=0
    private var factionTab=0
    private val factionBannerArt by lazy{FactionBannerArt(t)}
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
    private fun missionSpeaker(body:LinearLayout,node:StoryCampaign.Node,campaign:String){
        val speaker=node.speaker
        val asset=DialoguePortraits.campaign(campaign,speaker,s.storyCampaign.scoutFaction,s.storyCampaign.interceptorFaction)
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
            if(!view.isAttachedToWindow||!child.isAttachedToWindow)return@post
            var parent=child.parent
            while(parent!=null&&parent!==view)parent=parent.parent
            if(parent!==view)return@post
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
    private fun statBar(parent:LinearLayout,name:String,value:Int,maxValue:Int,color:Int){
        val label=t.row()
        label.addView(t.text(name,12f,t.muted),LinearLayout.LayoutParams(0,-2,1f))
        label.addView(t.text("$value / $maxValue",11f,color,true))
        parent.addView(label)
        parent.addView(HudMeter(t,color,maxValue).apply{this.value=value;contentDescription=name+": "+value+" / "+maxValue},LinearLayout.LayoutParams(-1,t.dp(6)))
    }
    private fun detailPanel()=t.column().apply{
        background=menuSurface(t);setPadding(t.dp(6),t.dp(4),t.dp(6),t.dp(4))
    }
    private fun playerDiplomacyPanel(parent:LinearLayout,onlyFaction:Int?=null){
        val info=t.column()
        val factions=if(onlyFaction!=null)listOf(onlyFaction) else (0..3).toList()
        val positive=0xff70e5a8.toInt();val negative=0xffff777d.toInt()
        fun render(){
            info.removeAllViews()
            for(i in factions){
                val score=s.playerDiplomacy.reputation(i)
                val standing=s.playerDiplomacy.standing(i)
                val color=ReputationMeter.color(standing)
                val contact=s.canContactFaction(i)
                val access=s.playerDiplomacy.tradeAccess(i)
                val card=detailPanel()
                val name=t.row().apply{gravity=android.view.Gravity.CENTER_VERTICAL}
                if(onlyFaction==null)name.addView(factionTitle(i,Catalog.factions[i].name,14f),LinearLayout.LayoutParams(0,-2,1f))
                else name.addView(t.text(standing.label,14f,color,true),LinearLayout.LayoutParams(0,-2,1f))
                name.addView(t.text((if(onlyFaction==null)standing.label+" · " else "")+(if(score>0)"+" else "")+score,13f,color,true))
                card.addView(name)
                card.addView(ReputationMeter(t,score,color),LinearLayout.LayoutParams(-1,t.dp(7)))
                val status=t.row().apply{gravity=android.view.Gravity.CENTER_VERTICAL}
                status.addView(t.text(if(s.playerDiplomacy.canDock(i))"Стыковка разрешена" else "Стыковка закрыта",10.5f,if(s.playerDiplomacy.canDock(i))positive else negative,true),LinearLayout.LayoutParams(0,-2,1f))
                status.addView(t.text(if(contact)"В зоне связи" else "Вне сектора фракции",10.5f,if(contact)positive else t.muted,true))
                card.addView(status)
                card.addView(t.text("Скидка на покупки: "+s.playerDiplomacy.tradeDiscount(i)+"% · +10: 3% · +40: 6% · +80: 10%",10.5f,t.gold))
                if(s.prologue.active&&s.prologue.factionKnown(i)){
                    val intro=FactionContract.forFaction(i)
                    val mining=s.playerDiplomacy.agreementAccess(i,DiplomaticAgreement.MINING)
                    val remaining=FactionRelationshipProgress.reputationRemaining(score)
                    val progress=detailPanel()
                    progress.addView(t.text("ПУТЬ К СОТРУДНИЧЕСТВУ",12f,t.orange,true))
                    progress.addView(t.text("Первый контакт состоялся · торговля: "+access.label+" · добыча: "+mining.label,10.5f,t.muted))
                    if(intro!=null)progress.addView(t.text("Поручение: "+intro.title+" · "+s.factionContracts.phase(intro).label+
                        " · "+s.factionContracts.progress(intro)+"/"+intro.target,10.5f,t.white))
                    progress.addView(t.text(if(remaining==0)"Дружественный статус получен · обычные контракты открыты"
                        else "Репутация: "+score+" / +10 · осталось "+remaining,11f,if(remaining==0)positive else t.gold,true))
                    progress.addView(HudMeter(t,t.gold,PlayerStanding.FRIENDLY.min).apply{
                        value=score.coerceIn(0,PlayerStanding.FRIENDLY.min)
                        contentDescription="Репутация до дружелюбия: "+score+" / +10"
                    },LinearLayout.LayoutParams(-1,t.dp(6)))
                    progress.addView(t.text(FactionRelationshipProgress.nextStep(i,s.playerDiplomacy,s.factionContracts,contact),11f,t.white))
                    val showContracts=contact||intro?.let{s.factionContracts.phase(it) in listOf(ContractPhase.ACTIVE,ContractPhase.READY)}==true
                    if(showContracts)progress.addView(missionAction("Открыть контракты"){missionArchiveDetail=false;missionChoice=7;contractFilter=0;open("Задания")},LinearLayout.LayoutParams(-1,t.compactHeight(44,40)))
                    card.addView(progress,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=t.dp(4)})
                }
                card.addView(t.text("СОГЛАШЕНИЯ",12f,t.orange,true))
                fun agreement(title:String,state:String,stateColor:Int,description:String,button:String?,enabled:Boolean,action:()->Unit){
                    val row=t.row().apply{background=t.panel(0xff142432.toInt());gravity=android.view.Gravity.CENTER_VERTICAL;setPadding(t.dp(4),t.dp(3),t.dp(4),t.dp(3))}
                    val labels=t.column()
                    val header=t.row().apply{gravity=android.view.Gravity.CENTER_VERTICAL}
                    header.addView(t.text(title,11.5f,t.white,true),LinearLayout.LayoutParams(0,-2,1f))
                    header.addView(t.text(state,10f,stateColor,true))
                    labels.addView(header)
                    labels.addView(t.text(description,10f,t.muted))
                    row.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
                    if(button!=null)row.addView(tabletButton(t,button,enabled,action).apply{isEnabled=enabled},
                        LinearLayout.LayoutParams(t.dp(if(t.shortScreen)100 else 116),t.compactHeight(34,29)).apply{leftMargin=t.dp(4)})
                    card.addView(row,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=t.dp(3)})
                }
                val tradeReason=when(access){
                    TradeAccess.OPEN->"Покупка и продажа товаров на станциях фракции."
                    TradeAccess.REQUIRED->if(contact)"Выдаётся бесплатно." else "Для получения войдите в сектор фракции."
                    TradeAccess.SUSPENDED->"Возобновится при репутации −9 или выше."
                    TradeAccess.BLOCKED->"Требуется репутация −9 или выше."
                }
                agreement("Торговое разрешение",access.label,tradeColor(access),tradeReason,
                    if(access==TradeAccess.REQUIRED)"Получить" else null,contact&&access==TradeAccess.REQUIRED){
                    if(s.requestFactionTradePermit(i)){changed();render()}else notice("Разрешение недоступно")
                }
                for(type in DiplomaticAgreement.values()){
                    val state=s.playerDiplomacy.agreementAccess(i,type)
                    val required=if(type==DiplomaticAgreement.NON_AGGRESSION&&state==AgreementAccess.SUSPENDED)-39 else type.min
                    val reason=when(state){
                        AgreementAccess.LOCKED,AgreementAccess.SUSPENDED->" · Репутация "+(if(required>0)"+" else "")+required
                        AgreementAccess.AVAILABLE->if(contact)"" else " · Войдите в сектор фракции"
                        AgreementAccess.ACTIVE->""
                    }
                    val intel=type==DiplomaticAgreement.INTELLIGENCE&&state==AgreementAccess.ACTIVE
                    val button=when{state==AgreementAccess.AVAILABLE->"Заключить";intel->"Получить данные";else->null}
                    val enabled=when{intel->s.canExchangeIntel(i);state==AgreementAccess.AVAILABLE->contact;else->false}
                    agreement(type.label,state.label,when(state){AgreementAccess.ACTIVE->positive;AgreementAccess.AVAILABLE->if(contact)t.gold else t.muted;else->negative},
                        type.description+reason,button,enabled){
                        val ok=if(intel)s.exchangeFactionIntel(i) else s.requestFactionAgreement(i,type)
                        if(ok){changed();render()}else notice("Условия соглашения не выполнены")
                    }
                }
                val cost=s.playerDiplomacy.reparationCost(i)
                if(cost>0)agreement("Компенсация ущерба",cost.toString()+" кр.",t.gold,
                    "Восстанавливает до 8 репутации."+if(!contact)" Требуется сектор фракции." else if(s.credits<cost)" Недостаточно кредитов." else "",
                    "Выплатить",contact&&s.credits>=cost){
                    MissionUi.show(t,Catalog.factions[i].name,"Компенсация","Выплатить "+cost+" кр. за восстановление отношений?",
                        listOf("Выплатить" to {if(s.payFactionReparation(i)){changed();render()}else notice("Условия изменились")}),"Отмена",portraitAsset=DialoguePortraits.faction(i))
                }
                info.addView(card,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=t.dp(4)})
            }
        }
        render()
        if(parent.parent is ScrollView)parent.addView(info,LinearLayout.LayoutParams(-1,-2))
        else parent.addView(ScrollView(t.c).apply{addView(info)},LinearLayout.LayoutParams(-1,0,1f))
    }
    private fun tradeColor(access:TradeAccess)=when(access){
        TradeAccess.OPEN->0xff70e5a8.toInt()
        TradeAccess.REQUIRED->t.gold
        else->0xffff777d.toInt()
    }
    private fun contractObjective(c:FactionContract)=when(c){
        FactionContract.VEKTAR->"Уничтожьте 2 пиратских корабля в системах Векторов. Гражданские и военные корабли фракций не засчитываются."
        FactionContract.SIRAN->"Найдите новую аномалию и завершите её исследование."
        FactionContract.TARGON->"Продайте 20 т стали на станции Таргонов. Требуется торговое разрешение; обычная цена продажи сохраняется."
        FactionContract.ELIOR->"Выпустите разведчиков. Засчитываются 3 новых месторождения или сигнатуры, обнаруженные ими."
    }
    private fun contractCard(parent:LinearLayout,issuer:String,title:String,objective:String,status:String,color:Int,
        accent:Int,progress:Int,target:Int,credits:Int,reputation:Int=0,action:String?=null,enabled:Boolean=true,
        faction:Int?=null,reason:String?=null,perform:(()->Unit)?=null):LinearLayout{
        val card=t.row().apply{
            background=t.panel(0xff142432.toInt(),accent);gravity=android.view.Gravity.CENTER_VERTICAL
            setPadding(t.dp(5),t.dp(3),t.dp(5),t.dp(3))
        }
        val labels=t.column()
        val header=t.row().apply{gravity=android.view.Gravity.CENTER_VERTICAL}
        header.addView(if(faction!=null)factionTitle(faction,issuer,10f) else t.text(issuer,9.5f,accent,true),LinearLayout.LayoutParams(0,-2,1f))
        header.addView(t.text(status,10f,color,true))
        labels.addView(header)
        labels.addView(t.text(title,12.5f,t.white,true).apply{maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END})
        labels.addView(t.text(objective,10f,t.white).apply{maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END})
        val progressRow=t.row().apply{gravity=android.view.Gravity.CENTER_VERTICAL}
        progressRow.addView(HudMeter(t,color,target).apply{value=progress.coerceIn(0,target)},LinearLayout.LayoutParams(0,t.dp(5),1f))
        progressRow.addView(t.text(" "+progress.coerceIn(0,target)+" / "+target,10f,color,true))
        labels.addView(progressRow)
        labels.addView(t.text(credits.toString()+" кр."+(if(reputation>0)" · до +"+reputation+" реп." else ""),10.5f,t.gold,true))
        if(reason!=null)labels.addView(t.text(reason,9.5f,0xffffa46c.toInt()).apply{maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END})
        fun details(){MissionUi.show(t,title,issuer,objective+"\n\n"+status+" · "+progress.coerceIn(0,target)+" / "+target+"\nНаграда: "+credits+" кр."+(if(reputation>0)" · до +"+reputation+" репутации" else "")+(reason?.let{"\n"+it}?:""),portraitAsset=DialoguePortraits.faction(faction))}
        labels.setOnClickListener{details()}
        card.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
        val button=t.goldButton(action?:"Подробнее"){if(action!=null&&perform!=null)perform() else details()}.apply{isEnabled=action==null||enabled;textSize=10f;maxLines=2}
        card.addView(button,LinearLayout.LayoutParams(t.dp(if(t.shortScreen)100 else 120),t.compactHeight(44,40)).apply{leftMargin=t.dp(4)})
        val wrapper=t.column()
        wrapper.addView(card)
        parent.addView(wrapper,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=t.dp(3)})
        return wrapper
    }
    private fun missionAction(label:String,action:()->Unit)=t.button(label,action).apply{
        minimumHeight=t.compactHeight(44,40);minHeight=minimumHeight
    }
    private fun missionTrackingButton(parent:LinearLayout,key:String,page:String){
        val card=(parent.getChildAt(0) as? LinearLayout)?.takeIf{it.orientation==LinearLayout.HORIZONTAL}
        val target=(card?.getChildAt(0) as? LinearLayout)?:parent
        if(key !in s.activeMissionTrackingKeys())return
        val tracked=s.missionTracking.contains(key)
        target.addView(CheckBox(t.c).apply{
            text="Отслеживать в полёте";textSize=11.5f;setTextColor(t.white)
            buttonTintList=android.content.res.ColorStateList.valueOf(t.gold)
            setPadding(t.dp(2),0,t.dp(4),0)
            isChecked=tracked
            setOnCheckedChangeListener{_,checked->
                if(checked!=s.missionTracking.contains(key)&&s.toggleMissionTracking(key))update(page)
            }
        },LinearLayout.LayoutParams(-1,t.compactHeight(44,40)).apply{topMargin=t.dp(3);bottomMargin=t.dp(3)})
    }
    private fun factionContractCard(parent:LinearLayout,c:FactionContract,page:String){
        val holder=t.column()
        parent.addView(holder,LinearLayout.LayoutParams(-1,-2).apply{topMargin=t.dp(3)})
        var signature=""
        fun render(){
            val phase=s.factionContracts.phase(c)
            val allowed=s.playerDiplomacy.standing(c.faction).dockingAllowed&&s.canContactFaction(c.faction)
            val progress=s.factionContracts.progress(c)
            val access=s.playerDiplomacy.tradeAccess(c.faction)
            val key=phase.name+":"+progress+":"+allowed+":"+access+":"+s.canContactFaction(c.faction)+":"+s.missionTracking.contains(MissionTracking.faction(c))
            if(key==signature)return
            signature=key;holder.removeAllViews()
            if(!s.factionOfferVisible(c))return
            val color=when(phase){
                ContractPhase.AVAILABLE->t.muted
                ContractPhase.ACTIVE->t.shield
                ContractPhase.READY->t.gold
                ContractPhase.CLAIMED->0xff59e4ab.toInt()
            }
            val action=when(phase){
                ContractPhase.AVAILABLE->"Принять"
                ContractPhase.READY->"Забрать награду"
                else->null
            }
            val reason=when{
                phase==ContractPhase.CLAIMED->null
                !s.canContactFaction(c.faction)&&phase==ContractPhase.READY->"Вернитесь в сектор фракции для получения награды."
                !s.canContactFaction(c.faction)&&phase==ContractPhase.ACTIVE->"Задание продолжается вне сектора фракции."
                !allowed->"Дипломатический канал закрыт"
                c==FactionContract.TARGON&&access!=TradeAccess.OPEN&&phase!=ContractPhase.READY->"Для поставки оформите торговое разрешение Таргонов."
                phase==ContractPhase.ACTIVE->null
                else->null
            }
            contractCard(holder,Catalog.factions[c.faction].name,c.title,contractObjective(c),phase.label,color,
                Catalog.factions[c.faction].color,progress,c.target,c.credits,c.reputation,action,allowed,c.faction,reason){
                if(phase==ContractPhase.AVAILABLE&&s.acceptFactionContract(c))update(page)
                else if(phase==ContractPhase.READY&&s.claimFactionContract(c)){
                    update(page)
                    MissionUi.show(t,"Награда получена",Catalog.factions[c.faction].name,c.title+"\nНачислено: "+c.credits+" кр.\nРепутация: "+s.playerDiplomacy.reputation(c.faction),close="ОК")
                }
            }
            if(phase==ContractPhase.ACTIVE)missionTrackingButton(holder,MissionTracking.faction(c),page)
        }
        render();WorkshopLineUi.watch(holder,::render)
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
            val button=tabletButton(t,n,i==selected){select(i)}
            row.addView(button,LinearLayout.LayoutParams(0,t.compactHeight(32,26),1f).apply{setMargins(t.dp(2),t.dp(2),t.dp(2),t.dp(2))})
        }
        parent.addView(row)
    }
    private fun fighterGroupsText(kind:FighterWing.Kind):String{
        val groups=s.fighters.groups(kind)
        return if(groups.isEmpty())"В ангаре" else groups.joinToString(" · "){"Зв. "+it.id+": "+it.count+(if(it.returning)" ↩" else "")}
    }
    private fun recallFighterGroups(kind:FighterWing.Kind){
        val groups=s.fighters.groups(kind)
        if(groups.isEmpty())return
        if(groups.size==1){s.fighters.recall(kind);changed();resumeFlight();return}
        val actions=groups.filterNot{it.returning}.map{g->
            ("Звено "+g.id+" · "+g.count+" аппарата · "+g.status) to {s.fighters.recallGroup(g.id);changed();resumeFlight()}
        }+listOf("Вернуть все звенья" to {s.fighters.recall(kind);changed();resumeFlight()})
        MissionUi.show(t,"Возврат авиации",kind.label,"Выберите звено для возвращения на М7.",actions,close="Отмена")
    }
    private fun notice(text:String){audio?.playNotice();Toast.makeText(t.c,text,Toast.LENGTH_SHORT).show()}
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
    /** Fit complete rows in the actual landscape viewport; never conceal a half row behind actions. */
    private fun productionPager(parent:LinearLayout,key:String,rows:List<()->View>,rowHeight:Int,empty:String){
        if(rows.isEmpty()){
            parent.addView(t.text(empty,11f,t.muted),LinearLayout.LayoutParams(-1,-2))
            parent.addView(View(t.c),LinearLayout.LayoutParams(-1,0,1f))
            productionPages[key]=0
            return
        }
        val viewport=t.column().apply{clipChildren=true}
        parent.addView(viewport,LinearLayout.LayoutParams(-1,0,1f))
        val footer=t.row()
        val previous=tabletButton(t,"‹"){}
        val count=t.text("",10f,t.muted).apply{gravity=android.view.Gravity.CENTER;maxLines=1}
        val next=tabletButton(t,"›"){}
        footer.addView(previous,LinearLayout.LayoutParams(t.dp(38),t.compactHeight(29,25)))
        footer.addView(count,LinearLayout.LayoutParams(0,-2,1f))
        footer.addView(next,LinearLayout.LayoutParams(t.dp(38),t.compactHeight(29,25)))
        parent.addView(footer)
        val gap=t.dp(2)
        var capacity=1
        var rendered=false
        fun render(){
            rendered=true
            val last=(rows.size-1)/capacity
            val current=(productionPages[key]?:0).coerceIn(0,last)
            productionPages[key]=current
            val first=current*capacity
            val end=minOf(first+capacity,rows.size)
            viewport.removeAllViews()
            for(i in first until end){
                viewport.addView(rows[i](),LinearLayout.LayoutParams(-1,rowHeight).apply{bottomMargin=gap})
            }
            count.text="${first+1}–$end из ${rows.size}"
            previous.isEnabled=current>0
            next.isEnabled=current<last
            previous.visibility=if(last>0)View.VISIBLE else View.INVISIBLE
            next.visibility=if(last>0)View.VISIBLE else View.INVISIBLE
        }
        previous.setOnClickListener{productionPages[key]=(productionPages[key]?:0)-1;render()}
        next.setOnClickListener{productionPages[key]=(productionPages[key]?:0)+1;render()}
        viewport.addOnLayoutChangeListener{_,_,top,_,bottom,_,_,_,_->
            val available=bottom-top
            if(available>0){
                val fitted=(available/(rowHeight+gap)).coerceAtLeast(1)
                if(!rendered||fitted!=capacity){capacity=fitted;viewport.post{render()}}
            }
        }
        // Wait for measurements before clamping the saved page number.
        viewport.post{
            if(viewport.height>0){capacity=(viewport.height/(rowHeight+gap)).coerceAtLeast(1);render()}
        }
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
        val tab=if(warehouse)warehouseTab else cargoTab
        val labels=if(warehouse)listOf(4 to "На складе",1 to "Материалы",2 to "Детали",3 to "Изделия",0 to "Сырьё") else listOf(0 to "Сырьё",4 to "В трюме",1 to "Материалы",2 to "Детали",3 to "Изделия",5 to "Контракты")
        labels.forEach{(i,label)->
            filter.addView(tabletButton(t,label,tab==i){
                if(warehouse){warehouseTab=i;warehouseChoice=0}else{cargoTab=i;cargoChoice=0};open(page)
            }.apply{if(!warehouse&&i==2)tutorial("cargo-components")},LinearLayout.LayoutParams(0,t.compactHeight(30,25),1f))
        }
        parent.addView(filter)
        if(!warehouse&&tab==5){
            val list=t.column()
            val scroll=ScrollView(t.c).apply{addView(list)}
            list.addView(t.text("КОНТРАКТНЫЕ ГРУЗЫ · ЗАЩИЩЁННЫЙ РЕЗЕРВ",12f,t.gold,true))
            val contracts=s.dynamicContracts.all().filter{it.status==DynamicContracts.Status.ACCEPTED&&it.freight!=null}
            if(contracts.isEmpty())list.addView(t.text("Нет активных грузовых контрактов",12f,t.muted))
            contracts.forEach{c->
                val f=c.freight!!
                val card=detailPanel()
                val row=t.row()
                row.addView(MaterialGlyph(t,f.item),LinearLayout.LayoutParams(t.dp(40),t.dp(40)))
                val labels=t.column()
                labels.addView(t.text("🔒 "+f.item.label+" · "+c.reserved+" / "+f.quantity+" "+f.item.unit,12f,t.gold,true))
                labels.addView(t.text(c.kind.label+s.contractFreightRoute(c),10f,t.white))
                labels.addView(t.text("Недоступен производству и продаже",10f,t.muted))
                row.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
                card.addView(row)
                card.addView(HudMeter(t,t.gold,1000).apply{value=c.reserved*1000/f.quantity},LinearLayout.LayoutParams(-1,t.dp(5)))
                if(c.kind==DynamicContracts.Kind.SUPPLY&&c.reserved<f.quantity){
                    card.addView(tabletButton(t,"Зарезервировать"){if(s.reserveDynamicFreight(c.id)){changed();open(page)}})
                }
                list.addView(card)
            }
            parent.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
            return
        }
        val store=if(warehouse)s.warehouse else s.cargo
        val items=CargoItem.values().filter{item->when(tab){0->item.group.ordinal<6;1->item.group==CargoGroup.REFINED;2->item.group==CargoGroup.COMPONENTS;3->item.group==CargoGroup.PRODUCTS;else->store[item.ordinal]>0}}
        val selected=items.getOrNull((if(warehouse)warehouseChoice else cargoChoice).coerceIn(0,(items.size-1).coerceAtLeast(0)))
        val pair=t.row().apply{gravity=android.view.Gravity.TOP}
        val left=detailPanel()
        val header=t.row()
        header.addView(t.text("НАИМЕНОВАНИЕ",10f,t.gold,true),LinearLayout.LayoutParams(0,-2,1.7f))
        header.addView(t.text(if(warehouse)"Склад" else "Трюм",10f,t.gold,true),LinearLayout.LayoutParams(0,-2,.7f))
        header.addView(t.text(if(warehouse)"Трюм" else "Склад",10f,t.muted),LinearLayout.LayoutParams(0,-2,.7f))
        left.addView(header)
        val list=t.column();val scroll=ScrollView(t.c).apply{addView(list)}
        items.forEachIndexed{index,item->
            val r=t.row().apply{background=menuSurface(t,item==selected);setOnClickListener{if(warehouse)warehouseChoice=index else cargoChoice=index;open(page)}}
            if(!warehouse&&item==CargoItem.ARMOR_PANEL)r.tutorial("plates-row")
            val name=t.row();name.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(t.dp(30),t.dp(30)));name.addView(t.text(item.label,11f,t.white).apply{maxLines=2},LinearLayout.LayoutParams(0,-2,1f))
            r.addView(name,LinearLayout.LayoutParams(0,-2,1.7f))
            r.addView(t.text(store[item.ordinal].toString()+" "+item.unit,11f,t.white,true),LinearLayout.LayoutParams(0,-2,.7f))
            r.addView(t.text((if(warehouse)s.cargo[item.ordinal] else s.warehouse[item.ordinal]).toString()+" "+item.unit,10f,t.muted),LinearLayout.LayoutParams(0,-2,.7f))
            list.addView(r,LinearLayout.LayoutParams(-1,t.compactHeight(35,30)).apply{bottomMargin=t.dp(2)})
        }
        if(items.isEmpty())list.addView(t.text("Нет запасов в категории",12f,t.muted))
        left.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        pair.addView(left,LinearLayout.LayoutParams(0,-1,1.4f).apply{rightMargin=t.dp(4)})
        val detail=detailPanel()
        if(selected!=null){
            val item=selected;val n=item.ordinal;val qty=s.cargo[n]
            detail.addView(t.text(item.label,15f,t.white,true))
            // Keep the item art independent of the quantity controls and text height.
            val summary=t.row().apply{gravity=android.view.Gravity.CENTER_VERTICAL}
            val artSize=t.compactHeight(88,72)
            summary.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(artSize,artSize).apply{rightMargin=t.dp(6)})
            val facts=t.column()
            facts.addView(t.text(item.description,10f,t.muted))
            facts.addView(t.text("Трюм: "+qty+" "+item.unit+" · склад: "+s.warehouse[n]+" "+item.unit,11f,t.white,true))
            facts.addView(t.text((if(warehouse)"На складе" else "В трюме")+": "+CargoHold.volumeText(item.litres.toLong()*store[n])+" · "+CargoHold.massText(item.kg.toLong()*store[n]),10f,t.muted))
            facts.addView(t.text(if(item.group.ordinal<6)"Трюм · сырьё для переработки" else "Склад · запасы для производства и использования",9f,t.gold))
            summary.addView(facts,LinearLayout.LayoutParams(0,-2,1f))
            detail.addView(summary,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=t.dp(3)})
            val toStore=s.maxTransfer(n,true);val toCargo=s.maxTransfer(n,false)
            val maximum=maxOf(toStore,toCargo);val minimum=if(maximum>0)1 else 0
            val guidePlates=!warehouse&&item==CargoItem.ARMOR_PANEL
            val quantity=QuantityStepper(t,minimum,maximum,minimum,"Количество · "+item.unit,true)
            if(guidePlates&&toStore>1)quantity.tutorial("plates-quantity")
            val amountRow=t.row()
            amountRow.addView(t.text("Количество · "+item.unit,10f,t.gold,true),LinearLayout.LayoutParams(0,-2,1f))
            amountRow.addView(quantity,LinearLayout.LayoutParams(0,-2,1.55f))
            detail.addView(amountRow)
            detail.addView(t.text("Доступно: на склад "+toStore+" · в трюм "+toCargo,9f,t.muted))
            val row=t.row()
            val storeButton=tabletButton(t,"На склад"){if(s.transfer(n,true,quantity.value))update(page)}
            val cargoButton=tabletButton(t,"В трюм"){if(s.transfer(n,false,quantity.value))update(page)}
            if(guidePlates)storeButton.tutorial("plates-transfer")
            fun refreshTransferButtons(){
                storeButton.isEnabled=quantity.value in 1..toStore
                cargoButton.isEnabled=quantity.value in 1..toCargo
            }
            quantity.onChange={
                refreshTransferButtons()
                if(guidePlates)quantity.tag=if(storeButton.isEnabled)null else "astra-guide:plates-quantity"
            }
            refreshTransferButtons()
            row.addView(storeButton,LinearLayout.LayoutParams(0,t.compactHeight(33,28),1f))
            row.addView(cargoButton,LinearLayout.LayoutParams(0,t.compactHeight(33,28),1f))
            detail.addView(row)
            if(M7Recycling.entries(s).any{it.key==M7Recycling.Key(M7Recycling.Source.PACKED,n)}){
                detail.addView(tabletButton(t,"Переработать"){recyclingChoice=M7Recycling.Key(M7Recycling.Source.PACKED,n);open("Переработка")},LinearLayout.LayoutParams(-1,t.compactHeight(31,26)).apply{topMargin=t.dp(2)})
            }
        }else detail.addView(t.text("Выберите материал",12f,t.muted))
        // Navigation is already available in the permanent menu and sub-navigation.
        val detailScroll=ScrollView(t.c).apply{
            isFillViewport=true
            addView(detail,FrameLayout.LayoutParams(-1,-2))
        }
        pair.addView(detailScroll,LinearLayout.LayoutParams(0,-1,1f))
        parent.addView(pair,LinearLayout.LayoutParams(-1,0,1f))
        trackScroll("cargo:"+page+":"+tab,scroll)
    }
    /** Shared equipment browser. Only one preview and one detail panel are alive. */
    private fun <T> equipment(body:LinearLayout,page:String,types:List<T>,installed:Int,level:Int,
        label:(T)->String,price:(T)->Int,stock:(T)->Int,art:(T)->View,description:(T)->String,
        live:String,upgradeLabel:String,upgradeIndex:Int,buy:(T)->Boolean,sell:(T)->Boolean,equip:(T)->Boolean,
        comparison:((T,T)->List<EquipmentMetric>)?=null){
        val horizonAvailable=page=="Двигатели"&&s.homeCampaign.blueprintUnlocked
        val horizonSelected=horizonAvailable&&equipmentChoice[page]==types.size
        val index=if(horizonSelected)installed else equipmentChoice[page]?.takeIf{it in types.indices}?:installed
        val item=types[index]
        val modelKey=M7EquipmentBlueprints.moduleKey(upgradeIndex,index)
        val modelAllowed=s.equipmentTechAllowed(modelKey)
        val split=t.row().apply{gravity=android.view.Gravity.TOP}
        val list=detailPanel()
        list.addView(t.text("МОДЕЛИ",11f,t.gold,true))
        types.forEachIndexed{i,type->
            val card=t.row().apply{background=menuSurface(t,!horizonSelected&&i==index);setPadding(t.dp(2),0,t.dp(2),0)}
            card.addView(art(type),LinearLayout.LayoutParams(0,-1,.65f))
            val labels=t.column().apply{gravity=android.view.Gravity.CENTER_VERTICAL}
            labels.addView(t.text(label(type),11f,if(!horizonSelected&&i==index)t.gold else t.white,true).apply{maxLines=2})
            labels.addView(t.text(if(i==installed)"Установлен" else if(!s.equipmentTechAllowed(M7EquipmentBlueprints.moduleKey(upgradeIndex,i)))"Не изучено" else if(price(type)==0)"Штатный · "+stock(type)+" шт." else price(type).toString()+" кр. · "+stock(type)+" шт.",10f,t.muted))
            card.addView(labels,LinearLayout.LayoutParams(0,-1,1.35f))
            card.setOnClickListener{equipmentChoice[page]=i;open(page)}
            list.addView(card,LinearLayout.LayoutParams(-1,0,1f).apply{bottomMargin=t.dp(3)})
        }
        if(horizonAvailable){
            val installedDrive=s.homeCampaign.driveInstalled
            val card=t.row().apply{background=menuSurface(t,horizonSelected);setPadding(t.dp(2),0,t.dp(2),0)}
            card.addView(HorizonEnginePreview(t),LinearLayout.LayoutParams(0,-1,.65f))
            val labels=t.column().apply{gravity=android.view.Gravity.CENTER_VERTICAL}
            labels.addView(t.text(LongRangeJumpDrive.TITLE,11f,t.gold,true))
            labels.addView(t.text(if(installedDrive)"Установлен · "+s.jumpRange+" переходов" else "Изучен · изготовить",10f,if(installedDrive)0xff70e5a8.toInt() else t.muted))
            card.addView(labels,LinearLayout.LayoutParams(0,-1,1.35f))
            card.setOnClickListener{equipmentChoice[page]=types.size;open(page)}
            list.addView(card,LinearLayout.LayoutParams(-1,0,1f).apply{bottomMargin=t.dp(3)})
        }
        split.addView(list,LinearLayout.LayoutParams(0,-1,1.1f).apply{rightMargin=t.dp(4)})
        if(horizonSelected){
            val details=detailPanel()
            details.addView(t.text(LongRangeJumpDrive.TITLE,16f,t.white,true))
            details.addView(t.text("Дальний прыжковый двигатель",12f,t.muted))
            details.addView(HorizonEnginePreview(t),LinearLayout.LayoutParams(-1,0,1f))
            details.addView(t.text("Отдельный модуль · не заменяет маршевый двигатель",11f,t.muted))
            split.addView(details,LinearLayout.LayoutParams(0,-1,1.60f).apply{rightMargin=t.dp(4)})
            val status=detailPanel()
            val installedDrive=s.homeCampaign.driveInstalled
            status.addView(t.text(if(installedDrive)"УСТАНОВЛЕН НА М7" else "ЧЕРТЁЖ ИЗУЧЕН",12f,if(installedDrive)0xff70e5a8.toInt() else t.gold,true))
            status.addView(t.text("Дальность: до "+LongRangeJumpDrive.RANGE+" переходов за прыжок",12f,t.white,true))
            status.addView(t.text("Отдельный прыжковый модуль",11f,t.muted))
            if(!installedDrive){
                val requirements=t.column()
                requirements.addView(t.text("КОМПЛЕКТУЮЩИЕ · ЕСТЬ / НУЖНО",10f,t.gold,true))
                for((material,count) in LongRangeJumpDrive.recipe){
                    val available=LongRangeJumpDrive.available(material,s.cargo,s.warehouse)
                    requirements.addView(t.text(material.label+" · "+available+" / "+count+" "+material.unit,10f,
                        if(available>=count)0xff70e5a8.toInt() else t.white))
                }
                if(!s.jumpDriveAssemblySafe)requirements.addView(t.text("Остановите корабль, завершите бой и верните аппараты.",10f,t.gold))
                status.addView(ScrollView(t.c).apply{addView(requirements)},LinearLayout.LayoutParams(-1,0,1f))
                status.addView(t.goldButton("Собрать и установить"){
                    if(s.assembleJumpDrive())update(page)else notice("Сборка недоступна: проверьте ресурсы и состояние корабля")
                }.apply{isEnabled=s.canAssembleJumpDrive();textSize=11f},LinearLayout.LayoutParams(-1,t.compactHeight(36,30)).apply{bottomMargin=t.dp(3)})
                status.addView(tabletButton(t,if(s.prepareJumpDrive)"Убрать из плана" else "В производственный план",false){
                    if(s.setJumpDrivePreparation(!s.prepareJumpDrive))update(page)
                }.apply{textSize=10f},LinearLayout.LayoutParams(-1,t.compactHeight(36,30)))
            }else{
                status.addView(t.text("Изготовлен и установлен. Повторная сборка не требуется.",11f,t.white))
                status.addView(View(t.c),LinearLayout.LayoutParams(-1,0,1f))
            }
            split.addView(status,LinearLayout.LayoutParams(0,-1,1.20f))
            body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
            return
        }
        val details=detailPanel()
        details.addView(t.text(label(item),15f,t.white,true))
        details.addView(art(item),LinearLayout.LayoutParams(-1,0,1f))
        details.addView(t.text(description(item),11f,t.white))
        details.addView(t.text("Цена "+price(item)+" кр. · запас "+stock(item),11f,t.gold,true))
        s.techBlock(M7Tech.equipment(modelKey))?.let{details.addView(t.text(it,10f,t.gold,true))}
        split.addView(details,LinearLayout.LayoutParams(0,-1,if(comparison!=null)1.30f else 1.45f).apply{rightMargin=t.dp(4)})
        val status=detailPanel()
        status.addView(t.text("ОСНАЩЕНИЕ М7",11f,t.gold,true))
        status.addView(t.text("Установлен: "+label(types[installed]),12f,0xff70e5a8.toInt(),true))
        status.addView(t.text("Уровень "+level.coerceIn(0,10)+"/10",11f,t.white))
        status.addView(HudMeter(t,t.gold,10).apply{value=level.coerceIn(0,10)},LinearLayout.LayoutParams(-1,t.dp(5)))
        status.addView(t.text(live,11f,t.white))
        if(comparison!=null){
            val metrics=comparison(types[installed],item)
            val compare=t.column().apply{background=menuSurface(t);setPadding(t.dp(3),t.dp(2),t.dp(3),t.dp(2))}
            compare.addView(t.text("СРАВНЕНИЕ",10f,t.gold,true))
            fun cell(row:LinearLayout,value:String,weight:Float,color:Int,bold:Boolean=false,align:Int=android.view.Gravity.END){
                val v=t.text(value,9f,color,bold).apply{
                    gravity=align or android.view.Gravity.CENTER_VERTICAL;maxLines=1
                    if(android.os.Build.VERSION.SDK_INT>=26)setAutoSizeTextTypeUniformWithConfiguration(7,10,1,android.util.TypedValue.COMPLEX_UNIT_SP)
                }
                row.addView(v,LinearLayout.LayoutParams(0,-1,weight))
            }
            fun metricRow(name:String,current:String,selected:String,delta:String,color:Int,heading:Boolean=false):LinearLayout=t.row().apply{
                cell(this,name,1.45f,t.muted,heading,android.view.Gravity.START)
                cell(this,current,1f,t.white,heading)
                cell(this,selected,1f,if(heading)t.gold else color,true)
                cell(this,delta,.85f,color,true)
            }
            compare.addView(metricRow("","Сейчас","Выбор","Δ",t.muted,true),LinearLayout.LayoutParams(-1,0,1f))
            metrics.forEachIndexed{i,m->
                val color=when(m.improvement){1->0xff70e5a8.toInt();-1->0xffff777d.toInt();else->t.muted}
                val row=metricRow(m.label,m.display(m.current),m.display(m.selected),m.delta,color)
                if(i%2==0)row.setBackgroundColor(0x33101a25)
                compare.addView(row,LinearLayout.LayoutParams(-1,0,1f))
            }
            status.addView(compare,LinearLayout.LayoutParams(-1,0,1f).apply{topMargin=t.dp(3);bottomMargin=t.dp(4)})
        }else status.addView(View(t.c),LinearLayout.LayoutParams(-1,0,1f))
        fun action(label:String,enabled:Boolean=true,primary:Boolean=false,parent:LinearLayout=status,run:()->Unit){
            val paired=parent!==status
            val params=if(paired)LinearLayout.LayoutParams(0,t.compactHeight(33,27),1f) else LinearLayout.LayoutParams(-1,t.compactHeight(33,27))
            params.bottomMargin=t.dp(2);if(paired)params.setMargins(t.dp(1),0,t.dp(1),t.dp(2))
            parent.addView((if(primary)t.goldButton(label,run) else tabletButton(t,label,false,run)).apply{isEnabled=enabled;textSize=if(paired)10f else 11f},params)
        }
        val installRow=t.row().also{status.addView(it)}
        action(if(index==installed)"Установлен" else "Установить",!s.battle&&index!=installed&&stock(item)>0,true,parent=installRow){if(equip(item))update(page)else notice("Установка недоступна")}
        if(price(item)>0)action("Продать",stock(item)>0,parent=installRow){if(sell(item))update(page)else notice("Продажа недоступна")}
        val trade=t.row().also{status.addView(it)}
        if(price(item)>0)action("Купить · "+price(item),modelAllowed&&s.credits>=price(item),parent=trade){if(buy(item))update(page)else notice("Покупка недоступна")}
        trade.addView(EquipmentAssemblyUi.button(t,s,M7EquipmentBlueprints.moduleKey(upgradeIndex,index)){update(page)},LinearLayout.LayoutParams(0,t.compactHeight(33,27),1f).apply{setMargins(t.dp(1),0,t.dp(1),t.dp(2))})
        status.addView(MaterialRequirementsUi.upgradeButton(t,s,upgradeIndex){update(page)},LinearLayout.LayoutParams(-1,t.compactHeight(33,27)).apply{bottomMargin=t.dp(2)})
        status.addView(t.text(upgradeLabel,10f,t.muted))
        split.addView(status,LinearLayout.LayoutParams(0,-1,if(comparison!=null)1.20f else 1.05f))
        body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
    }
    /** Fixed landscape workspace: only the ore list scrolls, never the map or actions. */
    private fun scannerWorkspace(body:LinearLayout,page:String){
        s.suggestRepairDeposit()
        var contacts=s.resourceContacts()
        var candidate=s.navigationContact?.id
        val buttonH=t.compactHeight(30,25)
        lateinit var renderDetails:()->Unit
        val map=ResourceSurveyMap(t,s.pose,contacts,s.navigationContact?.id){id->
            candidate=id
            if(id==null&&s.clearResourceSelection())changed()
            renderDetails()
        }
        map.scoutProvider={s.scoutTracks()};map.resourceProvider={s.resourceContacts()};map.tacticalProvider={TacticalContacts.scanner(s)};map.scanRangeProvider={s.crewScanRange};map.poseProvider={s.pose}
        val controls=t.row()
        val scanStatus=t.text("Разведано: "+contacts.size+" · "+(s.crewScanRange/1000).toInt()+" км",11f,t.gold,true).apply{maxLines=1}
        controls.addView(scanStatus,LinearLayout.LayoutParams(0,-2,1f))
        fun control(label:String,width:Int,primary:Boolean=false,action:()->Unit):Button{
            val b=(if(primary)t.goldButton(label,action) else tabletButton(t,label,false,action)).apply{textSize=10f;maxLines=1}
            controls.addView(b,LinearLayout.LayoutParams(t.dp(width),buttonH).apply{leftMargin=t.dp(2)})
            return b
        }
        val scan=control("Скан · "+s.scanCost+" Э",95,true){if(s.scan())update(page)else notice("Недостаточно энергии или активен бой")}
        scan.tutorial("scan");scan.isEnabled=!s.battle&&s.hp>0&&s.energy>=s.scanCost
        val focus=control("Сектор",50){map.toggleFocus()}
        focus.setOnClickListener{map.toggleFocus();focus.text=if(map.sectorFocus)"Сектор" else "М7"}
        control("−",29){map.zoom(false)}
        control("+",29){map.zoom(true)}
        control("Обзор",48){map.resetZoom()}
        val pick=control("Объекты ▾",72){}.tutorial("resource-pick")
        pick.setOnClickListener{
            contacts=s.resourceContacts()
            val choices=contacts.sortedBy{it.distance}.map{c->
                NeonPopup.Entry(c.deposit.name+" · "+java.lang.String.format(java.util.Locale.ROOT,"%.1f км",c.distance/1000)){
                    candidate=c.deposit.id;map.resetZoom();renderDetails()
                }
            }.toMutableList()
            if(candidate!=null||s.navigationContact!=null)choices.add(0,NeonPopup.Entry("Снять выделение"){candidate=null;if(s.clearResourceSelection())changed();renderDetails()})
            if(choices.isNotEmpty())NeonPopup.show(t,pick,"МЕСТОРОЖДЕНИЯ",choices,2)
        }
        body.addView(controls,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=t.dp(3)})
        if(s.prologueRepairActive)body.addView(t.text(s.prologueResourceSummary(),10.5f,t.gold,true))
        val split=t.row().apply{gravity=android.view.Gravity.TOP}
        val mapPanel=t.column()
        mapPanel.addView(map.tutorial("resource-map"),LinearLayout.LayoutParams(-1,0,1f))
        val legend=t.row()
        listOf("◆ По плану ИИ" to t.gold,"◆ Прочие" to 0xff36d2c6.toInt(),"◆ Истощено" to t.muted,"◌ Сканер М7" to 0xff479bdc.toInt()).forEach{(label,color)->
            legend.addView(t.text(label,9f,color,true).apply{maxLines=1},LinearLayout.LayoutParams(0,-2,1f))
        }
        mapPanel.addView(legend)
        split.addView(mapPanel,LinearLayout.LayoutParams(0,-1,1.9f).apply{rightMargin=t.dp(4)})
        val detail=detailPanel()
        val identity=t.row()
        val glyph=FrameLayout(t.c)
        identity.addView(glyph,LinearLayout.LayoutParams(t.dp(39),t.dp(39)).apply{rightMargin=t.dp(3)})
        val labels=t.column()
        val name=t.text("Выберите месторождение",13f,t.white,true).apply{maxLines=2}
        val distance=t.text("",11f,t.shield,true)
        val state=t.text("",10f,t.muted).apply{maxLines=2}
        labels.addView(name);labels.addView(distance);labels.addView(state)
        identity.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
        detail.addView(identity)
        val ore=t.column()
        val scroll=ScrollView(t.c).apply{addView(ore);isFillViewport=false}
        detail.addView(scroll,LinearLayout.LayoutParams(-1,0,1f).apply{topMargin=t.dp(3)})
        val route=tabletButton(t,"Отметить цель"){}.tutorial("resource-mark")
        val auto=t.goldButton("Лететь к цели"){}.apply{textSize=11f;tutorial("resource-auto")}
        val info=tabletButton(t,"Подробнее"){
            val contact=contacts.firstOrNull{it.deposit.id==candidate}
            contact?.deposit?.let{d->
                val b=d.bearing(s.pose)
                val ores=CargoItem.values().take(6).filter{d.remaining[it.ordinal]>0}.joinToString("\n"){it.label+" · "+s.survey.quantityText(s.sector,d.id,d.remaining[it.ordinal])+" т"}
                MissionUi.show(t,d.name,"Месторождение","Курс "+b.yaw.toInt()+"° · тангаж "+b.pitch.toInt()+"°\nВысота Y: "+d.y.toInt()+" м\nДиаметр: "+(d.radiusMetres*2).toInt()+" м\n\n"+ores)
            }
        }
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
        detail.addView(auto,LinearLayout.LayoutParams(-1,buttonH).apply{topMargin=t.dp(2)})
        val actions=t.row()
        actions.addView(route,LinearLayout.LayoutParams(0,buttonH,1.2f).apply{rightMargin=t.dp(2)})
        actions.addView(info,LinearLayout.LayoutParams(0,buttonH,.8f))
        detail.addView(actions)
        split.addView(detail,LinearLayout.LayoutParams(0,-1,1.15f))
        body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
        renderDetails={
            contacts=s.resourceContacts()
            scanStatus.text="Разведано: "+contacts.size+" · "+(s.crewScanRange/1000).toInt()+" км"
            val contact=contacts.firstOrNull{it.deposit.id==candidate}
            val d=contact?.deposit
            val selected=d!=null&&s.navigationContact?.id==d.id
            map.update(s.pose,contacts,s.navigationContact?.id);map.preview(candidate)
            glyph.removeAllViews();ore.removeAllViews()
            if(d==null){
                name.text=if(contacts.isEmpty())"Нет месторождений" else "Выберите месторождение"
                distance.text="";state.text=if(contacts.isEmpty())"Сканируйте рядом или выпустите разведчика" else "Коснитесь метки или откройте список объектов"
            }else{
                val primary=CargoItem.values()[d.mineralType]
                glyph.addView(MaterialGlyph(t,primary),FrameLayout.LayoutParams(-1,-1))
                val b=d.bearing(s.pose)
                name.text=d.name
                distance.text=java.lang.String.format(java.util.Locale.ROOT,"%.2f км",b.distance/1000)
                state.text=if(d.depleted)"Истощено" else if(d.canDispatchDrones(s.pose))"Доступен для отправки дронов" else if(selected)"Цель отмечена" else "Разведано"
                val resources=CargoItem.values().take(6).filter{d.remaining[it.ordinal]>0}
                if(resources.isNotEmpty()){
                    ore.addView(t.text("РЕСУРСЫ",10f,t.gold,true))
                    resourceTiles(t,ore,resources.map{it to (s.survey.quantityText(s.sector,d.id,d.remaining[it.ordinal])+" т")},resources.filter{(contact?.need?.get(it)?:0)>0}.toSet())
                }else ore.addView(t.text("Запасы истощены",11f,t.muted,true))
            }
            pick.isEnabled=contacts.isNotEmpty()
            route.text=if(selected)"Снять отметку" else "Отметить цель"
            route.isEnabled=selected||d!=null&&!s.battle&&!s.mining.active&&!s.docking.locked
            auto.text=if(s.mining.active)"Отозвать дроны" else if(s.autopilot.active)"Отключить автопилот" else if(selected&&s.canLaunchDrones)"Выпустить дроны" else "Лететь к цели"
            auto.isEnabled=s.mining.active||s.autopilot.active||(selected&&(s.canLaunchDrones||s.canStartAutopilot))
            auto.visibility=if(d!=null||s.mining.active||s.autopilot.active)View.VISIBLE else View.GONE
            actions.visibility=if(d!=null)View.VISIBLE else View.GONE
        }
        renderDetails()
        // The map refreshes discoveries independently; keep actions and counts in sync.
        val refresh=object:Runnable{
            override fun run(){
                if(!map.isAttachedToWindow)return
                val latest=s.resourceContacts()
                if(latest.map{it.deposit.id}!=contacts.map{it.deposit.id})renderDetails()
                map.postDelayed(this,500)
            }
        }
        map.postDelayed(refresh,500)
    }
    private fun startNew(){
        if(hasSave()||hasCheckpoint())MissionUi.show(t,"Начать новую экспедицию?","АСТРА",
            "Новая экспедиция начнётся сразу в космосе. Автосохранения будут заменены. Ручное сохранение останется доступным.",
            listOf("Начать новую игру" to startNewCampaign),close="Отмена")
        else startNewCampaign()
    }
    fun build(page:String):View {
        s.markCommandNewsViewed(page)
        val prefs=t.c.getSharedPreferences("astraquor.interface",0)
        if(!prefs.getBoolean("design_v3",false))prefs.edit().putBoolean("experimental",true).putBoolean("design_v3",true).apply()
        if(prefs.getBoolean("experimental",false)){
            val experimental=ExperimentalMenu(t,s,open,resumeFlight)
            if(page=="Титульный экран")return experimental.title(hasSave(),hasCheckpoint(),testMode,::startNew,loadCheckpoint,toggleTest)
            if(page=="Главное меню")return experimental.command(saveGame,testMode)
        }
        val menu=NeonMenu(Theme(t.c),s,open,close,changed,resumeFlight)
        if(page=="Титульный экран")return menu.title(hasSave(),hasCheckpoint(),testMode,::startNew,loadCheckpoint,toggleTest)
        if(page=="Главное меню")return menu.command(saveGame,testMode)
        val frame=FrameLayout(t.c);frame.addView(MenuSky(t),FrameLayout.LayoutParams(-1,-1))
        val root=t.column().apply { background=menuSurface(t,root=true);setPadding(t.dp(5),t.dp(3),t.dp(5),t.dp(3));isClickable=true }
        frame.addView(root,FrameLayout.LayoutParams(-1,-1))
        val tablet=if(prefs.getBoolean("experimental",false))TabletNav(t,open,page,resumeFlight,s) else null
        var factionBack:(()->Boolean)?=null
        val back:()->Unit={if(factionBack?.invoke()!=true)close()}
        val creditsLabel=t.text("◈ "+s.credits+" кр.",13f,t.gold,true)
        if(tablet!=null)root.addView(tablet.header(s.credits,back,creditView=creditsLabel,sector=s.sector,scienceView=scienceBalance(t,s)),LinearLayout.LayoutParams(-1,t.compactHeight(42,35)))
        else{
            val header=t.row()
            header.addView(t.text("ASTRAQUOR / "+page.uppercase(),14f,t.orange,true),LinearLayout.LayoutParams(0,-2,1f))
            header.addView(scienceBalance(t,s))
            header.addView(creditsLabel)
            header.addView(t.button("‹ Назад",back),LinearLayout.LayoutParams(t.dp(72),t.dp(34)))
            root.addView(header)
        }
        val workspace=t.row().apply{gravity=android.view.Gravity.TOP}
        val rail=t.column().apply{background=t.panel();setPadding(t.dp(3),t.dp(3),t.dp(3),t.dp(3))}
        val navScroll=ScrollView(t.c).apply{addView(rail)}
        val sections=listOf("Главное меню" to "Командный центр","Ангар" to "Корабль","Модули" to "Модули","Вооружение" to "Вооружение","Бортовой ИИ" to "Производство","Грузовой трюм" to "Трюм","Склад" to "Склад","Фракции" to "Фракции","Карта" to "Карта","Инвентарь" to "Инвентарь","Экипаж" to "Экипаж","Задания" to "Задания","Журнал" to "Журнал","База данных" to "База данных","Настройки" to "Настройки")
        val scannerLayout=page=="Сканер"
        val visibleSections=if(scannerLayout)sections.take(11) else sections
        visibleSections.forEach{(n,label)->
            val button=if(scannerLayout)t.button(""){if(n!=page)open(n)}.apply{
                val icon=HudGlyph(t.navGlyph(n),t.orange,t.dp(18))
                icon.setBounds(0,0,t.dp(18),t.dp(18))
                setCompoundDrawables(null,icon,null,null);gravity=android.view.Gravity.CENTER
                setPadding(0,t.dp(2),0,0);contentDescription=label
            }else t.iconButton(label,t.navGlyph(n)){if(n!=page)open(n)}
            button.tutorial("nav:$n")
            if(n==page){button.setTextColor(t.orange);button.background=t.buttonSurface(t.orange,true)}
            rail.addView(button,LinearLayout.LayoutParams(-1,if(scannerLayout)t.dp(((t.c.resources.configuration.screenHeightDp-53)/11-1).coerceIn(18,31)) else t.compactHeight(32,25)).apply{bottomMargin=t.dp(1)})
        }
        if(tablet!=null){workspace.addView(tablet.side(true),LinearLayout.LayoutParams(tablet.railWidth,-1))}else{
        workspace.addView(navScroll,LinearLayout.LayoutParams(t.dp(if(scannerLayout)36 else if(t.c.resources.configuration.screenWidthDp<760)104 else 128),-1))
        }
        trackScroll("navigation",navScroll)
        val center=t.column().apply{background=menuSurface(t);setPadding(t.dp(5),t.dp(4),t.dp(5),t.dp(4))}
        workspace.addView(center,LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(t.dp(3),t.dp(2),t.dp(3),t.dp(2))})
        if(tablet!=null){
            tablet.subnav()?.let{center.addView(it)}
        }else if(page in listOf("Бортовой ИИ","План производства","Производственные линии","Переработка","Лаборатория")){
            TabletNav(t,open,page,state=s).subnav()?.let{center.addView(it)}
        }
        val body=t.column()
        val fixed=page in listOf("Модули","Улучшения","Карта","Карта сектора","Ангар","Вооружение","Инвентарь","Склад","Грузовой трюм","Распределение трюма","Бортовой ИИ","План производства","Производственные линии","Переработка","Лаборатория","Двигатели","Реакторы","Бронепластины","Генераторы щитов","Сканеры","Ракеты","Сканер","Экипаж","Задания","Ангарные отсеки","Модернизация авиации","Звук","Звуковые эффекты","Управление","Настройки","База данных") || page=="Фракции" || (tablet!=null&&page=="Дроны")
        if(fixed)center.addView(body,LinearLayout.LayoutParams(-1,0,1f))
        else{
            val scroll=ScrollView(t.c).apply{isFillViewport=true;addView(body)}
            center.addView(scroll,LinearLayout.LayoutParams(-1,0,1f));trackScroll("page:"+page,scroll)
        }
        if(tablet!=null)workspace.addView(tablet.side(false),LinearLayout.LayoutParams(tablet.railWidth,-1))
        root.addView(workspace,LinearLayout.LayoutParams(-1,0,1f))
        if(tablet!=null)root.addView(tablet.bottom())
        when(page){
            "Полигон"->{
                section(body,"ИСПЫТАТЕЛЬНЫЙ ПОЛИГОН",if(testMode)"Изолированное тестовое сохранение" else "Для испытаний откройте отдельный тестовый режим")
                t.addButton(body,"НАБЛЮДЕНИЕ КОСМОСА · КОМЕТЫ, ПЛАНЕТЫ, ВСПЫШКИ"){open("Наблюдение космоса")}
                if(!testMode){t.addButton(body,"Запустить тестовый режим",toggleTest)}
                else{
                    t.addButton(body,"БАЗА ДАННЫХ · ОСМОТР ОБЪЕКТОВ"){open("База данных")}
                    t.addButton(body,"ТЕСТ АНОМАЛИЙ · 30 ОБЪЕКТОВ"){open("Тест аномалий")}
                    t.addButton(body,"ТЕСТ СТАНЦИЙ ВЕКТАРОВ"){open("Тест станций Вектаров")}
                    t.addButton(body,"ТЕСТ СТАНЦИЙ СИРАНОВ"){open("Тест станций Сиранов")}
                    t.addButton(body,"ТЕСТ СТАНЦИЙ ЭЛИОРОВ"){open("Тест станций Элиоров")}
                    t.addButton(body,if(s.battle)"Продолжить тест боя" else "Начать тест боя"){if(!s.battle){s.repairForTest();s.beginBattle();changed()};resumeFlight()}
                    t.addButton(body,"Восстановить корабль"){if(s.repairForTest()){changed();open("Полигон");notice("Восстановлено")}else notice("Сначала завершите бой")}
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
                preview.addView(ShipPreview(t,0,4,com.astraquor.game.render.ArkonM7.preview(s.turretSlots,s.installed[1])),LinearLayout.LayoutParams(-1,0,1f))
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
                systems.addView(t.text("Спецсистемы: "+(1+listOf(9,10).count{s.installed[it]})+" / 3",10f,t.muted))
                val links=listOf("Модули","Инвентарь","Ангарные отсеки","Палубная группа")
                links.chunked(2).forEach{group->val r=t.row();group.forEach{n->smallAction(r,n){open(n)}};systems.addView(r)}
                val repair=t.button("Восстановить · полигон"){if(s.repairForTest()){changed();update(page)}else notice("Сначала завершите бой")}
                if(testMode)systems.addView(repair,LinearLayout.LayoutParams(-1,t.compactHeight(32,26)))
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
                preview.addView(ShipPreview(t,0,4,com.astraquor.game.render.ArkonM7.hangarDeckPreview(hangarDeck,craft)),LinearLayout.LayoutParams(-1,0,1f))
                preview.addView(t.text("3D-разрез одной палубы • реальные пропорции аппаратов",11f,t.muted))
                split.addView(preview,LinearLayout.LayoutParams(0,-1,1.6f))
                val info=detailPanel()
                info.addView(t.text(craft.name+" · "+craft.lengthMeters+" м",17f,t.cyan,true))
                fun f(n:Float)=java.lang.String.format(java.util.Locale.ROOT,"%.1f",n)
                info.addView(t.text("Аппарат (Д × Ш × В): "+f(dimensions.z)+" × "+f(dimensions.x)+" × "+f(dimensions.y)+" м",12f,t.white))
                info.addView(t.text("Место (Д × Ш × В): "+f(bay.length*metres)+" × "+f(bay.width*metres)+" × "+f(bay.clearanceHeight(hangarDeck)*metres)+" м",12f,t.white))
                info.addView(t.text("Вместимость по габаритам: "+capacity+" / 24",15f,if(capacity==24)t.cyan else t.gold,true))
                info.addView(t.text(if(bay.fits(craft,hangarDeck))"Габариты подходят с зазором 1 м" else "Габариты не подходят",12f,t.muted))
                info.addView(t.text("Габариты и парковочные места. Управление вылетом — в разделе авиации.",10f,t.muted))
                split.addView(info,LinearLayout.LayoutParams(0,-1,1f))
                body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
                val actions=t.row();smallAction(actions,"Назад в ангар"){open("Ангар")};smallAction(actions,"Управление авиацией"){open("Дроны")};smallAction(actions,"3D-осмотр"){open("Палубная группа")};smallAction(actions,"Модернизация"){open("Модернизация авиации")};body.addView(actions)
            }
            "Модернизация авиации"->{
                val tech=s.technology.level(TechTrack.AVIATION)
                body.addView(t.text("АВИАЦИЯ М7 · "+if(s.prologue.active)"исследование "+tech+" / 3" else "все чертежи доступны",12f,t.gold,true))
                val pair=t.row()
                for(kind in FighterWing.Kind.values()){
                    val item=if(kind==FighterWing.Kind.LIGHT)CargoItem.LIGHT_FIGHTER else CargoItem.HEAVY_FIGHTER
                    val card=detailPanel()
                    val mark=s.fighters.mark(kind)
                    val next=(mark+1).coerceAtMost(FighterWing.MAX_MARK)
                    val header=t.row().apply{gravity=android.view.Gravity.CENTER_VERTICAL}
                    header.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(t.dp(46),t.dp(37)))
                    val names=t.column()
                    names.addView(t.text(kind.label+" · Модификация "+mark+" / 3",13f,t.gold,true))
                    names.addView(t.text("В составе: "+s.fighters.total(kind)+" / "+FighterWing.COUNT_PER_KIND+" · готовых в запасе: "+s.productionQuantity(item),10f,t.white))
                    header.addView(names,LinearLayout.LayoutParams(0,-2,1f));card.addView(header)
                    fun stat(label:String,current:Int,after:Int,suffix:String){
                        val delta=if(mark<FighterWing.MAX_MARK)"  →  "+after+suffix else ""
                        card.addView(t.text(label+": "+current+suffix+delta,10.5f,t.white,true))
                    }
                    stat("Скорость",s.fighters.flightSpeed(kind).toInt(),(kind.speed*(100+s.fighters.speedBonus(kind,next))/100f).toInt()," м/с")
                    stat("Урон основного оружия",s.fighters.weaponDamage(kind,kind.gun),kind.gun.damage*(100+s.fighters.damageBonus(kind,next))/100,"")
                    stat("Снижение входящего урона",s.fighters.protectionBonus(kind),s.fighters.protectionBonus(kind,next),"%")
                    val materialList=t.column()
                    materialList.addView(t.text(if(mark==FighterWing.MAX_MARK)"Все модификации установлены" else "КОМПЛЕКТ МОДЕРНИЗАЦИИ · "+next,10f,t.gold,true))
                    s.fighterUpgradeMaterials(kind).forEach{need->
                        val row=t.row().apply{gravity=android.view.Gravity.CENTER_VERTICAL}
                        row.addView(MaterialGlyph(t,need.item),LinearLayout.LayoutParams(t.dp(19),t.dp(19)))
                        row.addView(t.text(need.item.label,10f,t.white).apply{maxLines=2},LinearLayout.LayoutParams(0,-2,1f))
                        row.addView(t.text(need.available.toString()+" / "+need.required,10f,if(need.missing>0)0xffff777d.toInt() else 0xff70e5a8.toInt(),true))
                        materialList.addView(row)
                    }
                    card.addView(ScrollView(t.c).apply{addView(materialList);isFillViewport=false},LinearLayout.LayoutParams(-1,0,1f))
                    val block=s.fighterUpgradeBlock(kind)
                    val ready=s.canUpgradeFighter(kind)
                    card.addView(t.text(block?:if(ready)"Комплект готов · применится ко всему классу" else "Не хватает свободных комплектующих",9.5f,if(ready)0xff70e5a8.toInt() else t.muted).apply{maxLines=2})
                    card.addView(tabletButton(t,if(mark>=FighterWing.MAX_MARK)"Установлено" else "Установить модификацию "+next,ready){
                        if(s.upgradeFighter(kind))update(page)else notice("Проверьте материалы и готовность ангара")
                    }.apply{isEnabled=ready},LinearLayout.LayoutParams(-1,t.compactHeight(33,28)))
                    val actions=t.row()
                    actions.addView(tabletButton(t,if(s.productTechAllowed(item))"Изготовить" else "Изучить чертёж"){
                        if(s.productTechAllowed(item)){
                            productionFilter=3;productionChoice=ProductionPlanner.targets.indexOf(item).coerceAtLeast(0);productionPages["catalog"]=0;open("Бортовой ИИ")
                        }else open("Лаборатория")
                    },LinearLayout.LayoutParams(0,t.compactHeight(34,29),1f))
                    actions.addView(tabletButton(t,"Пополнить"){
                        if(s.replenishHangar(item,Int.MAX_VALUE)>0)update(page)else notice("Нет готовых аппаратов или М7 не остановлен")
                    }.apply{isEnabled=s.replaceableAirframes(item)>0},LinearLayout.LayoutParams(0,t.compactHeight(34,29),1f))
                    card.addView(actions)
                    pair.addView(card,LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(t.dp(2),0,t.dp(2),0)})
                }
                body.addView(pair,LinearLayout.LayoutParams(-1,0,1f))
                val row=t.row()
                smallAction(row,"Лаборатория"){open("Лаборатория")}
                smallAction(row,"Управление вылетом"){droneTab=0;open("Дроны")}
                body.addView(row)
            }
            "Фракции"->{
                if(!testMode||prefs.getBoolean("experimental",false)||s.prologue.active){
                    fun surface(fill:Int=0xff142331.toInt())=t.panel(fill)
                    fun flat(label:String,active:Boolean=false,run:()->Unit)=tabletButton(t,label,active,run)

                    val content=t.column()
                    body.addView(content,LinearLayout.LayoutParams(-1,0,1f))
                    var tab=0
                    var dossier=-1
                    var selectedFaction:Int?=null
                    val unrestricted=testMode||!s.prologue.active
                    fun render(){
                        content.removeAllViews()
                        val known=(0..3).filter{s.prologue.factionKnown(it)||testMode}
                        val available=known+if(s.pirateFactionKnown||testMode) listOf(4) else emptyList()
                        if(selectedFaction?.let{it in available}!=true)selectedFaction=null
                        if(selectedFaction==null){
                            if(available.isEmpty()){
                                content.addView(t.text("Данных о цивилизациях пока нет",16f,t.gold,true))
                                content.addView(t.text("Установите первый контакт или обнаружьте пиратов. АСТРА добавит сведения в архив.",13f,t.white))
                                return
                            }
                            val row=t.row().apply{gravity=android.view.Gravity.CENTER}
                            val emptyWeight=(5-available.size).coerceAtLeast(0)/2f
                            if(emptyWeight>0)row.addView(View(t.c),LinearLayout.LayoutParams(0,-1,emptyWeight))
                            available.forEach{i->
                                row.addView(factionBannerArt.view(i){selectedFaction=i;if(i!=4)racePreview=i;tab=0;dossier=-1;render()},LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(t.dp(2),0,t.dp(2),0)})
                            }
                            if(emptyWeight>0)row.addView(View(t.c),LinearLayout.LayoutParams(0,-1,emptyWeight))
                            content.addView(row,LinearLayout.LayoutParams(-1,0,1f))
                            return
                        }
                        val top=t.row()
                        top.addView(flat("‹ Фракции"){selectedFaction=null;render()},LinearLayout.LayoutParams(t.dp(92),t.compactHeight(31,26)))
                        val title=if(selectedFaction==4)t.text("ПИРАТСКОЕ ОБЪЕДИНЕНИЕ",16f,GalaxyOwner.PIRATE.colour,true) else factionTitle(racePreview,Catalog.factions[racePreview].name.uppercase(),16f)
                        if(selectedFaction==4){
                            val badge=galaxyOwnerBadge(GalaxyOwner.PIRATE);badge.setBounds(0,0,t.dp(24),t.dp(24));title.setCompoundDrawables(badge,null,null,null);title.compoundDrawablePadding=t.dp(5)
                        }
                        top.addView(title,LinearLayout.LayoutParams(0,-2,1f));content.addView(top)
                        if(selectedFaction==4){
                            val tabs=t.row()
                            listOf("История","Флот","Убежище","Дипломатия").forEachIndexed{i,label->tabs.addView(flat(label,tab==i){tab=i;dossier=-1;render()},LinearLayout.LayoutParams(0,t.compactHeight(32,25),1f))}
                            content.addView(tabs)
                            val info=t.column().apply{background=surface();setPadding(t.dp(6),t.dp(4),t.dp(6),t.dp(4))}
                            if(tab==0){
                                info.addView(t.text("Независимые налётчики",15f,GalaxyOwner.PIRATE.colour,true))
                                info.addView(t.text("Пиратское объединение состоит из представителей разных цивилизаций. Разрозненные экипажи используют захваченные и переделанные корабли, занимаются налётами, вымогательством и сбором добычи. Они не подчиняются правительствам исходных рас. Объединение держится на взаимной выгоде и разделе добычи, а не общей идеологии. Одни экипажи ищут прибыль, другие — независимость или укрытие от властей. Их череп обозначает принадлежность к объединению, а не расу.",13f,t.white))
                            }else if(tab==1){
                                val hulls=s.factionIntel.pirateHulls()
                                if(hulls.isEmpty())info.addView(t.text("Классы пиратских кораблей пока не опознаны.",12f,t.muted))
                                hulls.forEach{h->
                                    val origin=if(s.prologue.factionKnown(h.origin)||testMode)Catalog.factions[h.origin].name else "Неизвестное происхождение"
                                    val name=if(h.civilian)CivilianFleet.ships(h.origin)[h.model].name else Catalog.factions[h.origin].classes[h.model]
                                    val card=t.row()
                                    card.addView(ShipPreview(t,h.model,h.origin,com.astraquor.game.render.PirateLivery.apply(com.astraquor.game.render.AltairTraffic.ship(h.civilian,h.model,h.origin))),LinearLayout.LayoutParams(t.dp(130),t.dp(83)))
                                    card.addView(t.text("Пиратский корпус · "+name+"\n"+origin,12f,t.white),LinearLayout.LayoutParams(0,-2,1f));info.addView(card)
                                }
                            }else if(tab==2){
                                info.addView(t.text(if(s.factionIntel.pirateBaseKnown||testMode)"Обнаружено пиратское убежище · система "+PirateBase.SECTOR else "Местоположение убежища неизвестно. Требуется разведка.",13f,t.white))
                            }else{
                                info.addView(t.text("Независимые · потенциально враждебные",15f,GalaxyOwner.PIRATE.colour,true))
                                info.addView(t.text("Официальной дипломатии, торговли и договоров нет. Возможны требования выкупа или нападение.",12f,t.white))
                            }
                            content.addView(ScrollView(t.c).apply{addView(info)},LinearLayout.LayoutParams(-1,0,1f))
                            return
                        }
                        val f=Catalog.factions[racePreview]
                        val tabs=t.row()
                        listOf("История","Военный флот","Гражданский","Станции","Дипломатия").forEachIndexed{i,label->
                            tabs.addView(flat(label,i==tab){tab=i;factionTab=when(i){1->1;2->3;3->4;4->5;else->0};dossier=-1;render()},LinearLayout.LayoutParams(0,t.compactHeight(32,25),1f))
                        }
                        content.addView(tabs)
                        if(tab==0){
                            val scroll=ScrollView(t.c);val info=t.column().apply{background=surface();setPadding(t.dp(6),t.dp(5),t.dp(6),t.dp(5))}
                            info.addView(t.text(f.epithet,15f,f.color,true));info.addView(t.text(f.history,13f,t.white))
                            info.addView(t.text("ОСОБЕННОСТИ",12f,t.orange,true))
                            f.traits.forEach{info.addView(t.text("• "+it,12f,t.white))}
                            if(known.size==4){
                                info.addView(t.text("ИСТОРИЯ ВСЕЛЕННОЙ",12f,t.orange,true))
                                info.addView(t.text(Catalog.universeHistory,12f,t.white))
                                Catalog.universeTimeline.forEach{(date,event)->info.addView(t.text(date+" · "+event,11f,t.muted))}
                            }
                            scroll.addView(info);content.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
                        }else if(tab==1||tab==2){
                            val civilian=tab==2
                            fun model(i:Int)=if(civilian)ShipPreview(t,i,racePreview,CivilianFleet.preview(CivilianFleet.ships(racePreview)[i])) else ShipPreview(t,i,racePreview)
                            fun name(i:Int)=if(civilian)CivilianFleet.ships(racePreview)[i].name else f.classes[i]
                            val knownModels=if(unrestricted)(0..5).toList() else s.factionIntel.ships(racePreview,civilian)
                            if(knownModels.isEmpty()){content.addView(t.text("Ни один класс пока не опознан. Используйте радар или разведчиков.",13f,t.muted));return}
                            if(dossier !in knownModels)dossier=-1
                            if(dossier<0){
                                for(group in knownModels.chunked(3)){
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
                        }else if(tab==4){
                            playerDiplomacyPanel(content,racePreview.coerceIn(0,3))
                        }else{
                            if(racePreview !in 0..3){
                                content.addView(t.text("Каталог станций этой фракции пока не готов.",13f,t.muted))
                            }else{
                                val knownStations=if(unrestricted)(0..3).toList() else s.factionIntel.stations(racePreview)
                                if(knownStations.isEmpty()){content.addView(t.text("Станции пока не обнаружены. Исследуйте систему.",13f,t.muted));return}
                                if(stationChoice !in knownStations)stationChoice=knownStations.first()
                                val vektar=racePreview==0
                                val siran=racePreview==1
                                val elior=racePreview==3
                                val stationSector=when{elior->OrionStations.SECTOR;siran->SiriusStations.SECTOR;else->VegaStations.SECTOR}
                                val station=when{ elior->EliorStations.preview(stationChoice);siran->SiranStations.preview(stationChoice);vektar->VektarStations.preview(stationChoice);else->TargonStations.ships[stationChoice] }
                                val row=t.row()
                                val art=t.column()
                                art.addView(ShipPreview(t,stationChoice,racePreview,station,stationPreview=true),LinearLayout.LayoutParams(-1,0,1f))
                                val choices=t.row()
                                listOf("Верфь","Переработка","Торговля","Военная").forEachIndexed{i,n->if(i in knownStations)choices.addView(flat(n,i==stationChoice){stationChoice=i;render()},LinearLayout.LayoutParams(0,t.compactHeight(32,25),1f))}
                                art.addView(choices);row.addView(art,LinearLayout.LayoutParams(0,-1,1.4f))
                                val info=t.column().apply{background=surface();setPadding(t.dp(5),t.dp(4),t.dp(5),t.dp(4))}
                                info.addView(t.text(station.name,15f,f.color,true))
                                if((vektar||siran||elior)&&(unrestricted||s.prologue.visited(stationSector)))info.addView(t.text("Сектор "+stationSector+" · орбитальная станция",11f,t.muted))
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
                    factionBack={if(selectedFaction!=null){selectedFaction=null;render();true}else false}
                    render()
                }else{
                section(body,"РАСЫ ВСЕЛЕННОЙ ASTRAQUOR","Четыре цивилизации · 24 боевых + 24 гражданских корабля")
                tabs(body,listOf("Расы","Флот","История","Гражданский флот","Станции","Дипломатия"),factionTab){if(it!=factionTab){factionTab=it;open(page)}}
                when(factionTab){
                    5->playerDiplomacyPanel(body)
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
                    val content=t.column()
                    body.addView(content,LinearLayout.LayoutParams(-1,0,1f))
                    fun render(){
                        content.removeAllViews()
                        val slot=selectedMount.coerceIn(0,WeaponLayout.classes.lastIndex)
                        val current=s.turretSlots[slot]
                        val mount=WeaponLayout.classes[slot]
                        val types=TurretType.values().filter{it.mount==mount}.sortedBy{it.family.ordinal}
                        val choice=types[weaponChoice.coerceIn(types.indices)]
                        val classes=t.row()
                        MountClass.values().forEach{kind->
                            classes.addView(tabletButton(t,"Класс "+kind.name,kind==mount){selectedMount=WeaponLayout.classes.indexOf(kind);weaponChoice=0;render()},LinearLayout.LayoutParams(0,t.compactHeight(30,26),1f).apply{setMargins(t.dp(1),0,t.dp(1),t.dp(2))})
                        }
                        content.addView(classes)
                        val split=t.row().apply{gravity=android.view.Gravity.TOP}
                        fun column(weight:Float)=detailPanel().apply{split.addView(this,LinearLayout.LayoutParams(0,-1,weight).apply{setMargins(t.dp(2),0,t.dp(2),0)})}
                        val catalog=column(1.1f)
                        catalog.addView(t.text("КАТАЛОГ",11f,t.gold,true))
                        types.forEachIndexed{i,type->
                            val row=t.row().apply{background=menuSurface(t,type==choice);setOnClickListener{weaponChoice=i;render()}}
                            row.addView(ShipPreview(t,0,4,com.astraquor.game.render.ArkonM7.weaponPreview(type),staticImage=true),LinearLayout.LayoutParams(0,-1,.8f))
                            val labels=t.column().apply{gravity=android.view.Gravity.CENTER_VERTICAL}
                            labels.addView(t.text(type.family.label,11f,if(type==choice)t.gold else t.white,true).apply{maxLines=2})
                            labels.addView(t.text(if(s.techAllowed(M7Tech.turret(type)))"Запас: "+s.turretStock[type.ordinal] else "Не изучено",10f,t.muted))
                            row.addView(labels,LinearLayout.LayoutParams(0,-1,1.2f))
                            catalog.addView(row,LinearLayout.LayoutParams(-1,0,1f).apply{bottomMargin=t.dp(3)})
                        }
                        val detail=column(1.55f)
                        detail.addView(t.text(choice.label,15f,t.white,true))
                        s.techBlock(M7Tech.turret(choice))?.let{detail.addView(t.text(it,10f,t.gold,true))}
                        detail.addView(ShipPreview(t,0,4,com.astraquor.game.render.ArkonM7.weaponPreview(choice),staticImage=true),LinearLayout.LayoutParams(-1,0,1f))
                        fun metric(name:String,value:Double,limit:Double,unit:String,color:Int){
                            val row=t.row();row.addView(t.text(name,10f,t.muted),LinearLayout.LayoutParams(0,-2,1f))
                            row.addView(t.text(java.lang.String.format(java.util.Locale.ROOT,"%.1f",value).removeSuffix(".0")+unit,10f,t.white,true));detail.addView(row)
                            detail.addView(HudMeter(t,color,1000).apply{this.value=(value/limit.coerceAtLeast(.001)*1000).toInt().coerceIn(0,1000)},LinearLayout.LayoutParams(-1,t.dp(4)))
                        }
                        metric("Урон (мод.)",s.upgradedWeaponDamage(choice.damage,0).toDouble(),types.maxOf{s.upgradedWeaponDamage(it.damage,0).toDouble()},"",t.gold)
                        metric("Урон/с",s.upgradedWeaponDamage(choice.damage,0).toDouble()/choice.interval,types.maxOf{s.upgradedWeaponDamage(it.damage,0).toDouble()/it.interval},"",0xff70e5a8.toInt())
                        metric("Дальность",choice.range.toDouble()/1000,types.maxOf{it.range.toDouble()/1000}," км",t.shield)
                        metric("Цикл",choice.interval.toDouble(),types.maxOf{it.interval.toDouble()}," с",0xff54cba3.toInt())
                        metric("Энергия",choice.energy.toDouble(),types.maxOf{it.energy.toDouble()}," Э",0xffb99bef.toInt())
                        val rig=column(1.15f)
                        rig.addView(t.text("КРЕПЛЕНИЯ М7",11f,t.gold,true))
                        WeaponLayout.classes.indices.chunked(3).forEach{group->
                            val row=t.row()
                            group.forEach{i->row.addView(tabletButton(t,WeaponLayout.classes[i].name+"-"+(i+1),i==slot){selectedMount=i;render()}.apply{if(i!=slot)setTextColor(if(s.turretSlots[i]!=null)0xff70e5a8.toInt() else t.muted)},LinearLayout.LayoutParams(0,t.compactHeight(27,23),1f).apply{setMargins(t.dp(1),t.dp(1),t.dp(1),t.dp(1))})}
                            rig.addView(row)
                        }
                        rig.addView(t.text("Слот "+(slot+1)+" · "+(current?.label?:"Свободен"),10f,t.white))
                        fun action(label:String,enabled:Boolean=true,primary:Boolean=false,run:()->Unit){
                            rig.addView((if(primary)t.goldButton(label,run)else tabletButton(t,label,false,run)).apply{isEnabled=enabled;textSize=10f},LinearLayout.LayoutParams(-1,0,1f).apply{topMargin=t.dp(2)})
                        }
                        action("Установить",!s.battle&&current!=choice&&s.turretStock[choice.ordinal]>0,true){if(s.equipTurret(slot,choice))update(page)}
                        val purchase=t.row()
                        purchase.addView(tabletButton(t,"Купить · "+choice.price){if(s.buyTurret(choice))update(page)}.apply{isEnabled=s.techAllowed(M7Tech.turret(choice))&&s.credits>=choice.price;textSize=9f},LinearLayout.LayoutParams(0,-1,1f))
                        purchase.addView(EquipmentAssemblyUi.button(t,s,M7Recycling.Key(M7Recycling.Source.TURRET,choice.ordinal)){update(page)},LinearLayout.LayoutParams(0,-1,1f))
                        rig.addView(purchase,LinearLayout.LayoutParams(-1,0,1f).apply{topMargin=t.dp(2)})
                        action("Снять",current!=null&&!s.battle){if(s.removeTurret(slot))update(page)}
                        action("Сравнить с текущей",current!=null){
                            current?.let{old->
                                val metrics=EquipmentComparison.turrets(s,old,choice)
                                val panel=t.column()
                                panel.addView(t.text(old.label+"  →  "+choice.label,12f,t.gold,true))
                                val header=t.row()
                                listOf("Характеристика","Сейчас","Выбор","Δ").forEachIndexed{i,label->header.addView(t.text(label,10f,t.muted,true),LinearLayout.LayoutParams(0,-2,if(i==0)1.5f else 1f))}
                                panel.addView(header)
                                metrics.forEach{m->
                                    val row=t.row().apply{background=menuSurface(t)}
                                    val color=when(m.improvement){1->0xff70e5a8.toInt();-1->0xffff777d.toInt();else->t.muted}
                                    listOf(m.label,m.display(m.current),m.display(m.selected),m.delta).forEachIndexed{i,value->row.addView(t.text(value,11f,if(i==3)color else t.white,i>=2),LinearLayout.LayoutParams(0,-2,if(i==0)1.5f else 1f))}
                                    panel.addView(row,LinearLayout.LayoutParams(-1,t.compactHeight(32,27)))
                                }
                                GameInfoDialog.show(t,"Сравнение · "+mount.name,panel)
                            }
                        }
                        rig.addView(MaterialRequirementsUi.upgradeButton(t,s,0){update(page)},LinearLayout.LayoutParams(-1,0,1f).apply{topMargin=t.dp(2)})
                        action("Осмотр М7"){open("Ангар")}
                        content.addView(split,LinearLayout.LayoutParams(-1,0,1f))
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
                val buy=t.goldButton("Купить "+choice.price){if(s.buyTurret(choice))update(page)}.apply{isEnabled=s.techAllowed(M7Tech.turret(choice))&&s.credits>=choice.price}
                val equip=t.button("Установить"){if(s.equipTurret(slot,choice))update(page)}.apply{isEnabled=s.turretStock[choice.ordinal]>0&&current!=choice}
                listOf(buy,equip,EquipmentAssemblyUi.button(t,s,M7Recycling.Key(M7Recycling.Source.TURRET,choice.ordinal)){update(page)}).forEach{buttons.addView(it,LinearLayout.LayoutParams(0,t.compactHeight(32,26),1f))}
                info.addView(buttons);info.addView(MaterialRequirementsUi.upgradeButton(t,s,0){update(page)},LinearLayout.LayoutParams(-1,t.compactHeight(32,26)));split.addView(info,LinearLayout.LayoutParams(0,-1,1.35f))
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
                    val card=t.row().apply{background=menuSurface(t,i==choice);gravity=android.view.Gravity.CENTER_VERTICAL;setOnClickListener{equipmentChoice[page]=i;open(page)}}
                    card.addView(MissileCardArt(t,i),LinearLayout.LayoutParams(0,-1,0.9f))
                    val labels=t.column().apply{gravity=android.view.Gravity.CENTER_VERTICAL}
                    labels.addView(t.text(type.label,11f,if(i==choice)t.gold else t.white,true).apply{maxLines=2})
                    labels.addView(t.text(s.missileTotal(type).toString()+" шт.",9f,0xff54cba3.toInt()))
                    card.addView(labels,LinearLayout.LayoutParams(0,-1,1.2f))
                    list.addView(card,LinearLayout.LayoutParams(-1,0,1f).apply{bottomMargin=t.dp(2)})
                }
                val detail=column(1.55f)
                detail.addView(t.text(item.label,15f,t.white,true))
                s.techBlock(M7Tech.missile(item))?.let{detail.addView(t.text(it,10f,t.gold,true))}
                detail.addView(MissileCardArt(t,choice),LinearLayout.LayoutParams(-1,0,1f))
                detail.addView(t.text(listOf("Перехват быстрых целей","Универсальное вооружение","Поражение крупных кораблей","Разрушение щитов","Подавление атак")[choice],9f,t.muted))
                fun metric(label:String,amount:Double,max:Double,color:Int){
                    val row=t.row();row.addView(t.text(label,9f,t.muted),LinearLayout.LayoutParams(0,-2,1f))
                    row.addView(t.text(amount.toString().removeSuffix(".0"),9f,t.white,true));detail.addView(row)
                    detail.addView(HudMeter(t,color,1000).apply{value=(amount/max.coerceAtLeast(1.0)*1000).toInt().coerceIn(0,1000)},LinearLayout.LayoutParams(-1,t.dp(3)))
                }
                metric("Урон (мод.)",s.upgradedWeaponDamage(item.damage,1).toDouble(),types.maxOf{s.upgradedWeaponDamage(it.damage,1).toDouble()},t.orange)
                metric("Дальность, км",item.rangeMetres.toDouble()/1000,types.maxOf{it.rangeMetres.toDouble()}/1000,t.shield)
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
                launch.addView(t.text(if(s.installed[1])"Готовы "+states.count{it==MissileBay.CellState.READY}+" / "+states.size else "Шахты закрыты · ПУ не установлена",11f,if(s.installed[1])0xff54cba3.toInt() else t.gold,true))
                launch.addView(t.text(if(s.installed[1])"Заряжена: "+current.label else "Боеприпасы в резерве",10f,t.muted))
                fun action(label:String,active:Boolean=false,run:()->Unit)=tabletButton(t,label,active,run).apply{maxLines=1;textSize=9f}
                fun add(label:String,active:Boolean=false,run:()->Unit){launch.addView(action(label,active,run),LinearLayout.LayoutParams(-1,0,1f))}
                val firing=t.row()
                firing.addView(action("Одна",!s.missileSalvo){s.missileSalvo=false;update(page)},LinearLayout.LayoutParams(0,-1,1f))
                firing.addView(action("Залп",s.missileSalvo){s.missileSalvo=true;update(page)},LinearLayout.LayoutParams(0,-1,1f))
                launch.addView(firing,LinearLayout.LayoutParams(-1,0,1f))
                add(if(s.autoMissiles)"Автозапуск: ВКЛ" else "Автозапуск: ВЫКЛ",s.autoMissiles){s.autoMissiles=!s.autoMissiles;update(page)}
                if(!s.installed[1])add("Установить ПУ"){openModule(1)}
                else add(if(item==current)"Загружена" else "Загрузить",item==current){if(item!=current&&s.selectMissile(item))update(page)}
                launch.addView(MaterialRequirementsUi.upgradeButton(t,s,1){update(page)},LinearLayout.LayoutParams(-1,0,1f))
                add("Производство"){open("Бортовой ИИ")}
                add("В резерв · "+s.missilePacked(item)){if(s.transferMissiles(item,9999)>0)update(page)}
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
                    "Выработка +10%",4,s::buyReactor,s::sellReactor,s::equipReactor)
            }
            "Двигатели"->{
                equipment(body,page,EngineType.values().toList(),s.engine.ordinal,s.upgrades[5],
                    {it.label},{it.price},{s.engineStock[it.ordinal]},{EnginePreview(t,it)},
                    {it.role+"\nТяга: расход при 100% мощности без манёвра и круиза."},
                    "Скорость "+s.flightProfile.forward.toInt()+" м/с · поворот "+s.flightProfile.yaw.toInt()+"°/с",
                    "Улучшить манёвренность",5,s::buyEngine,s::sellEngine,s::equipEngine,
                    comparison={a,b->EquipmentComparison.engines(s,a,b)})
            }
            "Бронепластины"->{
                equipment(body,page,ArmorPlate.values().toList(),s.armorPlate.ordinal,s.upgrades[2],
                    {it.label},{it.price},{s.armorStock[it.ordinal]},{ArmorPlatePreview(t,it)},
                    {it.role+"\nЗамена не устраняет повреждения."},
                    "Броня "+s.armor+" / "+s.maxArmor+" · сопротивление "+s.armorResistanceFor(s.armorPlate)+"%",
                    "Прочность +5%",2,s::buyArmor,s::sellArmor,s::equipArmor,
                    comparison={a,b->EquipmentComparison.armor(s,a,b)})
            }
            "Генераторы щитов"->{
                equipment(body,page,ShieldGenerator.values().toList(),s.shieldGenerator.ordinal,s.upgrades[3],
                    {it.label},{it.price},{s.shieldStock[it.ordinal]},{ShieldGeneratorPreview(t,it)},
                    {ShieldGeneratorPreview.role(it)+"\nЗадержка — время до восстановления после попадания."},
                    "Щит "+s.shield+" / "+s.maxShield+" · "+s.shieldRecoveryRate+"/с",
                    "Регенерация +10%",3,s::buyShield,s::sellShield,s::equipShield,
                    comparison={a,b->EquipmentComparison.shields(s,a,b)})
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
                val actionsRow=t.row()
                listOf(action,upgrade).forEachIndexed{i,button->
                    actionsRow.addView(button,LinearLayout.LayoutParams(0,t.compactHeight(34,28),1f).apply{if(i<1)rightMargin=t.dp(4)})
                }
                detail.addView(actionsRow,LinearLayout.LayoutParams(-1,-2))
                split.addView(detail,LinearLayout.LayoutParams(0,-1,1f))
                body.addView(split,LinearLayout.LayoutParams(-1,0,1f))

                val moduleButtons=mutableMapOf<Int,Button>()
                val filterButtons=mutableListOf<Button>()
                // Keep legacy storage indices unchanged for old saves; index 7 is only a UI alias for the built-in evasion system.
                val moduleOrder=listOf(0,1,2,3,4,5,6,9,10,7)
                fun moduleName(i:Int)=if(i==7)"Модуль уклонения" else Catalog.modules[i]
                fun moduleEquipped(i:Int)=when(i){0->s.turretSlots.any{it!=null}; in 2..7->true;else->s.installed[i]}
                fun visibleModules()=moduleOrder.filter{i->(moduleTab==0||moduleTab==(if(i<2)1 else if(i<4)2 else 3))}
                fun refreshListSelection(){
                    moduleButtons.forEach{(i,button)->
                        val selected=i==selectedModule
                        button.text=when(i){0->"Турели · 9 креплений";2->"Броня · "+s.armorPlate.label;3->"Щит · "+s.shieldGenerator.label;4->"Реактор · "+s.reactor.label;5->"Двигатель · "+s.engine.label;6->"Сканер · "+s.scanner.label;7->"Уклонение · встроен";9,10->moduleName(i)+" · "+(if(s.installed[i])"установлен" else "не установлен");else->moduleName(i)+" · "+(if(moduleEquipped(i))"установлен" else "не установлен")}
                        button.isSelected=selected
                        button.background=t.buttonSurface(t.cyan,selected)
                        button.setTextColor(if(selected)t.cyan else t.white)
                    }
                    installedLabel.text="Установлено: "+moduleOrder.count{moduleEquipped(it)}+" / "+moduleOrder.size
                    creditsLabel.text="◈ "+s.credits+" кр."
                }
                fun refreshDetail(){
                    val i=selectedModule;val n=moduleName(i)
                    info.removeAllViews()
                    upgrade.background=t.buttonSurface(t.orange,true);upgrade.setTextColor(t.white)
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
                    if(i in listOf(7,9,10)){
                        val kind=when(i){9->SpecialModuleKind.REPAIR;10->SpecialModuleKind.EMP;else->SpecialModuleKind.EVASION}
                        val ability=when(i){9->3;10->4;else->5}
                        val fitted=moduleEquipped(i)
                        info.addView(SpecialModulePreview(t,kind),LinearLayout.LayoutParams(-1,t.compactHeight(105,85)))
                        info.addView(t.text(if(fitted)"✓ "+(if(i==7)"Встроенная система" else "Установлен") else "Не установлен",13f,if(fitted)0xff4de7aa.toInt() else t.muted,true))
                        val description=when(i){
                            9->"Аварийно восстанавливает корпус · +"+s.combat.repairAmount(s)+" ед.\nРасход 120 Э · перезарядка 9 с"
                            10->"Подавляет выбранную цель · "+s.combat.empDuration(s)+" с\nДальность 4,2 км · расход 85 Э · перезарядка 8 с"
                            else->"Снижает входящий урон на 75% на 2 с\nРасход 55 Э · перезарядка 5 с"
                        }
                        info.addView(t.text(description,12f,t.white))
                        if(i!=7){
                            info.addView(t.text("Запас: "+s.stock[i]+" шт. · уровень "+s.upgrades[i]+"/10",12f,t.gold,true))
                            info.addView(EquipmentAssemblyUi.button(t,s,M7Recycling.Key(M7Recycling.Source.LEGACY,i)){changed();refreshDetail()},LinearLayout.LayoutParams(-1,t.compactHeight(32,27)))
                            action.text=if(fitted)"Снять" else "Установить"
                            action.isEnabled=!s.battle&&(fitted||s.stock[i]>0)
                            upgrade.text="Улучшить · "+s.upgrades[i]+"/10"
                            MaterialRequirementsUi.style(t,upgrade,s.canUpgradeModule(i,false)||s.canUpgradeModule(i,true),true)
                        }else{
                            action.text="Встроен";action.isEnabled=false
                            upgrade.text="Штатная система";upgrade.isEnabled=false
                        }
                        val block=s.combat.systemBlock(s,ability)
                        info.addView(t.text(if(block==null)"✓ Готово к активации" else if(fitted&&!s.battle)"Активация: «Системы» в бою" else block,11f,if(block==null)0xff4de7aa.toInt() else t.muted))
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
                    if(M7EquipmentBlueprints.find(M7Recycling.Key(M7Recycling.Source.LEGACY,i))!=null)info.addView(EquipmentAssemblyUi.button(t,s,M7Recycling.Key(M7Recycling.Source.LEGACY,i)){changed();refreshDetail()},LinearLayout.LayoutParams(-1,t.compactHeight(33,28)))
                    info.addView(t.text(if(s.installed[i])"● Установлен" else "○ Свободный слот",14f,if(s.installed[i])0xff4de7aa.toInt() else t.muted,true))
                    info.addView(t.text("В инвентаре: "+s.stock[i],13f,t.white))
                    info.addView(t.text("Уровень: "+s.upgrades[i],13f,t.gold,true))
                    info.addView(t.text("Тестовые параметры. Балансировка позднее.",12f,t.muted))
                    infoScroll.scrollTo(0,0)
                    action.text=if(s.installed[i])"Снять модуль" else "Установить модуль"
                    action.background=t.buttonSurface(if(s.installed[i])0xffff9c36.toInt() else 0xff48e4a0.toInt())
                    action.isEnabled=s.installed[i]||s.stock[i]>0
                    upgrade.text="Повысить уровень · "+s.upgrades[i].coerceIn(0,10)+"/10"
                    MaterialRequirementsUi.style(t,upgrade,s.canUpgradeModule(i,false)||s.canUpgradeModule(i,true),true)
                }
                fun rebuildList(){
                    val visible=visibleModules()
                    if(selectedModule !in visible)selectedModule=visible.first()
                    list.removeAllViews();moduleButtons.clear()
                    visible.forEach{i->
                        val button=t.button(moduleName(i)){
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
                    if(i in 9..10&&s.battle)return@setOnClickListener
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
                    MaterialRequirementsUi.showUpgrade(t,s,i){changed();refreshListSelection();refreshDetail()}
                }
                rebuildList()
                trackScroll("equipment:"+page,listScroll)
                if(revealModule){moduleButtons[selectedModule]?.let{reveal(listScroll,it)};revealModule=false}
            }
            "Экипаж"->{
                val members=CrewMember.values()
                val selected=members[crewChoice.coerceIn(0,members.lastIndex)]
                val split=t.row().apply{gravity=android.view.Gravity.TOP}
                val roster=t.column()
                fun headshot(member:CrewMember)=CrewPortraitCard(t,member)
                fun compactText(value:String,size:Float,color:Int,bold:Boolean=false)=t.text(value,size,color,bold).apply{
                    maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END
                    if(android.os.Build.VERSION.SDK_INT>=26)setAutoSizeTextTypeUniformWithConfiguration(7,size.toInt().coerceAtLeast(8),1,android.util.TypedValue.COMPLEX_UNIT_SP)
                }
                members.toList().chunked(4).forEach{group->
                    val row=t.row()
                    group.forEach{member->
                        val chosen=member==selected
                        val card=t.column().apply{background=menuSurface(t,chosen);setPadding(t.dp(2),t.dp(2),t.dp(2),t.dp(2))}
                        card.addView(headshot(member),LinearLayout.LayoutParams(-1,0,1f))
                        card.addView(compactText(member.fullName,10f,if(chosen)t.gold else t.white,true).apply{gravity=android.view.Gravity.CENTER},LinearLayout.LayoutParams(-1,t.dp(15)))
                        val memberRole=when(member){CrewMember.ASTRA->"ИИ М7";CrewMember.WALD->"Старший офицер";CrewMember.VOSS->"Вооружение";CrewMember.SOREN->"Наука";CrewMember.HALE->"Снабжение";else->member.role}
                        card.addView(compactText(memberRole,9f,t.muted).apply{gravity=android.view.Gravity.CENTER},LinearLayout.LayoutParams(-1,t.dp(13)))
                        val footer=t.row()
                        val lv=s.crew.level(member)
                        footer.addView(t.text("Ур. "+lv,9f,if(chosen)t.gold else t.white,true))
                        footer.addView(HudMeter(t,t.gold,CrewProgress.MAX_LEVEL).apply{value=lv},LinearLayout.LayoutParams(0,t.dp(4),1f).apply{leftMargin=t.dp(3);rightMargin=t.dp(2)})
                        card.addView(footer)
                        card.setOnClickListener{if(!chosen){crewChoice=member.ordinal;update(page)}}
                        row.addView(card,LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(t.dp(2),t.dp(2),t.dp(2),t.dp(2))})
                    }
                    roster.addView(row,LinearLayout.LayoutParams(-1,0,1f))
                }
                split.addView(roster,LinearLayout.LayoutParams(0,-1,1.25f).apply{rightMargin=t.dp(4)})
                val detail=detailPanel()
                val level=s.crew.level(selected)
                val rank=listOf("Специалист","Опытный","Эксперт","Ведущий эксперт","Мастер")[(level-1)/10]
                val dossier=CrewDossier.forMember(selected)
                val head=t.row().apply{gravity=android.view.Gravity.CENTER_VERTICAL}
                head.addView(headshot(selected),LinearLayout.LayoutParams(t.compactHeight(82,67),t.compactHeight(98,80)))
                val info=t.column()
                info.addView(t.text(selected.fullName,15f,t.white,true))
                info.addView(t.text(selected.role,11f,t.gold,true))
                info.addView(t.text(selected.personality,10f,t.muted))
                info.addView(t.text("Уровень "+level+"/"+CrewProgress.MAX_LEVEL+" · "+rank,11f,t.white,true))
                head.addView(info,LinearLayout.LayoutParams(0,-2,1f).apply{leftMargin=t.dp(4)})
                detail.addView(head)
                val floor=CrewProgress.threshold(level)
                val ceiling=CrewProgress.threshold((level+1).coerceAtMost(CrewProgress.MAX_LEVEL))
                val xp=s.crew.xp(selected)
                detail.addView(HudMeter(t,t.gold,1000).apply{value=if(level==CrewProgress.MAX_LEVEL)1000 else ((xp-floor)*1000/(ceiling-floor)).toInt().coerceIn(0,1000)},LinearLayout.LayoutParams(-1,t.dp(5)).apply{topMargin=t.dp(2)})
                val xpRow=t.row()
                xpRow.addView(t.text("Опыт: "+xp+" XP",10f,t.muted),LinearLayout.LayoutParams(0,-2,1f))
                xpRow.addView(t.text(if(level==CrewProgress.MAX_LEVEL)"Максимум" else "До уровня "+(level+1)+": "+(ceiling-xp)+" XP",10f,t.gold,true))
                detail.addView(xpRow)
                val tabs=t.row()
                listOf("Досье","Навыки").forEachIndexed{i,title->
                    tabs.addView(tabletButton(t,title,i==crewDossierTab){if(crewDossierTab!=i){crewDossierTab=i;update(page)}},LinearLayout.LayoutParams(0,t.compactHeight(29,25),1f).apply{setMargins(t.dp(1),t.dp(2),t.dp(1),t.dp(3))})
                }
                detail.addView(tabs)
                fun skillName(skill:CrewSkill)=when(skill){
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
                val content=t.column()
                val unlocked=s.crew.unlocked(selected).size
                if(crewDossierTab==0){
                    content.addView(t.text("ЛИЧНОЕ ДЕЛО",10f,t.gold,true))
                    content.addView(t.text(dossier.biography,11f,t.white))
                    content.addView(t.text("ОБЯЗАННОСТИ",10f,t.gold,true).apply{setPadding(t.dp(3),t.dp(5),t.dp(3),t.dp(1))})
                    content.addView(t.text(dossier.duties,10.5f,t.white))
                    content.addView(t.text(dossier.expertise,10f,t.shield,true))
                    val next=selected.perks.getOrNull(unlocked)
                    val summary=t.column().apply{background=menuSurface(t);setPadding(t.dp(4),t.dp(3),t.dp(4),t.dp(3))}
                    summary.addView(t.text("Навыки открыты: "+unlocked+"/"+selected.perks.size,10f,t.gold,true))
                    if(next!=null)summary.addView(t.text("Следующий · ур. "+((unlocked+1)*10)+" · "+skillName(next.skill)+" +"+next.percent+"%",10f,t.white))
                    else summary.addView(t.text("Все профессиональные навыки открыты",10f,0xff70e5a8.toInt(),true))
                    content.addView(summary,LinearLayout.LayoutParams(-1,-2).apply{topMargin=t.dp(3)})
                }else{
                    content.addView(t.text("Открыто "+unlocked+"/"+selected.perks.size+" навыков",10f,t.gold,true))
                    selected.perks.forEachIndexed{index,perk->
                        val required=(index+1)*10
                        val active=level>=required
                        val color=if(active)0xff70e5a8.toInt() else t.muted
                        val skill=t.row().apply{background=menuSurface(t,active);setPadding(t.dp(3),t.dp(3),t.dp(3),t.dp(3))}
                        val stage=t.column().apply{gravity=android.view.Gravity.CENTER}
                        stage.addView(t.text("Ур.",8f,t.muted))
                        stage.addView(t.text(required.toString(),14f,if(active)t.gold else t.white,true))
                        skill.addView(stage,LinearLayout.LayoutParams(t.dp(31),-2))
                        skill.addView(CrewSkillIcon(t,perk.skill,active),LinearLayout.LayoutParams(t.dp(32),t.dp(32)).apply{rightMargin=t.dp(3)})
                        val description=t.column()
                        description.addView(t.text(skillName(perk.skill),11f,t.white,true).apply{maxLines=2})
                        description.addView(t.text(if(active)"✓ Активен" else "Закрыт · до уровня "+required,9f,color))
                        skill.addView(description,LinearLayout.LayoutParams(0,-2,1f))
                        skill.addView(t.text("+"+perk.percent+"%",14f,if(active)0xff70e5a8.toInt() else t.gold,true))
                        content.addView(skill,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=t.dp(2)})
                    }
                }
                detail.addView(ScrollView(t.c).apply{isFillViewport=false;isVerticalScrollBarEnabled=true;addView(content,FrameLayout.LayoutParams(-1,-2))},LinearLayout.LayoutParams(-1,0,1f))
                split.addView(detail,LinearLayout.LayoutParams(0,-1,1.05f))
                body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
            }
            "Инвентарь"->{
                val pair=t.row().apply{gravity=android.view.Gravity.TOP}
                val inventory=detailPanel()
                inventory.addView(t.text("ЗАПАС ОБОРУДОВАНИЯ",11f,t.gold,true))
                val entries=listOf(Triple("Ракеты",s.missileStock.sum(),"Ракеты"),Triple("Турели",s.turretStock.sum(),"Вооружение"),Triple("Щиты",s.shieldStock.sum(),"Генераторы щитов"),Triple("Броня",s.armorStock.sum(),"Бронепластины"),Triple("Реакторы",s.reactorStock.sum(),"Реакторы"),Triple("Двигатели",s.engineStock.sum(),"Двигатели"),Triple("Сканеры",s.scannerStock.sum(),"Сканеры"),Triple("Аппараты",s.mining.integrity.available+s.scout.integrity.available+s.repairDrone.integrity.available,"Дроны"))
                entries.chunked(2).forEach{group->
                    val row=t.row()
                    group.forEach{(label,count,dest)->row.addView(tabletButton(t,label+"\n"+count+" шт."){open(dest)}.apply{textSize=12f},LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(t.dp(2),t.dp(2),t.dp(2),t.dp(2))})}
                    inventory.addView(row,LinearLayout.LayoutParams(-1,0,1f))
                }
                pair.addView(inventory,LinearLayout.LayoutParams(0,-1,1.2f).apply{rightMargin=t.dp(4)})
                val storage=detailPanel()
                storage.addView(t.text("ГРУЗОВЫЕ ОТСЕКИ",11f,t.gold,true))
                fun capacity(label:String,value:Long,max:Long,format:(Long)->String){
                    storage.addView(t.text(label+" · "+format(value)+" / "+format(max),11f,t.white,true))
                    storage.addView(HudMeter(t,t.shield,1000).apply{this.value=(value*1000/max).coerceIn(0,1000).toInt()},LinearLayout.LayoutParams(-1,t.dp(5)))
                }
                capacity("Трюм · масса",s.cargoHold.massKg,CargoHold.MASS_LIMIT,CargoHold::massText)
                capacity("Трюм · объём",s.cargoHold.volumeLitres,CargoHold.VOLUME_LIMIT,CargoHold::volumeText)
                capacity("Склад · масса",M7Workshop.warehouseMass(s.warehouse),5000000L,CargoHold::massText)
                capacity("Склад · объём",M7Workshop.warehouseVolume(s.warehouse),10000000L,CargoHold::volumeText)
                storage.addView(View(t.c),LinearLayout.LayoutParams(-1,0,1f))
                listOf("Грузовой трюм","Склад","Распределение трюма").forEach{dest->storage.addView(tabletButton(t,dest){open(dest)},LinearLayout.LayoutParams(-1,t.compactHeight(32,27)).apply{bottomMargin=t.dp(2)})}
                pair.addView(storage,LinearLayout.LayoutParams(0,-1,1f))
                body.addView(pair,LinearLayout.LayoutParams(-1,0,1f))
            }
            "Переработка"->{
                RecyclingScreen(t,s,body,recyclingChoice){changed()}.render()
                recyclingChoice=null
            }
            "Производственные линии"->{
                if(s.miningDroneLessonPending&&s.miningDroneJobActive&&s.prologue.markMiningDroneLineSeen())changed()
                val header=t.row()
                val countLabel=t.text("",12f,t.gold,true)
                val energyLabel=t.text("",11f,t.white,true)
                header.addView(countLabel,LinearLayout.LayoutParams(0,-2,1f))
                header.addView(energyLabel)
                body.addView(header)
                val labels=listOf("Переработка №1","Переработка №2","Компонентный цех","Сборочный цех")
                val refreshLines=mutableListOf<()->Unit>()
                for(rowIndex in 0..1){
                    val pair=t.row().apply{gravity=android.view.Gravity.TOP}
                    for(i in rowIndex*2..rowIndex*2+1){
                        val paused=s.workshop.isPaused(i)
                        val panel=detailPanel()
                        val heading=t.row()
                        heading.addView(t.text("Л"+(i+1)+" · "+labels[i],11f,t.gold,true).apply{maxLines=1},LinearLayout.LayoutParams(0,-2,1f))
                        val stateLabel=t.text("",10f,t.gold,true)
                        heading.addView(stateLabel)
                        panel.addView(heading)
                        val itemRow=t.row()
                        val art=FrameLayout(t.c)
                        itemRow.addView(art,LinearLayout.LayoutParams(t.dp(30),t.dp(30)))
                        val itemInfo=t.column()
                        val itemLabel=t.text("",11.5f,t.white,true).apply{maxLines=2}
                        val detail=t.text("",10f,t.muted).apply{maxLines=2}
                        itemInfo.addView(itemLabel);itemInfo.addView(detail)
                        itemRow.addView(itemInfo,LinearLayout.LayoutParams(0,-2,1f))
                        panel.addView(itemRow,LinearLayout.LayoutParams(-1,0,1f))
                        val meter=HudMeter(t,if(paused)t.muted else t.orange,100)
                        panel.addView(meter,LinearLayout.LayoutParams(-1,t.dp(5)).apply{bottomMargin=t.dp(2)})
                        val actions=t.row()
                        actions.addView(tabletButton(t,if(paused)"Продолжить" else "Пауза",paused){s.workshop.togglePause(i);update(page)},LinearLayout.LayoutParams(0,t.compactHeight(28,24),1f))
                        actions.addView(tabletButton(t,"Детали"){WorkshopLineUi.show(t,s,i,labels[i])},LinearLayout.LayoutParams(0,t.compactHeight(28,24),.8f).apply{leftMargin=t.dp(2)})
                        panel.addView(actions)
                        pair.addView(panel,LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(t.dp(2),t.dp(2),t.dp(2),t.dp(2))})
                        var lastItem:CargoItem?=null
                        refreshLines.add{
                            val job=s.workshop.jobs[i]
                            val inspection=s.workshop.inspect(s,i)
                            val item=inspection.item
                            stateLabel.text=inspection.state
                            stateLabel.setTextColor(WorkshopLineUi.color(t,inspection.state))
                            itemLabel.text=item?.label?:"Ожидание заказа"
                            if(lastItem!=item){
                                lastItem=item;art.removeAllViews()
                                if(item!=null)art.addView(MaterialGlyph(t,item),FrameLayout.LayoutParams(-1,-1))
                            }
                            art.visibility=if(item==null)View.GONE else View.VISIBLE
                            detail.text=if(job==null||inspection.state!="В работе")inspection.reason else "Готово "+job.percent+"% · осталось "+WorkshopLineUi.time(inspection.remaining)
                            meter.value=job?.percent?:0
                        }
                    }
                    body.addView(pair,LinearLayout.LayoutParams(-1,0,1f))
                }
                fun refreshLineCards(){
                    val jobs=s.workshop.jobs.count{it!=null}
                    countLabel.text="ЛИНИИ · "+jobs+" / 4 с заказами"
                    energyLabel.text="Запрос: "+s.workshop.requestedEnergyPerSecond+" Э/с · энергия "+s.energy+" Э"
                    refreshLines.forEach{it()}
                }
                refreshLineCards()
                WorkshopLineUi.watch(body,::refreshLineCards)
                val controls=t.row()
                controls.addView(tabletButton(t,if(s.automaticManufacturing)"● Автозавод" else "○ Автозавод",s.automaticManufacturing){
                    s.automaticManufacturing=!s.automaticManufacturing;s.workshop.wake();update(page)
                },LinearLayout.LayoutParams(0,t.compactHeight(32,27),1f).apply{rightMargin=t.dp(2)})
                controls.addView(tabletButton(t,"Пауза / пуск всех"){s.workshop.toggleAllPause();update(page)},LinearLayout.LayoutParams(0,t.compactHeight(32,27),1f).apply{rightMargin=t.dp(2)})
                controls.addView(tabletButton(t,"Стоп производства"){s.stopProduction();update(page)},LinearLayout.LayoutParams(0,t.compactHeight(32,27),1f))
                body.addView(controls)
                body.addView(t.text("Производство работает и в меню. Остановка: бой, ручная пауза или нехватка ресурсов.",9.5f,t.muted).apply{maxLines=2})
            }
            "Лаборатория"->TechnologyLabUi.render(t,s,body){changed()}
            "Бортовой ИИ"->{
                if(productionFilter==4){
                    val assemblyBody=t.column()
                    if(s.miningDroneLessonPending)body.addView(tabletButton(t,"Изделия"){
                        productionFilter=3;productionPages["catalog"]=0;open(page)
                    }.tutorial("drone-recipe-category"),LinearLayout.LayoutParams(-1,t.compactHeight(29,25)))
                    body.addView(assemblyBody,LinearLayout.LayoutParams(-1,0,1f))
                    EquipmentAssemblyUi.catalog(t,s,assemblyBody,{productionFilter=0;open(page)},{changed()})
                }else{
                val targets=ProductionPlanner.targets
                var selected=targets[productionChoice.coerceIn(0,targets.lastIndex)]
                fun visibleTargets()=targets.filter{when(productionFilter){1->it.group==CargoGroup.COMPONENTS;2->it.group==CargoGroup.REFINED;3->it.group==CargoGroup.PRODUCTS;else->true}}
                val catalogItems=visibleTargets()
                if(selected !in catalogItems){selected=catalogItems.first();productionChoice=targets.indexOf(selected)}
                val split=t.row().apply{gravity=android.view.Gravity.TOP}
                val catalog=detailPanel()
                catalog.addView(t.text("КАТАЛОГ ЧЕРТЕЖЕЙ",11f,t.gold,true))
                val categories=t.row()
                listOf("Все","Детали","Материалы","Изделия","Оснащение").forEachIndexed{i,label->
                    val button=tabletButton(t,label,i==productionFilter){
                        if(i!=productionFilter||i==3&&s.miningDroneLessonPending){productionFilter=i;productionPages["catalog"]=0;open(page)}
                    }.apply{
                        if(i==3)tutorial("drone-recipe-category")
                        textSize=10f;maxLines=1
                        if(android.os.Build.VERSION.SDK_INT>=26)setAutoSizeTextTypeUniformWithConfiguration(8,10,1,android.util.TypedValue.COMPLEX_UNIT_SP)
                    }
                    categories.addView(button,LinearLayout.LayoutParams(0,t.compactHeight(30,26),1f).apply{setMargins(t.dp(1),0,t.dp(1),t.dp(2))})
                }
                catalog.addView(categories)

                val editor=detailPanel()
                val name=t.text("",14f,t.white,true).apply{maxLines=2}
                val inventory=t.text("",11f,t.muted,true).apply{maxLines=1}
                editor.addView(name);editor.addView(inventory)
                val preview=t.row().apply{gravity=android.view.Gravity.TOP}
                val targetArt=FrameLayout(t.c).apply{background=menuSurface(t)}
                preview.addView(targetArt,LinearLayout.LayoutParams(0,-1,.9f).apply{rightMargin=t.dp(5)})
                val recipePanel=t.column()
                val stats=t.text("",10f,t.gold,true).apply{maxLines=2}
                recipePanel.addView(stats)
                recipePanel.addView(t.text("МАТЕРИАЛЫ ЗАКАЗА",10f,t.gold,true))
                val materials=t.column()
                val materialScroll=ScrollView(t.c).apply{isFillViewport=false;addView(materials)}
                recipePanel.addView(materialScroll,LinearLayout.LayoutParams(-1,0,1f))
                preview.addView(recipePanel,LinearLayout.LayoutParams(0,-1,1.2f))
                editor.addView(preview,LinearLayout.LayoutParams(-1,0,1f).apply{topMargin=t.dp(3);bottomMargin=t.dp(3)})
                val goalInput=QuantityStepper(t,0,ProductionPlanner.MAX_TARGET,10,"Целевой запас")
                val batchInput=QuantityStepper(t,1,WorkshopSchedule.MAX_MANUAL_BATCHES,1,"Количество партий")
                editor.addView(t.text("ЦЕЛЕВОЙ ЗАПАС · количество изделий, не партий",10f,t.gold,true))
                val edit=t.row()
                edit.addView(goalInput,LinearLayout.LayoutParams(0,-2,1f).apply{rightMargin=t.dp(3)})
                edit.addView(t.goldButton("Сохранить / изготовить"){
                    if(s.setProductionGoal(selected,goalInput.value)){
                        val started=s.startProductionPlan()
                        changed();notice(if(started)"Цель сохранена · производство запущено" else "Цель сохранена · проверьте сырьё и линии в «План ИИ»");open(page)
                    }else s.techBlock(M7Tech.product(selected))?.let{notice(it+" · Производство → Лаборатория")}
                },LinearLayout.LayoutParams(0,t.compactHeight(42,38),1f))
                editor.addView(edit)
                val batchStatus=t.text("",9f,t.muted,true).apply{maxLines=2}
                val batchRow=t.row()
                batchRow.addView(batchInput,LinearLayout.LayoutParams(0,-2,1f).apply{rightMargin=t.dp(3)})
                val batchButton=tabletButton(t,"Изготовить"){
                    val queued=s.manufacture(selected,batchInput.value)
                    if(queued>0){notice("Заказ принят: "+queued+" "+selected.unit+" · выполняется автоматически");update(page)}
                    else notice("Проверьте доступные материалы и состояние линии")
                }
                batchRow.addView(batchButton,LinearLayout.LayoutParams(0,t.compactHeight(32,28),1f))
                editor.addView(t.text("ПАРТИИ · ручной заказ",10f,t.gold,true))
                editor.addView(batchRow);editor.addView(batchStatus)
                fun refreshRecipe(){
                    val recipe=ProductionPlanner.recipeFor(selected)
                    val rate=WorkshopSchedule.rate(selected)
                    val count=batchInput.value
                    batchInput.tag=if(selected==CargoItem.MINING_DRONE&&count!=1)"astra-guide:drone-batch" else null
                    batchButton.tag=if(selected==CargoItem.MINING_DRONE)"astra-guide:drone-build" else null
                    val output=(recipe?.output?:0)*count
                    stats.text=if(recipe==null||rate==null)"" else "Выход: "+output+" "+selected.unit+" · "+count+" парт.\n"+(rate.seconds*count)+" с · "+rate.energyPerSecond+" Э/с"
                    materials.removeAllViews()
                    val needs=s.productionMaterials(selected,count)
                    needs.forEach{need->
                        val item=need.item
                        val row=t.row()
                        row.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(t.dp(20),t.dp(20)))
                        val labels=t.column()
                        labels.addView(t.text(item.label,10f,t.white,true).apply{maxLines=2})
                        val stock="Свободно "+need.available+" / нужно "+need.required+" "+item.unit
                        labels.addView(t.text(stock,9f,if(need.missing>0)0xffff777d.toInt() else 0xff70e5a8.toInt(),true))
                        if(need.missing>0)labels.addView(t.text("Не хватает "+need.missing+" "+item.unit+(if(need.reserved>0)" · резерв "+need.reserved else ""),9f,0xffff777d.toInt()))
                        row.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
                        materials.addView(row,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=t.dp(2)})
                    }
                    materialScroll.scrollTo(0,0)
                    val available=s.canManufacture(selected)
                    batchButton.text="Изготовить · "+output+" "+selected.unit
                    batchButton.isEnabled=available>=count
                    batchStatus.text=when{
                        !s.productTechAllowed(selected)->s.techBlock(M7Tech.product(selected))?:"Не изучено"
                        !s.workshopReady->"Производство недоступно: бой или аварийный режим"
                        needs.any{it.missing>0}->"Не хватает материалов · красные строки выше"
                        !s.workshop.freeLine(selected)->"Подходящая линия занята"
                        !M7Workshop.outputSpaceAvailable(selected,s.warehouse)->"Недостаточно места на складе"
                        available<count->"Доступно партий: "+available
                        else->"Материалы обеспечены · можно запустить производство"
                    }
                    batchStatus.setTextColor(if(batchButton.isEnabled)0xff70e5a8.toInt() else 0xffff777d.toInt())
                }
                batchInput.onChange={refreshRecipe()}
                fun refreshEditor(){
                    name.text=selected.label
                    val goal=s.productionGoals[selected.ordinal]
                    inventory.text="В наличии: "+s.productionQuantity(selected)+" "+selected.unit+"  ·  Цель: "+goal+" "+selected.unit
                    targetArt.removeAllViews();targetArt.addView(MaterialGlyph(t,selected),FrameLayout.LayoutParams(-1,-1))
                    goalInput.set(goal.takeIf{it>0}?:10)
                    batchInput.set(1)
                    refreshRecipe()
                }
                val buttons=mutableMapOf<CargoItem,LinearLayout>()
                val entries:List<()->View> = catalogItems.map{item->
                    {
                        val card=t.row().apply{
                            background=menuSurface(t,item==selected)
                            if(item==CargoItem.MINING_DRONE)tutorial("drone-recipe")
                            setPadding(t.dp(3),0,t.dp(3),0)
                            setOnClickListener{
                                selected=item;productionChoice=targets.indexOf(item)
                                buttons.forEach{(k,v)->v.background=menuSurface(t,k==selected)}
                                refreshEditor()
                            }
                        }
                        card.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(t.dp(30),t.dp(30)))
                        card.addView(t.text(if(s.productTechAllowed(item))item.label else item.label+" · не изучено",10.5f,if(s.productTechAllowed(item))t.white else t.muted,true).apply{maxLines=2},LinearLayout.LayoutParams(0,-2,1f))
                        val goal=s.productionGoals[item.ordinal]
                        if(goal>0)card.addView(t.text("●",10f,if(s.productionQuantity(item)>=goal)0xff70e5a8.toInt() else t.gold))
                        buttons[item]=card
                        card
                    }
                }
                productionPager(catalog,"catalog",entries,t.compactHeight(37,32),"Нет чертежей этой категории")
                refreshEditor()
                var inventorySignature=listOf(s.cargo.contentHashCode(),s.warehouse.contentHashCode(),s.workshop.jobs.map{it?.item}.hashCode(),s.workshopReady.hashCode())
                WorkshopLineUi.watch(editor){
                    val signature=listOf(s.cargo.contentHashCode(),s.warehouse.contentHashCode(),s.workshop.jobs.map{it?.item}.hashCode(),s.workshopReady.hashCode())
                    if(inventorySignature!=signature){
                        inventorySignature=signature
                        inventory.text="В наличии: "+s.productionQuantity(selected)+" "+selected.unit+"  ·  Цель: "+s.productionGoals[selected.ordinal]+" "+selected.unit
                        refreshRecipe()
                    }
                }
                split.addView(catalog,LinearLayout.LayoutParams(0,-1,1.05f).apply{rightMargin=t.dp(4)})
                split.addView(editor,LinearLayout.LayoutParams(0,-1,1.4f))
                body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
                }
            }
            "План производства"->{
                val plan=s.refreshProductionPlan()
                val targets=ProductionPlanner.targets
                val active=targets.filter{s.productionGoals[it.ordinal]>0}.sortedBy{s.productionPriorities[it.ordinal]}
                val repairGoal=s.prologueRepairPlates>s.productionGoals[CargoItem.ARMOR_PANEL.ordinal]
                val fulfilled=active.count{s.productionQuantity(it)>=s.productionGoals[it.ordinal]}
                val green=0xff70e5a8.toInt()
                val summary=t.row()
                summary.addView(t.text("Цели: "+(fulfilled+if(repairGoal&&s.productionQuantity(CargoItem.ARMOR_PANEL)>=s.prologueRepairPlates)1 else 0)+" / "+(active.size+if(repairGoal)1 else 0)+" обеспечены",11f,t.gold,true),LinearLayout.LayoutParams(0,-2,1f))
                summary.addView(t.text(if(s.automaticCargo)"● Автологистика" else "○ Ручная логистика",10.5f,if(s.automaticCargo)green else t.muted,true))
                if(s.homeCampaign.blueprintUnlocked)summary.addView(tabletButton(t,"Горизонт"){JumpDriveWorkshop.show(t,s){update(page)}},LinearLayout.LayoutParams(t.dp(86),t.compactHeight(29,25)).apply{leftMargin=t.dp(4)})
                body.addView(summary,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=t.dp(3)})
                val split=t.row().apply{gravity=android.view.Gravity.TOP}
                val goals=detailPanel()
                goals.addView(t.text("ЦЕЛЕВОЙ ЗАПАС",12f,t.gold,true))
                if(repairGoal)goals.addView(t.text("АСТРА · запас для ремонта М7",10f,t.gold,true))
                s.equipmentOrder?.let{key->M7EquipmentBlueprints.find(key)?.let{order->
                    goals.addView(t.text("Заказ: "+order.label+" × "+s.equipmentOrderQuantity,11f,t.gold,true))
                    goals.addView(tabletButton(t,"Отменить заказ"){s.cancelEquipmentOrder();update(page)})
                }}
                goals.addView(t.text("P1 — высший · P5 — низший",9.5f,t.muted))
                val goalRows=mutableListOf<()->View>()
                fun goalRow(item:CargoItem,goal:Int,editable:Boolean):View{
                    val quantity=s.productionQuantity(item)
                    val card=t.row().apply{background=menuSurface(t);setPadding(t.dp(3),0,t.dp(3),0)}
                    card.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(t.dp(26),t.dp(26)))
                    val text=t.column()
                    text.addView(t.text(item.label.removeSuffix(" (в упаковке)"),10.5f,t.white,true).apply{maxLines=2})
                    text.addView(t.text(quantity.toString()+" / "+goal+" "+item.unit,10f,if(quantity>=goal)green else t.gold,true))
                    card.addView(text,LinearLayout.LayoutParams(0,-2,1f))
                    if(editable){
                        card.addView(tabletButton(t,"P"+s.productionPriorities[item.ordinal]){s.cycleProductionPriority(item);update(page)},LinearLayout.LayoutParams(t.dp(34),t.compactHeight(30,26)))
                        card.addView(tabletButton(t,"×"){s.setProductionGoal(item,0);update(page)}.apply{contentDescription="Удалить цель "+item.label},LinearLayout.LayoutParams(t.dp(28),t.compactHeight(30,26)).apply{leftMargin=t.dp(2)})
                    }else card.addView(t.text("Чертёж",9f,t.muted,true))
                    return card
                }
                active.forEach{item->goalRows.add{goalRow(item,s.productionGoals[item.ordinal],true)}}
                if(repairGoal)goalRows.add{goalRow(CargoItem.ARMOR_PANEL,s.prologueRepairPlates,false)}
                if(s.prepareJumpDrive&&s.homeCampaign.blueprintUnlocked&&!s.homeCampaign.driveInstalled)
                    LongRangeJumpDrive.recipe.forEach{(item,_)->goalRows.add{goalRow(item,s.productionTarget(item),false)}}
                s.equipmentOrder?.let{key->M7EquipmentBlueprints.find(key)?.inputs?.forEach{(item,_)->goalRows.add{goalRow(item,s.productionTarget(item),false)}}}
                productionPager(goals,"goals",goalRows,t.compactHeight(44,40),"Задайте целевой запас на вкладке «Чертежи».")

                val steps=detailPanel()
                val red=0xffff777d.toInt()
                val noGoals=active.isEmpty()&&!repairGoal&&s.equipmentOrder==null&&!(s.prepareJumpDrive&&s.homeCampaign.blueprintUnlocked&&!s.homeCampaign.driveInstalled)
                val complete=!noGoals&&plan.craft.isEmpty()&&plan.raw.isEmpty()
                val ready=s.canStartProductionPlan()
                steps.addView(t.text("МАТЕРИАЛЫ И ПЛАН ИИ",12f,t.gold,true))
                val planState=when{
                    noGoals->"Нет производственных целей"
                    complete->"✓ Все целевые запасы обеспечены"
                    !s.workshopReady->"Пауза: производство недоступно"
                    plan.raw.isNotEmpty()->"Не хватает сырья: "+plan.raw.size+" видов"
                    ready->"Есть доступные партии"
                    s.workshop.jobs.any{it!=null}->"Линии заняты · ожидание"
                    else->"Ожидание компонентов или свободной линии"
                }
                steps.addView(t.text(planState,10f,if(complete)green else if(plan.raw.isNotEmpty()||!ready)red else t.gold,true))
                val stepRows=mutableListOf<()->View>()
                fun step(item:CargoItem,action:String,value:String,color:Int,detail:String="",onDetails:(()->Unit)?=null){
                    stepRows.add{
                        val row=t.row().apply{background=menuSurface(t);setPadding(t.dp(3),0,t.dp(3),0)}
                        row.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(t.dp(27),t.dp(27)))
                        val description=t.column()
                        description.addView(t.text(item.label.removeSuffix(" (в упаковке)"),10.5f,t.white,true).apply{maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END})
                        description.addView(t.text(action+" · "+value,10f,color,true).apply{maxLines=1})
                        if(detail.isNotEmpty())description.addView(t.text(detail,9f,if(color==green)t.muted else red).apply{maxLines=2;ellipsize=android.text.TextUtils.TruncateAt.END})
                        row.addView(description,LinearLayout.LayoutParams(0,-2,1f))
                        if(onDetails!=null){
                            row.addView(t.text("›",13f,t.gold,true));row.setOnClickListener{onDetails()}
                        }
                        row
                    }
                }
                if(!complete&&!noGoals){
                    plan.miningPriorities.forEach{(item,n)->step(item,"Добыть / приобрести",n.toString()+" "+item.unit,red,"Свободное место в трюме: "+s.cargoHold.freeUnits(item)+" "+item.unit)}
                    plan.craft.forEach{(item,n)->
                        val need=s.productionMaterials(item)
                        val missing=need.filter{it.missing>0}
                        val detail=when{
                            missing.isNotEmpty()->"Не хватает: "+missing.take(2).joinToString(", "){it.item.label+" "+it.missing+" "+it.item.unit}+(if(missing.size>2)" +"+(missing.size-2) else "")
                            !M7Workshop.outputSpaceAvailable(item,s.warehouse)->"Нет места на складе"
                            !s.workshop.freeLine(item)->"Ожидание свободной линии"
                            else->"Материалы первой партии готовы"
                        }
                        step(item,"Изготовить",n.toString()+" "+item.unit,if(missing.isEmpty())green else t.gold,detail){
                            MaterialRequirementsUi.show(t,item,"Материалы первой партии",detail,need)
                        }
                    }
                    plan.withdraw.forEach{(item,n)->step(item,"Учтено в запасах",n.toString()+" "+item.unit,green)}
                }
                productionPager(steps,"plan",stepRows,t.compactHeight(54,49),if(noGoals)"Задайте целевой запас на вкладке «Чертежи»." else "Ничего производить не нужно. Увеличьте целевой запас, если нужны дополнительные изделия.")
                split.addView(goals,LinearLayout.LayoutParams(0,-1,1f).apply{rightMargin=t.dp(4)})
                split.addView(steps,LinearLayout.LayoutParams(0,-1,1f))
                body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
                val foot=t.row().apply{background=menuSurface(t);setPadding(t.dp(4),t.dp(2),t.dp(4),t.dp(2))}
                val cost=t.column()
                val seconds=(plan.processingMilliseconds+999)/1000
                cost.addView(t.text("Расчёт: "+seconds/60+" мин "+seconds%60+" с · "+plan.processingEnergy+" Э",10.5f,t.white,true))
                cost.addView(t.text(if(complete)"Запас достигнут · расход ресурсов не требуется" else if(!plan.fitsAllStages(s.cargoHold))"Потребуется производство партиями" else "Без учёта добычи, перелётов и пауз",9.5f,t.muted))
                foot.addView(cost,LinearLayout.LayoutParams(0,-2,1f))
                val planButton=t.goldButton(when{complete->"Цели обеспечены";noGoals->"Нет целей";!ready&&plan.raw.isNotEmpty()->"Ожидание сырья";!ready->"Нет готовых партий";else->"Запустить план"}){
                    if(s.startProductionPlan())notice("План запущен · выполняется автоматически")
                    else notice(planState)
                    update(page)
                }.apply{isEnabled=ready&&!complete&&!noGoals;tutorial("start-plan")}
                foot.addView(planButton,LinearLayout.LayoutParams(t.dp(135),t.compactHeight(32,27)))
                body.addView(foot,LinearLayout.LayoutParams(-1,-2).apply{topMargin=t.dp(3)})
            }
            "Грузовой трюм"->{
                cargoSummary(body)
                body.addView(t.text("ТРЮМ · добытая руда, сырьё и груз для перевозки",10f,t.gold,true))
                cargoTable(body,false,page)
            }
            "Распределение трюма"->{
                val hold=s.cargoHold;s.refreshProductionPlan()
                cargoSummary(body)
                val controls=t.row()
                smallAction(controls,if(s.automaticCargo)"● Авто · ИИ" else "Авто · ИИ"){s.automaticCargo=true;s.refreshProductionPlan();update(page)}
                smallAction(controls,if(!s.automaticCargo)"● Ручной" else "Ручной"){s.automaticCargo=false;update(page)}
                smallAction(controls,"Цели ИИ"){open("План производства")}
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
                fun capacity(label:String,value:Long,max:Long,format:(Long)->String){
                    val card=detailPanel()
                    card.addView(t.text(label+" · "+format(value)+" / "+format(max),11f,t.white,true))
                    card.addView(HudMeter(t,t.gold,1000).apply{this.value=(value*1000/max).coerceIn(0,1000).toInt()},LinearLayout.LayoutParams(-1,t.dp(4)))
                    totals.addView(card,LinearLayout.LayoutParams(0,-2,1f))
                }
                capacity("Масса",M7Workshop.warehouseMass(s.warehouse),5000000L,CargoHold::massText)
                capacity("Объём",M7Workshop.warehouseVolume(s.warehouse),10000000L,CargoHold::volumeText)
                body.addView(totals)
                body.addView(t.text("СКЛАД · переработанные материалы, комплектующие и готовая продукция",10f,t.gold,true))
                cargoTable(body,true,page)
            }
            "Задания"->{
                s.trackedMissionKeys()
                val pair=t.row().apply{gravity=android.view.Gravity.TOP}
                val rail=detailPanel()
                val titles=listOf("Путь домой","Сигнал из пустоты",ConvoyCampaign.TITLE,"Голос Земли",com.astraquor.game.model.FalseWarCampaign.TITLE,com.astraquor.game.model.DeadSystemCampaign.TITLE,HuntCampaign.TITLE,"Контракты","Завершённые")
                fun finishedMissions()=listOf(s.homeCampaign.completed,s.campaignCompleted(1),s.campaignCompleted(2),s.campaignCompleted(3),s.campaignCompleted(4),s.campaignCompleted(5),s.campaignCompleted(6),false,false)
                val finished=finishedMissions()
                fun missionTabs():List<Int>{
                    val done=finishedMissions()
                    return (listOf(0)+CampaignReadiness.order+listOf(7,8)).filter{it>=7||s.campaignVisible(it)&&!done[it]}
                }
                val orderedMissionIds=missionTabs()
                if(missionChoice !in orderedMissionIds&&!(missionArchiveDetail&&finished[missionChoice])){
                    missionChoice=if(finished[missionChoice])8 else orderedMissionIds.first()
                    missionArchiveDetail=false
                }
                s.markMissionViewed(missionChoice)
                orderedMissionIds.forEach{index->
                    val title=titles[index]
                    val tab=tabletButton(t,title,index==missionChoice||index==8&&missionArchiveDetail){missionArchiveDetail=false;missionChoice=index;s.markMissionViewed(index);open(page)}.apply{setTextColor(if(index==missionChoice||index==8&&missionArchiveDetail)t.gold else t.white);textSize=10.5f;if(index==0)tutorial("task-home")}
                    val frame=FrameLayout(t.c);frame.addView(tab,FrameLayout.LayoutParams(-1,-1))
                    val dot=View(t.c).apply{background=android.graphics.drawable.GradientDrawable().apply{shape=android.graphics.drawable.GradientDrawable.OVAL;setColor(0xffff454b.toInt())}}
                    frame.addView(dot,FrameLayout.LayoutParams(t.dp(7),t.dp(7),android.view.Gravity.TOP or android.view.Gravity.END).apply{topMargin=t.dp(5);rightMargin=t.dp(5)})
                    fun refreshDot(){dot.visibility=if(index==7&&s.dynamicContracts.hasUnread()||index in 0..6&&s.missionNews(index))View.VISIBLE else View.GONE}
                    refreshDot();WorkshopLineUi.watch(frame,::refreshDot)
                    rail.addView(frame,LinearLayout.LayoutParams(-1,t.compactHeight(40,32)).apply{bottomMargin=t.dp(2)})
                }
                pair.addView(rail,LinearLayout.LayoutParams(0,-1,1f).apply{rightMargin=t.dp(4)})
                val dossier=detailPanel()
                fun chooseCampaignWithNotice(id:Int,index:Int):Boolean{
                    val block=s.campaignChoiceBlock(id,index)
                    if(block!=null){MissionUi.show(t,titles[id],"АСТРА","Операция пока недоступна. Продолжайте подготовку корабля.");return false}
                    return s.chooseCampaign(id,index)
                }
                fun showMission(parent:LinearLayout){
                    val body=if(missionChoice in listOf(1,2,6))detailPanel().also{parent.addView(it,LinearLayout.LayoutParams(-1,-2))} else parent
                    if(missionChoice in listOf(1,2,6)&&!finished[missionChoice])missionTrackingButton(body,MissionTracking.campaign(missionChoice),page)
                    when(missionChoice){
                    0->{
                if(s.prologue.markTutorialTasksSeen())changed()
                HomeCampaignView.add(t,body,s,{card->if(!finished[0])missionTrackingButton(card,MissionTracking.campaign(0),page)}){update(page)}
                    }
                    1->{
                section(body,"Сигнал из пустоты","Сюжетная связь · первый диалог")
                if(s.storyCampaign.discovered||s.storyCampaign.nodeId!="start"){
                body.addView(t.text("Источник сигнала: "+s.storyCampaign.encounterSector,12f,t.muted))
                if(s.storyCampaign.missionResult.isNotEmpty())body.addView(t.text(s.storyCampaign.missionResult,14f,t.gold,true))
                val dialogue=s.storyCampaign.current
                missionSpeaker(body,dialogue,"Сигнал из пустоты")
                dialogue.choices.forEachIndexed{i,choice->
                    body.addView(missionAction(choice.text){if(chooseCampaignWithNotice(1,i))update(page)})
                }
                if(dialogue.outcome.isNotEmpty())body.addView(t.text(dialogue.outcome+" · решение сохранено",12f,t.gold))

                }else body.addView(t.text("Ожидание входящего сигнала в космосе",12f,t.muted))
                    }
                    2->{
                section(body,ConvoyCampaign.TITLE,"Сюжетная кампания")
                if(s.convoyCampaign.result.isNotEmpty())body.addView(t.text(s.convoyCampaign.result,14f,t.gold,true))
                if(s.convoyCampaign.result=="Конвой уничтожен"){
                    val block=s.campaignReadinessBlock(2)
                    if(block!=null)body.addView(t.text("Повторный вылет пока недоступен.",12f,t.muted))
                    body.addView(missionAction("Повторить поиск конвоя"){if(s.retryConvoyCampaign())update(page)}.apply{isEnabled=block==null&&!s.battle})
                    return
                }
                else if(s.convoyCampaign.result.isEmpty()&&s.convoyCampaign.escorting){body.addView(t.text("Сопровождение до станции",13f,t.gold));s.convoyCampaign.leaderId?.let{id->body.addView(missionAction("Следовать за конвоем"){if(s.startShipRoute(id))update(page)})}}
                val convoy=s.convoyCampaign.current
                missionSpeaker(body,convoy,ConvoyCampaign.TITLE)
                convoy.choices.forEachIndexed{i,choice->body.addView(missionAction(choice.text){if(chooseCampaignWithNotice(2,i))update(page)})}
                if(s.convoyCampaign.nodeId=="search")body.addView(t.text("Сектор поиска: "+s.convoyCampaign.sector+" · найдите ионную аномалию и активируйте сканер",12f,t.gold))
                if(convoy.outcome.isNotEmpty())body.addView(t.text(convoy.outcome,12f,t.gold))
                    }
                    3->{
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
                    body.addView(MissionUi.card(t,"Голос Земли",voiceStatus,voiceActions,false).also{if(!finished[3])missionTrackingButton(it,MissionTracking.campaign(3),page)})
                }
                    }
                    4->{
                if(s.falseWarCampaign.available){
                    val war=s.falseWarCampaign
                    val title=com.astraquor.game.model.FalseWarCampaign.TITLE
                    body.addView(MissionUi.card(t,title,war.result.ifEmpty{war.current.outcome.ifEmpty{"Входящая связь"}}+" · "+war.sector,listOf("СВЯЗЬ" to {MissionUi.dialogue(t,title,{war.current}){i->chooseCampaignWithNotice(4,i).also{if(it)update(page)}}},"МИССИЯ" to {MissionUi.show(t,title,"Условия",war.current.text+"\nСистема: "+war.sector)}),false).also{if(!finished[4])missionTrackingButton(it,MissionTracking.campaign(4),page)})
                }
                    }
                    5->{
                if(s.deadCampaign.available){
                    val dead=s.deadCampaign
                    if(dead.echoUnlocked)body.addView(t.text(com.astraquor.game.model.DeadSystemCampaign.REWARD,14f,t.gold,true))
                    body.addView(MissionUi.card(t,com.astraquor.game.model.DeadSystemCampaign.TITLE,dead.result.ifEmpty{dead.current.outcome.ifEmpty{"Входящая связь"}}+" · "+dead.sector,listOf("СВЯЗЬ" to {MissionUi.dialogue(t,com.astraquor.game.model.DeadSystemCampaign.TITLE,{dead.current}){i->chooseCampaignWithNotice(5,i).also{if(it)update(page)}}},"МИССИЯ" to {MissionUi.show(t,com.astraquor.game.model.DeadSystemCampaign.TITLE,"Условия",dead.current.text+"\nСистема: "+dead.sector+"\nКоординаты: "+dead.target.x.toInt()+", "+dead.target.y.toInt()+", "+dead.target.z.toInt()+" м")}),false).also{if(!finished[5])missionTrackingButton(it,MissionTracking.campaign(5),page)})
                }
                    }
                    6->{
                if(s.huntCampaign.available){
                    section(body,HuntCampaign.TITLE,"Сюжетная кампания")
                    if(s.huntCampaign.result.isNotEmpty()){
                        body.addView(t.text(s.huntCampaign.result,14f,t.gold,true))
                        body.addView(t.text("Начисленная награда: "+s.huntCampaign.paidReward+" кр.",13f,t.gold))
                    }
                    val refund=s.huntCampaign.paidReward
                    body.addView(missionAction("Повторить миссию"){MissionUi.show(t,HuntCampaign.TITLE,"Повтор миссии","Возврат награды: "+refund+" кр. Остальной прогресс сохранится. За новую победу начисляется 80 000 кр.",listOf("Повторить" to {if(s.credits>=refund&&s.campaignReadinessBlock(6)==null&&!s.battle&&s.huntCampaign.replay()){s.credits-=refund;s.storyCampaign.unread=true;update(page)}}),"Отмена")}.apply{isEnabled=s.credits>=refund&&s.campaignReadinessBlock(6)==null&&!s.battle})
                    if(s.huntCampaign.nodeId=="ally"&&s.huntCampaign.result.isEmpty()){
                        s.prepareHuntProtection()
                        body.addView(t.text(s.huntProtectionStatus(),13f,t.cyan))
                        body.addView(missionAction("Запросить временную защиту"){if(s.acceptHuntProtection())update(page)}.apply{isEnabled=s.canAcceptHuntProtection()})
                        body.addView(missionAction("Обороняться самостоятельно"){MissionUi.show(t,HuntCampaign.TITLE,"АСТРА","Отказаться от поиска защиты? Преследование продолжится.",listOf("Подтвердить" to {if(s.abandonHuntProtection())update(page)}),"Отмена")})
                    }
                    if(s.huntCampaign.needsBriefing&&s.campaignReadinessBlock(6)!=null)body.addView(t.text("Операция временно отложена.",12f,t.muted))
                    val hunt=s.huntCampaign.current
                    missionSpeaker(body,hunt,HuntCampaign.TITLE)
                    hunt.choices.forEachIndexed{i,choice->body.addView(missionAction(choice.text){if(chooseCampaignWithNotice(6,i))update(page)})}
                    if(hunt.outcome.isNotEmpty())body.addView(t.text(hunt.outcome,12f,t.gold))
                }
                    }
                    7->{
                val contracts=FactionContract.values().toList()
                val contractHeader=t.text("",10.5f,t.muted)
                body.addView(t.text("Контракты",13f,t.orange,true))
                body.addView(contractHeader)
                val accessHint=t.text("",10.5f,t.gold,true)
                body.addView(accessHint)
                tabs(body,listOf("Все","Доступные","В работе","Забрать награду"),contractFilter){contractFilter=it;open(page)}
                val contractList=t.column();body.addView(contractList)
                val targets=MissionTracking.generalTargets
                val objectives=listOf("Уничтожьте пиратский корабль.","Просканируйте сектор.","Добудьте 500 единиц сырья.")
                val titles=MissionTracking.generalTitles
                var lastPhases=""
                fun refreshContracts(){
                    val dynamic=s.refreshDynamicContracts(System.currentTimeMillis(),s.territoryFaction?.let{listOf("scout_"+it,"interceptor_"+it)}?:emptyList())
                    val accessMessage=s.dynamicContractAccessMessage()
                    accessHint.text=accessMessage?:""
                    accessHint.visibility=if(accessMessage==null)View.GONE else View.VISIBLE
                    val pending=s.dynamicContracts.pendingRewards().map{it.id}.toSet()
                    s.trackedMissionKeys()
                    val values=titles.indices.map{s.generalMissionProgress(it)}
                    val key=dynamic.joinToString(","){it.id.toString()+":"+it.status+":"+s.dynamicContracts.unread(it.id)+":"+it.reserved}+":"+pending+":"+s.territoryFaction.toString()+":"+contracts.joinToString(","){s.factionContracts.phase(it).name+":"+s.factionOfferVisible(it)}+":"+values+":"+s.claimed.joinToString(",")+":"+s.missionTracking.encode()
                    if(key==lastPhases)return
                    lastPhases=key
                    fun generalPhase(i:Int)=if(s.claimed[i])ContractPhase.CLAIMED else if(values[i]>=targets[i])ContractPhase.READY else ContractPhase.ACTIVE
                    fun matches(phase:ContractPhase)=when(contractFilter){1->phase==ContractPhase.AVAILABLE;2->phase==ContractPhase.ACTIVE;3->phase==ContractPhase.READY;else->phase!=ContractPhase.CLAIMED}
                    val active=contracts.count{s.factionContracts.phase(it)==ContractPhase.ACTIVE}+titles.indices.count{generalPhase(it)==ContractPhase.ACTIVE}
                    val ready=contracts.count{s.factionContracts.phase(it)==ContractPhase.READY}+titles.indices.count{generalPhase(it)==ContractPhase.READY}
                    val availableCount=contracts.count{s.factionContracts.phase(it)==ContractPhase.AVAILABLE&&s.factionOfferVisible(it)}
                    contractHeader.text="Доступно: "+(availableCount+dynamic.count{it.status==DynamicContracts.Status.AVAILABLE})+"   ·   Активные: "+(active+dynamic.count{it.status==DynamicContracts.Status.ACCEPTED})+"   ·   Награды: "+(ready+pending.size)
                    val shown=contracts.filter{c->s.factionOfferVisible(c)&&matches(s.factionContracts.phase(c))}
                    val general=titles.indices.filter{matches(generalPhase(it))}
                    contractList.removeAllViews()
                    val dynamicShown=dynamic.filter{c->when(contractFilter){
                        1->c.status==DynamicContracts.Status.AVAILABLE
                        2->c.status==DynamicContracts.Status.ACCEPTED
                        3->c.id in pending
                        else->c.status==DynamicContracts.Status.AVAILABLE||c.status==DynamicContracts.Status.ACCEPTED||c.id in pending
                    }}
                    dynamicShown.forEach{c->
                        val available=c.status==DynamicContracts.Status.AVAILABLE
                        val ready=c.id in pending
                        val status=if(available)"Доступен" else if(ready)"Награда доступна" else "В работе"
                        val objective=when(c.kind){
                            DynamicContracts.Kind.ESCORT->"Сопроводите конвой до пункта назначения."
                            DynamicContracts.Kind.HUNT->"Уничтожьте назначенный отряд пиратов."
                            DynamicContracts.Kind.RECON->"Просканируйте район поиска."
                            DynamicContracts.Kind.RESCUE->"Отремонтируйте повреждённый транспорт."
                            DynamicContracts.Kind.SALVAGE->"Найдите и доставьте потерянный груз."
                            DynamicContracts.Kind.DELIVERY->"Доставьте груз заказчика."
                            DynamicContracts.Kind.SUPPLY->"Соберите и поставьте ресурсы."
                            else->c.kind.label
                        }
                        val title=c.kind.label
                        val detail=objective+"\nСистема назначения: "+GalaxyCatalog.systems[c.destinationSystem].name+(c.freight?.let{s.contractFreightRoute(c)+"\nГруз: "+it.item.label+" · "+it.quantity+" "+it.item.unit}?: "")
                        val wrapper=contractCard(contractList,c.faction.label,title,detail,status,if(ready)t.gold else t.shield,0xff40586a.toInt(),if(ready)1 else 0,1,c.reward.credits.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),c.difficulty.reputationPercent,action=if(available)"Принять" else if(ready)"Забрать награду" else "Подробнее"){
                            s.dynamicContracts.markViewed(c.id);changed()
                            val actions=mutableListOf<Pair<String,()->Unit>>()
                            if(available)actions.add("Принять" to {if(s.acceptDynamicContract(c.id,System.currentTimeMillis()))update(page) else notice("Контракт недоступен. Проверьте условия и свободное место в трюме.")})
                            if(ready)actions.add("Забрать награду" to {if(s.claimDynamicContract(c.id))update(page) else notice("Не удалось получить награду. Проверьте свободное место в трюме.")})
                            if(s.battleContractLocal(c.id))actions.add("Лететь к / Следовать" to {s.routeToBattleContract(c.id);changed()})
                            if(c.status==DynamicContracts.Status.ACCEPTED&&(c.kind==DynamicContracts.Kind.RECON||c.kind==DynamicContracts.Kind.SALVAGE))actions.add("Лететь к" to {s.routeToContractSearch(c.id);changed()})
                            MissionUi.show(t,title,c.faction.label,detail,actions,portraitAsset=DialoguePortraits.contract(c.faction,c.issuerId),reward=c.reward,reputation=c.difficulty.reputationPercent)
                        }
                        if(c.status==DynamicContracts.Status.ACCEPTED)missionTrackingButton(wrapper,MissionTracking.dynamic(c.id),page)
                        if(s.dynamicContracts.unread(c.id))wrapper.addView(t.text("● Новое задание",10f,0xffff4141.toInt(),true),0)
                    }
                    if(shown.isEmpty()&&general.isEmpty()&&dynamicShown.isEmpty())contractList.addView(t.text(if(contractFilter==1)"В текущем секторе нет доступных контрактов" else "Нет контрактов в выбранной категории",11f,t.muted))
                    shown.forEach{factionContractCard(contractList,it,page)}
                    general.forEach{i->
                        val n=titles[i]
                        val complete=generalPhase(i)==ContractPhase.READY
                        val wrapper=contractCard(contractList,"БОРТОВОЕ ЗАДАНИЕ",n,objectives[i],if(complete)"Награда доступна" else "В работе",
                            if(complete)t.gold else t.shield,0xff40586a.toInt(),values[i],targets[i],500,
                            action=if(complete)"Забрать награду" else null,enabled=complete){
                            if(!s.claimed[i]&&complete&&s.credits<=Int.MAX_VALUE-500){
                                s.claimed[i]=true;s.credits+=500;s.log("Полёт: задание выполнено");update(page)
                                MissionUi.show(t,"Награда получена","Бортовое задание",n+"\nНачислено: 500 кр.",close="ОК")
                            }
                        }
                        if(!complete)missionTrackingButton(wrapper,MissionTracking.general(i),page)
                    }
                }
                refreshContracts();WorkshopLineUi.watch(contractList,::refreshContracts)
                    }
                    }
                }
                if(missionChoice==8){
                    dossier.addView(t.text("ЗАВЕРШЁННЫЕ ЗАДАНИЯ",14f,t.gold,true))
                    val done=finished.indices.filter{finished[it]}
                    val claimedDynamic=s.dynamicContracts.claimedRewards()
                    if(done.isEmpty()&&claimedDynamic.isEmpty()&&s.claimed.none{it}&&FactionContract.values().none{s.factionContracts.phase(it)==ContractPhase.CLAIMED})dossier.addView(t.text("Пока нет завершённых заданий",12f,t.muted))
                    done.forEach{i->
                        dossier.addView(tabletButton(t,titles[i]+"  ›"){missionArchiveDetail=true;missionChoice=i;open(page)},LinearLayout.LayoutParams(-1,t.compactHeight(37,31)))
                    }
                    FactionContract.values().filter{s.factionContracts.phase(it)==ContractPhase.CLAIMED}.forEach{c->
                        factionContractCard(dossier,c,page)
                    }
                    claimedDynamic.asReversed().forEach{c->
                        contractCard(dossier,c.faction.label,c.kind.label,"Система назначения: "+GalaxyCatalog.systems[c.destinationSystem].name,"Завершён",0xff70e5a8.toInt(),0xff40586a.toInt(),1,1,c.reward.credits.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(),c.difficulty.reputationPercent)
                    }
                    MissionTracking.generalTitles.forEachIndexed{i,title->
                        if(s.claimed[i]){
                            val target=MissionTracking.generalTargets[i]
                            contractCard(dossier,"БОРТОВОЕ ЗАДАНИЕ",title,"Условия выполнены, награда получена.","Завершён",0xff70e5a8.toInt(),0xff40586a.toInt(),target,target,500)
                        }
                    }
                }else showMission(dossier)
                val scroll=ScrollView(t.c).apply{isFillViewport=true;addView(dossier)}
                pair.addView(scroll,LinearLayout.LayoutParams(0,-1,2.1f))
                body.addView(pair,LinearLayout.LayoutParams(-1,0,1f));trackScroll("mission:"+missionChoice,scroll)
                WorkshopLineUi.watch(pair){if(!MissionUi.dialogueOpen&&(missionTabs()!=orderedMissionIds||finishedMissions()!=finished))open(page)}
            }
            "База данных"->{
                val groupNames=listOf("Обломки и руины","Астероиды","Особые объекты")
                val groups=t.row()
                groupNames.forEachIndexed{i,name->groups.addView(tabletButton(t,name,i==objectGroup){
                    objectGroup=i;objectChoice=0;open(page)
                },LinearLayout.LayoutParams(0,t.compactHeight(32,27),1f).apply{setMargins(t.dp(2),0,t.dp(2),t.dp(3))})}
                body.addView(groups)
                val entries=SpaceObjectCatalog.entries.filter{it.group==objectGroup}
                objectChoice=objectChoice.coerceIn(entries.indices)
                val item=entries[objectChoice]
                val split=t.row()
                val list=t.column()
                entries.forEachIndexed{i,entry->
                    list.addView(tabletButton(t,entry.title,i==objectChoice){objectChoice=i;open(page)},
                        LinearLayout.LayoutParams(-1,t.compactHeight(39,30)).apply{bottomMargin=t.dp(3)})
                }
                val scroll=ScrollView(t.c).apply{isFillViewport=true;addView(list)}
                split.addView(scroll,LinearLayout.LayoutParams(0,-1,.80f).apply{rightMargin=t.dp(4)})
                val detail=detailPanel()
                detail.addView(t.text(item.title,15f,t.gold,true))
                detail.addView(ObjectModelPreview(t,item),LinearLayout.LayoutParams(-1,0,1f))
                detail.addView(t.text("Вращение касанием · масштаб двумя пальцами",9f,t.muted))
                detail.addView(t.text(item.description,11f,t.white))
                if(item.kind==SpaceObjectCatalog.Kind.STATION_RUIN){
                    val sites=GalaxyCatalog.systems.filter{system->s.wreckField.all(system.id).any{it.kind==WreckField.Kind.STATION}}
                    detail.addView(t.text("Системы: "+sites.joinToString(", "){it.name},10f,t.muted))
                }
                if(testMode)detail.addView(tabletButton(t,"Осмотреть в полёте"){
                    if(s.prepareObjectTest(item,testMode)){changed();resumeFlight()}else notice("Завершите бой, расстыкуйтесь и верните аппараты в ангар")
                },LinearLayout.LayoutParams(-1,t.compactHeight(34,28)))
                split.addView(detail,LinearLayout.LayoutParams(0,-1,2.2f))
                body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
            }
            "Журнал"->{
                if(tablet==null)t.addButton(body,"База данных"){open("База данных")}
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
                if(tablet==null)t.addButton(body,"Ресурсы"){open("Сканер")}
                equipment(body,page,ScannerType.values().toList(),s.scanner.ordinal,s.upgrades[6],
                    {it.label},{it.price},{s.scannerStock[it.ordinal]},{ScannerPreview(t,it)},
                    {it.role+"\nЭнергия за скан: "+it.cost},
                    "Расход "+s.scanCost+" Э / скан",
                    "Снизить расход",6,s::buyScanner,s::sellScanner,s::equipScanner)
            }
            "Дроны"->{
                if(prefs.getBoolean("experimental",false)){
                    fun surface(fill:Int=0xff142331.toInt())=t.panel(fill)
                    fun flat(label:String,active:Boolean=false,run:()->Unit)=tabletButton(t,label,active,run)

                    val tabs=t.row();body.addView(tabs)
                    val content=t.column();body.addView(content,LinearLayout.LayoutParams(-1,0,1f))
                    var selected=droneTab.coerceIn(0,3)
                    fun render(){
                        tabs.removeAllViews();content.removeAllViews()
                        listOf("Истребители","Добывающие","Разведчики","Ремонтные").forEachIndexed{i,label->
                            tabs.addView(flat(label,i==selected){selected=i;droneTab=i;render()}.tutorial("drone-tab:$i"),LinearLayout.LayoutParams(0,t.compactHeight(32,25),1f).apply{setMargins(t.dp(1),0,t.dp(1),t.dp(3))})
                        }
                        fun panel()=t.column().apply{background=surface();setPadding(t.dp(6),t.dp(4),t.dp(6),t.dp(4))}
                        if(selected==0){
                            val pair=t.row()
                            for(kind in FighterWing.Kind.values()){
                                val light=kind==FighterWing.Kind.LIGHT
                                val item=if(light)CargoItem.LIGHT_FIGHTER else CargoItem.HEAVY_FIGHTER
                                val card=panel()
                                card.addView(t.text(kind.label.uppercase()+" · МК "+s.fighters.mark(kind),13f,t.orange,true))
                                card.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(-1,0,1f))
                                card.addView(t.text(if(light)"Кинетические пулемёты" else "Лазеры + ракеты",11f,t.white))
                                val available=s.fighters.available(kind)
                                val status=t.row()
                                status.addView(t.text(if(s.canLaunchFighters(kind))"ГОТОВЫ К ВЫЛЕТУ" else if(s.fighters.airborne(kind)>0)"В ПОЛЁТЕ" else "ВЫЛЕТ НЕДОСТУПЕН",10f,if(s.canLaunchFighters(kind))0xff54cba3.toInt() else t.muted,true),LinearLayout.LayoutParams(0,-2,1f))
                                status.addView(t.text(available.toString()+" / "+FighterWing.COUNT_PER_KIND,11f,t.white,true))
                                card.addView(status)
                                card.addView(HudMeter(t,0xff54cba3.toInt(),FighterWing.COUNT_PER_KIND).apply{value=available},LinearLayout.LayoutParams(-1,t.dp(5)))
                                card.addView(t.text("В полёте: "+s.fighters.airborne(kind)+" · Потери: "+(FighterWing.COUNT_PER_KIND-s.fighters.total(kind)),10f,t.muted))
                                card.addView(t.text(fighterGroupsText(kind),10f,t.muted).apply{maxLines=2})
                                val actions=t.row()
                                for(n in FighterWing.launchSizes+listOf(-1)){
                                    val count=if(n<0)available else n
                                    actions.addView(flat(if(n<0)"Все" else n.toString(),n==2){
                                        if(s.toggleFighters(kind,count)){changed();resumeFlight()}else notice("Вылет недоступен: проверьте путь")
                                    }.apply{isEnabled=s.canLaunchFighters(kind)&&FighterWing.validLaunchCount(count,available)},LinearLayout.LayoutParams(0,t.compactHeight(30,24),1f))
                                }
                                card.addView(actions)
                                card.addView(flat(if(s.fighters.groups(kind).size>1)"Отозвать звено" else "Отозвать"){recallFighterGroups(kind)}.apply{isEnabled=s.fighters.airborne(kind)>0},LinearLayout.LayoutParams(-1,t.compactHeight(29,23)))
                                if(s.lostAirframes(item)>0)card.addView(flat("Пополнить · запас "+s.productionQuantity(item)){
                                    val count=s.replenishHangar(item,Int.MAX_VALUE)
                                    if(count>0){changed();render()}else notice("Нужны готовые аппараты и остановка М7")
                                }.apply{isEnabled=s.replaceableAirframes(item)>0},LinearLayout.LayoutParams(-1,t.compactHeight(29,23)))
                                pair.addView(card,LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(t.dp(2),0,t.dp(2),0)})
                            }
                            content.addView(pair,LinearLayout.LayoutParams(-1,0,1f))
                            content.addView(flat("Модернизация / производство"){open("Модернизация авиации")},LinearLayout.LayoutParams(-1,t.compactHeight(30,25)))
                        }else{
                            val item=when(selected){1->CargoItem.MINING_DRONE;2->CargoItem.PROBE;else->CargoItem.REPAIR_DRONE}
                            val active=when(selected){1->s.mining.active;2->s.scout.active;else->s.repairDrone.active}
                            val enabled=active||when(selected){1->s.canLaunchDrones;2->s.canLaunchScout;else->s.canLaunchRepair}
                                                        val pair=t.row()
                            val art=panel();art.addView(t.text(item.label.removeSuffix(" (в упаковке)"),13f,t.orange,true))
                            art.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(-1,0,1f))
                            art.addView(t.text(when(selected){1->"Автономная добыча и доставка руды в трюм";2->"Исследование системы, поиск ресурсов и сигнатур";else->"Восстановление корпуса и брони М7"},11f,t.muted).apply{maxLines=2})
                            pair.addView(art,LinearLayout.LayoutParams(0,-1,1.1f))
                            val info=panel()
                            DroneInfoUi.fill(t,s,info,item,active,enabled)
                            info.addView(View(t.c),LinearLayout.LayoutParams(-1,0,1f))
                            if(s.lostAirframes(item)>0)info.addView(flat("Пополнить · запас "+s.productionQuantity(item)){
                                val count=s.replenishHangar(item,if(item==CargoItem.MINING_DRONE&&s.miningDroneLessonPending)1 else Int.MAX_VALUE)
                                if(count>0){changed();render()}else notice("Нужны готовые аппараты и остановка М7")
                            }.apply{isEnabled=s.replaceableAirframes(item)>0;if(item==CargoItem.MINING_DRONE)tutorial("drone-replenish")},LinearLayout.LayoutParams(-1,t.compactHeight(30,25)))
                            info.addView(flat(if(active)"ОТОЗВАТЬ" else "ВЫПУСТИТЬ",true){
                                val ok=when(selected){1->s.toggleMining();2->s.toggleScout();else->s.toggleRepairDrone()}
                                if(ok){changed();resumeFlight()}else notice(s.droneLaunchBlock(item)?:"Вылет недоступен: проверьте свободный путь")
                            }.apply{MaterialRequirementsUi.style(t,this,enabled);tutorial("drone-launch:$selected")},LinearLayout.LayoutParams(-1,t.compactHeight(34,27)))
                            pair.addView(info,LinearLayout.LayoutParams(0,-1,1f))
                            content.addView(pair,LinearLayout.LayoutParams(-1,0,1f))
                        }
                        val footer=t.row()
                        footer.addView(t.text("АВТОРЕМОНТ · пластин: "+s.warehouse[CargoItem.ARMOR_PANEL.ordinal],10f,if(s.warehouse[CargoItem.ARMOR_PANEL.ordinal]>0)0xff54cba3.toInt() else 0xffff777d.toInt()),LinearLayout.LayoutParams(0,-2,2f))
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
                        if(s.replenishHangar(item,if(item==CargoItem.MINING_DRONE&&s.miningDroneLessonPending)1 else Int.MAX_VALUE)>0)update(page)else notice("Нужны готовые аппараты и остановка М7")
                    }.apply{isEnabled=s.replaceableAirframes(item)>0;textSize=9f;if(item==CargoItem.MINING_DRONE)tutorial("drone-replenish")},LinearLayout.LayoutParams(t.dp(84),t.dp(32)))
                    row.addView(t.button(if(active)"Отозвать" else "Выпустить"){if(action()){changed();resumeFlight()}else notice("Вылет недоступен: проверьте позицию и путь")}.apply{isEnabled=enabled;tutorial("drone-launch:"+when(item){CargoItem.MINING_DRONE->1;CargoItem.PROBE->2;else->3})},LinearLayout.LayoutParams(t.dp(90),t.dp(32)))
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
                    labels.addView(t.text("В ангаре "+s.fighters.available(kind)+" · вылет "+s.fighters.airborne(kind)+" · потери "+(FighterWing.COUNT_PER_KIND-s.fighters.total(kind))+" · "+fighterGroupsText(kind),10f,t.white))
                    line.addView(labels,LinearLayout.LayoutParams(0,-2,1f));card.addView(line)
                    val actions=t.row()
                    for(n in FighterWing.launchSizes+listOf(-1)){
                        val count=if(n<0)s.fighters.available(kind) else n
                        val btn=t.button(if(n<0)"Все" else n.toString()){if(s.toggleFighters(kind,count)){changed();resumeFlight()}else notice("Вылет недоступен: проверьте путь")}.apply{
                            isEnabled=s.canLaunchFighters(kind)&&FighterWing.validLaunchCount(count,s.fighters.available(kind));textSize=10f
                        }
                        actions.addView(btn,LinearLayout.LayoutParams(0,t.dp(29),1f))
                    }
                    actions.addView(t.button(if(s.fighters.groups(kind).size>1)"Отозвать звено" else "Отозвать"){recallFighterGroups(kind)}.apply{isEnabled=s.fighters.airborne(kind)>0;textSize=10f},LinearLayout.LayoutParams(0,t.dp(29),1.5f))
                    if(s.lostAirframes(item)>0)actions.addView(t.button("Пополнить"){
                        if(s.replenishHangar(item,Int.MAX_VALUE)>0)update(page)else notice("Нужны готовые аппараты и остановка М7")
                    }.apply{isEnabled=s.replaceableAirframes(item)>0;textSize=9f},LinearLayout.LayoutParams(0,t.dp(29),1.5f))
                    card.addView(actions);body.addView(card)
                }
                val links=t.row();smallAction(links,"Сканер"){open("Сканер")};smallAction(links,"Производство"){open("Бортовой ИИ")};smallAction(links,"3D-осмотр"){open("Палубная группа")};smallAction(links,"Полёт"){resumeFlight()};body.addView(links)
                }
            }
            "Сканер"->scannerWorkspace(body,page)

            "Карта сектора"->{
                AltairMap.show(t,body,s,changed,{open("Карта")},resume=resumeFlight,inspect=inspectMapContact,embedded=body)
            }
            "Карта"->{
                val fog=if(s.prologue.active&&!testMode)s.prologue.visibleSystems(s.sector) else null
                body.addView(t.text((fog?.let{"Обнаружено систем: "+it.size}?: "100 звёздных систем")+" · дальность: "+s.jumpRange+" переходов за прыжок",10.5f,t.muted))
                if(tablet==null)t.addButton(body,"Карта текущего сектора"){open("Карта сектора")}
                val split=t.row().apply{gravity=android.view.Gravity.TOP}
                val mapPanel=detailPanel()
                var selected=s.sector
                val details=detailPanel()
                val current=t.text("",12f,t.muted,true)
                val destination=t.text("",18f,t.cyan,true)
                val status=t.text("",11f,t.muted)
                val confirm=t.goldButton("ПРЫЖОК"){}.tutorial("jump")
                details.addView(t.text("НАВИГАЦИЯ",11f,t.gold,true))
                details.addView(current)
                val ownership=t.row().apply{gravity=android.view.Gravity.CENTER_VERTICAL;background=menuSurface(t);setPadding(t.dp(4),t.dp(4),t.dp(4),t.dp(4))}
                val emblem=ImageView(t.c)
                ownership.addView(emblem,LinearLayout.LayoutParams(t.dp(38),t.dp(38)))
                val systemText=t.column()
                val ownerName=t.text("",11f,t.gold,true)
                systemText.addView(destination);systemText.addView(ownerName)
                ownership.addView(systemText,LinearLayout.LayoutParams(0,-2,1f).apply{leftMargin=t.dp(5)})
                details.addView(ownership)
                fun infoLine(kind:String):TextView=t.text("",11f,t.white).apply{
                    val glyph=TabletGlyph(kind,t.gold);glyph.setBounds(0,0,t.dp(15),t.dp(15))
                    setCompoundDrawables(glyph,null,null,null);compoundDrawablePadding=t.dp(5)
                }
                val systemType=infoLine("Система");val nebula=infoLine("Туманность")
                details.addView(systemType);details.addView(nebula)
                val metrics=t.row()
                fun metric(kind:String,label:String):TextView{
                    val card=t.column().apply{gravity=android.view.Gravity.CENTER;background=menuSurface(t);setPadding(t.dp(2),t.dp(3),t.dp(2),t.dp(3))}
                    val glyph=TabletGlyph(kind,t.gold)
                    card.addView(ImageView(t.c).apply{setImageDrawable(glyph);scaleType=ImageView.ScaleType.FIT_CENTER},LinearLayout.LayoutParams(t.dp(19),t.dp(19)))
                    val value=t.text("",15f,t.white,true);card.addView(value)
                    card.addView(t.text(label,9f,t.muted))
                    metrics.addView(card,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(t.dp(1),t.dp(2),t.dp(1),t.dp(2))})
                    return value
                }
                val stars=metric("Звезда","Звёзды");val planets=metric("Планета","Планеты");val stations=metric("Станция","Станции")
                details.addView(metrics);details.addView(status)
                details.addView(t.text(if(s.homeCampaign.driveInstalled)"«"+LongRangeJumpDrive.TITLE+"» · без ворот · до "+s.jumpRange+" переходов за прыжок"
                    else "Сверхсветовой двигатель · без ворот. Выберите соседнюю систему.",12f,t.muted))
                details.addView(confirm,LinearLayout.LayoutParams(-1,t.dp(44)))
                fun refreshSelection(){
                    current.text="Текущий: "+s.sector
                    destination.text=selected
                    val target=GalaxyCatalog.get(selected)
                    val route=GalaxyCatalog.route(s.sector,selected)
                    val jumps=(route.size-1).coerceAtLeast(0)
                    val charted=fog==null||s.prologue.visited(selected)||selected==s.sector
                    val faction=s.galaxyOwnership.owner(selected)
                    emblem.visibility=if(charted)View.VISIBLE else View.GONE
                    if(charted){emblem.setImageDrawable(galaxyOwnerBadge(faction));emblem.contentDescription="Владелец: "+faction.label}
                    ownerName.text=if(charted)faction.label else "Неисследованная система";ownerName.setTextColor(if(charted)faction.colour else t.muted)
                    systemType.text=if(charted)target.type.label else "Тип неизвестен"
                    nebula.text=if(charted)CosmicRegions.nebula(target.id)?.gas?.label?:"Нет газового облака" else "Данные отсутствуют"
                    stars.text=if(charted)target.objects.count{it.kind.stellar}.toString() else "?"
                    planets.text=if(charted)target.objects.count{!it.kind.stellar&&it.kind!=CelestialKind.MOON}.toString() else "?"
                    stations.text=if(charted)target.stations.size.toString() else "?"
                    status.text=when{
                            selected==s.sector->"Вы находитесь здесь"
                            !s.prologue.navigationUnlocked->"Восстановите М7 для межзвёздного прыжка"
                            s.deckGroupActive&&s.inJumpRange(selected)->s.deckReturnMessage
                            s.inJumpRange(selected)->if(jumps==1)"Один прыжок · доступно" else "Дальний прыжок · "+jumps+" переходов · доступно"
                            else->"Прыжков: "+((jumps+s.jumpRange-1)/s.jumpRange)+" · следующий: "+(route.getOrNull(s.jumpRange)?.name?:"—")
                        }
                    status.setTextColor(if(s.deckGroupActive&&selected!=s.sector&&s.inJumpRange(selected))t.gold else t.muted)
                    confirm.isEnabled=s.canJumpTo(selected)
                    confirm.text=if(selected==s.sector)"ТЕКУЩАЯ СИСТЕМА" else if(s.inJumpRange(selected))if(jumps>1)"ДАЛЬНИЙ ПРЫЖОК" else "ПРЫЖОК" else "ВНЕ ДАЛЬНОСТИ"
                }
                val map=SectorMap(t,selected,{s.sector},s.galaxyOwnership::owner,s.jumpRange,fog,{name->fog==null||s.prologue.visited(name)||name==s.sector}){n->selected=n;refreshSelection()}
                mapPanel.addView(map.build().tutorial("galaxy-map"),LinearLayout.LayoutParams(-1,0,1f))
                val toolsRow=t.row()
                smallAction(toolsRow,"−"){map.scaleBy(.8f)};smallAction(toolsRow,"Обзор"){map.reset()};smallAction(toolsRow,"+"){map.scaleBy(1.25f)}
                mapPanel.addView(toolsRow)
                val legend=t.row()
                GalaxyOwner.values().filter{owner->fog==null||owner==GalaxyOwner.NEUTRAL||fog.any{name->s.prologue.visited(name)&&s.galaxyOwnership.owner(name)==owner}}.forEach{owner->
                    legend.addView(t.text(owner.label,8.5f,owner.colour).apply{
                        val badge=galaxyOwnerBadge(owner);badge.setBounds(0,0,t.dp(12),t.dp(12))
                        setCompoundDrawables(badge,null,null,null);compoundDrawablePadding=t.dp(2);maxLines=1
                        if(android.os.Build.VERSION.SDK_INT>=26)setAutoSizeTextTypeUniformWithConfiguration(6,9,1,android.util.TypedValue.COMPLEX_UNIT_SP)
                    },LinearLayout.LayoutParams(0,t.dp(18),1f))
                }
                mapPanel.addView(legend)
                mapPanel.addView(t.text(if(fog==null)"Бирюзовый контур — в дальности прыжка · оранжевый — маршрут" else "Серые метки — неисследованные системы · бирюзовый контур — дальность прыжка",10f,t.muted))
                split.addView(mapPanel,LinearLayout.LayoutParams(0,-1,3f).apply{rightMargin=t.dp(6)})
                val detailScroll=ScrollView(t.c).apply{isFillViewport=true;addView(details,FrameLayout.LayoutParams(-1,-2))}
                split.addView(detailScroll,LinearLayout.LayoutParams(0,-1,2f))
                body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
                confirm.setOnClickListener{
                    val deployed=s.deckGroupActive
                    if(s.requestInterstellarJump(selected)){changed();resumeFlight()}else{
                        if(deployed){changed();notice(s.deckReturnMessage);refreshSelection()}
                        else notice("Прыжок недоступен. Проверьте стыковку и маршрут.")
                    }
                }
                refreshSelection()
                var lastDeckActive=s.deckGroupActive
                WorkshopLineUi.watch(details){if(lastDeckActive!=s.deckGroupActive){lastDeckActive=s.deckGroupActive;refreshSelection()}}
            }
            "Настройки"->{
                val split=t.row().apply{gravity=android.view.Gravity.TOP}
                val controls=detailPanel()
                controls.addView(t.text("ИНТЕРФЕЙС",11f,t.gold,true))
                fun toggle(name:String,value:Boolean,action:(Boolean)->Unit){controls.addView(Switch(t.c).apply{text=name;setTextColor(t.white);textSize=12f;isChecked=value;setOnCheckedChangeListener{_,b->action(b);changed()}},LinearLayout.LayoutParams(-1,t.compactHeight(35,30)))}
                toggle("Новый интерфейс",prefs.getBoolean("experimental",false)){prefs.edit().putBoolean("experimental",it).apply();open("Титульный экран")}
                toggle("Звук",s.sound){s.sound=it};toggle("Эффекты",s.effects){s.effects=it};toggle("Компактный HUD",s.compact){s.compact=it}
                controls.addView(t.text("ГРАФИКА",11f,t.gold,true))
                val qualities=listOf("Низкая","Средняя","Высокая")
                tabs(controls,qualities,qualities.indexOf(s.quality).coerceAtLeast(0)){s.quality=qualities[it];update(page)}
                controls.addView(t.text("ASTRAQUOR · v"+appVersion(t.c),11f,t.gold,true))
                controls.addView(t.text("Настройки сохраняются автоматически.",10f,t.muted))
                split.addView(controls,LinearLayout.LayoutParams(0,-1,1.2f).apply{rightMargin=t.dp(4)})
                val system=detailPanel()
                system.addView(t.text("СИСТЕМА",11f,t.gold,true))
                listOf("Звук","Звуковые эффекты","Управление","Полигон","Главное меню","Титульный экран").forEach{dest->system.addView(tabletButton(t,when(dest){"Звуковые эффекты"->"Отдельные эффекты";"Титульный экран"->"Выйти к титульному экрану";else->dest}){open(dest)},LinearLayout.LayoutParams(-1,0,1f).apply{bottomMargin=t.dp(3)})}
                system.addView(tabletButton(t,"Диагностика"){open("Диагностика")},LinearLayout.LayoutParams(-1,0,1f))
                system.addView(tabletButton(t,"Сохранить игру"){if(saveGame())notice("Игра сохранена")},LinearLayout.LayoutParams(-1,0,1f))
                split.addView(system,LinearLayout.LayoutParams(0,-1,1f));body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
            }
            "Управление"->{
                val pair=t.row().apply{gravity=android.view.Gravity.TOP}
                val left=detailPanel()
                left.addView(t.text("ПОЛЁТ",12f,t.gold,true))
                left.addView(t.text("Джойстик: вверх/вниз — тангаж, влево/вправо — курс. Ползунок тяги — движение вперёд и назад. STOP — остановка.",12f,t.white))
                left.addView(t.text("Диагонали — курс и тангаж одновременно, с плавным креном в сторону поворота. Выбор цели касанием, приближение жестом.",11f,t.muted))
                left.addView(t.text("Камера",12f,t.gold,true))
                tabs(left,listOf("Мостик","Внешняя"),if(s.external)1 else 0){s.external=it==1;update(page)}
                left.addView(Switch(t.c).apply{text="Компактный HUD";setTextColor(t.white);isChecked=s.compact;setOnCheckedChangeListener{_,v->s.compact=v;changed()}})
                pair.addView(left,LinearLayout.LayoutParams(0,-1,1f).apply{rightMargin=t.dp(4)})
                val right=detailPanel()
                right.addView(t.text("УПРАВЛЕНИЕ СИСТЕМАМИ",12f,t.gold,true))
                listOf("Карта","Сканер","Вооружение","Ракеты").forEach{dest->right.addView(tabletButton(t,dest){open(dest)},LinearLayout.LayoutParams(-1,0,1f).apply{bottomMargin=t.dp(3)})}
                right.addView(t.goldButton("Вернуться в полёт",resumeFlight),LinearLayout.LayoutParams(-1,t.compactHeight(34,29)))
                pair.addView(right,LinearLayout.LayoutParams(0,-1,1f));body.addView(pair,LinearLayout.LayoutParams(-1,0,1f))
            }
            "Звук","Звуковые эффекты"->{
                val mixer=audio
                if(mixer==null)body.addView(t.text("Аудиосистема недоступна",12f,t.muted))
                else{
                    fun slide(parent:LinearLayout,label:String,initial:Float,change:(Float)->Unit):SeekBar{
                        val row=t.row()
                        val value=t.text((initial*100).toInt().toString()+"%",11f,t.gold,true)
                        row.addView(t.text(label,11f,t.white),LinearLayout.LayoutParams(0,-2,1f));row.addView(value)
                        parent.addView(row)
                        val bar=SeekBar(t.c).apply{max=100;progress=(initial*100).toInt();progressTintList=android.content.res.ColorStateList.valueOf(t.gold);thumbTintList=android.content.res.ColorStateList.valueOf(t.gold)}
                        parent.addView(bar,LinearLayout.LayoutParams(-1,t.compactHeight(25,21)))
                        bar.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                            override fun onProgressChanged(b:SeekBar?,v:Int,fromUser:Boolean){value.text=v.toString()+"%";if(fromUser)change(v/100f)}
                            override fun onStartTrackingTouch(b:SeekBar?){}
                            override fun onStopTrackingTouch(b:SeekBar?){}
                        })
                        return bar
                    }
                    val split=t.row().apply{gravity=android.view.Gravity.TOP}
                    if(page=="Звук"){
                        val left=detailPanel();val right=detailPanel()
                        left.addView(t.text("ГРОМКОСТЬ",11f,t.gold,true))
                        val master=slide(left,"Общая громкость",mixer.masterVolume()){mixer.setMasterVolume(it)}
                        val soundSwitch=Switch(t.c).apply{text="Звук включён";setTextColor(t.white);isChecked=s.sound;setOnCheckedChangeListener{_,v->s.sound=v;changed()}}
                        left.addView(soundSwitch,LinearLayout.LayoutParams(-1,t.compactHeight(31,26)))
                        left.addView(tabletButton(t,"Восстановить и проверить звук"){
                            s.sound=true;soundSwitch.isChecked=true;changed()
                            val result=mixer.restartAndTest()
                            master.progress=(mixer.masterVolume()*100).toInt()
                            notice(result)
                        },LinearLayout.LayoutParams(-1,t.compactHeight(34,28)))
                        val categories=mixer.categories.toList()
                        categories.forEachIndexed{index,key->
                            val panel=if(index<(categories.size+1)/2)left else right
                            slide(panel,mixer.categoryLabels[key]?:key,mixer.categoryVolume(key)){mixer.setVolume(key,it);mixer.effects.firstOrNull{e->e.category==key}?.paths?.firstOrNull()?.let{path->mixer.preview(path)}}
                        }
                        val ls=ScrollView(t.c).apply{isFillViewport=true;addView(left)};val rs=ScrollView(t.c).apply{isFillViewport=true;addView(right)}
                        split.addView(ls,LinearLayout.LayoutParams(0,-1,1f).apply{rightMargin=t.dp(4)});split.addView(rs,LinearLayout.LayoutParams(0,-1,1f))
                    }else{
                        val categories=mixer.categories.toList()
                        if(categories.isNotEmpty()){
                            audioCategory=audioCategory.coerceIn(categories.indices)
                            val key=categories[audioCategory]
                            val list=detailPanel()
                            val rail=ScrollView(t.c).apply{isFillViewport=true;addView(list)}
                            categories.forEachIndexed{index,cat->list.addView(tabletButton(t,mixer.categoryLabels[cat]?:cat,index==audioCategory){mixer.stopPreview();audioCategory=index;open(page)},LinearLayout.LayoutParams(-1,t.compactHeight(30,25)).apply{bottomMargin=t.dp(2)})}
                            split.addView(rail,LinearLayout.LayoutParams(0,-1,1f).apply{rightMargin=t.dp(4)})
                            val details=detailPanel()
                            val effects=mixer.effects.filter{it.category==key}
                            details.addView(t.text(mixer.categoryLabels[key]?:key,14f,t.gold,true))
                            slide(details,"Категория",mixer.categoryVolume(key)){mixer.setVolume(key,it);effects.firstOrNull()?.paths?.firstOrNull()?.let{p->mixer.preview(p)}}
                            details.addView(CheckBox(t.c).apply{text="Связать категорию";setTextColor(t.white);isChecked=mixer.isLinked(key);setOnCheckedChangeListener{_,v->mixer.setLinked(key,v)}},LinearLayout.LayoutParams(-1,t.compactHeight(31,26)))
                            effects.forEach{effect->
                                val card=detailPanel()
                                var selected=0
                                card.addView(t.text(effect.title,12f,t.white,true))
                                slide(card,"Громкость",mixer.effectVolume(effect.id)){v->mixer.setEffectVolume(effect.id,v);effect.paths.getOrNull(selected)?.let{mixer.preview(it,effect.id)}}
                                val row=t.row()
                                row.addView(tabletButton(t,"▶"){effect.paths.getOrNull(selected)?.let{mixer.preview(it,effect.id)}},LinearLayout.LayoutParams(t.dp(42),t.compactHeight(30,26)))
                                row.addView(CheckBox(t.c).apply{text="Тихо";textSize=11f;setTextColor(t.white);isChecked=mixer.effectMuted(effect.id);setOnCheckedChangeListener{_,v->mixer.setEffectMuted(effect.id,v);effect.paths.getOrNull(selected)?.let{mixer.preview(it,effect.id)}}})
                                row.addView(CheckBox(t.c).apply{text="Связать";textSize=11f;setTextColor(t.white);isChecked=mixer.effectLinked(effect.id);setOnCheckedChangeListener{_,v->mixer.setEffectLinked(effect.id,v)}})
                                card.addView(row)
                                if(effect.paths.size>1){
                                    val variants=Spinner(t.c)
                                    variants.adapter=ArrayAdapter(t.c,android.R.layout.simple_spinner_dropdown_item,effect.paths.map{it.substringAfterLast('/').removeSuffix(".ogg")})
                                    variants.onItemSelectedListener=object:android.widget.AdapterView.OnItemSelectedListener{
                                        override fun onItemSelected(parent:android.widget.AdapterView<*>?,view:View?,position:Int,id:Long){selected=position}
                                        override fun onNothingSelected(parent:android.widget.AdapterView<*>?){}
                                    }
                                    card.addView(variants)
                                }
                                details.addView(card,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=t.dp(3)})
                            }
                            val scroll=ScrollView(t.c).apply{isFillViewport=true;addView(details)}
                            split.addView(scroll,LinearLayout.LayoutParams(0,-1,2f));trackScroll("audio:"+key,scroll)
                        }
                    }
                    body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
                    val actions=t.row()
                    smallAction(actions,"Стоп"){mixer.stopPreview()}
                    smallAction(actions,"Экспорт профиля"){
                        val clipboard=t.c.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("ASTRAQUOR audio",mixer.exportProfile()));notice("Звуковой профиль скопирован")
                    }
                    smallAction(actions,"Сброс"){android.app.AlertDialog.Builder(t.c).setTitle("Сброс звуковых настроек?").setNegativeButton("Отмена",null).setPositiveButton("Сбросить"){_,_->
                        mixer.stopPreview();mixer.categories.forEach{key->mixer.setLinked(key,false);mixer.setVolume(key,if(key=="music") .45f else .75f)}
                        mixer.effects.forEach{e->mixer.setEffectLinked(e.id,false);mixer.setEffectMuted(e.id,false);mixer.setEffectVolume(e.id,1f)}
                        mixer.setMasterVolume(1f);open(page)
                    }.show()}
                    body.addView(actions)
                }
            }
        }
        TutorialCoach.attach(frame,t,s,page,onAdvance=changed)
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
        val root=FrameLayout(t.c).apply{setBackgroundColor(0xff080e15.toInt())}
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
        parent.addView(ShipPreview(t,0,4,com.astraquor.game.render.ArkonM7.preview(s.turretSlots,s.installed[1])),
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
        val body=t.row().apply{background=menuSurface(t,root=true);setPadding(t.dp(14),t.dp(9),t.dp(14),t.dp(9))}
        root.addView(body,FrameLayout.LayoutParams(-1,-1))
        val left=t.column().apply{gravity=android.view.Gravity.CENTER_VERTICAL;setPadding(t.dp(6),0,t.dp(10),0)}
        left.addView(t.text("ASTRAQUOR",30f,0xffffb96d.toInt(),true).apply{letterSpacing=.13f;maxLines=1})
        left.addView(t.text("ЭКСПЕДИЦИЯ ЧЕЛОВЕЧЕСТВА · v"+appVersion(t.c),10f,t.muted,true))
        left.addView(View(t.c),LinearLayout.LayoutParams(-1,t.dp(10)))
        fun action(label:String,enabled:Boolean=true,primary:Boolean=false,run:()->Unit){
            left.addView((if(primary)t.goldButton(label,run) else tabletButton(t,label,false,run)).apply{isEnabled=enabled;textSize=13f;gravity=android.view.Gravity.CENTER_VERTICAL or android.view.Gravity.LEFT;setPadding(t.dp(10),0,t.dp(6),0)},LinearLayout.LayoutParams(-1,t.compactHeight(40,33)).apply{bottomMargin=t.dp(4)})
        }
        action("Продолжить",saved,true){open("Главное меню")}
        action("Новая игра",run=newGame)
        action("Сохранения",run=load)
        action("Настройки"){open("Настройки")}
        action(if(test)"Выйти из полигона" else "Испытательный полигон",run=toggleTest)
        body.addView(left,LinearLayout.LayoutParams(0,-1,1f))
        val right=t.column().apply{background=menuSurface(t);setPadding(t.dp(6),t.dp(5),t.dp(6),t.dp(5))}
        right.addView(t.text("АРКОН-М7  /  XL",15f,t.gold,true))
        right.addView(ShipPreview(t,0,4,com.astraquor.game.render.ArkonM7.preview(s.turretSlots,s.installed[1])),LinearLayout.LayoutParams(-1,0,1f))
        right.addView(t.text(if(saved)s.sector+" · Корпус "+(s.hp*100/24800)+"%" else "Новая экспедиция",12f,t.muted))
        body.addView(right,LinearLayout.LayoutParams(0,-1,1.55f))
        return root
    }
    fun command(save:()->Boolean,test:Boolean):View{
        val (root,body)=shell()
        body.background=menuSurface(t,root=true)
        val nav=TabletNav(t,open,"Главное меню",flight,s)
        body.addView(nav.header(s.credits,{open("Титульный экран")},{save();Unit},sector=s.sector,scienceView=scienceBalance(t,s)),LinearLayout.LayoutParams(-1,t.compactHeight(42,35)))
        val workspace=t.row().apply{gravity=android.view.Gravity.TOP}
        workspace.addView(nav.side(true),LinearLayout.LayoutParams(nav.railWidth,-1))
        val center=t.column().apply{background=menuSurface(t);setPadding(t.dp(5),t.dp(4),t.dp(5),t.dp(4))}
        val pair=t.row().apply{gravity=android.view.Gravity.TOP}
        val ship=t.column().apply{background=menuSurface(t);setPadding(t.dp(5),t.dp(3),t.dp(5),t.dp(3))}
        ship.addView(t.text("АРКОН-М7 · XL · v"+appVersion(t.c),13f,t.gold,true))
        ship.addView(ShipPreview(t,0,4,com.astraquor.game.render.ArkonM7.preview(s.turretSlots,s.installed[1])),LinearLayout.LayoutParams(-1,0,1f))
        fun status(label:String,value:Int,max:Int,color:Int){
            val line=t.row()
            line.addView(t.text(label,11f,t.muted),LinearLayout.LayoutParams(0,-2,1f))
            line.addView(t.text(value.toString()+" / "+max,10f,t.white,true))
            ship.addView(line);ship.addView(HudMeter(t,color,max.coerceAtLeast(1)).apply{this.value=value},LinearLayout.LayoutParams(-1,t.dp(4)).apply{bottomMargin=t.dp(2)})
        }
        status("Корпус",s.hp,24800,0xff70e5a8.toInt());status("Щит",s.shield,s.maxShield,t.shield)
        status("Броня",s.armor,s.maxArmor,0xff96bfd6.toInt());status("Энергия",s.energy,s.maxEnergy,t.gold)
        pair.addView(ship,LinearLayout.LayoutParams(0,-1,1.1f).apply{rightMargin=t.dp(4)})
        val tiles=t.column()
        val entries=listOf(Triple("Трюм",CargoHold.massText(s.cargoHold.massKg),"Грузовой трюм"),Triple("Производство",s.productionGoals.count{it>0}.toString()+" целей","Бортовой ИИ"),Triple("Ангар",s.fighters.total(FighterWing.Kind.LIGHT).toString()+" + "+s.fighters.total(FighterWing.Kind.HEAVY)+" аппаратов","Ангарные отсеки"),Triple("Навигация",s.sector,"Карта сектора"),Triple("Задания","Кампании и контракты","Задания"),Triple("База данных","Космические объекты · 3D","База данных"))
        entries.chunked(2).forEach{group->
            val row=t.row()
            group.forEach{(title,detail,dest)->
                val tile=t.column().apply{background=menuSurface(t);gravity=android.view.Gravity.CENTER_VERTICAL;setPadding(t.dp(5),t.dp(3),t.dp(5),t.dp(3));setOnClickListener{open(dest)}}
                tile.addView(t.text(title,13f,t.gold,true));tile.addView(t.text(detail,11f,t.white).apply{maxLines=2})
                row.addView(tile,LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(t.dp(2),t.dp(2),t.dp(2),t.dp(2))})
            }
            tiles.addView(row,LinearLayout.LayoutParams(-1,0,1f))
        }
        if(test)tiles.addView(t.text("ТЕСТОВЫЙ РЕЖИМ",10f,t.gold,true))
        pair.addView(tiles,LinearLayout.LayoutParams(0,-1,1f))
        center.addView(pair,LinearLayout.LayoutParams(-1,0,1f))
        workspace.addView(center,LinearLayout.LayoutParams(0,-1,1f).apply{setMargins(t.dp(3),t.dp(3),t.dp(3),t.dp(3))})
        workspace.addView(nav.side(false),LinearLayout.LayoutParams(nav.railWidth,-1))
        body.addView(workspace,LinearLayout.LayoutParams(-1,0,1f))
        body.addView(nav.bottom())
        TutorialCoach.attach(root,t,s,"Главное меню")
        return root
    }
}

