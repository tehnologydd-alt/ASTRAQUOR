package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class ScoutReconTest{
    private fun contact(id:Int,x:Double)=TrafficContact(id,"Корабль",false,1,
        TrafficHull(60,30.0,18.0),TrafficPoint(x,0.0,0.0),0f,0f,
        TrafficPhase.TRANSIT,-1,"","Разведка")
    @Test fun reportsUseScoutPositionAndExpireWithoutAffectingRadar(){
        val report=ScoutRecon()
        val contacts=listOf(contact(1,35_500.0),contact(2,37_000.0),contact(3,1_000.0).copy(hullFraction=0f))
        assertEquals(1,report.record("A",TrafficPoint(1000.0,0.0,0.0),contacts))
        assertTrue(report.knows("A",1))
        assertFalse(report.knows("A",2));assertFalse(report.knows("A",3))
        assertFalse(report.knows("B",1))
        assertFalse(ShipRadar.combatContact(contacts.first(),FlightMotion.Pose()))
        repeat(1210){report.advance(.1f,"A")}
        assertFalse(report.knows("A",1))
        report.record("A",TrafficPoint(1000.0,0.0,0.0),contacts)
        report.advance(.1f,"B")
        assertFalse(report.knows("A",1))
    }
    @Test fun scannerAndScoutReportsNeverRaiseCombatWarningOutsideRadar(){
        val s=GameState();val p=s.pose
        s.huntCampaign.restore("true;refuse;;${s.sector};${p.x+24000.0},${p.y+1400.0},${p.z};0.0;;;true")
        val target=s.huntCampaign.contacts(s.sector).first()
        assertFalse(s.radarEnemyNearby())
        s.restoreScanner(ScannerType.values().maxByOrNull{it.resolution}!!)
        assertTrue(s.scan())
        assertFalse(s.radarEnemyNearby())
        assertTrue(s.toggleScout())
        repeat(600){if(!s.scoutReported(target.id))s.advanceScout(.1f)}
        assertTrue(s.scoutReported(target.id))
        assertTrue(s.shipIdentified(target))
        assertFalse(s.radarEnemyNearby())
        assertTrue(s.observedThreatGroups().none{it.key.hostile})
        s.restoreFlight(p.copy(x=p.x+10000.0))
        assertTrue(s.radarEnemyNearby())
        assertTrue(s.observedThreatGroups().any{it.key.hostile})
    }
}
