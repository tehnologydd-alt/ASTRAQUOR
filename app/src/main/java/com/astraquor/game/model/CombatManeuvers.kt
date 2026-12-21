package com.astraquor.game.model

/** Tactical movement uses the commissioned ship's actual weapons and sensors.
 * No hit probability bonus, artificial damage reduction or speed multiplier. */
internal object CombatManeuvers {
    const val WITHDRAW_HULL=.35f
    const val READY_HULL=.85f
    const val ESCAPE_SECONDS=60.0
    const val ESCAPE_LIMIT=180.0

    fun mustWithdraw(ship:TrafficContact):Boolean{
        val fit=ship.loadout?:return false
        if(ship.hullFraction<=0f)return false
        val exhausted=ship.shieldPoints<=fit.maxShield*.10f&&ship.armorPoints<=fit.maxArmor*.20f
        return ship.hullFraction<=WITHDRAW_HULL||(ship.hullFraction<.60f&&exhausted)
    }

    fun ready(h:NpcMaintenance):Boolean=h.alive&&h.hullFraction>=READY_HULL&&h.armor>=h.fit.maxArmor*.50f

    private fun clearance(a:TrafficContact,b:TrafficContact)=
        (maxOf(a.hull.length.toDouble(),a.hull.width,a.hull.height)+
            maxOf(b.hull.length.toDouble(),b.hull.width,b.hull.height))*.5+350.0

    fun maneuver(ship:TrafficContact,enemy:TrafficContact,order:SquadOrder):SquadOrder{
        val fit=ship.loadout?:return order
        val distance=ship.position.distance(enemy.position)
        if(distance>fit.detectionRange)return order
        val range=minOf(fit.detectionRange.toDouble(),fit.weapons.values.maxOfOrNull{it.range.toDouble()}?:0.0)
        // An unarmed scout stays near the outer edge of its scanner, not in
        // the gun line. Armed vessels use the actual shortest preferred gap.
        val preferred=maxOf(clearance(ship,enemy),when(order.role){
            SquadRole.SCOUT->if(range>0)range*.88 else fit.detectionRange*.88
            SquadRole.INTERCEPTOR->range*.65
            SquadRole.ESCORT->range*.78
            SquadRole.LINE->range*.85
        })
        val radial=(ship.position-enemy.position).unit()
        val tangent=TrafficPoint(radial.z,0.0,-radial.x).let{
            if(it.length()<.01)TrafficPoint(1.0,0.0,0.0) else it.unit()
        }*(if(ship.id%2==0)1.0 else -1.0)
        val correction=(preferred-distance).coerceIn(-2000.0,2000.0)
        val lateral=when(order.role){
            SquadRole.SCOUT->850.0
            SquadRole.INTERCEPTOR->1300.0
            SquadRole.ESCORT->500.0
            SquadRole.LINE->180.0
        }
        // Followers preserve formation influence except when unsafe; heavy
        // ships mostly maintain stand-off, small ships cross the line of fire.
        val formation=(order.waypoint-ship.position).let{it.unit()*minOf(it.length(),650.0)}
        val influence=if(order.leaderId==ship.id||distance<preferred*.70)0.0 else .5
        val goal=ship.position+radial*correction+tangent*lateral+formation*influence
        val gap=goal-enemy.position
        val safe=clearance(ship,enemy)
        return order.copy(waypoint=if(gap.length()<safe)enemy.position+gap.unit()*safe else goal)
    }

    /** Choose a fixed escape point at withdrawal start. Even if the enemy
     * follows, reaching it (or the bounded travel deadline) permits retreat. */
    fun escape(ship:TrafficContact,enemy:TrafficContact?):TrafficPoint{
        val away=if(enemy!=null)(ship.position-enemy.position).unit()
            else if(ship.velocity.length()>1.0)ship.velocity.unit() else TrafficPoint(0.0,0.0,1.0)
        return ship.position+away*maxOf(6500.0,ship.loadout!!.cruiseSpeed*ESCAPE_SECONDS)
    }
}
