package com.astraquor.game.ui

import android.app.AlertDialog
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.widget.LinearLayout
import android.widget.ProgressBar
import com.astraquor.game.model.*

object HomeCampaignView{
    fun add(t:Theme,body:LinearLayout,s:GameState,refresh:()->Unit){
        val mission=s.homeCampaign
        val color=if(mission.completed)0xff59e4ab.toInt() else t.gold
        val card=t.column().apply{
            background=t.panel(0xff102637.toInt(),color)
            setPadding(t.dp(10),t.dp(8),t.dp(10),t.dp(8))
        }
        card.addView(t.text("ГЛАВНАЯ МИССИЯ  ·  "+HomeCampaign.TITLE,15f,color,true))
        card.addView(t.text(mission.status,12f,t.white))
        val header=t.row()
        header.addView(t.text("Информационные кристаллы",12f,t.muted),LinearLayout.LayoutParams(0,-2,1f))
        header.addView(t.text(mission.progress.toString()+" / "+HomeCampaign.REQUIRED,14f,color,true))
        card.addView(header)
        card.addView(ProgressBar(t.c,null,android.R.attr.progressBarStyleHorizontal).apply{
            max=HomeCampaign.REQUIRED;progress=mission.progress
            progressTintList=ColorStateList.valueOf(color)
        },LinearLayout.LayoutParams(-1,t.dp(10)))
        card.addView(t.text("Координаты Солнечной системы (сетка архива)",11f,t.muted))
        card.addView(t.text(mission.coordinateRows().joinToString("   "),14f,t.white,true).apply{
            typeface=Typeface.MONOSPACE
        })
        card.addView(t.text("Чертёж двигателя · "+mission.progress+" из "+HomeCampaign.REQUIRED+" частей",11f,t.muted))
        card.addView(t.text(mission.blueprintRows().joinToString("\n"),11f,t.cyan,true).apply{
            typeface=Typeface.MONOSPACE
        })
        if(!mission.completed)card.addView(t.text("Каждый кристалл содержит координаты и часть чертежа. Изучите все 30 сигнатур.",11f,t.muted))
        else card.addView(t.text(if(mission.driveInstalled)"«"+LongRangeJumpDrive.TITLE+"» установлен · "+s.jumpRange+" переходов за прыжок"
            else "Чертёж открыт. Изготовьте двигатель из компонентов.",11f,color,true))
        val buttons=t.row()
        fun addButton(label:String,enabled:Boolean=true,action:()->Unit){
            buttons.addView(t.button(label,action).apply{isEnabled=enabled},LinearLayout.LayoutParams(0,t.dp(42),1f))
        }
        addButton("История"){AlertDialog.Builder(t.c).setTitle(HomeCampaign.TITLE).setMessage(HomeCampaign.STORY).setPositiveButton("Продолжить",null).show()}
        addButton("Архив"){ResearchArchiveView.show(t,s,refresh)}
        if(mission.completed){
            addButton("Итог"){finale(t,s)}
            addButton("Чертёж"){JumpDriveWorkshop.show(t,s,refresh)}
        }else addButton("Расшифровать архив",mission.ready){if(s.reconstructHomeRoute()){refresh();finale(t,s)}}
        card.addView(buttons)
        body.addView(card,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=t.dp(8)})
    }
    fun finale(t:Theme,s:GameState){
        if(!s.homeCampaign.completed)return
        AlertDialog.Builder(t.c).setTitle("ПУТЬ ДОМОЙ · МИССИЯ ЗАВЕРШЕНА")
            .setMessage(HomeCampaign.FINALE+"\n\n"+s.homeCampaign.coordinateRows().joinToString("\n")+
                "\n\n"+if(s.homeCampaign.driveInstalled)"Двигатель уже установлен." else "Чертёж доступен в производстве и разделе заданий.")
            .setPositiveButton("Продолжить игру",null).show()
    }
}
