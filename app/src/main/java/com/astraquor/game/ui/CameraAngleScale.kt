package com.astraquor.game.ui

import android.graphics.*
import android.view.View
import com.astraquor.game.render.ViewLook

/** Compact orbital elevation readout. Input is handled by the independent right stick. */
class CameraAngleScale(private val t:Theme):View(t.c){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    var angle=35f
        set(value){val v=ViewLook.elevation(value);if(field!=v){field=v;invalidate()}}
    init{background=FlightChrome(0xf0060c12.toInt(),t.orange,t.dp(8).toFloat(),true);contentDescription="Угол камеры от 15 до 55 градусов"}
    override fun onDraw(c:Canvas){
        super.onDraw(c);val w=width.toFloat();val h=height.toFloat()
        if(w<=0||h<=0)return
        p.style=Paint.Style.FILL;p.textAlign=Paint.Align.CENTER;p.textSize=t.dp(8).toFloat();p.color=t.muted
        c.drawText("УГОЛ",w*.5f,t.dp(12).toFloat(),p)
        val top=t.dp(23).toFloat();val bottom=h-t.dp(13);val x=w*.22f
        if(bottom<=top)return
        p.strokeWidth=t.dp(1).toFloat();p.color=0xff47637a.toInt();c.drawLine(x,top,x,bottom,p)
        for(v in 15..55 step 5){
            val y=bottom-(v-15)/40f*(bottom-top)
            c.drawLine(x,y,x+w*if(v%20==15).20f else .10f,y,p)
        }
        val y=bottom-(angle-15f)/40f*(bottom-top)
        p.color=t.orange;c.drawCircle(x,y,t.dp(3).toFloat(),p)
        p.textSize=t.dp(9).toFloat();p.textAlign=Paint.Align.LEFT
        c.drawText("55°",w*.45f,top+t.dp(3),p)
        c.drawText("15°",w*.45f,bottom+t.dp(3),p)
        if(angle>19f&&angle<51f)c.drawText(angle.toInt().toString()+"°",w*.43f,y+t.dp(3),p)
    }
}
