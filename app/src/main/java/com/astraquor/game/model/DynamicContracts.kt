package com.astraquor.game.model

/** Ordinary faction contracts are independent of story campaign progress. */
object DynamicContracts {
    val allowedMaterials= CargoItem.values().filter{
        it.tradeable&&!it.equipment&&it.group!=CargoGroup.PRODUCTS&&it!=CargoItem.LEGACY_COMPONENTS
    }.toSet()
    enum class Kind(val label:String) {
        ESCORT("Сопровождение конвоя"),
        DELIVERY("Перевозка груза"),
        HUNT("Охота на пиратов"),
        DEFENCE("Защита станции"),
        RESCUE("Спасательная операция"),
        RECON("Разведка территории"),
        SALVAGE("Поиск потерянного груза"),
        SUPPLY("Поставка ресурсов")
    }
    enum class Status { AVAILABLE, ACCEPTED, COMPLETED, FAILED, EXPIRED }
    enum class Difficulty(val reputationPercent:Int) {
        EASY(1), NORMAL(2), HARD(3), VERY_HARD(5)
    }
    /** Reward items must be validated against the existing resource and missile catalog
     * by the generator. Equipment, modules and blueprints are not reward categories. */
    data class Reward(val credits:Long, val materials:Map<CargoItem,Int>, val missiles:Map<MissileType,Int>) {
        init {
            require(credits>=0)
            require(materials.all{(item,n)->item in allowedMaterials&&n>0})
            require(missiles.values.all{it>0})
            require(credits>0||materials.isNotEmpty()||missiles.isNotEmpty())
        }
    }
    data class Freight(val item:CargoItem,val quantity:Int,val station:Int){
        init{require(item in allowedMaterials&&quantity>0&&station>=0)}
    }
    data class Contract(
        val id:Long,
        val kind:Kind,
        val faction:GalaxyOwner,
        val issuerId:String,
        val originSystem:Int,
        val destinationSystem:Int,
        val difficulty:Difficulty,
        val reward:Reward,
        val expiresAt:Long,
        val status:Status=Status.AVAILABLE,
        val freight:Freight?=null,
        val reserved:Int=0,
        val salvageContainer:Int=0,
        val rescueRepair:Int=0,
        val battleState:ContractBattle.State?=null,
        val rescueTravelMetres:Double=0.0
    ) {
        init {
            require(id>0&&issuerId.isNotBlank())
            require(originSystem in GalaxyCatalog.systems.indices)
            require(destinationSystem in GalaxyCatalog.systems.indices)
            require(expiresAt>=0)
            require(rescueRepair in 0..1000)
            require(rescueTravelMetres.isFinite()&&rescueTravelMetres>=0.0)
            require(reserved in 0..(freight?.quantity?:0))
            require(freight==null||freight.station in GalaxyCatalog.systems[destinationSystem].stations.indices)
        }
        fun accept(now:Long):Contract? =
            if(status==Status.AVAILABLE&&now<expiresAt)copy(status=Status.ACCEPTED) else null
        fun expire(now:Long):Contract =
            if(status==Status.AVAILABLE&&now>=expiresAt)copy(status=Status.EXPIRED) else this
        fun finish(success:Boolean):Contract? =
            if(status==Status.ACCEPTED)copy(status=if(success)Status.COMPLETED else Status.FAILED) else null
    }
}
