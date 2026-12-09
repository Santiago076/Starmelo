package app.lumen.sensors

import app.lumen.creature.PetEvent
import java.awt.image.BufferedImage
import kotlin.math.abs

/**
 * Detecta presencia delante de la cámara a partir de fotogramas pequeños, todo en memoria.
 *
 * IMPORTANTE: NO es reconocimiento facial. Combina dos señales muy simples:
 *  - zonas de color de piel (espacio YCbCr), para saber que "hay alguien" aunque esté quieto, y
 *  - diferencia entre fotogramas, para saber que "algo se mueve".
 * Puede fallar con fondos de color parecido a la piel o con poca luz. Los fotogramas se
 * reducen a 40×30 píxeles, se analizan y se descartan; nada se guarda ni se envía.
 */
class PresenceAnalyzer(var sensitivity: Float = 1f, private val emit: (PetEvent) -> Unit) {

    companion object {
        const val W = 40
        const val H = 30
    }

    private var prev: IntArray? = null
    private var present = false
    private var presentFrames = 0
    private var absentFrames = 0
    private var close = false
    private var lastMotionEvent = -10f

    var skinFraction = 0f
        private set
    var motionLevel = 0f
        private set

    /** Reduce una imagen cualquiera a [W]×[H] y la analiza. */
    fun onImage(img: BufferedImage, t: Float) {
        val small = BufferedImage(W, H, BufferedImage.TYPE_INT_RGB)
        val g = small.createGraphics()
        g.drawImage(img.getScaledInstance(W, H, java.awt.Image.SCALE_AREA_AVERAGING), 0, 0, null)
        g.dispose()
        val px = IntArray(W * H)
        small.getRGB(0, 0, W, H, px, 0, W)
        onPixels(px, t)
    }

    /** Analiza un fotograma ya reducido a [W]×[H] en RGB (0xRRGGBB). */
    fun onPixels(px: IntArray, t: Float) {
        require(px.size == W * H)
        val k = sensitivity.coerceIn(0.2f, 2f)

        // 1) Piel
        var skin = 0
        var sx = 0f
        var sy = 0f
        for (y in 0 until H) for (x in 0 until W) {
            if (isSkin(px[y * W + x])) {
                skin++; sx += x; sy += y
            }
        }
        skinFraction = skin.toFloat() / (W * H)

        // 2) Movimiento (diferencia de luminancia con el fotograma anterior)
        val p = prev
        var changed = 0
        var mx = 0f
        var my = 0f
        if (p != null) {
            for (y in 0 until H) for (x in 0 until W) {
                val i = y * W + x
                if (abs(luma(px[i]) - luma(p[i])) > 28) {
                    changed++; mx += x; my += y
                }
            }
        }
        prev = px.copyOf()
        motionLevel = changed.toFloat() / (W * H)

        val needSkin = 0.05f / k
        val seen = skinFraction > needSkin

        if (seen) {
            presentFrames++; absentFrames = 0
        } else {
            absentFrames++; presentFrames = 0
        }

        if (!present && presentFrames >= 3) {
            present = true
            emit(PetEvent.FaceAppeared)
        } else if (present && absentFrames >= 8) {   // ~1,5 s sin verla
            present = false
            close = false
            emit(PetEvent.FaceLost)
        }

        if (present && seen && skin > 0) {
            // Cámara frontal: se refleja el eje X para que la criatura mire hacia donde estás.
            val nx = (-(sx / skin / W - 0.5f) * 2f).coerceIn(-1f, 1f)
            val ny = ((sy / skin / H - 0.5f) * 2f).coerceIn(-1f, 1f)
            val size = (skinFraction * 2.2f).coerceIn(0f, 1f)
            emit(PetEvent.FaceSeen(nx, ny, size))
            if (!close && skinFraction > 0.30f) {
                close = true
                emit(PetEvent.FaceClose)
            } else if (close && skinFraction < 0.20f) {
                close = false
            }
        } else if (changed > 8 && motionLevel > 0.02f / k && t - lastMotionEvent > 0.5f) {
            lastMotionEvent = t
            emit(
                PetEvent.MotionSeen(
                    (motionLevel * 4f).coerceIn(0.1f, 1f),
                    (-(mx / changed / W - 0.5f) * 2f).coerceIn(-1f, 1f),
                    ((my / changed / H - 0.5f) * 2f).coerceIn(-1f, 1f)
                )
            )
        }
    }

    fun reset() {
        prev = null; present = false; presentFrames = 0; absentFrames = 0; close = false
    }

    private fun luma(rgb: Int): Int {
        val r = (rgb shr 16) and 0xFF
        val g = (rgb shr 8) and 0xFF
        val b = rgb and 0xFF
        return (299 * r + 587 * g + 114 * b) / 1000
    }

    /** Regla clásica de piel en YCbCr (Chai y Ngan): Cb 77–127, Cr 133–173, luz suficiente. */
    private fun isSkin(rgb: Int): Boolean {
        val r = (rgb shr 16) and 0xFF
        val g = (rgb shr 8) and 0xFF
        val b = rgb and 0xFF
        val y = 0.299f * r + 0.587f * g + 0.114f * b
        if (y < 40f) return false
        val cb = 128f - 0.168736f * r - 0.331264f * g + 0.5f * b
        val cr = 128f + 0.5f * r - 0.418688f * g - 0.081312f * b
        return cb in 77f..127f && cr in 133f..173f
    }
}
