package com.astraquor.game.model

/** One transient decoding session. Only the persistent research ledger awards
 * crystals. Unfinished scans are intentionally not restored after loading. */
class RelicDecoder {
    var target:ResearchSite?=null
        private set
    private var elapsed=0f
    val active get()=target!=null
    val progress get()=(elapsed/DURATION).coerceIn(0f,1f)
    val percent get()=(progress*100).toInt().coerceIn(0,100)
    val phase get()=when{
        progress<.25f->"СИНХРОНИЗАЦИЯ СИГНАЛА"
        progress<.75f->"РАСШИФРОВКА АРХИВА"
        else->"ПРОВЕРКА КООРДИНАТ"
    }
    fun start(site:ResearchSite):Boolean{
        if(active||site.kind!=ResearchKind.RELIC)return false
        target=site;elapsed=0f;return true
    }
    fun advance(seconds:Float):Boolean{
        if(!active)return false
        elapsed+=(seconds.takeIf{it.isFinite()}?.coerceIn(0f,.1f)?:0f)
        return elapsed>=DURATION
    }
    fun reset(){target=null;elapsed=0f}
    companion object{const val DURATION=12f}

    /** Immutable render snapshot shared across the Android and GL threads. */
    data class Visual(val systemId:Int,val progress:Float,val decoding:Boolean,val recovered:Boolean,val defense:RelicDefense.Visual?=null)
}
