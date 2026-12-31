package com.astraquor.game.model

import kotlin.math.*
import kotlin.random.Random

/** Stable region layout; preserves system IDs and ownership. */
object CosmicRegions {
    enum class Kind { ORDINARY, COLOURED_NEBULA, DARK_NEBULA, BINARY, REMNANT, PULSAR, QUASAR }
    enum class Gas(val label:String,val bright:SkyRgb,val shadow:SkyRgb,val opacity:Float,val interference:Double){
        CYAN("Голубая туманность",SkyRgb(.23f,.77f,1f),SkyRgb(.035f,.075f,.17f),.70f,.22),
        CRIMSON("Красная туманность",SkyRgb(1f,.32f,.19f),SkyRgb(.22f,.035f,.06f),.75f,.25),
        VIOLET("Фиолетовая туманность",SkyRgb(.72f,.36f,1f),SkyRgb(.09f,.025f,.22f),.72f,.25),
        DARK("Тёмная туманность",SkyRgb(.25f,.27f,.33f),SkyRgb(.006f,.009f,.018f),.92f,.42)
    }
    data class Nebula(val systemId:Int,val gas:Gas,val centre:TrafficPoint,val radius:Double,val seed:Int,val remnantIndex:Int=-1){
        fun density(point:TrafficPoint):Double{
            val t=(1.0-centre.distance(point)/radius).coerceIn(0.0,1.0)
            return t*t*(3.0-2.0*t)
        }
        fun sensorFactor(point:TrafficPoint)=1.0-gas.interference*density(point)
    }
    // Pure selection from the original system-type sequence. GalaxyCatalog can
    // use this before constructing bodies; no recursive catalog initialization.
    internal fun distributionFor(types:List<SystemType>):Map<Int,Kind>{
        val ids=types.indices
        val random=Random(0x4e454255)
        val binary=ids.filter{it>=6&&types[it]==SystemType.BINARY}.shuffled(random).take(8)
        val remaining=ids.filter{it>=6&&it !in binary}.shuffled(random).toMutableList()
        val result=ids.associateWith{Kind.ORDINARY}.toMutableMap()
        binary.forEach{result[it]=Kind.BINARY}
        var i=0
        for((kind,count) in listOf(Kind.COLOURED_NEBULA to 12,Kind.DARK_NEBULA to 6,Kind.REMNANT to 4,Kind.PULSAR to 3,Kind.QUASAR to 2)){
            repeat(count){
                // Compact remnants belong to single-star sectors.
                if((kind==Kind.REMNANT||kind==Kind.PULSAR)&&types[remaining[i]]==SystemType.BINARY){
                    val replacement=(i+1 until remaining.size).firstOrNull{types[remaining[it]]!=SystemType.BINARY}
                    if(replacement!=null){
                        val old=remaining[i];remaining[i]=remaining[replacement];remaining[replacement]=old
                    }
                }
                result[remaining[i++]]=kind
            }
        }
        return result.toMap()
    }
    val distribution:Map<Int,Kind> by lazy{distributionFor(GalaxyCatalog.systems.map{it.type})}
    // Quasars are remote active galactic nuclei, not replacement sector stars.
    // Their celestial bearing is fixed (no local collision, map body or radiation damage).
    data class Quasar(val bearing:TrafficPoint,val axis:TrafficPoint,val variant:Int,val seed:Int)
    fun previewQuasar(variant:Int=0)=Quasar(
        TrafficPoint(0.0,0.0,1.0),
        TrafficPoint(if(variant==0).24 else -.38,1.0,0.0).unit(),
        variant,123+variant*71)
    private val quasars:Map<Int,Quasar> by lazy{
        distribution.filterValues{it==Kind.QUASAR}.keys.sorted().mapIndexed{index,id->
            val r=Random(0x515341+id*181)
            val angle=r.nextDouble(0.0,2*PI)
            val direction=TrafficPoint(cos(angle),r.nextDouble(.22,.53),sin(angle)).unit()
            val east=TrafficPoint(-sin(angle),0.0,cos(angle))
            val north=TrafficPoint(-direction.y*cos(angle),sqrt(direction.x*direction.x+direction.z*direction.z),-direction.y*sin(angle)).unit()
            id to Quasar(direction,(north+east*r.nextDouble(-.45,.45)).unit(),index, r.nextInt(100,1000))
        }.toMap()
    }
    fun quasar(id:Int)=quasars[id]
    // Three stable spin profiles for local neutron stars. The bearing is a
    // fixed spin-frame reference, not a second star on the background.
    data class Pulsar(val bearing:TrafficPoint,val variant:Int,val seed:Int,val period:Double)
    private val pulsars:Map<Int,Pulsar> by lazy{
        distribution.filterValues{it==Kind.PULSAR}.keys.sorted().mapIndexed{index,id->
            val r=Random(0x50554c+id*193)
            val angle=r.nextDouble(0.0,2*PI)
            val direction=TrafficPoint(cos(angle),r.nextDouble(.24,.52),sin(angle)).unit()
            id to Pulsar(direction,index,r.nextInt(100,1000),listOf(18.0,24.0,30.0)[index])
        }.toMap()
    }
    fun pulsar(id:Int)=pulsars[id]
    fun previewPulsar(variant:Int=0)=Pulsar(TrafficPoint(0.0,0.0,1.0),variant,0,
        listOf(18.0,24.0,30.0)[variant])
    private val remnants:Map<Int,Nebula> by lazy{
        distribution.filterValues{it==Kind.REMNANT}.keys.sorted().mapIndexed{index,id->
            val system=GalaxyCatalog.systems[id]
            val star=system.objects.first{it.kind.stellar}.body
            val centre=TrafficPoint(star.x,star.y,star.z)
            // Confine the envelope to the compact star's neighbourhood.
            val clearance=system.bodies.filter{it!=star}.minOfOrNull{b->
                val ring=system.objects.any{it.body==b&&it.rings}
                centre.distance(TrafficPoint(b.x,b.y,b.z))-b.radius*(if(ring)2.5 else 1.0)
            }?:Double.POSITIVE_INFINITY
            val radius=minOf(listOf(112_000.0,98_000.0,125_000.0,105_000.0)[index],clearance*.60)
                .coerceAtLeast(star.radius*2.0)
            val gas=listOf(Gas.CRIMSON,Gas.CYAN,Gas.VIOLET,Gas.CRIMSON)[index]
            id to Nebula(id,gas,centre,radius,0x52454d+id*193,index)
        }.toMap()
    }
    fun remnant(id:Int)=remnants[id]
    private val fields:Map<Int,Nebula> by lazy{
        var colour=0
        GalaxyCatalog.systems.mapNotNull{s->
            val gas=when(distribution[s.id]){
                Kind.COLOURED_NEBULA->Gas.values()[colour++%3]
                Kind.DARK_NEBULA->Gas.DARK
                else->return@mapNotNull null
            }
            val seed=0x4e4255+s.id*7919;val r=Random(seed)
            val angle=r.nextDouble(0.0,2*PI)
            val d=s.overviewRadius*r.nextDouble(.25,.39)
            s.id to Nebula(s.id,gas,TrafficPoint(cos(angle)*d,d*r.nextDouble(-.2,.2),sin(angle)*d),r.nextDouble(175_000.0,285_000.0),seed)
        }.toMap()
    }
    fun nebula(id:Int)=fields[id]
    fun sensorFactor(id:Int,point:TrafficPoint)=nebula(id)?.sensorFactor(point)?:1.0
}
