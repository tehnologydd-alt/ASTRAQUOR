package com.astraquor.game.ui

import android.graphics.*
import android.view.View

/** Catalog-only illustration. No new exterior ship mesh or propulsion type. */
internal class HorizonEnginePreview(private val t:Theme):View(t.c){
    private val art=EquipmentArt.load(t,"engine_horizon")
    private val fallback=HorizonBlueprintView(t,(1..com.astraquor.game.model.HomeCampaign.REQUIRED).toSet())
    init{contentDescription="Дальний прыжковый двигатель Горизонт"}
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        if(!EquipmentArt.draw(c,width,height,art)&&width>0&&height>0){
            fallback.layout(0,0,width,height);fallback.draw(c)
        }
    }
}
