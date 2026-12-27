package com.astraquor.game.ui

import android.view.Gravity
import android.widget.LinearLayout
import android.widget.Button

/** Touch-only quantity chooser; no input field or system keyboard. */
internal class QuantityStepper(private val t:Theme,private val min:Int,private val max:Int,initial:Int,private val label:String):LinearLayout(t.c){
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
            NeonPopup.show(t,center,label,listOf(0,1,5,10,25,50,100,250,500,1000).filter{it in min..max}.map{n->
                NeonPopup.Entry(n.toString()){set(n,true)}
            },3)
        }
        set(value,false)
    }
    fun set(n:Int,notify:Boolean=false){
        value=n.coerceIn(min,max);center.text=value.toString()+" ▾";center.contentDescription=label+": "+value
        minus.isEnabled=value>min;plus.isEnabled=value<max
        if(notify)onChange()
    }
}
