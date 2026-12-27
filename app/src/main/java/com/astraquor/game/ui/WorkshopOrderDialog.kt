package com.astraquor.game.ui

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.text.Editable
import android.text.InputFilter
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.Window
import android.view.WindowManager
import android.widget.*
import com.astraquor.game.model.*

/** Quote an entire manual workshop order before actually scheduling it.
 * Orders never debit inventory until the corresponding batch completes. */
object WorkshopOrderDialog{
    fun show(t:Theme,s:GameState,item:CargoItem,completed:(Int)->Unit){
        val recipe=ProductionPlanner.recipeFor(item)?:return
        val rate=WorkshopSchedule.rate(item)?:return
        if(s.canManufacture(item)<=0)return
        val dialog=Dialog(t.c)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val frame=t.column().apply{
            background=t.activePanel(0xff091522.toInt(),t.orange)
            setPadding(t.dp(10),t.dp(7),t.dp(10),t.dp(8))
            isFocusableInTouchMode=true
        }
        frame.addView(t.text("ЗАКАЗ · "+item.label,14f,t.orange,true))
        val available=t.text("",11f,t.muted);frame.addView(available)
        val entry=EditText(t.c).apply{
            inputType=InputType.TYPE_CLASS_NUMBER;filters=arrayOf(InputFilter.LengthFilter(4))
            setSingleLine(true);setSelectAllOnFocus(true);setText("1")
            setTextColor(t.white);textSize=16f;gravity=Gravity.CENTER;background=t.panel()
            contentDescription="Количество партий"
        }
        fun number()=entry.text.toString().toIntOrNull()
        fun choose(n:Int){entry.setText(n.coerceIn(0,s.canManufacture(item)).toString());entry.setSelection(entry.text.length)}
        val row=t.row()
        val minus=t.button("−"){choose((number()?:1)-1)}
        val plus=t.button("+"){choose((number()?:0)+1)}
        val max=t.button("МАКС"){choose(s.canManufacture(item))}
        val height=t.dp(if(t.shortScreen)32 else 38)
        row.addView(minus,LinearLayout.LayoutParams(t.dp(36),height))
        row.addView(entry,LinearLayout.LayoutParams(0,height,1f))
        row.addView(plus,LinearLayout.LayoutParams(t.dp(36),height))
        row.addView(max,LinearLayout.LayoutParams(t.dp(62),height))
        frame.addView(row)
        val total=t.text("",13f,t.gold,true);frame.addView(total)
        val costs=t.text("",11f,t.white);frame.addView(costs)
        val message=t.text("",10f,t.orange);frame.addView(message)
        lateinit var refresh:()->Unit
        val confirm=t.goldButton("ЗАПУСТИТЬ"){
            val n=number()
            if(n==null||n !in 1..s.canManufacture(item)){refresh()}
            else{
                val queued=s.manufacture(item,n)
                if(queued>0){dialog.dismiss();completed(queued)}
                else{refresh();message.text="Условия изменились. Проверьте заказ."}
            }
        }
        val actions=t.row()
        actions.addView(confirm,LinearLayout.LayoutParams(0,height,1f))
        actions.addView(t.button("ОТМЕНА"){dialog.dismiss()},LinearLayout.LayoutParams(0,height,1f))
        frame.addView(actions)
        refresh={
            val limit=s.canManufacture(item)
            val n=number()
            val count=(n?:0).coerceIn(0,WorkshopSchedule.MAX_MANUAL_BATCHES)
            available.text="Доступно: "+limit+" партий · выпуск "+recipe.output+" "+item.unit+" за партию"
            val seconds=(rate.milliseconds.toLong()*count+999)/1000
            total.text="Выпуск: "+recipe.output.toLong()*count+" "+item.unit+" · "+seconds+" с · "+rate.batchEnergy.toLong()*count+" Э"
            costs.text=recipe.inputs.entries.joinToString("\n"){(material,units)->
                material.label+": "+units.toLong()*count+" / "+s.productionQuantity(material)+" "+material.unit
            }
            message.text=when{limit<=0->"Линия недоступна или не хватает материалов";n==null||n<=0->"Введите число партий";n>limit->"Не более "+limit+" партий";else->"Время без учёта пауз при бое и нехватке энергии"}
            confirm.isEnabled=n!=null&&n in 1..limit
            minus.isEnabled=(n?:0)>1;plus.isEnabled=(n?:0)<limit;max.isEnabled=limit>0
        }
        entry.addTextChangedListener(object:TextWatcher{
            override fun beforeTextChanged(value:CharSequence?,start:Int,count:Int,after:Int){}
            override fun onTextChanged(value:CharSequence?,start:Int,before:Int,count:Int){refresh()}
            override fun afterTextChanged(value:Editable?){}
        })
        refresh()
        dialog.setContentView(ScrollView(t.c).apply{addView(frame)})
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        dialog.setCanceledOnTouchOutside(false);dialog.show()
        dialog.window?.setLayout(minOf(t.dp(420),(t.c.resources.displayMetrics.widthPixels-t.dp(24)).coerceAtLeast(t.dp(240))),WindowManager.LayoutParams.WRAP_CONTENT)
        frame.requestFocus()
    }
}
