package com.astraquor.game.model

/** Resolve portraits from the actual speaker, never an arbitrary fallback race. */
object DialoguePortraits {
    enum class Role(val file: String) { REPRESENTATIVE("representative"), SCOUT("scout"), INTERCEPTOR("interceptor") }
    fun factionIndex(owner: GalaxyOwner): Int? = when (owner) {
        GalaxyOwner.VEKTAR -> 0
        GalaxyOwner.SIRAN -> 1
        GalaxyOwner.TARGON -> 2
        GalaxyOwner.ELIOR -> 3
        else -> null
    }
    fun faction(index: Int?, role: Role = Role.REPRESENTATIVE): String? =
        if (index != null && index in 0..3) "mission_portraits/${role.file}_$index.webp" else null
    private val pirateRoles = listOf(
        listOf("leader", "rebel"), listOf("raider", "boarding"),
        listOf("bounty", "engineer"), listOf("smuggler", "dealer")
    )
    fun pirate(index: Int?, variant: Int = 0): String =
        "mission_portraits/pirate_"+(pirateRoles.getOrNull(index ?: -1) ?: pirateRoles[0])[((variant xor (variant ushr 2)) and 1)]+".webp"
    fun contact(c: TrafficContact): String? = if (c.pirate) pirate(c.faction, c.id)
        else faction(c.faction, if (c.civilian) Role.REPRESENTATIVE else Role.INTERCEPTOR)
    fun speaker(name: String): String? {
        if (name.equals("Пиратская группа", true) || name.equals("Пиратское объединение", true) ||
            name.equals("Пират", true)) return pirate(null)
        CrewMember.values().firstOrNull { it.fullName.equals(name, ignoreCase = true) }
            ?.let { return "crew/${it.name.lowercase(java.util.Locale.ROOT)}.webp" }
        return GalaxyOwner.values().firstOrNull { it.label.equals(name, ignoreCase = true) }
            ?.let { faction(factionIndex(it)) }
    }
    fun contract(owner: GalaxyOwner, issuerId: String): String? = if (owner == GalaxyOwner.PIRATE) pirate(null) else faction(factionIndex(owner), when {
        issuerId.startsWith("scout_") -> Role.SCOUT
        issuerId.startsWith("interceptor_") -> Role.INTERCEPTOR
        else -> Role.REPRESENTATIVE
    })
    fun campaign(title: String, name: String, scout: Int? = null, interceptor: Int? = null): String? =
        when {
            title == "Сигнал из пустоты" && name == "Командир разведчика" -> faction(scout, Role.SCOUT)
            title == "Сигнал из пустоты" && name == "Командир перехватчиков" -> faction(interceptor, Role.INTERCEPTOR)
            title == ConvoyCampaign.TITLE && name == "Командир конвоя" -> faction(ConvoyCampaign.CIVILIAN_FACTION)
            title == ConvoyCampaign.TITLE && name == "Командир охраны" -> faction(ConvoyCampaign.GUARD_FACTION, Role.INTERCEPTOR)
            title == HuntCampaign.TITLE && name == "Представитель фракции" -> faction(HuntCampaign.PURSUER_FACTION)
            else -> speaker(name)
        }
}