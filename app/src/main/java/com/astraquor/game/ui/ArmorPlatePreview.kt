package com.astraquor.game.ui

import android.graphics.*
import android.view.View
import com.astraquor.game.model.ArmorPlate
import kotlin.math.min

/** Offline isometric equipment artwork: five recognizable plate constructions. */
class ArmorPlatePreview(t:Theme,private val type:ArmorPlate):View(t.c){
    private val artwork=EquipmentArt.load(t,"armor",type)
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val path=Path()
    private val accent=when(type){
        ArmorPlate.BASIC->0xff8fabbf.toInt()
        ArmorPlate.REINFORCED->0xff58b9ed.toInt()
        ArmorPlate.COMPOSITE->0xff53d5bb.toInt()
        ArmorPlate.HEAVY->0xffdf9e4e.toInt()
        ArmorPlate.CERAMIC->0xffba9bff.toInt()
    }
    init{contentDescription="Внешний вид брони: "+type.label}
    override fun onDraw(c:Canvas){
        super.onDraw(c);if(width<=0||height<=0)return
        if(EquipmentArt.draw(c,width,height,artwork))return
        val s=min(width/240f,height/150f)
        c.save();c.translate((width-240*s)/2,(height-150*s)/2);c.scale(s,s)
        fun fill(color:Int){p.shader=null;p.style=Paint.Style.FILL;p.color=color}
        fun poly(color:Int,vararg xy:Float){
            path.reset();path.moveTo(xy[0],xy[1]);for(i in 2 until xy.size step 2)path.lineTo(xy[i],xy[i+1]);path.close()
            fill(color);c.drawPath(path,p)
            p.style=Paint.Style.STROKE;p.color=0xff8b9dad.toInt();p.strokeWidth=.6f;c.drawPath(path,p);p.style=Paint.Style.FILL
        }
        fun line(x:Float,y:Float,x2:Float,y2:Float,color:Int,w:Float=1f){
            fill(color);p.strokeWidth=w;c.drawLine(x,y,x2,y2,p)
        }
        fun plate(x:Float,y:Float,w:Float,h:Float,d:Float,color:Int){
            poly(0xff293b4b.toInt(),x,y+h,x+w,y+h,x+w+26,y+h-24,x+w+26,y+h-24+d,x+w,y+h+d,x,y+h+d)
            poly(color,x,y,x+26,y-24,x+w+26,y-24,x+w,y,x+w,y+h,x,y+h)
            poly(0xff8b9dab.toInt(),x+4,y+3,x+26,y-18,x+w+20,y-18,x+w-4,y+3,x+w-4,y+h-5,x+4,y+h-5)
            poly(color,x+8,y+6,x+27,y-13,x+w+13,y-13,x+w-8,y+6,x+w-8,y+h-9,x+8,y+h-9)
            for(i in 0..3){fill(0xff172734.toInt());c.drawCircle(x+12+i*(w-24)/3,y+h-13,2f,p)}
            line(x+8,y+7,x+w-8,y+7,accent,2f)
        }
        fill(0xff091723.toInt());c.drawRoundRect(RectF(1f,1f,239f,149f),8f,8f,p)
        for(i in 1..7)line(8f,i*19f,232f,i*19f,0x1644b0df)
        fill(0x66101822);c.drawOval(RectF(25f,104f,220f,137f),p)
        when(type){
            ArmorPlate.BASIC->plate(46f,52f,126f,49f,9f,0xff586c7d.toInt())
            ArmorPlate.REINFORCED->{
                plate(41f,63f,133f,40f,15f,0xff607687.toInt())
                plate(49f,49f,116f,38f,8f,0xff455c70.toInt())
                for(i in 0..3)line(63f+i*26f,53f,63f+i*26f,76f,accent,3f)
            }
            ArmorPlate.COMPOSITE->{
                for(i in 0..3)plate(47f+i*2,75f-i*8,121f,28f,5f,if(i%2==0)0xff4a7779.toInt() else 0xff354759.toInt())
                for(i in 0..5)line(61f+i*19f,58f,72f+i*19f,70f,accent,1.7f)
            }
            ArmorPlate.HEAVY->{
                plate(28f,61f,154f,44f,21f,0xff665a4c.toInt())
                plate(36f,47f,138f,40f,14f,0xff63727e.toInt())
                for(i in 0..4){poly(0xff344654.toInt(),44f+i*25f,52f,58f+i*25f,52f,67f+i*25f,72f,53f+i*25f,72f);line(48f+i*25f,55f,58f+i*25f,69f,accent,2f)}
            }
            ArmorPlate.CERAMIC->{
                plate(45f,57f,130f,50f,10f,0xff676484.toInt())
                for(row in 0..1)for(col in 0..3){
                    val x=64f+col*26f+(row%2)*8f;val y=65f+row*19f
                    poly(0xff3f4864.toInt(),x-9,y,x-5,y-8,x+5,y-8,x+9,y,x+5,y+8,x-5,y+8)
                    line(x-5,y-8,x+5,y-8,accent,1.6f)
                }
            }
        }
        line(13f,132f,227f,132f,0xff314b60.toInt())
        fill(accent);p.typeface=Typeface.MONOSPACE;p.textSize=9f;c.drawText("AP-"+(type.ordinal+1).toString().padStart(2,'0'),14f,144f,p)
        c.restore()
    }
}
