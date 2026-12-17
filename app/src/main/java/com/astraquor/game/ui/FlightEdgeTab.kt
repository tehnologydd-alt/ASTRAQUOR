package com.astraquor.game.ui

import android.graphics.*
import android.view.View
import kotlin.math.min

/** Identical narrow bookmarks on both edges. Rotated words, not stacked letters. */
class FlightEdgeTab(private val t:Theme,private val label:String,private val left:Boolean,action:()->Unit):View(t.c){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    var active=false
        set(value){if(field!=value){field=value;updateSurface();invalidate()}}
    init{
        isClickable=true;isFocusable=true
        setOnClickListener{action()}
        updateSurface()
    }
    private fun updateSurface(){
        background=FlightChrome(if(active)0xff281b0d.toInt() else 0xff080f16.toInt(),t.orange,t.dp(6).toFloat(),active)
        contentDescription=label+(if(active)", закрыть" else ", открыть")
        isSelected=active
    }
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        val w=width.toFloat();val h=height.toFloat();if(w<=0||h<=0)return
        p.style=Paint.Style.FILL;p.typeface=Typeface.create("sans-serif",Typeface.BOLD);p.textSize=t.dp(9).toFloat()
        val maxWidth=h-t.dp(10)
        if(p.measureText(label)>maxWidth)p.textSize*=maxWidth.coerceAtLeast(1f)/p.measureText(label)
        p.color=if(active)t.orange else t.white;p.textAlign=Paint.Align.CENTER
        c.save();c.translate(w/2,h/2);c.rotate(if(left)90f else -90f) // Left: top to bottom. Right: bottom to top.
        c.drawText(label,0f,-(p.ascent()+p.descent())/2,p)
        c.restore()
    }
}

/** Ship telemetry aligned with the reticle; two orange rules and no captions. */
class FlightReadout(private val t:Theme):View(t.c){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private var speed=0
    private var pitch=0
    private var roll=0
    fun update(speed:Int,pitch:Int,roll:Int){
        if(this.speed==speed&&this.pitch==pitch&&this.roll==roll)return
        this.speed=speed;this.pitch=pitch;this.roll=roll
        contentDescription="Скорость "+speed+" метров в секунду, тангаж "+pitch+" градусов, крен "+roll+" градусов"
        invalidate()
    }
    init{isClickable=false;isFocusable=false}
    override fun onDraw(c:Canvas){
        val w=width.toFloat();val h=height.toFloat()
        val mid=w/2;val gap=t.dp(19).toFloat();val lineY=h*.32f
        val diagonal=t.dp(10).toFloat()
        val bend=mid-gap-diagonal
        val start=(bend-t.dp(43)).coerceAtLeast(t.dp(2).toFloat())
        if(bend<=start)return
        p.color=t.orange;p.strokeWidth=t.dp(1).toFloat();p.style=Paint.Style.STROKE
        p.strokeJoin=Paint.Join.ROUND
        val path=Path().apply{
            moveTo(start,lineY);lineTo(bend,lineY);lineTo(mid-gap,lineY+diagonal)
            moveTo(w-start,lineY);lineTo(w-bend,lineY);lineTo(mid+gap,lineY+diagonal)
        }
        c.drawPath(path,p)
        p.style=Paint.Style.FILL;p.typeface=Typeface.create("sans-serif",Typeface.BOLD)
        p.textAlign=Paint.Align.CENTER;p.textSize=t.dp(10).toFloat()
        val y=lineY+t.dp(12)
        val a=speed.toString()+" м/с";val b=pitch.toString()+"° / "+roll+"°"
        val available=bend-start+t.dp(6)
        val fit=min(1f,available/maxOf(p.measureText(a),p.measureText(b)).coerceAtLeast(1f))
        p.textSize*=fit
        c.drawText(a,(start+bend)/2,y,p)
        c.drawText(b,w-(start+bend)/2,y,p)
    }
}
