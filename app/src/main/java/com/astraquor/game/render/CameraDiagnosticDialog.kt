package com.astraquor.game.render

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.widget.Toast

object CameraDiagnosticDialog {
    fun show(context:Context){
        val actions=arrayOf(if(CameraDiagnostics.enabled)"Остановить запись" else "Начать запись","Отметить скачок","Экспорт JSONL","Очистить журнал")
        AlertDialog.Builder(context).setTitle("Диагностика камеры").setItems(actions){_,which->
            when(which){
                0->{if(!CameraDiagnostics.enabled)CameraDiagnostics.clear();CameraDiagnostics.enabled=!CameraDiagnostics.enabled;Toast.makeText(context,if(CameraDiagnostics.enabled)"Запись включена" else "Запись остановлена",Toast.LENGTH_SHORT).show()}
                1->CameraDiagnostics.mark()
                2->{
                    val rows=CameraDiagnostics.snapshot()
                    val header=org.json.JSONObject().apply{
                        put("type","metadata");put("device",android.os.Build.MODEL);put("android",android.os.Build.VERSION.RELEASE)
                        put("version",context.packageManager.getPackageInfo(context.packageName,0).versionName)
                    }.toString()
                    val report=(listOf(header)+rows).joinToString("\n")
                    val intent=Intent(Intent.ACTION_SEND).apply{type="text/plain";putExtra(Intent.EXTRA_TEXT,report.take(180000))}
                    context.startActivity(Intent.createChooser(intent,"Отправить диагностику"))
                    if(report.length>180000)Toast.makeText(context,"Текст ограничен; экспорт файла будет добавлен отдельно",Toast.LENGTH_LONG).show()
                }
                3->CameraDiagnostics.clear()
            }
        }.setNegativeButton("Закрыть",null).show()
    }
}
