package com.astraquor.game.model

import org.junit.Assert.*
import org.junit.Test

class DialoguePortraitsTest {
    @Test fun allRacesAndRolesMatchFleetIndex() {
        val owners = listOf(GalaxyOwner.VEKTAR, GalaxyOwner.SIRAN, GalaxyOwner.TARGON, GalaxyOwner.ELIOR)
        owners.forEachIndexed { i, owner ->
            assertEquals(i, DialoguePortraits.factionIndex(owner))
            assertEquals("mission_portraits/representative_$i.webp", DialoguePortraits.faction(i))
            assertEquals(DialoguePortraits.faction(i), DialoguePortraits.speaker(owner.label))
            assertEquals("mission_portraits/scout_$i.webp", DialoguePortraits.contract(owner, "scout_0"))
            assertEquals("mission_portraits/interceptor_$i.webp", DialoguePortraits.contract(owner, "interceptor_0"))
            assertEquals("mission_portraits/scout_$i.webp", DialoguePortraits.campaign("Сигнал из пустоты", "Командир разведчика", i, (i+1)%4))
            assertEquals("mission_portraits/interceptor_$i.webp", DialoguePortraits.campaign("Сигнал из пустоты", "Командир перехватчиков", (i+1)%4, i))
        }
        assertNull(DialoguePortraits.speaker("Представитель фракции"))
        assertNull(DialoguePortraits.faction(-1))
        assertNull(DialoguePortraits.faction(null))
    }
    @Test fun fixedCampaignsAndCrewHaveTheirOwnPortraits() {
        assertEquals("mission_portraits/representative_0.webp", DialoguePortraits.campaign(ConvoyCampaign.TITLE,"Командир конвоя"))
        assertEquals("mission_portraits/interceptor_1.webp", DialoguePortraits.campaign(ConvoyCampaign.TITLE,"Командир охраны"))
        assertEquals("mission_portraits/representative_1.webp", DialoguePortraits.campaign(HuntCampaign.TITLE,"Представитель фракции"))
        assertEquals("crew/astra.webp", DialoguePortraits.speaker("АСТРА"))
        assertEquals("crew/kramer.webp", DialoguePortraits.speaker("Виктор Крамер"))
        assertNull(DialoguePortraits.speaker("Условия"))
        assertEquals(DialoguePortraits.pirate(null),DialoguePortraits.contract(GalaxyOwner.PIRATE,"scout_0"))
    }
    @Test fun piratePortraitsNeverUseRegularFactionUniforms() {
        val roles=listOf(listOf("leader","rebel"),listOf("raider","boarding"),listOf("bounty","engineer"),listOf("smuggler","dealer"))
        roles.forEachIndexed{i,r->r.forEachIndexed{j,name->
            assertEquals("mission_portraits/pirate_$name.webp",DialoguePortraits.pirate(i,j))
        }}
        assertEquals(DialoguePortraits.pirate(null),DialoguePortraits.speaker("Пиратская группа"))
    }
}