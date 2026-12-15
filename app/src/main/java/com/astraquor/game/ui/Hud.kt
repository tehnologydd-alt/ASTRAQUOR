package com.astraquor.game.ui

import android.view.Gravity
import android.view.View
import android.widget.*
import com.astraquor.game.model.*

class Hud(private val t:Theme, private val s:GameState, private val open:(String)->Unit, private val changed:()->Unit) {
    private data class Meter(val label:TextView,val bar:ProgressBar)
    private val meters=mutableListOf<Meter>()
    private lateinit var wallet:TextView
    private lateinit var flight:TextView
    private lateinit var combo:TextView
    private lateinit var modeLabel:TextView
    private lateinit var battleControls:LinearLayout
    private lateinit var actions:LinearLayout
    private lateinit var slots:LinearLayout
    private val slotLabels=mutableListOf<TextView>()
    private lateinit var camera:Button
    private lateinit var mode:Button
    private lateinit var nav:LinearLayout
    private lateinit var navScroll:ScrollView
    private lateinit var compass:FlightCompass
    private lateinit var speedBar:ProgressBar
    private lateinit var targetBar:ProgressBar
    private lateinit var targetLabel:TextView
    private val shortScreen get()=t.c.resources.configuration.screenHeightDp<400
    private val controlHeight get()=if(shortScreen)44 else 50
    private var renderedBattle:Boolean?=null
    private val abilityButtons=mutableListOf<View>()
    private val cardLabels=mutableListOf<TextView>()
    private lateinit var glass:TacticalGlass
    private lateinit var launch:Button
    private lateinit var clear:Button
    private fun meter(parent:LinearLayout,name:String,color:Int,max:Int){
        val cell=t.column().apply{setPadding(t.dp(4),0,t.dp(4),0)}
        val label=t.text(name,11f,color,true)
        val bar=ProgressBar(t.c,null,android.R.attr.progressBarStyleHorizontal).apply{
            this.max=max; progressTintList=android.content.res.ColorStateList.valueOf(color)
            progressBackgroundTintList=android.content.res.ColorStateList.valueOf(0xff203749.toInt())
        }
        cell.addView(label);cell.addView(bar,LinearLayout.LayoutParams(-1,t.dp(5)))
        parent.addView(cell,LinearLayout.LayoutParams(0,-2,1f));meters.add(Meter(label,bar))
    }
    fun build():View {
        val root=t.column().apply { setPadding(t.dp(6),t.dp(5),t.dp(6),t.dp(5)) }
        val top=t.row().apply { background=t.panel() }
        top.addView(t.button("☰"){open("Главное меню")}.apply{contentDescription="Главное меню"},LinearLayout.LayoutParams(t.dp(48),t.dp(44)))
        meter(top,"Корпус",0xff59e4ab.toInt(),24800)
        meter(top,"Броня",t.gold,8400)
        meter(top,"Щит",t.cyan,6200)
        meter(top,"Энергия",0xffb58cff.toInt(),1250)
        camera=t.button("Вид"){s.external=!s.external;changed()}
        top.addView(camera,LinearLayout.LayoutParams(t.dp(88),t.dp(44)))
        root.addView(top)
        val mid=t.row().apply { gravity=Gravity.TOP }
        nav=t.column().apply { background=t.panel() }
        listOf("Ангар","Модули","Фракции","Магазин","Задания").forEach { p->t.addButton(nav,p){open(p)} }
        navScroll=ScrollView(t.c).apply{isFillViewport=false;addView(nav)}
        mid.addView(navScroll,LinearLayout.LayoutParams(t.dp(100),-1))
        val center=t.column().apply{gravity=Gravity.CENTER_HORIZONTAL}
        wallet=t.text("",11f,t.gold,true).apply{background=t.panel();gravity=Gravity.CENTER}
        val centerHeader=t.row().apply{gravity=Gravity.CENTER}
        modeLabel=t.text("",11f,t.cyan,true).apply{background=t.panel();gravity=Gravity.CENTER}
        centerHeader.addView(modeLabel,LinearLayout.LayoutParams(-2,-2).apply{rightMargin=t.dp(4)})
        centerHeader.addView(wallet,LinearLayout.LayoutParams(-2,-2))
        center.addView(centerHeader,LinearLayout.LayoutParams(-1,-2))
        compass=FlightCompass(t)
        center.addView(compass,LinearLayout.LayoutParams(-1,t.dp(if(shortScreen)34 else 42)).apply{topMargin=t.dp(3)})
        glass=TacticalGlass(t)
        center.addView(glass,LinearLayout.LayoutParams(-1,0,1f))
        mid.addView(center,LinearLayout.LayoutParams(0,-1,1f))
        val info=t.column().apply { background=t.panel() }
        flight=t.text("",12f,t.white,true); info.addView(flight)
        speedBar=ProgressBar(t.c,null,android.R.attr.progressBarStyleHorizontal).apply{
            max=900;progressTintList=android.content.res.ColorStateList.valueOf(t.cyan)
        }
        info.addView(speedBar,LinearLayout.LayoutParams(-1,t.dp(6)))
        targetLabel=t.text("Цель",11f,0xffff777b.toInt(),true)
        info.addView(targetLabel)
        targetBar=ProgressBar(t.c,null,android.R.attr.progressBarStyleHorizontal).apply{
            max=16500;progressTintList=android.content.res.ColorStateList.valueOf(0xffff777b.toInt())
        }
        info.addView(targetBar,LinearLayout.LayoutParams(-1,t.dp(7)))
        t.addButton(info,"Карта"){open("Карта")}
        t.addButton(info,"Сканер"){s.scan();changed()}
        t.addButton(info,"Добыча"){s.mine();changed()}
        mode=t.button("Бой"){
            s.battle=!s.battle
            if(s.battle&&s.enemyHp==0)s.enemyHp=16500
            if(!s.battle)s.queue.clear()
            changed()
        }
        info.addView(mode,LinearLayout.LayoutParams(-1,t.dp(42)))
        val infoScroll=ScrollView(t.c).apply{addView(info)}
        mid.addView(infoScroll,LinearLayout.LayoutParams(t.dp(126),-1))
        root.addView(mid,LinearLayout.LayoutParams(-1,0,1f))
        val bottom=t.column().apply { background=t.panel();setPadding(t.dp(3),t.dp(2),t.dp(3),t.dp(2)) }
        combo=t.text("",12f,t.gold,true); bottom.addView(combo)
        slots=t.row()
        repeat(3){i->
            val label=t.text((i+1).toString()+"  —",11f,t.muted,true).apply{
                gravity=Gravity.CENTER;background=t.panel()
                setOnClickListener{if(i<s.queue.size){s.queue.removeAt(i);changed()}}
            }
            slotLabels.add(label)
            slots.addView(label,LinearLayout.LayoutParams(0,t.dp(36),1f).apply{setMargins(t.dp(2),0,t.dp(2),0)})
        }
        battleControls=t.row()
        battleControls.addView(slots,LinearLayout.LayoutParams(0,-2,3f))
        bottom.addView(battleControls)
        actions=t.column(); bottom.addView(actions)
        root.addView(bottom)
        refresh()
        return root
    }
    private fun rebuildActions(){
        actions.removeAllViews()
        abilityButtons.clear()
        cardLabels.clear()
        while(battleControls.childCount>1)battleControls.removeViewAt(1)
        if(s.battle){
            val row=t.row()
            val shortNames=listOf("Лазер","Ракеты","Щит","Ремонт","ЭМИ","Уклонение","Орб. удар")
            Catalog.abilities.forEachIndexed{i,n->
                val card=t.column().apply{
                    background=t.panel(0xff0a2639.toInt(),t.cyan)
                    setPadding(t.dp(3),t.dp(3),t.dp(3),t.dp(2))
                    isFocusable=true;isClickable=true;contentDescription=n
                    setOnClickListener{if(i!=6&&s.queue.size<3){s.queue.add(i);changed()}}
                }
                val image=t.image("card"+i).apply{scaleType=ImageView.ScaleType.CENTER_CROP;contentDescription=null;importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO}
                card.addView(image,LinearLayout.LayoutParams(-1,0,1f))
                val title=t.text(shortNames[i],10f,t.white,true).apply{gravity=Gravity.CENTER;maxLines=2}
                card.addView(title,LinearLayout.LayoutParams(-1,-2))
                row.addView(card,LinearLayout.LayoutParams(0,t.dp(if(shortScreen)61 else 84),1f).apply{setMargins(t.dp(2),t.dp(2),t.dp(2),t.dp(2))})
                abilityButtons.add(card);cardLabels.add(title)
            }
            actions.addView(row)
            launch=t.goldButton("КОМБО"){s.executeCombo();changed()}.apply{contentDescription="Сыграть комбо"}
            clear=t.button("Сброс"){s.queue.clear();changed()}
            battleControls.addView(launch,LinearLayout.LayoutParams(0,t.dp(44),1.15f).apply{setMargins(t.dp(3),0,t.dp(3),0)})
            battleControls.addView(clear,LinearLayout.LayoutParams(0,t.dp(44),.75f))
        }else{
            val row=t.row()
            t.addButton(row,"◀"){s.heading=(s.heading+355)%360;changed()}
            t.addButton(row,"Тяга +"){s.throttle(40);changed()}
            t.addButton(row,"СТОП"){s.speed=0;changed()}
            t.addButton(row,"Тяга −"){s.throttle(-40);changed()}
            t.addButton(row,"▶"){s.heading=(s.heading+5)%360;changed()}
            t.addButton(row,"Инвентарь"){open("Инвентарь")}
            actions.addView(row)
        }
        renderedBattle=s.battle
    }
    fun refresh(){
        val values=listOf("Корпус" to s.hp,"Броня" to s.armor,"Щит" to s.shield,"Энергия" to s.energy)
        values.forEachIndexed{i,(name,v)->meters[i].label.text="$name\n$v";meters[i].bar.progress=v}
        wallet.text="КР "+s.credits+"  •  Руда "+s.cargo[0]
        navScroll.visibility=if(s.compact)View.GONE else View.VISIBLE
        flight.text=s.sector+"\n"+s.speed+" м/с\nКурс "+s.heading+"°"
        speedBar.progress=s.speed
        compass.heading=s.heading
        glass.battle=s.battle
        glass.cockpit=!s.external
        targetLabel.text="Цель: "+s.enemyHp
        targetLabel.visibility=if(s.battle)View.VISIBLE else View.GONE
        targetBar.visibility=targetLabel.visibility
        targetBar.progress=s.enemyHp
        camera.text=if(s.external)"Кабина" else "Внешний вид"
        camera.isEnabled=!s.battle
        modeLabel.text=if(s.battle)"БОЕВОЙ РЕЖИМ" else if(s.external)"ВНЕШНИЙ ВИД" else "КАБИНА"
        modeLabel.setTextColor(if(s.battle)0xfff97b85.toInt() else t.cyan)
        mode.text=if(s.battle)"Полёт" else "Бой"
        combo.text=if(s.battle) "КОМБО "+s.queue.size+"/3   •   Нажмите слот, чтобы убрать действие" else "НАВИГАЦИЯ  /  "+if(s.external)"Внешняя камера" else "Кабина пилота"
        battleControls.visibility=if(s.battle)View.VISIBLE else View.GONE
        slotLabels.forEachIndexed{i,label->
            val ability=s.queue.getOrNull(i)
            label.text=(i+1).toString()+"  "+(ability?.let{Catalog.abilities[it]}?:"—")
            label.setTextColor(if(ability==null)t.muted else t.cyan)
            label.background=if(ability==null)t.panel() else t.panel(0xff174052.toInt(),t.cyan)
            label.contentDescription=if(ability==null)"Пустой слот "+(i+1) else "Удалить "+Catalog.abilities[ability]
        }
        if(renderedBattle!=s.battle)rebuildActions()
        if(s.battle){
            abilityButtons.forEachIndexed{i,b->
                b.isEnabled=i!=6&&s.queue.size<3
                val chosen=s.queue.contains(i)
                b.alpha=if(b.isEnabled||chosen)1f else .48f
                b.background=if(chosen)t.panel(0xff174052.toInt(),t.gold) else t.panel(0xff0a2639.toInt(),t.cyan)
                cardLabels[i].setTextColor(if(chosen)t.gold else t.white)
            }
            launch.isEnabled=s.queue.isNotEmpty()&&s.enemyHp>0
            clear.isEnabled=s.queue.isNotEmpty()
        }
    }
}
