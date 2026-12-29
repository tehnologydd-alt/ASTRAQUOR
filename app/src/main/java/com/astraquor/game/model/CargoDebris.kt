package com.astraquor.game.model

/** Loose cargo is independent of the ship and survives a sector change or save. */
class CargoDebris{
    companion object{ const val PICKUP_RANGE=1000.0; const val PLAYER_PICKUP_RANGE=5000.0 }
    data class Contact(val id:Int,val sector:Int,val position:TrafficPoint,val lots:Map<CargoItem,Int>)
    data class CollectionResult(val containers:Int,val units:Int)
    data class Teleport(val id:Int,val sector:Int,val position:TrafficPoint,val age:Float=0f){
        companion object{const val DURATION=1.45f}
    }
    private data class Entry(val id:Int,val sector:Int,val position:TrafficPoint,val goods:IntArray)
    private val entries=mutableListOf<Entry>()
    private var nextId=1
    fun reset(){entries.clear();nextId=1}
    private fun contact(e:Entry)=Contact(e.id,e.sector,e.position,CargoItem.values().mapNotNull{item->e.goods[item.ordinal].takeIf{it>0}?.let{item to it}}.toMap())
    fun contacts(sector:Int)=entries.filter{it.sector==sector}.map(::contact)
    fun nearby(sector:Int,origin:TrafficPoint,range:Double)=entries.asSequence().filter{it.sector==sector}
        .map{it to it.position.distance(origin)}.filter{it.second<=range}.sortedBy{it.second}.map{contact(it.first)}.toList()
    fun add(sector:Int,position:TrafficPoint,goods:IntArray):Int?{
        if(goods.size!=CargoItem.values().size||goods.none{it>0}||goods.any{it !in 0..StationEconomy.LIMIT})return null
        val id=nextId++;entries.add(Entry(id,sector,position,goods.copyOf()));return id
    }
    /** Receiver returns actual accepted units. The remainder stays at its position. */
    fun collect(id:Int,sector:Int,origin:TrafficPoint,receiver:(CargoItem,Int)->Int):Int=collect(id,sector,origin,PICKUP_RANGE,receiver)
    fun collect(id:Int,sector:Int,origin:TrafficPoint,range:Double,receiver:(CargoItem,Int)->Int):Int{
        val e=entries.firstOrNull{it.id==id&&it.sector==sector}?:return 0
        if(e.position.distance(origin)>range)return 0
        var total=0
        for(item in CargoItem.values()){
            val n=e.goods[item.ordinal]
            if(n<=0)continue
            val taken=receiver(item,n).coerceIn(0,n)
            e.goods[item.ordinal]-=taken;total+=taken
        }
        if(e.goods.all{it==0})entries.remove(e)
        return total
    }
    fun encode()=nextId.toString()+"|"+entries.joinToString(";"){e->
        listOf(e.id,e.sector,e.position.x,e.position.y,e.position.z,e.goods.joinToString(",")).joinToString(":")
    }
    fun restore(value:String?):Boolean{
        if(value==null){reset();return true}
        val parts=value.split('|',limit=2)
        if(parts.size!=2)return false
        val next=parts[0].toIntOrNull()?.takeIf{it>0}?:return false
        val restored=mutableListOf<Entry>()
        if(parts[1].isNotEmpty())for(row in parts[1].split(';')){
            val f=row.split(':');if(f.size!=6)return false
            val id=f[0].toIntOrNull()?.takeIf{it in 1 until next}?:return false
            if(restored.any{it.id==id})return false
            val sector=f[1].toIntOrNull()?.takeIf{it in GalaxyCatalog.systems.indices}?:return false
            val xyz=(2..4).map{f[it].toDoubleOrNull()?.takeIf{n->n.isFinite()}?:return false}
            val goods=CargoItem.restoreLots(f[5])?:return false
            if(goods.none{it>0})return false
            restored.add(Entry(id,sector,TrafficPoint(xyz[0],xyz[1],xyz[2]),goods))
        }
        entries.clear();entries.addAll(restored);nextId=next;return true
    }
}
enum class CargoDemand { RELEASED, REFUSED, EMPTY, UNAVAILABLE }
