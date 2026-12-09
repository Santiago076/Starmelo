package app.lumen.creature

/** Estados emocionales de la criatura. */
enum class Emotion(val label: String) {
    HAPPY("Feliz"),
    SAD("Triste"),
    ANGRY("Enojada"),
    SCARED("Asustada"),
    SURPRISED("Sorprendida"),
    CURIOUS("Curiosa"),
    BORED("Aburrida"),
    SLEEPY("Con sueño"),
    RELAXED("Relajada"),
    AFFECTIONATE("Cariñosa"),
    STRESSED("Estresada");

    /** Emociones que se inhiben cuando esta aparece con fuerza. */
    fun opposites(): List<Emotion> = when (this) {
        HAPPY -> listOf(SAD, ANGRY, SCARED)
        SAD -> listOf(HAPPY)
        ANGRY -> listOf(HAPPY, AFFECTIONATE, RELAXED)
        SCARED -> listOf(HAPPY, RELAXED, AFFECTIONATE)
        SURPRISED -> listOf(BORED, SLEEPY)
        BORED -> listOf(SURPRISED, CURIOUS)
        SLEEPY -> listOf(SURPRISED, CURIOUS)
        RELAXED -> listOf(STRESSED, ANGRY, SCARED)
        AFFECTIONATE -> listOf(ANGRY, SCARED)
        CURIOUS -> listOf(BORED)
        STRESSED -> listOf(RELAXED)
    }
}
