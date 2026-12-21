package com.astraquor.game.model

/** Counts live, actually equipped military hulls, not an invented fleet score.
 * A docked ship is counted only if its hull and shield/armor are combat-ready. */
internal data class FleetReadiness(val ready:Int=0,val mediumOrLarger:Int=0,
    val militaryTotal:Int=ready,val logisticsPercent:Int=100,val patrolReady:Int=ready,val complete:Boolean=true,val industrialPercent:Int=100){
    val combatPercent get()=if(militaryTotal==0)0 else ready*100/militaryTotal
}

internal class DiplomacyDirector(private val diplomacy:FactionDiplomacy,
    private val settleWar:(WarOutcome)->Unit = {},
    private val peaceActive:(Int,Int)->Boolean = {_,_->false}
){
    private data class PairState(val a:Int,val b:Int,var observed:FactionRelation=FactionRelation.NEUTRAL,
        var age:Int=0,var cycle:Int=0,var lostA:Int=0,var lostB:Int=0,var costA:Long=0L,var costB:Long=0L)
    private val pairs=(0..3).flatMap{a->(a+1..3).map{b->PairState(a,b)}}
    private var carry=0.0
    private var seconds=0
    // Conflicts are plausible only between reachable neighbours, including
    // a short approach across independent territory.
    private val neighbours by lazy{
        val result=mutableSetOf<Pair<Int,Int>>()
        for(s in GalaxyCatalog.systems){
            val a=s.stationFaction?:continue
            for(n in GalaxyCatalog.reachable(s.name,3)){
                val b=n.stationFaction?:continue
                if(a!=b)result.add(minOf(a,b) to maxOf(a,b))
            }
        }
        result
    }
    fun enemy(a:Int,b:Int)=a in 0..3&&b in 0..3&&a!=b&&diplomacy.relation(a,b)==FactionRelation.WAR
    fun loss(victim:Int,attacker:Int)=loss(victim,attacker,10_000L)
    fun loss(victim:Int,attacker:Int,materialValue:Long){
        if(!enemy(victim,attacker))return
        val p=pairs.firstOrNull{it.a==minOf(victim,attacker)&&it.b==maxOf(victim,attacker)}?:return
        if(p.observed!=FactionRelation.WAR){p.observed=FactionRelation.WAR;p.age=0;clearLosses(p)}
        val value=materialValue.coerceIn(1L,WarOutcome.MAX_COST)
        if(victim==p.a){p.lostA=(p.lostA+1).coerceAtMost(9999);p.costA=(p.costA+value).coerceAtMost(WarOutcome.MAX_COST)}
        else{p.lostB=(p.lostB+1).coerceAtMost(9999);p.costB=(p.costB+value).coerceAtMost(WarOutcome.MAX_COST)}
    }
    private fun ready(s:FleetReadiness)=s.complete&&s.ready>=8&&s.mediumOrLarger>=2&&
        s.combatPercent>=70&&s.logisticsPercent>=70&&s.patrolReady>=1&&s.industrialPercent>=50
    private fun exhausted(s:FleetReadiness)=s.complete&&
        (s.ready<5||s.mediumOrLarger==0||s.combatPercent<50||s.logisticsPercent<40||s.patrolReady==0||s.industrialPercent<20)
    private fun elsewhereAtWar(faction:Int,other:Int)=(0..3).any{it!=other&&enemy(faction,it)}
    private fun clearLosses(p:PairState){p.lostA=0;p.lostB=0;p.costA=0;p.costB=0}
    private fun change(p:PairState,to:FactionRelation,reason:String,event:(Int,Int,FactionRelation,String)->Unit){
        if(to==FactionRelation.TRUCE&&p.observed==FactionRelation.WAR)settleWar(WarOutcome(p.a,p.b,p.lostA,p.lostB,p.costA,p.costB))
        diplomacy.set(p.a,p.b,to);p.observed=to;p.age=0
        if(to==FactionRelation.WAR)clearLosses(p)
        if(to==FactionRelation.TRUCE)p.cycle=(p.cycle+1)%100_000
        event(p.a,p.b,to,reason)
    }
    private fun tick(fleets:()->List<FleetReadiness>,event:(Int,Int,FactionRelation,String)->Unit){
        val status=fleets()
        if(status.size!=4)return
        for((index,p) in pairs.withIndex()){
            val actual=diplomacy.relation(p.a,p.b)
            if(actual!=p.observed){p.observed=actual;p.age=0;clearLosses(p)}
            p.age=(p.age+10).coerceAtMost(100_000)
            val a=status[p.a];val b=status[p.b]
            val censusReady=a.complete&&b.complete
            val prepared=ready(a)&&ready(b)&&(p.a to p.b) in neighbours
            val free=!elsewhereAtWar(p.a,p.b)&&!elsewhereAtWar(p.b,p.a)&&!peaceActive(p.a,p.b)
            // Deterministic stagger, so all six agreements don't flip together.
            val stagger=((index*47+p.cycle*31)%160)
            when(actual){
                FactionRelation.NEUTRAL->if(p.age>=120+stagger)
                    change(p,FactionRelation.FRIENDLY,"Начало переговоров",event)
                FactionRelation.FRIENDLY->if(p.age>=160+stagger)
                    change(p,FactionRelation.ALLIANCE,"Заключён союз",event)
                FactionRelation.ALLIANCE->if(prepared&&free&&p.age>=360+stagger)
                    change(p,FactionRelation.TENSION,"Флоты восстановлены, снабжение устойчиво",event)
                FactionRelation.TENSION->{
                    if(prepared&&free&&p.age>=100+stagger/2)
                        change(p,FactionRelation.WAR,"Обе стороны боеготовы",event)
                    else if(censusReady&&p.age>=360&&(!prepared||!free))
                        change(p,FactionRelation.FRIENDLY,"Деэскалация",event)
                }
                FactionRelation.WAR->{
                    if(p.age>=180&&(censusReady&&(exhausted(a)||exhausted(b))||p.lostA>=5||p.lostB>=5))
                        change(p,FactionRelation.TRUCE,"Потери флота или нарушение снабжения",event)
                    else if(censusReady&&p.age>=1440+stagger)
                        change(p,FactionRelation.TRUCE,"Закончилась военная кампания",event)
                }
                FactionRelation.TRUCE->if(p.age>=300+stagger)
                    change(p,FactionRelation.FRIENDLY,"Переговоры после перемирия",event)
            }
        }
    }
    fun advance(dt:Double,fleets:()->List<FleetReadiness>,event:(Int,Int,FactionRelation,String)->Unit){
        if(!dt.isFinite()||dt<=0)return
        carry+=dt
        while(carry>=1.0){
            carry-=1.0;seconds=(seconds+1)%10
            if(seconds==0)tick(fleets,event)
        }
    }
    fun reset(){pairs.forEach{it.observed=FactionRelation.NEUTRAL;it.age=0;it.cycle=0;clearLosses(it)};carry=0.0;seconds=0}
    fun encode()="2|$carry|$seconds|"+pairs.joinToString(";"){p->
        listOf(p.observed.name,p.age,p.cycle,p.lostA,p.lostB,p.costA,p.costB).joinToString(",")
    }
    fun restore(value:String?):Boolean{
        if(value==null){reset();return true}
        val f=value.split('|',limit=4)
        if(f.size!=4||f[0] !in listOf("1","2"))return false
        val legacy=f[0]=="1"
        val c=f[1].toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0&&it<1}?:return false
        val secs=f[2].toIntOrNull()?.takeIf{it in 0..9}?:return false
        val records=f[3].split(';')
        if(records.size!=pairs.size)return false
        val restored=records.map{r->
            val p=r.split(',');if(p.size!=(if(legacy)5 else 7))return false
            val relation=FactionRelation.values().firstOrNull{it.name==p[0]}?:return false
            val age=p[1].toIntOrNull()?.takeIf{it in 0..100_000}?:return false
            val cycle=p[2].toIntOrNull()?.takeIf{it in 0 until 100_000}?:return false
            val a=p[3].toIntOrNull()?.takeIf{it in 0..9999}?:return false
            val b=p[4].toIntOrNull()?.takeIf{it in 0..9999}?:return false
            val ca=if(legacy)a*10_000L else p[5].toLongOrNull()?.takeIf{it in 0..WarOutcome.MAX_COST}?:return false
            val cb=if(legacy)b*10_000L else p[6].toLongOrNull()?.takeIf{it in 0..WarOutcome.MAX_COST}?:return false
            PairState(0,1,relation,age,cycle,a,b,ca,cb)
        }
        restored.forEachIndexed{i,r->pairs[i].apply{observed=r.observed;age=r.age;cycle=r.cycle;lostA=r.lostA;lostB=r.lostB;costA=r.costA;costB=r.costB}}
        carry=c;seconds=secs
        return true
    }
}
