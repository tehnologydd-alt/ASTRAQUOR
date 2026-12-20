package com.astraquor.game.render

import com.astraquor.game.model.MountClass
import org.junit.Assert.*
import org.junit.Test

class MilitaryArmamentTest{
    @Test fun comparableRolesHaveBalancedInstalledTurrets(){
        for(faction in 0..3)for((i,ship) in RaceFleet.ships(faction).withIndex()){
            val expected=MilitaryArmament.budget(faction,i).map{it.ordinal}.sorted()
            val actual=ship.hardpoints.map{it.type?.mount?.ordinal?:-1}.sorted()
            assertEquals("Mounted weapon budget: faction=$faction ${ship.name}",expected,actual)
            assertEquals(ship.hardpoints.size,ship.hardpoints.map{it.id}.distinct().size)
        }
        for(faction in 0..3){
            val battleship=RaceFleet.ships(faction).last()
            val types=battleship.hardpoints.map{it.type!!.mount}
            assertEquals(2,types.count{it==MountClass.L})
            assertEquals(4,types.count{it==MountClass.M})
            assertEquals(2,types.count{it==MountClass.S})
        }
    }
    @Test fun sameWeaponClassesOnBothDecksAndFourCellLimit(){
        var armed=0
        for(faction in 0..3)for((i,ship) in RaceFleet.ships(faction).withIndex()){
            for(lower in listOf(false,true)){
                val expected=MilitaryArmament.deckBudget(faction,i,lower).map{it.ordinal}.sorted()
                val actual=ship.hardpoints.filter{it.inverted==lower}.map{it.type!!.mount.ordinal}.sorted()
                assertEquals("Deck: faction=$faction class=$i lower=$lower",expected,actual)
            }
            assertTrue("NPC cell limit",ship.missileCells.size<=4)
            assertTrue(ship.missileCells.size<=MilitaryArmament.missileLimit(ship.lengthMeters))
            if(ship.missileCells.isNotEmpty())armed++
        }
        assertTrue("At least one missile-capable military hull",armed>0)
        assertEquals(8,ArkonM7.launchCells.size)
    }
    @Test fun everyDeckHasMirrorPairsAndSeparatedLongitudinalRows(){
        for(faction in 0..3)for((i,ship) in RaceFleet.ships(faction).withIndex()){
            val detail=ship.hardpoints.joinToString("; "){"${it.id} ${it.type} ${it.x},${it.y},${it.z} lower=${it.inverted}"}
            assertTrue("Asymmetric layout faction=$faction model=$i: $detail",MilitaryArmament.symmetricLayout(ship))
            for(lower in listOf(false,true)){
                val mounts=ship.hardpoints.filter{it.inverted==lower}
                assertEquals("Missing safe symmetric mount faction=$faction model=$i lower=$lower: $detail",
                    MilitaryArmament.deckBudget(faction,i,lower).size,mounts.size)
                val rows=mounts.map{it.z}.distinct().sorted()
                if(rows.size>1)assertTrue("Crowded rows: $detail",rows.zipWithNext().all{(a,b)->b-a>=ship.longitudinalSpan*.099f})
            }
        }
    }
    @Test fun planViewCyclesWithoutChangingTestProgress(){
        val trial=FleetTrial()
        trial.start(2)
        val before=trial.snapshot()!!
        trial.cycleInspection()
        assertEquals(FleetTrial.Inspection.TOP,trial.snapshot()!!.inspection)
        trial.cycleInspection()
        assertEquals(FleetTrial.Inspection.BOTTOM,trial.snapshot()!!.inspection)
        trial.cycleInspection()
        assertEquals(FleetTrial.Inspection.AUTO,trial.snapshot()!!.inspection)
        assertEquals(before.sample,trial.snapshot()!!.sample)
        assertEquals(before.index,trial.snapshot()!!.index)
    }
    @Test fun fleetTrialShowsEveryRealTurretAndBarrel(){
        for(faction in 0..3)for(ship in RaceFleet.ships(faction)){
            val seen=mutableSetOf<Int>()
            for(t in 0..499){
                val frame=FleetWeaponTrial.sample(ship,t*.05f)
                for((i,traces) in frame.traces.groupBy{it.slot}){
                    val m=ship.hardpoints[i]
                    assertEquals(frame.lower,m.inverted)
                    assertEquals(m.type!!.mount.barrels,traces.size)
                    assertTrue(traces.all{if(m.inverted)it.to.y<it.from.y else it.to.y>it.from.y})
                    seen.add(i)
                }
            }
            assertEquals(ship.hardpoints.indices.toSet(),seen)
        }
    }
    @Test fun fittedBasesAndSweepsStayClearOfOriginalArmor(){
        for(faction in 0..3)for((i,ship) in RaceFleet.ships(faction).withIndex()){
            assertTrue("Mount clearance: faction=$faction ${ship.name}",
                MilitaryArmament.validPlacement(faction,i,ship))
            val moving=ship.hardpoints.sumOf{m->
                m.type?.let{ArkonM7.head(it).faces.size+ArkonM7.guns(it).faces.size}?:0
            }
            assertEquals(moving,ship.faces.size-MilitaryArmament.hull(ship).faces.size)
            for(m in ship.hardpoints){
                assertTrue(m.radius>0f&&m.y.isFinite())
                val tips=MilitaryArmament.muzzleLocal(m,0f,20f)
                assertEquals(m.type!!.mount.barrels,tips.size)
                assertTrue(tips.all{it.z>m.z&&(if(m.inverted)it.y<m.y else it.y>m.y)})
            }
        }
    }
    @Test fun enemyFireUsesInstalledBarrelsAndCooldown(){
        val ship=RaceFleet.ships(0).first()
        val m=ship.hardpoints.first()
        val enemy=com.astraquor.game.model.CombatTarget(91,"Scout",0f,
            if(m.inverted)4f else -4f,20f,yaw=180f)
        val rig=com.astraquor.game.model.MilitaryTurrets()
        repeat(40){rig.advance(listOf(enemy),com.astraquor.game.model.FlightMotion.Pose(),.1f)}
        val shot=rig.fire(enemy)
        assertNotNull(shot)
        val fired=shot!!
        assertEquals(fired.type.mount.barrels,fired.muzzles.size)
        assertTrue(fired.muzzles.any{it.x!=enemy.x||it.y!=enemy.y||it.z!=enemy.z})
    }
    @Test fun singleDroneCrownAndCivilianMountsRemainIndependent(){
        val drone=RaceFleet.ships(1).first()
        assertEquals(1,drone.hardpoints.size)
        val crown=drone.hardpoints.single()
        assertEquals(MountClass.S,crown.type!!.mount)
        assertEquals(0f,crown.x,.001f)
        assertEquals(0f,crown.z,.001f)
        assertTrue(crown.y>1.023f&&!crown.inverted)
        for(faction in 0..3)for((i,ship) in CivilianFleet.ships(faction).withIndex()){
            assertEquals(listOf(0,2,6,4,2,6)[i],ship.hardpoints.size)
            assertTrue(ship.hardpoints.all{it.type==null&&!it.inverted})
        }
    }
}
