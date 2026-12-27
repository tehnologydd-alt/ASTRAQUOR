package com.astraquor.game.ui

import android.graphics.*
import android.view.View

/** Thirty revealable tiles over a fictional jump drive schematic; no change to fragment IDs or unlock logic. */
internal class HorizonBlueprintView(private val t:Theme,private val acquired:Set<Int>):View(t.c){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas:Canvas){
        val w=width.toFloat();val h=height.toFloat();if(w<=0||h<=0)return
        canvas.drawColor(0xff081926.toInt())
        val dx=w/10f;val dy=h/3f
        p.style=Paint.Style.STROKE;p.strokeWidth=1f;p.color=0xff234556.toInt()
        for(i in 0..10)canvas.drawLine(i*dx,0f,i*dx,h,p)
        for(i in 0..3)canvas.drawLine(0f,i*dy,w,i*dy,p)
        fun schematic(){
            p.color=0xff65d9ff.toInt();p.style=Paint.Style.STROKE;p.strokeWidth=2f
            val body=RectF(w*.16f,h*.34f,w*.84f,h*.66f);canvas.drawRoundRect(body,h*.06f,h*.06f,p)
            for(i in 0..4){val x=w*(.25f+i*.125f);canvas.drawOval(x-w*.045f,h*.17f,x+w*.045f,h*.83f,p)}
            canvas.drawLine(w*.07f,h*.5f,w*.93f,h*.5f,p)
            canvas.drawRect(w*.36f,h*.25f,w*.64f,h*.75f,p)
            canvas.drawLine(w*.07f,h*.37f,w*.07f,h*.63f,p);canvas.drawLine(w*.93f,h*.37f,w*.93f,h*.63f,p)
        }
        for(i in 1..30){
            val x=(i-1)%10*dx;val y=(i-1)/10*dy
            if(i in acquired){canvas.save();canvas.clipRect(x,y,x+dx,y+dy);schematic();canvas.restore()}
            else{p.style=Paint.Style.FILL;p.color=0x44263642;canvas.drawRect(x+1,y+1,x+dx-1,y+dy-1,p)}
            p.style=Paint.Style.FILL;p.color=if(i in acquired)t.gold else 0xff567180.toInt();p.textSize=minOf(dx,dy)*.26f
            canvas.drawText(i.toString(),x+4,y+p.textSize+3,p)
        }
    }
}
