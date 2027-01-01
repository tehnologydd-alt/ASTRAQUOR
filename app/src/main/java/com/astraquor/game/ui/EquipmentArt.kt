package com.astraquor.game.ui

import android.graphics.*
import java.util.Locale
import kotlin.math.min

/** Static original catalog renders; one cached bitmap per model, reused by all thumbnails. */
internal object EquipmentArt{
    private val cache=mutableMapOf<String,Bitmap>()
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val background=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=0xff091723.toInt()}
    fun load(t:Theme,category:String,type:Enum<*>):Bitmap?{
        val key=category+"_"+type.name.lowercase(Locale.ROOT)
        return load(t,key)
    }
    fun load(t:Theme,key:String):Bitmap?{
        return cache[key]?:runCatching{
            t.c.assets.open("art/equipment/"+key+".webp").use{BitmapFactory.decodeStream(it)}
        }.getOrNull()?.also{cache[key]=it}
    }
    fun draw(canvas:Canvas,width:Int,height:Int,bitmap:Bitmap?):Boolean{
        if(bitmap==null||width<=0||height<=0)return false
        canvas.drawRoundRect(0f,0f,width.toFloat(),height.toFloat(),8f,8f,background)
        val scale=min(width.toFloat()/bitmap.width,height.toFloat()/bitmap.height)
        val w=bitmap.width*scale;val h=bitmap.height*scale
        canvas.drawBitmap(bitmap,null,RectF((width-w)/2,(height-h)/2,(width+w)/2,(height+h)/2),paint)
        return true
    }
}
