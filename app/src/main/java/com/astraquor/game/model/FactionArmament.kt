package com.astraquor.game.model

import kotlin.math.roundToInt

/** Effective NPC turret stats. The catalog and equipment IDs remain the M7
 * reference; faction tuning never changes a vessel's deterministic fit. */
data class NpcWeaponStats(val damage:Int,val interval:Float,val energy:Float,
    val range:Float,val slew:Float)

object FactionArmament {
    private val types=TurretType.values()
    private val standard=Array(types.size){i->
        val t=types[i]
        NpcWeaponStats(t.damage,t.interval,t.energy.toFloat(),t.range,t.slew)
    }
    private val profiles=Array(4){faction->
        Array(types.size){i->
            val t=types[i]
            val s=standard[i]
            when{
                // Vektars: heavy plasma salvo, slower recharge.
                faction==0&&t.family==WeaponFamily.PLASMA->s.copy(
                    damage=(s.damage*1.12f).roundToInt(),interval=s.interval*1.12f,energy=s.energy*1.12f)
                // Sirans: efficient, rapid impulse fire.
                faction==1&&t.family==WeaponFamily.IMPULSE->s.copy(
                    damage=(s.damage*.90f).roundToInt(),interval=s.interval*.90f,energy=s.energy*.80f)
                // Targons: hard-hitting short-range kinetics.
                faction==2&&t.family==WeaponFamily.KINETIC->s.copy(
                    damage=(s.damage*1.15f).roundToInt(),interval=s.interval*1.15f,
                    energy=s.energy*1.10f,range=s.range*.90f)
                // Eliors: long-range tracking lasers, less damage per shot.
                faction==3&&t.family==WeaponFamily.LASER->s.copy(
                    damage=(s.damage*.90f).roundToInt(),range=s.range*1.15f,slew=s.slew*1.10f)
                else->s
            }
        }
    }
    fun base(type:TurretType)=standard[type.ordinal]
    fun forFaction(faction:Int,type:TurretType)=profiles.getOrNull(faction)?.get(type.ordinal)?:base(type)
}
