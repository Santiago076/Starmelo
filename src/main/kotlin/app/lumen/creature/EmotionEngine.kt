package app.lumen.creature

import kotlin.math.exp
import kotlin.math.max

/**
 * Mantiene la intensidad (0..1) de cada emoción. Los estímulos suman intensidad
 * ("impulsos"), las emociones opuestas se inhiben y todo decae poco a poco hacia una
 * base que depende de la personalidad y del ambiente.
 */
class EmotionEngine {
    private val n = Emotion.entries.size
    private val level = FloatArray(n)
    private val baseline = FloatArray(n)
    private val bias = FloatArray(n)

    var traits: Traits = Traits()

    var dominant: Emotion = Emotion.RELAXED
        private set
    var dominantLevel: Float = 0f
        private set

    init {
        recomputeBaseline()
        for (i in 0 until n) level[i] = baseline[i]
        refreshDominant(true)
    }

    fun level(e: Emotion): Float = level[e.ordinal]

    fun set(e: Emotion, v: Float) {
        level[e.ordinal] = v.coerceIn(0f, 1f)
    }

    fun add(e: Emotion, delta: Float) {
        level[e.ordinal] = (level[e.ordinal] + delta).coerceIn(0f, 1f)
    }

    /** Empuje ambiental persistente (p. ej. oscuridad → sueño). Se fija en cada fotograma. */
    fun setBias(e: Emotion, v: Float) {
        bias[e.ordinal] = v
    }

    fun clearBias() = bias.fill(0f)

    /** Estímulo puntual. La personalidad modula cuánto afecta a cada emoción. */
    fun impulse(e: Emotion, amount: Float) {
        if (amount <= 0f) return
        val a = (amount * gain(e)).coerceIn(0f, 1f)
        val i = e.ordinal
        level[i] = (level[i] + a * (1f - level[i])).coerceIn(0f, 1f)
        for (o in e.opposites()) {
            level[o.ordinal] = level[o.ordinal] * (1f - 0.55f * a)
        }
    }

    private fun gain(e: Emotion): Float {
        val t = traits
        return when (e) {
            Emotion.SCARED -> 0.6f + 0.9f * t.shy
            Emotion.STRESSED -> 0.7f + 0.6f * t.shy - 0.4f * t.calm
            Emotion.CURIOUS -> 0.6f + 0.9f * t.curious
            Emotion.HAPPY -> 0.6f + 0.7f * t.playful
            Emotion.RELAXED -> 0.6f + 0.8f * t.calm
            Emotion.ANGRY -> 0.4f + 1.0f * t.rebel - 0.3f * t.calm
            Emotion.AFFECTIONATE -> 1.0f - 0.45f * t.rebel + 0.2f * t.shy
            else -> 1f
        }.coerceIn(0.15f, 1.6f)
    }

    private fun decay(e: Emotion): Float = when (e) {
        Emotion.SURPRISED -> 1.3f
        Emotion.SCARED -> 0.55f
        Emotion.ANGRY -> 0.35f
        Emotion.STRESSED -> 0.3f
        Emotion.HAPPY -> 0.14f
        Emotion.SAD -> 0.2f
        Emotion.CURIOUS -> 0.22f
        Emotion.AFFECTIONATE -> 0.1f
        Emotion.BORED -> 0.08f
        Emotion.SLEEPY -> 0.05f
        Emotion.RELAXED -> 0.1f
    }

    private fun recomputeBaseline() {
        val t = traits
        baseline[Emotion.HAPPY.ordinal] = 0.12f + 0.2f * t.playful
        baseline[Emotion.RELAXED.ordinal] = 0.22f + 0.3f * t.calm
        baseline[Emotion.CURIOUS.ordinal] = 0.08f + 0.28f * t.curious
        baseline[Emotion.SCARED.ordinal] = 0.02f + 0.08f * t.shy
        baseline[Emotion.ANGRY.ordinal] = 0.01f + 0.07f * t.rebel
        baseline[Emotion.AFFECTIONATE.ordinal] = 0.03f
        baseline[Emotion.SAD.ordinal] = 0f
        baseline[Emotion.BORED.ordinal] = 0f
        baseline[Emotion.SLEEPY.ordinal] = 0.02f
        baseline[Emotion.SURPRISED.ordinal] = 0f
        baseline[Emotion.STRESSED.ordinal] = 0.01f + 0.04f * t.shy
    }

    fun update(dt: Float) {
        recomputeBaseline()
        for (i in 0 until n) {
            val target = (baseline[i] + bias[i]).coerceIn(0f, 0.95f)
            val d = decay(Emotion.entries[i])
            level[i] = target + (level[i] - target) * exp(-d * dt)
        }
        refreshDominant(false)
    }

    private fun refreshDominant(force: Boolean) {
        var best = 0
        for (i in 1 until n) if (level[i] > level[best]) best = i
        val bestLevel = level[best]
        // Histéresis: solo cambia si la nueva emoción supera claramente a la actual.
        if (force || bestLevel > level[dominant.ordinal] + 0.08f) {
            dominant = Emotion.entries[best]
        }
        dominantLevel = level[dominant.ordinal]
    }

    /** Pose ocular resultante de mezclar todas las emociones activas. */
    fun blendedPose(): Pose {
        var totalW = 0f
        var maxLevel = 0f
        val w = FloatArray(n)
        for (i in 0 until n) {
            val l = level[i]
            val wi = l * Math.sqrt(l.toDouble()).toFloat()
            w[i] = wi
            totalW += wi
            maxLevel = max(maxLevel, l)
        }
        if (totalW < 1e-4f) return REST
        var acc = ZERO
        for (i in 0 until n) {
            if (w[i] <= 0f) continue
            acc = acc.plusScaled(poseFor(Emotion.entries[i]), w[i] / totalW)
        }
        val strength = (maxLevel * 1.25f).coerceIn(0f, 1f)
        return Pose.lerp(REST, acc, strength)
    }

    companion object {
        private val REST = Pose(open = 0.95f, glow = 1f)
        private val ZERO = Pose(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)

        private fun Pose.plusScaled(o: Pose, k: Float) = Pose(
            open + o.open * k, openL + o.openL * k, openR + o.openR * k,
            lookX + o.lookX * k, lookY + o.lookY * k,
            tilt + o.tilt * k, lidTop + o.lidTop * k, lowerLid + o.lowerLid * k,
            sizeX + o.sizeX * k, sizeY + o.sizeY * k,
            gap + o.gap * k, bounce + o.bounce * k, shake + o.shake * k,
            glow + o.glow * k, roll + o.roll * k
        )

        /** Pose "de reposo" de cada emoción. También la usa el widget. */
        fun poseFor(e: Emotion): Pose = when (e) {
            Emotion.HAPPY -> Pose(open = 0.95f, lowerLid = 0.45f, sizeY = 0.95f, glow = 1.15f)
            Emotion.SAD -> Pose(open = 0.75f, tilt = -0.5f, lookY = 0.35f, sizeY = 0.92f, glow = 0.7f)
            Emotion.ANGRY -> Pose(open = 0.7f, tilt = 0.65f, sizeY = 0.88f, glow = 1.25f, gap = -0.04f)
            Emotion.SCARED -> Pose(open = 1.25f, sizeY = 1.12f, sizeX = 0.9f, glow = 1.1f, gap = 0.1f, shake = 0.1f)
            Emotion.SURPRISED -> Pose(open = 1.3f, sizeY = 1.2f, sizeX = 1.05f, gap = 0.05f)
            Emotion.CURIOUS -> Pose(open = 1.05f, openL = 1.1f, openR = 0.93f, sizeY = 1.05f, roll = 4f, lookY = -0.05f)
            Emotion.BORED -> Pose(open = 0.8f, lidTop = 0.35f, lookY = -0.1f, glow = 0.75f)
            Emotion.SLEEPY -> Pose(open = 0.55f, lidTop = 0.45f, glow = 0.6f, lookY = 0.15f)
            Emotion.RELAXED -> Pose(open = 0.82f, lowerLid = 0.15f, glow = 0.92f)
            Emotion.AFFECTIONATE -> Pose(open = 0.88f, lowerLid = 0.3f, glow = 1.25f)
            Emotion.STRESSED -> Pose(open = 1.1f, tilt = 0.2f, shake = 0.06f, glow = 1.05f)
        }
    }
}
