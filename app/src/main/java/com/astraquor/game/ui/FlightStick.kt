package com.astraquor.game.ui
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import kotlin.math.*

/** Spring-return local yaw/pitch stick. A second finger can set thrust. */
class FlightStick(private val t:Theme,private val change:(Float,Float)->Unit):View(t.c){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private var sx=0f;private var sy=0f;private var pointer=-1
    init{contentDescription="Джойстик: курс и тангаж";isClickable=true}
    private fun centerX()=width/2f
    private fun radius()=min(width*.44f,height*.44f).coerceAtLeast(1f)
    override fun onDraw(c:Canvas){
        val x=centerX();val y=height/2f;val r=radius()
        p.style=Paint.Style.FILL;p.shader=RadialGradient(x,y,r,intArrayOf(0xff0e2635.toInt(),0xf807101a.toInt()),null,Shader.TileMode.CLAMP);c.drawCircle(x,y,r,p);p.shader=null
        p.style=Paint.Style.STROKE;p.strokeWidth=t.dp(1).toFloat();p.color=t.orange;c.drawCircle(x,y,r*.99f,p)
        p.style=Paint.Style.STROKE;p.strokeWidth=t.dp(1).toFloat();p.color=0xff32667d.toInt()
        c.drawCircle(x,y,r,p);c.drawCircle(x,y,r*.67f,p)
        c.drawLine(x-r,y,x+r,y,p);c.drawLine(x,y-r,x,y+r,p)
        val dx=x+sx*r*.72f;val dy=y-sy*r*.72f
        p.style=Paint.Style.FILL;p.shader=RadialGradient(dx,dy,r*.29f,intArrayOf(0xff467e9f.toInt(),0xff102b40.toInt()),null,Shader.TileMode.CLAMP)
        c.drawCircle(dx,dy,r*.29f,p);p.shader=null
        p.style=Paint.Style.STROKE;p.color=t.cyan;p.strokeWidth=t.dp(2).toFloat();c.drawCircle(dx,dy,r*.29f,p)
        p.style=Paint.Style.FILL;p.textAlign=Paint.Align.CENTER;p.textSize=t.dp(8).toFloat();p.color=t.cyan
        c.drawText("▲",x,y-r*.78f,p)
        c.drawText("▼",x,y+r*.87f,p)
        c.drawText("◀",x-r*.82f,y+t.dp(3),p)
        c.drawText("▶",x+r*.82f,y+t.dp(3),p)
    }
    private fun update(x:Float,y:Float){
        val r=radius()*.72f
        var a=(x-centerX())/r;var b=(height/2f-y)/r
        val l=sqrt(a*a+b*b);if(l>1f){a/=l;b/=l}
        sx=if(abs(a)<.06f)0f else a;sy=if(abs(b)<.06f)0f else b
        change(sx,sy);invalidate()
    }
    fun cancelInput(){release()}
    private fun release(){pointer=-1;sx=0f;sy=0f;change(0f,0f);invalidate();parent?.requestDisallowInterceptTouchEvent(false)}
    override fun onTouchEvent(e:MotionEvent):Boolean{
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{if(hypot(e.x-centerX(),e.y-height/2f)>radius()+t.dp(4))return false;pointer=e.getPointerId(0);parent?.requestDisallowInterceptTouchEvent(true);update(e.x,e.y)}
            MotionEvent.ACTION_MOVE->{val i=e.findPointerIndex(pointer);if(i>=0)update(e.getX(i),e.getY(i))}
            MotionEvent.ACTION_POINTER_UP->{if(e.getPointerId(e.actionIndex)==pointer)release()}
            MotionEvent.ACTION_UP->{release();performClick()}
            MotionEvent.ACTION_CANCEL->release()
        };return true
    }
    override fun onDetachedFromWindow(){release();super.onDetachedFromWindow()}
    override fun performClick():Boolean{super.performClick();return true}
}
