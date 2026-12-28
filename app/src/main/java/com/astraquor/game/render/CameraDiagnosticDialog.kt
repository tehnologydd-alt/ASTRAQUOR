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
                    try{
                        val file=java.io.File(context.cacheDir,"camera-diagnostics.jsonl")
                        file.bufferedWriter().use{out->out.appendLine(header);rows.forEach{out.appendLine(it)}}
                        val uri=android.net.Uri.parse("content://"+context.packageName+".camera-diagnostics/camera-diagnostics.jsonl")
                        val intent=Intent(Intent.ACTION_SEND).apply{
                            type="application/octet-stream";putExtra(Intent.EXTRA_STREAM,uri)
                            clipData=android.content.ClipData.newRawUri("Camera diagnostics",uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent,"Отправить диагностику"))
                    }catch(e:Exception){Toast.makeText(context,"Ошибка экспорта: "+e.message,Toast.LENGTH_LONG).show()}
                }
                3->CameraDiagnostics.clear()
            }
        }.setNegativeButton("Закрыть",null).show()
    }
}
