package com.astraquor.game.ui

import android.view.Gravity
import android.view.View
import android.widget.*
import com.astraquor.game.model.*

class Hud(private val t:Theme, private val s:GameState, private val open:(String)->Unit, private val changed:()->Unit) {
    private lateinit var stats:TextView
    private lateinit var flight:TextView
    private lateinit var combo:TextView
    private lateinit var actions:LinearLayout
    fun build():View {
        val root=t.column().apply { setPadding(t.dp(6),t.dp(5),t.dp(6),t.dp(5)) }
        val top=t.row().apply { background=t.panel() }
        top.addView(t.button("☰ ASTRAQUOR"){open("Главное меню")},LinearLayout.LayoutParams(t.dp(125),t.dp(42)))
        stats=t.text("",12f,t.cyan,true)
        top.addView(stats,LinearLayout.LayoutParams(0,-2,1f))
        t.addButton(top,"Карта"){open("Карта")}
        t.addButton(top,"Вид"){s.external=!s.external;changed()}
        root.addView(top)
        val mid=t.row().apply { gravity=Gravity.TOP }
        val nav=t.column().apply { background=t.panel() }
        listOf("Ангар","Модули","Фракции","Магазин","Задания").forEach { p->t.addButton(nav,p){open(p)} }
        mid.addView(nav,LinearLayout.LayoutParams(t.dp(92),-2))
        mid.addView(View(t.c),LinearLayout.LayoutParams(0,1,1f))
        val info=t.column().apply { background=t.panel() }
        flight=t.text("",12f,t.white,true); info.addView(flight)
        t.addButton(info,"Сканер"){s.scan();changed()}
        t.addButton(info,"Добыча"){s.mine();changed()}
        t.addButton(info,"Бой / полёт"){s.battle=!s.battle;if(s.battle&&s.enemyHp==0)s.enemyHp=16500;changed()}
        mid.addView(info,LinearLayout.LayoutParams(t.dp(132),-2))
        root.addView(mid,LinearLayout.LayoutParams(-1,0,1f))
        val bottom=t.column().apply { background=t.panel() }
        combo=t.text("",12f,t.gold,true); bottom.addView(combo)
        actions=t.row(); bottom.addView(actions)
        root.addView(bottom)
        refresh()
        return root
    }
    fun refresh(){
        stats.text="Корпус "+s.hp+"  •  Броня "+s.armor+"  •  Щит "+s.shield+"  •  Энергия "+s.energy+"\nКредиты "+s.credits+"  |  Руда "+s.cargo[0]
        flight.text=s.sector+"\n"+s.speed+" м/с\nКурс "+s.heading+"°"+if(s.battle)"\nЦель: "+s.enemyHp else ""
        combo.text=if(s.battle) "КОМБО  "+s.queue.joinToString(" → "){Catalog.abilities[it]} else "НАВИГАЦИЯ  /  "+if(s.external)"Внешняя камера" else "Кабина пилота"
        actions.removeAllViews()
        if(s.battle){
            Catalog.abilities.forEachIndexed { i,n -> t.addButton(actions,n){ if(i==6){Toast.makeText(t.c,"Механика ещё не подключена",Toast.LENGTH_SHORT).show()} else if(s.queue.size<3){s.queue.add(i);changed()} } }
            t.addButton(actions,"Пуск"){s.executeCombo();changed()}
            t.addButton(actions,"Сброс"){s.queue.clear();changed()}
        }else{
            t.addButton(actions,"◀"){s.heading=(s.heading+355)%360;changed()}
            t.addButton(actions,"▲ Тяга"){s.throttle(40);changed()}
            t.addButton(actions,"СТОП"){s.speed=0;changed()}
            t.addButton(actions,"▼ Тормоз"){s.throttle(-40);changed()}
            t.addButton(actions,"▶"){s.heading=(s.heading+5)%360;changed()}
            t.addButton(actions,"Инвентарь"){open("Инвентарь")}
        }
    }
}
