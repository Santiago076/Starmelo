package app.lumen.creature

enum class EyeStyle(val label: String) {
    SOFT("Suave"),
    PILL("Cápsula"),
    PIXEL("Píxel"),
    RING("Anillo")
}

enum class BodyMode(val label: String) {
    EYES("Solo ojos (pantalla completa)"),
    STAR("Estrella con ojos")
}

/** Color de ojos. [argb] = 0 significa "aurora": el color cambia con el tiempo (épico). */
class EyeColor(
    val id: String,
    val name: String,
    val argb: Int,
    val rarity: Rarity,
    val bondNeeded: Int = rarity.bond,
    val peersNeeded: Int = 0
) {
    fun unlocked(bond: Float, peers: Int): Boolean = bond >= bondNeeded && peers >= peersNeeded

    fun requirement(): String = buildString {
        if (bondNeeded > 0) append("vínculo $bondNeeded")
        if (peersNeeded > 0) {
            if (isNotEmpty()) append(" + ")
            append("$peersNeeded encuentro(s) con otra criatura")
        }
    }
}

object Appearances {
    val colors: List<EyeColor> = listOf(
        EyeColor("cyan", "Cian", 0xFF4DE8FF.toInt(), Rarity.COMMON),
        EyeColor("mint", "Menta", 0xFF6BFFB8.toInt(), Rarity.COMMON),
        EyeColor("amber", "Ámbar", 0xFFFFC04D.toInt(), Rarity.COMMON),
        EyeColor("violet", "Violeta", 0xFFB48CFF.toInt(), Rarity.UNCOMMON),
        EyeColor("coral", "Coral", 0xFFFF7A6B.toInt(), Rarity.UNCOMMON),
        EyeColor("ice", "Hielo", 0xFFE8F6FF.toInt(), Rarity.RARE),
        EyeColor("magenta", "Magenta", 0xFFFF4FD8.toInt(), Rarity.RARE),
        EyeColor("gold", "Oro", 0xFFFFD84D.toInt(), Rarity.RARE, bondNeeded = 120),
        EyeColor("plasma", "Plasma", 0xFF7CFF4D.toInt(), Rarity.EPIC, bondNeeded = 150, peersNeeded = 2),
        EyeColor("aurora", "Aurora", 0, Rarity.EPIC)
    )

    fun colorById(id: String): EyeColor = colors.firstOrNull { it.id == id } ?: colors.first()

    fun bodyById(id: String): BodyMode = BodyMode.entries.firstOrNull { it.name == id } ?: BodyMode.EYES

    fun styleById(id: String): EyeStyle = EyeStyle.entries.firstOrNull { it.name == id } ?: EyeStyle.SOFT

    /** Índice usado para anunciar la apariencia por Bluetooth. */
    fun indexOf(id: String): Int = colors.indexOfFirst { it.id == id }.coerceAtLeast(0)
}
