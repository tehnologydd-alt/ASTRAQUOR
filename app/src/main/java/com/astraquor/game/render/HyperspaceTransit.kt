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
    fun advance(dt:Float,ready:Boolean){
        val step=if(dt.isFinite())dt.coerceIn(0f,.1f)else 0f
        seconds+=step
        when(phase){
            Phase.TUNNEL->if(seconds>=7.5f&&ready)phase=Phase.EXIT
            Phase.EXIT->{exit=(exit+step/1.8f).coerceAtMost(1f);if(exit>=1f)phase=Phase.DONE}
            Phase.DONE->Unit
        }
    }
}
