package com.astraquor.game.model

/** Permanent professional progression, independent of installed equipment. */
enum class CrewSkill {
    HULL, CREW, SHIELD, RADAR, SCAN_SPEED, IDENTIFICATION, SCAN_RANGE, ANALYSIS,
    FIGHTER_LAUNCH, FIGHTER_SHIELD, FIGHTER_SPEED, FIGHTER_HULL, FIGHTER_DAMAGE,
    TURRET_TRACKING, RELOAD, WEAPON_RANGE, WEAPON_EFFICIENCY, WEAPON_DAMAGE,
    ARMOR_RESISTANCE, REPAIR, SHIELD_RECOVERY, REACTOR_EFFICIENCY,
    RESEARCH, RESOURCE_ANALYSIS, ANOMALY_RESEARCH, SCANNER_EFFICIENCY, TECHNOLOGY,
    ACCELERATION, MANEUVER, SPEED, ENGINE_EFFICIENCY, CRUISE,
    REFINING, MANUFACTURING, MINING, PRODUCTION_EFFICIENCY
}
data class CrewPerk(val skill:CrewSkill,val percent:Int)
private fun perk(skill:CrewSkill,percent:Int)=CrewPerk(skill,percent)
enum class CrewMember(val fullName:String,val role:String,val personality:String,val perks:List<CrewPerk>){
    CAPTAIN("Торстиан Вебер","Капитан М7","Решительный, рассудительный",listOf(perk(CrewSkill.HULL,2),perk(CrewSkill.CREW,2),perk(CrewSkill.SHIELD,2),perk(CrewSkill.CREW,3),perk(CrewSkill.HULL,3))),
    ASTRA("Астра","Интегрированный ИИ","Аналитическая, рациональная",listOf(perk(CrewSkill.RADAR,5),perk(CrewSkill.SCAN_SPEED,5),perk(CrewSkill.IDENTIFICATION,5),perk(CrewSkill.SCAN_RANGE,5),perk(CrewSkill.ANALYSIS,5))),
    WALD("Эрик Вальд","Старший офицер","Дисциплинированный, требовательный",listOf(perk(CrewSkill.FIGHTER_LAUNCH,5),perk(CrewSkill.FIGHTER_SHIELD,3),perk(CrewSkill.FIGHTER_SPEED,3),perk(CrewSkill.FIGHTER_HULL,5),perk(CrewSkill.FIGHTER_DAMAGE,3))),
    VOSS("Кира Восс","Офицер вооружения","Решительная, напористая",listOf(perk(CrewSkill.TURRET_TRACKING,3),perk(CrewSkill.RELOAD,3),perk(CrewSkill.WEAPON_RANGE,3),perk(CrewSkill.WEAPON_EFFICIENCY,5),perk(CrewSkill.WEAPON_DAMAGE,5))),
    KRAMER("Виктор Крамер","Главный инженер","Практичный, изобретательный",listOf(perk(CrewSkill.ARMOR_RESISTANCE,3),perk(CrewSkill.REPAIR,5),perk(CrewSkill.SHIELD_RECOVERY,3),perk(CrewSkill.REACTOR_EFFICIENCY,5),perk(CrewSkill.ARMOR_RESISTANCE,2))),
    SOREN("Лея Сорен","Научный офицер","Любознательная, методичная",listOf(perk(CrewSkill.RESEARCH,5),perk(CrewSkill.RESOURCE_ANALYSIS,5),perk(CrewSkill.ANOMALY_RESEARCH,5),perk(CrewSkill.SCANNER_EFFICIENCY,3),perk(CrewSkill.TECHNOLOGY,5))),
    CROSS("Адриан Кросс","Штурман","Спокойный, внимательный",listOf(perk(CrewSkill.ACCELERATION,3),perk(CrewSkill.MANEUVER,3),perk(CrewSkill.SPEED,3),perk(CrewSkill.ENGINE_EFFICIENCY,5),perk(CrewSkill.CRUISE,5))),
    HALE("Нора Хейл","Офицер снабжения","Организованная, расчётливая",listOf(perk(CrewSkill.REFINING,3),perk(CrewSkill.MANUFACTURING,3),perk(CrewSkill.MINING,5),perk(CrewSkill.PRODUCTION_EFFICIENCY,5),perk(CrewSkill.MANUFACTURING,2)))
}
class CrewProgress {
    companion object {
        const val MAX_LEVEL=50
        fun threshold(level:Int):Long { val n=(level.coerceIn(1,MAX_LEVEL)-1).toLong();return 100*n+10*n*n }
    }
    private val experience=LongArray(CrewMember.values().size)
    fun xp(member:CrewMember)=experience[member.ordinal]
    fun level(member:CrewMember)=(MAX_LEVEL downTo 1).first{xp(member)>=threshold(it)}
    fun unlocked(member:CrewMember)=member.perks.take(level(member)/10)
    fun bonus(skill:CrewSkill)=CrewMember.values().sumOf{member->unlocked(member).filter{it.skill==skill}.sumOf{it.percent}}
    fun award(member:CrewMember,amount:Long):Int {
        if(amount<=0)return 0
        val before=level(member)
        val cap=threshold(MAX_LEVEL)
        val adjusted=if(member==CrewMember.CAPTAIN)amount else amount.coerceAtMost(Long.MAX_VALUE/105)*(100+bonus(CrewSkill.CREW))/100
        experience[member.ordinal]+=adjusted.coerceAtMost(cap-xp(member))
        return level(member)-before
    }
    fun reset(){experience.fill(0)}
    fun encode()=CrewMember.values().joinToString(";"){it.name+"="+xp(it)}
    fun restore(value:String?){
        reset()
        value.orEmpty().split(';').forEach{entry->
            val member=CrewMember.values().firstOrNull{it.name==entry.substringBefore('=')}
            val amount=entry.substringAfter('=',"").toLongOrNull()
            if(member!=null&&amount!=null)experience[member.ordinal]=amount.coerceIn(0,threshold(MAX_LEVEL))
        }
    }
}
