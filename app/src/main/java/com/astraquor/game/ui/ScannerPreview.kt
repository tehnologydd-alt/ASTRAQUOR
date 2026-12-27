package com.astraquor.game.ui

import android.graphics.*
import android.view.View
import com.astraquor.game.model.ScannerType
import kotlin.math.min

class ScannerPreview(t:Theme,private val type:ScannerType):View(t.c){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val artwork=images[type]?:runCatching{
        t.c.assets.open("art/scanner_"+type.name.lowercase(java.util.Locale.ROOT)+".webp").use{BitmapFactory.decodeStream(it)}
    }.getOrNull()?.also{images[type]=it}
    private companion object{val images=mutableMapOf<ScannerType,Bitmap>()}
    private val imagePaint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    init{contentDescription="Сканер: "+type.label}
    override fun onDraw(c:Canvas){
        super.onDraw(c);if(width<=0||height<=0)return
        artwork?.let{bitmap->
            p.style=Paint.Style.FILL;p.color=0xff091723.toInt()
            c.drawRoundRect(0f,0f,width.toFloat(),height.toFloat(),8f,8f,p)
            val scale=min(width.toFloat()/bitmap.width,height.toFloat()/bitmap.height)
            val w=bitmap.width*scale;val h=bitmap.height*scale
            c.drawBitmap(bitmap,null,RectF((width-w)/2,(height-h)/2,(width+w)/2,(height+h)/2),imagePaint)
            return
        }
        val s=min(width/240f,height/150f);c.save();c.translate((width-240*s)/2,(height-150*s)/2);c.scale(s,s)
        fun fill(color:Int){p.style=Paint.Style.FILL;p.color=color}
        val accent=when(type){ScannerType.BASIC->0xff55c7ff.toInt();ScannerType.DETAILED->0xff6ed9b4.toInt();ScannerType.PRECISE->0xffb39bff.toInt()}
        fill(0xff091723.toInt());c.drawRoundRect(RectF(1f,1f,239f,149f),8f,8f,p)
        fill(0x66101822);c.drawOval(RectF(38f,108f,202f,136f),p)
        fill(0xff405565.toInt());c.drawRoundRect(RectF(47f,96f,193f,121f),5f,5f,p)
        fill(0xff788b9c.toInt());c.drawRect(61f,88f,181f,104f,p)
        val count=type.ordinal+1
        for(i in 0 until count){
            val x=120f+(i-(count-1)*.5f)*46f
            fill(0xff536879.toInt());c.drawRect(x-9,60f,x+9,94f,p)
            fill(0xff354b5e.toInt());c.drawOval(RectF(x-29,29f,x+29,76f),p)
            p.style=Paint.Style.STROKE;p.strokeWidth=4f;p.color=0xff8397a9.toInt();c.drawOval(RectF(x-26,31f,x+26,74f),p)
            p.strokeWidth=1.7f;p.color=accent;c.drawOval(RectF(x-19,39f,x+19,66f),p)
            c.drawLine(x-21,50f,x+21,50f,p);c.drawLine(x,32f,x,73f,p)
            fill(accent);c.drawCircle(x,52f,5f,p)
        }
        fill(accent);p.textSize=10f;p.typeface=Typeface.MONOSPACE;c.drawText("SC-0"+(type.ordinal+1),14f,140f,p);c.restore()
    }
}
