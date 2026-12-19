package com.astraquor.game.ui
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import com.astraquor.game.model.FlightStickInput
import kotlin.math.*

/** Spring-return stick: cardinal pitch/yaw and diagonal bank. Independent thrust pointer. */
class FlightStick(private val t:Theme,private val manual:()->Unit={},private val change:(FlightStickInput.Command)->Unit):View(t.c){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private var sx=0f;private var sy=0f;private var pointer=-1
    init{contentDescription="Джойстик: вверх и вниз — тангаж, влево и вправо — курс, диагонали К — крен";isClickable=true}
    private fun centerX()=width/2f
    private fun radius()=min(width*.44f,height*.44f).coerceAtLeast(1f)
    override fun onDraw(c:Canvas){
        val x=centerX();val y=height/2f;val r=radius()
        val gold=0xffff9c25.toInt()
        p.style=Paint.Style.FILL;p.shader=RadialGradient(x,y,r,intArrayOf(0xff0b1b25.toInt(),0xff03090e.toInt()),null,Shader.TileMode.CLAMP)
        c.drawCircle(x,y,r,p);p.shader=null
        p.style=Paint.Style.STROKE
        // Layered optical halo works on hardware Canvas without a software blur layer.
        for(k in 8 downTo 1){p.color=gold;p.alpha=if(k==1)255 else 9+(8-k)*4;p.strokeWidth=t.dp(k).coerceAtLeast(1).toFloat();c.drawCircle(x,y,r,p)}
        p.alpha=255;p.color=0xff527e91.toInt();p.strokeWidth=t.dp(1).toFloat();c.drawCircle(x,y,r*.86f,p)
        p.color=0xff254451.toInt();c.drawCircle(x,y,r*.52f,p)
        val dx=x+sx*r*.72f;val dy=y-sy*r*.72f
        p.style=Paint.Style.FILL;p.shader=RadialGradient(dx,dy,r*.29f,intArrayOf(0xff527383.toInt(),0xff142632.toInt(),0xff060d12.toInt()),floatArrayOf(0f,.65f,1f),Shader.TileMode.CLAMP)
        c.drawCircle(dx,dy,r*.29f,p);p.shader=null
        p.style=Paint.Style.STROKE;p.color=gold;p.strokeWidth=t.dp(1).toFloat();c.drawCircle(dx,dy,r*.29f,p)
        p.style=Paint.Style.FILL;p.color=gold
        for(k in 0..3){c.save();c.rotate(k*90f,x,y);val arrow=Path().apply{moveTo(x,y-r*.80f);lineTo(x-r*.075f,y-r*.65f);lineTo(x+r*.075f,y-r*.65f);close()};c.drawPath(arrow,p);c.restore()}
        // The four K markers are the bank sectors, not combined yaw/pitch.
        p.textAlign=Paint.Align.CENTER;p.typeface=Typeface.DEFAULT_BOLD;p.textSize=r*.25f
        p.color=0xff73b5d4.toInt()
        for(a in listOf(45f,135f,225f,315f)){
            val angle=a*PI.toFloat()/180f
            val tx=x+sin(angle)*r*.77f;val ty=y-cos(angle)*r*.77f
            c.drawText("К",tx,ty-(p.ascent()+p.descent())/2f,p)
        }
    }
    private fun update(x:Float,y:Float){
        val r=radius()*.72f
        var a=(x-centerX())/r;var b=(height/2f-y)/r
        val l=sqrt(a*a+b*b);if(l>1f){a/=l;b/=l}
        val input=FlightStickInput.command(a,b)
        if(input==FlightStickInput.Command()){sx=0f;sy=0f}else{sx=a;sy=b}
        change(input);invalidate()
    }
    fun cancelInput(){release()}
    private fun release(){pointer=-1;sx=0f;sy=0f;change(FlightStickInput.Command());invalidate();parent?.requestDisallowInterceptTouchEvent(false)}
    override fun onTouchEvent(e:MotionEvent):Boolean{
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{if(hypot(e.x-centerX(),e.y-height/2f)>radius()+t.dp(4))return false;pointer=e.getPointerId(0);manual();parent?.requestDisallowInterceptTouchEvent(true);update(e.x,e.y)}
            MotionEvent.ACTION_MOVE->{val i=e.findPointerIndex(pointer);if(i>=0)update(e.getX(i),e.getY(i))}
            MotionEvent.ACTION_POINTER_UP->{if(e.getPointerId(e.actionIndex)==pointer)release()}
            MotionEvent.ACTION_UP->{release();performClick()}
            MotionEvent.ACTION_CANCEL->release()
        };return true
    }
    override fun onDetachedFromWindow(){release();super.onDetachedFromWindow()}
    override fun performClick():Boolean{super.performClick();return true}
}

