package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class CargoHoldTest{
    @Test fun sixRawGroupsAndDefaultShares(){
        val s=GameState()
        assertEquals(100,s.cargoHold.allocation().sum())
        assertEquals(328000L,s.cargoHold.massKg)
        assertEquals(6,CargoItem.values().count{it.group.ordinal<6})
    }
    @Test fun massVolumeAndGroupLimits(){
        val h=CargoHold();h.quantities.fill(0)
        assertTrue(h.configure(intArrayOf(100,0,0,0,0,0,0,0,0)))
        assertEquals(15000,h.freeUnits(CargoItem.IRON_ORE))
        assertTrue(h.add(CargoItem.IRON_ORE,15000));assertFalse(h.add(CargoItem.IRON_ORE,1))
        assertEquals(CargoHold.MASS_LIMIT,h.massKg)
        h.quantities.fill(0)
        assertTrue(h.configure(intArrayOf(0,0,0,0,0,0,0,0,100)))
        assertEquals(352,h.freeUnits(CargoItem.HEAVY_FIGHTER))
        assertFalse(h.add(CargoItem.HEAVY_FIGHTER,353))
    }
    @Test fun draftAllocationCannotDeleteStock(){
        val h=CargoHold();val old=h.allocation()
        val invalid=old.copyOf();invalid[0]=0
        assertFalse(h.configure(invalid));assertArrayEquals(old,h.allocation())
        invalid[0]=100;assertFalse(h.configure(invalid))
        assertEquals(240,h.quantities[CargoItem.IRON_ORE.ordinal])
        val valid=old.copyOf();valid[0]=9;valid[1]=9
        assertTrue(h.configure(valid));assertEquals(9,h.share(CargoGroup.IRON))
        valid[0]=0;assertEquals(9,h.share(CargoGroup.IRON))
    }
    @Test fun undockedTradeIsBlockedAndWarehouseConservesStock(){
        val s=GameState();val item=CargoItem.IRON_ORE;val credits=s.credits
        val before=s.cargo[item.ordinal]
        assertFalse(s.buyCargo(item));assertFalse(s.sellCargo(item))
        assertEquals(credits,s.credits)
        assertTrue(s.transfer(item.ordinal,true));assertEquals(10,s.warehouse[item.ordinal])
        assertTrue(s.transfer(item.ordinal,false));assertEquals(0,s.warehouse[item.ordinal])
        assertEquals(before,s.cargo[item.ordinal])
    }
    @Test fun noFreeMiningAndNewGameResets(){
        val s=GameState();val before=s.cargo.copyOf()
        s.mine();assertArrayEquals(before,s.cargo);assertEquals(0,s.mined)
        assertTrue(s.receiveMinedCargo(CargoItem.COPPER_ORE,10));assertEquals(10,s.mined)
        assertFalse(s.receiveMinedCargo(CargoItem.FRAME,1))
        s.newGame();assertArrayEquals(before,s.cargo);assertEquals(0,s.mined)
    }
}
