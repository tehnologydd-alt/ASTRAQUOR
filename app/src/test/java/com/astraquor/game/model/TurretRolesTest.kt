package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3
import com.astraquor.game.render.RaceFleet
import com.astraquor.game.render.VektarFleet
import org.junit.Assert.*
import org.junit.Test

class TurretRolesTest {
    @Test fun assignmentsFilterIndependentGroupsAndPrioritizeMissiles(){
        // Role assignment is tested with unobstructed mounts. The real M7's
        // hull and neighboring weapons can legitimately prevent some locks;
        // physical fallback/no-fire is covered separately by TurretRigTest.
        val mounts=WeaponLayout.classes.mapIndexed{i,_->VektarFleet.Hardpoint(
            "role-$i",(i-4)*4f,0f,0f,.2f)}
        val hull=VektarFleet.Ship("role fixture",10,emptyList(),20f,emptyList())
        val rig=TurretRig(mounts,hull)
        rig.recommendRoles()
        rig.setRole(MountClass.M,TurretRig.Role.FIGHTERS)
        val rocket=TurretRig.Candidate(-1,Vector3(0f,4f,28f),1000f,TurretRig.TargetKind.MISSILE)
        val fighter=TurretRig.Candidate(1,Vector3(1f,4f,30f),1200f,TurretRig.TargetKind.FIGHTER)
        val ship=TurretRig.Candidate(2,Vector3(-1f,4f,40f),1500f,TurretRig.TargetKind.SHIP)
        repeat(50){rig.advanceAssigned(listOf(rocket,fighter,ship),2,.1f)}
        rig.snapshot.forEachIndexed{i,aim->
            val expected=when(WeaponLayout.classes[i]){
                MountClass.S->-1
                MountClass.M->1
                MountClass.L->2
            }
            assertEquals(expected,aim.targetId?:Int.MIN_VALUE)
            assertTrue(aim.aligned)
        }
        rig.advanceAssigned(listOf(fighter,ship),2,.1f)
        assertTrue(rig.snapshot.filterIndexed{i,_->WeaponLayout.classes[i]==MountClass.S}.all{it.targetId==1})
        rig.setRole(MountClass.S,TurretRig.Role.MISSILES)
        rig.advanceAssigned(listOf(fighter,ship),null,.1f)
        assertTrue(rig.snapshot.filterIndexed{i,_->WeaponLayout.classes[i]==MountClass.S}.all{it.targetId==null})
        rig.setRole(MountClass.L,TurretRig.Role.OFF)
        rig.advanceAssigned(listOf(ship),null,.1f)
        assertTrue(rig.snapshot.filterIndexed{i,_->WeaponLayout.classes[i]==MountClass.L}.all{it.targetId==null})
        rig.reset()
        assertEquals(TurretRig.Role.OFF,rig.role(MountClass.L))
        rig.resetRoles()
        assertTrue(MountClass.values().all{rig.role(it)==TurretRig.Role.ALL})
    }
    @Test fun interceptedMissileIsRemovedAndExplodesOnlyOnce(){
        val fitted=(0..3).flatMap{f->RaceFleet.ships(f).mapIndexed{i,s->Triple(f,i,s)}}
            .first{it.third.missileCells.isNotEmpty()}
        val target=CombatTarget(77,"NPC",0f,0f,25f,faction=fitted.first,shipClass=fitted.second)
        val bay=NpcMissileBay()
        val effects=mutableListOf<MissileExplosion>()
        bay.onSelfDestruct={effects.add(it)}
        repeat(100){if(bay.projectiles.isEmpty())bay.advance(listOf(target),FlightMotion.Pose(),.1f)}
        val rocket=bay.projectiles.single()
        assertTrue(bay.intercept(rocket.id))
        assertFalse(bay.intercept(rocket.id))
        assertTrue(bay.projectiles.isEmpty())
        assertEquals(rocket.id,effects.single().missileId)
    }
}
