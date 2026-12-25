package com.astraquor.game.ui

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.widget.LinearLayout
import android.widget.ScrollView
import android.view.Window
import com.astraquor.game.model.StoryCampaign

object MissionUi {
    fun card(t:Theme,title:String,status:String,actions:List<Pair<String,()->Unit>>,compact:Boolean=true):LinearLayout{
        val block=t.column().apply{background=t.panel();setPadding(t.dp(6),t.dp(5),t.dp(6),t.dp(5))}
        block.addView(t.text(title,if(compact)10f else 15f,t.orange,true))
        block.addView(t.text(status,if(compact)9.5f else 13f,t.white))
        val row=t.row()
        actions.forEach{(label,action)->row.addView(t.button(label,action).apply{textSize=if(compact)8f else 11f},LinearLayout.LayoutParams(0,t.dp(if(compact)25 else 36),1f).apply{setMargins(t.dp(1),t.dp(3),t.dp(1),0)})}
        if(actions.isNotEmpty())block.addView(row)
        return block
    }
    fun show(t:Theme,title:String,subtitle:String,message:String,actions:List<Pair<String,()->Unit>> = emptyList(),close:String="Закрыть",mandatory:Boolean=false,onDismiss:(()->Unit)?=null):Dialog{
        val dialog=Dialog(t.c)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val root=t.column().apply{background=t.panel(0xff090f16.toInt(),t.orange);setPadding(t.dp(12),t.dp(10),t.dp(12),t.dp(10))}
        root.addView(t.text(title.uppercase(),15f,t.orange,true))
        if(subtitle.isNotEmpty())root.addView(t.text(subtitle,13f,t.gold,true))
        val content=t.column()
        content.addView(t.text(message,13f,t.white))
        actions.forEach{(label,action)->content.addView(t.button(label){dialog.dismiss();action()},LinearLayout.LayoutParams(-1,t.dp(38)).apply{topMargin=t.dp(4)})}
        val scroll=ScrollView(t.c).apply{addView(content);isFillViewport=false}
        root.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        root.addView(t.button(close){dialog.dismiss()},LinearLayout.LayoutParams(-1,t.dp(32)))
        dialog.setContentView(root)
        dialog.setCancelable(!mandatory)
        dialog.setCanceledOnTouchOutside(!mandatory)
        if(onDismiss!=null)dialog.setOnDismissListener{onDismiss()}
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.show()
        val dm=t.c.resources.displayMetrics
        dialog.window?.setLayout(minOf(t.dp(440),(dm.widthPixels*.82f).toInt()),minOf(t.dp(310),(dm.heightPixels*.88f).toInt()))
        return dialog
    }
    fun dialogue(t:Theme,title:String,node:StoryCampaign.Node,choose:(Int)->Unit){
        show(t,title,node.speaker,node.text,node.choices.mapIndexed{i,c->c.text to {choose(i)}},"Позже")
    }
}
