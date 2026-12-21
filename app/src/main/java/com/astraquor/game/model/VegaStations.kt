package com.astraquor.game.model

/** Real station positions in the Vektar capital system; metres, not mesh units.
 * Outside the local asteroid field and well below the first planetary orbit. */
object VegaStations {
    const val SECTOR="Вега"
    val bodies=listOf(
        AltairSystem.Body("Верфь Вектаров",27000.0,18000.0,44000.0,3600.0),
        AltairSystem.Body("Переработка Вектаров",-39000.0,-18000.0,43000.0,3000.0),
        AltairSystem.Body("Торговый терминал Вектаров",32000.0,18000.0,-40000.0,3200.0),
        AltairSystem.Body("Военная база Вектаров",-42000.0,18000.0,-38000.0,3800.0)
    )
    val purposes=listOf("Строительство, ремонт и модернизация кораблей",
        "Переработка руды и производство комплектующих",
        "Торговля и хранение грузов",
        "Оборона, патрули и боеприпасы")
    // Approach looking forward (+Z), with sufficient distance to see the whole station and its sign.
    fun inspectionPose(index:Int):FlightMotion.Pose?=bodies.getOrNull(index)?.let{b->
        FlightMotion.Pose(x=b.x,y=b.y,z=b.z-b.radius-6500.0)
    }
}
