package com.astraquor.game.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import com.astraquor.game.model.GalaxyCatalog
import com.astraquor.game.model.GalaxyOwner
import com.astraquor.game.model.GalaxySystem
import kotlin.math.*

/** One canvas for 100 systems. Touch to inspect, pinch to zoom, drag to pan. */
class SectorMap(private val t:Theme,private var selected:String,private val current:()->String,
    private val owner:(String)->GalaxyOwner,private val jumpRange:Int=1,
    private val visible:Set<String>?=null,private val charted:(String)->Boolean={true},private val select:(String)->Unit):View(t.c){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val systems=GalaxyCatalog.systems
    private fun isVisible(s:GalaxySystem)=visible==null||s.name in visible
    private val badges=GalaxyOwner.values().associateWith{galaxyOwnerBadge(it)}
    private var zoom=1f
    private var offX=0f;private var offY=0f
    private var lastX=0f;private var lastY=0f
    private var startX=0f;private var startY=0f
    private var moved=false
    private var pinched=false
    private val scaleDetector=ScaleGestureDetector(t.c,object:ScaleGestureDetector.SimpleOnScaleGestureListener(){
        override fun onScale(detector:ScaleGestureDetector):Boolean{
            val old=zoom
            zoom=(zoom*detector.scaleFactor).coerceIn(1f,5f)
            val ratio=zoom/old
            offX=detector.focusX-width*.5f-(detector.focusX-width*.5f-offX)*ratio
            offY=detector.focusY-height*.5f-(detector.focusY-height*.5f-offY)*ratio
            constrain();invalidate();return true
        }
    })
    private fun mapSize()=min(width,height).coerceAtLeast(1)*.91f*zoom
    private fun px(s:GalaxySystem)=width*.5f+(s.x.toFloat()-.5f)*mapSize()+offX
    private fun py(s:GalaxySystem)=height*.5f+(s.y.toFloat()-.5f)*mapSize()+offY
    private fun constrain(){
        val max=(mapSize()*.5f+max(width,height)*.15f)
        offX=offX.coerceIn(-max,max);offY=offY.coerceIn(-max,max)
        if(zoom<=1.0001f){offX=0f;offY=0f}
    }
    fun build():View {background=t.activePanel(0xff071724.toInt(),t.cyan);isClickable=true;return this}
    fun reset(){zoom=1f;offX=0f;offY=0f;invalidate()}
    fun scaleBy(factor:Float){zoom=(zoom*factor).coerceIn(1f,5f);constrain();invalidate()}
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas)
        paint.style=Paint.Style.STROKE;paint.strokeWidth=1f;paint.color=0xff173244.toInt()
        for(i in 0..10){
            val p=(i/10f-.5f)*mapSize()
            val x=width*.5f+p+offX;val y=height*.5f+p+offY
            canvas.drawLine(x,0f,x,height.toFloat(),paint);canvas.drawLine(0f,y,width.toFloat(),y,paint)
        }
        val now=current();val available=GalaxyCatalog.reachable(now,jumpRange).filter{isVisible(it)}.map{it.id}.toSet()
        val origin=GalaxyCatalog.get(now).id
        val route=GalaxyCatalog.route(now,selected).map{it.id}
        val path=route.zipWithNext().map{minOf(it.first,it.second) to maxOf(it.first,it.second)}.toSet()
        for(link in GalaxyCatalog.links){
            if(!isVisible(systems[link.a])||!isVisible(systems[link.b])||(!charted(systems[link.a].name)&&!charted(systems[link.b].name)))continue
            val active=link.a==origin||link.b==origin
            val marked=(link.a to link.b) in path
            paint.color=if(marked)t.gold else if(active)t.shield else 0x554b6d82
            paint.strokeWidth=if(marked)t.dp(2).toFloat() else if(active)t.dp(2).toFloat() else 1f
            canvas.drawLine(px(systems[link.a]),py(systems[link.a]),px(systems[link.b]),py(systems[link.b]),paint)
        }
        val r=t.dp(3).toFloat().coerceAtMost(mapSize()/32f)
        for(s in systems){
            if(!isVisible(s))continue
            val x=px(s);val y=py(s)
            if(x<0||y<0||x>width||y>height)continue
            val known=charted(s.name)
            val faction=if(known)owner(s.name) else GalaxyOwner.NEUTRAL
            val highlighted=s.id==origin||s.name==selected
            val markerRadius=if(highlighted)r*1.55f else r
            if(!known){
                paint.style=Paint.Style.FILL;paint.color=0xffa6b2bc.toInt();canvas.drawCircle(x,y,markerRadius,paint)
            }else if(zoom>=1.6f||highlighted){
                val size=(markerRadius*2.4f).toInt().coerceAtLeast(2)
                val badge=badges.getValue(faction)
                badge.setBounds((x-size/2f).toInt(),(y-size/2f).toInt(),(x+size/2f).toInt(),(y+size/2f).toInt())
                badge.draw(canvas)
            }else{
                paint.style=Paint.Style.FILL;paint.color=faction.colour
                canvas.drawCircle(x,y,markerRadius,paint)
            }
            if(s.id in available||s.id==origin||s.name==selected){
                paint.style=Paint.Style.STROKE;paint.strokeWidth=t.dp(1).toFloat()
                paint.color=if(s.name==selected)t.gold else if(s.id==origin)0xff49e2a4.toInt() else t.shield
                canvas.drawCircle(x,y,r*(if(s.name==selected||s.id==origin)2.2f else 1.65f),paint)
            }
            if(zoom>=2.25f||s.id==origin||s.name==selected){
                paint.style=Paint.Style.FILL;paint.textSize=t.dp(9).toFloat();paint.color=if(s.name==selected)t.gold else t.white
                canvas.drawText(s.name,x+r*2f,y-r*1.2f,paint)
            }
        }
        paint.style=Paint.Style.FILL;paint.color=t.muted;paint.textSize=t.dp(10).toFloat()
        canvas.drawText((visible?.size?.let{"Обнаружено: "+it}?: "100 систем")+" · "+available.size+" в дальности",t.dp(7).toFloat(),t.dp(15).toFloat(),paint)
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        scaleDetector.onTouchEvent(e)
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{startX=e.x;startY=e.y;lastX=e.x;lastY=e.y;moved=false;pinched=false;parent.requestDisallowInterceptTouchEvent(true)}
            MotionEvent.ACTION_POINTER_DOWN->{pinched=true;moved=true}
            MotionEvent.ACTION_MOVE->{
                if(!pinched&&e.pointerCount==1&&!scaleDetector.isInProgress){
                    if(hypot(e.x-startX,e.y-startY)>t.dp(5))moved=true
                    if(moved){offX+=e.x-lastX;offY+=e.y-lastY;constrain();invalidate()}
                }
                lastX=e.x;lastY=e.y
            }
            MotionEvent.ACTION_UP->{
                if(!moved&&!pinched){
                    val nearest=systems.filter{isVisible(it)}.minByOrNull{hypot(px(it)-e.x,py(it)-e.y)}
                    if(nearest!=null&&hypot(px(nearest)-e.x,py(nearest)-e.y)<=max(t.dp(13).toFloat(),mapSize()/25f)){
                        selected=nearest.name;invalidate();select(nearest.name);performClick()
                    }
                }
                parent.requestDisallowInterceptTouchEvent(false)
            }
            MotionEvent.ACTION_CANCEL->parent.requestDisallowInterceptTouchEvent(false)
        }
        return true
    }
    override fun performClick():Boolean{super.performClick();return true}
}
