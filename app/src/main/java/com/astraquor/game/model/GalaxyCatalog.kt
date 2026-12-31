package com.astraquor.game.model

import kotlin.math.*
import kotlin.random.Random

enum class GalaxyOwner(val label:String,val colour:Int){
    TARGON("Таргоны",0xffffc873.toInt()), VEKTAR("Вектары",0xffff656c.toInt()),
    SIRAN("Сираны",0xff54dfff.toInt()), ELIOR("Элиоры",0xffb58cff.toInt()),
    NEUTRAL("Нейтральные",0xffa1a9b2.toInt()), PIRATE("Пираты",0xffe17e44.toInt());
    val hasSettledWorlds get()=this==TARGON||this==VEKTAR||this==SIRAN||this==ELIOR
}
enum class SystemType(val label:String){
    PLANETARY("Планетарная"), BINARY("Двойная звезда"), BELT("Астероидная"),
    RED_DWARF("Красный карлик"), BLUE_GIANT("Голубой гигант"), ANOMALOUS("Аномальная")
}
enum class CelestialKind(val texture:Int,val colour:Int,val label:String){
    VOLCANIC(0,0xffba6543.toInt(),"Вулканическая"),
    TERRESTRIAL(1,0xff58a8e5.toInt(),"Землеподобная"),
    GAS(2,0xffd9ad62.toInt(),"Газовый гигант"),
    ICE(3,0xff54dfff.toInt(),"Ледяная"),
    ROCK(4,0xffbfc6d0.toInt(),"Каменистая"),
    MOON(4,0xffced5da.toInt(),"Спутник"),
    STAR(5,0xffffb657.toInt(),"Звезда"),
    RED_STAR(5,0xffff6749.toInt(),"Красный карлик"),
    BLUE_STAR(5,0xffa3d8ff.toInt(),"Голубая звезда"),
    WHITE_STAR(5,0xfff1f4ff.toInt(),"Белая звезда");
    val stellar get()=texture==5
}
data class GalaxyBody(val body:AltairSystem.Body,val kind:CelestialKind,val rings:Boolean=false,val phase:Float=0f)
data class GalaxySystem(val id:Int,val name:String,val x:Double,val y:Double,val initialOwner:GalaxyOwner,
    val type:SystemType,val objects:List<GalaxyBody>,val stations:List<AltairSystem.Body> = emptyList(),
    val researchSites:List<ResearchSite> = emptyList()){
    fun stationKind(index:Int)=stations[index].station?.kind?:StationKind.values()[index]
    val stationFaction get()=initialOwner.fleetFaction
    val planets=objects.map{it.body}
    // Append discoveries after existing body IDs to preserve old bookmarks.
    val researchBodies=researchSites.map{it.body}
    val celestialBodies=planets+researchBodies
    val pirateBase=PirateBase.inSector(name)
    val bodies=(if(id==0)planets+stations+researchBodies else planets+researchBodies+stations)+listOfNotNull(pirateBase)
    val overviewRadius=if(id==0)AltairSystem.overviewRadius else 1.08*bodies.maxOf{it.centreDistance+it.radius*2.4}
}
data class GalaxyLink(val a:Int,val b:Int)

/** Immutable, deterministic layout. IDs are persistent; ownership belongs to the campaign.
 * Distances on the galaxy map are schematic. A direct link permits exactly one jump. */
object GalaxyCatalog{
    private val quotas=intArrayOf(28,23,18,13,12,6)
    private val centres=listOf(.18 to .22,.80 to .20,.18 to .81,.81 to .80,.51 to .50,.58 to .82)
    private val homeNames=listOf("Альтаир-7","Вега","Сириус","Орион","Персей","Корсар")
    private val oldOrder=listOf(0,2,1,3,4,5)
    private val prefixes=listOf("Аур","Вел","Кас","Нор","Лир","Тер","Эрид","Фер","Икс","Зен","Аст","Кел","Мар","Орт","Рин","Тал","Эн","Сар","Вор")
    private val suffixes=listOf("ион","ара","екс","ида","ум","ор")
    private val roman=listOf("I","II","III","IV","V","VI")
    val systems:List<GalaxySystem> by lazy{
        val random=Random(0x41535452)
        val points=List(100){i->
            ((i%10+.5+random.nextDouble(-.24,.24))/10.0) to
                ((i/10+.5+random.nextDouble(-.24,.24))/10.0)
        }
        fun distance(i:Int,o:Int):Double{val p=points[i];val c=centres[o];return hypot(p.first-c.first,p.second-c.second)}
        val owners=IntArray(100){-1};val left=quotas.copyOf()
        val homes=centres.indices.map{o->
            val i=points.indices.filter{owners[it]<0}.minByOrNull{distance(it,o)}!!
            owners[i]=o;left[o]--;i
        }
        repeat(94){
            var best=Double.POSITIVE_INFINITY;var bi=-1;var bo=-1
            for(i in points.indices)if(owners[i]<0)for(o in left.indices)if(left[o]>0){
                val d=distance(i,o)
                if(d<best){best=d;bi=i;bo=o}
            }
            owners[bi]=bo;left[bo]--
        }
        val order=oldOrder.map{homes[it]}+points.indices.filter{it !in homes}
        // Preserve the five original sector names and IDs on old saves.
        val types=(List(49){SystemType.PLANETARY}+List(15){SystemType.BINARY}+List(15){SystemType.BELT}+
            List(10){SystemType.RED_DWARF}+List(5){SystemType.BLUE_GIANT}+List(5){SystemType.ANOMALOUS}).shuffled(Random(0x10A57))
        val cosmic=CosmicRegions.distributionFor(listOf(SystemType.PLANETARY)+types)
        val base=order.mapIndexed{id,cell->
            val owner=GalaxyOwner.values()[owners[cell]]
            val name=if(id<6)homeNames[oldOrder[id]] else prefixes[(id-6)/suffixes.size]+suffixes[(id-6)%suffixes.size]
            val type=if(id==0)SystemType.PLANETARY else types[id-1]
            val p=points[cell]
            if(id==0){
                val kinds=listOf(CelestialKind.STAR,CelestialKind.VOLCANIC,CelestialKind.TERRESTRIAL,CelestialKind.MOON,CelestialKind.GAS,CelestialKind.ICE,CelestialKind.MOON)
                GalaxySystem(id,name,p.first,p.second,owner,type,AltairSystem.planets.mapIndexed{i,b->GalaxyBody(b,kinds[i],i==4,if(i==6)137f else 0f)},AltairSystem.stations)
            }else{
                val original=generate(id,name,type)
                val objects=when(cosmic[id]){
                    CosmicRegions.Kind.PULSAR,CosmicRegions.Kind.REMNANT->{
                        val pulsar=cosmic[id]==CosmicRegions.Kind.PULSAR
                        val primary=original.indexOfFirst{it.kind.stellar}
                        original.mapIndexed{i,obj->
                            if(i!=primary)obj else obj.copy(kind=CelestialKind.WHITE_STAR,
                                body=obj.body.copy(name=(if(pulsar)"Пульсар · " else "Звёздный остаток · ")+name,
                                    radius=if(pulsar)36_000.0 else 3_500.0))
                        }
                    }
                    else->if(type==SystemType.BINARY)pairStars(original).map{obj->
                        // Keep the pair positions and reduce only their angular footprint.
                        if(obj.kind.stellar)obj.copy(body=obj.body.copy(radius=obj.body.radius*.85)) else obj
                    } else original
                }
                GalaxySystem(id,name,p.first,p.second,owner,type,objects)
            }
        }
        // Exactly thirty distinct systems: five unusual systems and twenty-five
        // other systems chosen independently of faction ownership. Altair stays intact.
        val unusual=base.filter{it.type==SystemType.ANOMALOUS}
        val extras=base.filter{it.id!=0&&it.type!=SystemType.ANOMALOUS}.shuffled(Random(0x524553)).take(30-unusual.size)
        val chosen=(unusual+extras).shuffled(Random(0x414e4f4d))
        val kinds=chosen.mapIndexed{i,s->s.id to ResearchKind.values()[i%ResearchKind.values().size]}.toMap()
        val stationCounts=StationDistribution.counts(base)
        base.map{s->
            val discovered=kinds[s.id]?.let{s.copy(researchSites=listOf(ResearchSite.place(s,it)))}?:s
            // Append real stations without moving existing anomaly IDs or positions.
            when(s.name){
                VegaStations.SECTOR->discovered.copy(stations=VegaStations.bodies)
                SiriusStations.SECTOR->discovered.copy(stations=SiriusStations.bodies)
                OrionStations.SECTOR->discovered.copy(stations=OrionStations.bodies)
                else->if(s.id!=0&&s.id in stationCounts)discovered.copy(stations=StationDistribution.place(discovered,stationCounts.getValue(s.id))) else discovered
            }
        }
    }
    /** Two distinct stars in a compact, stable pair. No planet or body ID moves.
     * Keep the barycentre near the previous primary position and check clearances
     * against the already generated planets, moons and rings. */
    private fun pairStars(objects:List<GalaxyBody>):List<GalaxyBody>{
        val stars=objects.withIndex().filter{it.value.kind.stellar}
        if(stars.size!=2)return objects
        val first=stars[0];val second=stars[1];val a=first.value.body;val b=second.value.body
        val angle=atan2(b.z-a.z,b.x-a.x)
        val separation=(a.radius+b.radius)*1.95
        val massA=a.radius.pow(1.4);val massB=b.radius.pow(1.4)
        val fraction=massB/(massA+massB)
        fun safe(s:AltairSystem.Body)=s.centreDistance-s.radius>150_000.0&&objects.none{other->
            if(other.kind.stellar)false else {
                val q=other.body
                sqrt((q.x-s.x).pow(2)+(q.y-s.y).pow(2)+(q.z-s.z).pow(2))<=s.radius+q.radius*(if(other.rings)2.5 else 1.0)+20_000.0
            }
        }
        for(i in 0 until 24){
            val theta=angle+i*PI/12.0
            val x=cos(theta)*separation;val z=sin(theta)*separation
            val aa=a.copy(x=a.x-x*fraction,z=a.z-z*fraction)
            val bb=b.copy(x=a.x+x*(1.0-fraction),y=a.y,z=a.z+z*(1.0-fraction))
            if(safe(aa)&&safe(bb))return objects.mapIndexed{index,obj->
                when(index){first.index->obj.copy(body=aa);second.index->obj.copy(body=bb);else->obj}
            }
        }
        return objects
    }
    private fun generate(id:Int,name:String,type:SystemType):List<GalaxyBody>{
        val r=Random(0x150000+id*7919)
        val list=mutableListOf<GalaxyBody>()
        fun place(label:String,kind:CelestialKind,radius:Double,range:Double,ring:Boolean=false){
            // Reserve the local mining/spawn area and leave independent clearance between bodies.
            var angle=r.nextDouble(0.0,2*PI);var dist=range
            var b:AltairSystem.Body
            while(true){
                val y=r.nextDouble(-.24,.24)*dist
                b=AltairSystem.Body(label,cos(angle)*dist,y,sin(angle)*dist,radius)
                if(list.all{other->
                    val q=other.body
                    val d=sqrt((q.x-b.x).pow(2)+(q.y-b.y).pow(2)+(q.z-b.z).pow(2))
                    d>q.radius*(if(other.rings)2.5 else 1.0)+radius*(if(ring)2.5 else 1.0)+20_000.0
                })break
                angle+=.73;dist+=45_000.0
            }
            list.add(GalaxyBody(b,kind,ring,r.nextFloat()*360f))
        }
        val star=when(type){
            SystemType.RED_DWARF->CelestialKind.RED_STAR
            SystemType.BLUE_GIANT->CelestialKind.BLUE_STAR
            SystemType.ANOMALOUS->CelestialKind.WHITE_STAR
            else->if(id%3==0)CelestialKind.WHITE_STAR else CelestialKind.STAR
        }
        place(if(type==SystemType.BINARY)"$name A" else name,star,
            when(type){SystemType.RED_DWARF->r.nextDouble(55_000.0,95_000.0);SystemType.BLUE_GIANT->r.nextDouble(200_000.0,320_000.0);else->r.nextDouble(110_000.0,170_000.0)},1_900_000.0)
        if(type==SystemType.BINARY)place("$name B",if(id%2==0)CelestialKind.RED_STAR else CelestialKind.BLUE_STAR,r.nextDouble(80_000.0,150_000.0),2_050_000.0)
        val count=when(type){SystemType.BELT->r.nextInt(2,5);SystemType.RED_DWARF->r.nextInt(3,5);else->r.nextInt(3,7)}
        for(i in 0 until count){
            val kind=when{
                i==0&&id%3==0->CelestialKind.VOLCANIC
                i==1&&id%4!=0->CelestialKind.TERRESTRIAL
                i==count-1&&id%2==0->CelestialKind.ICE
                else->listOf(CelestialKind.ROCK,CelestialKind.ICE,CelestialKind.GAS,CelestialKind.VOLCANIC,CelestialKind.TERRESTRIAL)[r.nextInt(5)]
            }
            val radius=if(kind==CelestialKind.GAS)r.nextDouble(62_000.0,108_000.0) else r.nextDouble(13_000.0,48_000.0)
            val ring=kind==CelestialKind.GAS&&r.nextBoolean()
            val parent="$name ${roman[i]}"
            place(parent,kind,radius,400_000.0+i*220_000.0+r.nextDouble(-50_000.0,50_000.0),ring)
            if((i==1||i==count-1)&&r.nextBoolean()){
                val planet=list.last().body
                val mr=r.nextDouble(5_000.0,11_000.0)
                val offset=planet.radius*(if(ring)2.8 else 1.5)+mr+25_000.0
                var a=r.nextDouble(0.0,2*PI);var moon:AltairSystem.Body
                var d=offset
                while(true){
                    moon=AltairSystem.Body("Спутник ${roman[i]}",planet.x+cos(a)*d,planet.y+12_000.0,planet.z+sin(a)*d,mr)
                    if(moon.centreDistance>80_000.0&&list.all{q->sqrt((moon.x-q.body.x).pow(2)+(moon.y-q.body.y).pow(2)+(moon.z-q.body.z).pow(2))>q.body.radius*(if(q.rings)2.5 else 1.0)+mr+10_000.0})break
                    a+=.8;d+=12_000.0
                }
                list.add(GalaxyBody(moon,CelestialKind.MOON,phase=r.nextFloat()*360f))
            }
        }
        return list
    }
    private val byName by lazy{systems.associateBy{it.name}}
    fun get(name:String)=byName[name]?:systems.first()
    fun find(name:String)=byName[name]
    private fun distance(a:Int,b:Int):Double{val x=systems[a];val y=systems[b];return hypot(x.x-y.x,x.y-y.y)}
    val links:List<GalaxyLink> by lazy{
        val set=linkedSetOf<GalaxyLink>()
        fun add(a:Int,b:Int){if(a!=b)set.add(GalaxyLink(minOf(a,b),maxOf(a,b)))}
        // Minimum spanning tree guarantees a route between every pair.
        val connected=mutableSetOf(0)
        while(connected.size<systems.size){
            var best=Double.POSITIVE_INFINITY;var a=0;var b=0
            for(i in connected)for(j in systems.indices)if(j !in connected&&distance(i,j)<best){best=distance(i,j);a=i;b=j}
            add(a,b);connected.add(b)
        }
        for(i in systems.indices)systems.indices.filter{it!=i}.sortedBy{distance(i,it)}.take(3).forEach{add(i,it)}
        set.toList()
    }
    private val neighbours by lazy{
        systems.indices.associateWith{id->links.mapNotNull{if(it.a==id)it.b else if(it.b==id)it.a else null}.sorted()}
    }
    fun neighbours(name:String):List<GalaxySystem> = find(name)?.let{neighbours[it.id].orEmpty().map{n->systems[n]}}?:emptyList()
    fun canJump(from:String,to:String)=from!=to&&neighbours(from).any{it.name==to}
    /** Number of ordinary adjacent-system transitions bypassed by a direct
     * jump. The map's schematic geometric distances are not flight units. */
    fun jumpDistance(from:String,to:String):Int{
        val path=route(from,to)
        return if(path.isEmpty())-1 else path.size-1
    }
    fun reachable(from:String,maxHops:Int):List<GalaxySystem>{
        val origin=find(from)?.id?:return emptyList()
        if(maxHops<=0)return emptyList()
        val depths=IntArray(systems.size){-1};depths[origin]=0
        val queue=java.util.ArrayDeque<Int>();queue.add(origin)
        while(queue.isNotEmpty()){
            val id=queue.removeFirst()
            if(depths[id]>=maxHops)continue
            for(next in neighbours[id].orEmpty())if(depths[next]<0){
                depths[next]=depths[id]+1;queue.add(next)
            }
        }
        return systems.filter{depths[it.id] in 1..maxHops}
    }
    fun route(from:String,to:String):List<GalaxySystem>{
        val a=find(from)?.id?:return emptyList();val b=find(to)?.id?:return emptyList()
        val previous=IntArray(systems.size){-1};previous[a]=a
        val queue=java.util.ArrayDeque<Int>();queue.add(a)
        while(queue.isNotEmpty()&&previous[b]<0){
            val id=queue.removeFirst()
            for(next in neighbours[id].orEmpty())if(previous[next]<0){previous[next]=id;queue.add(next)}
        }
        if(previous[b]<0)return emptyList()
        val result=mutableListOf(b);var n=b
        while(n!=a){n=previous[n];result.add(n)}
        return result.asReversed().map{systems[it]}
    }
}
class GalaxyOwnership{
    private val changes=mutableMapOf<Int,GalaxyOwner>()
    fun owner(name:String):GalaxyOwner {val system=GalaxyCatalog.get(name);return changes[system.id]?:system.initialOwner}
    fun set(id:Int,owner:GalaxyOwner):Boolean{
        val system=GalaxyCatalog.systems.getOrNull(id)?:return false
        if(owner==system.initialOwner)changes.remove(id) else changes[id]=owner
        return true
    }
    fun reset(){changes.clear()}
    fun encode()=changes.entries.sortedBy{it.key}.joinToString(";"){"${it.key}:${it.value.name}"}
    fun restore(value:String){reset();value.split(';').forEach{line->
        val p=line.split(':');if(p.size==2){val id=p[0].toIntOrNull();val owner=GalaxyOwner.values().firstOrNull{it.name==p[1]};if(id!=null&&owner!=null)set(id,owner)}
    }}
}
