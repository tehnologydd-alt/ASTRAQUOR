package com.astraquor.game.ui

import android.app.AlertDialog
import android.widget.Toast
import com.astraquor.game.model.*

/** Onboard production of the unique campaign module, not a market purchase. */
object JumpDriveWorkshop{
    fun show(t:Theme,s:GameState,refresh:()->Unit){
        val mission=s.homeCampaign
        if(!mission.blueprintUnlocked){
            AlertDialog.Builder(t.c).setTitle("Зашифрованный чертёж")
                .setMessage("Соберите все 30 информационных кристаллов и расшифруйте архив.")
                .setPositiveButton("Закрыть",null).show()
            return
        }
        val message=buildString{
            append("Дальний прыжковый двигатель «"+LongRangeJumpDrive.TITLE+"»\n")
            append("Дальность: до "+LongRangeJumpDrive.RANGE+" переходов между соседними системами за один прыжок.\n")
            append("Отдельный модуль; не заменяет маршевые двигатели.\n\n")
            if(mission.driveInstalled)append("Изготовлен и установлен на М7. Повторная сборка не требуется.")
            else{
                append("СОСТАВ ЧЕРТЕЖА · в наличии / требуется\n")
                for((item,count) in LongRangeJumpDrive.recipe){
                    val available=LongRangeJumpDrive.available(item,s.cargo,s.warehouse)
                    append(if(available>=count)"✓ " else "○ ")
                    append(item.label+" · "+available+" / "+count+" "+item.unit+"\n")
                }
                append("\nРасходуются запасы трюма и склада. Кредиты не нужны.")
                append(if(s.prepareJumpDrive)"\nПодготовка включена: ИИ учитывает чертёж при добыче и производстве."
                    else "\nДобавьте чертёж в производственный план для расчёта сырья и комплектующих.")
                if(!s.jumpDriveAssemblySafe)append("\nОстановите корабль, завершите бой и верните аппараты.")
            }
        }
        val content=t.column().apply{setPadding(t.dp(12),t.dp(8),t.dp(12),t.dp(8))}
        content.addView(HorizonEnginePreview(t),android.widget.LinearLayout.LayoutParams(-1,t.dp(112)))
        content.addView(t.text(message,12f,t.white))
        val scroll=android.widget.ScrollView(t.c).apply{addView(content)}
        val builder=AlertDialog.Builder(t.c).setTitle("Дальний прыжок · "+LongRangeJumpDrive.TITLE)
            .setView(scroll).setNegativeButton("Закрыть",null)
        if(!mission.driveInstalled)builder.setPositiveButton("Собрать и установить"){_,_->
            if(s.assembleJumpDrive()){
                refresh()
                Toast.makeText(t.c,"Двигатель установлен · дальность "+s.jumpRange+" переходов",Toast.LENGTH_LONG).show()
            }else Toast.makeText(t.c,"Сборка недоступна: проверьте ресурсы и состояние корабля",Toast.LENGTH_SHORT).show()
        }
        if(!mission.driveInstalled)builder.setNeutralButton(if(s.prepareJumpDrive)"Убрать из плана" else "В план"){_,_->
            if(s.setJumpDrivePreparation(!s.prepareJumpDrive))refresh()
        }
        val dialog=builder.show()
        if(!mission.driveInstalled)dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).isEnabled=s.canAssembleJumpDrive()
    }
}
