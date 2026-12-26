package com.astraquor.game.ui

import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import com.astraquor.game.model.FighterWing
import com.astraquor.game.model.MiningFleet
import com.astraquor.game.model.ScoutDrone
import com.astraquor.game.render.DeckGallery
import com.astraquor.game.render.FleetTrialPath

class DeckGalleryView(private val t:Theme,private val gallery:DeckGallery,exit:()->Unit,showBays:()->Unit,showSorties:()->Unit):LinearLayout(t.c){
    private val craftButtons=mutableListOf<Button>()
    private val name=t.text("",13f,t.orange,true)
    private val details=t.text("",11f,t.white).apply{maxLines=2}
    private val note=t.text("",11f,t.muted).apply{gravity=Gravity.CENTER;maxLines=2}
    private val test=t.button("Тест"){gallery.toggleTest();refresh()}
    private val pause=t.button("Пауза"){gallery.togglePause();refresh()}
    private val minus=t.button("−"){gallery.zoomBy(.85f)}
    private val plus=t.button("+"){gallery.zoomBy(1.15f)}
    private val reset=t.button("Сброс"){gallery.reset();refresh()}
    private val tick=object:Runnable{override fun run(){refresh();postDelayed(this,120)}}
    init{
        orientation=VERTICAL
        setPadding(t.dp(6),t.dp(4),t.dp(6),t.dp(4))
        val header=t.row().apply{background=menuSurface(t)}
        header.addView(t.text("ASTRAQUOR / ПАЛУБНАЯ ГРУППА М7",13f,t.orange,true),LayoutParams(0,-2,1f))
        header.addView(t.button("Вылеты",showSorties),LayoutParams(t.dp(75),t.dp(28)))
        header.addView(t.button("Отсеки",showBays),LayoutParams(t.dp(80),t.dp(28)))
        header.addView(t.button("‹ Назад",exit),LayoutParams(t.dp(78),t.dp(28)))
        addView(header)
        val work=t.row()
        val rail=t.column().apply{background=menuSurface(t);setPadding(t.dp(3),t.dp(3),t.dp(3),t.dp(3))}
        for(c in DeckGallery.Craft.values()){
            val button=tabletButton(t,c.label+(if(c.ready)"" else "\nВ разработке")){gallery.select(c);refresh()}.apply{textSize=10f;maxLines=2}
            CraftIcons.get(CraftIcons.item(c))?.let{bitmap->
                val icon=android.graphics.drawable.BitmapDrawable(resources,bitmap)
                icon.setBounds(0,0,t.dp(32),t.dp(32));button.setCompoundDrawables(icon,null,null,null);button.compoundDrawablePadding=t.dp(2)
            }
            craftButtons.add(button)
            rail.addView(button,LayoutParams(-1,0,1f).apply{bottomMargin=t.dp(2)})
        }
        work.addView(rail,LayoutParams(t.dp(if(t.c.resources.configuration.screenWidthDp<700)112 else 145),-1))
        val viewport=object:View(t.c){
            private var x=0f;private var y=0f
            private val pinch=ScaleGestureDetector(context,object:ScaleGestureDetector.SimpleOnScaleGestureListener(){
                override fun onScale(detector:ScaleGestureDetector):Boolean{gallery.zoomBy(detector.scaleFactor);return true}
            })
            override fun onTouchEvent(e:MotionEvent):Boolean{
                pinch.onTouchEvent(e)
                when(e.actionMasked){
                    MotionEvent.ACTION_DOWN->{x=e.x;y=e.y;parent.requestDisallowInterceptTouchEvent(true)}
                    MotionEvent.ACTION_MOVE->{if(e.pointerCount==1&&!pinch.isInProgress)gallery.rotate((e.x-x)*.012f,(e.y-y)*.012f);x=e.x;y=e.y}
                    MotionEvent.ACTION_POINTER_UP->{val i=if(e.actionIndex==0)1 else 0;x=e.getX(i);y=e.getY(i)}
                    MotionEvent.ACTION_UP,MotionEvent.ACTION_CANCEL->{parent.requestDisallowInterceptTouchEvent(false);performClick()}
                }
                return true
            }
            override fun performClick():Boolean{super.performClick();return true}
        }.apply{contentDescription="3D-модель: вращение пальцем, масштаб двумя пальцами";isClickable=true}
        val center=t.column()
        center.addView(viewport,LayoutParams(-1,0,1f))
        center.addView(note,LayoutParams(-1,t.dp(25)))
        work.addView(center,LayoutParams(0,-1,1f))
        addView(work,LayoutParams(-1,0,1f))
        val footer=t.column().apply{background=menuSurface(t);setPadding(t.dp(4),t.dp(1),t.dp(4),t.dp(1))}
        footer.addView(name)
        footer.addView(details)
        val controls=t.row()
        for(b in listOf(minus,plus,reset,test,pause))controls.addView(b,LayoutParams(0,t.dp(27),1f).apply{setMargins(t.dp(1),0,t.dp(1),0)})
        footer.addView(controls)
        addView(footer)
        refresh()
    }
    private fun refresh(){
        val f=gallery.snapshot()?:return
        val c=f.craft
        for((i,b) in craftButtons.withIndex()){val selected=i==c.ordinal;if(b.isSelected!=selected){b.isSelected=selected;b.background=menuSurface(t,selected)}}
        name.text=c.label
        details.text=when(c){
            DeckGallery.Craft.MINER->"На борту: "+MiningFleet.COUNT+" · Груз: "+MiningFleet.CAPACITY+" т/дрон · Скорость: "+MiningFleet.SPEED.toInt()+" м/с"
            DeckGallery.Craft.SCOUT->"На борту: 1 · Скорость: "+ScoutDrone.SPEED.toInt()+" м/с · Скан: "+ScoutDrone.SCAN_SECONDS.toInt()+" с · Запуск: "+ScoutDrone.COST+" Э"
            DeckGallery.Craft.LIGHT->FighterWing.Kind.LIGHT.let{"13 м · ${it.speed.toInt()} м/с · Корпус ${it.maxHull} · Кинетика"}
            DeckGallery.Craft.HEAVY->FighterWing.Kind.HEAVY.let{"25 м · ${it.speed.toInt()} м/с · Корпус ${it.maxHull} · Лазеры + ${FighterWing.HEAVY_MISSILES} ракеты"}
            DeckGallery.Craft.REPAIR->"М7 · 5,6 м · 90 м/с · ремонт за бронепластины · без энергии"
        }
        note.text=if(!c.ready)"Ожидает разработки" else if(f.testing){
            if(f.seconds>=FleetTrialPath.DURATION)"Демонстрация завершена" else FleetTrialPath.sample(f.seconds).phase+" · "+f.seconds.toInt()+"/25 с"
        }else "Вращение пальцем · масштаб двумя пальцами"
        test.text=if(f.testing)"Осмотр" else "▶ Тест"
        pause.text=if(f.seconds>=FleetTrialPath.DURATION)"Повтор" else if(f.paused)"Продолжить" else "Пауза"
        test.isEnabled=c.ready;pause.isEnabled=c.ready&&f.testing
        minus.isEnabled=c.ready;plus.isEnabled=c.ready;reset.isEnabled=c.ready
    }
    override fun onAttachedToWindow(){super.onAttachedToWindow();removeCallbacks(tick);post(tick)}
    override fun onDetachedFromWindow(){removeCallbacks(tick);super.onDetachedFromWindow()}
}
