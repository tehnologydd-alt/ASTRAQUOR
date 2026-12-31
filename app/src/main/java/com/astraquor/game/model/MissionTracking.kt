package com.astraquor.game.model

/** Saved HUD selection; never changes mission acceptance or reward state. */
class MissionTracking {
    companion object {
        fun campaign(index:Int)="campaign:"+index
        fun faction(c:FactionContract)="faction:"+c.name
        fun dynamic(id:Long)="dynamic:"+id
        fun general(index:Int)="general:"+index
        val generalTitles=listOf("Пиратская активность","Исследование сектора","Добыча ресурсов")
        val generalTargets=listOf(1,1,500)
        private fun valid(key:String):Boolean {
            val value=key.substringAfter(':',"")
            return when(key.substringBefore(':')){
                "campaign"->value.toIntOrNull()?.let{it in 0..6}==true
                "faction"->FactionContract.values().any{it.name==value}
                "dynamic"->value.toLongOrNull()!=null
                "general"->value.toIntOrNull()?.let{it in generalTargets.indices}==true
                else->false
            }
        }
    }
    private val keys=linkedSetOf<String>()
    fun contains(key:String)=key in keys
    fun toggle(key:String,active:Set<String>):Boolean {
        if(keys.remove(key))return true
        if(!valid(key)||key !in active)return false
        return keys.add(key)
    }
    fun retain(active:Set<String>):Set<String>{
        keys.retainAll(active)
        return keys.toSet()
    }
    fun reset(){keys.clear()}
    fun encode()=keys.joinToString(",")
    fun restore(value:String?){
        keys.clear()
        value.orEmpty().split(',').filter{valid(it)}.forEach{keys.add(it)}
    }
}
