package com.astraquor.game.ui

import android.graphics.*
import android.view.View
import android.view.MotionEvent
import com.astraquor.game.model.*
import kotlin.math.*

/** Top-down local sector survey, using the same coordinates as the flight model. */
class ResourceSurveyMap(t:Theme,private var pose:FlightMotion.Pose,private var contacts:List<ResourceContact>,
    private var selected:Int?,private val choose:(Int)->Unit):View(t.c){
    fun update(pose:FlightMotion.Pose,contacts:List<ResourceContact>,selected:Int?){
        this.pose=pose;this.contacts=contacts;this.selected=selected;invalidate()
    }
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val points=mutableListOf<Triple<Int,Float,Float>>()
    private val density=resources.displayMetrics.density
    init{contentDescription="Карта обнаруженных месторождений сектора";isClickable=true}
    override fun onDraw(c:Canvas){
        super.onDraw(c);val w=width.toFloat();val h=height.toFloat()
        if(w<=0||h<=0)return
        val cx=w/2;val cy=h/2;val radius=min(w,h)*.43f
        val extent=maxOf(25000.0,abs(pose.x),abs(pose.z),contacts.maxOfOrNull{max(abs(it.deposit.x),abs(it.deposit.z))}?:0.0)
        fun x(v:Double)=cx+(v/extent*radius).toFloat()
        fun y(v:Double)=cy-(v/extent*radius).toFloat()
        fun color(v:Int){p.style=Paint.Style.FILL;p.color=v}
        color(0xff081723.toInt());c.drawRoundRect(RectF(0f,0f,w,h),8*density,8*density,p)
        p.style=Paint.Style.STROKE;p.strokeWidth=density;p.color=0xff24465a.toInt()
        for(i in 1..4)c.drawCircle(cx,cy,radius*i/4,p)
        c.drawLine(cx-radius,cy,cx+radius,cy,p);c.drawLine(cx,cy-radius,cx,cy+radius,p)
        val px=x(pose.x);val py=y(pose.z)
        points.clear()
        contacts.forEach{contact->
            val d=contact.deposit;val dx=x(d.x);val dy=y(d.z)
            points.add(Triple(d.id,dx,dy))
            if(d.id==selected){p.style=Paint.Style.STROKE;p.color=0xff4fd7ed.toInt();p.strokeWidth=1.5f*density;c.drawLine(px,py,dx,dy,p);c.drawCircle(dx,dy,10*density,p)}
            color(if(contact.useful>0)0xffffbf60.toInt() else 0xff7594a9.toInt())
            c.drawCircle(dx,dy,4.5f*density,p)
            p.textSize=9*density;c.drawText(d.name,dx+6*density,dy-4*density,p)
        }
        color(0xff55e3fa.toInt())
        val forward=pose.rotation().transform(com.badlogic.gdx.math.Vector3(0f,0f,1f))
        val angle=atan2(forward.x,forward.z)
        c.save();c.translate(px,py);c.rotate(angle*180f/PI.toFloat())
        val path=Path();path.moveTo(0f,-9*density);path.lineTo(6*density,7*density);path.lineTo(0f,4*density);path.lineTo(-6*density,7*density);path.close()
        c.drawPath(path,p);c.restore()
        p.textSize=10*density;c.drawText("М7",px+8*density,py+11*density,p)
        p.color=0xff8199aa.toInt();c.drawText("± "+(extent/1000).toInt()+" км",8*density,h-8*density,p)
    }
    override fun performClick():Boolean{super.performClick();return true}
    override fun onTouchEvent(event:MotionEvent):Boolean{
        if(event.action==MotionEvent.ACTION_UP){
            performClick()
            val point=points.minByOrNull{hypot(it.second-event.x,it.third-event.y)}
            if(point!=null&&hypot(point.second-event.x,point.third-event.y)<24*density)choose(point.first)
            return true
        }
        return event.action==MotionEvent.ACTION_DOWN||event.action==MotionEvent.ACTION_MOVE
    }
}
