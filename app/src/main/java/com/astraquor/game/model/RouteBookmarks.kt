package com.astraquor.game.model

/** A reusable destination, not a recording of positions or a teleport. */
enum class RouteKind{BODY,DEPOSIT}
data class RouteBookmark(val sector:String,val kind:RouteKind,val id:Int){
    val valid get()=sector in Catalog.sectors&&when(kind){
        RouteKind.BODY->GalaxyCatalog.find(sector)?.let{system->id in system.bodies.indices&&system.objects.getOrNull(id)?.kind?.stellar!=true}==true
        RouteKind.DEPOSIT->id in 0 until SectorSurvey.depositCount(sector)
    }
    val body get()=if(kind==RouteKind.BODY&&valid)GalaxyCatalog.get(sector).bodies[id] else null
    fun deposit(survey:SectorSurvey)=if(kind==RouteKind.DEPOSIT&&valid)survey.known(sector).firstOrNull{it.id==id} else null
    fun title(survey:SectorSurvey)=body?.name?:deposit(survey)?.name?:"Месторождение "+(id+1)
    fun distance(pose:FlightMotion.Pose,survey:SectorSurvey):Double?=body?.let{AltairSystem.navigationDistance(it,pose)}?:deposit(survey)?.bearing(pose)?.distance
    companion object{
        fun body(index:Int,sector:String="Альтаир-7")=RouteBookmark(sector,RouteKind.BODY,index)
        fun deposit(sector:String,id:Int)=RouteBookmark(sector,RouteKind.DEPOSIT,id)
    }
}
class RouteBookmarks{
    private val items=linkedSetOf<RouteBookmark>()
    val all get()=items.toList()
    operator fun contains(ref:RouteBookmark)=ref in items
    fun add(ref:RouteBookmark)=ref.valid&&items.add(ref)
    fun remove(ref:RouteBookmark)=items.remove(ref)
    fun clear(){items.clear()}
    fun encode()=items.joinToString("\n"){"${it.sector}|${it.kind.name}|${it.id}"}
    fun restore(saved:String){
        clear()
        for(line in saved.lineSequence()){
            val p=line.split('|')
            if(p.size!=3)continue
            val kind=RouteKind.values().firstOrNull{it.name==p[1]}?:continue
            val id=p[2].toIntOrNull()?:continue
            add(RouteBookmark(p[0],kind,id))
        }
    }
}

/** Overlapping projected bodies pick the nearest visible surface first.
 * Ships are inspected by their own HUD system before this hit test. */
object CelestialNavigation{
    fun hit(marks:List<TargetMark>,x:Float,y:Float,padding:Float):TargetMark?=
        marks.asSequence().filter{!it.edge}.filter{m->
            val dx=(x-m.x)/(m.radiusX.coerceAtLeast(1f)+padding.coerceAtLeast(0f))
            val dy=(y-m.y)/(m.radiusY.coerceAtLeast(1f)+padding.coerceAtLeast(0f))
            dx*dx+dy*dy<=1f
        }.minWithOrNull(compareBy<TargetMark>{it.metres}.thenBy{it.id})
}
