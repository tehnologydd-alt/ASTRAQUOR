package com.astraquor.game.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import com.astraquor.game.model.PlayerStanding

/** Signed, center-zero diplomacy scale. */
internal class ReputationMeter(t:Theme,private val score:Int,private val color:Int):View(t.c){
    private val p=Paint(Paint.ANTI_ALIAS_FLAG)
    init{contentDescription="Репутация: "+score+" из 100"}
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        if(width<=0||height<=0)return
        val h=height.toFloat()
        val pad=h/2f
        val left=pad;val right=width-pad
        val center=width/2f
        val x=center+(right-center)*score.coerceIn(-100,100)/100f
        p.color=0xff263c49.toInt();c.drawRoundRect(left,h*.28f,right,h*.72f,h*.22f,h*.22f,p)
        p.color=color
        if(score!=0)c.drawRoundRect(minOf(x,center),h*.20f,maxOf(x,center),h*.80f,h*.21f,h*.21f,p)
        p.color=0xffa1adb6.toInt();c.drawRect(center-1f,h*.10f,center+1f,h*.90f,p)
        p.color=color;c.drawCircle(x,h*.5f,h*.40f,p)
    }
    companion object {
        fun color(standing:PlayerStanding)=when(standing){
            PlayerStanding.ENEMY->0xffff3c50.toInt()
            PlayerStanding.HOSTILE->0xffff656c.toInt()
            PlayerStanding.DISTRUST->0xffdf8587.toInt()
            PlayerStanding.NEUTRAL->0xffb7c1ca.toInt()
            PlayerStanding.FRIENDLY->0xff7bd4a8.toInt()
            PlayerStanding.TRUST->0xff49e0a0.toInt()
            PlayerStanding.ALLY->0xff25f0a0.toInt()
        }
    }
}
