package com.astraquor.game.ui

import android.graphics.*
import android.view.View

/** A continuous, fictional blueprint. Each missing fragment is an opaque numbered cover. */
internal class HorizonBlueprintView(private val t:Theme,private val acquired:Set<Int>):View(t.c){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    private val ink=0xff7bdfff.toInt()
    private val dim=0xff386b83.toInt()
    private val dark=0xff091c29.toInt()
    init{contentDescription="Чертёж двигателя Горизонт: открыто "+acquired.size+" из 30 фрагментов"}
    private fun fill(color:Int){p.style=Paint.Style.FILL;p.color=color;p.shader=null}
    private fun stroke(color:Int,width:Float=1.5f){p.style=Paint.Style.STROKE;p.color=color;p.strokeWidth=width;p.shader=null}
    private fun line(c:Canvas,x1:Float,y1:Float,x2:Float,y2:Float,color:Int=ink,width:Float=1.5f){
        stroke(color,width);c.drawLine(x1,y1,x2,y2,p)
    }
    private fun poly(c:Canvas,points:FloatArray,color:Int,edge:Int=ink){
        val path=Path().apply{
            moveTo(points[0],points[1])
            for(i in 2 until points.size step 2)lineTo(points[i],points[i+1])
            close()
        }
        fill(color);c.drawPath(path,p);stroke(edge,2f);c.drawPath(path,p)
    }
    private fun label(c:Canvas,text:String,x:Float,y:Float,color:Int=ink,size:Float=12f){
        fill(color);p.textSize=size;p.typeface=Typeface.MONOSPACE;p.textAlign=Paint.Align.LEFT
        c.drawText(text,x,y,p)
    }
    private fun box(c:Canvas,l:Float,top:Float,r:Float,b:Float,color:Int=dark,edge:Int=ink){
        fill(color);c.drawRect(l,top,r,b,p);stroke(edge);c.drawRect(l,top,r,b,p)
    }
    private fun drawEngine(c:Canvas){
        c.drawColor(0xff071722.toInt())
        stroke(0xff163849.toInt(),.7f)
        for(x in 0..1000 step 20)c.drawLine(x.toFloat(),0f,x.toFloat(),300f,p)
        for(y in 0..300 step 20)c.drawLine(0f,y.toFloat(),1000f,y.toFloat(),p)
        // Orthographic side elevation — field generator, phase core, drive nozzle.
        line(c,20f,150f,980f,150f,dim,1f)
        for(x in 26..974 step 20)line(c,x.toFloat(),146f,x.toFloat(),154f,dim)
        poly(c,floatArrayOf(36f,125f,75f,86f,148f,86f,175f,56f,672f,56f,716f,84f,846f,84f,872f,102f,952f,102f,978f,122f,978f,178f,952f,198f,872f,198f,846f,216f,716f,216f,672f,244f,175f,244f,148f,214f,75f,214f,36f,175f),0xff102f40.toInt())
        // Front coupling and alignment housing.
        poly(c,floatArrayOf(36f,125f,86f,106f,142f,106f,170f,130f,170f,170f,142f,194f,86f,194f,36f,175f),0xff173e50.toInt())
        for(x in listOf(78f,103f,127f,148f)){
            line(c,x,103f,x,197f,0xff76c5de.toInt(),2f)
            line(c,x-3f,121f,x-3f,179f,dim,3f)
        }
        // Central sealed chamber and concentric field coils.
        box(c,168f,110f,727f,190f,0xff091f32.toInt())
        box(c,185f,135f,722f,165f,0xff1b566e.toInt())
        for(i in 0..5){
            val x=195f+i*90f
            poly(c,floatArrayOf(x-15,69f,x+12,69f,x+26,99f,x+26,201f,x+12,231f,x-15,231f,x-28,201f,x-28,99f),0xff174052.toInt())
            stroke(0xffa2e7ff.toInt(),2f);c.drawOval(x-19,79f,x+19,221f,p)
            stroke(0xff3c9bb7.toInt(),2f);c.drawOval(x-11,95f,x+11,205f,p)
            for(y in listOf(88f,212f)){fill(0xffe7ae59.toInt());c.drawRect(x-12,y-3,x+12,y+3,p)}
        }
        // Upper and lower distribution rails, connectors, coolant pipes.
        for(y in listOf(43f,257f)){
            box(c,154f,y-6,758f,y+6,0xff173a4d.toInt(),0xff5ea6bf.toInt())
            for(i in 0..6){
                val x=175f+i*92f
                box(c,x-8,y-10,x+8,y+10,0xff294e5e.toInt())
                line(c,x,y+(if(y<150)10 else -10),x,if(y<150)68f else 232f,ink)
            }
        }
        for(y in listOf(115f,185f)){
            line(c,178f,y,735f,y,0xff8ae3f6.toInt(),2f)
            line(c,180f,y+(if(y<150)-5 else 5),735f,y+(if(y<150)-5 else 5),dim)
        }
        // Energy regulator and stepped output assembly.
        poly(c,floatArrayOf(710f,91f,828f,91f,857f,120f,857f,180f,828f,209f,710f,209f,735f,176f,735f,124f),0xff153c50.toInt())
        for(i in 0..5){
            val x=745f+i*15
            box(c,x,112f,x+9,188f,0xff1f5063.toInt(),ink)
            line(c,x+4,120f,x+4,156f,0xffebb85c.toInt(),2f)
        }
        poly(c,floatArrayOf(846f,110f,887f,94f,936f,94f,964f,117f,964f,183f,936f,206f,887f,206f,846f,190f),0xff1d465a.toInt())
        for(x in listOf(878f,898f,923f,947f)){
            stroke(ink,2f);c.drawOval(x-8,106f,x+8,194f,p)
        }
        fill(0xff3b89ac.toInt());c.drawOval(956f,119f,978f,181f,p)
        stroke(0xffa7ecff.toInt(),2f);c.drawOval(956f,119f,978f,181f,p)
        // Connection callouts inside the upper and lower tile rows.
        label(c,"01 / ФАЗОВЫЙ ИНДУКТОР",30f,23f,size=12f)
        label(c,"02 / КАМЕРА ПОЛЯ",370f,23f,size=12f)
        label(c,"03 / ИМПУЛЬСНЫЙ БЛОК",746f,23f,size=12f)
        line(c,115f,28f,115f,84f,dim)
        line(c,480f,28f,480f,56f,dim)
        line(c,837f,28f,837f,84f,dim)
        line(c,46f,278f,970f,278f,dim)
        for(x in listOf(46f,170f,725f,970f)){line(c,x,260f,x,285f,ink)}
        label(c,"M7 / HORIZON",25f,295f,size=12f)
        label(c,"СХЕМА ПРЫЖКОВОГО КОНТУРА",365f,295f,size=12f)
        label(c,"ВИД СБОКУ",885f,295f,size=12f)
    }
    override fun onDraw(canvas:Canvas){
        val w=width.toFloat();val h=height.toFloat()
        if(w<=0||h<=0)return
        canvas.save()
        canvas.scale(w/1000f,h/300f)
        drawEngine(canvas)
        // Mask only unknown fragments. A found card disappears completely, so
        // adjoining recovered pieces form one continuous technical drawing.
        for(i in 1..30){
            if(i in acquired)continue
            val x=(i-1)%10*100f;val y=(i-1)/10*100f
            fill(0xff10212e.toInt());canvas.drawRect(x,y,x+100f,y+100f,p)
            stroke(0xff284554.toInt(),1f);canvas.drawRect(x+.5f,y+.5f,x+99.5f,y+99.5f,p)
            label(canvas,i.toString(),x+9f,y+23f,0xff7893a1.toInt(),19f)
            line(canvas,x+36f,y+47f,x+64f,y+47f,0xff2b4855.toInt())
            line(canvas,x+36f,y+53f,x+64f,y+53f,0xff2b4855.toInt())
        }
        canvas.restore()
    }
}

/** Collectible information card, with a miniature circuit layout rather than a diamond. */
internal class InformationCrystalCard(t:Theme,private val number:Int,private val acquired:Boolean):View(t.c){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    init{
        background=t.panel()
        contentDescription="Информационная карта "+number+if(acquired)" · получена" else " · не найдена"
    }
    override fun onDraw(c:Canvas){
        val w=width.toFloat();val h=height.toFloat()
        if(w<=0||h<=0)return
        val scale=minOf(w/94f,h/34f)
        c.save();c.translate((w-94f*scale)/2,(h-34f*scale)/2);c.scale(scale,scale)
        val edge=if(acquired)0xff83e6ed.toInt() else 0xff587482.toInt()
        val track=if(acquired)0xfff3bd67.toInt() else 0xff49606e.toInt()
        val outline=Path().apply{
            moveTo(6f,7f);lineTo(12f,2f);lineTo(46f,2f);lineTo(51f,7f)
            lineTo(51f,30f);lineTo(6f,30f);close()
        }
        p.style=Paint.Style.FILL;p.color=if(acquired)0xff164e5b.toInt() else 0xff152833.toInt();c.drawPath(outline,p)
        p.style=Paint.Style.STROKE;p.strokeWidth=1.2f;p.color=edge;c.drawPath(outline,p)
        p.style=Paint.Style.FILL;p.color=track
        for(x in 12..44 step 5)c.drawRect(x.toFloat(),27f,x+2f,30f,p)
        p.strokeWidth=1.1f;p.style=Paint.Style.STROKE
        for(y in listOf(9f,16f,23f)){
            val path=Path().apply{moveTo(11f,y);lineTo(17f,y);lineTo(21f,16f);lineTo(30f,16f);lineTo(37f,y);lineTo(46f,y)}
            c.drawPath(path,p)
        }
        p.style=Paint.Style.FILL;p.color=if(acquired)0xff0a2434.toInt() else 0xff0d1c25.toInt()
        c.drawRoundRect(21f,9f,36f,23f,2f,2f,p)
        p.style=Paint.Style.STROKE;p.color=edge;c.drawRoundRect(21f,9f,36f,23f,2f,2f,p)
        p.style=Paint.Style.FILL;p.color=edge
        for(i in 0..3){c.drawRect(22f+i*4,7f,23f+i*4,9f,p);c.drawRect(22f+i*4,23f,23f+i*4,25f,p)}
        c.drawCircle(28.5f,16f,2.5f,p)
        p.textAlign=Paint.Align.CENTER;p.textSize=18f;p.typeface=Typeface.create(Typeface.DEFAULT,Typeface.BOLD)
        c.drawText(number.toString(),73f,23f,p)
        c.restore()
    }
}
