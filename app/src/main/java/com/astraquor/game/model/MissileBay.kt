package com.astraquor.game.model

import com.astraquor.game.render.ArkonM7
import com.astraquor.game.render.ShipScale
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Fictional game effect: animated hatch and delayed projectile damage. */
class MissileBay {
    data class Projectile(val id:Int,val targetId:Int,val x:Float,val y:Float,val z:Float,
        val dx:Float,val dy:Float,val dz:Float)
    private data class Pending(val cell:Int,val targetId:Int,var age:Float=0f,var launched:Boolean=false)
    private data class Flight(val id:Int,val targetId:Int,val position:Vector3,val direction:Vector3,var age:Float=0f)
    private var pending:Pending?=null
    private val flights=mutableListOf<Flight>()
    private var nextCell=0
    private var nextId=1
    val busy get()=pending!=null
    val lids:List<Float> get()=List(ArkonM7.launchCells.size){i->
        val p=pending
        if(p==null||p.cell!=i)0f else when{
            p.age<.45f->smooth(p.age/.45f)*95f
            p.age<.85f->95f
            else->(1f-smooth((p.age-.85f)/.55f))*95f
        }
    }
    val projectiles get()=flights.map{f->Projectile(f.id,f.targetId,f.position.x,f.position.y,f.position.z,f.direction.x,f.direction.y,f.direction.z)}
    fun reset(){pending=null;flights.clear();nextCell=0;nextId=1}
    fun request(targetId:Int):Boolean{
        if(busy)return false
        pending=Pending(nextCell,targetId)
        nextCell=(nextCell+1)%ArkonM7.launchCells.size
        return true
    }
    private fun smooth(x:Float):Float{val t=x.coerceIn(0f,1f);return t*t*(3f-2f*t)}
    fun advance(s:GameState,seconds:Float):List<Int>{
        val dt=seconds.coerceIn(0f,.1f)
        val hits=mutableListOf<Int>()
        val p=pending
        if(p!=null){
            p.age+=dt
            if(!p.launched&&p.age>=.45f){
                p.launched=true
                if(s.targeting.targets.any{it.id==p.targetId&&it.hp>0}){
                    val cell=ArkonM7.launchCells[p.cell]
                    val pos=Vector3(cell.x,cell.y+.17f,cell.z).scl(ShipScale.sceneToWorld)
                    val up=Vector3(0f,1f,0f)
                    val q=s.pose.rotation();q.transform(pos);q.transform(up)
                    pos.add(ShipScale.fromMetres(s.pose.x),ShipScale.fromMetres(s.pose.y),ShipScale.fromMetres(s.pose.z))
                    flights.add(Flight(nextId++,p.targetId,pos,up))
                }
            }
            if(p.age>=1.4f)pending=null
        }
        val iterator=flights.iterator()
        while(iterator.hasNext()){
            val f=iterator.next()
            val target=s.targeting.targets.firstOrNull{it.id==f.targetId&&it.hp>0}
            f.age+=dt
            if(target==null||f.age>12f){iterator.remove();continue}
            val delta=Vector3(target.x,target.y,target.z).sub(f.position)
            val step=if(f.age<.35f)5f*dt else 18f*dt
            val hitRadius=ShipScale.radiusWorld(ShipScale.ship(target.faction,target.shipClass))
            if(f.age>=.35f&&delta.len()<=step+hitRadius){
                hits.add(f.targetId);iterator.remove();continue
            }
            if(f.age>=.35f)f.direction.lerp(delta.nor(),(dt*5f).coerceIn(0f,1f)).nor()
            f.position.mulAdd(f.direction,step)
        }
        return hits
    }
}
