package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class DiplomacyDirectorTest{
    private val pairs=(0..3).flatMap{a->(a+1..3).map{b->a to b}}
    @Test fun understrengthFactionsMakePeaceButCannotLaunchAWar(){
        val d=FactionDiplomacy();val director=DiplomacyDirector(d)
        director.advance(2400.0,{List(4){FleetReadiness(3,0)}}){_,_,_,_->}
        assertTrue(pairs.all{(a,b)->d.relation(a,b)==FactionRelation.ALLIANCE})
    }
    @Test fun readyFleetsCanStartWarThenLossesProduceTruceAndReopening(){
        val d=FactionDiplomacy();val director=DiplomacyDirector(d)
        val ready={List(4){FleetReadiness(20,8)}}
        var war:Pair<Int,Int>?=null
        repeat(150){if(war==null){
            director.advance(10.0,ready){a,b,relation,_->if(relation==FactionRelation.WAR&&war==null)war=a to b}
        }}
        val (a,b)=war?:error("No conflict started")
        assertEquals(FactionRelation.WAR,d.relation(a,b))
        for(f in 0..3)assertTrue((0..3).count{director.enemy(f,it)}<=1)
        repeat(5){director.loss(a,b)}
        val relations=d.encode()
        val state=director.encode()
        val loaded=FactionDiplomacy();assertTrue(loaded.restore(relations))
        val restored=DiplomacyDirector(loaded);assertTrue(restored.restore(state))
        assertEquals(state,restored.encode())
        restored.advance(190.0,ready){_,_,_,_->}
        assertEquals(FactionRelation.TRUCE,loaded.relation(a,b))
        restored.advance(470.0,ready){_,_,_,_->}
        assertTrue(loaded.relation(a,b) in listOf(FactionRelation.FRIENDLY,FactionRelation.ALLIANCE))
    }
}
