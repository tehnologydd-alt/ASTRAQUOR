package com.astraquor.game.ui

import kotlin.math.min
import kotlin.math.roundToInt

/** Landscape HUD sizing in dp. Tall corner controls are overlays; only the
 * compact bottom bar is reserved from the central view/touch area. */
data class FlightHudLayout(
    val screenWidth:Int,
    val screenHeight:Int,
    val stickSize:Int,
    val throttleHeight:Int,
    val throttleWidth:Int,
    val instrumentWidth:Int,
    val instrumentHeight:Int,
    val combatButtonHeight:Int,
    val drawerReserve:Int
){
    val edge=7
    // Stay outside the 27dp left bookmarks even when the joystick is large.
    val stickLeft=28
    val stickGap=4
    val instrumentLeftGap=4
    val instrumentRightGap=3
    val leftReserve get()=stickLeft-edge+stickSize+stickGap
    val rightReserve get()=instrumentLeftGap+instrumentWidth+instrumentRightGap+throttleWidth
    val combatRegionLeft get()=edge+leftReserve
    val combatRegionWidth get()=(screenWidth-edge*2-leftReserve-rightReserve).coerceAtLeast(1)
    // A compact tray, centred in the remaining region instead of stretched to fill it.
    // On narrow devices allow the full available width so seven buttons stay readable.
    val combatWidth get()=min(combatRegionWidth,maxOf(340,(screenWidth*.43f).roundToInt()))
    val combatLeft get()=combatRegionLeft+(combatRegionWidth-combatWidth)/2
    val miningWidth get()=min((screenWidth*.57f).toInt(),combatWidth)
    val miningLeft get()=combatLeft+(combatWidth-miningWidth)/2
    companion object{
        fun fit(width:Int,height:Int):FlightHudLayout{
            val stick=min((height*.39f).roundToInt().coerceIn(96,190),(width*.21f).roundToInt()).coerceAtLeast(72)
            val throttle=(height*.455f).roundToInt().coerceIn(132,236)
            return FlightHudLayout(width,height,stick,throttle,
                (width*.082f).toInt().coerceIn(52,68),
                (width*.125f).toInt().coerceIn(84,106),
                if(height<420)55 else 62,
                if(height<420)31 else 36,
                (height*.27f).toInt().coerceIn(94,132))
        }
    }
}
