package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class MiningFleetTest{
    @Test fun finiteOreDeliveredOnlyAtDock(){
        val d=Deposit(0,"M-1",0.0,0.0,1300.0,intArrayOf(23,0,0,0,0,0))
        val hold=CargoHold()
        val before=hold.quantities[0]
        val fleet=MiningFleet()
        assertTrue(fleet.start("A",d,FlightMotion.Pose(),100f,hold))
        repeat(100){fleet.advance(.05f,"A",d,hold,emptyMap()){item,n->hold.add(item,n)}}
        assertEquals(23,d.remaining[0]);assertEquals(before,hold.quantities[0])
        assertTrue(fleet.snapshots().isNotEmpty())
        repeat(6000){fleet.advance(.05f,"A",d,hold,emptyMap()){item,n->hold.add(item,n)}}
        assertFalse(fleet.active);assertEquals(0,d.remaining[0]);assertEquals(before+23,hold.quantities[0]);assertEquals(23,fleet.delivered)
    }
    @Test fun recallDoesNotCreateOre(){
        val d=Deposit(0,"M-1",0.0,0.0,1300.0,intArrayOf(100,0,0,0,0,0))
        val hold=CargoHold();val before=hold.quantities[0];val fleet=MiningFleet()
        assertTrue(fleet.start("A",d,FlightMotion.Pose(),100f,hold))
        repeat(30){fleet.advance(.05f,"A",d,hold,emptyMap()){item,n->hold.add(item,n)}}
        fleet.recall()
        repeat(600){fleet.advance(.05f,"A",d,hold,emptyMap()){item,n->hold.add(item,n)}}
        assertFalse(fleet.active);assertEquals(100,d.remaining[0]);assertEquals(before,hold.quantities[0])
    }
    @Test fun remoteLaunchRequiresStoppedShipAndReturnsOre(){
        val d=Deposit(0,"M-1",0.0,0.0,1300.0,intArrayOf(100,0,0,0,0,0))
        val fleet=MiningFleet();val hold=CargoHold()
        assertFalse(fleet.start("A",d,FlightMotion.Pose(speed=1),100f,hold))
        val pose=FlightMotion.Pose(z=-10000.0)
        assertFalse(d.readyForDrones(pose))
        assertTrue(d.canDispatchDrones(pose))
        val before=hold.quantities[0]
        assertTrue(fleet.start("A",d,pose,100f,hold))
        repeat(12000){fleet.advance(.05f,"A",d,hold,emptyMap()){item,n->hold.add(item,n)}}
        assertFalse(fleet.active);assertEquals(0,d.remaining[0])
        assertEquals(before+100,hold.quantities[0])
    }
}
