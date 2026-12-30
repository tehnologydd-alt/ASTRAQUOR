package com.astraquor.game.model
import kotlin.math.*
import kotlin.random.Random

/** Deterministic atmosphere and magnetosphere, independent of saved state. */
internal object PlanetWeather{
    data class Profile(val seed:Int,val atmosphere:Float,val magnetic:Float,val storm:Float,val aurora:Float,
        val colour:Int,val upperColour:Int,val magneticTilt:Float,val drift:Float)
    data class Cell(val longitude:Float,val latitude:Float,val size:Float,val flash:Float,val phase:Float)
    fun profile(systemId:Int,index:Int,kind:CelestialKind):Profile{
        val seed=0x57454154 xor (systemId*8191+index*131+kind.ordinal*37)
        val r=Random(seed)
        val atmosphere=when(kind){
            CelestialKind.TERRESTRIAL->.55f+r.nextFloat()*.45f
            CelestialKind.GAS->.85f+r.nextFloat()*.15f
            CelestialKind.ICE->if((systemId==0&&index==5)||r.nextFloat()<.43f).20f+r.nextFloat()*.42f else 0f
            CelestialKind.VOLCANIC->if((systemId==0&&index==1)||r.nextFloat()<.66f).40f+r.nextFloat()*.55f else 0f
            CelestialKind.ROCK->if(r.nextFloat()<.29f).16f+r.nextFloat()*.34f else 0f
            else->0f
        }
        val magnetic=if(atmosphere==0f)0f else when(kind){
            CelestialKind.GAS->.65f+r.nextFloat()*.35f
            CelestialKind.TERRESTRIAL->if(systemId==0||r.nextFloat()<.82f).38f+r.nextFloat()*.62f else 0f
            CelestialKind.ICE->if(systemId==0||r.nextFloat()<.56f).28f+r.nextFloat()*.58f else 0f
            CelestialKind.VOLCANIC->if(r.nextFloat()<.25f).24f+r.nextFloat()*.42f else 0f
            else->0f
        }
        val storm=if(atmosphere==0f)0f else when(kind){
            CelestialKind.GAS->.75f+r.nextFloat()*.25f
            CelestialKind.TERRESTRIAL->if(systemId==0||r.nextFloat()<.9f).28f+r.nextFloat()*.65f else 0f
            CelestialKind.VOLCANIC->.2f+r.nextFloat()*.58f
            CelestialKind.ICE->if(r.nextFloat()<.42f).12f+r.nextFloat()*.20f else 0f
            else->0f
        }
        val palette=when(kind){
            CelestialKind.GAS->intArrayOf(0x68adff,0x9974ff,0x55e0d9)
            CelestialKind.ICE->intArrayOf(0x58d9ff,0x9c85ff,0x60f3cc)
            CelestialKind.VOLCANIC->intArrayOf(0xff9265,0xe987fa,0xffca72)
            else->intArrayOf(0x61ffad,0x56dfea,0x86a6ff,0x9b79fc)
        }
        return Profile(seed,atmosphere,magnetic,storm,magnetic*(.65f+r.nextFloat()*.35f),
            palette[r.nextInt(palette.size)],if(kind==CelestialKind.VOLCANIC)0xff7760 else if(r.nextBoolean())0xcf79ff else 0x77bcff,
            -16f+r.nextFloat()*32f,.45f+r.nextFloat()*.65f)
    }
    fun cells(p:Profile,time:Double):List<Cell>{
        if(p.storm<=0f)return emptyList()
        return List(if(p.storm>.66f)2 else 1){i->
            val r=Random(p.seed xor (i+1)*4391)
            val period=10.5+(1-p.storm)*16.0+r.nextDouble()*7.0
            val clock=time+i*period*.48+r.nextDouble()*period
            val phase=((clock%period)+period)%period
            fun pulse(offset:Double,width:Double)=(1.0-abs(phase-offset)/width).coerceAtLeast(0.0).pow(2)
            val f=maxOf(pulse(.28,.24),pulse(.92,.19)*.76,pulse(1.48,.38)*.89).toFloat()*p.storm
            Cell((r.nextFloat()*360f+time*p.drift*(if(i==0)1.0 else -.7)).toFloat()%360f,
                r.nextFloat()*86f-43f,.115f+p.storm*.12f,f,r.nextFloat()*6.283185f)
        }
    }
    fun solarBoost(events:List<SolarStorms.Event>,position:TrafficPoint):Float=events.maxOfOrNull{e->
        val since=-e.arrivalIn(position)
        if(!e.launched||since<0.0||since>32.0)0f else ((since/3.0).coerceIn(0.0,1.0)*(1.0-since/32.0)*e.belt(position)).toFloat()
    }?:0f
}
