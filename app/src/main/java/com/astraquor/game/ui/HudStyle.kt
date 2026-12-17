package com.astraquor.game.ui

import android.graphics.*
import android.graphics.drawable.Drawable
import android.view.View
import kotlin.math.min

/** Compact native neon HUD, independent of the world renderer. */
class NeonPlate(private val base:Int,private val accent:Int,private val cut:Float,private val lit:Boolean):Drawable(){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val path=Path()
    private var opacity=255
    private fun outline(l:Float,t:Float,r:Float,b:Float,k:Float){
        path.reset();path.moveTo(l+k,t);path.lineTo(r-k,t);path.lineTo(r,t+k);path.lineTo(r,b-k)
        path.lineTo(r-k,b);path.lineTo(l+k,b);path.lineTo(l,b-k);path.lineTo(l,t+k);path.close()
    }
    override fun draw(c:Canvas){
        val b=bounds;val l=b.left+1.5f;val t=b.top+1.5f;val r=b.right-1.5f;val d=b.bottom-1.5f
        if(r<=l+5||d<=t+5)return
        val k=min(cut,min((r-l)/4,(d-t)/4))
        outline(l,t,r,d,k)
        val highlight=Color.argb(Color.alpha(base),min(255,Color.red(base)+9),min(255,Color.green(base)+12),min(255,Color.blue(base)+17))
        p.style=Paint.Style.FILL;p.shader=LinearGradient(l,t,l,d,highlight,base,Shader.TileMode.CLAMP);p.alpha=opacity
        c.drawPath(path,p);p.shader=null
        p.style=Paint.Style.STROKE
        val density=c.density/160f
        val u=density.coerceIn(1f,3f)
        p.color=accent;p.alpha=if(lit)48*opacity/255 else 22*opacity/255;p.strokeWidth=3.6f*u;c.drawPath(path,p)
        p.alpha=if(lit)245*opacity/255 else 165*opacity/255;p.strokeWidth=.75f*u;c.drawPath(path,p)
        outline(l+2*u,t+2*u,r-2*u,d-2*u,(k-u).coerceAtLeast(1f))
        p.color=0xff66798b.toInt();p.alpha=65*opacity/255;p.strokeWidth=.55f*u;c.drawPath(path,p)
        // Localised edge highlights, never a warm wash across the card.
        fun flare(y:Float,x:Float,span:Float){
            if(span<2*u)return
            p.shader=LinearGradient(x-span/2,y,x+span/2,y,intArrayOf(0x00ff8600,0xffff7800.toInt(),0xffffe1a0.toInt(),0xffff7800.toInt(),0x00ff8600),floatArrayOf(0f,.32f,.5f,.68f,1f),Shader.TileMode.CLAMP)
            p.alpha=if(lit)opacity else opacity*3/4;p.strokeWidth=2.3f*u;c.drawLine(x-span/2,y,x+span/2,y,p)
            p.strokeWidth=.75f*u;c.drawLine(x-span/2,y,x+span/2,y,p);p.shader=null
        }
        if(Color.red(accent)>Color.blue(accent)){
            flare(t,l+(r-l)*.30f,(r-l)*if(lit).65f else .28f)
            if(lit)flare(d,l+(r-l)*.68f,(r-l)*.58f)
        }
        p.style=Paint.Style.FILL
    }
    override fun setAlpha(alpha:Int){opacity=alpha;invalidateSelf()}
    override fun setColorFilter(filter:ColorFilter?){p.colorFilter=filter;invalidateSelf()}
    @Deprecated("Deprecated in Android") override fun getOpacity()=PixelFormat.TRANSLUCENT
}

class HudMeter(private val t:Theme,private val accent:Int,initialMaximum:Int):View(t.c){
    var maximum=initialMaximum.coerceAtLeast(1)
        set(v){val next=v.coerceAtLeast(1);if(field!=next){field=next;value=value;invalidate()}}
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val path=Path()
    var value:Int=0
        set(v){val next=v.coerceIn(0,maximum);if(field!=next){field=next;invalidate()}}
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        val w=width.toFloat();val h=height.toFloat();if(w<2||h<2)return
        p.color=0xff203749.toInt();c.drawRect(0f,0f,w,h,p)
        val end=w*value/maximum
        if(end<=0f)return
        val k=min(h*.65f,end/2)
        path.reset();path.moveTo(0f,0f);path.lineTo(end,0f);path.lineTo(end-k,h);path.lineTo(0f,h);path.close()
        p.shader=LinearGradient(0f,0f,0f,h,accent,Color.rgb(Color.red(accent)/2,Color.green(accent)/2,Color.blue(accent)/2),Shader.TileMode.CLAMP)
        c.drawPath(path,p);p.shader=null;p.color=accent;c.drawLine(0f,.5f,end,.5f,p)
    }
}

class HudGlyph(private val kind:String,color:Int,private val size:Int):Drawable(){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{this.color=color;strokeWidth=1.8f;style=Paint.Style.STROKE;strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND}
    override fun getIntrinsicWidth()=size
    override fun getIntrinsicHeight()=size
    override fun draw(c:Canvas){
        val b=bounds;c.save();c.translate(b.left.toFloat(),b.top.toFloat());c.scale(b.width()/24f,b.height()/24f)
        fun line(x:Float,y:Float,a:Float,z:Float){c.drawLine(x,y,a,z,p)}
        fun shape(vararg q:Float){val s=Path();s.moveTo(q[0],q[1]);for(i in 2 until q.size step 2)s.lineTo(q[i],q[i+1]);c.drawPath(s,p)}
        when(kind){
            "menu"->{line(4f,6f,20f,6f);line(4f,12f,20f,12f);line(4f,18f,20f,18f)}
            "pulse"->shape(1f,12f,6f,12f,9f,4f,12f,20f,15f,10f,18f,12f,23f,12f)
            "shield","armor"->shape(12f,2f,21f,6f,19f,16f,12f,22f,5f,16f,3f,6f,12f,2f)
            "bolt"->shape(13f,2f,5f,13f,12f,13f,10f,22f,20f,10f,13f,10f,13f,2f)
            "eye"->{c.drawOval(2f,6f,22f,18f,p);c.drawCircle(12f,12f,4f,p)}
            "hangar"->{shape(2f,10f,12f,2f,22f,10f,22f,22f,2f,22f,2f,10f);shape(7f,22f,7f,12f,17f,12f,17f,22f)}
            "gear"->{c.drawCircle(12f,12f,8f,p);c.drawCircle(12f,12f,3f,p);for(i in 0..7){val a=i*Math.PI/4;line((12+8*kotlin.math.cos(a)).toFloat(),(12+8*kotlin.math.sin(a)).toFloat(),(12+11*kotlin.math.cos(a)).toFloat(),(12+11*kotlin.math.sin(a)).toFloat())}}
            "fleet"->{shape(12f,2f,17f,12f,12f,10f,7f,12f,12f,2f);shape(6f,12f,11f,22f,6f,20f,1f,22f,6f,12f);shape(18f,12f,23f,22f,18f,20f,13f,22f,18f,12f)}
            "cart"->{shape(2f,3f,5f,3f,8f,16f,20f,16f,22f,7f,6f,7f);c.drawCircle(9f,21f,1.5f,p);c.drawCircle(19f,21f,1.5f,p)}
            "tasks"->{c.drawRect(5f,4f,19f,22f,p);c.drawRect(9f,2f,15f,6f,p);shape(8f,13f,11f,16f,17f,10f)}
            "pin"->{c.drawCircle(12f,8f,6f,p);shape(7f,12f,12f,22f,17f,12f);c.drawCircle(12f,8f,2f,p)}
            "radar"->{c.drawCircle(12f,12f,10f,p);c.drawCircle(12f,12f,5f,p);line(12f,12f,19f,5f)}
            "mine"->{line(5f,21f,18f,5f);c.drawArc(4f,1f,23f,20f,205f,105f,false,p)}
            "battle"->{line(3f,3f,21f,21f);line(21f,3f,3f,21f);line(3f,8f,8f,3f);line(16f,3f,21f,8f)}
            "up"->{shape(4f,12f,12f,4f,20f,12f);shape(4f,20f,12f,12f,20f,20f)}
            "down"->{shape(4f,4f,12f,12f,20f,4f);shape(4f,12f,12f,20f,20f,12f)}
            "stop"->{p.style=Paint.Style.FILL;c.drawRect(5f,5f,19f,19f,p);p.style=Paint.Style.STROKE}
            "play"->{shape(7f,3f,21f,12f,7f,21f,7f,3f)}
            "crosshair"->{c.drawCircle(12f,12f,7f,p);line(12f,1f,12f,6f);line(12f,18f,12f,23f);line(1f,12f,6f,12f);line(18f,12f,23f,12f)}
            "rocket"->{shape(6f,17f,8f,8f,21f,3f,17f,16f,6f,17f);line(5f,18f,2f,22f);line(11f,18f,7f,22f)}
            "salvo"->{line(2f,18f,15f,5f);line(8f,21f,21f,8f);line(2f,10f,10f,2f)}
            "return"->{shape(9f,5f,3f,11f,9f,17f);shape(3f,11f,15f,11f,21f,15f,21f,20f)}
            "box"->{shape(12f,2f,22f,7f,22f,17f,12f,22f,2f,17f,2f,7f,12f,2f);shape(2f,7f,12f,12f,22f,7f);line(12f,12f,12f,22f)}
        }
        c.restore()
    }
    override fun setAlpha(alpha:Int){p.alpha=alpha;invalidateSelf()}
    override fun setColorFilter(filter:ColorFilter?){p.colorFilter=filter;invalidateSelf()}
    @Deprecated("Deprecated in Android") override fun getOpacity()=PixelFormat.TRANSLUCENT
}
