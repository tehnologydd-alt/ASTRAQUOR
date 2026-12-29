package com.astraquor.game.ui

import android.graphics.*
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.*
import com.astraquor.game.model.*
import com.astraquor.game.render.ShipScale
import com.astraquor.game.render.StationPortLayout
import com.astraquor.game.render.VektarStations
import com.astraquor.game.render.SiranStations
import com.astraquor.game.render.EliorStations
import com.badlogic.gdx.math.Vector3
import kotlin.math.*

/** Combined sector navigation: one live world snapshot for both views. */
object AltairMap {
    private val green=0xff49e2a4.toInt()
    private val neutral=0xffced5da.toInt()
    private val red=0xffff656c.toInt()
    private val unknown=0xff50565d.toInt()
    private val cyan=0xff54dfff.toInt()
    private val ochre=0xffd9ad62.toInt()
    private val violet=0xffb58cff.toInt()
    private val resource=0xffa7e65b.toInt()
    private val orange=0xffff921f.toInt()
    private data class Entry(val key:String,val name:String,val kind:MapKind,val point:TrafficPoint,
        val colour:Int,val relation:MapRelation?=null,val size:ShipSizeClass?=null,
        val body:AltairSystem.Body?=null,val station:Int?=null,val deposit:Deposit?=null,
        val traffic:TrafficContact?=null,val combat:CombatTarget?=null,val targetId:Int?=null,
        val heading:Double=0.0,val pitch:Double=0.0,val hull:Float?=null,val signatureId:Int?=null,val site:ResearchSite?=null,val scoutRange:Double=0.0,val cargo:CargoDebris.Contact?=null,val symbol:TacticalSymbol?=null){
        // Only the private navigation reference is present for unknown ships.
        // The card does not receive their class, faction, loadout or name.
        val routeShipId get()=traffic?.id?:signatureId
    }
    private fun point(b:AltairSystem.Body)=TrafficPoint(b.x,b.y,b.z)
    private fun player(s:GameState)=TrafficPoint(s.pose.x,s.pose.y,s.pose.z)
    private fun km(m:Double)=String.format(java.util.Locale.ROOT,"%.1f км",m/1000)
    private fun unknown(key:String,p:TrafficPoint,signatureId:Int?=null)=Entry(key,ShipApproachPilot.UNKNOWN_NAME,MapKind.UNKNOWN,p,TacticalGlyph.colour(MapRelation.UNKNOWN),MapRelation.UNKNOWN,signatureId=signatureId,symbol=TacticalSymbol.UNKNOWN)
    private fun snapshot(s:GameState):List<Entry>{
        val origin=player(s)
        val entries=mutableListOf(Entry("player","М7 · Ваш корабль",MapKind.PLAYER,origin,cyan,MapRelation.ALLIED,ShipSizeClass.XL,heading=s.pose.heading.toDouble(),symbol=TacticalSymbol.PLAYER))
        s.currentSystem.objects.forEachIndexed{i,obj->
            val b=obj.body
            val kind=when{obj.kind.stellar->MapKind.STAR;obj.kind==CelestialKind.MOON->MapKind.MOON;else->MapKind.PLANET}
            entries.add(Entry("body:$i",b.name,kind,point(b),obj.kind.colour,body=b))
        }
        if(s.currentSystem.stations.isNotEmpty()){
            val kinds=listOf(MapKind.SHIPYARD,MapKind.REFINERY,MapKind.TRADE,MapKind.BASE)
            val stationColours=listOf(orange,ochre,cyan,violet)
            s.currentSystem.stations.forEachIndexed{i,b->
                val kind=s.currentSystem.stationKind(i).ordinal
                entries.add(Entry("station:$i",b.name,kinds[kind],point(b),stationColours[kind],body=b,station=i))
            }
        }
        for(site in s.research.known(s.currentSystem)){
            val b=site.body;val identified=s.research.identified(site,s.pose,s.scanner.resolution)
            entries.add(Entry("body:"+s.currentSystem.bodies.indexOf(b),s.researchTitle(site),MapKind.ANOMALY,point(b),
                if(identified)site.kind.colour else unknown,body=b,site=site))
        }
        for(d in s.survey.known(s.sector)){
            entries.add(Entry("ore:${d.id}",d.name,MapKind.DEPOSIT,TrafficPoint(d.x,d.y,d.z),if(d.depleted)unknown else resource,deposit=d))
        }
        for(c in s.visibleDebris())entries.add(Entry("cargo:"+c.id,"Свободный груз",MapKind.CARGO,c.position,orange,cargo=c))
        for(c in s.trafficContacts){
            if(c.hullFraction<=0f||c.phase==TrafficPhase.SERVICE)continue
            val key="traffic:${c.id}"
            val track=TacticalContacts.traffic(s,c)
            if(track.relation==MapRelation.UNKNOWN){entries.add(unknown(key,c.position,c.id));continue}
            val kind=when{c.mineId!=null->MapKind.MINER;c.civilian->MapKind.TRANSPORT;else->MapKind.MILITARY}
            entries.add(Entry(key,c.name,kind,c.position,TacticalGlyph.colour(track.relation),track.relation,c.hull.size,
                traffic=c,targetId=c.id,heading=track.heading.toDouble(),pitch=track.elevation.toDouble(),hull=c.hullFraction,symbol=track.symbol))
        }
        if(s.battle)for(c in s.targeting.targets.filter{it.hp>0}){
            val track=TacticalContacts.combat(s,c)
            val key="combat:${c.id}"
            if(track.relation==MapRelation.UNKNOWN){entries.add(unknown(key,track.position));continue}
            entries.add(Entry(key,c.name,MapKind.MILITARY,track.position,TacticalGlyph.colour(track.relation),track.relation,track.symbol.size,combat=c,targetId=c.id,
                heading=track.heading.toDouble(),pitch=track.elevation.toDouble(),hull=c.hp.toFloat()/c.maxHp.coerceAtLeast(1),symbol=track.symbol))
        }
        fun drone(d:MiningDroneSnapshot,id:Int,name:String,hull:Int=d.hull,maxHull:Int=d.maxHull,fighter:Boolean=false){
            if(hull<=0)return
            val v=Vector3(d.x,d.y,d.z);s.pose.rotation().transform(v)
            val direction=Vector3(d.dx,d.dy,d.dz);s.pose.rotation().transform(direction)
            entries.add(Entry("deck:$id",name,if(fighter)MapKind.MILITARY else MapKind.DRONE,
                origin+TrafficPoint(v.x.toDouble(),v.y.toDouble(),v.z.toDouble()),green,MapRelation.ALLIED,ShipSizeClass.S,targetId=id,heading=NpcFlight.yaw(TrafficPoint(direction.x.toDouble(),direction.y.toDouble(),direction.z.toDouble())).toDouble(),hull=hull.toFloat()/maxHull.coerceAtLeast(1),symbol=if(fighter)TacticalSymbol.FIGHTER else if(id in 2200..2299)TacticalSymbol.REPAIR else TacticalSymbol.MINER))
        }
        for(d in s.mining.snapshots())drone(d,2000+d.id,"Добыча-${d.id+1}")
        for(track in s.scoutTracks()){
            entries.add(Entry("deck:"+ (2100+track.id),"Разведчик-"+(track.id+1),MapKind.MILITARY,track.position,green,MapRelation.ALLIED,ShipSizeClass.S,
                targetId=2100+track.id,heading=NpcFlight.yaw(track.direction).toDouble(),pitch=Math.toDegrees(kotlin.math.atan2(track.direction.y,kotlin.math.hypot(track.direction.x,track.direction.z))),
                hull=s.scout.integrity[track.id].toFloat()/s.scout.integrity.maxHull,scoutRange=ScoutRecon.RANGE_METRES,symbol=TacticalSymbol.SCOUT))
        }
        for(r in s.repairDrone.snapshots())drone(r.flight,2200+r.flight.id,"Ремонт-${r.flight.id+1}")
        for(f in s.fighters.snapshots())drone(f.flight,1000+f.flight.id,f.kind.label+"-"+(f.flight.id%100+1),f.hull,f.maxHull,true)
        return entries
    }
    private fun shipClassName(e:Entry):String?=e.traffic?.takeIf{!it.civilian}?.let{Catalog.factions.getOrNull(it.faction)?.classes?.getOrNull(it.modelIndex)}?:e.combat?.let{Catalog.factions.getOrNull(it.faction)?.classes?.getOrNull(it.shipClass)}
    private fun kindLabel(kind:MapKind)=when(kind){
        MapKind.PLAYER->"Флагман";MapKind.STAR->"Звезда";MapKind.PLANET->"Планета";MapKind.MOON->"Спутник"
        MapKind.SHIPYARD->"Верфь";MapKind.REFINERY->"Промышленная станция";MapKind.TRADE->"Торговая станция";MapKind.BASE->"Военная база"
        MapKind.DEPOSIT->"Месторождение";MapKind.CARGO->"Свободный груз";MapKind.MILITARY->"Военный корабль";MapKind.TRANSPORT->"Транспорт";MapKind.MINER->"Добывающий корабль";MapKind.DRONE->"Палубный аппарат";MapKind.UNKNOWN->"Сигнатура";MapKind.ANOMALY->"Космическая аномалия"
    }
    /** A contact silhouette mirrors the tactical map symbol, not an unrelated image. */
    private class ContactGlyph(t:Theme,private val kind:MapKind?,private val colour:Int,private val symbol:TacticalSymbol?=null):View(t.c){
        private val p=Paint(Paint.ANTI_ALIAS_FLAG)
        override fun onDraw(c:Canvas){
            val scale=min(width,height)/40f
            if(scale<=0)return
            c.save();c.translate(width/2f,height/2f);c.scale(scale,scale)
            p.style=Paint.Style.FILL;p.color=0xff091822.toInt();c.drawRoundRect(-19f,-19f,19f,19f,5f,5f,p)
            p.style=Paint.Style.STROKE;p.strokeWidth=1.2f;p.color=colour
            c.drawRoundRect(-18.5f,-18.5f,18.5f,18.5f,5f,5f,p)
            if(symbol!=null){TacticalGlyph.draw(c,p,symbol,0f,0f,13f,colour);c.restore();return}
            when(kind){
                MapKind.PLANET,MapKind.STAR,MapKind.MOON->{
                    p.style=Paint.Style.FILL;p.shader=RadialGradient(-4f,-5f,19f,intArrayOf(0xffeeeeee.toInt(),colour,0xff142432.toInt()),floatArrayOf(0f,.45f,1f),Shader.TileMode.CLAMP)
                    c.drawCircle(0f,0f,12f,p);p.shader=null
                    if(kind==MapKind.STAR){p.style=Paint.Style.STROKE;p.color=colour;c.drawCircle(0f,0f,15f,p)}
                }
                MapKind.PLAYER,MapKind.MILITARY->{
                    val path=Path().apply{moveTo(0f,-14f);lineTo(12f,11f);lineTo(0f,6f);lineTo(-12f,11f);close()}
                    p.style=Paint.Style.FILL;p.color=colour;c.drawPath(path,p)
                }
                MapKind.SHIPYARD,MapKind.REFINERY,MapKind.TRADE,MapKind.BASE->{
                    p.strokeWidth=2f;c.drawRect(-11f,-11f,11f,11f,p);c.drawRect(-5f,-5f,5f,5f,p)
                    c.drawLine(-16f,0f,-11f,0f,p);c.drawLine(11f,0f,16f,0f,p)
                }
                MapKind.CARGO->{p.strokeWidth=2f;c.drawRect(-10f,-7f,10f,7f,p)}
                MapKind.TRANSPORT->{p.strokeWidth=2f;c.drawRoundRect(-11f,-6f,11f,6f,2f,2f,p);c.drawLine(-5f,-6f,-5f,6f,p);c.drawLine(5f,-6f,5f,6f,p)}
                MapKind.MINER,MapKind.DRONE,MapKind.DEPOSIT->{val path=Path().apply{moveTo(0f,-12f);lineTo(12f,0f);lineTo(0f,12f);lineTo(-12f,0f);close()};p.strokeWidth=2f;c.drawPath(path,p)}
                MapKind.ANOMALY->{p.strokeWidth=2f;c.drawCircle(0f,0f,10f,p);c.drawOval(-15f,-5f,15f,5f,p)}
                MapKind.UNKNOWN->{p.style=Paint.Style.FILL;p.textSize=24f;p.textAlign=Paint.Align.CENTER;c.drawText("?",0f,-(p.ascent()+p.descent())/2,p);p.textAlign=Paint.Align.LEFT}
                null->{c.drawCircle(0f,0f,13f,p);c.drawCircle(0f,0f,7f,p);c.drawLine(0f,0f,10f,-10f,p)}
            }
            c.restore()
        }
    }
    private class MapView(val t:Theme,val s:GameState,val onSelect:(String?)->Unit):View(t.c){
        var entries:List<Entry> = emptyList()
        var selected:String?=null
        val layers=MapLayer.values().toMutableSet()
        var spatial=false
        private var azimuth=25.0
        private var tilt=46.0
        private var centre=TrafficPoint(0.0,0.0,0.0)
        private var span=105_000.0
        private var zoom=1.0
        private var offX=0.0
        private var offY=0.0
        private val p=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND}
        private val density=t.c.resources.displayMetrics.density
        private fun d(n:Float)=n*density
        private fun scale()=(min(width,height).coerceAtLeast(1)*.43/span)*zoom
        private fun project(v:TrafficPoint):PointF{
            val q=TacticalSectorMap.project(v,centre,if(spatial)azimuth else 0.0,if(spatial)tilt else 0.0)
            return PointF((width/2.0+offX+q.x*scale()).toFloat(),(height/2.0+offY+q.y*scale()).toFloat())
        }
        private fun visible(e:Entry)=TacticalSectorMap.visible(e.kind,e.relation,layers)
        fun visibleEntries()=entries.filter(::visible)
        fun reset(){
            centre=TrafficPoint(0.0,0.0,0.0)
            span=maxOf(s.currentSystem.overviewRadius,player(s).length()*1.1,s.scoutTracks().maxOfOrNull{it.position.length()*1.15}?:0.0)
            zoom=1.0;offX=0.0;offY=0.0;azimuth=25.0;tilt=46.0;invalidate()
        }
        fun focus(v:TrafficPoint){centre=v;offX=0.0;offY=0.0;invalidate()}
        // Opening the map stays useful for station traffic and the scanner.
        // Overview is the full sector; M7 jumps back to tactical scale.
        fun focusLocal(){focus(player(s));zoom=max(1.0,span/105_000.0);invalidate()}
        fun focusPlayer(){focus(player(s));zoom=max(4.0,span/26_250.0);invalidate()}
        fun toggleMode(){spatial=!spatial;invalidate()}
        fun magnify(factor:Double,x:Float=width/2f,y:Float=height/2f){
            val previous=zoom;zoom=(zoom*factor).coerceIn(.45,max(80.0,span/1300.0))
            val ratio=zoom/previous
            offX=x-width/2.0+(offX+width/2.0-x)*ratio
            offY=y-height/2.0+(offY+height/2.0-y)*ratio
            invalidate()
        }
        private fun line(c:Canvas,a:PointF,b:PointF,colour:Int,w:Float=1f,dashed:Boolean=false){
            p.style=Paint.Style.STROKE;p.color=colour;p.strokeWidth=d(w)
            p.pathEffect=if(dashed)DashPathEffect(floatArrayOf(d(5f),d(4f)),0f) else null
            c.drawLine(a.x,a.y,b.x,b.y,p);p.pathEffect=null;p.style=Paint.Style.FILL
        }
        private fun label(c:Canvas,text:String,x:Float,y:Float,colour:Int,size:Float=10f){
            p.textSize=d(size);p.style=Paint.Style.FILL;p.color=0xe807111b.toInt()
            val w=p.measureText(text);c.drawRect(x-d(2f),y-p.textSize,x+w+d(2f),y+d(2f),p)
            p.color=colour;c.drawText(text,x,y,p)
        }
        private fun grid(c:Canvas){
            // A local, metric X/Z grid. The 3D view projects the same plane.
            val desired=70*density/scale()
            val exponent=10.0.pow(floor(log10(desired.coerceAtLeast(1.0))))
            val step=listOf(exponent,2*exponent,5*exponent,10*exponent).first{it>=desired}
            val range=max(width,height)/scale()*(if(spatial)3.3 else 1.5)+hypot(offX,offY)/scale()
            val n=ceil(range/step).toInt().coerceIn(1,150)
            val gx=floor(centre.x/step)*step;val gz=floor(centre.z/step)*step
            for(i in -n..n){
                val x=gx+i*step;val z=gz+i*step
                line(c,project(TrafficPoint(x,centre.y,gz-n*step)),project(TrafficPoint(x,centre.y,gz+n*step)),0xff213343.toInt(),.55f)
                line(c,project(TrafficPoint(gx-n*step,centre.y,z)),project(TrafficPoint(gx+n*step,centre.y,z)),0xff213343.toInt(),.55f)
            }
            label(c,"Сетка "+km(step),d(7f),d(15f),0xff8295a4.toInt(),9f)
        }
        private fun radius(e:Entry):Float=d(when(e.kind){
            MapKind.PLAYER->9f;MapKind.STAR->9f;MapKind.PLANET->6f;MapKind.MOON->3.5f
            MapKind.SHIPYARD,MapKind.REFINERY,MapKind.TRADE,MapKind.BASE->7f
            MapKind.DEPOSIT->5f;MapKind.UNKNOWN,MapKind.ANOMALY->6.5f;MapKind.DRONE->3.5f
            else->when(e.size){ShipSizeClass.S->3.5f;ShipSizeClass.M->4.5f;ShipSizeClass.L->5.5f;ShipSizeClass.XL->7f;null->5f}
        })
        private fun shape(c:Canvas,e:Entry,q:PointF,r:Float){
            val x=q.x;val y=q.y
            e.symbol?.let{symbol->
                val heading=e.heading*PI/180.0;val pitch=e.pitch*PI/180.0
                val v=project(e.point+TrafficPoint(sin(heading)*cos(pitch)*1000.0,sin(pitch)*1000.0,cos(heading)*cos(pitch)*1000.0))
                val angle=atan2((v.x-x).toDouble(),(y-v.y).toDouble())*180.0/PI
                TacticalGlyph.draw(c,p,symbol,x,y,r,e.colour,angle.toFloat());return
            }
            p.color=e.colour;p.style=Paint.Style.FILL
            val path=Path()
            when(e.kind){
                MapKind.STAR,MapKind.PLANET,MapKind.MOON->{c.drawCircle(x,y,r,p);if(e.kind==MapKind.STAR){p.style=Paint.Style.STROKE;p.strokeWidth=d(1f);c.drawCircle(x,y,r+d(3f),p)}}
                MapKind.PLAYER,MapKind.MILITARY->{
                    val heading=e.heading*PI/180.0
                    val pitch=e.pitch*PI/180.0
                    val v=project(e.point+TrafficPoint(sin(heading)*cos(pitch)*1000.0,sin(pitch)*1000.0,cos(heading)*cos(pitch)*1000.0))
                    val angle=atan2((v.x-x).toDouble(),(y-v.y).toDouble())*180.0/PI
                    c.save();c.rotate(angle.toFloat(),x,y)
                    path.moveTo(x,y-r);path.lineTo(x+r*.8f,y+r*.8f)
                    if(e.kind==MapKind.PLAYER)path.lineTo(x,y+r*.3f)
                    path.lineTo(x-r*.8f,y+r*.8f);path.close();c.drawPath(path,p);c.restore()
                }
                MapKind.CARGO->{p.style=Paint.Style.STROKE;c.drawRect(x-r,y-r,x+r,y+r,p)}
                MapKind.TRANSPORT->{c.drawRoundRect(x-r,y-r*.6f,x+r,y+r*.6f,d(1f),d(1f),p)}
                MapKind.MINER,MapKind.DRONE,MapKind.DEPOSIT->{if(e.kind==MapKind.DRONE){p.style=Paint.Style.STROKE;p.strokeWidth=d(1.2f)};path.moveTo(x,y-r);path.lineTo(x+r,y);path.lineTo(x,y+r);path.lineTo(x-r,y);path.close();c.drawPath(path,p)}
                MapKind.ANOMALY->{
                    p.style=Paint.Style.STROKE;p.strokeWidth=d(1.5f)
                    c.drawCircle(x,y,r,p);c.drawOval(x-r*1.45f,y-r*.52f,x+r*1.45f,y+r*.52f,p)
                    p.style=Paint.Style.FILL
                    val site=e.site
                    p.textSize=d(9f);p.textAlign=Paint.Align.CENTER
                    val symbol=if(site!=null&&s.research.complete(site))"✓" else if(site!=null&&s.research.identified(site,s.pose,s.scanner.resolution))"·" else "?"
                    c.drawText(symbol,x,y-(p.ascent()+p.descent())/2,p);p.textAlign=Paint.Align.LEFT
                }
                MapKind.UNKNOWN->{
                    c.drawCircle(x,y,r,p)
                    p.color=0xffe1e4e7.toInt();p.textSize=d(10f);p.textAlign=Paint.Align.CENTER
                    c.drawText("?",x,y-(p.ascent()+p.descent())/2,p);p.textAlign=Paint.Align.LEFT
                }
                else->{
                    p.style=Paint.Style.STROKE;p.strokeWidth=d(1.5f)
                    c.drawRect(x-r,y-r,x+r,y+r,p);p.style=Paint.Style.FILL
                    val letter=when(e.kind){MapKind.SHIPYARD->"В";MapKind.REFINERY->"П";MapKind.TRADE->"Т";else->"Б"}
                    p.textSize=d(9f);p.textAlign=Paint.Align.CENTER;c.drawText(letter,x,y-(p.ascent()+p.descent())/2,p);p.textAlign=Paint.Align.LEFT
                }
            }
            p.style=Paint.Style.FILL
        }
        private fun drawRadar(c:Canvas){
            val origin=player(s)
            val range=ShipRadar.RANGE_METRES
            val q=project(origin)
            val radius=(range*scale()).toFloat()
            // Orthographic projection of a spherical sensor volume has a
            // circular silhouette; the great circles expose the depth in 3D.
            p.style=Paint.Style.FILL;p.color=0x1154dfff;c.drawCircle(q.x,q.y,radius,p)
            p.style=Paint.Style.STROKE;p.color=0x9954dfff.toInt();p.strokeWidth=d(1.1f)
            c.drawCircle(q.x,q.y,radius,p)
            if(spatial){
                p.color=0x6654dfff;p.strokeWidth=d(.8f)
                for(plane in 0..2){
                    val path=Path()
                    TacticalSectorMap.scannerCircle(origin,range,plane).forEachIndexed{i,v->
                        val a=project(v);if(i==0)path.moveTo(a.x,a.y) else path.lineTo(a.x,a.y)
                    }
                    path.close();c.drawPath(path,p)
                }
            }
            p.style=Paint.Style.FILL
            label(c,"Радар · "+km(range),d(7f),d(28f),cyan,9f)
        }
        override fun onDraw(c:Canvas){
            super.onDraw(c);c.drawColor(0xff07111b.toInt());grid(c)
            val present=entries.filter(::visible)
            // Metric planetary outlines remain visible when the centre is off-screen.
            // The marker on top stays a fixed-size navigation symbol.
            for(e in present){
                val body=e.body?:continue
                if(e.station!=null)continue
                val q=project(e.point);val r=(body.radius*scale()).toFloat()
                if(r<d(2f)||q.x+r<0||q.x-r>width||q.y+r<0||q.y-r>height)continue
                p.style=Paint.Style.FILL;p.color=(e.colour and 0x00ffffff) or 0x18000000
                c.drawCircle(q.x,q.y,r,p)
                p.style=Paint.Style.STROKE;p.color=(e.colour and 0x00ffffff) or 0x80000000.toInt();p.strokeWidth=d(.85f)
                c.drawCircle(q.x,q.y,r,p);p.style=Paint.Style.FILL
            }
            drawRadar(c)
            val current=entries.firstOrNull{it.key==selected}
            val own=project(player(s))
            val route=if(s.docking.locked&&!s.docking.docked)s.docking.port?.approach else if(s.shipApproach.active)s.shipApproach.targetPoint else if(s.planetRoute.active)s.planetRoute.target?.let(::point) else if(s.autopilot.active)s.navigationContact?.let{TrafficPoint(it.x,it.y,it.z)} else null
            route?.let{line(c,own,project(it),green,1.5f)}
            if(current!=null&&visible(current)&&current.kind!=MapKind.PLAYER&&current.point!=route)line(c,own,project(current.point),0xffab792f.toInt(),1f,true)
            val labels=mutableListOf(RectF(0f,0f,d(115f),d(33f)))
            val markers=mutableListOf<Triple<Entry,PointF,Float>>()
            // Draw large bodies first, moving objects next, then player and selected object.
            val ordered=present.sortedBy{when{it.key==selected->3;it.kind==MapKind.PLAYER->2;it.targetId!=null||it.kind==MapKind.UNKNOWN->1;else->0}}
            for(e in ordered){
                val q=project(e.point);val r=radius(e)
                if(q.x !in -d(25f)..(width+d(25f))||q.y !in -d(25f)..(height+d(25f)))continue
                if(spatial&&abs(e.point.y-centre.y)>100.0){
                    val ground=project(e.point.altitude(centre.y))
                    line(c,ground,q,0x80587384.toInt(),.8f,true);p.color=0xff577082.toInt();c.drawCircle(ground.x,ground.y,d(1.5f),p)
                }
                if(e.scoutRange>0){
                    val sr=(e.scoutRange*scale()).toFloat()
                    p.style=Paint.Style.FILL;p.color=0x1048e4a0;c.drawCircle(q.x,q.y,sr,p)
                    p.style=Paint.Style.STROKE;p.color=0x8848e4a0.toInt();p.strokeWidth=d(.8f);c.drawCircle(q.x,q.y,sr,p)
                }
                shape(c,e,q,r)
                if(e.key==selected){
                    p.color=orange;p.style=Paint.Style.STROKE;p.strokeWidth=d(1.4f);c.drawCircle(q.x,q.y,r+d(5f),p);p.style=Paint.Style.FILL
                }
                markers.add(Triple(e,q,r))
            }
            // The selected track and M7 reserve label space first. Draw text after all symbols,
            // so nearby station/ore markers cannot paint over the readable labels.
            val priority=markers.sortedByDescending{(e,_,_)->when{e.key==selected->4;e.kind==MapKind.PLAYER->3;e.kind.station->2;e.body!=null->1;else->0}}
            for((e,q,r) in priority){
                if(!(e.kind==MapKind.PLAYER||e.scoutRange>0||e.key==selected||e.kind.station||e.body!=null||span/zoom<=60_000.0&&e.kind==MapKind.DEPOSIT))continue
                val name=if(e.kind==MapKind.PLAYER)"М7" else e.name
                p.textSize=d(9f)
                val tw=p.measureText(name)
                val gap=r+d(if(e.key==selected)7f else 4f)
                val positions=listOf(q.x+gap to q.y-gap,q.x-tw-gap to q.y-gap,q.x+gap to q.y+gap+d(6f),q.x-tw-gap to q.y+gap+d(6f),q.x-tw/2 to q.y-gap-d(4f))
                val pos=positions.firstOrNull{(x,y)->
                    val rect=RectF(x-d(2f),y-d(10f),x+tw+d(2f),y+d(2f))
                    rect.left>=d(2f)&&rect.right<=width-d(2f)&&rect.top>=d(2f)&&rect.bottom<=height-d(2f)&&
                        labels.none{RectF.intersects(it,rect)}&&markers.none{(other,pnt,rad)->other.key!=e.key&&RectF.intersects(RectF(pnt.x-rad,pnt.y-rad,pnt.x+rad,pnt.y+rad),rect)}
                }
                if(pos!=null){
                    val (x,y)=pos
                    label(c,name,x,y,if(e.key==selected)orange else e.colour,9f)
                    labels.add(RectF(x-d(2f),y-d(10f),x+tw+d(2f),y+d(2f)))
                }
            }
        }
        private var lastX=0f;private var lastY=0f
        private var downX=0f;private var downY=0f;private var moved=false
        private val detector=ScaleGestureDetector(t.c,object:ScaleGestureDetector.SimpleOnScaleGestureListener(){
            override fun onScale(detector:ScaleGestureDetector):Boolean{
                magnify(detector.scaleFactor.toDouble(),detector.focusX,detector.focusY);moved=true;return true
            }
        })
        private fun midpoint(e:MotionEvent):PointF=if(e.pointerCount>=2)PointF((e.getX(0)+e.getX(1))/2,(e.getY(0)+e.getY(1))/2)else PointF(e.x,e.y)
        override fun onTouchEvent(e:MotionEvent):Boolean{
            detector.onTouchEvent(e)
            val q=midpoint(e)
            when(e.actionMasked){
                MotionEvent.ACTION_DOWN->{parent?.requestDisallowInterceptTouchEvent(true);downX=q.x;downY=q.y;lastX=q.x;lastY=q.y;moved=false}
                MotionEvent.ACTION_POINTER_DOWN->{lastX=q.x;lastY=q.y;moved=true}
                MotionEvent.ACTION_POINTER_UP->{val i=if(e.actionIndex==0)1 else 0;lastX=e.getX(i);lastY=e.getY(i);moved=true}
                MotionEvent.ACTION_MOVE->{
                    if(hypot(q.x-downX,q.y-downY)>d(5f)||e.pointerCount>1)moved=true
                    if(moved){
                        if(spatial&&e.pointerCount==1){azimuth=(azimuth+(q.x-lastX)*.35/density)%360.0;tilt=(tilt+(q.y-lastY)*.3/density).coerceIn(20.0,75.0)}
                        else {offX+=q.x-lastX;offY+=q.y-lastY}
                        invalidate()
                    }
                    lastX=q.x;lastY=q.y
                }
                MotionEvent.ACTION_UP->{
                    if(!moved){
                        val hits=entries.filter(::visible).map{it to project(it.point)}.filter{(v,p)->hypot(p.x-q.x,p.y-q.y)<=max(d(17f),radius(v)+d(5f))}
                            .sortedBy{(_,p)->hypot(p.x-q.x,p.y-q.y)}
                        // Consecutive taps cycle overlapping tracks, e.g. ships at a dock.
                        val index=hits.indexOfFirst{it.first.key==selected}
                        selected=if(hits.isEmpty()||hits.size==1&&index==0&&hits.first().first.kind==MapKind.DEPOSIT)null else hits[(index+1)%hits.size].first.key
                        onSelect(selected);invalidate();performClick()
                    }
                    parent?.requestDisallowInterceptTouchEvent(false)
                }
                MotionEvent.ACTION_CANCEL->parent?.requestDisallowInterceptTouchEvent(false)
            }
            return true
        }
        override fun performClick():Boolean{super.performClick();return true}
    }

    fun show(t:Theme,anchor:View,s:GameState,changed:()->Unit,sectors:()->Unit,
             resume:()->Unit={},inspect:(Int)->Unit={},embedded:LinearLayout?=null){
        val popup=PopupWindow(t.c)
        val frame=t.column().apply{background=if(embedded!=null)menuSurface(t) else t.activePanel(0xff091522.toInt(),t.orange);setPadding(t.dp(7),t.dp(5),t.dp(7),t.dp(5))}
        val viewport=Rect();anchor.getWindowVisibleDisplayFrame(viewport)
        val small=t.shortScreen
        val buttonHeight=t.dp(if(small)25 else 30)
        fun button(name:String,action:()->Unit)=t.button(name,action).apply{textSize=if(small)9f else 10.5f;setPadding(t.dp(2),0,t.dp(2),0)}
        fun rowButton(row:LinearLayout,b:Button,weight:Float=1f){row.addView(b,LinearLayout.LayoutParams(0,buttonHeight,weight).apply{setMargins(t.dp(1),t.dp(1),t.dp(1),t.dp(1))})}
        var chosen=s.docking.port?.station?.let{"station:$it"}?:s.planetRoute.target?.let{b->
            val i=s.currentSystem.stations.indexOf(b);if(i>=0)"station:$i" else "body:${s.currentSystem.bodies.indexOf(b)}"
        }?:s.navigationContact?.let{"ore:${it.id}"}
        val header=t.row()
        var refreshCard:()->Unit={}
        header.addView(t.text((if(embedded==null)s.sector+" · " else "")+s.galaxyOwnership.owner(s.sector).label,11f,t.gold,true).apply{maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END},LinearLayout.LayoutParams(0,-2,1f))
        val map=MapView(t,s){next->
            if(next==null&&chosen==s.navigationContact?.let{"ore:${it.id}"}&&s.clearResourceSelection())changed()
            chosen=next;refreshCard()
        }
        val mode=button("2D"){map.toggleMode();refreshCard()}
        header.addView(mode,LinearLayout.LayoutParams(t.dp(38),buttonHeight))
        header.addView(button("М7"){map.focusPlayer()},LinearLayout.LayoutParams(t.dp(36),buttonHeight))
        header.addView(button("Обзор"){map.reset()},LinearLayout.LayoutParams(t.dp(50),buttonHeight))
        header.addView(button("−"){map.magnify(1/1.5)},LinearLayout.LayoutParams(t.dp(30),buttonHeight))
        header.addView(button("+"){map.magnify(1.5)},LinearLayout.LayoutParams(t.dp(30),buttonHeight))
        val picker=button("Объекты ▾"){}
        picker.setOnClickListener{
            val objects=map.visibleEntries().sortedBy{it.point.distance(player(s))}
            val items=objects.map{e->NeonPopup.Entry(e.name+" · "+km(e.point.distance(player(s)))){
                chosen=e.key;map.selected=e.key;map.focus(e.point);refreshCard()
            }}.toMutableList()
            if(chosen!=null)items.add(0,NeonPopup.Entry("Снять выделение"){
                if(chosen==s.navigationContact?.let{"ore:${it.id}"}&&s.clearResourceSelection())changed()
                chosen=null;map.selected=null;refreshCard()
            })
            if(items.isNotEmpty())NeonPopup.show(t,picker,"ОБЪЕКТЫ КАРТЫ",items,2)
        }
        header.addView(picker,LinearLayout.LayoutParams(t.dp(71),buttonHeight))
        if(embedded==null)header.addView(button("×"){popup.dismiss()},LinearLayout.LayoutParams(t.dp(30),buttonHeight))
        frame.addView(header)
        val filters=t.row()
        if(embedded!=null){
            val layerButton=button("Слои ▾"){}
            layerButton.setOnClickListener{
                val layerPopup=PopupWindow(t.c)
                val panel=t.column().apply{background=menuSurface(t,root=true);setPadding(t.dp(8),t.dp(6),t.dp(8),t.dp(6))}
                val title=t.row().apply{gravity=Gravity.CENTER_VERTICAL}
                title.addView(t.text("СЛОИ КАРТЫ",13f,t.gold,true),LinearLayout.LayoutParams(0,-2,1f))
                title.addView(tabletButton(t,"×"){layerPopup.dismiss()},LinearLayout.LayoutParams(t.dp(32),t.dp(29)))
                panel.addView(title)
                val layers=MapLayer.values()
                layers.toList().chunked(2).forEach{group->
                    val row=t.row()
                    group.forEach{layer->
                        val enabled=layer in map.layers
                        val toggle=tabletButton(t,(if(enabled)"✓  " else "○  ")+layer.label,enabled){}
                        toggle.setOnClickListener{
                            if(!map.layers.remove(layer))map.layers.add(layer)
                            val on=layer in map.layers
                            toggle.text=(if(on)"✓  " else "○  ")+layer.label
                            toggle.background=t.buttonSurface(t.orange,on)
                            toggle.setTextColor(if(on)t.gold else t.white)
                            map.invalidate()
                        }
                        row.addView(toggle,LinearLayout.LayoutParams(0,t.compactHeight(38,32),1f).apply{setMargins(t.dp(2),t.dp(2),t.dp(2),t.dp(2))})
                    }
                    if(group.size==1)row.addView(View(t.c),LinearLayout.LayoutParams(0,1,1f))
                    panel.addView(row)
                }
                panel.addView(tabletButton(t,"Готово",true){layerPopup.dismiss()},LinearLayout.LayoutParams(-1,t.compactHeight(36,30)).apply{topMargin=t.dp(4)})
                layerPopup.contentView=panel
                layerPopup.width=minOf(t.dp(310),viewport.width().coerceAtLeast(t.dp(180)))
                layerPopup.height=android.view.ViewGroup.LayoutParams.WRAP_CONTENT
                layerPopup.isFocusable=true;layerPopup.isOutsideTouchable=true
                layerPopup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT));layerPopup.elevation=t.dp(10).toFloat()
                layerPopup.showAtLocation(layerButton,Gravity.CENTER,0,0)
            }
            header.addView(layerButton,LinearLayout.LayoutParams(t.dp(55),buttonHeight))
        }else{
            for(layer in MapLayer.values()){
                val b=button(layer.label){}
                b.background=t.buttonSurface(t.orange,true)
                b.setOnClickListener{
                    if(!map.layers.remove(layer))map.layers.add(layer)
                    b.background=t.buttonSurface(t.orange,layer in map.layers);map.invalidate()
                }
                rowButton(filters,b)
            }
            frame.addView(filters)
        }
        val split=t.row().apply{gravity=Gravity.TOP}
        val mapBox=t.column()
        mapBox.addView(map,LinearLayout.LayoutParams(-1,0,1f))
        val legend=t.row()
        for((label,color) in listOf("Свои" to green,"Нейтр." to neutral,"Враг" to red,"? Неопозн." to unknown,"◆ Руда" to resource)){
            legend.addView(t.text(label,if(small)8f else 9f,if(color==unknown)0xffa0a5ab.toInt() else color,true),LinearLayout.LayoutParams(0,-2,1f))
        }
        mapBox.addView(legend)
        split.addView(mapBox,LinearLayout.LayoutParams(0,-1,2.25f).apply{rightMargin=t.dp(5)})
        val card=t.column().apply{background=t.panel(0xff0b141c.toInt(),0xff3a535d.toInt());setPadding(t.dp(5),t.dp(4),t.dp(5),t.dp(4))}
        val identity=t.row()
        val glyph=FrameLayout(t.c)
        identity.addView(glyph,LinearLayout.LayoutParams(t.dp(37),t.dp(37)).apply{rightMargin=t.dp(3)})
        val names=t.column()
        val title=t.text("Выберите объект",13f,t.white,true).apply{maxLines=2}
        val typeLine=t.text("",9.5f,t.muted).apply{maxLines=2}
        val factionLine=t.text("",9.5f,t.white,true).apply{maxLines=1}
        names.addView(title);names.addView(typeLine);names.addView(factionLine)
        identity.addView(names,LinearLayout.LayoutParams(0,-2,1f))
        card.addView(identity)
        val overview=t.column()
        val scroll=ScrollView(t.c).apply{addView(overview);isFillViewport=false;isVerticalScrollBarEnabled=true}
        card.addView(scroll,LinearLayout.LayoutParams(-1,0,1f).apply{topMargin=t.dp(3)})
        val status=t.text("",9.5f,t.gold,true).apply{maxLines=2;visibility=View.GONE}
        card.addView(status)
        var fullText=""
        var quickSignature=""
        var glyphSignature=""
        fun entry()=map.entries.firstOrNull{it.key==chosen}
        fun destination():RouteBookmark?{
            val e=entry()?:return null
            val ref=when{
                e.body!=null->RouteBookmark.body(s.currentSystem.bodies.indexOf(e.body),s.sector)
                e.deposit!=null->RouteBookmark.deposit(s.sector,e.deposit.id)
                else->null
            }
            return ref?.takeIf{it.valid}
        }
        fun finish(){changed();popup.dismiss();resume()}
        val route=t.goldButton("Лететь к цели"){
            val e=entry()
            val shipId=e?.routeShipId
            val started=if(shipId!=null){
                if(s.shipApproach.active&&s.shipApproach.targetId==shipId){s.cancelAutopilot();true}
                else s.startShipRoute(shipId).also{if(it&&e?.traffic!=null)inspect(shipId)}
            }else destination()?.let{s.startRoute(it)}==true
            if(started)finish()else status.text="Маршрут недоступен"
        }
        val bookmark=button("☆"){
            destination()?.let{ref->
                if(s.toggleBookmark(ref)){changed();status.text=if(ref in s.routeBookmarks)"Маршрут сохранён" else "Закладка удалена"}
            }
        }
        val action=button("Выбрать цель"){
            val e=entry()
            when{
                e?.cargo!=null->{val n=s.collectDebris(e.cargo.id);if(n>0){changed();status.text="Груз подобран"}else status.text="Подлетите на 5 км и снизьте скорость до 100 м/с"}
                e?.site!=null->{if(e.site.kind==ResearchKind.WORMHOLE&&s.research.complete(e.site)){
                    if(s.startWormhole(e.site))finish() else status.text=s.researchStatus(e.site)
                }else if(s.study(e.site)){if(s.relicDecoder.active)finish() else {changed();status.text="Кристалл получен · "+e.site.kind.artifact+" · "+s.homeCampaign.progress+"/"+HomeCampaign.REQUIRED}}else status.text=s.researchStatus(e.site)}
                s.docking.docked&&e?.station==s.dockedStation->{popup.dismiss();StationServices.show(t,anchor,s,changed)}
                s.docking.locked&&e?.station==s.docking.port?.station->{if(!s.toggleAutopilot())status.text="Стыковка недоступна" else finish()}
                e?.station!=null->{val error=s.requestDock(e.station);if(error==null)finish()else status.text=error}
                e?.combat!=null->{if(s.targeting.select(e.combat.id)){inspect(e.combat.id);finish()}}
                e?.targetId!=null->{inspect(e.targetId);finish()}
                e?.deposit!=null->{
                    if(s.navigationContact?.id==e.deposit.id){
                        if(s.clearResourceSelection()){chosen=null;map.selected=null;map.invalidate();changed()}
                    }else if(s.markResourceTarget(e.deposit.id))finish()
                }
            }
        }
        identity.addView(bookmark,LinearLayout.LayoutParams(t.dp(31),buttonHeight))
        route.textSize=11f;route.maxLines=2
        card.addView(route,LinearLayout.LayoutParams(-1,buttonHeight).apply{topMargin=t.dp(2)})
        val secondary=t.row()
        rowButton(secondary,action,1.2f)
        val detailsButton=button("Подробнее"){
            val e=entry()
            if(e!=null)MissionUi.show(t,e.name,kindLabel(e.kind),fullText)
        }
        rowButton(secondary,detailsButton,.85f)
        card.addView(secondary)
        split.addView(card,LinearLayout.LayoutParams(0,-1,1.2f))
        frame.addView(split,LinearLayout.LayoutParams(-1,0,1f))

        val footer=t.row()
        val summary=t.text("",if(small)8.5f else 10f,t.muted)
        footer.addView(summary,LinearLayout.LayoutParams(0,-2,2.2f))
        val cancel=button("Отмена АП"){if(!s.abortDock())s.cancelAutopilot();finish()}
        rowButton(footer,cancel,1.05f)
        val scan=t.goldButton("Скан · "+s.scanCost+" Э"){
            if(s.scan()){changed();status.text="Сканирование завершено · сигнатур "+s.research.known(s.currentSystem).size}else status.text="Сканирование недоступно"
        }.apply{textSize=11f}
        rowButton(footer,scan,1.2f)
        val more=button("Ещё ▾"){}
        more.setOnClickListener{
            val items=mutableListOf(
                NeonPopup.Entry("Архив исследований"){ResearchArchiveView.show(t,s,changed)},
                NeonPopup.Entry("Закладки маршрутов"){RouteBookmarksView.show(t,frame,s,changed){popup.dismiss();resume()}}
            )
            if(s.currentSystem.stations.indices.any{s.currentSystem.stationKind(it)==StationKind.SHIPYARD})
                items.add(NeonPopup.Entry("Верфь"){ShipyardView.show(t,frame,s)})
            if(s.sector=="Альтаир-7")items.add(NeonPopup.Entry("Сервис NPC"){NpcMaintenanceView.show(t,frame,s,entry()?.station)})
            NeonPopup.show(t,more,"НАВИГАЦИЯ",items,2)
        }
        rowButton(footer,more,.85f)
        if(embedded==null)rowButton(footer,button("Галактика"){popup.dismiss();sectors()},.9f)
        frame.addView(footer)
        var lastChosen:String?=null
        fun refresh(){
            map.entries=snapshot(s);map.selected=chosen
            if(lastChosen!=chosen){lastChosen=chosen;status.text="";scroll.scrollTo(0,0)}
            val e=entry()
            title.text=e?.name?:if(chosen==null)"Выберите объект" else "Контакт потерян"
            typeLine.text=e?.let{listOfNotNull(shipClassName(it)?:kindLabel(it.kind),it.size?.name,it.relation?.label).joinToString(" · ")}?:"Карта и разведка сектора"
            title.setTextColor(if(e!=null&&e.kind!=MapKind.UNKNOWN)e.colour else t.orange)
            val faction=when{
                e?.station!=null->s.currentSystem.stationFaction?.let{Catalog.factions.getOrNull(it)}
                e?.traffic!=null->Catalog.factions.getOrNull(e.traffic.faction)
                e?.combat!=null->Catalog.factions.getOrNull(e.combat.faction)
                else->null
            }
            factionLine.visibility=if(faction!=null||e?.traffic?.pirate==true)View.VISIBLE else View.GONE
            if(e?.traffic?.pirate==true){factionLine.text="Пираты · независимые";factionLine.setTextColor(orange)}else if(faction!=null){factionLine.text=faction.symbol+" "+faction.name;factionLine.setTextColor(faction.color)}
            val text=buildString{
                if(e==null){
                    append("Коснитесь объекта для просмотра. Щипок — масштаб. В 2D перетаскивание, в 3D вращение одним пальцем, сдвиг двумя.")
                    append("\n\n▲ Военные   ▬ Транспорт\n◆ Добытчики   ◇ Дроны\n□ Станции   ● Планеты")
                    if(s.currentSystem.stations.isEmpty())append("\n\nСтанционная инфраструктура ещё не развёрнута.")
                    append("\n\nРадар: "+km(ShipRadar.RANGE_METRES)+" · Сканер: "+km(TacticalSectorMap.identificationRange(s.scanner.resolution)))
                    append("\nАномальные сигнатуры: "+s.research.known(s.currentSystem).size+" · Скан для поиска")
                }else{
                    append(kindLabel(e.kind));e.size?.let{append(" · "+it.name)};e.relation?.let{append(" · "+it.label)}
                    val body=e.body
                    val celestial=body!=null&&e.station==null
                    val distance=if(body!=null&&celestial)body.surfaceDistance(s.pose) else e.point.distance(player(s))
                    append("\n"+(if(celestial)"До поверхности: " else "Дистанция: ")+km(distance))
                    append("\nX "+km(e.point.x)+"\nY "+km(e.point.y)+"\nZ "+km(e.point.z))
                    e.hull?.let{append("\nКорпус: "+(it*100).roundToInt()+"%")}
                    e.body?.let{if(e.station!=null)append("\nРадиус: "+km(it.radius)) else append("\nДиаметр: "+km(it.radius*2))}
                    e.site?.let{site->
                        append("\n\n"+s.researchStatus(site))
                        if(s.research.identified(site,s.pose,s.scanner.resolution))append("\n"+site.kind.description)
                        if(!s.research.complete(site))append("\nБезопасная зона исследования: 5–12 км от границы объекта.")
                    }
                    e.traffic?.let{c->
                        if(s.scoutReported(c.id)&&!ShipRadar.detects(c.distance(s.pose)))append("\nИсточник: разведчик")
                        append("\n"+c.status+"\n"+c.operation+"\n"+(s.currentSystem.stations.getOrNull(c.station)?.name?:"")+" · "+c.portLabel)
                        append("\nГруз: "+CargoHold.massText(c.freightKg))
                        if(s.shipApproach.targetId==c.id)append("\nМаршрут: "+s.shipApproach.status)
                        c.loadout?.let{append("\nТурели: "+it.weapons.size+"\nЩит: "+c.shieldPoints)}
                    }
                    e.combat?.let{c->append("\nЩит: "+c.shield)}
                    e.cargo?.let{cargo->
                        cargo.lots.forEach{(item,n)->append("\n"+item.label+": "+n+" "+item.unit)}
                        append("\nСбор: до 5 км · скорость до 100 м/с")
                    }
                    e.deposit?.let{dep->
                        if(dep.depleted)append("\nИСТОЩЕНО")else{
                            append("\nЗапасы по данным сканера:")
                            dep.remaining.forEachIndexed{i,n->if(n>0)append("\n"+CargoItem.values()[i].label+": "+s.survey.quantityText(s.sector,n)+" т")}
                        }
                    }
                    e.station?.let{i->
                        val otherFactionSector=s.sector!="Альтаир-7"
                        val ports=s.stationPorts(i)
                        append("\n\n"+s.currentSystem.stationKind(i).purpose)
                        append("\nСвободные места:")
                        for(size in ShipSizeClass.values()){
                            val total=ports.count{it.size==size}
                            val free=ports.count{it.size==size&&it.key!=s.docking.port?.key&&s.canReserveTrafficPort(it)}
                            if(total>0)append("\n"+size.name+": "+free+"/"+total)
                        }
                        val compatible=ports.filter{com.astraquor.game.render.PlayerDockGeometry.accepts(it)}
                        val available=compatible.count{it.key!=s.docking.port?.key&&s.canReserveTrafficPort(it)}
                        append("\nM7 · доступно доков XL: "+available+"/"+compatible.size)
                        if(MapLayer.ECONOMY in map.layers){
                            val market=s.localStationMarket
                            if(s.currentSystem.stationKind(i)==StationKind.SHIPYARD){
                                val orders=s.replacementOrders(s.sector,i)
                                val legacy=!otherFactionSector
                                val building=orders.count{it.phase==ReplacementPhase.HULL||it.phase==ReplacementPhase.SYSTEMS}+(if(legacy)s.altairWorld.shipyard.building else 0)
                                val waiting=orders.count{it.phase==ReplacementPhase.WAITING}+(if(legacy)s.altairWorld.shipyard.waiting else 0)
                                append("\n\nВерфь: $building строится, $waiting ожидает")
                            }
                            val demand=if(!otherFactionSector)s.altairWorld.serviceRequirements(i) else market?.demand(i).orEmpty()
                            if(demand.isNotEmpty()){append(if(otherFactionSector)"\nПотребность склада:" else "\nНужно для сервиса:");demand.entries.take(5).forEach{(item,n)->append("\n"+item.label+": "+n+" "+item.unit)}}
                            market?.let{m->
                                append("\n\nСклад · куп./прод. КР\nДоставлено NPC в секторе: "+CargoHold.massText(m.deliveredKg))
                                val lots=CargoItem.values().filter{it.tradeable&&m.quantity(i,it)>0}
                                if(lots.isEmpty())append("\nПусто")
                                lots.forEach{item->
                                    append("\n"+item.label+" "+m.quantity(i,item)+" "+item.unit)
                                    append(" · "+m.buyPrice(item)+"/"+m.sellPrice(item))
                                }
                            }
                        }
                    }
                    if(e.kind==MapKind.UNKNOWN){
                        append("\n\nТип, класс и фракция не определены. Дальность радара: "+km(ShipRadar.RANGE_METRES))
                        if(e.routeShipId!=null){
                            append("\nМожно лететь к сигнатуре до её распознавания.")
                            if(s.shipApproach.targetId==e.routeShipId)append("\nМаршрут: "+s.shipApproach.status)
                        }
                    }
                }
            }
            fullText=text
            val iconKey=(e?.kind?.name?:"radar")+":"+(e?.deposit?.mineralType?:-1)+":"+(e?.colour?:cyan)+":"+(e?.symbol?.role?.name?:"")+":"+(e?.symbol?.role?.name?:"")
            if(glyphSignature!=iconKey){
                glyphSignature=iconKey;glyph.removeAllViews()
                val item=e?.deposit?.let{CargoItem.values().getOrNull(it.mineralType)}
                glyph.addView(if(item!=null)MaterialGlyph(t,item) else ContactGlyph(t,e?.kind,e?.colour?:cyan,e?.symbol),FrameLayout.LayoutParams(-1,-1))
            }
            val signature=(e?.key?:"none")+":"+text+":"+s.scanCost+":"+s.survey.known(s.sector).size+":"+s.hp
            if(signature!=quickSignature){
                quickSignature=signature
                val y=scroll.scrollY
                overview.removeAllViews()
                fun metric(label:String,value:String,color:Int=t.white){
                    val r=t.row()
                    r.addView(t.text(label,10f,t.muted),LinearLayout.LayoutParams(0,-2,1f))
                    r.addView(t.text(value,11f,color,true))
                    overview.addView(r,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=t.dp(2)})
                }
                if(e==null){
                    overview.addView(t.text("Коснитесь метки на карте или выберите объект из списка.",10.5f,t.white))
                    metric("Радар",km(ShipRadar.RANGE_METRES),cyan)
                    metric("Сканер",km(TacticalSectorMap.identificationRange(s.scanner.resolution)),cyan)
                    metric("Месторождения",s.survey.known(s.sector).size.toString(),resource)
                    metric("Аномалии",s.research.known(s.currentSystem).size.toString(),violet)
                }else{
                    val body=e.body
                    val celestial=body!=null&&e.station==null
                    val distance=if(body!=null&&celestial)body.surfaceDistance(s.pose) else e.point.distance(player(s))
                    if(e.kind==MapKind.PLAYER)metric("Корпус",(s.hp*100/24800).toString()+"%",green)
                    else metric(if(celestial)"До поверхности" else "Дистанция",km(distance),cyan)
                    e.cargo?.let{cargo->
                        resourceTiles(t,overview,cargo.lots.map{(item,n)->item to (n.toString()+" "+item.unit)})
                        overview.addView(t.text("Сбор: до 1 км · скорость до 100 м/с",10f,t.muted))
                    }
                    e.deposit?.let{dep->
                        val ores=CargoItem.values().take(6).filter{dep.remaining[it.ordinal]>0}
                        if(dep.depleted||ores.isEmpty())overview.addView(t.text("Запасы истощены",11f,t.muted,true))
                        else{
                            overview.addView(t.text("РЕСУРСЫ",10f,t.gold,true))
                            resourceTiles(t,overview,ores.map{it to (s.survey.quantityText(s.sector,dep.remaining[it.ordinal])+" т")})
                        }
                    }
                    e.hull?.let{h->
                        val hp=(h*100).roundToInt().coerceIn(0,100)
                        metric("Корпус",hp.toString()+"%",green)
                        overview.addView(HudMeter(t,green,100).apply{value=hp},LinearLayout.LayoutParams(-1,t.dp(5)).apply{bottomMargin=t.dp(3)})
                    }
                    e.traffic?.let{ship->
                        if(s.scoutReported(ship.id)&&!ShipRadar.detects(ship.distance(s.pose)))metric("Источник","Разведчик",cyan)
                        metric("Груз",CargoHold.massText(ship.freightKg))
                        ship.loadout?.let{metric("Щит",ship.shieldPoints.toString(),cyan)}
                        overview.addView(t.text(ship.status,10f,t.muted).apply{maxLines=2})
                    }
                    e.combat?.let{metric("Щит",it.shield.toString(),cyan)}
                    e.station?.let{i->
                        val compatible=s.stationPorts(i).filter{com.astraquor.game.render.PlayerDockGeometry.accepts(it)}
                        val available=compatible.count{it.key!=s.docking.port?.key&&s.canReserveTrafficPort(it)}
                        metric("Доки М7",available.toString()+" / "+compatible.size,if(available>0)green else t.muted)
                        overview.addView(t.text(s.currentSystem.stationKind(i).purpose,10.5f,t.muted).apply{maxLines=3})
                    }
                    if(celestial&&body!=null)metric("Диаметр",km(body.radius*2))
                    e.site?.let{overview.addView(t.text(s.researchStatus(it),10.5f,violet,true).apply{maxLines=3})}
                    if(e.kind==MapKind.UNKNOWN)overview.addView(t.text("Не опознано · приблизьтесь или просканируйте",10.5f,t.muted))
                }
                scroll.post{scroll.scrollTo(0,y)}
            }
            status.visibility=if(status.text.isEmpty())View.GONE else View.VISIBLE
            val ref=destination()
            val shipId=e?.routeShipId
            val tracking=shipId!=null&&s.shipApproach.active&&s.shipApproach.targetId==shipId
            route.text=when{tracking->"Отменить сближение";shipId!=null&&e?.kind==MapKind.UNKNOWN->"Лететь к контакту";shipId!=null->"Лететь к кораблю";else->"Лететь к цели"}
            route.visibility=if(ref!=null||shipId!=null)View.VISIBLE else View.GONE
            route.isEnabled=tracking||if(shipId!=null)s.canStartShipRoute(shipId) else ref?.let{s.canStartRoute(it)}==true
            bookmark.isEnabled=ref!=null
            bookmark.text=if(ref!=null&&ref in s.routeBookmarks)"★" else "☆"
            bookmark.contentDescription=if(ref!=null&&ref in s.routeBookmarks)"Удалить закладку" else "Добавить закладку"
            bookmark.visibility=if(ref!=null)View.VISIBLE else View.GONE
            action.text=when{
                e?.cargo!=null->"Подобрать груз"
                e?.site!=null->if(s.research.complete(e.site)&&e.site.kind==ResearchKind.WORMHOLE)"ПРОСТРАНСТВЕННЫЙ ПЕРЕХОД" else if(s.research.complete(e.site))"ИЗУЧЕНО" else if(s.relicDecoder.target==e.site)"РАСШИФРОВКА · "+s.relicDecoder.percent+"%" else "ИССЛЕДОВАТЬ"
                e?.station!=null&&s.dockedStation==e.station->"СТАНЦИЯ"
                e?.station!=null&&s.docking.locked&&s.docking.port?.station==e.station->"ПРОДОЛЖИТЬ / ПАУЗА"
                e?.station!=null->"АВТОСТЫКОВКА"
                e?.deposit!=null&&s.navigationContact?.id==e.deposit.id->"Снять отметку"
                e?.deposit!=null->"Отметить цель"
                else->"Выбрать цель"
            }
            action.isEnabled=e!=null&&(e.cargo?.let{s.canCollectDebris(it.id)}==true||e.site?.let{s.canStudy(it)||s.canEnterWormhole(it)}==true||e.targetId!=null||e.deposit!=null&&(s.navigationContact?.id==e.deposit.id||!s.docking.locked&&!s.battle&&!s.mining.active)||e.station!=null&&(!s.docking.locked||s.docking.port?.station==e.station))
            action.visibility=if(e!=null&&(e.cargo!=null||e.site!=null||e.station!=null||e.deposit!=null||e.targetId!=null))View.VISIBLE else View.GONE
            secondary.visibility=if(e!=null)View.VISIBLE else View.GONE
            scan.text="Скан · "+s.scanCost+" Э"
            scan.isEnabled=!s.battle&&s.hp>0&&s.energy>=s.scanCost
            cancel.visibility=if(s.docking.locked||s.shipApproach.active||s.planetRoute.active||s.autopilot.active)View.VISIBLE else View.GONE
            val traffic=map.entries.count{it.targetId!=null||it.kind==MapKind.UNKNOWN}
            summary.text="Контакты: "+traffic+" · ? "+map.entries.count{it.kind==MapKind.UNKNOWN}+"   "+if(s.docking.locked)s.docking.phase.label else if(s.shipApproach.active)s.shipApproach.status else if(s.planetRoute.active)s.planetRoute.status else if(s.autopilot.active)s.autopilot.status else ""
            mode.text=if(map.spatial)"3D" else "2D"
            map.invalidate()
        }
        refreshCard={refresh()}
        map.reset();map.focusPlayer();refresh()
        val tick=object:Runnable{override fun run(){if(popup.isShowing||(embedded!=null&&frame.isAttachedToWindow)){refresh();frame.postDelayed(this,300L)}}}
        if(embedded!=null){
            frame.addOnAttachStateChangeListener(object:View.OnAttachStateChangeListener{
                override fun onViewAttachedToWindow(v:View){frame.removeCallbacks(tick);frame.post(tick)}
                override fun onViewDetachedFromWindow(v:View){frame.removeCallbacks(tick)}
            })
            embedded.addView(frame,LinearLayout.LayoutParams(-1,0,1f))
            return
        }
        popup.contentView=frame;popup.width=(viewport.width()-t.dp(12)).coerceAtLeast(t.dp(200));popup.height=(viewport.height()-t.dp(12)).coerceAtLeast(t.dp(180))
        popup.isFocusable=true;popup.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT));popup.elevation=t.dp(10).toFloat()
        popup.setOnDismissListener{frame.removeCallbacks(tick)}
        popup.showAtLocation(anchor,Gravity.CENTER,0,0);frame.post(tick)
    }
}
