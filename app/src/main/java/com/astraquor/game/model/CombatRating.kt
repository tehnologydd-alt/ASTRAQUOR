package com.astraquor.game.model

import kotlin.math.min
import kotlin.math.roundToInt

/** Equipment strength on a fixed 1..100 scale, not XP or a combat multiplier.
 * Maximum-condition estimates; current shield, hull and energy are separate.
 * Keep absolute references stable so more powerful equipment changes the rating
 * without changing the baseline of any other vessel. */
data class CombatRating(val firepower:Double,val defense:Double,val mobility:Double,val support:Double){
    val points get()=firepower+defense+mobility+support
    val level get()=points.roundToInt().coerceIn(1,100)
}

object CombatRatings {
    private const val WINDOW=30.0
    private const val FIRE_REFERENCE=30000.0
    private const val DEFENSE_REFERENCE=500000.0
    private const val DEFENSE_KNEE=60000.0
    private const val FIGHTER_PARTICIPATION=.75

    private fun fraction(value:Double,reference:Double)=
        if(value.isFinite())(value/reference).coerceIn(0.0,1.0) else 0.0
    private fun missileValue(type:MissileType)=type.damage+type.shieldBonus*.5
    private fun rangeFactor(range:Double)=.80+.20*fraction(range,6500.0)
    private fun gunOutput(damage:Int,interval:Float,range:Double)=
        if(interval>0f)damage/interval.toDouble()*rangeFactor(range) else 0.0

    /** Estimate nominal gun output sustained over one fixed 30 s window.
     * A larger battery provides burst reserve; net generation limits sustained fire. */
    private fun poweredOutput(dps:Double,draw:Double,capacity:Int,generation:Double,engineDemand:Double):Double{
        val budget=capacity.coerceAtLeast(0)/WINDOW+(generation-engineDemand).coerceAtLeast(0.0)
        return dps*(if(draw>0.0)fraction(budget,draw) else 1.0)
    }

    private fun protection(hull:Int,armor:Int,resistance:Int,shield:Int,recovery:Double,delay:Double):Double{
        val effectiveArmor=armor.coerceAtLeast(0)/(1.0-resistance.coerceIn(0,99)/100.0)
        // Incoming hits interrupt recovery; credit only a partial recharge window.
        val reserve=min(shield.coerceAtLeast(0).toDouble(),recovery.coerceAtLeast(0.0)*(WINDOW-delay).coerceAtLeast(0.0)*.35)
        val total=hull.coerceAtLeast(0)+effectiveArmor+shield.coerceAtLeast(0)+reserve
        // Diminishing returns avoid letting high-capacity defense alone dominate
        // the whole rating. Same curve for M7 and NPC, no faction/class cap.
        val curve=(total/(total+DEFENSE_KNEE))/(DEFENSE_REFERENCE/(DEFENSE_REFERENCE+DEFENSE_KNEE))
        return 35.0*fraction(curve,1.0)
    }

    private fun handling(speed:Double,acceleration:Double,turn:Double)=10.0*(
        .45*fraction(speed,900.0)+.25*fraction(acceleration,220.0)+.30*fraction(turn,70.0))

    private fun systems(capacity:Int,generation:Double,resolution:Int,auxiliary:Double)=10.0*(
        .30*fraction(capacity.toDouble(),36000.0)+.30*fraction(generation,2300.0)+
        .25*fraction(resolution.toDouble(),3.0)+.15*fraction(auxiliary,1.0))

    /** One feasible salvo from available ammunition, not the size of the warehouse.
     * Reloading/selection does not change this score while the same ammo is available. */
    private fun playerMissileOutput(s:GameState):Double {
        if(!s.installed[1])return 0.0
        val salvo=MissileType.values().maxOfOrNull{min(s.missileCells.size,s.missileTotal(it))*(s.upgradedWeaponDamage(it.damage,1)+it.shieldBonus*.5)}?:0.0
        return salvo/WINDOW
    }

    private fun fighterOutput(s:GameState):Double {
        val light=s.fighters.total(FighterWing.Kind.LIGHT)
        val heavy=s.fighters.total(FighterWing.Kind.HEAVY)
        val l=FighterWing.Kind.LIGHT;val h=FighterWing.Kind.HEAVY
        val missile=s.fighters.weaponDamage(h,FighterWing.Weapon.MISSILE)*FighterWing.HEAVY_MISSILES/WINDOW
        // One launchable wing, not drones in the warehouse. Allow for sortie
        // launch time and manoeuvring instead of crediting constant firing.
        return FIGHTER_PARTICIPATION*(light*gunOutput(s.fighters.weaponDamage(l,l.gun),l.gunInterval,l.gun.range.toDouble())+
            heavy*(gunOutput(s.fighters.weaponDamage(h,h.gun),h.gunInterval,h.gun.range.toDouble())+missile))
    }

    fun player(s:GameState):CombatRating {
        val guns=s.turretSlots.filterNotNull()
        val multiplier=if(s.installed[0])2 else 1 // actual BattleDirector damage module
        val dps=guns.sumOf{gunOutput(s.upgradedWeaponDamage(it.damage,0)*multiplier,it.interval,it.range.toDouble())}
        val draw=guns.sumOf{it.energy/it.interval.toDouble()}
        val generation=s.energyRecoveryRate.toDouble()
        val output=poweredOutput(dps,draw,s.maxEnergy,generation,s.engine.energyDraw.toDouble())+
            playerMissileOutput(s)+fighterOutput(s)
        val p=s.flightProfile
        val aux=(if(s.installed[9]).5 else 0.0)+(if(s.installed[10]).5 else 0.0)
        return CombatRating(
            45.0*fraction(output,FIRE_REFERENCE),
            protection(24800,s.maxArmor,s.armorPlate.resistance,s.maxShield,s.shieldRecoveryRate.toDouble(),s.shieldGenerator.delay.toDouble()),
            handling(p.forward.toDouble(),p.acceleration.toDouble(),p.yaw.toDouble()),
            systems(s.maxEnergy,generation,ShipRadar.RATING_TIER,aux))
    }

    fun npc(fit:NpcLoadout):CombatRating {
        val guns=fit.weapons.values
        val dps=guns.sumOf{type->
            val w=fit.weaponStats(type)
            gunOutput(w.damage,w.interval,min(w.range,fit.detectionRange).toDouble())
        }
        val draw=guns.sumOf{fit.shotEnergy(it)/fit.weaponStats(it).interval.toDouble()}
        val generation=fit.generation.toDouble()
        val missile=fit.missiles.take(4).sumOf{missileValue(it)}/WINDOW
        val output=poweredOutput(dps,draw,fit.maxEnergy,generation,fit.engineDemand.toDouble())+missile
        val motion=if(fit.drives.isEmpty())0.0 else {
            val hull=FleetBlueprints.get(fit.key.faction,fit.key.civilian,fit.key.index)
            val base=FleetMobility.forLength(hull.length)
            handling((base.speed*fit.speedFactor).toDouble(),(90f*fit.accelerationFactor).toDouble(),(base.turn*fit.turnFactor).toDouble())
        }
        return CombatRating(
            45.0*fraction(output,FIRE_REFERENCE),
            protection(fit.maxHull,fit.maxArmor,if(fit.armor.isEmpty())0 else fit.armorResistance,
                fit.maxShield,fit.shieldRate.toDouble(),fit.shieldDelay.toDouble()),
            motion,systems(fit.maxEnergy,generation,fit.scanners.maxOfOrNull{it.resolution}?:0,0.0))
    }
}
