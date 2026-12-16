package com.astraquor.game.ui

import android.graphics.*
import android.view.View
import android.view.Gravity
import android.widget.*
import com.astraquor.game.model.*
import kotlin.random.Random

/** Permanent design system: editable controls, live state, no baked screenshots. */
class NeonMenu(private val t:Theme,private val s:GameState,private val open:(String)->Unit,private val close:()->Unit,
    private val changed:()->Unit,private val flight:()->Unit){
    private val compact=t.c.resources.configuration.screenHeightDp<390
    private val bh=if(compact)32 else 40
    private fun panel()=t.column().apply{background=t.panel(0xef111216.toInt());setPadding(t.dp(5),t.dp(4),t.dp(5),t.dp(4))}
    private fun shell():Pair<FrameLayout,LinearLayout>{
        val root=FrameLayout(t.c);root.addView(MenuSky(t),FrameLayout.LayoutParams(-1,-1))
        val layout=t.column().apply{setPadding(t.dp(6),t.dp(5),t.dp(6),t.dp(5))}
        root.addView(layout,FrameLayout.LayoutParams(-1,-1));return root to layout
    }
    private fun action(parent:LinearLayout,text:String,glyph:String="",primary:Boolean=false,enabled:Boolean=true,run:()->Unit){
        val b=t.iconButton(text,glyph,run).apply{isEnabled=enabled;maxLines=1;textSize=if(compact)11f else 13f;if(primary)background=t.buttonSurface(t.orange,true)}
        parent.addView(b,LinearLayout.LayoutParams(-1,t.dp(bh)).apply{bottomMargin=t.dp(3)})
    }
    private fun bar(parent:LinearLayout,label:String,value:Int,max:Int,color:Int){
        val row=t.row();row.addView(t.text(label,11f,t.white),LinearLayout.LayoutParams(0,-2,1f));row.addView(t.text((value.toLong()*100/max.coerceAtLeast(1)).coerceIn(0,100).toString()+"%",11f,color,true))
        parent.addView(row)
        parent.addView(HudMeter(t,color,max).apply{this.value=value},LinearLayout.LayoutParams(-1,t.dp(5)))
    }
    private fun footer(parent:LinearLayout,names:List<String>){
        val r=t.row().apply{background=t.panel(0xf0111216.toInt())}
        names.forEach{n->
            val b=t.iconButton(n,t.navGlyph(n)){open(n)}.apply{textSize=10.5f;maxLines=1}
            r.addView(b,LinearLayout.LayoutParams(0,t.dp(bh),1f).apply{setMargins(t.dp(2),t.dp(2),t.dp(2),t.dp(2))})
        };parent.addView(r)
    }
    fun title(saved:Boolean,checkpoint:Boolean,test:Boolean,newGame:()->Unit,load:()->Unit,toggleTest:()->Unit):View{
        val (root,layout)=shell()
        val logo=t.text("A S T R A Q U O R",if(compact)29f else 38f,t.orange,true).apply{gravity=Gravity.CENTER;setShadowLayer(t.dp(6).toFloat(),0f,0f,0xffff6b00.toInt());includeFontPadding=false}
        layout.addView(logo)
        layout.addView(t.text("ИССЛЕДОВАНИЕ  •  ВЫЖИВАНИЕ  •  НЕИЗВЕДАННЫЙ КОСМОС",if(compact)9f else 11f,t.white,true).apply{gravity=Gravity.CENTER;maxLines=1})
        val split=t.row()
        val art=FrameLayout(t.c)
        art.addView(t.image("ship").apply{scaleType=ImageView.ScaleType.CENTER_CROP},FrameLayout.LayoutParams(-1,-1))
        val name=t.text("АРКОН-М7  /  ЭКСПЕДИЦИЯ ЧЕЛОВЕЧЕСТВА",10f,t.gold,true).apply{background=t.panel(0xdd111216.toInt())}
        art.addView(name,FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM))
        split.addView(art,LinearLayout.LayoutParams(0,-1,1.65f).apply{rightMargin=t.dp(8)})
        val menu=panel()
        val scroll=ScrollView(t.c).apply{isFillViewport=true;addView(menu)}
        action(menu,if(test)"Начать тестовую игру" else "Начать игру","up",true,run=newGame)
        action(menu,"Продолжить","up",enabled=saved){open("Главное меню")}
        action(menu,"Загрузить сохранение","box",enabled=checkpoint,run=load)
        action(menu,if(test)"Выйти из полигона" else "Тестовый режим","battle",run=toggleTest)
        action(menu,"Настройки","gear"){open("Настройки")}
        split.addView(scroll,LinearLayout.LayoutParams(0,-1,1f))
        layout.addView(split,LinearLayout.LayoutParams(-1,0,1f).apply{topMargin=t.dp(5);bottomMargin=t.dp(5)})
        val foot=t.row().apply{background=t.panel(0xf0111216.toInt())}
        foot.addView(t.text(if(test)"ПОЛИГОН · отдельное сохранение" else "КОМАНДИР · Аркон-М7",11f,t.orange,true),LinearLayout.LayoutParams(0,-2,1f))
        foot.addView(t.text(if(saved)"Сектор "+s.sector+"  ·  "+s.credits+" кр." else "Новая экспедиция",11f,t.white),LinearLayout.LayoutParams(0,-2,1f))
        foot.addView(t.text("v0.1.92",10f,t.muted));layout.addView(foot)
        return root
    }
    fun command(save:()->Boolean,test:Boolean):View{
        val (root,layout)=shell()
        val header=t.row().apply{background=t.panel(0xef111216.toInt())}
        header.addView(t.iconButton("‹", "menu"){open("Титульный экран")},LinearLayout.LayoutParams(t.dp(42),t.dp(bh)))
        header.addView(t.text(s.sector,11f,t.white,true),LinearLayout.LayoutParams(0,-2,1f))
        header.addView(t.text("ASTRAQUOR",19f,t.orange,true).apply{gravity=Gravity.CENTER},LinearLayout.LayoutParams(0,-2,1.4f))
        header.addView(t.text(s.credits.toString()+" кр.",12f,t.gold,true))
        layout.addView(header)
        val workspace=t.row().apply{gravity=Gravity.TOP}
        val rail=panel()
        val railScroll=ScrollView(t.c).apply{addView(rail)}
        action(rail,"Корабль","hangar",true){open("Ангар")}
        action(rail,"Полёт","up",run=flight)
        action(rail,"Вооружение","battle"){open("Вооружение")}
        action(rail,"Дроны","fleet"){open("Ангарные отсеки")}
        action(rail,"Производство","tasks"){open("Бортовой ИИ")}
        action(rail,"Склад","box"){open("Склад")}
        action(rail,"Магазин","cart"){open("Магазин")}
        action(rail,"Фракции","fleet"){open("Фракции")}
        action(rail,"Модули","gear"){open("Модули")}
        action(rail,"Экипаж","fleet"){open("Экипаж")}
        action(rail,"Полигон","battle"){open("Полигон")}
        workspace.addView(railScroll,LinearLayout.LayoutParams(t.dp(if(compact)104 else 128),-1))
        val main=panel();val mainScroll=ScrollView(t.c).apply{addView(main)}
        main.addView(t.text("КОМАНДНЫЙ ЦЕНТР  /  АРКОН-М7",14f,t.orange,true))
        val shipRow=t.row().apply{gravity=Gravity.TOP}
        shipRow.addView(t.image("ship").apply{scaleType=ImageView.ScaleType.CENTER_CROP},LinearLayout.LayoutParams(0,t.dp(if(compact)105 else 135),1.3f))
        val stats=panel()
        bar(stats,"Корпус",s.hp,24800,0xff5bdbb0.toInt());bar(stats,"Щит",s.shield,s.maxShield,t.shield)
        bar(stats,"Броня",s.armor,s.maxArmor,t.gold);bar(stats,"Энергия",s.energy,s.maxEnergy,0xffc595ff.toInt())
        shipRow.addView(stats,LinearLayout.LayoutParams(0,-2,1f));main.addView(shipRow)
        val cards=t.row()
        fun tile(label:String,value:String,dest:String){val card=panel();card.addView(t.text(label,11f,t.orange,true));card.addView(t.text(value,11f,t.white));card.setOnClickListener{open(dest)};cards.addView(card,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(t.dp(2),t.dp(3),t.dp(2),0)})}
        tile("ТРЮМ",CargoHold.massText(s.cargoHold.massKg)+"\n"+CargoHold.volumeText(s.cargoHold.volumeLitres),"Грузовой трюм")
        tile("ПРОИЗВОДСТВО",s.productionGoals.count{it>0}.toString()+" целей","Бортовой ИИ")
        tile("СКАНИРОВАНИЕ",s.survey.known(s.sector).size.toString()+" контактов","Сканер")
        main.addView(cards)
        val nav=s.navigationContact
        val target=panel()
        target.addView(t.text("НАВИГАЦИЯ",11f,t.orange,true))
        target.addView(t.text(if(nav==null)"Маршрут не выбран" else nav.name+" · "+nav.bearing(s.pose).distance.toInt()+" м",12f,t.white,true))
        action(target,"Карта месторождений","radar"){open("Сканер")};main.addView(target)
        workspace.addView(mainScroll,LinearLayout.LayoutParams(0,-1,2.45f).apply{leftMargin=t.dp(4);rightMargin=t.dp(4)})
        val ai=panel();val aiScroll=ScrollView(t.c).apply{addView(ai)}
        ai.addView(t.text("БОРТОВОЙ ИИ",15f,t.orange,true))
        val plan=s.refreshProductionPlan()
        ai.addView(t.text("ЦЕЛЕВЫЕ ЗАПАСЫ",10f,t.gold,true))
        val targets=ProductionPlanner.targets.filter{s.productionGoals[it.ordinal]>0}
        if(targets.isEmpty())ai.addView(t.text("Цели не назначены",11f,t.muted))
        targets.take(4).forEach{item->val count=s.productionGoals[item.ordinal];bar(ai,item.label,s.cargo[item.ordinal],count,t.orange)}
        ai.addView(t.text("НЕДОСТАЮЩИЕ РЕСУРСЫ",10f,t.gold,true))
        if(plan.raw.isEmpty())ai.addView(t.text(if(targets.isEmpty())"Задайте цель производства" else "Сырьё обеспечено",11f,t.muted))
        plan.miningPriorities.take(5).forEach{(item,n)->ai.addView(t.text(item.label+"  −"+n+" "+item.unit,11f,0xffff9b69.toInt()))}
        if(plan.withdraw.isNotEmpty())ai.addView(t.text("Со склада: "+plan.withdraw.size+" поз.",11f,t.gold))
        action(ai,"Задания ИИ","tasks",true){open("Бортовой ИИ")}
        action(ai,"Сохранить","box"){Toast.makeText(t.c,if(save())"Сохранение создано" else "Ошибка сохранения",Toast.LENGTH_SHORT).show()}
        if(test)ai.addView(t.text("ТЕСТОВЫЙ РЕЖИМ",10f,t.gold,true))
        workspace.addView(aiScroll,LinearLayout.LayoutParams(0,-1,1.2f))
        layout.addView(workspace,LinearLayout.LayoutParams(-1,0,1f).apply{topMargin=t.dp(4);bottomMargin=t.dp(4)})
        footer(layout,listOf("Карта","Сканер","Ангар","Инвентарь","Настройки"))
        return root
    }
}
class MenuSky(t:Theme):View(t.c){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val stars=FloatArray(420).also{a->val rng=Random(91);a.indices.forEach{a[it]=rng.nextFloat()}}
    override fun onDraw(c:Canvas){
        val w=width.toFloat();val h=height.toFloat();if(w<=0||h<=0)return
        paint.shader=LinearGradient(0f,0f,w,h,intArrayOf(0xff08090d.toInt(),0xff101927.toInt(),0xff090a0f.toInt()),null,Shader.TileMode.CLAMP);c.drawRect(0f,0f,w,h,paint);paint.shader=null
        paint.color=0xff95b0c7.toInt()
        for(i in stars.indices step 3){paint.alpha=(stars[i+2]*130+30).toInt();c.drawCircle(stars[i]*w,stars[i+1]*h,.5f+stars[i+2],paint)}
        paint.alpha=255;paint.shader=RadialGradient(w*.14f,h*.2f,w*.30f,intArrayOf(0x443878ae,0x003878ae),null,Shader.TileMode.CLAMP);c.drawRect(0f,0f,w,h,paint);paint.shader=null
    }
}
