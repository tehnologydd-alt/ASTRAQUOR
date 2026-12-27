package com.astraquor.game.ui

import android.widget.LinearLayout
import com.astraquor.game.model.*

internal object DroneInfoUi{
    private val green=0xff70e5a8.toInt()
    private val red=0xffff777d.toInt()
    fun fill(t:Theme,s:GameState,root:LinearLayout,item:CargoItem,active:Boolean,enabled:Boolean){
        val block=s.droneLaunchBlock(item)
        val healthy=item==CargoItem.REPAIR_DRONE&&s.hp>=s.maxHull&&s.armor>=s.maxArmor
        val ready=enabled||healthy&&s.repairDrone.integrity.available>0&&s.warehouse[CargoItem.ARMOR_PANEL.ordinal]>0&&block=="Ремонт не требуется"
        root.addView(t.text(if(active)"● В РАБОТЕ" else if(ready)"● ГОТОВ К РАБОТЕ" else "● НЕ ГОТОВ",13f,if(ready)green else t.muted,true))
        fun line(label:String,value:String,color:Int=t.white){
            val row=t.row().apply{background=t.panel();setPadding(t.dp(4),t.dp(2),t.dp(4),t.dp(2))}
            row.addView(t.text(label,10.5f,t.muted),LinearLayout.LayoutParams(0,-2,1f))
            row.addView(t.text(value,11f,color,true).apply{maxLines=2},LinearLayout.LayoutParams(0,-2,1.2f))
            root.addView(row,LinearLayout.LayoutParams(-1,-2).apply{topMargin=t.dp(2)})
        }
        when(item){
            CargoItem.MINING_DRONE->{
                line("Исправны / в полёте","${s.mining.integrity.available} / ${s.mining.airborne}")
                line("Груз на дрон", "${MiningFleet.CAPACITY} т")
                line("Режим",s.mining.mode.label)
                val target=s.navigationContact
                if(target!=null)line("Месторождение",target.name+" · "+String.format(java.util.Locale.ROOT,"%.1f км",target.bearing(s.pose).distance/1000),green)
                else line("Месторождение","Не выбрано")
                line("Доставлено",s.mining.deliverySummary,green)
            }
            CargoItem.PROBE->{
                line("Исправны / в полёте","${s.scout.integrity.available} / ${s.scout.airborne}")
                val count=s.survey.known(s.sector).size;val total=s.survey.all(s.sector).size
                val signals=s.research.known(s.currentSystem).size
                val explored=s.survey.resolution(s.sector)>0&&count==total&&signals==s.currentSystem.researchSites.size
                line("Разведка системы",if(explored)"Система разведана" else "Требуется разведка",if(explored)green else t.gold)
                line("Месторождения","$count / $total")
                line("Аномальные сигнатуры",signals.toString())
                line("Энергия на аппарат","${ScoutDrone.COST} Э")
            }
            CargoItem.REPAIR_DRONE->{
                line("Исправны / в полёте","${s.repairDrone.integrity.available} / ${s.repairDrone.airborne}")
                line("Корпус","${s.hp} / ${s.maxHull}",if(s.hp>=s.maxHull)green else t.gold)
                line("Броня","${s.armor} / ${s.maxArmor}",if(s.armor>=s.maxArmor)green else t.gold)
                val count=s.warehouse[CargoItem.ARMOR_PANEL.ordinal]
                val row=t.row()
                row.addView(MaterialGlyph(t,CargoItem.ARMOR_PANEL),LinearLayout.LayoutParams(t.dp(30),t.dp(30)))
                row.addView(t.text("Бронепластины · $count шт.",11f,if(count>0)green else red,true),LinearLayout.LayoutParams(0,-2,1f))
                root.addView(row)
                line("За цикл","1 пластина · до ${RepairDrone.HULL_POINTS}/${RepairDrone.ARMOR_POINTS} ед.")
            }
            else->Unit
        }
        val message=if(active)when(item){CargoItem.MINING_DRONE->s.mining.status.substringBefore("\n");CargoItem.PROBE->s.scout.status;else->s.repairDrone.status}
            else block?:if(item==CargoItem.MINING_DRONE)"Дальний рейс: М7 остаётся на месте" else "Готов к заданию"
        root.addView(t.text(message,10.5f,if(ready)green else t.gold).apply{maxLines=2})
    }
}
