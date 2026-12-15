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
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        val w=width.toFloat();val h=height.toFloat();if(w<2||h<2)return
        val x=w/2;val r=min(t.dp(30).toFloat(),min(w/5,h/4))
        val y=r+2
        p.style=Paint.Style.FILL;p.color=0x88072c3d.toInt();c.drawCircle(x,y,r,p)
        p.style=Paint.Style.STROKE;p.strokeWidth=t.dp(1).toFloat();p.color=0xaa54dfff.toInt()
        c.drawCircle(x,y,r,p);c.drawCircle(x,y,r*.65f,p);c.drawCircle(x,y,r*.32f,p)
        c.drawLine(x-r,y,x+r,y,p);c.drawLine(x,y-r,x,y+r,p)
        p.color=t.gold;c.drawLine(x,y,x+r*.7f,y-r*.7f,p)
        val cy=h*.72f;val rr=min(t.dp(22).toFloat(),min(w/6,h/5))
        if(cy-rr>y+r){
            p.color=if(battle)0xfff97b85.toInt() else t.cyan
            c.drawArc(x-rr,cy-rr,x+rr,cy+rr,12f,70f,false,p);c.drawArc(x-rr,cy-rr,x+rr,cy+rr,102f,70f,false,p)
            c.drawArc(x-rr,cy-rr,x+rr,cy+rr,192f,70f,false,p);c.drawArc(x-rr,cy-rr,x+rr,cy+rr,282f,70f,false,p)
            c.drawLine(x-rr*.5f,cy,x+rr*.5f,cy,p);c.drawLine(x,cy-rr*.5f,x,cy+rr*.5f,p)
        }
        if(cockpit&&!battle){p.color=0x8854dfff.toInt();val k=w*.10f;val yy=h*.86f;c.drawLine(0f,yy,k,h-1,p);c.drawLine(w,yy,w-k,h-1,p)}
        p.style=Paint.Style.FILL
    }
}
