package com.astraquor.game.model

/** A miner uses the same finite asteroid inventory as the player's drones. */
data class MiningSite(val id:Int,val centre:TrafficPoint,val radius:Double){
    companion object{
        fun from(d:Deposit)=MiningSite(d.id,TrafficPoint(d.x,d.y,d.z),d.radiusMetres.toDouble())
    }
}
object NpcMining{
    fun rate(model:Int)=if(model==4)2.0 else 4.0
    private fun freeMass(m:IntArray,c:FleetCargo)=c.massKg-CargoItem.values().sumOf{it.kg.toLong()*m[it.ordinal]}
    private fun freeVolume(m:IntArray,c:FleetCargo)=c.volumeLitres-CargoItem.values().sumOf{it.litres.toLong()*m[it.ordinal]}
    fun canExtract(d:Deposit,m:IntArray,c:FleetCargo):Boolean{
        val mass=freeMass(m,c);val volume=freeVolume(m,c)
        return (0..5).any{val item=CargoItem.values()[it];d.remaining[it]>0&&mass>=item.kg&&volume>=item.litres}
    }
    fun take(d:Deposit,m:IntArray,c:FleetCargo,units:Int):Int{
        var mass=freeMass(m,c);var volume=freeVolume(m,c)
        var left=units.coerceAtLeast(0)
        for(i in (listOf(d.mineralType)+(0..5)).distinct()){
            val item=CargoItem.values()[i]
            val n=minOf(left.toLong(),d.remaining[i].coerceAtLeast(0).toLong(),
                (mass/item.kg).coerceAtLeast(0),(volume/item.litres).coerceAtLeast(0)).toInt()
            if(n==0)continue
            d.remaining[i]-=n;m[i]+=n;left-=n
            mass-=n.toLong()*item.kg;volume-=n.toLong()*item.litres
            if(left==0)break
        }
        return units.coerceAtLeast(0)-left
    }
    /** Initial local ore buffer; stop departures when it is filled.
     * The trade terminal holds stock for onward deliveries, not unlimited ore. */
    fun needs(d:Deposit,market:StationEconomy,station:Int,inbound:IntArray?=null):Boolean =
        (0..5).any{i->d.remaining[i]>0&&shortage(market,station,i)>(inbound?.get(i)?:0)}
    internal fun shortage(market:StationEconomy,station:Int,index:Int):Int{
        val target=when(market.role(station)){
            StationKind.REFINERY->1200
            StationKind.TRADE->2200
            else->0
        }
        val scaled=if(index==5)target/5 else target
        return (scaled-market.quantity(station,CargoItem.values()[index])).coerceAtLeast(0)
    }

    /** A visiting miner extracts only ore for the host's actual shortages,
     * from the original finite deposit. Existing cargo reserves that demand. */
    fun canExtractForMarket(d:Deposit,m:IntArray,c:FleetCargo,market:StationEconomy,station:Int,inbound:IntArray?=null):Boolean{
        val mass=freeMass(m,c);val volume=freeVolume(m,c)
        return (0..5).any{i->
            val item=CargoItem.values()[i]
            d.remaining[i]>0&&shortage(market,station,i)>m[i]+(inbound?.get(i)?:0)&&mass>=item.kg&&volume>=item.litres
        }
    }
    fun takeForMarket(d:Deposit,m:IntArray,c:FleetCargo,units:Int,market:StationEconomy,station:Int,inbound:IntArray?=null):Int{
        var mass=freeMass(m,c);var volume=freeVolume(m,c);var left=units.coerceAtLeast(0)
        for(i in (listOf(d.mineralType)+(0..5)).distinct()){
            val item=CargoItem.values()[i]
            val n=minOf(left.toLong(),d.remaining[i].coerceAtLeast(0).toLong(),(shortage(market,station,i)-m[i]-(inbound?.get(i)?:0)).coerceAtLeast(0).toLong(),
                (mass/item.kg).coerceAtLeast(0),(volume/item.litres).coerceAtLeast(0)).toInt()
            if(n<=0)continue
            d.remaining[i]-=n;m[i]+=n;left-=n;mass-=n.toLong()*item.kg;volume-=n.toLong()*item.litres
            if(left==0)break
        }
        return units.coerceAtLeast(0)-left
    }
    fun chooseForStation(deposits:List<Deposit>,market:StationEconomy,station:Int,reserved:Set<Int>,inbound:IntArray?=null):MiningSite? =
        deposits.filter{it.id !in reserved&&needs(it,market,station,inbound)}
            .sortedWith(compareByDescending<Deposit>{d->(0..5).sumOf{i->minOf(d.remaining[i],(shortage(market,station,i)-(inbound?.get(i)?:0)).coerceAtLeast(0))}}
                .thenByDescending{it.remaining.sum()}.thenBy{it.id})
            .firstOrNull()?.let{MiningSite.from(it)}
    fun choose(deposits:List<Deposit>,market:StationEconomy,reserved:Set<Int>):MiningSite? =
        deposits.filter{!it.depleted&&it.id !in reserved}
            .sortedWith(compareBy<Deposit>{market.quantity(1,CargoItem.values()[it.mineralType])}
                .thenByDescending{it.remaining.sum()}.thenBy{it.id})
            .firstOrNull()?.let{MiningSite.from(it)}
}

/** NPC equivalent of the player's mining wing: four physical drones, each
 * with a ten-tonne load, five-second working stop and distinct return event.
 * Route-local time makes flight progress deterministic across save/load;
 * ore is moved atomically only on a landing, as in MiningFleet. */
object NpcMiningDroneOps{
    const val WINDOW=180.0
    const val COUNT=MiningFleet.COUNT
    private const val OUT=7.0
    private const val WORK=5.0
    private const val BACK=7.0
    const val SORTIE=OUT+WORK+BACK
    private const val PERIOD=21.0
    private const val STAGGER=.8
    data class Flight(val id:Int,val phase:MiningFleet.Phase,val progress:Float)
    private fun starts(id:Int,window:Double,stop:Double?)=
        generateSequence(id*STAGGER){it+PERIOD}.takeWhile{
            it+SORTIE<=window+1e-6&&(stop==null||it<stop)
        }
    fun flights(elapsed:Double,stop:Double?=null,window:Double=WINDOW):List<Flight>{
        return List(COUNT){id->
            val start=starts(id,window,stop).lastOrNull{it<=elapsed}
            val t=if(start==null)-1.0 else elapsed-start
            when{
                t<0||t>=SORTIE->Flight(id,MiningFleet.Phase.DOCKED,0f)
                t<OUT->Flight(id,MiningFleet.Phase.OUTBOUND,(t/OUT).toFloat())
                t<OUT+WORK->Flight(id,MiningFleet.Phase.DRILL,((t-OUT)/WORK).toFloat())
                else->Flight(id,MiningFleet.Phase.RETURN,((t-OUT-WORK)/BACK).toFloat())
            }
        }
    }
    fun landings(before:Double,after:Double,stop:Double?=null,window:Double=WINDOW):Int{
        if(after<=before)return 0
        return (0 until COUNT).sumOf{id->starts(id,window,stop).count{start->
            val landing=start+SORTIE
            landing>before&&landing<=after
        }}
    }
}
