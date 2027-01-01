package com.astraquor.game.model
import org.junit.Assert.*
import org.junit.Test
class SectorSurveyTest{
    @Test fun stableDiscoveryAndSectorIsolation(){
        val s=GameState();val sector=s.sector
        assertTrue(s.survey.known(sector).isEmpty())
        val energy=s.energy;assertTrue(s.scan());assertEquals(energy-s.scanCost,s.energy)
        val origin=TrafficPoint(s.pose.x,s.pose.y,s.pose.z)
        val expected=s.survey.all(sector).filter{TrafficPoint(it.x,it.y,it.z).distance(origin)<=s.crewScanRange}
        assertEquals(expected.map{it.id},s.survey.known(sector).map{it.id})
        assertTrue(expected.isNotEmpty())
        val first=s.survey.known(sector).first()
        val second=SectorSurvey().all(sector).first{it.id==first.id}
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
    @Test fun localScannerAndScoutRevealOnlyTheirOwnAreasAndPreservePrecision(){
        val survey=SectorSurvey()
        val sector=GalaxyCatalog.systems.first{it.type==SystemType.BELT}.name
        val origin=TrafficPoint(0.0,0.0,0.0)
        val all=survey.all(sector)
        val near=all.filter{TrafficPoint(it.x,it.y,it.z).distance(origin)<=20_000}
        val distant=all.first{TrafficPoint(it.x,it.y,it.z).distance(origin)>40_000}
        assertTrue(near.isNotEmpty())
        assertEquals(near.size,survey.discoverNear(sector,origin,20_000.0,1))
        assertEquals(near.map{it.id},survey.known(sector).map{it.id})
        assertEquals(0,survey.discoverNear(sector,origin,20_000.0,3))
        assertEquals(3,survey.resolution(sector,near.first().id))
        val far=TrafficPoint(distant.x,distant.y,distant.z)
        assertTrue(survey.discoverFromScout(sector,far)>0)
        assertEquals(2,survey.resolution(sector,distant.id))
        assertEquals(3,survey.resolution(sector,near.first().id))
        assertEquals(0,survey.discoverNear(sector,far,1.0,3))
        assertEquals(3,survey.resolution(sector,distant.id))
        val loaded=SectorSurvey()
        assertTrue(survey.select(sector,distant.id))
        loaded.restore(sector,survey.resolution(sector),distant.id,survey.encodeDiscovered(sector))
        assertEquals(survey.known(sector).map{it.id},loaded.known(sector).map{it.id})
        assertEquals(survey.encodeDiscovered(sector),loaded.encodeDiscovered(sector))
        assertEquals(distant.id,loaded.selected(sector)?.id)
        loaded.restore(sector,2,near.first().id,near.first().id.toString())
        assertEquals(listOf(near.first().id),loaded.known(sector).map{it.id})
        assertEquals(2,loaded.resolution(sector,near.first().id))
        loaded.restore(sector,1,near.first().id)
        assertEquals(all.size,loaded.known(sector).size)
    }
    @Test fun upgradedScannerCannotRevealBeyondRadar(){
        val s=GameState()
        s.restoreScanner(ScannerType.PRECISE)
        assertTrue(s.crewScanRange<=s.crewRadarRange)
        val before=TrafficPoint(s.pose.x,s.pose.y,s.pose.z)
        val far=s.survey.all(s.sector).maxByOrNull{TrafficPoint(it.x,it.y,it.z).distance(before)}!!
        s.restoreFlight(FlightMotion.Pose(x=far.x+100_000,y=far.y,z=far.z))
        assertTrue(s.scan())
        assertEquals(0,s.survey.resolution(s.sector,far.id))
        s.restoreFlight(FlightMotion.Pose(x=far.x+1000,y=far.y,z=far.z))
        assertTrue(s.scan())
        assertEquals(3,s.survey.resolution(s.sector,far.id))
    }
}
