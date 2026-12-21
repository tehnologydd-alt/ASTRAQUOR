package com.astraquor.game.model

/** Real Siran infrastructure. Coordinates stay in the local region, well inside the planetary orbits. */
object SiriusStations {
    const val SECTOR="Сириус"
    val bodies=listOf(
        AltairSystem.Body("Верфь Сиранов",36000.0,16000.0,45000.0,4100.0),
        AltairSystem.Body("Переработка Сиранов",-44000.0,-12000.0,38000.0,3500.0),
        AltairSystem.Body("Торговый терминал Сиранов",37000.0,20000.0,-42000.0,3700.0),
        AltairSystem.Body("Военная база Сиранов",-39000.0,18000.0,-46000.0,4300.0)
    )
    val purposes=listOf("Строительство, ремонт и модернизация кораблей",
        "Переработка руды, производство комплектующих и энергосистем",
        "Торговля ресурсами, оборудованием и грузами",
        "Оборона, патрули и обслуживание военного флота")
    fun inspectionPose(index:Int):FlightMotion.Pose?=bodies.getOrNull(index)?.let{b->
        FlightMotion.Pose(x=b.x,y=b.y,z=b.z-b.radius-6500.0)
    }
}
