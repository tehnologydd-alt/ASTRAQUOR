package com.astraquor.game

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/** Local diagnostics only. The player explicitly chooses whether to share. */
internal object FlightCrashReport{
    @Volatile var uiStage="startup"
    @Volatile var renderStage="not started"
    @Volatile private var optional=""
    private var installed=false
    private const val FILE="flight-crash.txt"
    private fun file(c:Context)=File(c.filesDir,FILE)
    private fun stack(error:Throwable):String=StringWriter().also{out->PrintWriter(out).use{error.printStackTrace(it)}}.toString().take(30000)
    fun optionalFailure(stage:String,error:Throwable){optional=stage+"\n"+stack(error).take(6000)}
    @Synchronized fun install(context:Context){
        if(installed)return
        val app=context.applicationContext
        val previous=Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler{thread,error->
            try{
                val version=app.packageManager.getPackageInfo(app.packageName,0).versionName
                file(app).writeText("ASTRAQUOR "+version+"\nAndroid "+Build.VERSION.SDK_INT+
                    "\nThread: "+thread.name+"\nUI: "+uiStage+"\nRenderer: "+renderStage+
                    "\n"+stack(error)+(if(optional.isEmpty())"" else "\nOptional graphics failure:\n"+optional))
            }catch(_:Exception){}
            if(previous!=null)previous.uncaughtException(thread,error) else {
                android.os.Process.killProcess(android.os.Process.myPid());kotlin.system.exitProcess(10)
            }
        }
        installed=true
    }
    private fun lastExit(c:Context):ApplicationExitInfo?{
        if(Build.VERSION.SDK_INT<30)return null
        return runCatching{
            (c.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager)
                .getHistoricalProcessExitReasons(c.packageName,0,1).firstOrNull()
                ?.takeIf{it.reason in listOf(ApplicationExitInfo.REASON_CRASH,ApplicationExitInfo.REASON_CRASH_NATIVE,ApplicationExitInfo.REASON_ANR,ApplicationExitInfo.REASON_LOW_MEMORY)}
        }.getOrNull()
    }
    fun pending(c:Context):String?{
        val saved=runCatching{file(c).takeIf{it.isFile}?.readText()}.getOrNull()
        if(!saved.isNullOrBlank())return saved
        if(Build.VERSION.SDK_INT<30)return null
        val exit=lastExit(c)?:return null
        if(exit.timestamp<=c.getSharedPreferences("flight_diagnostics",Context.MODE_PRIVATE).getLong("dismissed",0L))return null
        if(System.currentTimeMillis()-exit.timestamp>86400000L)return null
        val label=when(exit.reason){
            ApplicationExitInfo.REASON_CRASH->"Java crash"
            ApplicationExitInfo.REASON_CRASH_NATIVE->"Native crash"
            ApplicationExitInfo.REASON_ANR->"Application not responding"
            ApplicationExitInfo.REASON_LOW_MEMORY->"Low memory"
            else->"Unknown"
        }
        return "ASTRAQUOR · previous Android process exit\nReason: "+label+"\n"+exit.description+
            "\nTimestamp: "+exit.timestamp+"\nStatus: "+exit.status+"\nPSS (KB): "+exit.pss+"\nRSS (KB): "+exit.rss
    }
    fun dismiss(c:Context){
        runCatching{file(c).delete()}
        if(Build.VERSION.SDK_INT>=30)lastExit(c)?.let{
            c.getSharedPreferences("flight_diagnostics",Context.MODE_PRIVATE).edit().putLong("dismissed",it.timestamp).apply()
        }
    }
}
