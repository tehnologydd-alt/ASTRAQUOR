package com.astraquor.game.model

import kotlin.math.*
import kotlin.random.Random

/** Stable region layout; no changes to system IDs, ownership or existing stars. */
object CosmicRegions {
    enum class Kind { ORDINARY, COLOURED_NEBULA, DARK_NEBULA, BINARY, REMNANT, PULSAR, QUASAR }
    enum class Gas(val label:String,val bright:SkyRgb,val shadow:SkyRgb,val opacity:Float,val interference:Double){
        CYAN("Голубая туманность",SkyRgb(.17f,.66f,.88f),SkyRgb(.035f,.12f,.26f),.70f,.22),
        CRIMSON("Красная туманность",SkyRgb(.93f,.24f,.15f),SkyRgb(.23f,.035f,.07f),.75f,.25),
        VIOLET("Фиолетовая туманность",SkyRgb(.65f,.29f,.91f),SkyRgb(.10f,.035f,.24f),.72f,.25),
        DARK("Тёмная туманность",SkyRgb(.17f,.18f,.25f),SkyRgb(.008f,.013f,.024f),.92f,.42)
    }
    data class Nebula(val systemId:Int,val gas:Gas,val centre:TrafficPoint,val radius:Double,val seed:Int){
        fun density(point:TrafficPoint):Double{
            val t=(1.0-centre.distance(point)/radius).coerceIn(0.0,1.0)
            return t*t*(3.0-2.0*t)
        }
        fun sensorFactor(point:TrafficPoint)=1.0-gas.interference*density(point)
    }
    val distribution:Map<Int,Kind> by lazy{
        val systems=GalaxyCatalog.systems
        val random=Random(0x4e454255)
        val binary=systems.filter{it.id>=6&&it.type==SystemType.BINARY}.shuffled(random).take(8).map{it.id}
        val remaining=systems.filter{it.id>=6&&it.id !in binary}.shuffled(random).map{it.id}
        val result=systems.associate{it.id to Kind.ORDINARY}.toMutableMap()
        binary.forEach{result[it]=Kind.BINARY}
        var i=0
        for((kind,count) in listOf(Kind.COLOURED_NEBULA to 12,Kind.DARK_NEBULA to 6,Kind.REMNANT to 4,Kind.PULSAR to 3,Kind.QUASAR to 2)){
            repeat(count){result[remaining[i++]]=kind}
        }
        result.toMap()
    }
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
