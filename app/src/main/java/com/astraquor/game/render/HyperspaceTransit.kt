package com.astraquor.game.render

/** The departure stays in the origin. The destination is committed only
 * after the entrance has swallowed the ship. Residual plasma is nonblocking. */
internal class HyperspaceTransit{
    enum class Phase{CHARGE,ENTRY,TUNNEL,EXIT,DONE}
    var phase=Phase.CHARGE
        private set
    var seconds=0f
        private set
    var phaseSeconds=0f
        private set
    val departing get()=phase==Phase.CHARGE||phase==Phase.ENTRY
    val cinematic get()=departing||phase==Phase.TUNNEL
    val exit get()=if(phase==Phase.DONE)1f else if(phase==Phase.EXIT)(phaseSeconds/3.2f).coerceIn(0f,1f)else 0f
    val charge get()=if(phase==Phase.CHARGE)(phaseSeconds/1.8f).coerceIn(0f,1f)else 1f
    val entry get()=if(phase==Phase.ENTRY)(phaseSeconds/1.8f).coerceIn(0f,1f)else if(phase==Phase.CHARGE)0f else 1f
    val travel get()=entry*entry
    val flightSpeed get()=when(phase){
        Phase.CHARGE->(charge*110).toInt()
        Phase.ENTRY->(110+1490*entry*entry).toInt()
        Phase.TUNNEL->1600
        else->0
    }
    val cameraYaw:Float get(){
        if(phase!=Phase.TUNNEL)return 0f
        val f=(phaseSeconds/7.5f).coerceIn(0f,1f)
        val wave=kotlin.math.sin(f*kotlin.math.PI.toFloat())
        return 46f*wave*wave
    }
    val cameraElevation get()=14f+cameraYaw*.10f
    fun advance(dt:Float,ready:Boolean){
        val step=if(dt.isFinite())dt.coerceIn(0f,.1f)else 0f
        if(departing&&!ready)return
        seconds+=step;phaseSeconds+=step
        fun next(value:Phase){phase=value;phaseSeconds=0f}
        when(phase){
            Phase.CHARGE->if(phaseSeconds>=1.8f)next(Phase.ENTRY)
            Phase.ENTRY->if(phaseSeconds>=1.8f)next(Phase.TUNNEL)
            Phase.TUNNEL->if(phaseSeconds>=7.5f&&ready)next(Phase.EXIT)
            Phase.EXIT->if(phaseSeconds>=3.2f)next(Phase.DONE)
            Phase.DONE->Unit
        }
    }
}
