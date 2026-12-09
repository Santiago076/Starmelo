package app.lumen.creature

private fun Float.c01(): Float = this.coerceIn(0f, 1f)

/** Rasgos de personalidad, todos entre 0 y 1. Evolucionan con el uso. */
data class Traits(
    val shy: Float = 0.3f,
    val curious: Float = 0.5f,
    val playful: Float = 0.5f,
    val calm: Float = 0.5f,
    val rebel: Float = 0.2f
) {
    fun clamped() = Traits(shy.c01(), curious.c01(), playful.c01(), calm.c01(), rebel.c01())

    fun nudged(
        shy: Float = 0f,
        curious: Float = 0f,
        playful: Float = 0f,
        calm: Float = 0f,
        rebel: Float = 0f
    ) = Traits(
        this.shy + shy,
        this.curious + curious,
        this.playful + playful,
        this.calm + calm,
        this.rebel + rebel
    ).clamped()
}

/** Personalidades iniciales. */
enum class Archetype(val label: String, val traits: Traits) {
    SHY("Tímida", Traits(0.85f, 0.35f, 0.25f, 0.55f, 0.05f)),
    CURIOUS("Curiosa", Traits(0.25f, 0.90f, 0.50f, 0.40f, 0.15f)),
    PLAYFUL("Juguetona", Traits(0.10f, 0.55f, 0.90f, 0.20f, 0.30f)),
    CALM("Tranquila", Traits(0.35f, 0.35f, 0.30f, 0.90f, 0.05f)),
    REBEL("Rebelde", Traits(0.05f, 0.50f, 0.50f, 0.15f, 0.90f))
}

/** Todo lo que la criatura recuerda. Se guarda en el teléfono, sin conexión. */
class Memory {
    var traits: Traits = Traits()
    var archetype: String = Archetype.CURIOUS.name
    var bond: Float = 0f
    var taps = 0
    var pets = 0
    var shakes = 0
    var loud = 0
    var faces = 0
    var peers = 0
    var days = 0
    var lastDay = 0L
    var lastSeen = 0L
    var birth = 0L
    var announcedTier = 0
    var lastEmotion: Emotion = Emotion.RELAXED

    /** Interacciones por hora del día: la criatura aprende cuándo sueles estar. */
    val hours = IntArray(24)

    fun hourShare(hour: Int): Float {
        val total = hours.sum()
        if (total < 20) return 1f / 24f
        return hours[hour.coerceIn(0, 23)].toFloat() / total
    }

    fun bumpHour(hour: Int) {
        val h = hour.coerceIn(0, 23)
        if (hours[h] < 5000) hours[h]++
    }

    fun hoursToString(): String = hours.joinToString(",")

    fun hoursFromString(s: String) {
        val parts = s.split(",")
        for (i in 0 until 24) hours[i] = parts.getOrNull(i)?.toIntOrNull() ?: 0
    }

    fun resetPersonality(a: Archetype, jitter: Float = 0f, random: kotlin.random.Random = kotlin.random.Random.Default) {
        fun j(v: Float) = v + (random.nextFloat() - 0.5f) * 2f * jitter
        val t = a.traits
        traits = Traits(j(t.shy), j(t.curious), j(t.playful), j(t.calm), j(t.rebel)).clamped()
        archetype = a.name
        taps = 0; pets = 0; shakes = 0; loud = 0; faces = 0
        hours.fill(0)
    }
}
