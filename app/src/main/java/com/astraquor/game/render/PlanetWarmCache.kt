package com.astraquor.game.render

import com.astraquor.game.model.GalaxyCatalog
import java.util.LinkedHashMap

/** CPU maps only; GL textures remain owned by AltairSky. */
internal class PlanetWarmCache {
    private data class Key(val seed:Int,val width:Int,val cloudWidth:Int)
    private data class Entry(val system:Int,val maps:PlanetMaps.Maps,val bytes:Long)
    private val entries=LinkedHashMap<Key,Entry>(16,.75f,true)
    private var allowed=emptySet<Int>()
    private var bytes=0L
    private fun budget():Long {
        val r=Runtime.getRuntime()
        val free=r.maxMemory()-(r.totalMemory()-r.freeMemory())
        return minOf(r.maxMemory()/16, (free-32L*1024*1024).coerceAtLeast(0L)/4)
    }
    @Synchronized fun retain(sector:String){
        allowed=(GalaxyCatalog.neighbours(sector).map{it.id}+GalaxyCatalog.get(sector).id).toSet()
        val iterator=entries.entries.iterator()
        while(iterator.hasNext()){
            val e=iterator.next().value
            if(e.system !in allowed){bytes-=e.bytes;iterator.remove()}
        }
        trim(budget())
    }
    private fun trim(limit:Long){
        val iterator=entries.entries.iterator()
        while(bytes>limit&&iterator.hasNext()){
            bytes-=iterator.next().value.bytes
            iterator.remove()
        }
    }
    @Synchronized fun contains(profile:PlanetAppearance.Profile,width:Int,cloudWidth:Int)=entries.containsKey(Key(profile.seed,width,cloudWidth))
    @Synchronized fun take(profile:PlanetAppearance.Profile,width:Int,cloudWidth:Int):PlanetMaps.Maps? {
        val entry=entries.remove(Key(profile.seed,width,cloudWidth))?:return null
        bytes-=entry.bytes
        return entry.maps
    }
    @Synchronized fun offer(system:Int,profile:PlanetAppearance.Profile,width:Int,cloudWidth:Int,maps:PlanetMaps.Maps){
        if(system !in allowed)return
        val size=maps.surface.rgba.size.toLong()+(maps.clouds?.rgba?.size?:0)
        val limit=budget()
        if(size>limit)return
        val key=Key(profile.seed,width,cloudWidth)
        entries.remove(key)?.let{bytes-=it.bytes}
        entries[key]=Entry(system,maps,size)
        bytes+=size
        trim(limit)
    }
    data class Stats(val entries:Int,val bytes:Long,val budget:Long,val systems:Int)
    @Synchronized fun stats()=Stats(entries.size,bytes,budget(),entries.values.map{it.system}.distinct().size)
    @Synchronized fun canFit(width:Int,cloudWidth:Int):Boolean {
        val size=2L*width*width+2L*cloudWidth*cloudWidth
        return bytes+size<=budget()
    }
    @Synchronized fun clear(){entries.clear();bytes=0;allowed=emptySet()}
}
