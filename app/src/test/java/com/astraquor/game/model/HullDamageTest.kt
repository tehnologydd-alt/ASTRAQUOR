package com.astraquor.game.model

import com.badlogic.gdx.math.Vector3
import org.junit.Assert.*
import org.junit.Test

class HullDamageTest {
    @Test fun scorchTrianglesFollowRealHullSurface(){
        val d=HullDamage()
        val spot=d.record(Vector3(1f,.2f,-.4f),1200,WeaponLayout.defaults)!!
        val tris=com.astraquor.game.render.HullScorch.build(spot)
        assertTrue("A structural hit must leave visible surface geometry",tris.isNotEmpty())
        val n=Vector3(spot.nx,spot.ny,spot.nz)
        val faces=com.astraquor.game.render.ArkonM7.flightHull.faces
        val hit=Vector3()
        // A camera or a flat tangent disc must not determine the decal surface.
        for(t in tris.filterIndexed{i,_->i%maxOf(1,tris.size/12)==0}){
            for(p in listOf(t.a.cpy().add(t.b).add(t.c).scl(1f/3f))){
                val ray=com.badlogic.gdx.math.collision.Ray(p.cpy().mulAdd(n,.01f),n.cpy().scl(-1f))
                assertTrue(faces.any{face->
                    com.badlogic.gdx.math.Intersector.intersectRayTriangle(ray,face.a,face.b,face.c,hit)&&hit.dst(p)<.025f
                })
            }
        }
    }

    @Test fun noStructuralDamageNoMarks(){
        val s=GameState()
        s.applyHullImpact(0,Vector3.X)
        assertTrue(s.hullDamage.snapshot.isEmpty())
        s.shield=0
        val armor=s.armor
        val contact=s.applyHullImpact(500,Vector3.X)
        assertNotNull(contact)
        assertEquals(contact,s.hullDamage.snapshot.single())
        assertTrue(s.armor<armor)
        assertTrue(s.hullDamage.snapshot.isNotEmpty())
        val before=s.hullDamage.snapshot
        s.shield=s.maxShield
        s.reconcileHullDamage()
        assertEquals(before,s.hullDamage.snapshot)
        s.armor=s.maxArmor;s.hp=s.maxHull
        s.reconcileHullDamage()
        assertTrue(s.hullDamage.snapshot.isEmpty())
    }

    @Test fun identicalHitRetainsAnchorAndAccumulates(){
        val damage=HullDamage()
        val first=damage.record(Vector3(1f,.25f,.1f),80,WeaponLayout.defaults)!!
        repeat(40){
            val next=damage.record(Vector3(1f,.25f,.1f),80,WeaponLayout.defaults)!!
            assertEquals(first.id,next.id)
            assertEquals(first,next.copy(points=first.points))
        }
        assertEquals(3280,damage.snapshot.single().points)
        val before=damage.snapshot.single()
        for(a in 0 until 16)for(e in -3..3){
            val az=a*Math.PI/8;val el=e*Math.PI/6
            damage.record(Vector3((kotlin.math.sin(az)*kotlin.math.cos(el)).toFloat(),
                kotlin.math.sin(el).toFloat(),(kotlin.math.cos(az)*kotlin.math.cos(el)).toFloat()),10,WeaponLayout.defaults)
        }
        val after=damage.snapshot.first{it.id==before.id}
        assertEquals(before,after.copy(points=before.points))
        assertTrue(damage.snapshot.size<=HullDamage.LIMIT)
    }

    @Test fun boundedLocalMarksAndSaveRoundTrip(){
        val damage=HullDamage()
        repeat(80){i->damage.record(Vector3(1f,.5f,(i%5-2)*.3f),100,WeaponLayout.defaults)}
        damage.record(Vector3.Y,100,WeaponLayout.defaults)
        val spots=damage.snapshot
        assertTrue(spots.isNotEmpty())
        assertTrue(spots.size<=HullDamage.LIMIT)
        assertTrue(spots.any{it.turret>=0})
        assertTrue(spots.all{it.x.isFinite()&&it.y.isFinite()&&it.z.isFinite()})
        assertTrue(spots.all{Vector3(it.nx,it.ny,it.nz).len2() in .98f..1.02f})
        val restored=HullDamage()
        restored.restore(damage.encode())
        assertEquals(spots.map{it.id to it.points},restored.snapshot.map{it.id to it.points})
        val total=restored.snapshot.sumOf{it.points}
        restored.reconcile(total-150)
        assertEquals(total-150,restored.snapshot.sumOf{it.points})
        restored.reconcile(0)
        assertTrue(restored.snapshot.isEmpty())
    }
}
