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
    private val pirate by lazy { t.c.assets.open("art/pirate_banner_final.jpg").use{requireNotNull(BitmapFactory.decodeStream(it))} }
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

/** The approved artwork already contains its matching nameplate. Keep its
 * entire lower frame visible and align it with the original portrait cards. */
private class PiratePoster(t:Theme,private val art:Bitmap):View(t.c){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val target=RectF()
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        val scale=minOf(width/371f,height/820f)
        if(scale<=0f)return
        val w=371f*scale;val h=820f*scale
        target.set((width-w)/2f,(height-h)/2f,(width+w)/2f,(height+h)/2f)
        c.drawBitmap(art,null,target,paint)
    }
}
