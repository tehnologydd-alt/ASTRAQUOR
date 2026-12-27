package com.astraquor.game.ui

import com.astraquor.game.model.*
import kotlin.math.roundToInt
import java.util.Locale

/** All values are projections at the current ship's upgrade levels and crew bonuses. */
internal data class EquipmentMetric(val label:String,val current:Double,val selected:Double,val lowerIsBetter:Boolean=false){
    private fun rounded(v:Double)=(v*10).roundToInt()/10.0
    val difference get()=rounded(rounded(selected)-rounded(current))
    val improvement get()=when{
        difference==0.0->0
        (difference>0)!=lowerIsBetter->1
        else->-1
    }
    fun display(value:Double):String{
        val v=rounded(value)
        return if(v%1.0==0.0)v.toInt().toString() else String.format(Locale.ROOT,"%.1f",v).replace('.',',')
    }
    val delta get()=if(difference==0.0)"—" else (if(difference>0)"+" else "−")+display(kotlin.math.abs(difference))
}
internal object EquipmentComparison{
    private fun row(name:String,a:Number,b:Number,lower:Boolean=false)=EquipmentMetric(name,a.toDouble(),b.toDouble(),lower)
    fun turrets(s:GameState,a:TurretType,b:TurretType):List<EquipmentMetric>{
        val x=s.upgradedWeaponDamage(a.damage,0);val y=s.upgradedWeaponDamage(b.damage,0)
        return listOf(row("Урон",x,y),row("Урон/с",x/a.interval,y/b.interval),row("Дальность м",a.range,b.range),row("Цикл с",a.interval,b.interval,true),row("Энергия",a.energy,b.energy,true))
    }
    fun engines(s:GameState,a:EngineType,b:EngineType):List<EquipmentMetric>{
        val x=s.flightProfileFor(a);val y=s.flightProfileFor(b)
        val factor=1f-s.crew.bonus(CrewSkill.ENGINE_EFFICIENCY)/100f
        return listOf(row("Вперёд м/с",x.forward,y.forward),row("Назад м/с",x.reverse,y.reverse),
            row("Разгон м/с²",x.acceleration,y.acceleration),row("Торм. м/с²",x.braking,y.braking),
            row("Поворот °/с",x.yaw,y.yaw),row("Тяга Э/с",a.energyDraw*factor,b.energyDraw*factor,true))
    }
    fun armor(s:GameState,a:ArmorPlate,b:ArmorPlate)=listOf(
        row("Прочность",s.armorCapacityFor(a),s.armorCapacityFor(b)),
        row("Сопротивл. %",s.armorResistanceFor(a),s.armorResistanceFor(b)))
    fun shields(s:GameState,a:ShieldGenerator,b:ShieldGenerator)=listOf(
        row("Ёмкость",s.shieldCapacityFor(a),s.shieldCapacityFor(b)),
        row("Реген. /с",s.shieldRecoveryFor(a),s.shieldRecoveryFor(b)),
        row("Задержка с",a.delay,b.delay,true),
        row("Щит / 1 Э",a.pointsPerEnergy,b.pointsPerEnergy))
}
