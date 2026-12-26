package com.astraquor.game.model

import com.astraquor.game.render.AltairTraffic
import com.astraquor.game.render.FleetTrial
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.roundToInt

class NpcLoadoutTest{
    @Test fun factionPropulsionMatchesCatalogAndDoesNotChangeM7(){
        val expected=mapOf(
            "Вектары" to FactionPropulsion(1.10f,.90f,1.10f,.70f),
            "Сираны" to FactionPropulsion(1.05f,1.15f,1.30f,1.05f),
            "Таргоны" to FactionPropulsion(.90f,1.25f,.85f,1.10f),
            "Элиоры" to FactionPropulsion(1.25f,1.10f,1.05f,1.15f))
        Catalog.factions.forEachIndexed{index,faction->
            val drive=expected.getValue(faction.name)
            assertEquals(drive,FactionPropulsion.forFaction(index))
            val fit=NpcShipyard.commission(123,FleetHullKey(index,false,2))
            assertEquals(drive,fit.propulsion)
        }
        assertEquals(600f,EngineType.BASIC.profile(0).forward,0f)
        assertEquals(90f,EngineType.BASIC.profile(0).acceleration,0f)
    }
    @Test fun factionDefensesApplyOnlyToNpcEquipment(){
        val expected=mapOf(
            "Вектары" to FactionDefense(1f,1f,1f),
            "Сираны" to FactionDefense(1.25f,1.25f,.80f),
            "Таргоны" to FactionDefense(.80f,.85f,1.25f),
            "Элиоры" to FactionDefense(.95f,1.10f,.85f))
        val base=NpcShipyard.commission(4801,FleetHullKey(0,false,3))
        Catalog.factions.forEachIndexed{index,faction->
            // Same modules and hull class isolate the technology multiplier.
            val fit=base.copy(key=base.key.copy(faction=index))
            val defense=expected.getValue(faction.name)
            assertEquals(defense,fit.defense)
            assertEquals((base.maxShield*defense.shieldCapacity).roundToInt(),fit.maxShield)
            assertEquals((base.maxArmor*defense.armorCapacity).roundToInt(),fit.maxArmor)
            assertEquals(base.shieldRate*defense.shieldRecovery,fit.shieldRate,.001f)
            assertEquals(base.maxHull,fit.maxHull)
            assertEquals(base.armorResistance,fit.armorResistance)
            assertEquals(base.shieldDelay,fit.shieldDelay,0f)
            assertEquals(base.maxEnergy,fit.maxEnergy)
        }
        val m7=GameState()
        assertEquals(24800,m7.hp)
        assertEquals(31000,m7.maxShield)
        assertEquals(42000,m7.maxArmor)
        assertEquals(12500,m7.maxEnergy)
    }
    @Test fun factionWeaponsKeepCatalogAndFitsStable(){
        val base=NpcShipyard.commission(4801,FleetHullKey(0,false,3))
        val profiles=listOf(WeaponFamily.PLASMA,WeaponFamily.IMPULSE,WeaponFamily.KINETIC,WeaponFamily.LASER)
        for(faction in 0..3)for(type in TurretType.values()){
            val fit=base.copy(key=base.key.copy(faction=faction),weapons=mapOf("test" to type))
            val s=fit.weaponStats(type)
            val raw=FactionArmament.base(type)
            assertEquals(NpcWeaponStats(type.damage,type.interval,type.energy.toFloat(),type.range,type.slew),raw)
            if(type.family!=profiles[faction])assertEquals(raw,s)
            else when(faction){
                0->{assertEquals((type.damage*1.12f).roundToInt(),s.damage);assertEquals(type.interval*1.12f,s.interval,.001f);assertEquals(type.energy*1.12f,s.energy,.001f)}
                1->{assertEquals((type.damage*.90f).roundToInt(),s.damage);assertEquals(type.interval*.90f,s.interval,.001f);assertEquals(type.energy*.80f,s.energy,.001f)}
                2->{assertEquals((type.damage*1.15f).roundToInt(),s.damage);assertEquals(type.interval*1.15f,s.interval,.001f);assertEquals(type.range*.90f,s.range,.001f);assertEquals(type.energy*1.10f,s.energy,.001f)}
                3->{assertEquals((type.damage*.90f).roundToInt(),s.damage);assertEquals(type.range*1.15f,s.range,.001f);assertEquals(type.slew*1.10f,s.slew,.001f)}
            }
            // No broad DPS buff, allow integer shot damage rounding.
            assertTrue(s.damage/s.interval<=type.damagePerSecond+2f)
            assertEquals(s.range,fit.maxWeaponRange,0f)
            val neutralFaction=profiles.indexOfFirst{it!=type.family}
            val neutral=base.copy(key=base.key.copy(faction=neutralFaction))
            assertEquals(neutral.shotEnergy(type)*s.energy/raw.energy,fit.shotEnergy(type),.001f)
            assertEquals(type,fit.weapon("test"))
        }
    }
    @Test fun everyHullHasCompatibleStableVariedEquipment(){
        for(f in 0..3)for(civil in listOf(false,true))for(i in 0..5){
            val bp=FleetBlueprints.get(f,civil,i)
            val ship=if(civil)com.astraquor.game.render.CivilianFleet.ships(f)[i] else com.astraquor.game.render.RaceFleet.ships(f)[i]
            for(a in ship.hardpoints)for(b in ship.hardpoints){
                if(a.id!=b.id&&a.inverted==b.inverted&&kotlin.math.abs(a.x)>.001f&&
                    kotlin.math.abs(a.x+b.x)<.001f&&kotlin.math.abs(a.z-b.z)<.001f){
                    val left=bp.turretSlots.first{it.id==a.id}
                    val right=bp.turretSlots.first{it.id==b.id}
                    if(left.mount==right.mount)assertEquals(left.bank,right.bank)
                }
            }
            val fits=(1..12).map{NpcShipyard.assemble(it,bp)}
            assertTrue("Distinct ship orders "+bp.name,fits.map{it.copy(serial=0)}.distinct().size>1)
            for(fit in fits){
                assertEquals(fit,NpcShipyard.assemble(fit.serial,bp))
                assertEquals(bp.turretSlots.map{it.id}.toSet(),fit.weapons.keys)
                bp.turretSlots.forEach{slot->
                    val type=fit.weapon(slot.id)!!
                    assertTrue(slot.accepts(type))
                    if(civil)assertTrue(type.family.length<=slot.standard.family.length)
                }
                for(bank in bp.turretSlots.groupBy{it.bank}.values)
                    assertEquals(1,bank.map{fit.weapon(it.id)}.distinct().size)
                assertEquals(bp.slots(FleetSystem.SHIELD),fit.shields.size)
                assertEquals(bp.slots(FleetSystem.REACTOR),fit.reactors.size)
                assertEquals(bp.slots(FleetSystem.DRIVE),fit.drives.size)
                assertEquals(bp.slots(FleetSystem.ARMOR),fit.armor.size)
                assertEquals(bp.slots(FleetSystem.SCANNER),fit.scanners.size)
                assertEquals(bp.slots(FleetSystem.SERVICE),fit.reservedServiceSlots)
                assertEquals(bp.missileCells,fit.missiles.size)
                assertTrue(fit.missiles.size<=4)
                assertTrue(fit.maxShield>0&&fit.maxArmor>0&&fit.maxEnergy>0&&fit.generation>fit.engineDemand)
                if(bp.size<ShipSizeClass.L){
                    assertFalse(EngineType.HEAVY in fit.drives)
                    assertFalse(ArmorPlate.HEAVY in fit.armor)
                    assertFalse(ReactorType.HEAVY in fit.reactors)
                    assertFalse(ShieldGenerator.HEAVY in fit.shields)
                    assertFalse(MissileType.HEAVY in fit.missiles)
                }
            }
        }
    }
    @Test fun trafficFitsSurviveTimeAndRestore(){
        val route=AltairTraffic.create()
        val baseline=route.craft.associate{it.id to it.loadout}
        assertTrue(baseline.values.all{it!=null})
        assertEquals(baseline,AltairTraffic.create().craft.associate{it.id to it.loadout})
        assertEquals(baseline,route.snapshot(950.0).associate{it.id to it.loadout})
        val world=AltairWorld{route}
        world.advance(.1f)
        val restored=AltairWorld()
        assertTrue(restored.restoreTraffic(world.encodeTraffic()))
        restored.advance(.1f)
        assertEquals(baseline,restored.contacts.associate{it.id to it.loadout})
    }
    @Test fun individualTargetsUseShieldArmorAndFiniteEnergy(){
        val t=Targeting()
        t.begin(individual=true)
        val first=t.targets.first()
        val fit=first.loadout!!
        assertEquals(fit.maxHull,first.hp);assertEquals(fit.maxArmor,first.armor);assertEquals(fit.maxShield,first.shield)
        assertTrue(t.spendEnergy(first.id,first.energy))
        assertFalse(t.spendEnergy(first.id,1f))
        t.damage(first.id,first.shield+20)
        val damaged=t.targets.first()
        assertEquals(0,damaged.shield);assertTrue(damaged.armor<first.armor);assertEquals(first.hp,damaged.hp)
        repeat(140){t.advance(FlightMotion.Pose(),.1f)}
        assertTrue(t.targets.first().shield>0)
        assertTrue(t.targets.first().energy in 0f..fit.maxEnergy.toFloat())
        t.begin()
        assertNull(t.targets.first().loadout)
        assertEquals(33000,t.targets.first().hp)
    }
    @Test fun changingFitInFleetTrialKeepsTheSameHullAndTime(){
        val trial=FleetTrial()
        trial.start(2,true);trial.next();trial.togglePause()
        val initial=trial.snapshot()!!
        trial.nextConfiguration()
        val fitted=trial.snapshot()!!
        assertEquals(initial.index,fitted.index);assertEquals(initial.sample,fitted.sample)
        assertEquals(FleetHullKey(2,true,1),fitted.loadout!!.key)
        assertNotNull(fitted.loadout.weapon(FleetBlueprints.get(2,true,1).turretSlots.first().id))
        trial.nextConfiguration()
        assertNotEquals(fitted.loadout!!.serial,trial.snapshot()!!.loadout!!.serial)
    }
    @Test fun trafficDefenseUsesFittedWeaponsAndNeverFiresOnFriendlyTargets(){
        val craft=AltairTraffic.create().craft.first{it.civilian&&it.modelIndex==1}
        val contact=TrafficContact(craft.id,craft.name,true,craft.modelIndex,craft.hull,
            TrafficPoint(0.0,0.0,0.0),0f,0f,TrafficPhase.TRANSIT,0,"Test",craft.operation,loadout=craft.loadout)
        val friendly=CombatTarget(45,"Friendly",0f,6f,15f,faction=SectorTraffic.OWNER_FACTION)
        val hostile=friendly.copy(id=46,faction=0)
        val rig=TrafficDefense()
        repeat(80){assertTrue(rig.advance(listOf(contact),listOf(friendly),.1f).isEmpty())}
        val shots=(0..100).flatMap{rig.advance(listOf(contact),listOf(hostile),.1f)}
        assertTrue(shots.isNotEmpty())
        assertTrue(shots.all{it.targetId==hostile.id&&it.type in craft.loadout!!.weapons.values&&it.muzzles.size==it.type.mount.barrels&&it.damage==craft.loadout!!.weaponStats(it.type).damage})
        repeat(80){assertTrue(rig.advance(listOf(contact.copy(phase=TrafficPhase.SERVICE)),listOf(hostile),.1f).isEmpty())}
    }
    @Test fun powerIsIndependentForEveryVessel(){
        val fit=NpcShipyard.commission(99,FleetHullKey(0,false,3))
        val a=NpcPower(fit);val b=NpcPower(fit)
        assertTrue(a.spend(a.energy));assertFalse(a.spend(1f));assertEquals(fit.maxEnergy.toFloat(),b.energy,0f)
        a.advance(.1f);assertTrue(a.energy>0f)
    }
}
