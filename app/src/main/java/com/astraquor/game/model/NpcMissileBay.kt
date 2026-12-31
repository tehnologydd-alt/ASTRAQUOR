package com.astraquor.game.model

import com.astraquor.game.render.ArkonM7
import com.astraquor.game.render.ShipScale
import com.badlogic.gdx.math.Vector3

/** NPC-only ammunition and flight. Uses the same projectile renderer as
 * M7, but never accesses its cells, inventory, or launch animations. */
class NpcMissileBay {
    var launchAudio: ((MissileType) -> Unit)? = null
    var onSelfDestruct: ((MissileExplosion) -> Unit)? = null
    private data class Magazine(val rounds:IntArray,var next:Int=0,var wait:Float=0f)
    private data class Flight(val id:Int,val owner:Int,val type:MissileType,val position:Vector3,
        val direction:Vector3,val clearTime:Float,var age:Float=0f,
        val trail:MutableList<MissileBay.TrailPoint> = mutableListOf(),var travelled:Float=0f)
    data class Hit(val type:MissileType,val from:Vector3)
    private val magazines=mutableMapOf<Int,Magazine>()
    private val flights=mutableListOf<Flight>()
    private var nextId=-1
    private var launchWait=8f
    val projectiles get()=flights.map{f->MissileBay.Projectile(f.id,f.owner,
        f.position.x,f.position.y,f.position.z,f.direction.x,f.direction.y,f.direction.z,f.type,f.age,f.trail.toList())}
    fun reset(){magazines.clear();flights.clear();nextId=-1;launchWait=8f}
    fun ammo(id:Int)=magazines[id]?.rounds?.sum()?:0
    /** Removes only a live hostile projectile; own missiles use a separate bay. */
    fun intercept(id:Int):Boolean{
        val index=flights.indexOfFirst{it.id==id}
        if(index<0)return false
        val f=flights.removeAt(index)
        onSelfDestruct?.invoke(MissileExplosion.at(f.id,f.type,f.position))
        return true
    }

    fun advance(targets:List<CombatTarget>,pose:FlightMotion.Pose,seconds:Float):List<Hit>{
        val dt=seconds.coerceIn(0f,.1f)
        val player=Vector3(ShipScale.fromMetres(pose.x),ShipScale.fromMetres(pose.y),ShipScale.fromMetres(pose.z))
        val playerRadius=ShipScale.radiusWorld(ArkonM7.flightHull)
        launchWait=(launchWait-dt).coerceAtLeast(0f)
        for(enemy in targets.filter{it.hp>0&&it.faction in 0..3}.sortedBy{it.id}){
            val ship=ShipScale.ship(enemy.faction,enemy.shipClass)
            val cells=ship.missileCells
            if(cells.isEmpty())continue
            val mag=magazines.getOrPut(enemy.id){Magazine(IntArray(cells.size){2})}
            mag.wait=(mag.wait-dt).coerceAtLeast(0f)
            val distance=player.dst(enemy.x,enemy.y,enemy.z)
            if(launchWait>0f||mag.wait>0f||
                distance<playerRadius+ShipScale.radiusWorld(ship)+1f)continue
            val i=(cells.indices).map{(mag.next+it)%cells.size}.firstOrNull{mag.rounds[it]>0}?:continue
            val cell=cells[i]
            val scale=ShipScale.visualScale(ship)*ShipScale.sceneToWorld
            val from=Vector3(cell.x,cell.y+cell.radius*.22f,cell.z).scl(scale)
                .rotate(Vector3.Z,enemy.roll).rotate(Vector3.X,-enemy.pitch).rotate(Vector3.Y,enemy.yaw).add(enemy.x,enemy.y,enemy.z)
            val type=enemy.loadout?.missiles?.getOrNull(i)?:if(ship.lengthMeters<100)MissileType.LIGHT else MissileType.STANDARD
            if(distance*ShipScale.WORLD_METRES>type.rangeMetres)continue
            // Start outward; do not turn until above the ship's bounding sphere.
            val clearTime=((ship.radius-cell.y+cell.radius)*scale/5f+.12f).coerceAtLeast(.35f)
            flights.add(Flight(nextId--,enemy.id,type,from,Vector3(0f,1f,0f).rotate(Vector3.Z,enemy.roll).rotate(Vector3.X,-enemy.pitch).rotate(Vector3.Y,enemy.yaw),clearTime))
                    launchAudio?.invoke(type)
            mag.rounds[i]--;mag.next=(i+1)%cells.size;mag.wait=9f
            launchWait=5f
        }
        val hits=mutableListOf<Hit>()
        val iterator=flights.iterator()
        while(iterator.hasNext()){
            val f=iterator.next()
            f.age+=dt
            if(f.travelled>=f.type.rangeMetres-.01f){
                onSelfDestruct?.invoke(MissileExplosion.at(f.id,f.type,f.position));iterator.remove();continue
            }
            val delta=player.cpy().sub(f.position)
            val guided=f.age>=f.clearTime
            val step=minOf((if(guided)f.type.speedMetres/ShipScale.WORLD_METRES else 5f)*dt,(f.type.rangeMetres-f.travelled)/ShipScale.WORLD_METRES)
            if(guided&&delta.len()<=step+playerRadius){
                hits.add(Hit(f.type,f.position.cpy().sub(player)));iterator.remove();continue
            }
            if(guided)f.direction.lerp(delta.nor(),(dt*f.type.guidance).coerceIn(0f,1f)).nor()
            f.trail.add(MissileBay.TrailPoint(f.position.x,f.position.y,f.position.z,f.age))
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

