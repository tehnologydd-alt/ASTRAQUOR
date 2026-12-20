package com.astraquor.game.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.View
import android.view.MotionEvent
import android.view.Gravity
import android.widget.*
import com.astraquor.game.model.AltairSystem
import com.astraquor.game.model.GameState
import kotlin.math.*

/** Tactical X/Z projection; positions are shared with the celestial renderer. */
object AltairMap {
    fun show(t:Theme,anchor:View,s:GameState,changed:()->Unit,sectors:()->Unit){
        val popup=PopupWindow(t.c)
        val frame=t.column().apply{background=t.activePanel(0xff091522.toInt(),t.orange);setPadding(t.dp(8),t.dp(5),t.dp(8),t.dp(5))}
        val header=t.row()
        header.addView(t.text("АЛЬТАИР-7  /  ТАРГОНЫ",13f,t.orange,true),LinearLayout.LayoutParams(0,-2,1f))
        header.addView(t.button("×"){popup.dismiss()},LinearLayout.LayoutParams(t.dp(32),t.dp(26)))
        frame.addView(header)
        var selected=s.docking.port?.let{AltairSystem.stations[it.station]}?:s.planetRoute.target
        val info=t.text("Выберите объект на карте",11f,t.white)
        val route=t.button("ОТПРАВИТЬСЯ"){selected?.let{if(s.startPlanetRoute(it)){changed();popup.dismiss()}else info.text="Маршрут недоступен: проверьте состояние корабля и расстояние"} }
        route.isEnabled=selected!=null&&!s.docking.locked
        val dock=t.button(if(s.docking.docked)"СТАНЦИЯ" else if(s.docking.locked)"ПРОДОЛЖИТЬ / ПАУЗА" else "АВТОСТЫКОВКА"){
            if(s.docking.docked){popup.dismiss();StationServices.show(t,anchor,s,changed)}
            else if(s.docking.locked){s.toggleAutopilot();changed();popup.dismiss()}
            else {
                val i=selected?.let{AltairSystem.stations.indexOf(it)}?:-1
                val error=s.requestDock(i)
                if(error==null){changed();popup.dismiss()}else info.text=error
            }
        }
        dock.isEnabled=s.docking.locked||selected in AltairSystem.stations
        val map=object:View(t.c){
            val p=Paint(Paint.ANTI_ALIAS_FLAG)
            val bodies=AltairSystem.bodies
            val colors=intArrayOf(0xffffb34d.toInt(),0xffba6543.toInt(),0xff58a8e5.toInt(),0xffa5a9b2.toInt(),0xffd5b17b.toInt(),0xff8bd9ef.toInt(),0xffa5a9b2.toInt())
            fun scale()=min(width,height)*.38/maxOf(AltairSystem.SKY_DISTANCE*AltairSystem.METRES_PER_SKY_UNIT,abs(s.pose.x),abs(s.pose.z))
            fun px(x:Double)=width/2f+(x*scale()).toFloat()
            fun py(z:Double)=height/2f-(z*scale()).toFloat()
            override fun onDraw(c:Canvas){
                super.onDraw(c);c.drawColor(0xff07111e.toInt())
                p.color=0xff203649.toInt();p.strokeWidth=1f
                for(i in 1..9){c.drawLine(width*i/10f,0f,width*i/10f,height.toFloat(),p);c.drawLine(0f,height*i/10f,width.toFloat(),height*i/10f,p)}
                val sx=px(s.pose.x);val sy=py(s.pose.z)
                selected?.let{p.color=t.orange;p.strokeWidth=t.dp(1).toFloat();c.drawLine(sx,sy,px(it.x),py(it.z),p)}
                bodies.forEachIndexed{i,b->
                    val x=px(b.x);val y=py(b.z);val r=t.dp(if(i==0)9 else if(i==4)7 else if(i==3||i==6)3 else 5).toFloat()
                    p.color=colors.getOrElse(i){t.orange};p.style=Paint.Style.FILL;if(i>=7)c.drawRect(x-r,y-r,x+r,y+r,p) else c.drawCircle(x,y,r,p)
                    if(b==selected||i==4){p.style=Paint.Style.STROKE;p.strokeWidth=1.5f;c.drawCircle(x,y,r+t.dp(4),p);p.style=Paint.Style.FILL}
                    p.color=t.white;p.textSize=t.dp(10).toFloat();c.drawText(b.name,x+t.dp(9),y-t.dp(5),p)
                }
                val traffic=s.trafficContacts
                for(contact in traffic){
                    val x=px(contact.position.x);val y=py(contact.position.z)
                    val r=t.dp(if(contact.hull.size.internal)2 else 3).toFloat()
                    p.color=if(contact.mineId!=null)0xffa7e65b.toInt() else if(contact.civilian)0xff57cee9.toInt() else 0xffffbc73.toInt()
                    p.style=Paint.Style.FILL
                    if(contact.civilian)c.drawCircle(x,y,r,p)
                    else c.drawRect(x-r,y-r,x+r,y+r,p)
                }
                p.color=t.white;p.textSize=t.dp(10).toFloat()
                c.drawText("Трафик: "+traffic.size+"  •  Гражд. "+traffic.count{it.civilian}+"  •  Добытчики "+traffic.count{it.mineId!=null}+"  •  Воен. "+traffic.count{!it.civilian}+"  •  Доставлено "+com.astraquor.game.model.CargoHold.massText(s.altairWorld.market.deliveredKg),t.dp(5).toFloat(),height-t.dp(6).toFloat(),p)
                postInvalidateDelayed(500)
                p.color=t.cyan;c.drawCircle(sx,sy,t.dp(4).toFloat(),p);p.textSize=t.dp(10).toFloat();c.drawText("М7",sx+t.dp(6),sy+t.dp(12),p)
            }
            override fun onTouchEvent(e:MotionEvent):Boolean{
                if(e.action==MotionEvent.ACTION_UP){
                    val b=bodies.minByOrNull{hypot((px(it.x)-e.x).toDouble(),(py(it.z)-e.y).toDouble())}
                    if(b!=null&&hypot((px(b.x)-e.x).toDouble(),(py(b.z)-e.y).toDouble())<t.dp(32)){
                        selected=b;route.isEnabled=b!=bodies.first()&&!s.docking.locked;dock.isEnabled=s.docking.locked||b in AltairSystem.stations
                        info.text=b.name+"  ·  "+(b.distance(s.pose)/1000).toLong()+" км"+if(b==bodies.first())"  ·  Звезда" else ""
                        invalidate()
                    };performClick()
                };return true
            }
            override fun performClick():Boolean{super.performClick();return true}
        }
        val viewport=android.graphics.Rect();anchor.getWindowVisibleDisplayFrame(viewport)
        frame.addView(map,LinearLayout.LayoutParams(-1,(viewport.height()-t.dp(100)).coerceAtLeast(t.dp(90))))
        frame.addView(info)
        val actions=t.row()
        actions.addView(route,LinearLayout.LayoutParams(0,t.dp(30),1f))
        actions.addView(dock,LinearLayout.LayoutParams(0,t.dp(30),1f))
        actions.addView(t.button("ОТМЕНА"){if(!s.abortDock())s.cancelAutopilot();changed();popup.dismiss()},LinearLayout.LayoutParams(0,t.dp(30),1f))
        actions.addView(t.button("ВЕРФЬ"){ShipyardView.show(t,frame,s)},LinearLayout.LayoutParams(0,t.dp(30),1f))
        actions.addView(t.button("СЕРВИС NPC"){NpcMaintenanceView.show(t,frame,s)},LinearLayout.LayoutParams(0,t.dp(30),1f))
        actions.addView(t.button("СЕКТОРЫ"){popup.dismiss();sectors()},LinearLayout.LayoutParams(0,t.dp(30),1f))
        frame.addView(actions)
        popup.contentView=frame;popup.width=(viewport.width()-t.dp(24)).coerceAtLeast(t.dp(200));popup.height=-2
        popup.isFocusable=true;popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT));popup.elevation=t.dp(10).toFloat()
        popup.showAtLocation(anchor,Gravity.CENTER,0,0)
    }
}
