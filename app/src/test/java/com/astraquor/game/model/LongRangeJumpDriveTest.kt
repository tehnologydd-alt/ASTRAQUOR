package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class LongRangeJumpDriveTest{
    private fun completeResearch(s:GameState){
        for(system in GalaxyCatalog.systems.filter{it.researchSites.isNotEmpty()}){
            s.research.discover(system)
            assertTrue(s.research.finish(system.researchSites.single()))
        }
        assertEquals(HomeCampaign.REQUIRED,s.homeCampaign.progress)
    }
    private fun provision(s:GameState){
        LongRangeJumpDrive.recipe.forEach{(item,count)->
            s.cargo[item.ordinal]=count/2
            s.warehouse[item.ordinal]=count-count/2
        }
    }
    @Test fun crystalsDecodeBlueprintButDoNotGrantAnEngine(){
        val s=GameState();provision(s)
        assertEquals(1,s.jumpRange)
        assertFalse(s.assembleJumpDrive())
        assertEquals(30,s.homeCampaign.blueprintRows().sumOf{row->row.count{it=='·'}})
        completeResearch(s)
        assertEquals(30,s.homeCampaign.blueprintRows().sumOf{row->row.count{it=='◆'}})
        assertFalse(s.homeCampaign.blueprintUnlocked)
        assertFalse(s.assembleJumpDrive())
        assertTrue(s.reconstructHomeRoute())
        assertTrue(s.homeCampaign.blueprintUnlocked)
        assertFalse(s.homeCampaign.driveInstalled)
        assertEquals(1,s.jumpRange)
    }
    @Test fun assemblyIsAtomicConsumesOnlyRequiredComponentsAndDoesNotUseCredits(){
        val s=GameState();completeResearch(s);assertTrue(s.reconstructHomeRoute())
        provision(s)
        val item=CargoItem.CELL
        s.cargo[item.ordinal]--
        val holdBefore=s.cargo.copyOf();val warehouseBefore=s.warehouse.copyOf();val credits=s.credits
        assertFalse(s.assembleJumpDrive())
        assertArrayEquals(holdBefore,s.cargo);assertArrayEquals(warehouseBefore,s.warehouse)
        s.cargo[item.ordinal]++
        s.battle=true;assertFalse(s.assembleJumpDrive());s.battle=false
        s.motion.thrust=100;assertFalse(s.assembleJumpDrive());s.motion.thrust=0
        assertTrue(s.assembleJumpDrive())
        assertEquals(10,s.jumpRange)
        assertTrue(s.homeCampaign.driveInstalled)
        for(component in LongRangeJumpDrive.recipe.keys){
            assertEquals(0,s.cargo[component.ordinal]);assertEquals(0,s.warehouse[component.ordinal])
        }
        assertEquals(credits,s.credits)
        assertFalse(s.assembleJumpDrive())
        assertEquals(holdBefore[CargoItem.IRON_ORE.ordinal],s.cargo[CargoItem.IRON_ORE.ordinal])
    }
    @Test fun actualSectorTransitionRequiresManufacturedDriveForLongJumps(){
        val s=GameState()
        val start=s.sector
        val target=GalaxyCatalog.systems.first{GalaxyCatalog.jumpDistance(start,it.name) in 2..10}.name
        assertFalse(s.canJumpTo(target));assertFalse(s.changeSector(target))
        completeResearch(s);assertTrue(s.reconstructHomeRoute())
        assertFalse(s.canJumpTo(target));assertFalse(s.changeSector(target))
        provision(s);assertTrue(s.assembleJumpDrive())
        assertTrue(s.canJumpTo(target));assertTrue(s.changeSector(target))
        assertEquals(target,s.sector)
        assertFalse(s.changeSector(target))
        assertFalse(s.changeSector("Нет такой системы"))
        assertEquals(GalaxyCatalog.systems.filter{GalaxyCatalog.jumpDistance(target,it.name) in 1..10}.map{it.id}.toSet(),
            GalaxyCatalog.reachable(target,s.jumpRange).map{it.id}.toSet())
        val beyond=GalaxyCatalog.systems.firstOrNull{GalaxyCatalog.jumpDistance(target,it.name)>10}
        if(beyond!=null)assertFalse(s.canJumpTo(beyond.name))
        s.newGame();assertEquals(1,s.jumpRange);assertFalse(s.homeCampaign.blueprintUnlocked)
    }
    @Test fun legacyDecodedSaveUnlocksOnlyBlueprintAndInvalidProgressCannotUnlockDrive(){
        val s=GameState()
        s.homeCampaign.restore(true,true)
        assertFalse(s.homeCampaign.driveInstalled)
        completeResearch(s)
        val ledger=ResearchLedger().apply{restore(s.research.encode())}
        val old=HomeCampaign(ledger).apply{restore(true)}
        assertTrue(old.blueprintUnlocked);assertEquals(1,old.jumpRange)
        val saved=HomeCampaign(ledger).apply{restore(true,true)}
        assertTrue(saved.driveInstalled);assertEquals(10,saved.jumpRange)
        saved.reset();assertEquals(1,saved.jumpRange)
    }
}
