package com.astraquor.game.model

class GameState {
    var credits = 1248000
    var speed = 0
    var hp = 24800
    var armor = 8400
    var shield = 6200
    var energy = 1250
    var sector = Catalog.sectors.first()
    var faction = 0
    var shipClass = 3
    var external = false
    var battle = false
    var sound = true
    var effects = true
    var volume = 50
    var quality = "Высокая"
    var compact = false
    var heading = 0
    val motion=FlightMotion()
    var pose=motion.pose()
        private set
    fun advanceFlight(dt:Float){pose=motion.advance(dt);heading=pose.heading;speed=pose.speed}
    fun stopFlight(){motion.stop()}
    var scanned = false
    var mined = 0
    val targeting=Targeting()
    val enemyHp get()=targeting.selected?.hp?:0
    val combat=BattleDirector()
    fun beginBattle(){if(hp<=0)return;targeting.begin(pose);combat.begin();queue.clear();battle=true}
    fun retreat(){battle=false;queue.clear();log("Бой: выход из учебного боя")}
    var kills = 0
    val cargo = intArrayOf(240,56,32)
    val warehouse = IntArray(3)
    val stock = IntArray(Catalog.modules.size)
    val installed = BooleanArray(Catalog.modules.size)
    val upgrades = IntArray(Catalog.modules.size)
    val queue = mutableListOf<Int>()
    val journal = mutableListOf("Полёт: командный центр готов")
    val claimed = BooleanArray(3)
    fun log(value: String) { journal.add(0,value); if(journal.size>100) journal.removeAt(journal.lastIndex) }
    fun buy(i: Int): Boolean {
        val cost = Catalog.price(i)
        if(credits < cost) return false
        credits -= cost; stock[i]++; log("Торговля: куплен " + Catalog.modules[i]); return true
    }
    fun install(i: Int): Boolean {
        if(stock[i] == 0 || installed[i]) return false
        stock[i]--; installed[i] = true; log("Торговля: установлен " + Catalog.modules[i]); return true
    }
    fun remove(i: Int): Boolean {
        if(!installed[i]) return false
        installed[i] = false; stock[i]++; return true
    }
    fun transfer(i: Int, toWarehouse: Boolean): Boolean {
        val from = if(toWarehouse) cargo else warehouse
        val to = if(toWarehouse) warehouse else cargo
        if(from[i]<10) return false
        from[i]-=10; to[i]+=10; log("Торговля: перемещение " + Catalog.resources[i]); return true
    }
    fun throttle(delta: Int) { speed = (speed + delta).coerceIn(0,900) }
    fun mine() { cargo[0]+=10; mined+=10; log("Полёт: добыто 10 т руды") }
    fun scan() { scanned=true; log("Полёт: сектор просканирован") }
    fun executeCombo() {
        if(!battle) return
        val target=targeting.selected?:return
        var damage=0
        for(i in queue) when(i) {
            0 -> damage+=1200
            1 -> damage+=2100
            2 -> shield=(shield+500).coerceAtMost(6200)
            3 -> hp=(hp+700).coerceAtMost(24800)
            4 -> log("Бой: ЭМИ (интерфейс)")
            5 -> log("Бой: уклонение (интерфейс)")
        }
        queue.clear()
        if(targeting.damage(target.id,damage)){
            kills++;log("Бой: уничтожен "+target.name)
            if(targeting.selected==null){battle=false;log("Бой: учебный бой завершён")}
        }else log("Бой: выполнено тестовое комбо по "+target.name)
    }
}
