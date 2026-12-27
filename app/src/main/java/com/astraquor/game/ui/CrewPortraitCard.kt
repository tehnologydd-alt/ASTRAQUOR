package com.astraquor.game.ui

import android.graphics.*
import android.view.View
import com.astraquor.game.model.CrewMember
import java.util.Locale
import kotlin.math.min

/** Uniform native frame for every crew portrait, including the original captain and AI. */
internal class CrewPortraitCard(t:Theme,private val member:CrewMember):View(t.c){
    private val bitmap=CrewPortraits.load(t,member)
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val path=Path()
    private val source=Rect()
    private val dest=RectF()
    init{contentDescription=member.fullName+" · "+member.role}
    private fun polygon(c:Canvas,color:Int,vararg v:Float){
        path.reset();path.moveTo(v[0],v[1])
        for(i in 2 until v.size step 2)path.lineTo(v[i],v[i+1])
        path.close();paint.style=Paint.Style.FILL;paint.color=color;c.drawPath(path,paint)
    }
    private fun title(c:Canvas,value:String,y:Float,maxWidth:Float,size:Float,color:Int,bold:Boolean){
        paint.style=Paint.Style.FILL;paint.color=color;paint.typeface=if(bold)Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        paint.textSize=size;paint.textAlign=Paint.Align.CENTER
        val w=paint.measureText(value)
        if(w>maxWidth)paint.textSize=size*maxWidth/w
        c.drawText(value,150f,y,paint)
    }
    override fun onDraw(c:Canvas){
        super.onDraw(c);if(width<=0||height<=0)return
        val b=bitmap?:return
        val scale=min(width/300f,height/400f)
        c.save();c.translate((width-300f*scale)/2,(height-400f*scale)/2);c.scale(scale,scale)
        // Original captain/AI images include an old square frame. Use only
        // its photographic interior, then apply the same portrait crop as everyone.
        val legacy=member==CrewMember.CAPTAIN||member==CrewMember.ASTRA
        val left=if(legacy)(b.width*.065f).toInt() else 0
        val right=if(legacy)(b.width*.935f).toInt() else b.width
        val top=if(legacy)(b.height*.135f).toInt() else 0
        val bottom=if(legacy)(b.height*.87f).toInt() else b.height
        val w=right-left;val h=bottom-top
        val cropWidth=min(w,(h*.75f).toInt()).coerceAtLeast(1)
        val cropHeight=min(h,(w/.75f).toInt()).coerceAtLeast(1)
        val x=left+(w-cropWidth)/2;val y=top+(h-cropHeight)/2
        source.set(x,y,x+cropWidth,y+cropHeight)
        dest.set(5f,5f,295f,395f);c.drawBitmap(b,source,dest,paint)
        // Layered dark-metal rails with chamfered edges, like the original cards.
        polygon(c,0xff62727c.toInt(),0f,18f,18f,0f,282f,0f,300f,18f,300f,382f,282f,400f,18f,400f,0f,382f,0f,18f,5f,20f,5f,380f,20f,395f,280f,395f,295f,380f,295f,20f,280f,5f,20f,5f,5f,20f)
        polygon(c,0xff13222e.toInt(),0f,0f,300f,0f,300f,18f,280f,26f,20f,26f,0f,18f)
        polygon(c,0xff526572.toInt(),32f,25f,268f,25f,252f,47f,48f,47f)
        polygon(c,0xff101e28.toInt(),35f,27f,265f,27f,250f,45f,50f,45f)
        title(c,"ЭКИПАЖ КОРАБЛЯ А М7",19f,268f,15f,0xffe6eff3.toInt(),true)
        title(c,member.role.uppercase(Locale.ROOT),40f,207f,10f,0xffb6c7d2.toInt(),false)
        polygon(c,0xff536775.toInt(),0f,371f,43f,371f,57f,345f,243f,345f,257f,371f,300f,371f,300f,400f,0f,400f)
        polygon(c,0xff0b1721.toInt(),0f,374f,45f,374f,59f,348f,241f,348f,255f,374f,300f,374f,300f,400f,0f,400f)
        title(c,member.fullName.uppercase(Locale.ROOT),367f,188f,17f,0xfff1f4f5.toInt(),true)
        title(c,member.role.uppercase(Locale.ROOT),383f,230f,11f,0xffb9c8d1.toInt(),false)
        c.restore()
    }
}
