package com.astraquor.game.ui
import android.graphics.*
import android.graphics.drawable.Drawable
import android.view.View
import kotlin.math.min

/** HUD-only frame: cool near-black interior, precise luminous edge, no amber fill. */
class FlightChrome(private val base:Int,private val edge:Int,private val cut:Float,private val lit:Boolean):Drawable(){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val path=Path()
    private var opacity=255
    override fun draw(c:Canvas){
        val b=bounds;val u=(c.density/160f).coerceIn(1f,3f);val inset=2.2f*u
        val l=b.left+inset;val top=b.top+inset;val r=b.right-inset;val bottom=b.bottom-inset
        if(r<=l||bottom<=top)return
        val k=min(cut,min((r-l)/4,(bottom-top)/4))
        path.reset();path.moveTo(l+k,top);path.lineTo(r-k,top);path.lineTo(r,top+k);path.lineTo(r,bottom-k);path.lineTo(r-k,bottom);path.lineTo(l+k,bottom);path.lineTo(l,bottom-k);path.lineTo(l,top+k);path.close()
        p.style=Paint.Style.FILL;p.color=base;p.alpha=opacity;c.drawPath(path,p)
        p.style=Paint.Style.STROKE;p.color=edge
        if(lit)for(i in 6 downTo 2){p.alpha=(9+(6-i)*8)*opacity/255;p.strokeWidth=i*.68f*u;c.drawPath(path,p)}
        p.alpha=(if(lit)255 else 160)*opacity/255;p.strokeWidth=.85f*u;c.drawPath(path,p)
        if(lit){
            val cx=l+(r-l)*.25f;val span=(r-l)*.40f
            p.shader=LinearGradient(cx-span/2,top,cx+span/2,top,intArrayOf(edge and 0x00ffffff,0xfff5e6ba.toInt(),edge and 0x00ffffff),null,Shader.TileMode.CLAMP)
            p.alpha=opacity;p.strokeWidth=1.4f*u;c.drawLine(cx-span/2,top,cx+span/2,top,p);p.shader=null
        };p.alpha=255;p.style=Paint.Style.FILL
    }
    override fun setAlpha(alpha:Int){opacity=alpha;invalidateSelf()}
    override fun setColorFilter(filter:ColorFilter?){p.colorFilter=filter}
    @Deprecated("Deprecated in Android") override fun getOpacity()=PixelFormat.TRANSLUCENT
}
class FlightBrand(private val t:Theme):View(t.c){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c:Canvas){
        val w=width.toFloat();val h=height.toFloat();val x=w/2;val y=h*.85f
        p.textAlign=Paint.Align.CENTER;p.typeface=Typeface.create("sans-serif-light",Typeface.BOLD);p.textSize=h*.66f;p.color=0xffffa333.toInt();p.style=Paint.Style.FILL
        val title="A S T R A Q U O R";c.drawText(title,x,y-h*.14f,p)
        val half=p.measureText(title)/2+h*.6f
        p.style=Paint.Style.STROKE;p.strokeWidth=t.dp(1).toFloat()
        val left=Path().apply{moveTo(x-half-h*2.8f,y-h*.55f);lineTo(x-half-h*.7f,y-h*.55f);lineTo(x-half,y);lineTo(x+half,y);lineTo(x+half+h*.7f,y-h*.55f);lineTo(x+half+h*2.8f,y-h*.55f)}
        p.alpha=110;c.drawPath(left,p);p.alpha=255;p.style=Paint.Style.FILL
    }
}

/** Cosmetic center reference, not an aiming/targeting input. */
class FlightReticle(private val t:Theme):View(t.c){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(c:Canvas){
        val x=width/2f;val y=height/2f;val r=kotlin.math.min(width,height)*.40f
        p.style=Paint.Style.STROKE;p.strokeWidth=t.dp(1).toFloat();p.color=0xffe8a441.toInt()
        for(i in 0..3){c.save();c.rotate(i*90f,x,y);c.drawLine(x,y-r,x,y-r*.68f,p);c.rotate(45f,x,y);c.drawLine(x,y-r*.83f,x,y-r*.56f,p);c.restore()}
        p.color=0xffd7e2e8.toInt();c.drawCircle(x,y,t.dp(1).toFloat(),p)
    }
}
