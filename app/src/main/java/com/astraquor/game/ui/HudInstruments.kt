package com.astraquor.game.ui

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable
import android.view.View

/** Native HUD instruments. No game physics or image dependencies. */
class FlightCompass(private val t:Theme):View(t.c){
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG)
    var heading:Int=0
        set(value){field=((value%360)+360)%360;invalidate();contentDescription="Курс "+field+" градусов"}
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas)
        val mid=width/2f
        val y=height*0.64f
        val spacing=width/16f
        pen.strokeWidth=t.dp(1).toFloat()
        pen.textAlign=Paint.Align.CENTER
        pen.textSize=t.dp(10).toFloat()
        val base=(heading/5)*5
        pen.color=0xff50616b.toInt();canvas.drawLine(0f,y+1,width.toFloat(),y+1,pen)
        for(i in -18..18){
            val angle=base+i*5
            val offset=(angle-heading)/10f*spacing
            val x=mid+offset
            if(x<0||x>width)continue
            val major=angle%30==0
            pen.color=if(major)t.cyan else t.muted
            canvas.drawLine(x,y,x,y+t.dp(if(major)8 else 4),pen)
            if(major)canvas.drawText((((angle%360)+360)%360).toString()+"°",x,y-t.dp(4),pen)
        }
        pen.color=0xdd071a27.toInt()
        val label=heading.toString().padStart(3,'0')+"°"
        val plate=FlightChrome(0xf0081520.toInt(),0xff469fba.toInt(),t.dp(4).toFloat(),false)
        plate.setBounds((mid-t.dp(22)).toInt(),0,(mid+t.dp(22)).toInt(),(y+t.dp(10)).toInt());plate.draw(canvas)
        pen.color=t.gold;pen.textSize=t.dp(12).toFloat()
        canvas.drawText(label,mid,y-t.dp(3),pen)
        val marker=Path().apply{moveTo(mid,y+t.dp(2));lineTo(mid-t.dp(4),y+t.dp(8));lineTo(mid+t.dp(4),y+t.dp(8));close()}
        canvas.drawPath(marker,pen)
    }
}

class AbilityGlyph(private val kind:Int,color:Int,private val size:Int):Drawable(){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{this.color=color;strokeWidth=1.8f;style=Paint.Style.STROKE;strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND}
    override fun getIntrinsicWidth()=size
    override fun getIntrinsicHeight()=size
    override fun draw(canvas:Canvas){
        val b=bounds
        canvas.save()
        canvas.translate(b.left.toFloat(),b.top.toFloat())
        canvas.scale(b.width()/24f,b.height()/24f)
        fun line(x:Float,y:Float,u:Float,v:Float){canvas.drawLine(x,y,u,v,p)}
        fun path(vararg coords:Float){val shape=Path();shape.moveTo(coords[0],coords[1]);for(i in 2 until coords.size step 2)shape.lineTo(coords[i],coords[i+1]);canvas.drawPath(shape,p)}
        when(kind){
            0->{line(3f,20f,20f,3f);line(3f,13f,13f,3f);line(11f,21f,21f,11f)}
            1->{path(5f,18f,8f,8f,20f,4f,16f,16f,5f,18f);line(5f,18f,2f,22f);line(9f,19f,7f,22f)}
            2->{path(12f,2f,21f,6f,19f,16f,12f,22f,5f,16f,3f,6f,12f,2f)}
            3->{line(12f,4f,12f,20f);line(4f,12f,20f,12f);canvas.drawCircle(12f,12f,10f,p)}
            4->{path(13f,2f,5f,13f,12f,13f,10f,22f,20f,10f,13f,10f,13f,2f)}
            5->{path(3f,16f,11f,8f,3f,8f);path(12f,16f,20f,8f,12f,8f)}
            else->{canvas.drawCircle(12f,12f,8f,p);canvas.drawCircle(12f,12f,3f,p);line(12f,1f,12f,5f);line(12f,19f,12f,23f);line(1f,12f,5f,12f);line(19f,12f,23f,12f)}
        }
        canvas.restore()
    }
    override fun setAlpha(alpha:Int){p.alpha=alpha;invalidateSelf()}
    override fun setColorFilter(colorFilter:ColorFilter?){p.colorFilter=colorFilter;invalidateSelf()}
    @Deprecated("Deprecated in Android")
    override fun getOpacity()=PixelFormat.TRANSLUCENT
}
