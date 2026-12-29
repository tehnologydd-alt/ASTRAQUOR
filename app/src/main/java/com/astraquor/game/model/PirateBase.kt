package com.astraquor.game.model

/** Permanent pirate hideout, independent of ordinary station economies.
 * World coordinates are in metres. Its body is appended to navigation IDs
 * so existing saves, bookmarks and mission targets keep their indices. */
object PirateBase {
    const val SECTOR = "Корсар"
    const val ROCK_SEED = 714
    val body = AltairSystem.Body("Пиратское убежище", 0.0, 0.0, 42_000.0, 4500.0, 500.0)
    fun inSector(name:String):AltairSystem.Body? = body.takeIf { name == SECTOR }

    // Planned guard allocation is independent of the galaxy-wide raid limit.
    fun guardStrength(surfaceDistance:Double):Int = when {
        surfaceDistance <= 12_000.0 -> 4
        surfaceDistance <= 30_000.0 -> 2
        surfaceDistance <= 55_000.0 -> 1
        else -> 0
    }
}
