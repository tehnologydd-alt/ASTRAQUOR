package com.astraquor.game.model

/** Local finite stocks and purses, shared by NPC logistics and player trade.
 * All transfers are integer cargo units using the original CargoItem sizes. */
class StationEconomy(kinds:List<StationKind> = StationKind.values().toList(),private val plannedProduction:Boolean=false) {
    private val roles=kinds.toList().also{require(it.isNotEmpty())}
    val stationCount get()=roles.size
    fun role(station:Int)=roles.getOrNull(station)
    private val itemCount=CargoItem.values().size
    private val stock=Array(roles.size){IntArray(itemCount)}
    private val funds=IntArray(roles.size){2_000_000}
    private var productionTime=0.0
    private var replacementRequests:Map<Int,Map<CargoItem,Int>> = emptyMap()
    internal fun setReplacementRequests(value:Map<Int,Map<CargoItem,Int>>){replacementRequests=value}
    /** Waiting hull bills are derived from the persistent yard orders.
     * Workshop inputs are requested only for the actually missing parts. */
    internal fun constructionDemand(station:Int):Map<CargoItem,Int>{
        val request=replacementRequests[station]?:return emptyMap()
        val result=request.toMutableMap()
        for((item,inputs) in ShipyardProduction.componentInputs.entries.toList().asReversed()){
            val missing=((result[item]?:0)-quantity(station,item)).coerceAtLeast(0)
            if(missing>0)for((material,n) in inputs)
                result[material]=((result[material]?:0)+n*missing).coerceAtMost(LIMIT)
        }
        return result
    }
    var deliveredKg=0L
        private set
    init{
        roles.forEachIndexed{i,role->when(role){
            StationKind.SHIPYARD->{
                seed(i,listOf(CargoItem.STEEL,CargoItem.NICKEL_ALLOY,CargoItem.COPPER,CargoItem.SILICON),300)
                seed(i,listOf(CargoItem.ARMOR_PANEL,CargoItem.CHIP,CargoItem.FRAME,CargoItem.MOTOR),120)
            }
            StationKind.REFINERY->{
                seed(i,CargoItem.values().take(6),800)
                seed(i,CargoItem.values().drop(6).take(6),240)
            }
            StationKind.TRADE->{
                seed(i,CargoItem.values().take(6),1800)
                seed(i,CargoItem.values().filter{it.tradeable&&it.group.ordinal>=6&&!it.equipment},100)
                seed(i,CargoItem.values().filter{it.equipment},24)
            }
            StationKind.BASE->seed(i,listOf(CargoItem.STEEL,CargoItem.NICKEL_ALLOY,CargoItem.ARMOR_PANEL,CargoItem.CHIP),220)
        }}
    }
    private val initialStock=Array(roles.size){stock[it].copyOf()}
    /** Reserve is 10% of the normal stock, not of the declining current quantity. */
    fun protectedStock(station:Int,item:CargoItem):Int{
        if(station !in stock.indices||!item.tradeable)return 0
        val baseline=maxOf(initialStock[station][item.ordinal],regularTargets[station][item]?:0,1)
        return (baseline+9)/10
    }
    fun availableForSale(station:Int,item:CargoItem)=if(!item.tradeable)0 else (quantity(station,item)-protectedStock(station,item)).coerceAtLeast(0)
    fun takeForSale(station:Int,item:CargoItem,count:Int):Boolean=count in 1..availableForSale(station,item)&&take(station,item,count)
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
        val items=when(role(station)){
            StationKind.SHIPYARD->listOf(CargoItem.ARMOR_PANEL,CargoItem.CHIP,CargoItem.FRAME,CargoItem.MOTOR)
            StationKind.REFINERY->listOf(CargoItem.STEEL,CargoItem.NICKEL_ALLOY,CargoItem.COBALT_ALLOY,CargoItem.COPPER,CargoItem.SILICON,CargoItem.ASTRAQUOR_CRYSTAL)
            StationKind.TRADE->CargoItem.values().take(6)
            else->listOf(CargoItem.ARMOR_PANEL,CargoItem.CHIP)
        }
        // Prioritize commodities that the receiving station actually needs.
        val targets=if(plannedProduction)targetStock(destination) else emptyMap()
        val own=if(plannedProduction)targetStock(station) else emptyMap()
        fun needed(item:CargoItem)=if(plannedProduction)maxOf((targets[item]?:0)-quantity(destination,item),priority[item]?:0,0) else room(destination,item)
        val ordered=(items+targets.keys+priority.filterValues{it>0}.keys).distinct().filter{it.tradeable&&needed(it)>0}
            .sortedWith(compareByDescending<CargoItem>{priority[it]?:0}.thenBy{quantity(destination,it)})
        for((i,item) in ordered.withIndex()){
            if(free<item.kg||volume<item.litres)continue
            // Preserve demand ordering and receiving stock limits; also enforce volume.
            val n=minOf(free/(ordered.size-i)/item.kg,volume/item.litres,
                (quantity(station,item)-maxOf(20,reserved[item]?:0,own[item]?:0)).coerceAtLeast(0).toLong(),
                (minOf(room(destination,item),needed(item))-manifest[item.ordinal]).coerceAtLeast(0).toLong()).toInt()
            if(n>0&&take(station,item,n)){
                manifest[item.ordinal]+=n;free-=n.toLong()*item.kg;volume-=n.toLong()*item.litres
            }
        }
    }
    /** Provisional local target stocks, not currency balances or fake orders.
     * The actual shortage is used to select manifests in the new sectors.
     * A source always preserves its own target before exporting. */
    private val regularTargets:List<Map<CargoItem,Int>> by lazy{
        val raw=CargoItem.values().take(6)
        val refined=CargoItem.values().drop(6).take(6)
        val parts=ShipyardProduction.componentInputs.keys.filterNot{it.equipment}
        val modules=CargoItem.values().filter{it.equipment}
        roles.map{role->when(role){
            StationKind.REFINERY->raw.associateWith{if(it==CargoItem.ASTRAQUOR_ORE)240 else 1200}
            StationKind.SHIPYARD->refined.associateWith{350}+parts.associateWith{160}+modules.associateWith{12}
            StationKind.TRADE->raw.associateWith{if(it==CargoItem.ASTRAQUOR_ORE)140 else 700}+refined.associateWith{180}+parts.associateWith{100}+modules.associateWith{8}
            StationKind.BASE->mapOf(CargoItem.ARMOR_PANEL to 300,CargoItem.CHIP to 300,
                CargoItem.STEEL to 220,CargoItem.NICKEL_ALLOY to 220,CargoItem.MOTOR to 80,CargoItem.CELL to 80)
        }}
    }
    fun targetStock(station:Int):Map<CargoItem,Int>{
        val regular=regularTargets.getOrNull(station)?:return emptyMap()
        val construction=constructionDemand(station)
        return if(construction.isEmpty())regular else (regular.keys+construction.keys).associateWith{
            maxOf(regular[it]?:0,construction[it]?:0)
        }
    }
    fun demand(station:Int)=targetStock(station).mapValues{(item,n)->(n-quantity(station,item)).coerceAtLeast(0)}.filterValues{it>0}
    fun loadForDemand(station:Int,destination:Int,manifest:IntArray,capacity:FleetCargo,inbound:Map<CargoItem,Int> = emptyMap()){
        if(station==destination||station !in stock.indices||destination !in stock.indices||!capacity.freight)return
        var free=capacity.massKg-CargoItem.values().sumOf{it.kg.toLong()*manifest[it.ordinal]}
        var volume=capacity.volumeLitres-CargoItem.values().sumOf{it.litres.toLong()*manifest[it.ordinal]}
        val reserve=targetStock(station)
        for((item,shortage) in demand(destination).entries.sortedWith(compareByDescending<Map.Entry<CargoItem,Int>>{it.value}.thenBy{it.key.ordinal})){
            if(!item.tradeable||free<item.kg||volume<item.litres)continue
            val available=(quantity(station,item)-maxOf(20,reserve[item]?:0)).coerceAtLeast(0)
            val needed=(shortage-(inbound[item]?:0)-manifest[item.ordinal]).coerceAtLeast(0)
            val n=minOf(available.toLong(),needed.toLong(),free/item.kg,volume/item.litres,
                (room(destination,item)-manifest[item.ordinal]).coerceAtLeast(0).toLong()).toInt()
            if(n>0&&take(station,item,n)){
                manifest[item.ordinal]+=n;free-=n.toLong()*item.kg;volume-=n.toLong()*item.litres
            }
        }
    }
    fun advance(dt:Double,serviceDemand:(Int)->Map<CargoItem,Int> = {emptyMap()}){
        advanceProduction(dt.coerceIn(0.0,1.0),serviceDemand)
    }
    internal fun advanceCoarse(dt:Double,serviceDemand:(Int)->Map<CargoItem,Int>){
        advanceProduction(dt.coerceIn(0.0,5.0),serviceDemand)
    }
    private fun advanceProduction(dt:Double,serviceDemand:(Int)->Map<CargoItem,Int>){
        productionTime+=dt
        while(productionTime>=15.0){
            productionTime-=15.0
            val refined=CargoItem.values().drop(6).take(6)
            for(station in stock.indices.filter{roles[it]==StationKind.REFINERY}){
                CargoItem.values().take(6).forEachIndexed{i,raw->
                    val out=refined[i];val target=if(plannedProduction)(400-quantity(station,out)).coerceAtLeast(0) else LIMIT
                    val n=minOf(8,quantity(station,raw)/2,room(station,out),target)
                    if(n>0){take(station,raw,n*2);put(station,out,n)}
                }
            }
            for(station in stock.indices.filter{roles[it]==StationKind.SHIPYARD}){
                fun recipe(a:CargoItem,b:CargoItem,out:CargoItem){
                    val target=if(plannedProduction)(250-quantity(station,out)).coerceAtLeast(0) else LIMIT
                    val safety=if(plannedProduction)30 else 0
                    val n=minOf(4,(quantity(station,a)-safety).coerceAtLeast(0),
                        (quantity(station,b)-safety).coerceAtLeast(0),room(station,out),target)
                    if(n>0){take(station,a,n);take(station,b,n);put(station,out,n)}
                }
                recipe(CargoItem.STEEL,CargoItem.NICKEL_ALLOY,CargoItem.ARMOR_PANEL)
                recipe(CargoItem.COPPER,CargoItem.SILICON,CargoItem.CHIP)
                // Standardized equipment stock: fabricate from actual parts,
                // with a buffer above local demand available for exports.
                for(module in CargoItem.values().filter{it.equipment}){
                    if(quantity(station,module)<30){
                        val inputs=ShipyardProduction.componentInputs.getValue(module)
                        if(inputs.all{(item,n)->quantity(station,item)>=n+(if(plannedProduction)40 else 20)})fabricate(station,module,inputs)
                    }
                }
            }
            // Local maintenance workshops fabricate requested parts only
            // when the necessary refined stock is physically available.
            for(station in stock.indices){
                val service=serviceDemand(station)
                val construction=constructionDemand(station)
                val demand=(service.keys+construction.keys).associateWith{maxOf(service[it]?:0,construction[it]?:0)}
                for((item,n) in demand){
                    val inputs=ShipyardProduction.componentInputs[item]?:continue
                    repeat((n-quantity(station,item)).coerceIn(0,4)){fabricate(station,item,inputs)}
                }
            }
            if(plannedProduction)for(station in stock.indices.filter{roles[it]==StationKind.SHIPYARD}){
                for((part,inputs) in ShipyardProduction.componentInputs){
                    if(part.equipment||part==CargoItem.ARMOR_PANEL||part==CargoItem.CHIP)continue
                    repeat((220-quantity(station,part)).coerceIn(0,3)){
                        if(inputs.all{(item,n)->quantity(station,item)>=n+40})fabricate(station,part,inputs)
                    }
                }
            }
        }
    }
    fun encode():String=(listOf(productionTime.toString(),deliveredKg.toString())+funds.map{it.toString()}+
        stock.flatMap{row->row.map{it.toString()}}).joinToString(",")
    fun restore(value:String):Boolean{
        val parts=value.split(',')
        val count=(parts.size-2-stationCount)/stationCount
        if(!CargoItem.validSavedCount(count)||parts.size!=2+stationCount+stationCount*count)return false
        val timer=parts[0].toDoubleOrNull()?.takeIf{it.isFinite()&&it in 0.0..15.0}?:return false
        val delivered=parts[1].toLongOrNull()?.takeIf{it>=0}?:return false
        val cash=parts.drop(2).take(stationCount).map{it.toIntOrNull()?.takeIf{n->n>=0}?:return false}
        val lots=parts.drop(2+stationCount).map{it.toIntOrNull()?.takeIf{n->n in 0..LIMIT}?:return false}
        productionTime=timer;deliveredKg=delivered
        cash.forEachIndexed{i,v->funds[i]=v}
        stock.forEach{it.fill(0)}
        lots.forEachIndexed{i,v->stock[i/count][i%count]=v}
        return true
    }
    companion object{const val LIMIT=100_000}
}
