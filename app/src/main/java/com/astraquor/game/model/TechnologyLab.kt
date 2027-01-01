package com.astraquor.game.model

/** The laboratory uses unique scientific observations, not the irreplaceable
 * crystals from the main campaign. Only active campaign saves restrict tech. */
enum class TechTrack(val label:String,val maxLevel:Int,val second:String,val third:String){
    WEAPONS("Вооружение",3,"Импульсные и лазерные турели, тяжёлые ракеты","Плазменные турели, энергетические и ЭМИ-ракеты"),
    DEFENSE("Защита",3,"Усиленная и композитная броня, универсальные и регенерационные щиты","Тяжёлая и адаптивная броня, тяжёлые и энергоэффективные щиты"),
    PROPULSION("Двигатели",3,"Универсальные и маневровые двигатели","Маршевые и тяговые двигатели"),
    ENERGY("Энергетика",3,"Универсальные и накопительные реакторы","Импульсные и тяжёлые реакторы"),
    SENSORS("Сенсоры и спецсистемы",3,"Геологический сканер, спецмодули","Спектральный сканер"),
    AVIATION("Авиация",3,"Тяжёлый палубный истребитель HF-7, модификация II для обоих классов","Модификация III для L-F7 и HF-7")
}
data class TechRequirement(val track:TechTrack,val level:Int){
    val label get()=track.label+" · уровень "+level
}
object M7Tech{
    private fun model(track:TechTrack,index:Int)=TechRequirement(track,when(index){0->1;1,2->2;else->3})
    fun turret(type:TurretType)=TechRequirement(TechTrack.WEAPONS,when(type.family){
        WeaponFamily.KINETIC->1;WeaponFamily.IMPULSE,WeaponFamily.LASER->2;WeaponFamily.PLASMA->3
    })
    fun missile(type:MissileType)=TechRequirement(TechTrack.WEAPONS,when(type){
        MissileType.LIGHT,MissileType.STANDARD->1;MissileType.HEAVY->2;else->3
    })
    fun equipment(key:M7Recycling.Key):TechRequirement?=when(key.source){
        M7Recycling.Source.TURRET->TurretType.fromId(key.index)?.let(::turret)
        M7Recycling.Source.ARMOR,M7Recycling.Source.SHIELD->model(TechTrack.DEFENSE,key.index)
        M7Recycling.Source.ENGINE->model(TechTrack.PROPULSION,key.index)
        M7Recycling.Source.REACTOR->model(TechTrack.ENERGY,key.index)
        M7Recycling.Source.SCANNER->TechRequirement(TechTrack.SENSORS,(key.index+1).coerceIn(1,3))
        M7Recycling.Source.LEGACY->if(key.index in 9..10)TechRequirement(TechTrack.SENSORS,2) else null
        else->null
    }
    fun product(item:CargoItem):TechRequirement?=when(item){
        CargoItem.HEAVY_FIGHTER->TechRequirement(TechTrack.AVIATION,2)
        CargoItem.MISSILE_HEAVY->missile(MissileType.HEAVY)
        CargoItem.MISSILE_ENERGY->missile(MissileType.ENERGY)
        CargoItem.MISSILE_EMP->missile(MissileType.EMP)
        else->null
    }
    fun upgrade(index:Int,next:Int):TechRequirement?{
        val track=when(index){
            0,1->TechTrack.WEAPONS;2,3->TechTrack.DEFENSE;4->TechTrack.ENERGY
            5->TechTrack.PROPULSION;6,9,10->TechTrack.SENSORS;else->return null
        }
        return TechRequirement(track,when(next){in 1..2->1;in 3..5->2;else->3})
    }
}
class TechnologyLab{
    private val levels=IntArray(TechTrack.values().size){1}
    private val observations=linkedSetOf<String>()
    private val observationKey=Regex("(?:[SAFP][0-9]{1,3}|C[1-6])")
    var data=0
        private set
    var active:TechTrack?=null
        private set
    var elapsed=0f
        private set
    fun level(track:TechTrack)=levels[track.ordinal]
    fun permits(requirement:TechRequirement?)=requirement==null||level(requirement.track)>=requirement.level
    fun cost(track:TechTrack):Int{
        val base=when(track){
            TechTrack.WEAPONS,TechTrack.DEFENSE->10
            TechTrack.PROPULSION,TechTrack.ENERGY,TechTrack.AVIATION->8
            TechTrack.SENSORS->6
        }
        return base*level(track)
    }
    fun duration(track:TechTrack)=if(level(track)==1)45f else 90f
    fun observe(key:String,amount:Int):Boolean{
        if(amount<=0||key in observations||!key.matches(observationKey)||!observations.add(key))return false
        data=(data+amount).coerceAtMost(10000);return true
    }
    /** Hand over spare research data without deleting observations or story fragments. */
    fun spendData(amount:Int):Boolean{
        if(amount<=0||data<amount)return false
        data-=amount;return true
    }
    fun start(track:TechTrack):Boolean{
        if(active!=null||level(track)>=track.maxLevel||data<cost(track))return false
        data-=cost(track);active=track;elapsed=0f;return true
    }
    fun advance(dt:Float):TechTrack?{
        val track=active?:return null
        if(!dt.isFinite()||dt<=0f)return null
        elapsed+=dt.coerceAtMost(.25f)
        if(elapsed<duration(track))return null
        levels[track.ordinal]++;active=null;elapsed=0f;return track
    }
    /** Migration honours equipment and pending production already owned. */
    fun grant(requirement:TechRequirement?){
        if(requirement!=null)levels[requirement.track.ordinal]=maxOf(level(requirement.track),requirement.level.coerceIn(1,requirement.track.maxLevel))
    }
    fun reset(){levels.fill(1);observations.clear();data=0;active=null;elapsed=0f}
    fun encode()=listOf("1",levels.joinToString(","),data.toString(),active?.name.orEmpty(),elapsed.toString(),observations.sorted().joinToString(",")).joinToString("|")
    fun restore(raw:String?):Boolean{
        reset()
        val p=raw.orEmpty().split('|')
        if(p.size!=6||p[0]!="1")return false
        val values=p[1].split(',').mapNotNull{it.toIntOrNull()}
        if(values.size!=levels.size||TechTrack.values().any{values[it.ordinal] !in 1..it.maxLevel})return false
        val count=p[2].toIntOrNull()?.takeIf{it in 0..10000}?:return false
        val task=TechTrack.values().firstOrNull{it.name==p[3]}
        if(p[3].isNotEmpty()&&(task==null||values[task.ordinal]>=task.maxLevel))return false
        val time=p[4].toFloatOrNull()?.takeIf{it.isFinite()&&it>=0f}?:return false
        values.forEachIndexed{i,v->levels[i]=v}
        data=count;active=task;elapsed=if(task==null)0f else time.coerceAtMost(duration(task))
        p[5].split(',').filter{it.matches(observationKey)}.forEach{observations.add(it)}
        return true
    }
}
