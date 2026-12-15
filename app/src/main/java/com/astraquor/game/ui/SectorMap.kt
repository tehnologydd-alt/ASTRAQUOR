package com.astraquor.game.ui

import android.graphics.Canvas
import android.graphics.Paint
import android.view.View
import android.widget.FrameLayout
import com.astraquor.game.model.Catalog

/** Schematic sector selector, not a simulated star system. */
class SectorMap(private val t:Theme,private var selected:String,private val select:(String)->Unit){
    private val points=listOf(.20f to .50f,.40f to .24f,.48f to .75f,.69f to .43f,.84f to .70f)
    private val links=listOf(0 to 1,0 to 2,1 to 3,2 to 3,3 to 4)
    fun build():View{
        val root=FrameLayout(t.c).apply{background=t.panel(0xff071724.toInt())}
        val grid=object:View(t.c){
            private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
            override fun onDraw(canvas:Canvas){
                super.onDraw(canvas)
                paint.color=0xff173244.toInt();paint.strokeWidth=1f
                for(i in 1..9){val x=width*i/10f;canvas.drawLine(x,0f,x,height.toFloat(),paint)}
                for(i in 1..5){val y=height*i/6f;canvas.drawLine(0f,y,width.toFloat(),y,paint)}
                paint.color=0xff387e9a.toInt();paint.strokeWidth=t.dp(2).toFloat()
                links.forEach{(a,b)->val x=points[a];val y=points[b];canvas.drawLine(x.first*width,x.second*height,y.first*width,y.second*height,paint)}
            }
        }
        root.addView(grid,FrameLayout.LayoutParams(-1,-1))
        val buttons=mutableListOf<android.widget.Button>()
        fun highlight(){
            buttons.forEachIndexed{i,button->
                val n=Catalog.sectors[i];val active=n==selected
                button.text=(if(active)"● " else "○ ")+n
                button.setTextColor(if(active)t.cyan else t.white)
                button.background=if(active)t.panel(0xff174052.toInt(),t.cyan) else t.panel(0xdd0a2436.toInt(),0xff4398b2.toInt())
                button.contentDescription=n+if(active)", выбран" else ", доступен"
            }
        }
        Catalog.sectors.forEach{n->
            val button=t.button(n){selected=n;highlight();select(n)}
            buttons.add(button)
            root.addView(button,FrameLayout.LayoutParams(t.dp(76),t.dp(40)))
        }
        highlight()
        root.addOnLayoutChangeListener{_,left,top,right,bottom,_,_,_,_->
            val w=right-left;val h=bottom-top
            buttons.forEachIndexed{i,b->
                val pos=points[i]
                b.translationX=(pos.first*w-b.width/2f).coerceIn(0f,(w-b.width).coerceAtLeast(0).toFloat())
                b.translationY=(pos.second*h-b.height/2f).coerceIn(0f,(h-b.height).coerceAtLeast(0).toFloat())
            }
        }
        return root
    }
}
