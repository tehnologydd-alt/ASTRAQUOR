package com.astraquor.game.render

/** Isolated inspection and visual trial. Never touches campaign state. */
class DeckGallery {
    enum class Craft(val label:String,val ready:Boolean,val radius:Float){
        MINER("Добывающий дрон",true,DroneGeometry.mining.radius),
        SCOUT("Дрон-разведчик",true,DroneGeometry.scout.radius),
        LIGHT("Лёгкий истребитель",true,FighterGeometry.light.radius),
        HEAVY("Тяжёлый истребитель",true,FighterGeometry.heavy.radius),
        REPAIR("Ремонтный дрон",true,DroneGeometry.repair.radius)
    }
    data class Frame(val craft:Craft,val yaw:Float,val pitch:Float,val zoom:Float,val testing:Boolean,val paused:Boolean,val seconds:Float)
    private var active=false
    private var craft=Craft.SCOUT
    private var yaw=-.75f
    private var pitch=.45f
    private var zoom=1f
    private var testing=false
    private var paused=false
    private var seconds=0f
    @Synchronized fun start(){active=true;reset()}
    @Synchronized fun stop(){active=false;testing=false}
    @Synchronized fun select(value:Craft){craft=value;reset()}
    @Synchronized fun reset(){yaw=-.75f;pitch=.45f;zoom=1f;testing=false;paused=false;seconds=0f}
    @Synchronized fun rotate(dx:Float,dy:Float){if(!testing){yaw=(yaw+dx)%(2f*kotlin.math.PI.toFloat());pitch=(pitch+dy).coerceIn(-1.48f,1.48f)}}
    @Synchronized fun zoomBy(factor:Float){if(factor.isFinite()&&factor>0f)zoom=(zoom*factor).coerceIn(.65f,1.65f)}
    @Synchronized fun toggleTest(){if(craft.ready){testing=!testing;paused=false;seconds=0f}}
    @Synchronized fun togglePause(){if(testing){if(seconds>=FleetTrialPath.DURATION){seconds=0f;paused=false}else paused=!paused}}
    @Synchronized fun snapshot():Frame?=if(active)Frame(craft,yaw,pitch,zoom,testing,paused,seconds) else null
    @Synchronized fun advance(dt:Float):Frame?{
        if(active&&testing&&!paused)seconds=(seconds+dt.coerceIn(0f,.1f)).coerceAtMost(FleetTrialPath.DURATION)
        return snapshot()
    }
}
