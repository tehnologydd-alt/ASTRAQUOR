package com.astraquor.game.ui

import android.view.Gravity
import android.widget.LinearLayout
import android.widget.Button

/** Compact quantity chooser. Exact numeric entry is opt-in for bulk transfers. */
internal class QuantityStepper(private val t:Theme,private val min:Int,private val max:Int,initial:Int,private val label:String,private val exactEntry:Boolean=false):LinearLayout(t.c){
    var onChange:()->Unit={}
    var value:Int=initial.coerceIn(min,max)
        private set
    private val minus:Button=tabletButton(t,"−"){set(value-1,true)}
    private val center:Button=tabletButton(t,""){}
    private val plus:Button=tabletButton(t,"+"){set(value+1,true)}
    init{
        orientation=HORIZONTAL;gravity=Gravity.CENTER_VERTICAL
        val h=t.compactHeight(32,28)
        addView(minus,LinearLayout.LayoutParams(t.dp(29),h))
        addView(center,LinearLayout.LayoutParams(0,h,1f).apply{setMargins(t.dp(1),0,t.dp(1),0)})
        addView(plus,LinearLayout.LayoutParams(t.dp(29),h))
        minus.contentDescription="Уменьшить: "+label;plus.contentDescription="Увеличить: "+label
        center.setOnClickListener{
            val presets=listOf(0,1,5,10,25,50,100,250,500,1000).filter{it in min..max}.map{n->
                NeonPopup.Entry(n.toString()){set(n,true)}
            }
            val extra=if(exactEntry)listOf(
                NeonPopup.Entry("Макс. · "+max){set(max,true)},
                NeonPopup.Entry("Ввести число"){showExactEntry()}
            ) else emptyList()
            NeonPopup.show(t,center,label,extra+presets,3)
        }
        set(value,false)
    }
    private fun showExactEntry(){
        val input=android.widget.EditText(t.c).apply{
            inputType=android.text.InputType.TYPE_CLASS_NUMBER
            setSingleLine(true)
            setText(value.toString())
            selectAll()
        }
        val dialog=android.app.AlertDialog.Builder(t.c)
            .setTitle(label).setMessage("Допустимо: "+min+"–"+max)
            .setView(input).setNegativeButton("Отмена",null)
            .setPositiveButton("Применить",null).create()
        dialog.setOnShowListener{
            dialog.getButton(android.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener{
                val n=input.text.toString().toIntOrNull()
                if(n==null||n !in min..max)input.error="Введите число от "+min+" до "+max
                else{set(n,true);dialog.dismiss()}
            }
            input.requestFocus()
            dialog.window?.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        }
        dialog.show()
    }
    fun set(n:Int,notify:Boolean=false){
        value=n.coerceIn(min,max);center.text=value.toString()+" ▾";center.contentDescription=label+": "+value
        minus.isEnabled=value>min;plus.isEnabled=value<max;center.isEnabled=max>min
        if(notify)onChange()
    }
}
