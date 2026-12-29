package com.astraquor.game.render

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.widget.Toast

object CameraDiagnosticDialog {
    fun show(context:Context){
        val actions=arrayOf(if(CameraDiagnostics.enabled)"Остановить запись" else "Начать запись","Отметить скачок","Сохранить JSONL в Downloads","Очистить журнал")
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
                    Thread{
                        val result=runCatching{
                            com.astraquor.game.DiagnosticFiles.save(context,"camera_"+System.currentTimeMillis()+".jsonl","application/x-ndjson"){stream->
                                stream.bufferedWriter(Charsets.UTF_8).use{out->out.appendLine(header);rows.forEach{out.appendLine(it)}}
                            }
                        }
                        android.os.Handler(android.os.Looper.getMainLooper()).post{
                            Toast.makeText(context,result.fold({ "Сохранено: "+it },{"Ошибка: "+it.message}),Toast.LENGTH_LONG).show()
                        }
                    }.start()
                }
                3->CameraDiagnostics.clear()
            }
        }.setNegativeButton("Закрыть",null).show()
    }
}
