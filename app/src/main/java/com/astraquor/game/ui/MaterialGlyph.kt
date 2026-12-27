package com.astraquor.game.ui
import android.graphics.*
import android.view.View
import com.astraquor.game.model.*
/** Shared offline item artwork. Missing images keep the original vector fallback. */
private object ItemArtCache{
    private val loaded=mutableMapOf<CargoItem,Bitmap?>()
    @Synchronized fun get(context:android.content.Context,item:CargoItem):Bitmap?{
        if(loaded.containsKey(item))return loaded[item]
        val path="art/items/"+item.name.lowercase(java.util.Locale.ROOT)+".png"
        val bitmap=try{context.assets.open(path).use{BitmapFactory.decodeStream(it)}}catch(_:java.io.IOException){null}
        loaded[item]=bitmap
        return bitmap
    }
}
class MaterialGlyph(t:Theme,private val item:CargoItem):View(t.c){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG);private val path=Path()
    private val bitmap=CraftIcons.get(item)?:ItemArtCache.get(t.c,item)
    private val destination=RectF()
    init{contentDescription=item.label}
    override fun onDraw(c:Canvas){
        if(width<=0||height<=0)return
        if(item.ordinal>=CargoItem.MISSILE_LIGHT.ordinal&&item.ordinal<=CargoItem.MISSILE_EMP.ordinal){drawMissileCard(c,width,height,item.ordinal-CargoItem.MISSILE_LIGHT.ordinal,p);return}
        bitmap?.let{art->
            val scale=minOf(width.toFloat()/art.width,height.toFloat()/art.height)
            val w=art.width*scale;val h=art.height*scale
            destination.set((width-w)/2,(height-h)/2,(width+w)/2,(height+h)/2)
            p.color=Color.WHITE;p.alpha=255;p.isFilterBitmap=true
            c.drawBitmap(art,null,destination,p)
            return
        }
        val z=kotlin.math.min(width,height)/32f;if(z<=0)return
        c.save();c.translate((width-32*z)/2,(height-32*z)/2);c.scale(z,z)
        val accent=when(item.group){CargoGroup.IRON->0xffb98258.toInt();CargoGroup.NICKEL->0xffb5c5d4.toInt();CargoGroup.COBALT->0xff658dce.toInt();CargoGroup.COPPER->0xffd58a43.toInt();CargoGroup.SILICON->0xff9ac7cb.toInt();CargoGroup.ASTRAQUOR->0xffbd86f5.toInt();CargoGroup.REFINED->0xffa3b6cc.toInt();CargoGroup.COMPONENTS->0xffe5ad63.toInt();CargoGroup.PRODUCTS->0xff6cd7b4.toInt()}
        fun poly(color:Int,vararg v:Float){path.reset();path.moveTo(v[0],v[1]);for(i in 2 until v.size step 2)path.lineTo(v[i],v[i+1]);path.close();p.style=Paint.Style.FILL;p.color=color;c.drawPath(path,p)}
        if(item.group.ordinal<6){
            poly(0xff263443.toInt(),3f,22f,8f,10f,17f,4f,26f,11f,30f,24f,18f,29f,7f,27f)
            poly(accent,8f,10f,17f,4f,21f,16f,11f,21f)
            poly(accent,21f,16f,26f,11f,30f,24f,18f,29f)
            poly(0xffe1e7ed.toInt(),8f,10f,17f,4f,14f,12f)
        }else{
            poly(0xff344353.toInt(),3f,10f,16f,3f,29f,10f,29f,23f,16f,30f,3f,23f)
            poly(accent,3f,10f,16f,3f,29f,10f,16f,17f)
            p.color=accent;p.strokeWidth=1.5f;c.drawLine(16f,17f,16f,30f,p)
        };c.restore()
    }
}

/** Compact visual inventory of a survey contact; quantities preserve the scanner's uncertainty. */
internal fun resourceTiles(t:Theme,parent:android.widget.LinearLayout,entries:List<Pair<CargoItem,String>>,emphasized:Set<CargoItem> = emptySet()){
    entries.chunked(2).forEach{group->
        val row=t.row()
        group.forEach{(item,amount)->
            val tile=t.row().apply{background=menuSurface(t);setPadding(t.dp(3),0,t.dp(3),0)}
            tile.addView(MaterialGlyph(t,item),android.widget.LinearLayout.LayoutParams(t.dp(25),t.dp(25)))
            val labels=t.column()
            labels.addView(t.text(item.label,9.5f,t.white).apply{maxLines=2})
            labels.addView(t.text(amount,11f,if(item in emphasized)t.gold else 0xffa7e65b.toInt(),true).apply{maxLines=1})
            tile.addView(labels,android.widget.LinearLayout.LayoutParams(0,-2,1f))
            row.addView(tile,android.widget.LinearLayout.LayoutParams(0,t.compactHeight(40,35),1f).apply{setMargins(t.dp(1),t.dp(1),t.dp(1),t.dp(1))})
        }
        if(group.size==1)row.addView(View(t.c),android.widget.LinearLayout.LayoutParams(0,1,1f))
        parent.addView(row)
    }
}
