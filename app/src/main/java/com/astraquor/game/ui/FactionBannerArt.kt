package com.astraquor.game.ui

import android.graphics.*
import android.view.View
import android.widget.ImageView
import android.widget.FrameLayout
import com.astraquor.game.model.GalaxyOwner
import com.astraquor.game.model.Catalog

/** Render the original, full-resolution race poster crops without stretching them. */
internal class FactionBannerArt(private val t:Theme) {
    private val atlas by lazy { t.c.assets.open("art/faction_banner_atlas.jpg").use{requireNotNull(BitmapFactory.decodeStream(it))} }
    private val pirate by lazy { t.c.assets.open("art/pirate_banner.jpg").use{requireNotNull(BitmapFactory.decodeStream(it))} }
    private val crops=mutableMapOf<Int,Bitmap>()
    fun bitmap(index:Int):Bitmap?{
        if(index==4)return pirate
        if(index !in 0..3)return null
        return crops.getOrPut(index){
            val image=atlas
            val left=intArrayOf(26,407,779,1151)[index]
            val right=intArrayOf(397,768,1141,1519)[index]
            // Pixel coordinates of the four original banners (1536 x 1152).
            val x=left*image.width/1536;val y=165*image.height/1152
            Bitmap.createBitmap(image,x,y,(right-left)*image.width/1536,820*image.height/1152)
        }
    }
    fun view(index:Int,select:()->Unit):FrameLayout{
        val title=if(index==4)"Пиратское объединение" else Catalog.factions[index].name
        val color=if(index==4)GalaxyOwner.PIRATE.colour else Catalog.factions[index].color
        val root=FrameLayout(t.c).apply{background=t.panel(0xff09131c.toInt(),color);setPadding(t.dp(1),t.dp(1),t.dp(1),t.dp(1));contentDescription=title;isClickable=true;setOnClickListener{select()}}
        if(index==4)root.addView(PiratePoster(t,pirate),FrameLayout.LayoutParams(-1,-1))
        else root.addView(ImageView(t.c).apply{setImageBitmap(bitmap(index));scaleType=ImageView.ScaleType.FIT_CENTER},FrameLayout.LayoutParams(-1,-1))
        return root
    }
}

/** Same tall illustrated format as the four original banners. The nameplate
 * is drawn into the poster rather than adding a separate widget to the layout. */
private class PiratePoster(t:Theme,private val art:Bitmap):View(t.c){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val frame=Path()
    private val crest=VektarBadge(0xffffbf80.toInt(),4)
    private val src=Rect()
    private val target=RectF(0f,0f,371f,820f)
    private val outlineColor=0xffeaa160.toInt()
    private val ivory=0xffffe0ac.toInt()
    private val shade=LinearGradient(0f,570f,0f,820f,
        intArrayOf(0x000c0b0a,0xd91c100b.toInt(),0xff100d0b.toInt()),floatArrayOf(0f,.6f,1f),Shader.TileMode.CLAMP)
    private val plateShade=LinearGradient(0f,715f,0f,810f,
        intArrayOf(0x99332116.toInt(),0xf215100d.toInt(),0xff21140d.toInt()),null,Shader.TileMode.CLAMP)
    private val glow=LinearGradient(0f,0f,371f,0f,
        intArrayOf(0xff673b23.toInt(),0xffe9a367.toInt(),0xffffd4a0.toInt(),0xffe9a367.toInt(),0xff673b23.toInt()),
        floatArrayOf(0f,.23f,.5f,.77f,1f),Shader.TileMode.CLAMP)
    init{
        val ratio=371f/820f
        val w=minOf(art.width,(art.height*ratio).toInt()).coerceAtLeast(1)
        val h=minOf(art.height,(art.width/ratio).toInt()).coerceAtLeast(1)
        val left=(art.width-w)/2;val top=(art.height-h)/2
        src.set(left,top,left+w,top+h)
    }
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        val scale=minOf(width/371f,height/820f)
        if(scale<=0f)return
        c.save();c.translate((width-371f*scale)/2f,(height-820f*scale)/2f);c.scale(scale,scale)
        paint.shader=null;paint.color=Color.WHITE;paint.style=Paint.Style.FILL
        c.drawBitmap(art,src,target,paint)
        paint.shader=shade;c.drawRect(0f,570f,371f,820f,paint)
        frame.reset()
        frame.moveTo(13f,741f);frame.lineTo(37f,720f);frame.lineTo(133f,720f)
        frame.lineTo(148f,705f);frame.lineTo(223f,705f);frame.lineTo(238f,720f)
        frame.lineTo(334f,720f);frame.lineTo(358f,741f);frame.lineTo(358f,783f)
        frame.lineTo(334f,804f);frame.lineTo(230f,804f);frame.lineTo(220f,812f)
        frame.lineTo(151f,812f);frame.lineTo(141f,804f);frame.lineTo(37f,804f);frame.lineTo(13f,783f);frame.close()
        paint.shader=plateShade;c.drawPath(frame,paint)
        paint.shader=glow;paint.style=Paint.Style.STROKE;paint.strokeWidth=4.2f;paint.alpha=65;c.drawPath(frame,paint)
        paint.strokeWidth=1.5f;paint.alpha=255;c.drawPath(frame,paint)
        paint.shader=null;paint.style=Paint.Style.FILL
        crest.setBounds(152,669,219,736);crest.draw(c)
        tracked(c,"ПИРАТСКОЕ",762f,24f,3.0f)
        tracked(c,"ОБЪЕДИНЕНИЕ",791f,24f,2.2f)
        paint.color=outlineColor;paint.strokeWidth=1f;c.drawLine(153f,807f,218f,807f,paint)
        c.restore()
    }
    private fun tracked(c:Canvas,value:String,y:Float,size:Float,gap:Float){
        paint.typeface=Typeface.create("sans-serif-medium",Typeface.NORMAL);paint.textSize=size;paint.color=ivory
        paint.textAlign=Paint.Align.LEFT
        val total=value.sumOf{paint.measureText(it.toString()).toDouble()}.toFloat()+gap*(value.length-1)
        var x=(371f-total)/2
        for(ch in value){val text=ch.toString();c.drawText(text,x,y,paint);x+=paint.measureText(text)+gap}
    }
}
