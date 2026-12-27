package com.astraquor.game.ui

import android.graphics.Canvas
import android.view.View

internal enum class SpecialModuleKind(val title:String){
    REPAIR("Ремонтный модуль"),EMP("Модуль ЭМИ"),EVASION("Модуль уклонения")
}
internal class SpecialModulePreview(t:Theme,kind:SpecialModuleKind):View(t.c){
    private val artwork=EquipmentArt.load(t,"special",kind)
    init{contentDescription=kind.title}
    override fun onDraw(canvas:Canvas){super.onDraw(canvas);EquipmentArt.draw(canvas,width,height,artwork)}
}
