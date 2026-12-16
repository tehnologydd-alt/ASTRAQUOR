package com.astraquor.game.ui

import android.graphics.*
import android.graphics.drawable.Drawable
import android.view.View
import kotlin.math.min

/** Angular, graduated instrument glass, based on the approved visual reference. */
class TechPanel(private val base:Int,private val edge:Int,private val cut:Float):Drawable(){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val shape=Path()
    private var opacity=255
    override fun draw(c:Canvas){
        val b=bounds;val l=b.left+.5f;val t=b.top+.5f;val r=b.right-.5f;val d=b.bottom-.5f
        if(r<=l||d<=t)return
        val k=min(cut,min((r-l)/4,(d-t)/4))
        shape.reset();shape.moveTo(l+k,t);shape.lineTo(r-k,t);shape.lineTo(r,t+k);shape.lineTo(r,d-k);shape.lineTo(r-k,d);shape.lineTo(l+k,d);shape.lineTo(l,d-k);shape.lineTo(l,t+k);shape.close()
        val light=Color.argb(Color.alpha(base),min(255,Color.red(base)+13),min(255,Color.green(base)+22),min(255,Color.blue(base)+27))
        p.style=Paint.Style.FILL;p.shader=LinearGradient(l,t,r,d,light,base,Shader.TileMode.CLAMP);p.alpha=opacity
        c.drawPath(shape,p);p.shader=null;p.style=Paint.Style.STROKE;p.strokeWidth=1.25f;p.color=edge;p.alpha=opacity;c.drawPath(shape,p)
        p.strokeWidth=2.5f
        val span=min((r-l)/4,cut*4)
        c.drawLine(l+k+2,t,r.coerceAtMost(l+k+2+span),t,p);c.drawLine(r-k-2-span,d,r-k-2,d,p)
    }
    override fun setAlpha(alpha:Int){opacity=alpha;invalidateSelf()}
    override fun setColorFilter(filter:ColorFilter?){p.colorFilter=filter;invalidateSelf()}
    @Deprecated("Deprecated in Android") override fun getOpacity()=PixelFormat.TRANSLUCENT
}

/** Radar instrument and aiming reference, not a source of simulated enemies. */
class TacticalGlass(private val t:Theme):View(t.c){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    var battle=false
        set(value){field=value;invalidate()}
    var cockpit=true
        set(value){field=value;invalidate()}
    var lookYaw=0f
        set(value){field=value;invalidate()}
    override fun performClick():Boolean{super.performClick();return true}
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        val w=width.toFloat();val h=height.toFloat();if(w<2||h<2)return
        // No duplicate floating radar: the bridge console carries the
        // navigation display. Only the battle aim remains on the window.
        if(battle){
            val x=w/2;val y=h*.40f;val r=min(t.dp(18).toFloat(),min(w/6,h/6))
            p.style=Paint.Style.STROKE;p.strokeWidth=t.dp(1).toFloat();p.color=0xfff97b85.toInt()
            c.drawCircle(x,y,r,p);c.drawLine(x-r*.5f,y,x+r*.5f,y,p);c.drawLine(x,y-r*.5f,x,y+r*.5f,p)
        }
        p.style=Paint.Style.FILL
        p.textAlign=Paint.Align.CENTER;p.textSize=t.dp(10).toFloat()
        p.color=0xcc9fd4e4.toInt()
        val yaw=lookYaw.toInt()
        val label=if(yaw==0)"ОБЗОР  0°" else "ОБЗОР  "+kotlin.math.abs(yaw)+"°  "+if(yaw<0)"◀" else "▶"
        c.drawText(label,w/2,h-t.dp(5),p)
    }
}
