package com.astraquor.game.model

/** First dynamic training encounter. Timers are simulation seconds, not frames.
 * Basic training laser is available without purchased equipment. */
class BattleDirector {
    data class Pulse(val targetId:Int,val incoming:Boolean,val missile:Boolean=false,val muzzles:List<TurretRig.Muzzle> = emptyList(),val type:TurretType?=null)
    val turrets=TurretRig()
    val missiles=MissileBay()
    var automatic=true
    var lastAction="Ожидание"
        private set
    private val cooldown=FloatArray(6)
    private var age=0f
    private var energyCarry=0f
    private var evade=0f
    private var guard=0f
    private val flashes=mutableListOf<Pair<Pulse,Float>>()
    val pulses get()=flashes.map{it.first}
    fun begin(){
        cooldown.fill(0f);age=0f;energyCarry=0f;evade=0f;guard=0f;flashes.clear()
        automatic=true;lastAction="Построение";turrets.reset();missiles.reset()
    }
    fun ready(i:Int)=i in cooldown.indices&&cooldown[i]<=0f
    fun action(s:GameState,i:Int):Boolean{
        if(!s.battle||s.hp<=0||!ready(i))return false
        val target=s.targeting.selected?:return false
        var cost=when(i){0->0;1->95;2->100;3->120;4->85;5->55;else->return false}
        if(s.energy<cost)return false
        val distance=s.targeting.distance(target)
        when(i){
            0,1->{
                if(i==1&&(!s.installed[1]||missiles.busy))return false
                if(i==1&&distance>6500f)return false
                val muzzles=if(i==0)turrets.shot(target.id,distance,s.energy) else emptyList()
                if(i==0&&muzzles.isEmpty())return false
                if(i==1){
                    if(!missiles.request(target.id))return false
                }else{
                    val type=turrets.lastFired?:return false
                    cost=type.energy
                    flashes.add(Pulse(target.id,false,false,muzzles,type) to .26f)
                    val dmg=type.damage*(if(s.installed[0])2 else 1)
                    if(s.targeting.damage(target.id,dmg)){s.kills++;s.log("Бой: уничтожен "+target.name)}
                }
            }
            2->{if(!s.installed[3]||s.shield>=6200)return false;s.shield=(s.shield+650).coerceAtMost(6200);guard=2f}
            3->{if(!s.installed[9]||s.hp>=24800)return false;s.hp=(s.hp+700).coerceAtMost(24800)}
            4->{if(!s.installed[10]||distance>4200f)return false;s.targeting.jam(target.id)}
            5->{evade=2f}
        }
        s.energy-=cost
        cooldown[i]=if(i==0)turrets.lastFired?.interval?:1.2f else floatArrayOf(1.2f,5f,6f,9f,8f,5f)[i]
        lastAction=if(i==0)turrets.lastFired?.label?:"Огонь" else Catalog.abilities[i]
        if(s.targeting.selected==null){s.battle=false;s.log("Бой: учебный бой завершён")}
        return true
    }
    fun advance(s:GameState,seconds:Float){
        if(!s.battle)return
        val dt=seconds.coerceIn(0f,.1f);age+=dt
        cooldown.indices.forEach{cooldown[it]=(cooldown[it]-dt).coerceAtLeast(0f)}
        evade=(evade-dt).coerceAtLeast(0f);guard=(guard-dt).coerceAtLeast(0f)
        for(i in flashes.lastIndex downTo 0){
            val f=flashes[i];if(f.second<=dt)flashes.removeAt(i)else flashes[i]=f.first to f.second-dt
        }
        energyCarry+=dt*(if(s.installed[4])40f else 22f)
        val gain=energyCarry.toInt();energyCarry-=gain;s.energy=(s.energy+gain).coerceAtMost(1250)
        val incoming=s.targeting.advance(s.pose,dt)
        for(id in missiles.advance(s,dt)){
            val victim=s.targeting.targets.firstOrNull{it.id==id&&it.hp>0}?:continue
            if(s.targeting.damage(id,2100)){s.kills++;s.log("Бой: уничтожен "+victim.name)}
            lastAction="Попадание ракеты"
        }
        if(s.targeting.selected==null){s.battle=false;s.log("Бой: учебный бой завершён");return}
        val target=s.targeting.selected
        val local=target?.let{s.targeting.relative(it).scl(com.astraquor.game.render.ShipScale.worldToScene)}
        if(local!=null)s.pose.rotation().conjugate().transform(local)
        turrets.advance(target?.id,local,dt)
        if(age<2f)return
        for(id in incoming){
            if(automatic&&ready(5)&&kotlin.math.abs(s.speed)>80)action(s,5)
            flashes.add(Pulse(id,true) to .26f)
            var dmg=if(evade>0f)80 else if(guard>0f)140 else if(kotlin.math.abs(s.speed)>300)190 else 320
            val a=minOf(s.shield,dmg);s.shield-=a;dmg-=a
            val b=minOf(s.armor,dmg);s.armor-=b;dmg-=b
            s.hp=(s.hp-dmg).coerceAtLeast(0)
            if(s.hp==0){s.battle=false;s.stopFlight();s.log("Бой: корабль потерял боеспособность");return}
        }
        if(automatic){
            if(s.shield<4000)action(s,2)
            if(s.hp<18000)action(s,3)
            action(s,4);action(s,1);action(s,0)
        }
    }
}
