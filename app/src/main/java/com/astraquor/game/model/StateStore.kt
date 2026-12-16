package com.astraquor.game.model

import android.content.Context

class StateStore(context: Context) {
    private val p = context.getSharedPreferences("astraquor.v1", Context.MODE_PRIVATE)
    fun load() = GameState().apply {
        credits=p.getInt("credits",credits); faction=p.getInt("faction",0).coerceIn(0,3)
        shipClass=p.getInt("shipClass",3).coerceIn(0,5); sector=p.getString("sector",sector) ?: sector
        sound=p.getBoolean("sound",true); effects=p.getBoolean("effects",true); compact=p.getBoolean("compact",false)
        external=p.getBoolean("external",false); volume=p.getInt("volume",50); quality=p.getString("quality",quality) ?: quality
        mined=p.getInt("mined",0); scanned=p.getBoolean("scanned",false); kills=p.getInt("kills",0)
        hp=p.getInt("hp",hp); shield=p.getInt("shield",shield); armor=p.getInt("armor",armor)
        cargo.indices.forEach { cargo[it]=p.getInt("cargo"+it,cargo[it]); warehouse[it]=p.getInt("warehouse"+it,0) }
        stock.indices.forEach { stock[it]=p.getInt("stock"+it,0); installed[it]=p.getBoolean("installed"+it,false); upgrades[it]=p.getInt("upgrade"+it,0) }
        turretSlots.indices.forEach{i->
            val id=p.getInt("turret_slot_"+i,WeaponLayout.defaults[i].ordinal)
            turretSlots[i]=TurretType.fromId(id)?.takeIf{WeaponLayout.compatible(i,it)}
        }
        turretStock.indices.forEach{i->turretStock[i]=p.getInt("turret_stock_"+i,0).coerceAtLeast(0)}
        combat.turrets.configure(turretSlots)
        claimed.indices.forEach { claimed[it]=p.getBoolean("claimed"+it,false) }
        p.getString("journal",null)?.let { journal.clear(); journal.addAll(it.split("\n").take(100)) }
    }
    fun save(s: GameState) {
        val e=p.edit().putInt("credits",s.credits).putInt("faction",s.faction).putInt("shipClass",s.shipClass).putString("sector",s.sector)
            .putBoolean("sound",s.sound).putBoolean("effects",s.effects).putBoolean("compact",s.compact).putBoolean("external",s.external)
            .putInt("volume",s.volume).putString("quality",s.quality).putInt("mined",s.mined).putBoolean("scanned",s.scanned).putInt("kills",s.kills)
            .putInt("hp",s.hp).putInt("armor",s.armor).putInt("shield",s.shield).putString("journal",s.journal.joinToString("\n"))
        s.cargo.indices.forEach { e.putInt("cargo"+it,s.cargo[it]).putInt("warehouse"+it,s.warehouse[it]) }
        s.stock.indices.forEach { e.putInt("stock"+it,s.stock[it]).putBoolean("installed"+it,s.installed[it]).putInt("upgrade"+it,s.upgrades[it]) }
        s.turretSlots.forEachIndexed{i,type->e.putInt("turret_slot_"+i,type?.ordinal?:-1)}
        s.turretStock.indices.forEach{i->e.putInt("turret_stock_"+i,s.turretStock[i])}
        s.claimed.indices.forEach { e.putBoolean("claimed"+it,s.claimed[it]) }
        e.apply()
    }
}
