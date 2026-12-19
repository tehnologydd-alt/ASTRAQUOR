package com.astraquor.game.model

/** Physical hull classification, independent of combat role and weapon mounts. */
enum class ShipSizeClass(val berthLabel:String){
    S("Малый ангар"),
    M("Большой ангар"),
    L("Внешний док"),
    XL("Тяжёлый док");

    val internal get()=this==S||this==M
    companion object{
        fun forLength(metres:Int):ShipSizeClass{
            require(metres>0)
            return when{
                metres<=50->S
                metres<=180->M
                metres<=400->L
                else->XL
            }
        }
    }
}
