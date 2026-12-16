package com.astraquor.game.model

class GameState {
    var credits = 1248000
    var speed = 0
    var hp = 24800
    var armor = 8400
    var shield = 6200
    var shieldGenerator=ShieldGenerator.BASIC
        private set
    val shieldStock=IntArray(ShieldGenerator.values().size)
    val recovery=ShipRecovery()
    val maxShield get()=shieldGenerator.capacity
    val shieldRecoveryRate get()=shieldGenerator.recovery*(100+upgrades[3].coerceIn(0,10)*10)/100
    fun restoreShieldGenerator(type:ShieldGenerator){shieldGenerator=type;installed[3]=type!=ShieldGenerator.BASIC}
    fun buyShield(type:ShieldGenerator):Boolean{
        if(type==ShieldGenerator.BASIC||credits<type.price||shieldStock[type.ordinal]>=999)return false
        credits-=type.price;shieldStock[type.ordinal]++;log("Куплен генератор: "+type.label);return true
    }
    fun sellShield(type:ShieldGenerator):Boolean{
        if(type==ShieldGenerator.BASIC||shieldStock[type.ordinal]<=0)return false
        shieldStock[type.ordinal]--;credits+=type.price/2;return true
    }
    fun equipShield(type:ShieldGenerator):Boolean{
        if(battle||type==shieldGenerator||type!=ShieldGenerator.BASIC&&shieldStock[type.ordinal]<=0)return false
        if(shieldGenerator!=ShieldGenerator.BASIC)shieldStock[shieldGenerator.ordinal]++
        if(type!=ShieldGenerator.BASIC)shieldStock[type.ordinal]--
        restoreShieldGenerator(type)
        shield=shield.coerceAtMost(maxShield);recovery.reset();log("Генератор щита: "+type.label);return true
    }
    fun upgradeShield():Boolean{
        if(battle||shieldGenerator==ShieldGenerator.BASIC||upgrades[3]>=10||credits<500)return false
        credits-=500;upgrades[3]++;return true
    }
    fun advanceRecovery(dt:Float){recovery.advance(this,dt)}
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
    val turretSlots=WeaponLayout.defaults.map<TurretType,TurretType?>{it}.toMutableList()
    val turretStock=IntArray(TurretType.values().size)
    val missileCells=MutableList<MissileType?>(8){MissileType.STANDARD}
    val missileStock=IntArray(MissileType.values().size){if(it==MissileType.STANDARD.ordinal)16 else 0}
    var selectedMissile=MissileType.STANDARD
    var missileSalvo=false
    var autoMissiles=false
    fun missileTotal(type:MissileType)=missileStock[type.ordinal]+missileCells.count{it==type}
    fun selectMissile(type:MissileType):Boolean{
        if(missileTotal(type)==0)return false
        selectedMissile=type
        combat.missiles.prepare(this,battle)
        return true
    }
    internal fun prepareMissiles(){combat.missiles.prepare(this,false)}
    fun buyMissile(type:MissileType,count:Int=1):Boolean{
        if(count !in 1..8||credits<type.price*count||missileStock[type.ordinal]>9999-count)return false
        credits-=type.price*count;missileStock[type.ordinal]+=count;return true
    }
    fun sellMissile(type:MissileType):Boolean{
        if(missileStock[type.ordinal]<=0)return false
        missileStock[type.ordinal]--;credits+=type.price/2;return true
    }
    fun loadMissile(cell:Int,type:MissileType):Boolean{
        if(battle||cell !in missileCells.indices||missileCells[cell]==type||missileStock[type.ordinal]<=0)return false
        missileCells[cell]?.let{missileStock[it.ordinal]++}
        missileStock[type.ordinal]--;missileCells[cell]=type;return true
    }
    fun unloadMissile(cell:Int):Boolean{
        if(battle)return false
        val old=missileCells.getOrNull(cell)?:return false
        missileStock[old.ordinal]++;missileCells[cell]=null;return true
    }
    fun refillMissiles():Int{
        if(battle)return 0
        return missileCells.indices.count{missileCells[it]==null&&loadMissile(it,selectedMissile)}
    }

    fun buyTurret(type:TurretType):Boolean{
        if(credits<type.price)return false
        credits-=type.price;turretStock[type.ordinal]++;log("Куплена турель: "+type.label);return true
    }
    fun equipTurret(slot:Int,type:TurretType):Boolean{
        if(!WeaponLayout.compatible(slot,type)||turretStock[type.ordinal]<=0||turretSlots[slot]==type)return false
        turretSlots[slot]?.let{turretStock[it.ordinal]++}
        turretStock[type.ordinal]--;turretSlots[slot]=type;combat.turrets.configure(turretSlots)
        log("Турель "+(slot+1)+": "+type.label);return true
    }
    fun removeTurret(slot:Int):Boolean{
        val old=turretSlots.getOrNull(slot)?:return false
        turretStock[old.ordinal]++;turretSlots[slot]=null;combat.turrets.configure(turretSlots);return true
    }
    val needsRepair get()=hp<24800||armor<8400||shield<maxShield||energy<1250
    fun restoreFlight(p:FlightMotion.Pose){
        pose=motion.restoreStopped(p);heading=pose.heading;speed=0
    }
    /** Training recovery deliberately preserves credits, equipment and progress. */
    fun repairForTest():Boolean{
        if(battle)return false
        hp=24800;armor=8400;shield=maxShield;energy=1250;recovery.reset()
        restoreFlight(pose)
        queue.clear();combat.begin();combat.turrets.configure(turretSlots)
        log("Полигон: корабль полностью восстановлен")
        return true
    }
    fun beginBattle(){
        if(battle)return
        if(hp<=0)repairForTest()
        val auto=combat.automatic
        targeting.begin(pose);combat.begin();combat.automatic=auto;combat.turrets.configure(turretSlots);queue.clear();battle=true
    }
    /** Start a fresh campaign while retaining device/audio preferences. */
    fun newGame(){
        val fresh=GameState()
        battle=false;credits=fresh.credits;hp=fresh.hp;armor=fresh.armor;shield=fresh.shield;energy=fresh.energy
        sector=fresh.sector;faction=fresh.faction;shipClass=fresh.shipClass;external=fresh.external
        mined=0;scanned=false;kills=0
        fresh.cargo.copyInto(cargo);warehouse.fill(0);stock.fill(0);installed.fill(false);upgrades.fill(0);claimed.fill(false)
        turretSlots.indices.forEach{i->turretSlots[i]=WeaponLayout.defaults[i]}
        restoreShieldGenerator(fresh.shieldGenerator);shieldStock.fill(0);recovery.reset()
        turretStock.fill(0);fresh.missileStock.copyInto(missileStock);missileCells.indices.forEach{missileCells[it]=fresh.missileCells[it]};selectedMissile=fresh.selectedMissile;missileSalvo=false;autoMissiles=false;queue.clear();journal.clear();journal.addAll(fresh.journal)
        restoreFlight(FlightMotion.Pose());targeting.begin(pose);combat.begin();combat.turrets.configure(turretSlots)
    }
    fun retreat(){combat.missiles.cancelPending(this);battle=false;queue.clear();log("Бой: выход из учебного боя")}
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
        if(i==3)return buyShield(ShieldGenerator.BALANCED)
        val cost = Catalog.price(i)
        if(credits < cost) return false
        credits -= cost; stock[i]++; log("Торговля: куплен " + Catalog.modules[i]); return true
    }
    fun install(i: Int): Boolean {
        if(i==3)return equipShield(ShieldGenerator.BALANCED)
        if(stock[i] == 0 || installed[i]) return false
        stock[i]--; installed[i] = true; log("Торговля: установлен " + Catalog.modules[i]); return true
    }
    fun remove(i: Int): Boolean {
        if(i==3)return equipShield(ShieldGenerator.BASIC)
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
            1 -> combat.action(this,1)
            2 -> Unit // Shield recovery is automatic.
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
