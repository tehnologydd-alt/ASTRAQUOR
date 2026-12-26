package com.astraquor.game.model

/** NPC-only faction technology modifiers. Applied after hull-class scaling;
 * equipment inventory, delay, armor resistance and M7 stats are unchanged. */
data class FactionDefense(val shieldCapacity:Float,val shieldRecovery:Float,val armorCapacity:Float){
    companion object{
        fun forFaction(faction:Int)=when(faction){
            0->FactionDefense(1f,1f,1f) // Вектары: balanced protection
            1->FactionDefense(1.25f,1.25f,.80f) // Сираны: shield specialists
            2->FactionDefense(.80f,.85f,1.25f) // Таргоны: armored hulls
            3->FactionDefense(.95f,1.10f,.85f) // Элиоры: maneuvering fleet
            else->FactionDefense(1f,1f,1f)
        }
    }
}
