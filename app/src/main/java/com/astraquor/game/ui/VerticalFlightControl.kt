package com.astraquor.game.ui
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import com.astraquor.game.model.FlightControlScale
import kotlin.math.*

/** Latched signed throttle or spring-return roll rate with independent pointer ownership. */
class VerticalFlightControl(private val t:Theme,private val label:String,private val glyph:String,
    private val accent:Int,private val spring:Boolean,private val change:(Int)->Unit):View(t.c){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val icon=HudGlyph(glyph,t.white,t.dp(15))
    private var pointer=-1
    private var command=0
    var rateLimit=18f
        set(value){if(abs(field-value)>.05f){field=value;invalidate()}}
    init{background=FlightChrome(0xf0060c12.toInt(),t.orange,t.dp(8).toFloat(),true);isClickable=true;contentDescription=if(spring)"Крен, угловая скорость" else "Тяга, вперёд и назад"}
    private fun top()=t.dp(37).toFloat()
    private fun bottom()=max(top()+1,height-t.dp(13).toFloat())
    fun setCommand(value:Int){
        if(pointer>=0)return
        val v=value.coerceIn(-100,100)
        if(command!=v){command=v;invalidate()}
    }
    override fun onDraw(c:Canvas){
        super.onDraw(c);if(width<=0||height<=0)return
        val x=width*.24f;val top=top();val bottom=bottom();val mid=(top+bottom)/2
        val size=t.dp(15);val ix=(width-size)/2
        icon.setBounds(ix,t.dp(5),ix+size,t.dp(5)+size);icon.draw(c)
        p.style=Paint.Style.FILL;p.typeface=Typeface.create("sans-serif",Typeface.BOLD);p.textAlign=Paint.Align.CENTER;p.textSize=t.dp(9).toFloat();p.color=t.white
        c.drawText(label,width/2f,t.dp(29).toFloat(),p)
        p.strokeWidth=t.dp(2).toFloat();p.color=0xff40515d.toInt();c.drawLine(x,top,x,bottom,p)
        for(i in 0..8){val y=top+(bottom-top)*i/8f;p.color=0xff7592a0.toInt();p.strokeWidth=t.dp(1).toFloat();c.drawLine(x,y,x+t.dp(if(i%4==0)6 else 3),y,p)}
        val y=FlightControlScale.position(command,top,bottom)
        p.strokeWidth=t.dp(2).toFloat();p.color=accent;c.drawLine(x,mid,x,y,p)
        p.style=Paint.Style.FILL;p.color=t.orange;c.drawCircle(x,y,t.dp(5).toFloat(),p)
        p.textAlign=Paint.Align.LEFT;p.textSize=t.dp(8).toFloat()
        fun textValue(v:Int)=if(spring){val n=(v/100f*rateLimit).roundToInt();(if(n>0)"+" else "")+n+"°/с"}else (if(v>0)"+" else "")+v+"%"
        val tx=x+t.dp(7)
        c.drawText(textValue(100),tx,top+t.dp(3),p)
        c.drawText(textValue(-100),tx,bottom+t.dp(3),p)
        if(abs(command)<75)c.drawText(textValue(command),tx,y+t.dp(3),p)
        else if(command!=100&&command!=-100)c.drawText(textValue(command),tx,if(command>0)top+t.dp(14) else bottom-t.dp(12),p)
    }
    private fun update(y:Float){
        command=FlightControlScale.command(y,top(),bottom(),if(spring)4 else 3)
        change(command);invalidate()
    }
    fun cancelInput(){
        pointer=-1
        if(spring){command=0;change(0);invalidate()}
        parent?.requestDisallowInterceptTouchEvent(false)
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{pointer=e.getPointerId(0);parent?.requestDisallowInterceptTouchEvent(true);update(e.y)}
            MotionEvent.ACTION_MOVE->{val i=e.findPointerIndex(pointer);if(i>=0)update(e.getY(i))}
            MotionEvent.ACTION_POINTER_UP->{if(e.getPointerId(e.actionIndex)==pointer)cancelInput()}
            MotionEvent.ACTION_UP->{cancelInput();performClick()}
            MotionEvent.ACTION_CANCEL->cancelInput()
        }
        return true
    }
    override fun onDetachedFromWindow(){cancelInput();super.onDetachedFromWindow()}
    override fun performClick():Boolean{super.performClick();return true}
}
