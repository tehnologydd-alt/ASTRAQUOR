package com.astraquor.game.ui

import android.graphics.*
import android.view.View
import com.astraquor.game.model.ShieldGenerator
import kotlin.math.min

/** Offline native equipment illustrations, with distinct geometry for each type. */
class ShieldGeneratorPreview(private val t:Theme,private val type:ShieldGenerator):View(t.c){
    private val artwork=EquipmentArt.load(t,"shield",type)
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val path=Path()
    private val accent=when(type){
        ShieldGenerator.BASIC->0xff54c9ff.toInt()
        ShieldGenerator.BALANCED->0xff73a4ff.toInt()
        ShieldGenerator.RAPID->0xff51f0d1.toInt()
        ShieldGenerator.HEAVY->0xffffbb57.toInt()
        ShieldGenerator.EFFICIENT->0xffb99bff.toInt()
    }
    init{contentDescription="Внешний вид генератора: "+type.label}
    companion object{
        fun role(type:ShieldGenerator)=when(type){
            ShieldGenerator.BASIC->"Штатная защита"
            ShieldGenerator.BALANCED->"Сбалансированная защита"
            ShieldGenerator.RAPID->"Быстрое восстановление"
            ShieldGenerator.HEAVY->"Максимальная ёмкость"
            ShieldGenerator.EFFICIENT->"Экономия энергии"
        }
    }
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas)
        if(width<=0||height<=0)return
        if(EquipmentArt.draw(canvas,width,height,artwork))return
        val scale=min(width/240f,height/150f)
        canvas.save();canvas.translate((width-240f*scale)/2,(height-150f*scale)/2);canvas.scale(scale,scale)
        fun fill(color:Int){p.shader=null;p.style=Paint.Style.FILL;p.color=color}
        fun poly(color:Int,vararg xy:Float){
            path.reset();path.moveTo(xy[0],xy[1]);for(i in 2 until xy.size step 2)path.lineTo(xy[i],xy[i+1]);path.close()
            fill(color);canvas.drawPath(path,p)
            p.style=Paint.Style.STROKE;p.strokeWidth=.65f;p.color=0xff91a4b5.toInt();canvas.drawPath(path,p);p.style=Paint.Style.FILL
        }
        fun line(x:Float,y:Float,x2:Float,y2:Float,color:Int,w:Float=1f){
            fill(color);p.strokeWidth=w;canvas.drawLine(x,y,x2,y2,p)
        }
        fun block(x:Float,y:Float,w:Float,h:Float,d:Float,light:Int=0xff8799ab.toInt()){
            poly(0xff344554.toInt(),x+w,y,x+w+d,y-d*.53f,x+w+d,y+h-d*.53f,x+w,y+h)
            poly(light,x,y,x+d,y-d*.53f,x+w+d,y-d*.53f,x+w,y)
            poly(0xff536676.toInt(),x,y,x+w,y,x+w,y+h,x,y+h)
            line(x+3,y+2,x+w-3,y+2,0xffb4c7d7.toInt())
            for(k in 0..3){fill(0xff192935.toInt());canvas.drawCircle(x+4+k*(w-8)/3,y+h-4,1.4f,p)}
        }
        fun glow(x:Float,y:Float,r:Float){
            p.style=Paint.Style.FILL;p.shader=RadialGradient(x,y,r,intArrayOf(0xccffffff.toInt(),accent,accent and 0x00ffffff),floatArrayOf(0f,.23f,1f),Shader.TileMode.CLAMP)
            canvas.drawCircle(x,y,r,p);p.shader=null
        }
        fun ring(x:Float,y:Float,rx:Float,ry:Float,thick:Float){
            val rect=RectF(x-rx,y-ry,x+rx,y+ry)
            fill(0xff172b39.toInt());canvas.drawOval(rect,p)
            p.style=Paint.Style.STROKE;p.strokeWidth=thick;p.color=0xff738c9d.toInt();canvas.drawOval(rect,p)
            p.strokeWidth=2f;p.color=accent;canvas.drawOval(rect,p);p.style=Paint.Style.FILL
            glow(x,y,min(rx,ry)*.72f)
        }
        fun vents(x:Float,y:Float,n:Int){for(i in 0 until n)line(x+i*6,y,x+i*6,y+10,0xff182b38.toInt(),3f)}
        fill(0xff091723.toInt());canvas.drawRoundRect(RectF(1f,1f,239f,149f),8f,8f,p)
        for(i in 1..7)line(8f,i*19f,232f,i*19f,0x1644b0df)
        fill(0x66101822);canvas.drawOval(RectF(35f,103f,210f,139f),p)
        when(type){
            ShieldGenerator.BASIC->{
                block(57f,68f,119f,40f,18f)
                block(78f,49f,74f,37f,14f)
                ring(116f,67f,25f,16f,7f);vents(66f,92f,7)
            }
            ShieldGenerator.BALANCED->{
                block(40f,77f,146f,33f,17f)
                block(63f,56f,99f,37f,18f)
                ring(88f,72f,20f,18f,6f);ring(136f,72f,20f,18f,6f)
                block(102f,45f,25f,16f,10f);line(67f,100f,160f,100f,accent,3f)
            }
            ShieldGenerator.RAPID->{
                block(44f,88f,141f,22f,15f)
                block(52f,62f,24f,34f,14f);block(163f,62f,24f,34f,14f)
                block(72f,69f,90f,22f,14f,0xffb4c4d0.toInt())
                for(i in 0..5)ring(79f+i*14f,76f,8f,25f,4f)
                glow(124f,76f,24f);line(68f,103f,166f,103f,accent,2f)
            }
            ShieldGenerator.HEAVY->{
                block(33f,64f,161f,52f,23f)
                block(44f,45f,139f,56f,21f)
                block(55f,35f,32f,62f,14f);block(146f,35f,32f,62f,14f)
                ring(116f,70f,30f,30f,9f)
                vents(55f,104f,17);line(62f,39f,80f,39f,accent,3f);line(152f,39f,170f,39f,accent,3f)
            }
            ShieldGenerator.EFFICIENT->{
                block(48f,84f,137f,25f,17f)
                block(70f,44f,87f,51f,16f)
                poly(0xff7b8fa5.toInt(),82f,44f,114f,22f,150f,42f,155f,85f,113f,103f,76f,82f)
                ring(115f,63f,26f,27f,7f);ring(115f,63f,12f,13f,3f)
                for(i in 0..3){line(55f,78f+i*5f,70f,78f+i*5f,accent,1.7f);line(163f,78f+i*5f,181f,78f+i*5f,accent,1.7f)}
            }
        }
        line(13f,132f,227f,132f,0xff314b60.toInt())
        fill(accent);p.typeface=Typeface.MONOSPACE;p.textSize=9f;canvas.drawText("SG-"+(type.ordinal+1).toString().padStart(2,'0'),14f,144f,p)
        canvas.restore()
    }
}
