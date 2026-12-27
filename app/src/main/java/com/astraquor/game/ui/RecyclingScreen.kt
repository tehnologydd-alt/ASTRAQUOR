package com.astraquor.game.ui

import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import com.astraquor.game.model.*

/** Compact landscape recycling workspace; only stock and output lists scroll.
 * The quantity controls and confirmation remain accessible. */
internal class RecyclingScreen(private val t:Theme,private val s:GameState,private val body:LinearLayout,
    initial:M7Recycling.Key?,private val onChanged:()->Unit){
    private var selected=initial
    private var category=when(initial?.source){M7Recycling.Source.PACKED->0;M7Recycling.Source.AMMO->2;null->0;else->1}
    private var quantity=initial?.let{key->M7Recycling.entries(s).firstOrNull{it.key==key}?.let{e->(1..minOf(e.available,M7Recycling.MAX_BATCH)).firstOrNull{M7Recycling.outputs(e,it).isNotEmpty()}}}?:1
    private var confirming=false
    private var listOffset=0
    private var message=""
    private var lastSuccess=false
    private val green=0xff70e5a8.toInt()
    private val red=0xffff777d.toInt()
    private fun panel()=t.column().apply{background=menuSurface(t);setPadding(t.dp(5),t.dp(4),t.dp(5),t.dp(4))}
    private fun full(height:Int)=LinearLayout.LayoutParams(-1,height).apply{topMargin=t.dp(2)}
    private fun weighted(weight:Float=1f,height:Int=-1)=LinearLayout.LayoutParams(0,height,weight).apply{setMargins(t.dp(1),0,t.dp(1),0)}
    private fun group(e:M7Recycling.Entry)=when(e.key.source){M7Recycling.Source.PACKED->0;M7Recycling.Source.AMMO->2;else->1}
    private fun suggested(e:M7Recycling.Entry):Int=(1..minOf(e.available,M7Recycling.MAX_BATCH)).firstOrNull{M7Recycling.outputs(e,it).isNotEmpty()}?:1
    fun render(){
        body.removeAllViews()
        val all=M7Recycling.entries(s)
        val filter=t.row()
        val names=listOf("Изделия и детали","Снятое оборудование","Боезапас")
        names.forEachIndexed{i,name->
            filter.addView(tabletButton(t,name+" · "+all.count{group(it)==i},i==category){
                category=i;selected=null;quantity=1;confirming=false;listOffset=0;message="";render()
            },weighted(1f,t.compactHeight(30,25)))
        }
        body.addView(filter)
        val entries=all.filter{group(it)==category}
        val entry=entries.firstOrNull{it.key==selected}?:entries.firstOrNull()
        if(entry?.key!=selected){selected=entry?.key;quantity=entry?.let(::suggested)?:1;confirming=false}
        val split=t.row()
        val left=panel()
        left.addView(t.text("ДОСТУПНЫЕ ЗАПАСЫ",11f,t.gold,true))
        val list=t.column()
        val scroll=ScrollView(t.c).apply{addView(list)}
        entries.forEach{e->
            val row=t.row().apply{background=menuSurface(t,e.key==selected);setPadding(t.dp(2),0,t.dp(3),0)}
            row.addView(MaterialGlyph(t,e.icon),LinearLayout.LayoutParams(t.dp(36),t.dp(36)))
            val labels=t.column()
            labels.addView(t.text(e.label,11f,t.white,true).apply{maxLines=2})
            labels.addView(t.text("Свободно: "+e.available+" / "+e.total+" шт.",9.5f,if(e.available>0)green else t.muted))
            row.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
            row.setOnClickListener{listOffset=scroll.scrollY;selected=e.key;quantity=suggested(e);confirming=false;message="";render()}
            list.addView(row,full(t.compactHeight(44,38)))
        }
        if(entries.isEmpty())list.addView(t.text("Нет изделий в этой категории",11f,t.muted))
        left.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        scroll.post{scroll.scrollTo(0,listOffset)}
        split.addView(left,weighted(.9f))
        val right=panel()
        if(entry==null){
            right.addView(t.text("Переработка М7",15f,t.white,true))
            right.addView(t.text(if(message.isNotEmpty())message else "Снимите ненужное оборудование или выберите запас готовых изделий.",11f,if(message.isNotEmpty()&&lastSuccess)green else t.muted))
        }else{
            val max=minOf(entry.available,M7Recycling.MAX_BATCH)
            quantity=quantity.coerceIn(1,max.coerceAtLeast(1))
            val p=M7Recycling.preview(s,entry.key,quantity)
            val header=t.row()
            val art:View=when(entry.key.source){
                M7Recycling.Source.ARMOR->ArmorPlatePreview(t,ArmorPlate.values()[entry.key.index])
                M7Recycling.Source.SHIELD->ShieldGeneratorPreview(t,ShieldGenerator.values()[entry.key.index])
                M7Recycling.Source.ENGINE->EnginePreview(t,EngineType.values()[entry.key.index])
                M7Recycling.Source.REACTOR->ReactorPreview(t,ReactorType.values()[entry.key.index])
                M7Recycling.Source.SCANNER->ScannerPreview(t,ScannerType.values()[entry.key.index])
                M7Recycling.Source.TURRET->ShipPreview(t,0,4,com.astraquor.game.render.ArkonM7.weaponPreview(TurretType.values()[entry.key.index]),staticImage=true)
                else->MaterialGlyph(t,entry.icon)
            }
            header.addView(art,LinearLayout.LayoutParams(t.dp(60),t.dp(40)))
            val titles=t.column()
            titles.addView(t.text(entry.label,14f,t.white,true).apply{maxLines=2})
            titles.addView(t.text("Свободно "+entry.available+" шт. · резерв "+(entry.total-entry.available),10f,t.muted))
            header.addView(titles,LinearLayout.LayoutParams(0,-2,1f))
            right.addView(header)
            val qty=t.row()
            fun change(n:Int){listOffset=scroll.scrollY;quantity=n.coerceIn(1,max.coerceAtLeast(1));confirming=false;message="";render()}
            qty.addView(tabletButton(t,"−"){change(quantity-1)}.apply{isEnabled=quantity>1},weighted(.55f,t.compactHeight(30,25)))
            qty.addView(t.text(quantity.toString()+" шт.",14f,t.white,true).apply{gravity=android.view.Gravity.CENTER},weighted(1f,t.compactHeight(30,25)))
            qty.addView(tabletButton(t,"+"){change(quantity+1)}.apply{isEnabled=quantity<max},weighted(.55f,t.compactHeight(30,25)))
            qty.addView(tabletButton(t,"+10"){change(quantity+10)}.apply{isEnabled=quantity<max},weighted(.7f,t.compactHeight(30,25)))
            if(max>100)qty.addView(tabletButton(t,"+100"){change(quantity+100)}.apply{isEnabled=quantity<max},weighted(.8f,t.compactHeight(30,25)))
            qty.addView(tabletButton(t,"Макс."){change(max)}.apply{isEnabled=quantity<max},weighted(.9f,t.compactHeight(30,25)))
            right.addView(qty)
            right.addView(t.text("ВОЗВРАТ НА СКЛАД",11f,t.gold,true))
            val output=t.column()
            p?.outputs?.entries?.chunked(2)?.forEach{items->
                val row=t.row()
                items.forEach{(item,n)->
                    val tile=t.row().apply{background=menuSurface(t);setPadding(t.dp(2),0,t.dp(2),0)}
                    tile.addView(MaterialGlyph(t,item),LinearLayout.LayoutParams(t.dp(32),t.dp(32)))
                    val labels=t.column()
                    labels.addView(t.text(item.label,10f,t.white).apply{maxLines=2})
                    labels.addView(t.text("+$n "+item.unit,11f,green,true))
                    tile.addView(labels,LinearLayout.LayoutParams(0,-2,1f))
                    row.addView(tile,weighted(1f,t.compactHeight(38,34)))
                }
                if(items.size==1)row.addView(View(t.c),weighted(1f,t.compactHeight(38,34)))
                output.addView(row,full(-2))
            }
            if(p?.outputs.isNullOrEmpty())output.addView(t.text("Нет целых компонентов для возврата",10f,t.muted))
            right.addView(ScrollView(t.c).apply{addView(output)},LinearLayout.LayoutParams(-1,0,1f))
            val status=when{confirming->"Подтвердите необратимую разборку";message.isNotEmpty()->message;p?.ready==true->"Готово к переработке · "+p.energy+" Э";else->p?.blocked?:"Нет доступных изделий"}
            right.addView(t.text(status,10.5f,if(confirming)t.gold else if(message.isNotEmpty())(if(lastSuccess)green else red) else if(p?.ready==true)green else red,true).apply{maxLines=2})
            val actions=t.row()
            if(confirming)actions.addView(tabletButton(t,"Отмена"){confirming=false;render()},weighted(1f,t.compactHeight(32,28)))
            val button=t.button(if(confirming)"Подтвердить" else "Разобрать"){
                if(!confirming){confirming=true;message="";render()} else{
                    val ok=M7Recycling.recycle(s,entry.key,quantity)
                    confirming=false
                    lastSuccess=ok
                    message=if(ok)"Переработано: "+quantity+" шт." else "Запасы или условия изменились"
                    if(ok)onChanged()
                    render()
                }
            }
            MaterialRequirementsUi.style(t,button,p?.ready==true)
            actions.addView(button,weighted(1.6f,t.compactHeight(32,28)))
            right.addView(actions)
        }
        split.addView(right,weighted(1.3f))
        body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
        body.addView(t.text("По чертежам: до 60% компонентов · детали округляются вниз. Установленные системы не разбираются.",9f,t.muted).apply{maxLines=2})
    }
}
