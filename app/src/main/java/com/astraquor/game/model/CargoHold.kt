package com.astraquor.game.model

enum class CargoGroup(val label:String){
    IRON("Железная руда"),NICKEL("Никелевая руда"),COBALT("Кобальтовая руда"),
    COPPER("Медная руда"),SILICON("Кремний"),ASTRAQUOR("Астраквор"),
    REFINED("Переработанные материалы"),COMPONENTS("Компоненты"),PRODUCTS("Готовая продукция")
}
/** Fictional industrial units. All raw/refined lots are tonnes; assemblies are pieces. */
enum class CargoItem(val label:String,val group:CargoGroup,val kg:Int,val litres:Int,val price:Int,
    val description:String,val unit:String="т",val tradeable:Boolean=true){
    IRON_ORE("Железная руда",CargoGroup.IRON,1000,400,10,"Металлические астероиды · корпуса и броня"),
    NICKEL_ORE("Никелевая руда",CargoGroup.NICKEL,1000,350,18,"Металлические астероиды · сплавы"),
    COBALT_ORE("Кобальтовая руда",CargoGroup.COBALT,1000,360,25,"Глубинные металлические месторождения"),
    COPPER_ORE("Медная руда",CargoGroup.COPPER,1000,420,15,"Смешанные астероиды · электроника"),
    SILICON_ORE("Кремнистая порода",CargoGroup.SILICON,1000,650,12,"Каменистые астероиды · сенсоры"),
    ASTRAQUOR_ORE("Астраквор",CargoGroup.ASTRAQUOR,1000,800,120,"Редкие кристаллические месторождения"),
    STEEL("Сталь",CargoGroup.REFINED,1000,180,35,"Корпуса и конструкции"),
    NICKEL_ALLOY("Никелевый сплав",CargoGroup.REFINED,1000,190,55,"Двигатели и механизмы"),
    COBALT_ALLOY("Кобальтовый сплав",CargoGroup.REFINED,1000,200,70,"Энергетические модули"),
    COPPER("Очищенная медь",CargoGroup.REFINED,1000,160,42,"Проводники"),
    SILICON("Очищенный кремний",CargoGroup.REFINED,1000,480,40,"Микроэлектроника"),
    ASTRAQUOR_CRYSTAL("Очищенный астраквор",CargoGroup.REFINED,1000,500,250,"Энергетические кристаллы"),
    LEGACY_COMPONENTS("Комплектующие (тонны)",CargoGroup.COMPONENTS,1000,1200,10,"Сохранённый запас прежней версии"),
    FRAME("Каркас",CargoGroup.COMPONENTS,2000,5000,240,"Конструкция малого аппарата","шт."),
    MOTOR("Двигатель малого аппарата",CargoGroup.COMPONENTS,500,900,180,"Двигательный компонент","шт."),
    DRILL("Буровая установка",CargoGroup.COMPONENTS,1200,1800,320,"Добывающий компонент","шт."),
    CONTROL("Блок управления",CargoGroup.COMPONENTS,100,180,150,"Электроника","шт."),
    CELL("Энергонакопитель",CargoGroup.COMPONENTS,300,500,220,"Питание малого аппарата","шт."),
    CONTAINER("Контейнер",CargoGroup.COMPONENTS,400,3500,100,"Грузовой модуль","шт."),
    MINING_DRONE("Добывающий дрон (в упаковке)",CargoGroup.PRODUCTS,5000,12000,0,"Изготавливается на М7 · пополнение добывающего звена","шт.",false),
    REPAIR_DRONE("Ремонтный дрон (в упаковке)",CargoGroup.PRODUCTS,4000,9000,0,"Сервисный аппарат М7 · ремонт корпуса и брони","шт.",false),
    PROBE("Дрон-разведчик",CargoGroup.PRODUCTS,800,2000,0,"Изготавливается на М7 · пополнение разведывательного звена","шт.",false),
    LIGHT_FIGHTER("Лёгкий истребитель",CargoGroup.PRODUCTS,16000,50000,0,"Изготавливается на М7 · пополнение лёгкого звена","шт.",false),
    HEAVY_FIGHTER("Тяжёлый истребитель",CargoGroup.PRODUCTS,28000,85000,0,"Изготавливается на М7 · пополнение тяжёлого звена","шт.",false),
    ARMOR_PANEL("Бронепластина",CargoGroup.COMPONENTS,1000,450,260,"Конструкционная пластина · производство и ремонт","шт."),
    CHIP("Микросхема",CargoGroup.COMPONENTS,10,12,45,"Управляющая электроника","шт."),
    TURRET_S_MODULE("Турель S",CargoGroup.PRODUCTS,300,400,620,"Готовый оружейный модуль для флота NPC","шт."),
    TURRET_M_MODULE("Турель M",CargoGroup.PRODUCTS,850,1000,1250,"Готовый оружейный модуль для флота NPC","шт."),
    TURRET_L_MODULE("Турель L",CargoGroup.PRODUCTS,1800,2200,2450,"Готовый оружейный модуль для флота NPC","шт."),
    SHIELD_MODULE("Генератор щита",CargoGroup.PRODUCTS,700,850,950,"Комплект генератора для монтажа на верфи NPC","шт."),
    REACTOR_MODULE("Реакторный модуль",CargoGroup.PRODUCTS,1200,1400,1250,"Комплект реактора для монтажа на верфи NPC","шт."),
    DRIVE_MODULE("Маршевый двигатель",CargoGroup.PRODUCTS,1500,1800,1400,"Комплект двигателя для монтажа на верфи NPC","шт."),
    SCANNER_MODULE("Сканер",CargoGroup.PRODUCTS,180,220,550,"Комплект сенсоров для монтажа на верфи NPC","шт."),
    MISSILE_LIGHT("Лёгкая ракета",CargoGroup.PRODUCTS,80,120,0,"Боезапас М7","шт.",false),
    MISSILE_STANDARD("Стандартная ракета",CargoGroup.PRODUCTS,150,220,0,"Боезапас М7","шт.",false),
    MISSILE_HEAVY("Тяжёлая ракета",CargoGroup.PRODUCTS,350,500,0,"Боезапас М7","шт.",false),
    MISSILE_ENERGY("Энергетическая ракета",CargoGroup.PRODUCTS,180,260,0,"Боезапас М7","шт.",false),
    MISSILE_EMP("ЭМИ-ракета",CargoGroup.PRODUCTS,140,200,0,"Боезапас М7","шт.",false);
    val equipment get()=ordinal in TURRET_S_MODULE.ordinal..SCANNER_MODULE.ordinal
    companion object{
        // Previous save rows contain exactly the original 26 cargo IDs.
        const val LEGACY_COUNT=26
        fun validSavedCount(count:Int)=count==LEGACY_COUNT||count==MISSILE_LIGHT.ordinal||count==values().size
        fun turret(mount:MountClass)=when(mount){
            MountClass.S->TURRET_S_MODULE;MountClass.M->TURRET_M_MODULE;MountClass.L->TURRET_L_MODULE
        }
        fun restoreLots(encoded:String):IntArray?{
            val fields=encoded.split(',')
            if(!validSavedCount(fields.size))return null
            val result=IntArray(values().size)
            for(i in fields.indices)result[i]=fields[i].toIntOrNull()?.takeIf{it in 0..StationEconomy.LIMIT}?:return null
            return result
        }
    }
    val tradeBatch get()=if(unit=="т")10 else 1
}
class CargoHold{
    companion object{
        const val VOLUME_LIMIT=30_000_000L // litres
        const val MASS_LIMIT=15_000_000L // kg
        val DEFAULT_SHARES get()=intArrayOf(10,8,8,8,8,3,25,20,10)
        private fun format(value:Long,unit:String):String{
            val whole=value/1000;val fraction=value%1000
            return if(fraction==0L)"$whole $unit" else java.lang.String.format(java.util.Locale.ROOT,"%d.%03d %s",whole,fraction,unit)
        }
        fun massText(kg:Long)=format(kg,"т")
        fun volumeText(litres:Long)=format(litres,"м³")
    }
    val quantities=IntArray(CargoItem.values().size).apply{
        this[CargoItem.IRON_ORE.ordinal]=240;this[CargoItem.NICKEL_ORE.ordinal]=56
        this[CargoItem.LEGACY_COMPONENTS.ordinal]=32
    }
    private var shares=DEFAULT_SHARES
    fun share(group:CargoGroup)=shares[group.ordinal]
    fun allocation()=shares.copyOf()
    fun resetAllocation(){shares=DEFAULT_SHARES}
    private fun validShares(value:IntArray)=value.size==CargoGroup.values().size&&value.all{it in 0..100}&&value.sum()<=100
    /** Loading legacy overfull holds never discards stock. Further receipts are blocked. */
    fun restoreAllocation(value:IntArray){if(validShares(value))shares=value.copyOf()}
    var reservedUnits:(CargoItem)->Long={0L}
    private fun occupied(item:CargoItem)=quantities[item.ordinal].toLong()+reservedUnits(item)
    val volumeLitres get()=CargoItem.values().sumOf{it.litres.toLong()*occupied(it)}
    val massKg get()=CargoItem.values().sumOf{it.kg.toLong()*occupied(it)}
    fun groupVolume(group:CargoGroup)=CargoItem.values().filter{it.group==group}.sumOf{it.litres.toLong()*occupied(it)}
    fun groupMass(group:CargoGroup)=CargoItem.values().filter{it.group==group}.sumOf{it.kg.toLong()*occupied(it)}
    fun canConfigure(value:IntArray):Boolean=validShares(value)&&CargoGroup.values().all{
        val proposed=VOLUME_LIMIT*value[it.ordinal]/100
        // An existing overflow can be kept or relieved, never made worse by shrinking.
        proposed>=groupVolume(it)||value[it.ordinal]>=shares[it.ordinal]
    }
    fun configure(value:IntArray):Boolean{
        if(!canConfigure(value))return false
        shares=value.copyOf();return true
    }
    fun freeUnits(item:CargoItem):Int{
        val byVolume=(VOLUME_LIMIT-volumeLitres).coerceAtLeast(0)/item.litres
        val byMass=(MASS_LIMIT-massKg).coerceAtLeast(0)/item.kg
        val byGroup=(VOLUME_LIMIT*share(item.group)/100-groupVolume(item.group)).coerceAtLeast(0)/item.litres
        return minOf(byVolume,byMass,byGroup,(Int.MAX_VALUE-quantities[item.ordinal]).toLong()).coerceAtLeast(0).toInt()
    }
    fun canAdd(item:CargoItem,count:Int)=count>0&&count<=freeUnits(item)
    fun add(item:CargoItem,count:Int):Boolean{
        if(!canAdd(item,count))return false
        quantities[item.ordinal]+=count;return true
    }
    fun remove(item:CargoItem,count:Int):Boolean{
        if(count<=0||quantities[item.ordinal]<count)return false
        quantities[item.ordinal]-=count;return true
    }
}
