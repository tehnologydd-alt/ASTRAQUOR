package com.astraquor.game.model

import kotlin.math.*

/** Fixed pairs, separate from ordinary jump-drive links. */
object WormholeNetwork {
    val pairs:List<Pair<ResearchSite,ResearchSite>> by lazy {
        val remaining=GalaxyCatalog.systems.flatMap{it.researchSites}
            .filter{it.kind==ResearchKind.WORMHOLE}.sortedBy{it.systemId}.toMutableList()
        val result=mutableListOf<Pair<ResearchSite,ResearchSite>>()
        while(remaining.size>=2){
            val a=remaining.removeAt(0)
            val b=remaining.maxByOrNull{GalaxyCatalog.jumpDistance(GalaxyCatalog.systems[a.systemId].name,GalaxyCatalog.systems[it.systemId].name)}!!
            remaining.remove(b);result.add(a to b)
        }
        result
    }
    fun partner(site:ResearchSite):ResearchSite?=pairs.firstNotNullOfOrNull{(a,b)->when(site){a->b;b->a;else->null}}
    fun destinationName(site:ResearchSite)=partner(site)?.let{GalaxyCatalog.systems[it.systemId].name}
    const val EXIT_CLEARANCE=9_000.0
    const val ENTRY_CLEARANCE=5_500.0
    fun exitPose(site:ResearchSite):FlightMotion.Pose{
        val b=site.body;val n=b.centreDistance
        val dx=b.x/n;val dy=b.y/n;val dz=b.z/n
        val d=b.radius+EXIT_CLEARANCE
        return directedPose(b.x+dx*d,b.y+dy*d,b.z+dz*d,dx,dy,dz)
    }
    internal fun directedPose(x:Double,y:Double,z:Double,dx:Double,dy:Double,dz:Double):FlightMotion.Pose{
        val h=Math.toDegrees(atan2(-dx,dz)).toFloat()
        val p=Math.toDegrees(atan2(dy,hypot(dx,dz))).toFloat()
        val q=FlightAttitude.rotation(h,p,0f)
        return FlightMotion.Pose(q.x,q.y,q.z,q.w,x,y,z,(h.roundToInt()%360+360)%360,p.roundToInt())
    }
}

/** Confirmed, speed-limited approach; only the tunnel changes sectors. */
class WormholeTransit {
    enum class Phase{IDLE,ALIGN,ENTRY,TUNNEL,EXIT}
    var phase=Phase.IDLE
        private set
    var destination:ResearchSite?=null
        private set
    val active get()=phase!=Phase.IDLE
    private var origin=FlightMotion.Pose()
    private var staging=FlightMotion.Pose()
    private var exit=FlightMotion.Pose()
    private var elapsed=0f
    private var alignTime=1f
    private var entryTime=1f
    private var distance=0.0
    data class Frame(val pose:FlightMotion.Pose,val arrival:ResearchSite?=null)
    val status get()=when(phase){
        Phase.IDLE->""
        Phase.ALIGN->"КРОТОВАЯ НОРА · ОРИЕНТАЦИЯ"
        Phase.ENTRY->"КРОТОВАЯ НОРА · СБЛИЖЕНИЕ"
        Phase.TUNNEL->"ПРОСТРАНСТВЕННЫЙ ПЕРЕХОД"
        Phase.EXIT->"КРОТОВАЯ НОРА · ВЫХОД"
    }
    val intensity get()=when(phase){
        Phase.IDLE,Phase.ALIGN->0f
        Phase.ENTRY->.12f*(elapsed/entryTime).coerceIn(0f,1f)
        Phase.TUNNEL->(.12f+elapsed*1.6f).coerceAtMost(1f)
        Phase.EXIT->(1f-elapsed/1.6f).coerceIn(0f,1f)
    }
    internal fun start(site:ResearchSite,pose:FlightMotion.Pose,profile:FlightProfile):Boolean{
        if(active)return false
        val target=WormholeNetwork.partner(site)?:return false
        val b=site.body;val d=b.distance(pose)
        if(b.surfaceDistance(pose) !in (ResearchSite.SAFE_CLEARANCE-25.0)..ResearchSite.STUDY_RANGE||abs(pose.speed)>10)return false
        val dx=(pose.x-b.x)/d;val dy=(pose.y-b.y)/d;val dz=(pose.z-b.z)/d
        val r=min(d,b.radius+WormholeNetwork.ENTRY_CLEARANCE)
        staging=WormholeNetwork.directedPose(b.x+dx*r,b.y+dy*r,b.z+dz*r,-dx,-dy,-dz)
        origin=pose.copy(speed=0,thrust=0);exit=WormholeNetwork.exitPose(target)
        distance=d-r
        val dot=abs(origin.rotation().dot(staging.rotation())).coerceIn(0f,1f)
        val angle=Math.toDegrees(2*acos(dot.toDouble()))
        alignTime=max(1f,(1.5*angle/minOf(profile.yaw,profile.pitch,profile.roll).coerceAtLeast(1f)).toFloat())
        val maxSpeed=profile.forward.coerceAtLeast(1f)
        val acceleration=min(profile.acceleration,profile.braking).coerceAtLeast(1f)
        entryTime=maxOf(1.2f,(1.5*distance/maxSpeed).toFloat(),sqrt(6*distance/acceleration).toFloat())
        destination=target;phase=Phase.ALIGN;elapsed=0f
        return true
    }
    fun cancel():Boolean{
        if(phase!=Phase.ALIGN&&phase!=Phase.ENTRY)return false
        reset();return true
    }
    fun reset(){phase=Phase.IDLE;elapsed=0f;destination=null}
    fun advance(dt:Float):Frame?{
        if(!active)return null
        elapsed+=dt.coerceIn(0f,.1f)
        fun blend(t:Float)=t*t*(3f-2f*t)
        return when(phase){
            Phase.ALIGN->{
                val t=(elapsed/alignTime).coerceIn(0f,1f)
                val q=origin.rotation().slerp(staging.rotation(),blend(t)).nor()
                val frame=Frame(origin.copy(qx=q.x,qy=q.y,qz=q.z,qw=q.w))
                if(t>=1f){phase=Phase.ENTRY;elapsed=0f}
                frame
            }
            Phase.ENTRY->{
                val t=(elapsed/entryTime).coerceIn(0f,1f);val f=blend(t)
                val frame=Frame(staging.copy(x=origin.x+(staging.x-origin.x)*f,
                    y=origin.y+(staging.y-origin.y)*f,z=origin.z+(staging.z-origin.z)*f,
                    speed=(6*t*(1-t)*distance/entryTime).roundToInt()))
                if(t>=1f){phase=Phase.TUNNEL;elapsed=0f}
                frame
            }
            Phase.TUNNEL->{
                if(elapsed>=2.4f){phase=Phase.EXIT;elapsed=0f;Frame(exit,destination)}
                else Frame(staging)
            }
            Phase.EXIT->{
                if(elapsed>=1.6f)reset()
                Frame(exit)
            }
            Phase.IDLE->null
        }
    }
}
