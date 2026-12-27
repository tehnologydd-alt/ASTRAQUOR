package com.astraquor.game.ui

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Window
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import com.astraquor.game.model.*

/** Compact ship-themed material ledger shared by production and modernization. */
internal object MaterialRequirementsUi {
    val green=0xff70e5a8.toInt()
    private val red=0xffff777d.toInt()
    private val gray=0xff53616c.toInt()
    private fun space(t:Theme,margin:Int=3)=LinearLayout.LayoutParams(-1,-2).apply{topMargin=t.dp(margin)}
    internal fun open(t:Theme,root:LinearLayout,dialog:Dialog){
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(root)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.show()
        val dm=t.c.resources.displayMetrics
        dialog.window?.setLayout(minOf(t.dp(485),(dm.widthPixels*.76f).toInt()),-2)
    }
    internal fun root(t:Theme)=t.column().apply{
        background=menuSurface(t,root=true)
        setPadding(t.dp(10),t.dp(8),t.dp(10),t.dp(8))
    }
    internal fun ledger(t:Theme,needs:List<M7Workshop.MaterialAvailability>):LinearLayout{
        val list=t.column()
        val header=t.row()
        header.addView(t.text("КОМПОНЕНТ",9f,t.muted,true),LinearLayout.LayoutParams(0,-2,1.5f))
        header.addView(t.text("СВОБ. / НУЖНО",9f,t.muted,true),LinearLayout.LayoutParams(0,-2,.82f))
        header.addView(t.text("СТАТУС",9f,t.muted,true),LinearLayout.LayoutParams(0,-2,.9f))
        list.addView(header)
        needs.sortedByDescending{it.missing>0}.forEach{r->
            val ok=r.missing==0L
            val color=if(ok)green else red
            val row=t.row().apply{background=t.panel(0xff142432.toInt(),if(ok)0xff315548.toInt() else 0xff77454a.toInt());setPadding(t.dp(3),t.dp(2),t.dp(3),t.dp(2))}
            val name=t.row()
            name.addView(MaterialGlyph(t,r.item),LinearLayout.LayoutParams(t.dp(34),t.dp(34)))
            name.addView(t.text(r.item.label,10.5f,t.white,true).apply{maxLines=2},LinearLayout.LayoutParams(0,-2,1f))
            row.addView(name,LinearLayout.LayoutParams(0,-2,1.5f))
            val count=t.column()
            count.addView(t.text("${r.available} / ${r.required} ${r.item.unit}",10.5f,t.white,true))
            if(r.reserved>0)count.addView(t.text("Резерв: ${r.reserved}",8.5f,t.muted))
            row.addView(count,LinearLayout.LayoutParams(0,-2,.82f))
            row.addView(t.text(if(ok)"✓ Готово" else "−${r.missing} ${r.item.unit}",11f,color,true),LinearLayout.LayoutParams(0,-2,.9f))
            list.addView(row,space(t,2))
        }
        return list
    }
    internal fun addLedger(t:Theme,root:LinearLayout,needs:List<M7Workshop.MaterialAvailability>){
        val list=ledger(t,needs)
        // Most recipes fit in two rows. Only unusually long recipes scroll.
        val sc=ScrollView(t.c).apply{isFillViewport=false;addView(list)}
        val maxRows=if(t.shortScreen)2 else 3
        root.addView(sc,LinearLayout.LayoutParams(-1,if(needs.size>maxRows)t.dp(18+maxRows*43) else -2).apply{topMargin=t.dp(4)})
    }
    fun show(theme:Theme,item:CargoItem,subtitle:String,detail:String,needs:List<M7Workshop.MaterialAvailability>){
        val t=theme.forMenu();val dialog=Dialog(t.c);val root=root(t)
        val title=t.row()
        title.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(t.dp(50),t.dp(50)))
        val labels=t.column()
        labels.addView(t.text(item.label,16f,t.white,true))
        labels.addView(t.text(subtitle,10f,t.gold,true))
        title.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
        root.addView(title)
        val missing=needs.count{it.missing>0}
        root.addView(t.text(if(missing>0)"Не хватает компонентов: "+missing else detail,11f,if(missing>0)red else green,true),space(t))
        addLedger(t,root,needs)
        root.addView(t.goldButton("Закрыть"){dialog.dismiss()},LinearLayout.LayoutParams(-1,t.compactHeight(34,30)).apply{topMargin=t.dp(7)})
        open(t,root,dialog)
    }
    fun style(t:Theme,button:Button,ready:Boolean,inspect:Boolean=false){
        button.background=t.panel(if(ready)0xff163529.toInt() else 0xff18212a.toInt(),if(ready)green else gray)
        button.setTextColor(if(ready)green else t.muted)
        button.isEnabled=ready||inspect
    }
    fun upgradeButton(t:Theme,s:GameState,index:Int,done:()->Unit):Button{
        val ready=s.canUpgradeModule(index,false)||s.canUpgradeModule(index,true)
        return t.button("Улучшить · ${s.upgrades[index].coerceIn(0,10)}/10"){showUpgrade(t,s,index,done)}.apply{
            textSize=10f
            style(t,this,ready,true)
        }
    }
    fun showUpgrade(theme:Theme,s:GameState,index:Int,done:()->Unit){
        val t=theme.forMenu();val dialog=Dialog(t.c);val root=root(t)
        val name=when(index){0->"Турельная система";1->"Ракетная система";else->Catalog.modules[index]}
        root.addView(t.text(name,16f,t.white,true))
        val level=s.upgrades[index].coerceIn(0,10)
        val effect=when(index){0,1->"Урон +3% за уровень";2->"Прочность +5%";3->"Регенерация +10%";4->"Выработка +10%";5->"Манёвренность";6->"Снижение расхода";else->"Уровень модуля"}
        root.addView(t.text(if(level<10)"Уровень $level → ${level+1} · $effect" else "Уровень 10/10 · $effect",11f,t.gold,true))
        val block=s.upgradeBlock(index)
        if(block!=null)root.addView(t.text(block,10.5f,t.muted,true),space(t))
        root.addView(t.text("СОБСТВЕННЫЕ КОМПЛЕКТУЮЩИЕ",10f,t.gold,true),space(t))
        val needs=s.upgradeMaterials(index)
        addLedger(t,root,needs)
        val credit=s.canUpgradeModule(index,false);val material=s.canUpgradeModule(index,true)
        val row=t.row()
        fun choice(label:String,ready:Boolean,useMaterials:Boolean){
            val b=t.button(label){
                if(s.upgradeModule(index,useMaterials)){dialog.dismiss();done()}
                else{dialog.dismiss();showUpgrade(t,s,index,done)}
            }
            style(t,b,ready);b.textSize=10.5f
            row.addView(b,LinearLayout.LayoutParams(0,t.compactHeight(39,33),1f).apply{setMargins(t.dp(2),0,t.dp(2),0)})
        }
        choice(if(credit)"За 500 кр. · доступно" else "За 500 кр. · недоступно",credit,false)
        choice(if(material)"За материалы · доступно" else "За материалы · недоступно",material,true)
        root.addView(row,space(t,5))
        root.addView(tabletButton(t,"Закрыть"){dialog.dismiss()},LinearLayout.LayoutParams(-1,t.compactHeight(30,27)).apply{topMargin=t.dp(4)})
        open(t,root,dialog)
    }
}
