package com.astraquor.game.model

/** Real Elior infrastructure. Coordinates stay in the local region, well inside the planetary orbits. */
object OrionStations {
    const val SECTOR="Орион"
    val bodies=listOf(
        AltairSystem.Body("Верфь Элиоров",41000.0,17000.0,48000.0,4100.0),
        AltairSystem.Body("Переработка Элиоров",-47000.0,-14000.0,37000.0,3500.0),
        AltairSystem.Body("Торговый терминал Элиоров",35000.0,19000.0,-49000.0,3700.0),
        AltairSystem.Body("Военная база Элиоров",-44000.0,18000.0,-43000.0,4300.0)
    )
    val purposes=listOf("Строительство, ремонт и модернизация кораблей",
        "Переработка руды, производство комплектующих и энергосистем",
        "Торговля ресурсами, оборудованием и грузами",
        "Оборона, патрули и обслуживание военного флота")
    fun inspectionPose(index:Int):FlightMotion.Pose?=bodies.getOrNull(index)?.let{b->
        FlightMotion.Pose(x=b.x,y=b.y,z=b.z-b.radius-6500.0)
    }
}
