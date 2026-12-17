package com.astraquor.game.ui
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import com.astraquor.game.model.FlightControlScale
import kotlin.math.*

/** Latched signed throttle or spring-return roll rate with independent pointer ownership. */
class VerticalFlightControl(private val t:Theme,private val label:String,private val glyph:String,
    private val accent:Int,private val spring:Boolean,private val manual:()->Unit={},private val change:(Int)->Unit):View(t.c){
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
        // Recessed instrument rail, inner bevels and restrained luminous corner accents.
        val inset=t.dp(5).toFloat()
        val right=width-inset
        p.style=Paint.Style.STROKE;p.strokeWidth=t.dp(1).toFloat();p.color=0xff344652.toInt()
        val frame=Path().apply{
            moveTo(inset+t.dp(5),t.dp(5).toFloat());lineTo(inset,t.dp(10).toFloat())
            lineTo(inset, height-t.dp(10).toFloat());lineTo(inset+t.dp(5),height-t.dp(5).toFloat())
            moveTo(right-t.dp(5),t.dp(5).toFloat());lineTo(right,t.dp(10).toFloat())
            lineTo(right,height-t.dp(10).toFloat());lineTo(right-t.dp(5),height-t.dp(5).toFloat())
        }
        c.drawPath(frame,p)
        p.color=t.orange
        for(edge in listOf(inset,right)){
            c.drawLine(edge,top+t.dp(2),edge,top+t.dp(11),p)
            c.drawLine(edge,bottom-t.dp(11),edge,bottom-t.dp(2),p)
        }
        p.style=Paint.Style.STROKE;p.strokeWidth=t.dp(4).toFloat();p.color=0xff192b36.toInt();c.drawLine(x,top,x,bottom,p)
        p.strokeWidth=t.dp(1).toFloat();p.color=t.orange;c.drawLine(x,top,x,bottom,p)
        val divisions=if(spring)6 else 8
        val fine=divisions*2
        for(i in 0..fine){
            val tick=top+(bottom-top)*i/fine
            val major=i%2==0
            p.color=if(major)t.orange else 0xff79542e.toInt()
            c.drawLine(x,tick,x+t.dp(if(i==fine/2)8 else if(major)6 else 3),tick,p)
        }
        val y=FlightControlScale.position(command,top,bottom)
        p.strokeWidth=t.dp(2).toFloat();p.color=accent;c.drawLine(x,mid,x,y,p)
        p.style=Paint.Style.FILL;p.color=0xffff9c25.toInt();p.alpha=38;c.drawCircle(x,y,t.dp(8).toFloat(),p);p.alpha=255
        p.shader=RadialGradient(x,y,t.dp(5).toFloat(),intArrayOf(0xffffd17a.toInt(),0xffff8a18.toInt()),null,Shader.TileMode.CLAMP)
        c.drawCircle(x,y,t.dp(5).toFloat(),p);p.shader=null
        p.style=Paint.Style.STROKE;p.color=0xffffd17a.toInt();p.strokeWidth=t.dp(1).toFloat();c.drawCircle(x,y,t.dp(5).toFloat(),p)
        p.style=Paint.Style.FILL;p.textAlign=Paint.Align.LEFT
        fun textValue(v:Int)=if(spring){val n=(v/100f*rateLimit).roundToInt();(if(n>0)"+" else "")+n+"°/с"}else (if(v>0)"+" else "")+v+"%"
        val tx=x+t.dp(8)
        val font=t.dp(8).toFloat()
        val room=(right-tx-t.dp(2)).coerceAtLeast(1f)
        fun number(v:Int,at:Float,color:Int){
            val label=textValue(v);p.textSize=font;p.textSize*=min(1f,room/p.measureText(label).coerceAtLeast(1f));p.color=color
            c.drawText(label,tx,at+t.dp(3),p)
        }
        // Keep intermediate labels readable on short screens and away from the live value.
        val stride=if((bottom-top)/divisions>=t.dp(10))1 else 2
        for(i in 0..divisions){
            val tick=top+(bottom-top)*i/divisions
            val v=(100f-200f*i/divisions).roundToInt()
            val endpoint=i==0||i==divisions
            if((endpoint||i%stride==0||v==0)&&abs(tick-y)>=t.dp(10))
                number(v,tick,if(endpoint||v==0)t.orange else t.muted)
        }
        number(command,y,t.orange)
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
            MotionEvent.ACTION_DOWN->{pointer=e.getPointerId(0);manual();parent?.requestDisallowInterceptTouchEvent(true);update(e.y)}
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
