package com.astraquor.game.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.astraquor.game.model.CrewMember
import java.util.Locale

/** Shared high-detail portraits; thumbnails and dossiers use the same cached source.
 * Sampling is based on actual image dimensions, never a blanket fourfold reduction. */
internal object CrewPortraits {
    private val images=object:LruCache<String,Bitmap>(24*1024){
        override fun sizeOf(key:String,value:Bitmap)=(value.byteCount/1024).coerceAtLeast(1)
    }
    fun load(t:Theme,member:CrewMember):Bitmap?{
        val key=member.name.lowercase(Locale.ROOT)
        images.get(key)?.let{return it}
        val path="art/crew/"+key+".webp"
        return runCatching{
            val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
            t.c.assets.open(path).use{BitmapFactory.decodeStream(it,null,bounds)}
            var sample=1
            while(bounds.outWidth/(sample*2)>=600&&bounds.outHeight/(sample*2)>=600)sample*=2
            val bitmap=t.c.assets.open(path).use{BitmapFactory.decodeStream(it,null,BitmapFactory.Options().apply{inSampleSize=sample;inPreferredConfig=Bitmap.Config.ARGB_8888})}
            bitmap?.also{images.put(key,it)}
        }.getOrNull()
    }
}
