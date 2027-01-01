package com.astraquor.game.ui

import android.graphics.*
import android.view.View
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import com.astraquor.game.model.*
import kotlin.math.*

/** Real discovered sector coordinates, independent viewport zoom and focus. */
class ResourceSurveyMap(t:Theme,private var pose:FlightMotion.Pose,private var contacts:List<ResourceContact>,
    private var selected:Int?,private val choose:(Int?)->Unit):View(t.c){
    private var scouts=emptyList<ScoutTrack>()
    var tacticalProvider:(()->List<TacticalTrack>)?=null
    var scoutProvider:(()->List<ScoutTrack>)?=null
    var resourceProvider:(()->List<ResourceContact>)?=null
    var scanRangeProvider:(()->Double)?=null
    var poseProvider:(()->FlightMotion.Pose)?=null
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val points=mutableListOf<Triple<Int,Float,Float>>()
    private val density=resources.displayMetrics.density
    private var manualRange:Double?=null
    var sectorFocus=true
        private set
    private var candidate:Int?=null
    private val levels=doubleArrayOf(1000.0,2500.0,5000.0,10000.0,25000.0,50000.0,100000.0,250000.0,500000.0,1000000.0)
    private fun autoRange():Double{
        val x=if(sectorFocus)0.0 else pose.x
        val z=if(sectorFocus)0.0 else pose.z
        return maxOf(1000.0,hypot(pose.x-x,pose.z-z)+(scanRangeProvider?.invoke()?:0.0),contacts.maxOfOrNull{hypot(it.deposit.x-x,it.deposit.z-z)}?:1000.0,scouts.maxOfOrNull{hypot(it.position.x-x,it.position.z-z)+ScoutRecon.RANGE_METRES}?:1000.0)*1.12
    }
    private fun range():Double=manualRange?:autoRange().coerceAtLeast(if(sectorFocus)25000.0 else 1000.0)
    fun zoom(inward:Boolean){
        val current=range()
        manualRange=if(inward)levels.lastOrNull{it<current*.98}?:levels.first()
        else levels.firstOrNull{it>current*1.02}?:maxOf(current,levels.last())
        invalidate()
    }
    fun toggleFocus(){sectorFocus=!sectorFocus;resetZoom()}
    fun resetZoom(){manualRange=null;invalidate()}
    fun scaleText()=if(range()<1000)range().toInt().toString()+" м" else (range()/1000).roundToInt().toString()+" км"
    fun preview(id:Int?){candidate=id;invalidate()}
    fun update(pose:FlightMotion.Pose,contacts:List<ResourceContact>,selected:Int?,scouts:List<ScoutTrack> = emptyList()){
        this.pose=pose;this.contacts=contacts;this.selected=selected;this.scouts=scouts;invalidate()
    }
    init{contentDescription="Карта обнаруженных месторождений сектора";isClickable=true}
    override fun onDraw(c:Canvas){
        scoutProvider?.let{scouts=it()};resourceProvider?.let{contacts=it()};poseProvider?.let{pose=it()}
        if(scoutProvider!=null)postInvalidateDelayed(250)
        super.onDraw(c);val w=width.toFloat();val h=height.toFloat()
        if(w<=0||h<=0)return
        val cx=w/2;val cy=h/2;val radius=min(w,h)*.43f
        val extent=range()
        val ox=if(sectorFocus)0.0 else pose.x
        val oz=if(sectorFocus)0.0 else pose.z
        fun x(v:Double)=cx+((v-ox)/extent*radius).toFloat()
        fun y(v:Double)=cy-((v-oz)/extent*radius).toFloat()
        fun color(v:Int){p.style=Paint.Style.FILL;p.color=v}
        fun clampPoint(px:Float,py:Float):Pair<Float,Float>{
            val dx=px-cx;val dy=py-cy;val k=min(1f,radius/hypot(dx,dy).coerceAtLeast(1f))
            return cx+dx*k to cy+dy*k
        }
        color(0xff07121b.toInt());c.drawRoundRect(RectF(0f,0f,w,h),5*density,5*density,p)
        p.style=Paint.Style.STROKE;p.strokeWidth=.7f*density;p.color=0xff236d7b.toInt()
        for(i in 1..4)c.drawCircle(cx,cy,radius*i/4,p)
        c.drawLine(cx-radius,cy,cx+radius,cy,p);c.drawLine(cx,cy-radius,cx,cy+radius,p)
        p.color=0xff36bac7.toInt();p.strokeWidth=density
        c.drawCircle(cx,cy,radius,p)
        for(k in 0 until 72){
            val a=k*2*PI.toFloat()/72
            val inner=radius-(if(k%6==0)5 else 2)*density
            c.drawLine(cx+cos(a)*inner,cy+sin(a)*inner,cx+cos(a)*radius,cy+sin(a)*radius,p)
        }
        val shipX=x(pose.x);val shipY=y(pose.z)
        val (px,py)=clampPoint(shipX,shipY)
        scanRangeProvider?.invoke()?.takeIf{it.isFinite()&&it>0}?.let{scanRange->
            c.save();c.clipPath(Path().apply{addCircle(cx,cy,radius,Path.Direction.CW)})
            p.style=Paint.Style.STROKE;p.strokeWidth=1.1f*density;p.color=0xff479bdc.toInt()
            p.pathEffect=DashPathEffect(floatArrayOf(5*density,3*density),0f)
            c.drawCircle(shipX,shipY,(scanRange/extent*radius).toFloat(),p)
            p.pathEffect=null;c.restore()
        }
        val route=contacts.firstOrNull{it.deposit.id==selected}
        route?.let{
            val (dx,dy)=clampPoint(x(it.deposit.x),y(it.deposit.z))
            p.style=Paint.Style.STROKE;p.color=0xffff9c25.toInt();p.strokeWidth=1.2f*density
            p.pathEffect=DashPathEffect(floatArrayOf(4*density,3*density),0f)
            c.drawLine(px,py,dx,dy,p);p.pathEffect=null
        }
        // Passive contacts are a separate overlay; resource taps still select only deposits.
        for(track in tacticalProvider?.invoke().orEmpty()){
            val tx=x(track.position.x);val ty=y(track.position.z)
            if(hypot(tx-cx,ty-cy)>radius)continue
            val r=4.2f*density*TacticalGlyph.sizeFactor(track.symbol)
            TacticalGlyph.draw(c,p,track.symbol,tx,ty,r,TacticalGlyph.colour(track.relation),track.heading)
            if(track.selected){p.style=Paint.Style.STROKE;p.strokeWidth=density;p.color=0xffffa733.toInt();c.drawCircle(tx,ty,r+2*density,p)}
        }
        points.clear()
        val occupied=mutableListOf<RectF>()
        // Prioritize selected/previewed labels, never draw overlapping label text.
        val ordered=contacts.sortedByDescending{if(it.deposit.id==candidate)3 else if(it.deposit.id==selected)2 else if(it.useful>0)1 else 0}
        ordered.forEach{contact->
            val d=contact.deposit;val dx=x(d.x);val dy=y(d.z)
            val outside=hypot(dx-cx,dy-cy)>radius
            if(outside)return@forEach
            points.add(Triple(d.id,dx,dy))
            val active=d.id==selected;val previewed=d.id==candidate
            val dot=if(d.depleted)0xff50606a.toInt() else if(active||previewed||contact.useful>0)0xffffa733.toInt() else 0xff36d2c6.toInt()
            color(dot)
            val r=if(active||previewed)4.8f*density else 3.4f*density
            val symbol=Path().apply{moveTo(dx,dy-r);lineTo(dx+r,dy);lineTo(dx,dy+r);lineTo(dx-r,dy);close()}
            c.drawPath(symbol,p)
            if(active||previewed){p.style=Paint.Style.STROKE;p.strokeWidth=density;p.color=dot;c.drawCircle(dx,dy,6*density,p)}
            p.style=Paint.Style.FILL;p.textSize=8*density;p.color=dot
            val label=d.name
            val tw=p.measureText(label)
            val positions=listOf(dx+5*density to dy-3*density,dx-tw-5*density to dy-3*density,dx+5*density to dy+10*density)
            val pos=positions.firstOrNull{(lx,ly)->
                val rect=RectF(lx-2*density,ly-9*density,lx+tw+2*density,ly+2*density)
                rect.left>=2*density&&rect.right<=w-2*density&&rect.top>=0&&rect.bottom<=h-12*density&&occupied.none{RectF.intersects(it,rect)}
            }
            if(pos!=null){val (lx,ly)=pos;c.drawText(label,lx,ly,p);occupied.add(RectF(lx-2*density,ly-9*density,lx+tw+2*density,ly+2*density))}
        }
        // Off-scale target and ship remain visible as edge markers; no invented contacts.
        val off=route?.deposit
        if(off!=null&&hypot(x(off.x)-cx,y(off.z)-cy)>radius){
            val (dx,dy)=clampPoint(x(off.x),y(off.z));p.style=Paint.Style.STROKE;p.strokeWidth=density;p.color=0xffffa733.toInt();c.drawCircle(dx,dy,5*density,p)
        }
        for(scout in scouts){
            val sx=x(scout.position.x);val sy=y(scout.position.z)
            val (dx,dy)=clampPoint(sx,sy)
            if(hypot(sx-cx,sy-cy)<=radius){
                c.save();val clip=Path().apply{addCircle(cx,cy,radius,Path.Direction.CW)};c.clipPath(clip)
                p.style=Paint.Style.STROKE;p.strokeWidth=.8f*density;p.color=0x8848e4a0.toInt()
                c.drawCircle(dx,dy,(ScoutRecon.RANGE_METRES/extent*radius).toFloat(),p);c.restore()
            }
            color(0xff48e4a0.toInt())
            TacticalGlyph.draw(c,p,TacticalSymbol.SCOUT,dx,dy,5*density,0xff48e4a0.toInt(),Math.toDegrees(atan2(scout.direction.x,scout.direction.z)).toFloat())
            p.textSize=8*density;c.drawText("Р-"+(scout.id+1),dx+5*density,dy-3*density,p)
        }
        color(0xff55e3fa.toInt())
        val angle=TacticalSectorMap.courseAngle(TacticalSectorMap.playerBow(pose),fallback=TacticalSectorMap.compassBow(pose.heading.toDouble()))
        TacticalGlyph.draw(c,p,TacticalSymbol.PLAYER,px,py,6*density,0xff55e3fa.toInt(),angle)
        p.textSize=8*density;p.textAlign=Paint.Align.LEFT;p.color=0xffa3beca.toInt()
        c.drawText(scaleText()+" · "+if(sectorFocus)"Сектор" else "М7",5*density,h-4*density,p)
    }
    override fun performClick():Boolean{super.performClick();return true}
    private var downX=0f;private var downY=0f
    private var scaledGesture=false
    private val scaleDetector=ScaleGestureDetector(context,object:ScaleGestureDetector.SimpleOnScaleGestureListener(){
        override fun onScale(detector:ScaleGestureDetector):Boolean{
            manualRange=(range()/detector.scaleFactor.toDouble()).coerceIn(1000.0,maxOf(levels.last(),autoRange()*2))
            scaledGesture=true;invalidate();return true
        }
    })
    override fun onTouchEvent(event:MotionEvent):Boolean{
        scaleDetector.onTouchEvent(event)
        when(event.actionMasked){
            MotionEvent.ACTION_DOWN->{scaledGesture=false;downX=event.x;downY=event.y;parent?.requestDisallowInterceptTouchEvent(true);return true}
            MotionEvent.ACTION_POINTER_DOWN->{scaledGesture=true;return true}
            MotionEvent.ACTION_UP->{
                parent?.requestDisallowInterceptTouchEvent(false)
                if(scaledGesture||hypot(event.x-downX,event.y-downY)>10*density)return true
                performClick()
                val point=points.minByOrNull{hypot(it.second-event.x,it.third-event.y)}
                val hit=point?.takeIf{hypot(it.second-event.x,it.third-event.y)<15*density}?.first
                choose(if(hit==candidate||hit==selected)null else hit)
                return true
            }
            MotionEvent.ACTION_CANCEL->{parent?.requestDisallowInterceptTouchEvent(false);return true}
            else->return true
        }
    }
}
