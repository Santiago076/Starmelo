package app.lumen.creature

/** Rareza de una animación o apariencia. Se desbloquea con el vínculo (bond). */
enum class Rarity(val label: String, val bond: Int) {
    COMMON("Común", 0),
    UNCOMMON("Poco común", 30),
    RARE("Rara", 90),
    EPIC("Épica", 200)
}

/** Tipo de animación: define qué puede ocurrir a la vez. */
enum class Kind { BLINK, GAZE, EXPRESSION, SLEEP, REACTION, QUIRK, SOCIAL }

class Key(val t: Float, val pose: Pose)

/**
 * Animación = lista de fotogramas clave de [Pose] en tiempo normalizado 0..1.
 * Siempre empieza y termina en la pose neutra, de modo que cualquier clip
 * se pueda superponer a otro sin saltos.
 */
class Clip(
    val id: String,
    val name: String,
    val duration: Float,
    val kind: Kind,
    val rarity: Rarity,
    val keys: List<Key>
) {
    fun sample(progress: Float): Pose {
        val p = progress.coerceIn(0f, 1f)
        for (i in 0 until keys.size - 1) {
            val a = keys[i]
            val b = keys[i + 1]
            if (p <= b.t) {
                val span = (b.t - a.t).coerceAtLeast(1e-4f)
                val local = ((p - a.t) / span).coerceIn(0f, 1f)
                val eased = local * local * (3f - 2f * local)
                return Pose.lerp(a.pose, b.pose, eased)
            }
        }
        return keys.last().pose
    }
}

class ClipBuilder {
    internal val keys = ArrayList<Key>()

    fun at(t: Float, pose: Pose) {
        keys.add(Key(t, pose))
    }

    internal fun finish(id: String, name: String, duration: Float, kind: Kind, rarity: Rarity): Clip {
        val sorted = keys.sortedBy { it.t }.toMutableList()
        if (sorted.isEmpty() || sorted.first().t > 0f) sorted.add(0, Key(0f, Pose.NEUTRAL))
        if (sorted.last().t < 1f) sorted.add(Key(1f, Pose.NEUTRAL))
        return Clip(id, name, duration, kind, rarity, sorted)
    }
}

/** Reproduce varias animaciones a la vez y devuelve su pose combinada. */
class ClipPlayer {
    private class Active(val clip: Clip, val speed: Float, val intensity: Float) {
        var time = 0f
    }

    private val active = ArrayList<Active>()

    fun isPlaying(kind: Kind): Boolean = active.any { it.clip.kind == kind }

    fun currentIds(): List<String> = active.map { it.clip.id }

    fun isPlaying(id: String): Boolean = active.any { it.clip.id == id }

    /** Hay una animación "grande" en curso (todo salvo parpadeos y miradas). */
    val busyBig: Boolean
        get() = active.any { it.clip.kind != Kind.BLINK && it.clip.kind != Kind.GAZE }

    fun clear() = active.clear()

    fun play(clip: Clip, speed: Float = 1f, intensity: Float = 1f): Boolean {
        if (isPlaying(clip.id)) return false
        val exclusive = clip.kind == Kind.BLINK || clip.kind == Kind.GAZE || clip.kind == Kind.SLEEP
        if (exclusive && isPlaying(clip.kind)) return false
        if (active.size >= 5) return false
        active.add(Active(clip, speed.coerceAtLeast(0.1f), intensity.coerceIn(0f, 1.5f)))
        return true
    }

    fun update(dt: Float): Pose {
        var result = Pose.NEUTRAL
        val it = active.iterator()
        while (it.hasNext()) {
            val a = it.next()
            a.time += dt * a.speed
            val progress = a.time / a.clip.duration
            if (progress >= 1f) {
                it.remove()
                continue
            }
            val sample = Pose.lerp(Pose.NEUTRAL, a.clip.sample(progress), a.intensity)
            result = result.combine(sample)
        }
        return result
    }
}
