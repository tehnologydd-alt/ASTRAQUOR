package com.astraquor.game.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View
import com.astraquor.game.model.TurretType
import com.astraquor.game.render.SpaceScene
import com.badlogic.gdx.Gdx
import kotlin.math.*

/** Interactive viewport captured from the same GL scene as the live player. */
class ArkonHangarPreview(t:Theme,private val scene:SpaceScene,private val loadout:()->List<TurretType?>):View(t.c){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val rect=Rect()
    private var bitmap:Bitmap?=null
    private var pending=false
    private var dirty=true
    private var failed=false
    private var generation=0
    private var yaw=-1.05f
    private val basePitch=35f*PI.toFloat()/180f
    private val tiltLimit=50f*PI.toFloat()/180f
    private var pitch=basePitch
    private var zoom=1f
    private var pinching=false
    private var span=0f
    private fun fingerSpan(e:MotionEvent)=hypot(e.getX(0)-e.getX(1),e.getY(0)-e.getY(1))
    private var lastX=0f
    private var lastY=0f
    init{isClickable=true;contentDescription="АРКОН-М7. Вращение трёхмерной модели касанием."}
    private fun requestFrame(){
        if(!isAttachedToWindow||pending||!dirty||width<2||height<2)return
        val app=Gdx.app?:return
        val ratio=min(1f,min(1440f/width,900f/height))
        val w=(width*ratio).roundToInt().coerceAtLeast(2)
        val h=(height*ratio).roundToInt().coerceAtLeast(2)
        val y=yaw;val p=pitch;val z=zoom;val weapons=loadout().toList();val token=generation
        pending=true;dirty=false
        app.postRunnable{
            val image=try{scene.captureHangar(y,p,w,h,weapons,z)}
            catch(e:RuntimeException){Gdx.app.error("ARKON","Hangar frame failed",e);null}
            post{
                if(token!=generation||!isAttachedToWindow){image?.recycle();return@post}
                pending=false;failed=image==null
                if(image!=null){bitmap?.recycle();bitmap=image}
                invalidate()
                if(dirty)requestFrame()
            }
        }
    }
    override fun onAttachedToWindow(){super.onAttachedToWindow();dirty=true;post{requestFrame()}}
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){super.onSizeChanged(w,h,oldw,oldh);dirty=true;requestFrame()}
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas)
        canvas.drawColor(0xff071421.toInt())
        val b=bitmap
        if(b!=null){rect.set(0,0,width,height);canvas.drawBitmap(b,null,rect,paint)}
        else{
            paint.color=0xff9fb7ca.toInt();paint.textAlign=Paint.Align.CENTER;paint.textSize=14f*resources.displayMetrics.scaledDensity
            canvas.drawText(if(failed)"Не удалось отобразить модель" else "Загрузка 3D-модели",width*.5f,height*.5f,paint)
        }
        requestFrame()
    }
    override fun onDetachedFromWindow(){
        generation++;pending=false;bitmap?.recycle();bitmap=null;dirty=true
        super.onDetachedFromWindow()
    }
    override fun onTouchEvent(e:MotionEvent):Boolean{
        when(e.actionMasked){
            MotionEvent.ACTION_DOWN->{pinching=false;span=0f;lastX=e.x;lastY=e.y;parent.requestDisallowInterceptTouchEvent(true);return true}
            MotionEvent.ACTION_POINTER_DOWN->{pinching=true;if(e.pointerCount>=2)span=fingerSpan(e);return true}
            MotionEvent.ACTION_MOVE->{
                if(e.pointerCount>=2){
                    val next=fingerSpan(e)
                    if(span>1f&&next>1f)zoom=(zoom*next/span).coerceIn(.60f,2.2f)
                    span=next;pinching=true
                }else if(!pinching){
                    yaw=(yaw+(e.x-lastX)*.012f)%(2f*PI.toFloat())
                    pitch=(pitch+(e.y-lastY)*.012f).coerceIn(basePitch-tiltLimit,basePitch+tiltLimit)
                }
                lastX=e.x;lastY=e.y;dirty=true;requestFrame();return true
            }
            MotionEvent.ACTION_POINTER_UP->{span=0f;return true}
            MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{parent.requestDisallowInterceptTouchEvent(false);if(!pinching&&e.actionMasked==MotionEvent.ACTION_UP)performClick();pinching=false;return true}
        }
        return true
    }
    override fun performClick():Boolean{super.performClick();return true}
}
