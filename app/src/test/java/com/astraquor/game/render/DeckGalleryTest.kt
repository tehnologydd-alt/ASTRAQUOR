package com.astraquor.game.render
import org.junit.Assert.*
import org.junit.Test
class DeckGalleryTest {
    @Test fun unavailableCraftCannotStartTrial(){
        val g=DeckGallery();g.start();g.select(DeckGallery.Craft.HEAVY);g.toggleTest()
        assertFalse(g.snapshot()!!.testing)
    }
    @Test fun inspectionAndTrialAreIndependent(){
        val g=DeckGallery();g.start();g.select(DeckGallery.Craft.MINER);g.zoomBy(10f)
        assertEquals(1.65f,g.snapshot()!!.zoom,.001f)
        g.toggleTest();repeat(300){g.advance(.1f)}
        assertEquals(25f,g.snapshot()!!.seconds,.001f)
        g.togglePause();assertEquals(0f,g.snapshot()!!.seconds,.001f)
        g.stop();assertNull(g.advance(.1f))
    }
}
