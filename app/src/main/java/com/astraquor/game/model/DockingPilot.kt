package com.astraquor.game.model

import kotlin.math.*

/** Low-speed station-controlled flight. The route approaches the station
 * on an exterior arc, aligns on the pier axis and never teleports the hull. */
class DockingPilot(private val stationTitle:(Int)->String={AltairSystem.stations.getOrNull(it)?.name.orEmpty()}){
    enum class Phase(val label:String){OFF(""),BRAKING("АВТОСТЫКОВКА · ТОРМОЖЕНИЕ"),APPROACH("АВТОСТЫКОВКА"),DOCKED("В ДОКЕ"),DEPARTURE("ОТСТЫКОВКА")}
    data class Nav(val point:TrafficPoint,val heading:Float,val pitch:Float,val roll:Float){
        fun toPose(speed:Int=0):FlightMotion.Pose{
            val q=FlightAttitude.rotation(heading,pitch,roll)
            return FlightMotion.Pose(q.x,q.y,q.z,q.w,point.x,point.y,point.z,
                (heading.roundToInt()%360+360)%360,pitch.roundToInt(),roll.roundToInt(),speed)
        }
        fun interpolate(b:Nav,t:Double)=Nav(point.lerp(b.point,t),
            heading+FlightAttitude.wrap(b.heading-heading)*t.toFloat(),pitch+(b.pitch-pitch)*t.toFloat(),
            roll+FlightAttitude.wrap(b.roll-roll)*t.toFloat())
        fun encode()=listOf(point.x,point.y,point.z,heading,pitch,roll).joinToString(",")
        companion object{
            fun from(p:FlightMotion.Pose):Nav{
                val a=FlightAttitude.angles(p.rotation(),p.heading.toFloat())
                return Nav(TrafficPoint(p.x,p.y,p.z),a.heading,a.pitch,a.roll)
            }
            fun decode(values:List<String>):Nav?{
                if(values.size!=6)return null
                val v=values.map{it.toDoubleOrNull()?.takeIf{n->n.isFinite()&&abs(n)<2_000_000}?:return null}
                if(abs(v[3])>720||abs(v[4])>90.1||abs(v[5])>720)return null
                return Nav(TrafficPoint(v[0],v[1],v[2]),v[3].toFloat(),v[4].toFloat(),v[5].toFloat())
            }
        }
    }
    data class Leg(val from:Nav,val to:Nav,val duration:Double,val sign:Int){
        fun sample(elapsed:Double):FlightMotion.Pose{
            val t=(elapsed/duration).coerceIn(0.0,1.0)
            val eased=t*t*(3-2*t)
            val v=(from.point.distance(to.point)*6*t*(1-t)/duration*sign).roundToInt()
            return from.interpolate(to,eased).toPose(v)
        }
        fun encode()=from.encode()+","+to.encode()+","+duration+","+sign
        companion object{
            fun decode(value:String):Leg?{
                val p=value.split(',')
                if(p.size!=14)return null
                val a=Nav.decode(p.take(6))?:return null
                val b=Nav.decode(p.drop(6).take(6))?:return null
                val duration=p[12].toDoubleOrNull()?.takeIf{it.isFinite()&&it in .01..20000.0}?:return null
                val sign=p[13].toIntOrNull()?.takeIf{it in -1..1}?:return null
                return Leg(a,b,duration,sign)
            }
        }
    }
    private class Builder(start:Nav,val profile:FlightProfile){
        var nav=start
        val legs=mutableListOf<Leg>()
        fun face(direction:TrafficPoint){
            val h=atan2(-direction.x,direction.z)*180.0/PI
            val p=atan2(direction.y,hypot(direction.x,direction.z))*180.0/PI
            val target=nav.copy(heading=h.toFloat(),pitch=p.toFloat(),roll=0f)
            val duration=maxOf(abs(FlightAttitude.wrap(target.heading-nav.heading))/profile.yaw.coerceAtLeast(1f),
                abs(target.pitch-nav.pitch)/profile.pitch.coerceAtLeast(1f),
                abs(FlightAttitude.wrap(target.roll-nav.roll))/profile.roll.coerceAtLeast(1f))*1.5
            if(duration>.02)legs.add(Leg(nav,target,maxOf(.5,duration),0))
            nav=target
        }
        fun move(point:TrafficPoint,limit:Double,keepFacing:Boolean=false,reverse:Boolean=false){
            val direction=point-nav.point;val d=direction.length()
            if(d<.02)return
            if(!keepFacing)face(direction)
            val target=nav.copy(point=point)
            val limitSpeed=minOf(limit,(if(reverse)profile.reverse else profile.forward).toDouble()).coerceAtLeast(1.0)
            val duration=maxOf(1.0,1.5*d/limitSpeed,sqrt(6*d/profile.acceleration.coerceAtLeast(1f)))
            legs.add(Leg(nav,target,duration,if(reverse)-1 else 1));nav=target
        }
    }
    var phase=Phase.OFF
        private set
    var port:TrafficPort?=null
        private set
    var paused=false
        private set
    var obstruction=""
        private set
    private var legs:List<Leg> = emptyList()
    private var index=0
    private var elapsed=0.0
    val locked get()=phase!=Phase.OFF
    val docked get()=phase==Phase.DOCKED
    val status get()=if(paused)"ПАУЗА"+(if(obstruction.isNotEmpty())" · "+obstruction else "") else phase.label+(if(obstruction.isNotEmpty())" · ОЖИДАНИЕ: "+obstruction else "")
    val stationName get()=port?.let{stationTitle(it.station)}?:""
    private fun activate(p:TrafficPort,mode:Phase,path:List<Leg>){
        port=p;phase=mode;legs=path;index=0;elapsed=0.0;paused=false;obstruction=""
    }
    fun reset(){phase=Phase.OFF;port=null;legs=emptyList();index=0;elapsed=0.0;paused=false;obstruction=""}
    fun pause(){if(locked&&!docked){paused=true;obstruction=""}}
    fun block(reason:String){if(locked&&!docked){paused=true;obstruction=reason}}
    /** A moving obstacle is not a manual pause: retry on the next flight tick. */
    fun waitForClearance(reason:String){if(locked&&!docked&&!paused)obstruction=reason}
    /** Hold the berth while real flight physics brakes the ship. */
    fun reserveForBraking(port:TrafficPort):Boolean{
        if(locked||port.size!=ShipSizeClass.XL)return false
        activate(port,Phase.BRAKING,emptyList());return true
    }
    fun resume():Boolean{
        if(!paused||docked||!locked)return false
        paused=false;obstruction="";return true
    }
    fun start(port:TrafficPort,pose:FlightMotion.Pose,body:AltairSystem.Body,berth:TrafficPoint,
        approach:TrafficPoint,profile:FlightProfile):Boolean{
        val confirmed=phase==Phase.BRAKING&&this.port?.key==port.key&&!paused
        if((locked&&!confirmed)||port.size!=ShipSizeClass.XL||pose.speed!=0)return false
        val origin=TrafficPoint(body.x,body.y,body.z)
        val from=Nav.from(pose)
        val distance=from.point.distance(origin)
        // The offer range is checked at confirmation. Braking may carry a
        // confirmed ship beyond that range; continue from its actual stop.
        if(if(confirmed)distance<body.radius else !inOfferRange(body,pose))return false
        val radius=maxOf(body.radius+1800.0,approach.distance(origin))+400.0
        val a=(from.point-origin).unit();val b=(approach-origin).unit()
        val path=Builder(from,profile)
        val angle=acos(a.dot(b).coerceIn(-1.0,1.0))
        // Direct radial approach only when already aligned outside the approach point.
        val direct=angle<.0001 && distance>=approach.distance(origin)
        if(!direct)path.move(origin+a*radius,450.0)
        if(angle>.0001){
            var tangent=b-a*a.dot(b)
            if(tangent.length()<.00001){
                val reference=if(abs(a.y)<.9)TrafficPoint(0.0,1.0,0.0) else TrafficPoint(1.0,0.0,0.0)
                tangent=reference-a*a.dot(reference)
            }
            tangent=tangent.unit()
            val count=ceil(angle/(PI/7)).toInt().coerceAtLeast(1)
            for(i in 1..count){
                val n=angle*i/count
                path.move(origin+(a*cos(n)+tangent*sin(n))*radius,450.0)
            }
        }
        path.move(approach,200.0)
        path.face(port.inward)
        val gate=berth-port.inward*minOf(350.0,berth.distance(approach)*.40)
        path.move(gate,150.0,true)
        path.move(berth,50.0,true)
        if(path.legs.isEmpty())return false
        activate(port,Phase.APPROACH,path.legs.toList());return true
    }
    fun depart(pose:FlightMotion.Pose,approach:TrafficPoint,profile:FlightProfile):Boolean{
        val target=port?:return false
        if(!docked)return false
        val b=Builder(Nav.from(pose),profile)
        val gate=b.nav.point-target.inward*minOf(350.0,b.nav.point.distance(approach)*.4)
        b.move(gate,50.0,true,true);b.move(approach,150.0,true,true)
        if(b.legs.isEmpty())return false
        activate(target,Phase.DEPARTURE,b.legs.toList());return true
    }
    fun canRedock(pose:FlightMotion.Pose,berth:TrafficPoint,approach:TrafficPoint):Boolean=
        phase==Phase.DEPARTURE&&paused&&port!=null&&legs.firstOrNull()?.from?.point?.distance(berth)?.let{it<2.0}==true&&
            inReservedCorridor(pose,pose,berth,approach)
    fun redock(pose:FlightMotion.Pose,berth:TrafficPoint,approach:TrafficPoint,profile:FlightProfile):Boolean{
        val target=port?:return false
        if(!canRedock(pose,berth,approach))return false
        val b=Builder(Nav.from(pose),profile)
        b.move(berth,50.0,true)
        if(b.legs.isEmpty())b.legs.add(Leg(b.nav,b.nav.copy(point=berth),.1,0))
        activate(target,Phase.APPROACH,b.legs.toList());return true
    }
    /** Abort an approach by backing along its actual traversed path, not
     * freeing a berth while the M7 is still in its approach corridor. */
    fun abort(pose:FlightMotion.Pose):Boolean{
        val target=port?:return false
        if(phase==Phase.BRAKING){reset();return true}
        if(phase!=Phase.APPROACH)return false
        val current=Nav.from(pose)
        val reverse=mutableListOf<Leg>()
        val leg=legs.getOrNull(index)
        if(leg!=null&&elapsed>.001)reverse.add(Leg(current,leg.from,maxOf(.5,leg.duration),-leg.sign))
        for(i in index-1 downTo 0){val l=legs[i];reverse.add(Leg(l.to,l.from,l.duration,-l.sign))}
        if(reverse.isEmpty()){reset();return true}
        activate(target,Phase.DEPARTURE,reverse);return true
    }
    fun advance(dt:Float,pose:FlightMotion.Pose,obstacle:(FlightMotion.Pose)->String?):FlightMotion.Pose{
        if(!locked||docked||paused)return pose.copy(speed=0,thrust=0)
        val l=legs.getOrNull(index)?:return pose.copy(speed=0,thrust=0)
        val nextTime=(elapsed+dt.coerceIn(0f,.1f)).coerceAtMost(l.duration)
        val next=l.sample(nextTime)
        val hit=obstacle(next)
        if(hit!=null){waitForClearance(hit);return pose.copy(speed=0,thrust=0)}
        obstruction=""
        elapsed=nextTime
        if(elapsed>=l.duration-1e-9){
            index++;elapsed=0.0
            if(index>=legs.size){
                if(phase==Phase.APPROACH){phase=Phase.DOCKED;legs=emptyList();index=0}
                else reset()
            }
        }
        return next
    }
    fun encode():String{
        val p=port?:return ""
        val header=listOf(phase.name,p.station,p.number,if(paused)1 else 0,index,elapsed).joinToString(",")
        return (listOf(header)+legs.map{it.encode()}).joinToString("|")
    }
    companion object{
        // Range is measured from the station's outer envelope, not its centre.
        /** Only the reserved final berth axis is cleared by station control. */
        fun inReservedCorridor(before:FlightMotion.Pose,next:FlightMotion.Pose,berth:TrafficPoint,approach:TrafficPoint):Boolean{
            val length=berth.distance(approach)
            if(length<.01)return false
            val axis=(approach-berth).unit()
            fun inside(p:FlightMotion.Pose):Boolean{
                val delta=TrafficPoint(p.x,p.y,p.z)-berth
                val along=delta.dot(axis)
                return along>=-2.0&&along<=length+2.0&&(delta-axis*along).length()<=2.0
            }
            return inside(before)&&inside(next)
        }
        const val OFFER_RANGE=3_000.0
        const val OFFER_CLEARANCE=650.0
        fun surfaceDistance(body:AltairSystem.Body,pose:FlightMotion.Pose)=body.distance(pose)-body.radius
        fun inOfferRange(body:AltairSystem.Body,pose:FlightMotion.Pose):Boolean=
            surfaceDistance(body,pose) in OFFER_CLEARANCE..OFFER_RANGE
    }
    fun restore(value:String,pose:FlightMotion.Pose,portLookup:(Int,Int)->TrafficPort?,berth:(TrafficPort)->TrafficPoint):Boolean{
        if(value.isBlank())return false
        val parts=value.split('|');val h=parts[0].split(',')
        if(h.size!=6||parts.size>80)return false
        val mode=Phase.values().firstOrNull{it.name==h[0]&&it!=Phase.OFF}?:return false
        val station=h[1].toIntOrNull()?:return false
        val number=h[2].toIntOrNull()?:return false
        val p=portLookup(station,number)?.takeIf{it.size==ShipSizeClass.XL}?:return false
        val i=h[4].toIntOrNull()?:return false
        val t=h[5].toDoubleOrNull()?.takeIf{it.isFinite()&&it>=0.0}?:return false
        val path=parts.drop(1).map{Leg.decode(it)?:return false}.toMutableList()
        val position=TrafficPoint(pose.x,pose.y,pose.z)
        if(mode==Phase.BRAKING){
            if(path.isNotEmpty()||i!=0||t!=0.0)return false
        }else if(mode==Phase.DOCKED){
            val contact=berth(p)
            if(path.isNotEmpty()||(position.distance(contact)>2.0&&position.distance(contact-p.inward*6.0)>2.0))return false
        }else{
            val l=path.getOrNull(i)?:return false
            if(t>l.duration)return false
            val q=l.sample(t)
            if(position.distance(TrafficPoint(q.x,q.y,q.z))>2.0)return false
        }
        // A pre-contact-adapter save may end six metres short. Finish that
        // saved route normally, then add a final slow contact leg.
        if(mode==Phase.APPROACH){
            val last=path.last().to
            val contact=berth(p)
            if(last.point.distance(contact-p.inward*6.0)<.1&&last.point.distance(contact)>.1)
                path.add(Leg(last,last.copy(point=contact),2.0,1))
        }
        port=p;phase=mode;legs=path;index=i;elapsed=t
        // On restart the player confirms resumption of an interrupted manoeuvre.
        paused=mode!=Phase.DOCKED;obstruction=""
        return true
    }
}
