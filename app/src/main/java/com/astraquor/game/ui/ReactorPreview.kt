package com.astraquor.game.ui

import android.graphics.*
import android.view.View
import com.astraquor.game.model.ReactorType
import kotlin.math.min

/** Native offline mini-renders for the power module catalogue. */
class ReactorPreview(t:Theme,private val type:ReactorType):View(t.c){
    private val artwork=EquipmentArt.load(t,"reactor",type)
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val path=Path()
    private val accent=when(type){
        ReactorType.BASIC->0xff60c9ff.toInt()
        ReactorType.BALANCED->0xff8eabff.toInt()
        ReactorType.CAPACITOR->0xff60e2b5.toInt()
        ReactorType.PULSE->0xffbe95ff.toInt()
        ReactorType.HEAVY->0xffffbb66.toInt()
    }
    init{contentDescription="Внешний вид реактора: "+type.label}
    override fun onDraw(c:Canvas){
        super.onDraw(c);if(EquipmentArt.draw(c,width,height,artwork))return
        if(width<=0||height<=0)return
        val s=min(width/240f,height/150f)
        c.save();c.translate((width-240*s)/2,(height-150*s)/2);c.scale(s,s)
        fun fill(color:Int){p.shader=null;p.style=Paint.Style.FILL;p.color=color}
        fun poly(color:Int,vararg xy:Float){
            path.reset();path.moveTo(xy[0],xy[1]);for(i in 2 until xy.size step 2)path.lineTo(xy[i],xy[i+1]);path.close()
            fill(color);c.drawPath(path,p);p.style=Paint.Style.STROKE;p.strokeWidth=.7f;p.color=0xff91a5b9.toInt();c.drawPath(path,p);p.style=Paint.Style.FILL
        }
        fun line(x:Float,y:Float,x2:Float,y2:Float,color:Int,w:Float=1f){fill(color);p.strokeWidth=w;c.drawLine(x,y,x2,y2,p)}
        fun base(x:Float,y:Float,w:Float,h:Float){
            poly(0xff354858.toInt(),x,y,x+18,y-12,x+w+18,y-12,x+w,y,x+w,y+h,x,y+h)
            poly(0xff778a9a.toInt(),x,y,x+18,y-12,x+w+18,y-12,x+w,y)
            for(i in 1..5)line(x+w*i/6,y+4,x+w*i/6,y+h-4,0xff192b3a.toInt(),3f)
        }
        fun core(x:Float,y:Float,r:Float){
            fill(0xff182e40.toInt());c.drawCircle(x,y,r,p)
            p.style=Paint.Style.STROKE;p.strokeWidth=7f;p.color=0xff718696.toInt();c.drawCircle(x,y,r-4,p)
            p.strokeWidth=2f;p.color=accent;c.drawCircle(x,y,r-6,p)
            p.style=Paint.Style.FILL;p.shader=RadialGradient(x,y,r*.75f,intArrayOf(0xfff0fcff.toInt(),accent,accent and 0x00ffffff),floatArrayOf(0f,.3f,1f),Shader.TileMode.CLAMP);c.drawCircle(x,y,r*.75f,p);p.shader=null
        }
        fill(0xff091723.toInt());c.drawRoundRect(RectF(1f,1f,239f,149f),8f,8f,p)
        for(i in 1..7)line(8f,i*19f,232f,i*19f,0x1644b0df)
        fill(0x66101822);c.drawOval(RectF(28f,108f,219f,136f),p)
        when(type){
            ReactorType.BASIC->{base(53f,98f,120f,18f);base(77f,46f,65f,52f);core(112f,70f,29f)}
            ReactorType.BALANCED->{base(42f,97f,144f,19f);base(53f,49f,120f,46f);core(88f,72f,24f);core(143f,72f,24f)}
            ReactorType.CAPACITOR->{base(35f,99f,160f,18f);for(i in 0..3){val x=43f+i*39f;base(x,47f,29f,50f);line(x+8,52f,x+8,87f,accent,4f)}}
            ReactorType.PULSE->{base(50f,101f,133f,16f);poly(0xff667c91.toInt(),78f,37f,118f,24f,158f,37f,181f,76f,158f,106f,78f,106f,54f,76f);core(117f,66f,35f);for(i in 0..3)line(72f+i*28f,98f,80f+i*28f,104f,accent,2f)}
            ReactorType.HEAVY->{base(28f,99f,169f,22f);base(38f,40f,142f,60f);core(108f,68f,37f);core(54f,83f,15f);core(170f,83f,15f);line(47f,44f,171f,44f,accent,3f)}
        }
        line(13f,132f,227f,132f,0xff314b60.toInt());fill(accent);p.typeface=Typeface.MONOSPACE;p.textSize=9f
        c.drawText("RX-"+(type.ordinal+1).toString().padStart(2,'0'),14f,144f,p);c.restore()
    }
}
