package app.lumen.sensors

import app.lumen.creature.PetEvent
import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Convierte el nivel de sonido en eventos. Solo recibe el volumen (RMS) calculado al vuelo:
 * nunca se guarda ni se transmite audio, y no se reconoce voz.
 *
 * Se adapta al ruido de fondo del lugar: un "estruendo" es algo mucho más fuerte que lo habitual.
 */
class AudioAnalyzer(var sensitivity: Float = 1f, private val emit: (PetEvent) -> Unit) {

    private var floorDb = -55f
    private var smoothDb = -90f
    private var lastLoud = -10f
    private var lastState = 0     // 0 normal, 1 ruidoso, -1 silencio
    private var stateSince = 0f
    private var lastReport = -100f

    /** Nivel actual aproximado en dBFS (para ajustes). */
    val currentDb: Float get() = smoothDb

    fun onSamples(buffer: ShortArray, count: Int, t: Float, dt: Float) {
        if (count <= 0) return
        var sum = 0.0
        for (i in 0 until count) {
            val v = buffer[i] / 32768.0
            sum += v * v
        }
        val rms = sqrt(sum / count)
        onLevel(20f * log10((rms + 1e-9).toFloat()), t, dt)
    }

    fun onLevel(db: Float, t: Float, dt: Float) {
        // Suavizado: ataque rápido, caída lenta
        smoothDb += (db - smoothDb) * (if (db > smoothDb) 0.6f else 0.08f)

        // El suelo de ruido sube despacio y baja rápido
        floorDb += (smoothDb - floorDb) * (if (smoothDb > floorDb) 0.002f else 0.02f)
        floorDb = floorDb.coerceIn(-70f, -25f)

        val k = sensitivity.coerceIn(0.3f, 2f)
        val loudJump = 22f / k      // dB sobre el suelo para considerarlo un golpe de sonido
        val noisyAbs = -24f - 8f * (k - 1f)
        val quietAbs = -52f + 6f * (k - 1f)

        if (db - floorDb > loudJump && db > -30f && t - lastLoud > 1.2f) {
            lastLoud = t
            emit(PetEvent.Loud(((db - floorDb - loudJump) / 25f + 0.45f).coerceIn(0.3f, 1f)))
        }

        val state = when {
            smoothDb > noisyAbs -> 1
            smoothDb < quietAbs -> -1
            else -> 0
        }
        if (state == lastState) stateSince += dt else {
            lastState = state
            stateSince = 0f
        }
        // Ruido o silencio sostenidos (≥ 4 s), avisados como mucho cada 20 s
        if (state != 0 && stateSince > 4f && t - lastReport > 20f) {
            lastReport = t
            emit(if (state == 1) PetEvent.Noisy else PetEvent.Quiet)
        }
    }
}
