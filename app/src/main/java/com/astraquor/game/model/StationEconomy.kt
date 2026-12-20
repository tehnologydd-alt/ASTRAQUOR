package com.astraquor.game.model

/** Local finite stocks and purses, shared by NPC logistics and player trade.
 * All transfers are integer cargo units using the original CargoItem sizes. */
class StationEconomy {
    private val itemCount=CargoItem.values().size
    private val stock=Array(4){IntArray(itemCount)}
    private val funds=IntArray(4){2_000_000}
    private var productionTime=0.0
    var deliveredKg=0L
        private set
    init{
        seed(0,listOf(CargoItem.STEEL,CargoItem.NICKEL_ALLOY,CargoItem.COPPER,CargoItem.SILICON),300)
        seed(0,listOf(CargoItem.ARMOR_PANEL,CargoItem.CHIP,CargoItem.FRAME,CargoItem.MOTOR),120)
        seed(1,CargoItem.values().take(6),800)
        seed(1,CargoItem.values().drop(6).take(6),240)
        seed(2,CargoItem.values().take(6),1800)
        seed(2,CargoItem.values().filter{it.tradeable&&it.group.ordinal>=6},100)
        seed(3,listOf(CargoItem.STEEL,CargoItem.NICKEL_ALLOY,CargoItem.ARMOR_PANEL,CargoItem.CHIP),220)
    }
    private fun seed(station:Int,items:List<CargoItem>,count:Int){items.forEach{stock[station][it.ordinal]=count}}
    fun quantity(station:Int,item:CargoItem)=stock.getOrNull(station)?.get(item.ordinal)?:0
    fun balance(station:Int)=funds.getOrElse(station){0}
    fun room(station:Int,item:CargoItem)=if(station in stock.indices)LIMIT-quantity(station,item) else 0
    fun take(station:Int,item:CargoItem,count:Int):Boolean{
        if(station !in stock.indices||count<=0||quantity(station,item)<count)return false
        stock[station][item.ordinal]-=count;return true
    }
    /** Atomic reservation: a missing component cannot debit another item. */
    fun takeBatch(station:Int,items:Map<CargoItem,Int>):Boolean{
        if(station !in stock.indices||items.isEmpty()||items.any{(item,n)->n<=0||quantity(station,item)<n})return false
        items.forEach{(item,n)->stock[station][item.ordinal]-=n}
        return true
    }
    fun fabricate(station:Int,output:CargoItem,inputs:Map<CargoItem,Int>):Boolean{
        if(room(station,output)<1||output in inputs||!takeBatch(station,inputs))return false
        return put(station,output,1)
    }
    fun put(station:Int,item:CargoItem,count:Int):Boolean{
        if(station !in stock.indices||count<=0||room(station,item)<count)return false
        stock[station][item.ordinal]+=count;return true
    }
    fun buyPrice(item:CargoItem)=if(!item.tradeable)0 else ((item.price.toLong()*115+99)/100).toInt().coerceAtLeast(1)
    fun sellPrice(item:CargoItem)=if(!item.tradeable)0 else (item.price*85/100).coerceAtLeast(1)
    fun receiveCredits(station:Int,amount:Long):Boolean{
        if(station !in funds.indices||amount<=0||funds[station].toLong()+amount>Int.MAX_VALUE)return false
        funds[station]+=amount.toInt();return true
    }
    fun payCredits(station:Int,amount:Long):Boolean{
        if(station !in funds.indices||amount<=0||amount>funds[station])return false
        funds[station]-=amount.toInt();return true
    }
    /** NPC transfers conserve stock plus freight. No delivery is invented. */
    fun unload(station:Int,manifest:IntArray):Long{
        var total=0L
        CargoItem.values().forEach{item->
            val i=item.ordinal;val n=minOf(manifest[i],room(station,item))
            if(n>0&&put(station,item,n)){manifest[i]-=n;total+=item.kg.toLong()*n}
        }
        deliveredKg=(deliveredKg+total).coerceAtLeast(deliveredKg)
        return total
    }
    fun load(station:Int,destination:Int,manifest:IntArray,capacityKg:Long,capacityLitres:Long=Long.MAX_VALUE,priority:Map<CargoItem,Int> = emptyMap(),reserved:Map<CargoItem,Int> = emptyMap()){
        if(station==destination)return
        var free=capacityKg-CargoItem.values().sumOf{it.kg.toLong()*manifest[it.ordinal]}
        var volume=capacityLitres-CargoItem.values().sumOf{it.litres.toLong()*manifest[it.ordinal]}
        // Freight has destinations tied to the actual station roles.
        val items=when(station){
            0->listOf(CargoItem.ARMOR_PANEL,CargoItem.CHIP,CargoItem.FRAME,CargoItem.MOTOR)
            1->listOf(CargoItem.STEEL,CargoItem.NICKEL_ALLOY,CargoItem.COBALT_ALLOY,CargoItem.COPPER,CargoItem.SILICON,CargoItem.ASTRAQUOR_CRYSTAL)
            2->CargoItem.values().take(6)
            else->listOf(CargoItem.ARMOR_PANEL,CargoItem.CHIP)
        }
        // Prioritize commodities that the receiving station actually needs.
        val ordered=(items+priority.filterValues{it>0}.keys.filter{it.tradeable}).distinct().filter{room(destination,it)>0}.sortedWith(compareByDescending<CargoItem>{priority[it]?:0}.thenBy{quantity(destination,it)})
        for((i,item) in ordered.withIndex()){
            if(free<item.kg||volume<item.litres)continue
            // Preserve demand ordering and receiving stock limits; also enforce volume.
            val n=minOf(free/(ordered.size-i)/item.kg,volume/item.litres,
                (quantity(station,item)-maxOf(20,reserved[item]?:0)).coerceAtLeast(0).toLong(),
                (room(destination,item)-manifest[item.ordinal]).coerceAtLeast(0).toLong()).toInt()
            if(n>0&&take(station,item,n)){
                manifest[item.ordinal]+=n;free-=n.toLong()*item.kg;volume-=n.toLong()*item.litres
            }
        }
    }
    fun advance(dt:Double,serviceDemand:(Int)->Map<CargoItem,Int> = {emptyMap()}){
        productionTime+=dt.coerceIn(0.0,1.0)
        while(productionTime>=15.0){
            productionTime-=15.0
            val refined=CargoItem.values().drop(6).take(6)
            CargoItem.values().take(6).forEachIndexed{i,raw->
                val out=refined[i];val n=minOf(8,quantity(1,raw)/2,room(1,out))
                if(n>0){take(1,raw,n*2);put(1,out,n)}
            }
            fun recipe(a:CargoItem,b:CargoItem,out:CargoItem){
                val n=minOf(4,quantity(0,a),quantity(0,b),room(0,out))
                if(n>0){take(0,a,n);take(0,b,n);put(0,out,n)}
            }
            recipe(CargoItem.STEEL,CargoItem.NICKEL_ALLOY,CargoItem.ARMOR_PANEL)
            recipe(CargoItem.COPPER,CargoItem.SILICON,CargoItem.CHIP)
            // Local maintenance workshops fabricate requested parts only
            // when the necessary refined stock is physically available.
            for(station in stock.indices){
                val demand=serviceDemand(station)
                for((item,n) in demand){
                    val inputs=ShipyardProduction.componentInputs[item]?:continue
                    repeat((n-quantity(station,item)).coerceIn(0,4)){fabricate(station,item,inputs)}
                }
            }
        }
    }
    fun encode():String=(listOf(productionTime.toString(),deliveredKg.toString())+funds.map{it.toString()}+
        stock.flatMap{row->row.map{it.toString()}}).joinToString(",")
    fun restore(value:String):Boolean{
        val parts=value.split(',')
        if(parts.size!=2+4+4*itemCount)return false
        val timer=parts[0].toDoubleOrNull()?.takeIf{it.isFinite()&&it in 0.0..15.0}?:return false
        val delivered=parts[1].toLongOrNull()?.takeIf{it>=0}?:return false
        val cash=parts.drop(2).take(4).map{it.toIntOrNull()?.takeIf{n->n>=0}?:return false}
        val lots=parts.drop(6).map{it.toIntOrNull()?.takeIf{n->n in 0..LIMIT}?:return false}
        productionTime=timer;deliveredKg=delivered
        cash.forEachIndexed{i,v->funds[i]=v}
        lots.forEachIndexed{i,v->stock[i/itemCount][i%itemCount]=v}
        return true
    }
    companion object{const val LIMIT=100_000}
}
