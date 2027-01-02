package com.astraquor.game.model

class HuntCampaign {
    companion object {
        const val TITLE="Охота за M7"
        const val PURSUER_FACTION=1
        private fun c(text:String,next:String)=StoryCampaign.Choice(text,next)
        private fun n(speaker:String,text:String,vararg choices:StoryCampaign.Choice)=StoryCampaign.Node(speaker,text,choices.toList())
        val nodes=mapOf(
            "start" to n("АСТРА","После происшествия с конвоем перехвачен запрос на идентификацию М7. Кто-то связал наш энергетический след с пространственным экспериментом. Военные интересуются двигателем.",c("Открыть канал связи","offer"),c("Не отвечать","refuse")),
            "offer" to n("Представитель фракции","Мы предлагаем вознаграждение за доступ к техническим данным вашего двигателя.",c("Уточнить условия","terms"),c("Отказать","refuse"),c("Искать союзника","ally")),
            "terms" to n("Виктор Крамер","Полный доступ позволит им воспроизвести нашу технологию. Предлагаю передать только обезличенные результаты измерений.",c("Предложить ограниченные данные","limited"),c("Отказаться","refuse")),
            "limited" to n("Представитель фракции","Нам необходимы полные чертежи. Ваше предложение недостаточно.",c("Прекратить переговоры","refuse"),c("Искать защиту","ally")),
            "refuse" to StoryCampaign.Node("Кира Восс","Зафиксированы признаки подготовки перехвата. Рекомендую боевую готовность.",outcome="Подготовиться к перехвату"),
            "ally" to StoryCampaign.Node("Эрик Вальд","Нужно найти знакомую фракцию, готовую предоставить временную защиту. Стыкуйтесь с указанной станцией и запросите гарантии.",outcome="Найти союзника")
        )
    }
    private val fleet=mutableMapOf<Int,NpcMaintenance>()
    private var sector=""
    private var anchor=TrafficPoint(0.0,0.0,0.0)
    private var delay=0.0
    private var course=NpcFlight.ZERO
    private var travel=NpcFlight.ZERO
    private var roll=0f
    var replayCount=0
        private set
    private var rewardClaimed=false
    var paidReward=0
        private set
    fun replay():Boolean{
        if(!available)return false
        val count=replayCount+1
        reset();replayCount=count;available=true
        return true
    }
    var combatBriefed=false
        private set
    fun acknowledgeBriefing(){combatBriefed=true}
    val needsBriefing get()=available&&result.isEmpty()&&nodeId in listOf("refuse","ally")&&!combatBriefed
    var result=""
        private set
    fun owns(id:Int)=id in 930000..930003
    private fun ship(id:Int)=fleet.getOrPut(id){NpcMaintenance(NpcShipyard.commission(id,FleetHullKey(1,false,if(id==930000)2 else 0)))}
    fun hostileToPlayer(id:Int)=combatBriefed&&available&&nodeId in listOf("refuse","ally")&&result.isEmpty()&&owns(id)&&ship(id).hullFraction>0f
    internal fun drainSolarShield(id:Int,amount:Int):Int=if(owns(id))ship(id).drainShield(amount) else 0
    fun damage(id:Int,amount:Int)=combatBriefed&&owns(id)&&amount>0&&ship(id).hullFraction>0f&&ship(id).damage(amount)
    fun advance(name:String,pose:FlightMotion.Pose,dt:Double):Int{
        if(!combatBriefed||!available||nodeId !in listOf("refuse","ally")||result.isNotEmpty())return 0
        if(ship(930000).hullFraction<=0f){result="Командный корабль уничтожен · преследование прекращено";val reward=if(rewardClaimed)0 else 80000;rewardClaimed=true;paidReward=reward;return reward}
        if(name!=sector){sector=name;delay=25.0;course=NpcFlight.ZERO;travel=NpcFlight.ZERO;roll=0f;anchor=TrafficPoint(pose.x+9000.0,pose.y+1500.0,pose.z)}
        if(delay>0.0){delay=(delay-dt).coerceAtLeast(0.0);return 0}
        val delta=TrafficPoint(pose.x,pose.y,pose.z)-anchor
        val step=dt.coerceIn(0.0,.1)
        travel=NpcFlight.ZERO
        if(delta.length()>2500.0&&step>0.0){
            val speed=minOf(350.0,(delta.length()-2500.0)/step)
            travel=NpcFlight.velocity(course,delta,speed,12.0,step)
            roll=NpcFlight.bank(roll,NpcFlight.yaw(course),NpcFlight.yaw(travel),NpcFlight.pitch(travel),step)
            course=travel
            anchor+=travel*step
        }else roll=NpcFlight.bank(roll,0f,0f,0f,step)
        return 0
    }
    fun contacts(name:String):List<TrafficContact>{
        if(!combatBriefed||name!=sector||sector.isEmpty()||delay>0.0||nodeId !in listOf("refuse","ally")||result.isNotEmpty())return emptyList()
        return (930000..930003).filter{ship(it).hullFraction>0f}.map{id->val m=ship(id);val i=id-930000;TrafficContact(id,if(i==0)"Командный корабль преследователей" else "Перехватчик M7 "+i,false,if(i==0)2 else 0,TrafficHull(if(i==0)180 else 60,30.0,18.0),anchor+TrafficPoint(0.0,(i-1)*500.0,i*700.0),NpcFlight.yaw(course),NpcFlight.pitch(course),TrafficPhase.TRANSIT,-1,"","Преследование M7",loadout=m.fit,faction=PURSUER_FACTION,hullFraction=m.hullFraction,armorPoints=m.armor,shieldPoints=m.shield,missileMask=m.missileMask,velocity=travel,roll=roll).withTravelHeading()}
    }
    var protectionSector=""
        private set
    /** Keep a valid diplomatic destination stable; reselect if relations change. */
    fun prepareProtection(name:String,standing:(GalaxySystem)->Int?){
        if(nodeId!="ally"||result.isNotEmpty())return
        fun eligible(system:GalaxySystem):Int?{
            val faction=system.stationFaction?:return null
            if(faction==PURSUER_FACTION||system.stations.isEmpty())return null
            return standing(system)?.takeIf{it>=PlayerStanding.NEUTRAL.min}
        }
        if(GalaxyCatalog.find(protectionSector)?.let{eligible(it)}!=null)return
        protectionSector=GalaxyCatalog.systems.mapNotNull{system->
            val reputation=eligible(system)?:return@mapNotNull null
            val hops=GalaxyCatalog.jumpDistance(name,system.name)
            if(hops<0)null else Triple(system,reputation,hops)
        }.minWithOrNull(compareBy<Triple<GalaxySystem,Int,Int>>{if(it.second>=PlayerStanding.FRIENDLY.min)0 else 1}
            .thenBy{it.third}.thenByDescending{it.second}.thenBy{it.first.id})?.first?.name.orEmpty()
    }
    fun abandonProtection():Boolean{
        if(nodeId!="ally"||result.isNotEmpty())return false
        nodeId="refuse";protectionSector=""
        return true
    }
    fun acceptProtection(name:String,docked:Boolean):Boolean{
        if(nodeId!="ally"||result.isNotEmpty()||!docked||name!=protectionSector||name.isEmpty())return false
        result="Получены гарантии безопасности M7 · преследование прекращено";return true
    }
    var nodeId="start"
        private set
    var available=false
        private set
    val current get()=nodes.getValue(nodeId)
    fun unlock(){available=true}
    fun choose(index:Int):Boolean{
        if(!available)return false
        val next=current.choices.getOrNull(index)?.next?:return false
        if(next !in nodes)return false
        nodeId=next
        return true
    }
    fun restore(value:String){course=NpcFlight.ZERO;travel=NpcFlight.ZERO;roll=0f;val p=value.split(";");available=p.firstOrNull()=="true";nodeId=p.getOrNull(1)?.takeIf{it in nodes}?:"start";result=p.getOrNull(2).orEmpty();sector=p.getOrNull(3).orEmpty();val xyz=p.getOrNull(4)?.split(",")?.mapNotNull{it.toDoubleOrNull()};if(xyz?.size==3)anchor=TrafficPoint(xyz[0],xyz[1],xyz[2]);delay=p.getOrNull(5)?.toDoubleOrNull()?:0.0;protectionSector=p.getOrNull(7).orEmpty();combatBriefed=p.getOrNull(8)=="true";rewardClaimed=p.getOrNull(9)=="true"||result.isNotEmpty();replayCount=p.getOrNull(10)?.toIntOrNull()?:0;paidReward=p.getOrNull(11)?.toIntOrNull()?:0;fleet.clear();p.getOrNull(6)?.split("|")?.forEachIndexed{i,v->if(i<4&&v.isNotEmpty())ship(930000+i).restore(v)}}
    fun encode()=listOf(available,nodeId,result,sector,listOf(anchor.x,anchor.y,anchor.z).joinToString(","),delay,(930000..930003).joinToString("|"){ship(it).encode()},protectionSector,combatBriefed,rewardClaimed,replayCount,paidReward).joinToString(";")
    fun reset(){course=NpcFlight.ZERO;travel=NpcFlight.ZERO;roll=0f;paidReward=0;replayCount=0;rewardClaimed=false;combatBriefed=false;available=false;nodeId="start";fleet.clear();sector="";result="";delay=0.0;protectionSector=""}
}
