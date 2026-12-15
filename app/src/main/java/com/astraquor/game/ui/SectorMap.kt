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
        val root=FrameLayout(t.c).apply{background=t.activePanel(0xff071724.toInt(),t.cyan)}
        val grid=object:View(t.c){
            private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
            override fun onDraw(canvas:Canvas){
                super.onDraw(canvas)
                paint.color=0xff173244.toInt();paint.strokeWidth=1f
                for(i in 1..9){val x=width*i/10f;canvas.drawLine(x,0f,x,height.toFloat(),paint)}
                for(i in 1..5){val y=height*i/6f;canvas.drawLine(0f,y,width.toFloat(),y,paint)}
                paint.style=Paint.Style.FILL
                val random=kotlin.random.Random(41)
                repeat(65){
                    paint.color=if(it%5==0)0x998cceef.toInt() else 0x4454a0c8.toInt()
                    canvas.drawCircle(random.nextFloat()*width,random.nextFloat()*height,if(it%5==0)1.6f else .8f,paint)
                }
                val chosen=Catalog.sectors.indexOf(selected)
                links.forEach{(a,b)->
                    val x=points[a];val y=points[b]
                    val active=a==chosen||b==chosen
                    paint.color=if(active)0x6654dfff.toInt() else 0xff387e9a.toInt()
                    paint.strokeWidth=t.dp(if(active)3 else 1).toFloat()
                    canvas.drawLine(x.first*width,x.second*height,y.first*width,y.second*height,paint)
                }
            }
        }
        root.addView(grid,FrameLayout.LayoutParams(-1,-1))
        val buttons=mutableListOf<android.widget.Button>()
        fun highlight(){
            buttons.forEachIndexed{i,button->
                val n=Catalog.sectors[i];val active=n==selected
                button.text=(if(active)"● " else "○ ")+n
                button.setTextColor(if(active)t.gold else t.white)
                button.background=t.buttonSurface(if(active)t.gold else t.cyan,active)
                button.contentDescription=n+if(active)", выбран" else ", доступен"
            }
        }
        Catalog.sectors.forEach{n->
            val button=t.button(n){selected=n;highlight();grid.invalidate();select(n)}.apply{textSize=10f;setPadding(t.dp(3),0,t.dp(3),0)}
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
