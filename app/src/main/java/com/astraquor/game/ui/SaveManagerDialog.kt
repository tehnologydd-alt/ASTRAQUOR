package com.astraquor.game.ui

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Window
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Toast
import com.astraquor.game.model.StateStore

/** Management is available even when there is no playable automatic save. */
object SaveManagerDialog {
    fun show(theme:Theme,slots:List<StateStore.SaveSlot>,load:(String)->Unit,delete:(String)->Boolean){
        val t=theme.forMenu()
        val dialog=Dialog(t.c).apply{requestWindowFeature(Window.FEATURE_NO_TITLE)}
        val root=t.column().apply{
            background=menuSurface(t,root=true)
            setPadding(t.dp(12),t.dp(9),t.dp(12),t.dp(9))
        }
        root.addView(t.text("Сохранения",17f,t.gold,true))
        val list=t.column()
        val remaining=slots.toMutableList()
        fun render(){
            list.removeAllViews()
            if(remaining.isEmpty())list.addView(t.text("Сохранений нет. Можно начать новую игру.",13f,t.muted))
            remaining.forEach{slot->
                val card=t.column().apply{background=menuSurface(t);setPadding(t.dp(8),t.dp(5),t.dp(8),t.dp(5))}
                card.addView(t.text(slot.label(),12f,t.white,true))
                if(!slot.playable)card.addView(t.text("Недоступно для загрузки",11f,t.muted))
                val row=t.row()
                row.addView(tabletButton(t,"Загрузить"){dialog.dismiss();load(slot.id)}.apply{isEnabled=slot.playable},
                    LinearLayout.LayoutParams(0,t.dp(30),1f))
                row.addView(tabletButton(t,"Удалить"){
                    MissionUi.show(t,"Удалить сохранение?","",slot.label()+"\n\nБудет удалён только этот файл сохранения.",
                        listOf("Удалить" to {
                            if(delete(slot.id)){
                                remaining.removeAll{it.id==slot.id}
                                render()
                            }else Toast.makeText(t.c,"Не удалось удалить сохранение",Toast.LENGTH_SHORT).show()
                        }),close="Отмена")
                }.apply{setTextColor(0xffff7979.toInt())},LinearLayout.LayoutParams(0,t.dp(30),1f).apply{leftMargin=t.dp(5)})
                card.addView(row)
                list.addView(card,LinearLayout.LayoutParams(-1,-2).apply{topMargin=t.dp(4)})
            }
        }
        render()
        root.addView(ScrollView(t.c).apply{addView(list);isFillViewport=false},LinearLayout.LayoutParams(-1,0,1f))
        root.addView(t.goldButton("Закрыть"){dialog.dismiss()},LinearLayout.LayoutParams(-1,t.dp(34)).apply{topMargin=t.dp(5)})
        dialog.setContentView(root)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.show()
        val dm=t.c.resources.displayMetrics
        dialog.window?.setLayout(minOf(t.dp(470),(dm.widthPixels*.85f).toInt()),
            minOf(t.dp(310),(dm.heightPixels*.88f).toInt()))
    }
}
