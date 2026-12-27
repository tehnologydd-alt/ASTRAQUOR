package com.astraquor.game.ui

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Window
import android.widget.*

/** In-game scrollable information panel using the approved command palette. */
internal object GameInfoDialog{
    fun show(t:Theme,title:String,content:LinearLayout,actionLabel:String?=null,action:(()->Unit)?=null){
        val d=Dialog(t.c);d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val root=t.column().apply{background=t.activePanel(0xff101e2c.toInt(),t.gold);setPadding(t.dp(9),t.dp(6),t.dp(9),t.dp(6))}
        root.addView(t.text(title,16f,t.gold,true))
        val metrics=t.c.resources.displayMetrics
        val scroll=ScrollView(t.c).apply{addView(content)}
        root.addView(scroll,LinearLayout.LayoutParams(-1,(metrics.heightPixels-t.dp(105)).coerceAtLeast(t.dp(100))))
        val controls=t.row()
        if(actionLabel!=null&&action!=null)controls.addView(t.goldButton(actionLabel){d.dismiss();action()},LinearLayout.LayoutParams(0,t.compactHeight(35,30),1f))
        controls.addView(t.button("Закрыть"){d.dismiss()},LinearLayout.LayoutParams(0,t.compactHeight(35,30),1f));root.addView(controls)
        d.setContentView(root);d.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT));d.show()
        d.window?.setLayout(minOf(t.dp(650),metrics.widthPixels-t.dp(30)),android.view.WindowManager.LayoutParams.WRAP_CONTENT)
    }
}
