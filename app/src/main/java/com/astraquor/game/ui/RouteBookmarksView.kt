package com.astraquor.game.ui

import android.graphics.Color
import android.graphics.Rect
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import com.astraquor.game.model.*

/** Common route list available both in the flight HUD and the sector map. */
object RouteBookmarksView{
    fun show(t:Theme,anchor:View,s:GameState,changed:()->Unit,onStart:()->Unit={}){
        val popup=PopupWindow(t.c)
        val frame=t.column().apply{background=t.activePanel(0xff091522.toInt(),t.orange);setPadding(t.dp(8),t.dp(5),t.dp(8),t.dp(5))}
        val header=t.row()
        header.addView(t.text("ЗАКЛАДКИ МАРШРУТОВ",13f,t.orange,true),LinearLayout.LayoutParams(0,-2,1f))
        header.addView(t.button("×"){popup.dismiss()},LinearLayout.LayoutParams(t.dp(34),t.dp(28)))
        frame.addView(header)
        val status=t.text("",10f,t.gold,true);frame.addView(status)
        val content=t.column()
        val scroll=ScrollView(t.c).apply{addView(content);isFillViewport=true}
        frame.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        fun refresh(){
            content.removeAllViews()
            val refs=s.routeBookmarks.all
            if(refs.isEmpty()){content.addView(t.text("Нет сохранённых маршрутов. Выберите планету, станцию или месторождение и нажмите ☆.",12f,t.muted));return}
            for(ref in refs){
                val row=t.row().apply{background=t.panel();setPadding(t.dp(4),t.dp(3),t.dp(4),t.dp(3))}
                val text=t.column()
                text.addView(t.text(ref.title(s.survey),12f,t.white,true))
                val distance=if(ref.sector==s.sector)ref.distance(s.pose,s.survey)?.let{java.lang.String.format(java.util.Locale.ROOT," · %.1f км",it/1000)}?:"" else " · другой сектор"
                text.addView(t.text(ref.sector+distance,10f,t.muted))
                row.addView(text,LinearLayout.LayoutParams(0,-2,1f))
                val fly=t.button("ЛЕТЕТЬ"){
                    if(s.startRoute(ref)){changed();popup.dismiss();onStart()}
                    else status.text="Маршрут недоступен: проверьте сектор, дистанцию и состояние корабля"
                }
                fly.isEnabled=s.canStartRoute(ref)
                row.addView(fly,LinearLayout.LayoutParams(t.dp(78),t.dp(32)))
                row.addView(t.button("×"){s.routeBookmarks.remove(ref);changed();refresh()}.apply{contentDescription="Удалить "+ref.title(s.survey)},LinearLayout.LayoutParams(t.dp(32),t.dp(32)))
                content.addView(row,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=t.dp(3)})
            }
        }
        refresh()
        val viewport=Rect();anchor.getWindowVisibleDisplayFrame(viewport)
        popup.contentView=frame
        popup.width=minOf(t.dp(420),(viewport.width()-t.dp(18)).coerceAtLeast(t.dp(180)))
        popup.height=minOf(t.dp(300),(viewport.height()-t.dp(20)).coerceAtLeast(t.dp(140)))
        popup.isFocusable=true;popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT));popup.elevation=t.dp(12).toFloat()
        popup.showAtLocation(anchor,Gravity.CENTER,0,0)
    }
}
