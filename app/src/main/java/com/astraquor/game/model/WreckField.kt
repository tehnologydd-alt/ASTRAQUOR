package com.astraquor.game.model

/** Persistent wrecks are separate from free cargo, live traffic and station economy. */
class WreckField{
    enum class Kind { SHIP, STATION }
    data class Wreck(val id:Int,val sector:Int,val kind:Kind,val name:String,val position:TrafficPoint,
        val length:Float,val faction:Int,val yaw:Float,val pitch:Float,val researched:Boolean=false,val salvageId:Int?=null)
    companion object{
        const val RESEARCH_RANGE=5000.0
        const val MAX_SHIPS_PER_SECTOR=48
        private val abandonedSites by lazy{
            // Disused installations do not replace any functioning station or story anomaly.
            GalaxyCatalog.systems.filter{it.id>=6&&it.stations.isEmpty()&&it.researchSites.isEmpty()&&it.pirateBase==null}
                .sortedWith(compareBy<GalaxySystem>{it.initialOwner!=GalaxyOwner.NEUTRAL}.thenByDescending{it.id}).take(3)
        }
    }
    private val entries=mutableListOf<Wreck>()
    private var nextId=1
    init{reset()}
    fun reset(){
        entries.clear();nextId=1
        for((i,system) in abandonedSites.withIndex()){
            entries.add(Wreck(nextId++,system.id,Kind.STATION,"Заброшенная станция",
                TrafficPoint(12000.0+i*1800.0,3200.0,8500.0-i*1600.0),540f+i*100f,
                (system.stationFaction?:2).coerceIn(0,3),i*37f,8f-i*6f))
        }
    }
    fun all(sector:Int)=entries.filter{it.sector==sector}
    fun nearby(sector:Int,origin:TrafficPoint,range:Double)=entries.asSequence().filter{it.sector==sector}
        .map{it to it.position.distance(origin)}.filter{it.second<=range}.sortedBy{it.second}.map{it.first}.toList()
    fun ship(sector:Int,name:String,position:TrafficPoint,length:Float,faction:Int,yaw:Float,pitch:Float):Int?{
        if(sector !in GalaxyCatalog.systems.indices||!length.isFinite()||length<=0||!yaw.isFinite()||!pitch.isFinite()||
            !position.x.isFinite()||!position.y.isFinite()||!position.z.isFinite())return null
        val local=entries.filter{it.sector==sector&&it.kind==Kind.SHIP}
        if(local.size>=MAX_SHIPS_PER_SECTOR)entries.remove(local.firstOrNull{it.researched}?:local.first())
        val id=nextId++
        entries.add(Wreck(id,sector,Kind.SHIP,name.replace('|',' ').replace(';',' ').replace(':',' ').take(100),
            position,length.coerceIn(5f,5000f),faction.coerceIn(0,3),yaw,pitch))
        return id
    }
    fun find(sector:Int,id:Int)=entries.firstOrNull{it.sector==sector&&it.id==id}
    /** Once researched, a site never issues a second salvage cache. */
    fun research(sector:Int,id:Int,origin:TrafficPoint,accept:(Wreck)->Boolean):Boolean{
        val index=entries.indexOfFirst{it.sector==sector&&it.id==id}
        if(index<0)return false
        val w=entries[index]
        if(w.researched||w.position.distance(origin)>RESEARCH_RANGE||!accept(w))return false
        entries[index]=w.copy(researched=true)
        return true
    }
    fun linkSalvage(sector:Int,id:Int,cargoId:Int){
        val index=entries.indexOfFirst{it.sector==sector&&it.id==id&&it.researched}
        if(index>=0)entries[index]=entries[index].copy(salvageId=cargoId)
    }
    fun removeCollected(sector:Int,cargoId:Int){entries.removeAll{it.sector==sector&&it.researched&&it.salvageId==cargoId}}
    /** Recover legacy associations only when the remaining cache is unambiguous. */
    fun reconcileSalvage(cargo:CargoDebris){
        val claimed=entries.mapNotNull{it.salvageId}.toMutableSet()
        for(w in entries.toList()){
            if(!w.researched)continue
            val local=cargo.contacts(w.sector)
            if(w.salvageId!=null){
                if(local.none{it.id==w.salvageId})entries.remove(w)
                continue
            }
            val expected=salvage(w)
            val matches=local.filter{it.position==w.position&&it.lots.all{(item,n)->n<=expected[item.ordinal]}}
            if(matches.isEmpty())entries.remove(w)
            else if(matches.size==1&&claimed.add(matches[0].id))linkSalvage(w.sector,w.id,matches[0].id)
        }
    }
    fun salvage(w:Wreck):IntArray{
        val n=(w.length/100f).toInt().coerceIn(1,8)
        val bonus=if(w.kind==Kind.STATION)2 else 1
        return IntArray(CargoItem.values().size).apply{
            this[CargoItem.CHIP.ordinal]=n*bonus*2
            this[CargoItem.CONTROL.ordinal]=bonus
            this[CargoItem.FRAME.ordinal]=n*bonus
        }
    }
    fun encode()=nextId.toString()+"|"+entries.joinToString(";"){w->
        listOf(w.id,w.sector,w.kind.name,w.name,w.position.x,w.position.y,w.position.z,w.length,w.faction,w.yaw,w.pitch,if(w.researched)1 else 0,w.salvageId?:0).joinToString(":")
    }
    fun restore(value:String?):Boolean{
        if(value==null){reset();return true}
        val parts=value.split('|',limit=2);if(parts.size!=2)return false
        val next=parts[0].toIntOrNull()?.takeIf{it>0}?:return false
        val loaded=mutableListOf<Wreck>();val ids=hashSetOf<Int>()
        if(parts[1].isNotEmpty())for(row in parts[1].split(';')){
            val f=row.split(':');if(f.size!=12&&f.size!=13)return false
            val id=f[0].toIntOrNull()?.takeIf{it in 1 until next&&ids.add(it)}?:return false
            val sector=f[1].toIntOrNull()?.takeIf{it in GalaxyCatalog.systems.indices}?:return false
            val kind=Kind.values().firstOrNull{it.name==f[2]}?:return false
            val xyz=(4..6).map{f[it].toDoubleOrNull()?.takeIf{v->v.isFinite()}?:return false}
            val len=f[7].toFloatOrNull()?.takeIf{it.isFinite()&&it in 5f..5000f}?:return false
            val faction=f[8].toIntOrNull()?.takeIf{it in 0..3}?:return false
            val yaw=f[9].toFloatOrNull()?.takeIf{it.isFinite()}?:return false
            val pitch=f[10].toFloatOrNull()?.takeIf{it.isFinite()}?:return false
            val researched=when(f[11]){"0"->false;"1"->true;else->return false}
            loaded.add(Wreck(id,sector,kind,f[3],TrafficPoint(xyz[0],xyz[1],xyz[2]),len,faction,yaw,pitch,researched,f.getOrNull(12)?.toIntOrNull()?.takeIf{it>0}))
        }
        entries.clear();entries.addAll(loaded);nextId=next;return true
    }
}
