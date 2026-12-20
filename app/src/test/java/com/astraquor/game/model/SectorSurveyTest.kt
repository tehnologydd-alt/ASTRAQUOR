package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class SectorSurveyTest{
    @Test fun stableDiscoveryAndSectorIsolation(){
        val s=GameState();val sector=s.sector
        assertTrue(s.survey.known(sector).isEmpty())
        val energy=s.energy;assertTrue(s.scan());assertEquals(energy-s.scanCost,s.energy)
        assertEquals(12,s.survey.known(sector).size)
        val first=s.survey.known(sector).first()
        val second=SectorSurvey().all(sector).first()
        assertEquals(first.x,second.x,0.0);assertArrayEquals(first.remaining,second.remaining)
        assertTrue(s.survey.select(sector,first.id))
        // The galaxy allows only one adjacent jump at a time. A rejected long
        // jump must leave the current system and its mining target untouched.
        val distant=GalaxyCatalog.systems.first{it.name!=sector&&!GalaxyCatalog.canJump(sector,it.name)}.name
        assertFalse(s.changeSector(distant))
        assertEquals(sector,s.sector);assertEquals(first.id,s.navigationContact?.id)
        val neighbour=GalaxyCatalog.neighbours(sector).first().name
        assertTrue(s.changeSector(neighbour));assertNull(s.navigationContact)
        assertTrue(s.survey.known(s.sector).isEmpty())
        assertTrue(s.changeSector(sector));assertEquals(first.id,s.navigationContact?.id)
    }
    @Test fun priorityDependsOnActualDeficitAndAvailableCargo(){
        val s=GameState();s.cargo.fill(0);s.warehouse.fill(0)
        s.setProductionGoal(CargoItem.ARMOR_PANEL,10);assertTrue(s.scan())
        val contacts=s.resourceContacts()
        assertTrue(contacts.first().useful>0)
        assertTrue(contacts.first().need.keys.all{it==CargoItem.IRON_ORE||it==CargoItem.NICKEL_ORE})
        assertTrue(s.receiveMinedCargo(CargoItem.IRON_ORE,20))
        assertTrue(s.receiveMinedCargo(CargoItem.NICKEL_ORE,10))
        assertTrue(s.resourceContacts().all{it.useful==0})
    }
    @Test fun scannerAndBearing(){
        val s=GameState();s.energy=0;assertFalse(s.scan())
        assertTrue(s.buyScanner(ScannerType.PRECISE));assertTrue(s.equipScanner(ScannerType.PRECISE))
        s.energy=1250;assertTrue(s.scan());assertEquals(3,s.survey.resolution(s.sector))
        val d=Deposit(0,"Тест",100.0,0.0,0.0,IntArray(6))
        val b=d.bearing(FlightMotion.Pose())
        assertEquals(100.0,b.distance,0.0);assertEquals(90f,b.yaw,.001f)
        s.beginBattle();assertFalse(s.scan());assertFalse(s.equipScanner(ScannerType.BASIC))
    }
}
