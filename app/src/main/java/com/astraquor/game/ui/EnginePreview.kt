package com.astraquor.game.ui

import android.graphics.*
import android.view.View
import com.astraquor.game.model.EngineType
import kotlin.math.min

/** Native offline equipment art; different engine assemblies, not generic icons. */
class EnginePreview(t:Theme,private val type:EngineType):View(t.c){
    private val artwork=EquipmentArt.load(t,"engine",type)
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val path=Path()
    private val accent=when(type){
        EngineType.BASIC->0xff58c4ff.toInt()
        EngineType.BALANCED->0xff749fff.toInt()
        EngineType.MANEUVER->0xff50dfc8.toInt()
        EngineType.CRUISE->0xffb69aff.toInt()
        EngineType.HEAVY->0xffffb452.toInt()
    }
    init{contentDescription="Внешний вид двигателя: "+type.label}
    override fun onDraw(c:Canvas){
        super.onDraw(c);if(width<=0||height<=0)return
        if(EquipmentArt.draw(c,width,height,artwork))return
        val s=min(width/240f,height/150f)
        c.save();c.translate((width-240*s)/2,(height-150*s)/2);c.scale(s,s)
        fun fill(color:Int){p.shader=null;p.style=Paint.Style.FILL;p.color=color}
        fun poly(color:Int,vararg xy:Float){
            path.reset();path.moveTo(xy[0],xy[1]);for(i in 2 until xy.size step 2)path.lineTo(xy[i],xy[i+1]);path.close()
            fill(color);c.drawPath(path,p);p.style=Paint.Style.STROKE;p.strokeWidth=.7f;p.color=0xff91a5b9.toInt();c.drawPath(path,p);p.style=Paint.Style.FILL
        }
        fun line(x:Float,y:Float,x2:Float,y2:Float,color:Int,w:Float=1f){fill(color);p.strokeWidth=w;c.drawLine(x,y,x2,y2,p)}
        fun pod(x:Float,y:Float,l:Float,r:Float,segments:Int){
            poly(0xff34485a.toInt(),x,y-r,x+l,y-r*.72f,x+l+12,y-r*.30f,x+l+12,y+r*.36f,x+l,y+r*.72f,x,y+r)
            poly(0xff8498a9.toInt(),x,y-r,x+9,y-r-8,x+l+9,y-r*.72f-8,x+l+12,y-r*.3f,x+l,y-r*.72f)
            for(i in 1..segments){val xx=x+l*i/(segments+1);line(xx,y-r*.75f,xx,y+r*.75f,0xff1d2f3e.toInt(),3f)}
            fill(0xff1e3445.toInt());c.drawOval(RectF(x-12,y-r,x+12,y+r),p)
            p.style=Paint.Style.STROKE;p.strokeWidth=4f;p.color=0xff8298ab.toInt();c.drawOval(RectF(x-10,y-r+2,x+10,y+r-2),p)
            p.style=Paint.Style.FILL;p.shader=RadialGradient(x,y,r,intArrayOf(0xffe7fcff.toInt(),accent,accent and 0x00ffffff),floatArrayOf(0f,.3f,1f),Shader.TileMode.CLAMP)
            c.drawOval(RectF(x-9,y-r+5,x+9,y+r-5),p);p.shader=null
            line(x+17,y-r*.33f,x+l-4,y-r*.33f,accent,2f)
        }
        fill(0xff091723.toInt());c.drawRoundRect(RectF(1f,1f,239f,149f),8f,8f,p)
        for(i in 1..7)line(8f,i*19f,232f,i*19f,0x1644b0df)
        fill(0x66101822);c.drawOval(RectF(28f,108f,219f,136f),p)
        when(type){
            EngineType.BASIC->pod(61f,75f,116f,27f,4)
            EngineType.BALANCED->{pod(67f,53f,110f,18f,4);pod(47f,91f,128f,21f,5)}
            EngineType.MANEUVER->{pod(65f,52f,96f,15f,3);pod(42f,79f,142f,19f,5);pod(70f,104f,95f,14f,3)}
            EngineType.CRUISE->{pod(37f,76f,164f,21f,8);poly(0xff657c91.toInt(),105f,53f,144f,29f,182f,34f,161f,58f);line(140f,33f,180f,38f,accent,2f)}
            EngineType.HEAVY->{pod(46f,52f,137f,23f,4);pod(37f,91f,147f,27f,5);poly(0xff7c8993.toInt(),87f,44f,130f,41f,139f,111f,94f,113f)}
        }
        line(13f,132f,227f,132f,0xff314b60.toInt());fill(accent);p.typeface=Typeface.MONOSPACE;p.textSize=9f
        c.drawText("EN-"+(type.ordinal+1).toString().padStart(2,'0'),14f,144f,p);c.restore()
    }
}
