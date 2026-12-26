package com.astraquor.game.model

/** The carrier's passive combat radar. Independent of the scientific scanner
 * and of remotely received scout data. */
object ShipRadar{
    const val RANGE_METRES=20_000.0
    const val RATING_TIER=1
    fun detects(distance:Double)=distance.isFinite()&&distance>=0.0&&distance<=RANGE_METRES
    fun combatContact(contact:TrafficContact,pose:FlightMotion.Pose)=
        contact.hullFraction>0f&&(contact.phase==TrafficPhase.TRANSIT||contact.phase==TrafficPhase.MINING)&&detects(contact.distance(pose))
}
