package com.astraquor.game.ui

import android.app.Dialog
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import com.astraquor.game.model.*
import com.astraquor.game.model.M7Recycling.Source
import com.astraquor.game.model.M7Recycling.Key

internal object EquipmentAssemblyUi {
    fun art(t:Theme,key:Key,icon:CargoItem):View=when(key.source){
        Source.ARMOR->ArmorPlatePreview(t,ArmorPlate.values()[key.index])
        Source.SHIELD->ShieldGeneratorPreview(t,ShieldGenerator.values()[key.index])
        Source.ENGINE->EnginePreview(t,EngineType.values()[key.index])
        Source.REACTOR->ReactorPreview(t,ReactorType.values()[key.index])
        Source.SCANNER->ScannerPreview(t,ScannerType.values()[key.index])
        Source.TURRET->ShipPreview(t,0,4,com.astraquor.game.render.ArkonM7.weaponPreview(TurretType.values()[key.index]),staticImage=true)
        else->MaterialGlyph(t,icon)
    }
    fun button(t:Theme,s:GameState,key:Key,done:()->Unit):Button=t.button("Собрать"){show(t,s,key,done)}.apply{
        textSize=10f
        MaterialRequirementsUi.style(t,this,M7EquipmentBlueprints.preview(s,key)?.ready==true,true)
    }
    private fun status(t:Theme,p:M7EquipmentBlueprints.Preview)=t.text(p.blocked?:"Материалы обеспечены · готово к сборке",10.5f,
        if(p.ready)MaterialRequirementsUi.green else 0xffff777d.toInt(),true)
    fun show(theme:Theme,s:GameState,key:Key,done:()->Unit){
        val p=M7EquipmentBlueprints.preview(s,key)?:return
        val t=theme.forMenu();val dialog=Dialog(t.c);val root=MaterialRequirementsUi.root(t)
        val title=t.row()
        title.addView(art(t,key,p.blueprint.icon),LinearLayout.LayoutParams(t.dp(65),t.dp(48)))
        val labels=t.column()
        labels.addView(t.text(p.blueprint.label,14f,t.white,true))
        labels.addView(t.text("Сборка 1 шт. · "+p.blueprint.energy+" Э · в запас: "+M7EquipmentBlueprints.count(s,key),10f,t.gold,true))
        title.addView(labels,LinearLayout.LayoutParams(0,-2,1f));root.addView(title)
        root.addView(status(t,p))
        MaterialRequirementsUi.addLedger(t,root,p.materials)
        val actions=t.row()
        actions.addView(tabletButton(t,"Закрыть"){dialog.dismiss()},LinearLayout.LayoutParams(0,t.compactHeight(34,29),1f))
        actions.addView(t.button("Собрать · 1 шт."){
            if(M7EquipmentBlueprints.assemble(s,key)){dialog.dismiss();done()}
            else{dialog.dismiss();show(t,s,key,done)}
        }.apply{MaterialRequirementsUi.style(t,this,p.ready)},LinearLayout.LayoutParams(0,t.compactHeight(34,29),1f))
        root.addView(actions,LinearLayout.LayoutParams(-1,-2).apply{topMargin=t.dp(4)})
        if(s.equipmentOrder==key){
            root.addView(t.text("В плане ИИ: ${s.equipmentOrderQuantity} шт. · сборка по мере готовности компонентов",11f,t.gold,true))
            val orders=t.row()
            orders.addView(t.button("Отменить заказ"){s.cancelEquipmentOrder();dialog.dismiss();done()},LinearLayout.LayoutParams(0,t.compactHeight(34,29),1f))
            orders.addView(t.goldButton("Заказать ещё +1"){
                if(s.increaseEquipmentOrder(key)){dialog.dismiss();done();show(t,s,key,done)}
            }.apply{isEnabled=s.canIncreaseEquipmentOrder(key)},LinearLayout.LayoutParams(0,t.compactHeight(34,29),1f))
            root.addView(orders)
        }else if(M7EquipmentBlueprints.count(s,key)<999){
            root.addView(t.goldButton(if(s.equipmentOrder==null)"Заказать · план ИИ" else "Другой заказ уже активен"){
                if(s.orderEquipment(key)){dialog.dismiss();done()}
            }.apply{isEnabled=s.equipmentOrder==null})
        }
        MaterialRequirementsUi.open(t,root,dialog)
    }
    fun catalog(t:Theme,s:GameState,body:LinearLayout,back:()->Unit,changed:()->Unit){
        var group=0
        var selected:M7EquipmentBlueprints.Blueprint?=null
        var page=0
        fun render(){
            body.removeAllViews()
            val top=t.row()
            listOf("Изделия","Турели","Защита","Двигатели","Системы").forEachIndexed{i,label->
                top.addView(tabletButton(t,label,i==group+1){if(i==0)back() else{group=i-1;selected=null;page=0;render()}},
                    LinearLayout.LayoutParams(0,t.compactHeight(30,26),1f).apply{setMargins(t.dp(1),0,t.dp(1),0)})
            };body.addView(top)
            val all=M7EquipmentBlueprints.all.filter{it.group==group}
            val perPage=if(t.shortScreen)4 else 5
            val pages=(all.size+perPage-1)/perPage
            page=page.coerceIn(0,(pages-1).coerceAtLeast(0))
            val items=all.drop(page*perPage).take(perPage)
            val b=selected?.takeIf{it in items}?:items.firstOrNull()?:return
            selected=b
            val split=t.row()
            fun panel()=t.column().apply{background=menuSurface(t);setPadding(t.dp(4),t.dp(3),t.dp(4),t.dp(3))}
            val left=panel();left.addView(t.text("ЧЕРТЕЖИ ОСНАЩЕНИЯ",11f,t.gold,true))
            for(item in items){
                val row=t.row().apply{background=menuSurface(t,item==b);setOnClickListener{selected=item;render()}}
                row.addView(art(t,item.key,item.icon),LinearLayout.LayoutParams(t.dp(48),-1))
                val labels=t.column().apply{gravity=android.view.Gravity.CENTER_VERTICAL}
                labels.addView(t.text(item.label,10.5f,t.white,true).apply{maxLines=2})
                labels.addView(t.text("Запас: "+M7EquipmentBlueprints.count(s,item.key)+" шт.",9f,t.muted))
                row.addView(labels,LinearLayout.LayoutParams(0,-1,1f))
                left.addView(row,LinearLayout.LayoutParams(-1,0,1f).apply{bottomMargin=t.dp(2)})
            }
            val pager=t.row()
            pager.addView(tabletButton(t,"‹"){page--;selected=null;render()}.apply{isEnabled=page>0},LinearLayout.LayoutParams(0,t.compactHeight(27,24),1f))
            pager.addView(t.text("${page+1} / $pages",10f,t.muted).apply{gravity=android.view.Gravity.CENTER},LinearLayout.LayoutParams(0,t.compactHeight(27,24),1f))
            pager.addView(tabletButton(t,"›"){page++;selected=null;render()}.apply{isEnabled=page+1<pages},LinearLayout.LayoutParams(0,t.compactHeight(27,24),1f))
            left.addView(pager);split.addView(left,LinearLayout.LayoutParams(0,-1,1f))
            val right=panel();val p=M7EquipmentBlueprints.preview(s,b.key)?:return
            right.addView(t.text(b.label,14f,t.white,true))
            val details=t.row()
            details.addView(art(t,b.key,b.icon),LinearLayout.LayoutParams(0,-1,.8f))
            val ledger=ScrollView(t.c).apply{addView(MaterialRequirementsUi.ledger(t,p.materials))}
            details.addView(ledger,LinearLayout.LayoutParams(0,-1,1.5f))
            right.addView(details,LinearLayout.LayoutParams(-1,0,1f))
            right.addView(t.text("Выход: 1 шт. · "+b.energy+" Э · запас "+M7EquipmentBlueprints.count(s,b.key),10f,t.gold,true))
            right.addView(status(t,p))
            if(s.equipmentOrder==b.key){
                right.addView(t.text("В плане ИИ: ${s.equipmentOrderQuantity} шт.",10f,t.gold,true))
                val orders=t.row()
                orders.addView(t.button("Отменить заказ"){s.cancelEquipmentOrder();changed();render()},LinearLayout.LayoutParams(0,t.compactHeight(34,29),1f))
                orders.addView(t.goldButton("Заказать ещё +1"){if(s.increaseEquipmentOrder(b.key)){changed();render()}}.apply{isEnabled=s.canIncreaseEquipmentOrder(b.key)},LinearLayout.LayoutParams(0,t.compactHeight(34,29),1f))
                right.addView(orders)
            }else if(!p.ready&&p.materials.any{it.missing>0}){
                right.addView(t.goldButton("Заказать · план ИИ"){if(s.orderEquipment(b.key)){changed();render()}}.apply{isEnabled=s.equipmentOrder==null},LinearLayout.LayoutParams(-1,t.compactHeight(34,29)))
            }else right.addView(button(t,s,b.key){changed();render()},LinearLayout.LayoutParams(-1,t.compactHeight(34,29)))
            split.addView(right,LinearLayout.LayoutParams(0,-1,1.6f).apply{leftMargin=t.dp(3)})
            body.addView(split,LinearLayout.LayoutParams(-1,0,1f))
        }
        render()
    }
}
