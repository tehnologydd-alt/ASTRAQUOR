package com.astraquor.game.model

/** Opening thresholds only; the enemy fit and accepted campaign never scale with M7. */
object CampaignReadiness {
    data class Requirement(val rating:Int,val hull:Int,val armor:Int,val turrets:Int=0,val fighters:Int=0)
    // Existing mission IDs are stable for save compatibility; this is their narrative order.
    val order=listOf(1,2,6,5,4,3)
    fun requirement(id:Int):Requirement?=when(id){
        1->Requirement(25,70,40,4)
        2->Requirement(40,90,75,6,2)
        6->Requirement(50,90,80,8,4)
        5->Requirement(40,80,65)
        4->Requirement(45,85,70)
        3->Requirement(45,85,70)
        else->null
    }
    enum class Metric(val label:String,val percent:Boolean=false){
        RATING("Боевой рейтинг"),HULL("Корпус",true),ARMOR("Броня",true),
        TURRETS("Установленные турели"),FIGHTERS("Боеспособные истребители")
    }
    data class Check(val metric:Metric,val current:Int,val required:Int){
        val met get()=current>=required
        val label get()=metric.label+": "+current+(if(metric.percent)"%" else "")+" / "+required+(if(metric.percent)"%" else "")
    }
    fun checks(id:Int,rating:Int,hull:Int,armor:Int,turrets:Int,fighters:Int):List<Check>{
        val req=requirement(id)?:return emptyList()
        return listOf(Check(Metric.RATING,rating,req.rating),Check(Metric.HULL,hull,req.hull),
            Check(Metric.ARMOR,armor,req.armor),Check(Metric.TURRETS,turrets,req.turrets),
            Check(Metric.FIGHTERS,fighters,req.fighters)).filter{it.required>0}
    }
    fun missing(id:Int,rating:Int,hull:Int,armor:Int,turrets:Int,fighters:Int):List<String> =
        checks(id,rating,hull,armor,turrets,fighters).filterNot{it.met}.map{it.label}
    fun next(completed:(Int)->Boolean)=order.firstOrNull{!completed(it)}
    const val SCIENCE_REWARD=2
}
