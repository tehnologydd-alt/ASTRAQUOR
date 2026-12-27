package com.astraquor.game.ui

import android.graphics.*
import android.view.View
import com.astraquor.game.model.CrewSkill

/** Compact symbolic badges: the shape identifies the skill family, the glyph identifies the skill. */
internal class CrewSkillIcon(private val t:Theme,private val skill:CrewSkill,private val active:Boolean):View(t.c){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val glyph=when(skill){
        CrewSkill.HULL->"⬡";CrewSkill.CREW->"★";CrewSkill.SHIELD->"◇";CrewSkill.RADAR->"◎";CrewSkill.SCAN_SPEED->"≋";CrewSkill.IDENTIFICATION->"?";CrewSkill.SCAN_RANGE->"⊕";CrewSkill.ANALYSIS->"∑"
        CrewSkill.FIGHTER_LAUNCH->"⇧";CrewSkill.FIGHTER_SHIELD->"◈";CrewSkill.FIGHTER_SPEED->"»";CrewSkill.FIGHTER_HULL->"▣";CrewSkill.FIGHTER_DAMAGE->"✦"
        CrewSkill.TURRET_TRACKING->"⊙";CrewSkill.RELOAD->"↻";CrewSkill.WEAPON_RANGE->"↔";CrewSkill.WEAPON_EFFICIENCY->"ϟ";CrewSkill.WEAPON_DAMAGE->"✹"
        CrewSkill.ARMOR_RESISTANCE->"▥";CrewSkill.REPAIR->"+";CrewSkill.SHIELD_RECOVERY->"⟳";CrewSkill.REACTOR_EFFICIENCY->""
        CrewSkill.RESEARCH->"✧";CrewSkill.RESOURCE_ANALYSIS->"▧";CrewSkill.ANOMALY_RESEARCH->"◉";CrewSkill.SCANNER_EFFICIENCY->"⌁";CrewSkill.TECHNOLOGY->"⚙"
        CrewSkill.ACCELERATION->"↑";CrewSkill.MANEUVER->"↶";CrewSkill.SPEED->"≫";CrewSkill.ENGINE_EFFICIENCY->"λ";CrewSkill.CRUISE->"➤"
        CrewSkill.REFINING->"▤";CrewSkill.MANUFACTURING->"▦";CrewSkill.MINING->"◆";CrewSkill.PRODUCTION_EFFICIENCY->"✓"
    }
    override fun onDraw(c:Canvas){
        val x=width/2f;val y=height/2f;val r=minOf(x,y)*.9f
        paint.color=if(active)0xff214a43.toInt() else 0xff1a2b39.toInt();paint.style=Paint.Style.FILL;c.drawCircle(x,y,r,paint)
        paint.color=if(active)0xff70e5a8.toInt() else t.gold;paint.strokeWidth=t.dp(1).toFloat();paint.style=Paint.Style.STROKE;c.drawCircle(x,y,r,paint)
        paint.style=Paint.Style.FILL;paint.textAlign=Paint.Align.CENTER;paint.typeface=Typeface.DEFAULT_BOLD;paint.textSize=r*1.26f
        if(skill==CrewSkill.REACTOR_EFFICIENCY){
            paint.style=Paint.Style.STROKE;paint.strokeWidth=r*.085f
            paint.strokeJoin=Paint.Join.ROUND;paint.strokeCap=Paint.Cap.ROUND
            for(offset in listOf(-.24f,.24f)){
                val cx=x+offset*r
                val bolt=Path().apply{
                    moveTo(cx+r*.14f,y-r*.55f);lineTo(cx-r*.25f,y+r*.02f)
                    lineTo(cx+r*.02f,y+r*.02f);lineTo(cx-r*.14f,y+r*.55f)
                    lineTo(cx+r*.25f,y-r*.06f);lineTo(cx-r*.02f,y-r*.06f);close()
                }
                c.drawPath(bolt,paint)
            }
            paint.strokeCap=Paint.Cap.BUTT;paint.strokeJoin=Paint.Join.MITER
        }else c.drawText(glyph,x,y-(paint.ascent()+paint.descent())/2,paint)
    }
}
