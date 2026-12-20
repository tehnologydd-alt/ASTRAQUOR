package com.astraquor.game.model

/** Per-site defense cycle. Simulation seconds, not render frames or wall time. */
class RelicDefense {
    private data class Cycle(var elapsed:Float=0f,var beams:List<TrafficPoint> = emptyList(),var beamLife:Float=0f)
    private val cycles=mutableMapOf<Int,Cycle>()
    data class Visual(val remaining:Float,val attacking:Boolean,val beams:List<TrafficPoint>,val beamLife:Float)
    fun locked(id:Int)=id in cycles
    fun trigger(site:ResearchSite){if(site.kind==ResearchKind.RELIC&&!locked(site.systemId))cycles[site.systemId]=Cycle()}
    fun clear(id:Int){cycles.remove(id)}
    fun clear(){cycles.clear()}
    fun visual(id:Int):Visual?=cycles[id]?.let{Visual((LOCK_DURATION-it.elapsed).coerceAtLeast(0f),it.elapsed<ATTACK_DURATION,it.beams,it.beamLife)}
    fun inRange(site:ResearchSite,p:TrafficPoint):Boolean{
        val b=site.body
        return p.distance(TrafficPoint(b.x,b.y,b.z))-b.radius<=RANGE
    }
    /** Pulses at 0.5, 2, 3.5, 5, 6.5 seconds. Attack every local target,
     * including non-hostile craft; cooldown advances in other sectors too. */
    fun advance(dt:Float,currentId:Int?):Boolean{
        val seconds=dt.takeIf{it.isFinite()}?.coerceIn(0f,.1f)?:0f
        var fire=false
        val it=cycles.iterator()
        while(it.hasNext()){
            val (id,c)=it.next()
            val before=c.elapsed
            c.elapsed+=seconds
            c.beamLife=(c.beamLife-seconds).coerceAtLeast(0f)
            if(c.beamLife==0f)c.beams=emptyList()
            if(id==currentId&&PULSES.any{before<it&&c.elapsed>=it})fire=true
            if(c.elapsed>=LOCK_DURATION)it.remove()
        }
        return fire
    }
    fun recordBeams(id:Int,points:List<TrafficPoint>){
        cycles[id]?.let{it.beams=points.toList();it.beamLife=if(points.isEmpty())0f else .42f}
    }
    fun encode(activeId:Int?=null):String{
        val values=cycles.mapValues{it.value.elapsed}.toMutableMap()
        if(activeId!=null&&!values.containsKey(activeId))values[activeId]=0f
        return values.entries.sortedBy{it.key}.joinToString(";"){it.key.toString()+":"+it.value}
    }
    fun restore(value:String){
        clear()
        val valid=GalaxyCatalog.systems.flatMap{it.researchSites}.filter{it.kind==ResearchKind.RELIC}.map{it.systemId}.toSet()
        value.split(';').forEach{record->
            val p=record.split(':');val id=p.getOrNull(0)?.toIntOrNull();val elapsed=p.getOrNull(1)?.toFloatOrNull()
            if(id!=null&&id in valid&&elapsed!=null&&elapsed.isFinite()&&elapsed>=0f&&elapsed<LOCK_DURATION)cycles[id]=Cycle(elapsed)
        }
    }
    companion object{
        const val COOLDOWN=30f
        const val ATTACK_DURATION=8f
        const val LOCK_DURATION=ATTACK_DURATION+COOLDOWN
        const val RANGE=15_000.0
        const val DAMAGE=300
        const val DRONE_DAMAGE=35
        private val PULSES=floatArrayOf(.5f,2f,3.5f,5f,6.5f)
    }
}
