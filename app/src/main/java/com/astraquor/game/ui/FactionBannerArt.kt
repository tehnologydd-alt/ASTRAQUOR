package com.astraquor.game.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.widget.ImageView
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.view.Gravity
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
        root.addView(ImageView(t.c).apply{setImageBitmap(bitmap(index));scaleType=ImageView.ScaleType.FIT_CENTER},FrameLayout.LayoutParams(-1,-1))
        if(index==4){
            val label=t.column().apply{background=t.panel(0xee17120f.toInt(),color);gravity=Gravity.CENTER;setPadding(t.dp(3),t.dp(3),t.dp(3),t.dp(4))}
            label.addView(ImageView(t.c).apply{setImageDrawable(galaxyOwnerBadge(GalaxyOwner.PIRATE))},LinearLayout.LayoutParams(t.dp(28),t.dp(28)))
            label.addView(t.text("ПИРАТСКОЕ\nОБЪЕДИНЕНИЕ",11f,color,true).apply{gravity=Gravity.CENTER;maxLines=2})
            root.addView(label,FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM))
        }
        return root
    }
}
