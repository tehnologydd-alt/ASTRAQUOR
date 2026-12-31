package com.astraquor.game.model

/** A guide is independent of the permanent green ENTRY/red EXIT sign. */
data class StationGuide(val internal:Boolean,val number:Int,val exit:Boolean=false,val step:Int=0){
    val materialId get()="STATION_GUIDE_"+(if(internal)"H" else "D")+"_"+number+"_"+(if(exit)"OUT" else "IN")+(if(step>0)"_"+step else "")
    fun key(station:Int)=Triple(station,internal,number)
    companion object{
        fun fromMaterialId(id:String):StationGuide?{
            if(!id.startsWith("STATION_GUIDE_"))return null
            val fields=id.removePrefix("STATION_GUIDE_").split('_')
            if(fields.size !in 3..4||fields[0] !in listOf("H","D")||fields[2] !in listOf("IN","OUT"))return null
            val number=fields[1].toIntOrNull()?.takeIf{it>0}?:return null
            val step=if(fields.size==4)fields[3].toIntOrNull()?.takeIf{it in 1..8}?:return null else 0
            return StationGuide(fields[0]=="H",number,fields[2]=="OUT",step)
        }
    }
}
enum class LandingColour(val rgb:Int){STANDBY(0xffffff),CLEARED(0x18ed08),BLOCKED(0xff171d)}
enum class PortOperation{ARRIVAL,OCCUPIED,DEPARTURE,BLOCKED}
data class PortSignal(val entrance:LandingColour,val exit:LandingColour){
    fun colour(guide:StationGuide)=if(guide.exit)exit else entrance
    /** Exterior docks reuse the same two strips in both directions. */
    fun displayColour(guide:StationGuide):LandingColour{
        if(entrance==LandingColour.CLEARED&&exit==LandingColour.STANDBY)return LandingColour.STANDBY
        if(guide.internal)return colour(guide)
        return if(entrance==LandingColour.CLEARED||exit==LandingColour.CLEARED)LandingColour.CLEARED else entrance
    }
    fun intensity(guide:StationGuide,time:Float):Float{
        val colour=displayColour(guide)
        if(colour==LandingColour.STANDBY)return .86f
        val active=colour==LandingColour.CLEARED
        val outbound=if(guide.internal)guide.exit else exit==LandingColour.CLEARED
        val index=guide.step.coerceIn(1,8)
        // Red warns with simultaneous pulses from both ends towards the midline.
        // Green keeps its original one-way arrival/departure motion.
        val delay=if(active)(if(outbound)index-1 else 8-index)*.18f
            else minOf(index-1,8-index)*.18f
        val period=if(active)2.1f else 1.35f
        val width=if(active).64f else .64f
        val t=((time-delay)%period+period)%period
        if(t>=width)return 0f
        val wave=kotlin.math.sin(kotlin.math.PI*t/width).toFloat()
        return wave*wave
    }
    companion object{
        val IDLE=PortSignal(LandingColour.STANDBY,LandingColour.STANDBY)
        fun forOperation(operation:PortOperation)=when(operation){
            PortOperation.ARRIVAL->PortSignal(LandingColour.CLEARED,LandingColour.BLOCKED)
            PortOperation.OCCUPIED,PortOperation.BLOCKED->PortSignal(LandingColour.BLOCKED,LandingColour.BLOCKED)
            PortOperation.DEPARTURE->PortSignal(LandingColour.BLOCKED,LandingColour.CLEARED)
        }
    }
}

/** Stateless inputs from the authoritative port reservation phases; a brief
 * clearing indication on release is the only timer, never grants a berth. */
class StationLandingSignals{
    private var previous=emptySet<Triple<Int,Boolean,Int>>()
    private val released=mutableMapOf<Triple<Int,Boolean,Int>,Float>()
    var snapshot:Map<Triple<Int,Boolean,Int>,PortSignal> = emptyMap()
        private set
    fun reset(){previous=emptySet();released.clear();snapshot=emptyMap()}
    fun update(dt:Float,operations:Map<Triple<Int,Boolean,Int>,PortOperation>){
        val seconds=if(dt.isFinite())dt.coerceAtLeast(0f) else 0f
        for(entry in released.entries)entry.setValue(entry.value-seconds)
        released.entries.removeAll{it.value<=0f||it.key in operations}
        for(key in previous-operations.keys)released[key]=RELEASE_SECONDS
        val out=mutableMapOf<Triple<Int,Boolean,Int>,PortSignal>()
        for(key in released.keys)out[key]=PortSignal(LandingColour.CLEARED,LandingColour.STANDBY)
        for((key,operation) in operations)out[key]=PortSignal.forOperation(operation)
        snapshot=out.toMap()
        previous=operations.keys.toSet()
    }
    companion object{
        const val RELEASE_SECONDS=3f
        fun operations(contacts:List<TrafficContact>,playerPort:TrafficPort?,playerPhase:DockingPilot.Phase,paused:Boolean):Map<Triple<Int,Boolean,Int>,PortOperation>{
            val result=mutableMapOf<Triple<Int,Boolean,Int>,PortOperation>()
            for(c in contacts){
                if(c.hullFraction<=0f)continue
                // Transit and mining do not occupy the berth. Port labels are
                // generated from the same TrafficPort key as the station mesh.
                val phase=when(c.phase){
                    TrafficPhase.APPROACH->if(c.waiting)PortOperation.BLOCKED else PortOperation.ARRIVAL
                    TrafficPhase.SERVICE->PortOperation.OCCUPIED
                    TrafficPhase.DEPARTURE->if(c.waiting)PortOperation.BLOCKED else PortOperation.DEPARTURE
                    else->continue
                }
                val number=c.portLabel.substringAfterLast(' ').toIntOrNull()?.takeIf{it>0}?:continue
                val key=Triple(c.station,c.hull.size.internal,number)
                // Defensive priority: conflicting arrivals are never cleared.
                result[key]=if(key in result)PortOperation.BLOCKED else phase
            }
            if(playerPort!=null&&playerPhase!=DockingPilot.Phase.OFF){
                result[playerPort.key]=if(paused||playerPort.key in result)PortOperation.BLOCKED else when(playerPhase){
                    DockingPilot.Phase.BRAKING,DockingPilot.Phase.APPROACH->PortOperation.ARRIVAL
                    DockingPilot.Phase.DOCKED->PortOperation.OCCUPIED
                    DockingPilot.Phase.DEPARTURE->PortOperation.DEPARTURE
                    DockingPilot.Phase.OFF->PortOperation.BLOCKED
                }
            }
            return result.toMap()
        }
    }
}
