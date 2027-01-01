package com.astraquor.game.model

/** Persistent observations of hull classes and station types; diplomacy remains separate. */
class FactionIntel {
    data class Hull(val origin:Int,val civilian:Boolean,val model:Int)
    private val ships=linkedSetOf<Int>()
    private val pirateShips=linkedSetOf<Int>()
    private val stations=linkedSetOf<Int>()
    var pirateKnown=false
        private set
    var pirateBaseKnown=false
        private set
    private fun hullKey(origin:Int,civilian:Boolean,model:Int)=origin*12+(if(civilian)6 else 0)+model
    fun observeShip(origin:Int,civilian:Boolean,model:Int,pirate:Boolean=false){
        if(origin !in 0..3||model !in 0..5)return
        if(pirate){pirateKnown=true;pirateShips.add(hullKey(origin,civilian,model))}
        else ships.add(hullKey(origin,civilian,model))
    }
    fun discoverPirates(){pirateKnown=true}
    fun discoverPirateBase(){pirateKnown=true;pirateBaseKnown=true}
    fun observeStation(origin:Int,kind:Int){if(origin in 0..3&&kind in 0..3)stations.add(origin*4+kind)}
    fun ships(origin:Int,civilian:Boolean)=(0..5).filter{hullKey(origin,civilian,it) in ships}
    fun stations(origin:Int)=(0..3).filter{origin*4+it in stations}
    fun pirateHulls()=pirateShips.sorted().map{Hull(it/12,it%12>=6,it%6)}
    fun reset(){ships.clear();pirateShips.clear();stations.clear();pirateKnown=false;pirateBaseKnown=false}
    fun encode()=listOf(if(pirateKnown)1 else 0,if(pirateBaseKnown)1 else 0,ships.sorted().joinToString(","),pirateShips.sorted().joinToString(","),stations.sorted().joinToString(",")).joinToString(";")
    fun restore(value:String?){
        reset()
        val p=value?.split(';')?:return
        pirateKnown=p.getOrNull(0)=="1";pirateBaseKnown=p.getOrNull(1)=="1"
        fun restoreSet(i:Int,max:Int,target:MutableSet<Int>){p.getOrNull(i)?.split(',')?.mapNotNull{it.toIntOrNull()}?.filter{it in 0..max}?.let{target.addAll(it)}}
        restoreSet(2,47,ships);restoreSet(3,47,pirateShips);restoreSet(4,15,stations)
        if(pirateBaseKnown||pirateShips.isNotEmpty())pirateKnown=true
    }
}
