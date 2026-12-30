package com.astraquor.game.render

/** Flight is at least 7.5 s, plus the reveal. Slow loading extends the tunnel
 * instead of exposing the unprepared destination or unlocking flight early. */
internal class HyperspaceTransit{
    enum class Phase{TUNNEL,EXIT,DONE}
    var phase=Phase.TUNNEL
        private set
    var seconds=0f
        private set
    var exit=0f
        private set
    val cinematic get()=phase!=Phase.DONE
    val cameraYaw:Float get(){
        if(phase!=Phase.TUNNEL)return 12f
        val f=(seconds/7.5f).coerceIn(0f,1f)
        val wave=kotlin.math.sin(f*kotlin.math.PI.toFloat())
        return 12f+46f*wave*wave
    }
    val cameraElevation get()=14f+cameraYaw*.10f
    fun advance(dt:Float,ready:Boolean){
        val step=if(dt.isFinite())dt.coerceIn(0f,.1f)else 0f
        seconds+=step
        when(phase){
            Phase.TUNNEL->if(seconds>=7.5f&&ready)phase=Phase.EXIT
            Phase.EXIT->{exit=(exit+step/3.2f).coerceAtMost(1f);if(exit>=1f)phase=Phase.DONE}
            Phase.DONE->Unit
        }
    }
}
