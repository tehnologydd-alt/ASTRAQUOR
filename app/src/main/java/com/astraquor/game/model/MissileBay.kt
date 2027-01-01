package com.astraquor.game.model

import com.astraquor.game.render.ArkonM7
import com.astraquor.game.render.ShipScale
import com.badlogic.gdx.math.Vector3

/** Game-only launch animation and inventory-backed projectile events. */
class MissileBay {
    var launchAudio: ((MissileType) -> Unit)? = null
    var onSelfDestruct: ((MissileExplosion) -> Unit)? = null
    data class Projectile(val id:Int,val targetId:Int,val x:Float,val y:Float,val z:Float,
        val dx:Float,val dy:Float,val dz:Float,val type:MissileType=MissileType.STANDARD,
        val age:Float=0f,val trail:List<TrailPoint> = emptyList())
    data class TrailPoint(val x:Float,val y:Float,val z:Float,val age:Float)
    data class LaunchFx(val cell:Int,val age:Float,val type:MissileType)
    val launchFx get()=pending.filter{it.age>=.20f}.map{LaunchFx(it.cell,it.age,it.type)}
    data class Hit(val targetId:Int,val type:MissileType)
    private data class Pending(val cell:Int,val targetId:Int,val type:MissileType,var age:Float=0f,var launched:Boolean=false)
    private data class Flight(val id:Int,val targetId:Int,val type:MissileType,val position:Vector3,val direction:Vector3,var age:Float=0f,val trail:MutableList<TrailPoint> = mutableListOf(),var sampleAt:Float=0f,var travelled:Float=0f)
    private val pending=mutableListOf<Pending>()
    private val flights=mutableListOf<Flight>()
    enum class CellState { READY, RELOADING, EMPTY }
    private val reload=FloatArray(8)
    private var nextCell=0
    private var nextId=1
    val busy get()=pending.isNotEmpty()
    val lids:List<Float> get()=List(ArkonM7.launchCells.size){i->
        val p=pending.firstOrNull{it.cell==i}
        if(p==null||p.age<0f)0f else when{
            p.age<.45f->smooth(p.age/.45f)*95f
            p.age<.85f->95f
            else->(1f-smooth((p.age-.85f)/.55f))*95f
        }
    }
    val projectiles get()=flights.map{f->Projectile(f.id,f.targetId,f.position.x,f.position.y,f.position.z,f.direction.x,f.direction.y,f.direction.z,f.type,f.age,f.trail.toList())}
    fun reset(){pending.clear();flights.clear();reload.fill(0f);nextCell=0;nextId=1}
    private fun available(s:GameState,i:Int)=s.installed[1]&&s.missileCells[i]==s.selectedMissile&&reload[i]<=0f&&pending.none{it.cell==i}
    fun readyCount(s:GameState)=s.missileCells.indices.count{available(s,it)}
    fun states(s:GameState)=s.missileCells.indices.map{i->
        when{
            !s.installed[1]->CellState.EMPTY
            pending.any{it.cell==i}||reload[i]>0f->CellState.RELOADING
            available(s,i)->CellState.READY
            else->CellState.EMPTY
        }
    }
    fun prepare(s:GameState,animated:Boolean){
        val type=s.selectedMissile
        for(i in s.missileCells.indices){
            if(pending.any{it.cell==i&&!it.launched})continue
            val old=s.missileCells[i]
            if(old!=null&&old!=type){s.missileStock[old.ordinal]++;s.missileCells[i]=null;reload[i]=0f}
        }
        for(i in s.missileCells.indices){
            if(pending.any{it.cell==i&&!it.launched})continue
            if(s.missileCells[i]==null&&s.missileStock[type.ordinal]>0){
                s.missileStock[type.ordinal]--;s.missileCells[i]=type
                if(animated)reload[i]=.6f
            }
        }
    }
    fun lockLaunches(s:GameState){
        pending.filter{!it.launched}.forEach{s.missileStock[it.type.ordinal]++}
        pending.clear();reload.fill(0f)
    }
    fun cancelPending(s:GameState){
        lockLaunches(s)
        reset()
    }
    private fun target(s:GameState,id:Int):CombatTarget?{
        if(s.battle)return s.targeting.targets.firstOrNull{it.id==id&&it.hp>0}
        val c=s.trafficContacts.firstOrNull{it.id==id&&it.hullFraction>0f&&s.storyHostile(id)}?:return null
        return CombatTarget(c.id,c.name,ShipScale.fromMetres(c.position.x),ShipScale.fromMetres(c.position.y),ShipScale.fromMetres(c.position.z),faction=c.faction,shipClass=c.modelIndex)
    }
    fun request(s:GameState,targetId:Int):Int{
        if(!s.installed[1])return 0
        val victim=target(s,targetId)?:return 0
        val origin=Vector3(ShipScale.fromMetres(s.pose.x),ShipScale.fromMetres(s.pose.y),ShipScale.fromMetres(s.pose.z))
        if(origin.dst(victim.x,victim.y,victim.z)*ShipScale.WORLD_METRES>s.selectedMissile.rangeMetres)return 0
        prepare(s,false)
        val count=if(s.missileSalvo)4 else 1
        val slots=(s.missileCells.indices).map{(nextCell+it)%s.missileCells.size}
            .filter{available(s,it)}.take(count)
        for((index,cell) in slots.withIndex()){
            val type=s.missileCells[cell]?:continue
            s.missileCells[cell]=null
            pending.add(Pending(cell,targetId,type,age=-index*.12f))
            nextCell=(cell+1)%s.missileCells.size
        }
        return slots.size
    }
    private fun smooth(x:Float):Float{val t=x.coerceIn(0f,1f);return t*t*(3f-2f*t)}
    fun advance(s:GameState,seconds:Float):List<Hit>{
        val dt=seconds.coerceIn(0f,.1f)
        val hits=mutableListOf<Hit>()
        if(!s.installed[1]&&pending.isNotEmpty())lockLaunches(s)
        for(i in reload.indices)reload[i]=(reload[i]-dt).coerceAtLeast(0f)
        val queue=pending.iterator()
        while(queue.hasNext()){
            val p=queue.next();p.age+=dt
            if(!p.launched&&p.age>=.45f){
                p.launched=true
                if(target(s,p.targetId)!=null){
                    val cell=ArkonM7.launchCells[p.cell]
                    val pos=Vector3(cell.x,cell.y+.17f,cell.z).scl(ShipScale.sceneToWorld)
                    val up=Vector3(0f,1f,0f)
                    val q=s.pose.rotation();q.transform(pos);q.transform(up)
                    pos.add(ShipScale.fromMetres(s.pose.x),ShipScale.fromMetres(s.pose.y),ShipScale.fromMetres(s.pose.z))
                    flights.add(Flight(nextId++,p.targetId,p.type,pos,up))
                    launchAudio?.invoke(p.type)
                }else s.missileStock[p.type.ordinal]++
            }
            if(p.age>=1.4f)queue.remove()
        }
        if(s.installed[1])prepare(s,true)
        val iterator=flights.iterator()
        while(iterator.hasNext()){
            val f=iterator.next()
            val target=target(s,f.targetId)
            f.age+=dt
            if(target==null){iterator.remove();continue}
            if(f.travelled>=f.type.rangeMetres-.01f){
                onSelfDestruct?.invoke(MissileExplosion.at(f.id,f.type,f.position));iterator.remove();continue
            }
            val delta=Vector3(target.x,target.y,target.z).sub(f.position)
            val step=minOf((if(f.age<.35f)5f else f.type.speedMetres/ShipScale.WORLD_METRES)*dt,(f.type.rangeMetres-f.travelled)/ShipScale.WORLD_METRES)
            val hitRadius=ShipScale.radiusWorld(ShipScale.ship(target.faction,target.shipClass))
            if(f.age>=.35f&&delta.len()<=step+hitRadius){
                hits.add(Hit(f.targetId,f.type));iterator.remove();continue
            }
            if(f.age>=.35f)f.direction.lerp(delta.nor(),(dt*f.type.guidance).coerceIn(0f,1f)).nor()
            if(f.age>=f.sampleAt){
                f.trail.add(TrailPoint(f.position.x,f.position.y,f.position.z,f.age))
                f.sampleAt=f.age+.045f
            }
            f.trail.removeAll{f.age-it.age>.85f}
            while(f.trail.size>24)f.trail.removeAt(0)
            f.position.mulAdd(f.direction,step)
            f.travelled+=step*ShipScale.WORLD_METRES
            if(f.travelled>=f.type.rangeMetres-.01f){
                onSelfDestruct?.invoke(MissileExplosion.at(f.id,f.type,f.position))
                iterator.remove()
            }
        }
        return hits
    }
}
