package com.astraquor.game.ui

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.widget.*

/** Focusable opaque in-game popup, bounded to the available landscape viewport. */
object NeonPopup{
    data class Entry(val label:String,val glyph:String="",val enabled:Boolean=true,val run:()->Unit)
    fun show(t:Theme,anchor:View,title:String,items:List<Entry>,columns:Int=2,highlightLabel:String?=null){
        val popup=PopupWindow(t.c)
        val frame=t.column().apply{background=t.activePanel(0xff0a131e.toInt(),t.orange);setPadding(t.dp(5),t.dp(4),t.dp(5),t.dp(4))}
        val heading=t.row()
        heading.addView(t.text(title,12f,t.orange,true),LinearLayout.LayoutParams(0,-2,1f))
        heading.addView(t.button("×"){popup.dismiss()},LinearLayout.LayoutParams(t.dp(28),t.dp(25)))
        frame.addView(heading)
        val list=t.column()
        items.chunked(columns).forEach{group->
            val row=t.row()
            group.forEach{entry->
                val b=t.iconButton(entry.label,entry.glyph){popup.dismiss();entry.run()}.apply{textSize=11f;isEnabled=entry.enabled;maxLines=2;if(entry.enabled&&entry.label==highlightLabel)foreground=TutorialCoach.outline(t)}
                row.addView(b,LinearLayout.LayoutParams(0,t.compactHeight(35,30),1f).apply{setMargins(t.dp(2),t.dp(1),t.dp(2),t.dp(1))})
            }
            repeat(columns-group.size){row.addView(View(t.c),LinearLayout.LayoutParams(0,1,1f))}
            list.addView(row)
        }
        val viewport=android.graphics.Rect();anchor.getWindowVisibleDisplayFrame(viewport)
        val available=viewport.height().coerceAtLeast(t.dp(160))
        val rows=(items.size+columns-1)/columns
        val listHeight=minOf(rows*(t.compactHeight(35,30)+t.dp(2)),available-t.dp(55)).coerceAtLeast(t.dp(30))
        frame.addView(ScrollView(t.c).apply{addView(list)},LinearLayout.LayoutParams(-1,listHeight))
        popup.contentView=frame
        popup.width=minOf(t.dp(if(columns==2)340 else 200),viewport.width().coerceAtLeast(t.dp(180)))
        popup.height=android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        popup.isFocusable=true;popup.isOutsideTouchable=true;popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        popup.elevation=t.dp(10).toFloat()
        val loc=IntArray(2);anchor.getLocationOnScreen(loc)
        val height=listHeight+t.dp(37)
        val left=loc[0].coerceIn(viewport.left,(viewport.right-popup.width).coerceAtLeast(viewport.left))
        val top=(if(loc[1]+anchor.height+height<=viewport.bottom)loc[1]+anchor.height else loc[1]-height).coerceIn(viewport.top,(viewport.bottom-height).coerceAtLeast(viewport.top))
        popup.showAtLocation(anchor,Gravity.TOP or Gravity.LEFT,left,top)
    }
}
