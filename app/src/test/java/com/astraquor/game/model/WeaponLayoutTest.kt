package com.astraquor.game.model
import com.astraquor.game.render.ArkonM7
import org.junit.Assert.*
import org.junit.Test
class WeaponLayoutTest{
    @Test fun classAndInventory(){
        val s=GameState()
        assertEquals(9,s.turretSlots.size)
        assertEquals(2,WeaponLayout.classes.count{it==MountClass.L})
        assertEquals(4,WeaponLayout.classes.count{it==MountClass.M})
        assertEquals(3,WeaponLayout.classes.count{it==MountClass.S})
        val credits=s.credits
        assertTrue(s.buyTurret(TurretType.LASER))
        assertEquals(credits-TurretType.LASER.price,s.credits)
        assertFalse(s.equipTurret(0,TurretType.LASER))
        assertTrue(s.equipTurret(6,TurretType.LASER))
        assertEquals(1,s.turretStock[TurretType.PVO.ordinal])
        assertTrue(s.removeTurret(6));assertNull(s.turretSlots[6])
        assertTrue(s.equipTurret(6,TurretType.PVO))
    }
    @Test fun fullFamilyMatrixAndLegacyIds(){
        assertEquals(12,TurretType.values().size)
        for(family in WeaponFamily.values())for(mount in MountClass.values()){
            val type=TurretType.values().single{it.family==family&&it.mount==mount}
            assertEquals(mount.barrels,type.tips.size)
            assertEquals(mount.barrels,type.tips.map{it.first}.distinct().size)
        }
        assertEquals(TurretType.KINETIC_S,TurretType.fromId(0))
        assertEquals(TurretType.LASER_S,TurretType.fromId(1))
        assertEquals(TurretType.IMPULSE_M,TurretType.fromId(2))
        assertEquals(TurretType.KINETIC_L,TurretType.fromId(3))
    }
    @Test fun gunGeometryMatchesVisualMuzzleTips(){
        for(type in TurretType.values()){
            val vertices=ArkonM7.guns(type).faces.flatMap{listOf(it.a,it.b,it.c)}
            val front=type.tips.maxOf{it.second}
            assertEquals(type.name,front,vertices.maxOf{it.z},.0001f)
            for((x,z) in type.tips){
                assertTrue(type.name,vertices.any{kotlin.math.abs(it.z-z)<.0001f&&kotlin.math.abs(it.x-x)<.25f})
            }
        }
    }
    @Test fun distinctMeshesAndPreview(){
        val types=TurretType.values()
        assertEquals(types.size,types.map{ArkonM7.head(it).faces}.distinct().size)
        assertEquals(types.size,types.map{ArkonM7.guns(it).faces}.distinct().size)
        assertTrue(ArkonM7.preview(WeaponLayout.defaults).faces.size>ArkonM7.preview(List(9){null}).faces.size)
    }
}
