package com.astraquor.game.ui

import android.graphics.*
import android.view.View
import kotlin.math.min

/** Identical narrow bookmarks on both edges. Rotated words, not stacked letters. */
class FlightEdgeTab(private val t:Theme,private val label:String,private val left:Boolean,action:()->Unit):View(t.c){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    var unread=false
        set(value){if(field!=value){field=value;invalidate()}}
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
        if(unread){p.color=0xffff3545.toInt();c.drawCircle(w-t.dp(5),t.dp(5).toFloat(),t.dp(3).toFloat(),p)}
    }
}

/** Actual telemetry: compact read-only instrument immediately to the left of thrust. */
class FlightReadout(private val t:Theme):View(t.c){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private var speed=0
    private var pitch=0
    private var roll=0
    fun update(speed:Int,pitch:Int,roll:Int){
        if(this.speed==speed&&this.pitch==pitch&&this.roll==roll)return
        this.speed=speed;this.pitch=pitch;this.roll=roll
        describe()
        invalidate()
    }
    private fun describe(){
        contentDescription="Скорость $speed метров в секунду, тангаж $pitch градусов, крен $roll градусов"
    }
    init{
        isClickable=false;isFocusable=false
        background=FlightChrome(0xf0060c12.toInt(),t.orange,t.dp(6).toFloat(),true)
        describe()
    }
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        val w=width.toFloat();val h=height.toFloat()
        if(w<=0f||h<=0f)return
        val left=t.dp(8).toFloat();val right=w-t.dp(8)
        val gap=t.dp(3).toFloat()
        val rowHeight=(h-t.dp(10))/3f
        p.style=Paint.Style.FILL
        p.typeface=Typeface.create("sans-serif",Typeface.BOLD)
        fun row(i:Int,label:String,value:String){
            val center=t.dp(5)+rowHeight*(i+.5f)
            p.textAlign=Paint.Align.LEFT;p.textSize=t.dp(8).toFloat();p.color=t.muted
            val labelWidth=p.measureText(label)
            c.drawText(label,left,center-(p.ascent()+p.descent())/2,p)
            p.textAlign=Paint.Align.RIGHT;p.textSize=t.dp(11).toFloat();p.color=t.white
            val available=(right-left-labelWidth-gap).coerceAtLeast(1f)
            p.textSize*=min(1f,available/p.measureText(value).coerceAtLeast(1f))
            c.drawText(value,right,center-(p.ascent()+p.descent())/2,p)
        }
        fun signed(n:Int)=if(n>0)"+$n°" else "$n°"
        row(0,"СКОР.","$speed м/с")
        row(1,"ТАНГ.",signed(pitch))
        row(2,"КРЕН",signed(roll))
    }
}
