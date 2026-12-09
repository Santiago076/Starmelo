package app.lumen.creature

import java.awt.AlphaComposite
import java.awt.BasicStroke
import java.awt.Color
import java.awt.GradientPaint
import java.awt.Graphics2D
import java.awt.RadialGradientPaint
import java.awt.RenderingHints
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Cuerpo de estrella dibujado con código (diseño propio): una estrella blanda y redondeada,
 * de acabado grafito con un toque del color de los ojos, y una ventana de cristal oscuro
 * en el centro donde viven los ojos. Se mueve con la criatura: salta, tiembla, se inclina y respira.
 */
class StarBody {

    /** Posiciones calculadas para un tamaño de ventana. La pantalla (screen) es un círculo de diámetro screenSize. */
    class Layout(
        val cx: Float, val cy: Float, val outer: Float,
        val screenCx: Float, val screenCy: Float, val screenSize: Float
    ) {
        val screenX get() = screenCx - screenSize / 2f
        val screenY get() = screenCy - screenSize / 2f
    }

    private val renderer = EyeRenderer()

    companion object {
        const val EYE_SCALE = 1.3f
    }

    fun layout(w: Float, h: Float): Layout {
        val ro = min(h * 0.92f / 1.80f, w * 0.92f / 1.90f)
        val cy = h / 2f + 0.0955f * ro
        val size = ro * 0.98f
        return Layout(w / 2f, cy, ro, w / 2f, cy + ro * 0.03f, size)
    }

    private fun starPath(cx: Float, cy: Float, ro: Float): Path2D.Float {
        val outerV = ro * 1.22f        // el suavizado "come" parte de las puntas; se compensa aquí
        val innerV = ro * 0.62f
        val pts = Array(10) { i ->
            val r = if (i % 2 == 0) outerV else innerV
            val a = (-PI / 2.0 + i * PI / 5.0)
            floatArrayOf(cx + (r * cos(a)).toFloat(), cy + (r * sin(a)).toFloat())
        }
        val p = Path2D.Float()
        fun mid(i: Int, j: Int) = floatArrayOf((pts[i][0] + pts[j][0]) / 2f, (pts[i][1] + pts[j][1]) / 2f)
        val m0 = mid(0, 1)
        p.moveTo(m0[0].toDouble(), m0[1].toDouble())
        for (k in 1..10) {
            val v = pts[k % 10]
            val m = mid(k % 10, (k + 1) % 10)
            p.quadTo(v[0].toDouble(), v[1].toDouble(), m[0].toDouble(), m[1].toDouble())
        }
        p.closePath()
        return p
    }

    /**
     * Dibuja estrella + ojos. No pinta fondo: quien llama decide (negro en la ventana, transparente en iconos).
     */
    fun draw(
        g: Graphics2D, w: Float, h: Float, pose: Pose, time: Float, style: EyeStyle, color: EyeColor,
        sleepAmt: Float = 0f, dim: Float = 1f, driftX: Float = 0f, driftY: Float = 0f,
        floorShadow: Boolean = true
    ) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        val lay = layout(w, h)
        val ro = lay.outer
        val tint = if (color.argb == 0) EyeRenderer.aurora(time) else color.argb

        val saved = g.transform
        // Sombra en el suelo (flota un poco)
        if (floorShadow) {
            val shadowW = ro * 1.3f
            g.paint = RadialGradientPaint(
                lay.cx + driftX, lay.cy + ro * 0.95f + driftY, shadowW, floatArrayOf(0f, 1f),
                arrayOf(Color(0, 0, 0, (90 * dim).toInt().coerceIn(0, 255)), Color(0, 0, 0, 0)),
                java.awt.MultipleGradientPaint.CycleMethod.NO_CYCLE
            )
            g.translate((lay.cx + driftX).toDouble(), (lay.cy + ro * 0.95f + driftY).toDouble())
            g.scale(1.0, 0.18)
            g.translate(-(lay.cx + driftX).toDouble(), -(lay.cy + ro * 0.95f + driftY).toDouble())
            g.fill(Ellipse2D.Float(lay.cx + driftX - shadowW, lay.cy + ro * 0.95f + driftY - shadowW, shadowW * 2, shadowW * 2))
            g.transform = saved
        }

        // El cuerpo se mueve con la criatura
        val breath = 1f + 0.012f * sin(time * 1.4f) * (1f + sleepAmt)
        val dx = pose.shake * w * 0.02f * (sin(time * 71f) + 0.5f * sin(time * 113f)) + driftX
        val dy = -pose.bounce * ro * 0.10f + driftY
        g.translate(dx.toDouble(), dy.toDouble())
        g.rotate(Math.toRadians((pose.roll * 0.45f).toDouble()), lay.cx.toDouble(), (lay.cy + ro * 0.4f).toDouble())
        g.translate(lay.cx.toDouble(), lay.cy.toDouble())
        g.scale(breath.toDouble(), breath.toDouble())
        g.translate(-lay.cx.toDouble(), -lay.cy.toDouble())

        val star = starPath(lay.cx, lay.cy, ro)
        val top = lay.cy - ro * 1.1f
        val bottom = lay.cy + ro * 0.95f
        val base = Color(EyeRenderer.scaleColor(EyeRenderer.mix(0xFF2A3342.toInt(), tint, 0.18f), dim), true)
        val deep = Color(EyeRenderer.scaleColor(EyeRenderer.mix(0xFF0E1218.toInt(), tint, 0.10f), dim), true)

        // Cuerpo
        g.paint = GradientPaint(0f, top, base, 0f, bottom, deep)
        g.fill(star)

        // Brillo suave en la parte superior (recortado al cuerpo)
        val oldClip = g.clip
        g.clip(star)
        g.paint = GradientPaint(
            lay.cx - ro, top, Color(255, 255, 255, (70 * dim).toInt()),
            lay.cx + ro * 0.2f, lay.cy, Color(255, 255, 255, 0)
        )
        g.fill(Ellipse2D.Float(lay.cx - ro * 1.2f, top - ro * 0.1f, ro * 2.4f, ro * 1.25f))
        g.clip = oldClip

        // Borde: línea clara arriba-izquierda y oscura abajo-derecha
        g.stroke = BasicStroke(ro * 0.028f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
        g.paint = GradientPaint(
            lay.cx - ro, top, Color(255, 255, 255, (150 * dim).toInt()),
            lay.cx + ro, bottom, Color(0, 0, 0, 200)
        )
        g.draw(star)

        // Ventana de cristal
        val s = lay.screenSize
        val sx = lay.screenX
        val sy = lay.screenY
        val bezel = s * 0.045f
        g.paint = GradientPaint(0f, sy - bezel, Color(0, 0, 0, 230), 0f, sy + s + bezel, Color(60, 70, 85, (200 * dim).toInt()))
        g.fill(Ellipse2D.Float(sx - bezel, sy - bezel, s + 2 * bezel, s + 2 * bezel))
        val screen = Ellipse2D.Float(sx, sy, s, s)
        g.paint = Color.BLACK
        g.fill(screen)

        // Ojos dentro de la ventana (el cuerpo ya lleva el salto, el temblor y la inclinación)
        val eyePose = pose.copy(roll = 0f, bounce = 0f, shake = pose.shake * 0.5f)
        val inner = g.clip
        g.clip(screen)
        val t0 = g.transform
        g.translate(sx.toDouble(), sy.toDouble())
        // Ojos más grandes: se amplían desde el centro de la ventana
        g.translate((s / 2f).toDouble(), (s / 2f).toDouble())
        g.scale(EYE_SCALE.toDouble(), EYE_SCALE.toDouble())
        g.translate((-s / 2f).toDouble(), (-s / 2f).toDouble())
        renderer.draw(g, s, s, eyePose, time, style, color, sleepAmt, dim)
        g.transform = t0
        // Reflejo del cristal
        g.paint = GradientPaint(sx, sy, Color(255, 255, 255, (34 * dim).toInt()), sx + s * 0.7f, sy + s * 0.7f, Color(255, 255, 255, 0))
        g.clip(Ellipse2D.Float(sx, sy, s, s * 0.5f))
        g.fill(Ellipse2D.Float(sx, sy, s, s))
        g.clip = inner

        // Aro tenue del color de los ojos alrededor de la ventana
        g.stroke = BasicStroke(s * 0.012f)
        g.paint = Color(
            (tint shr 16) and 0xFF, (tint shr 8) and 0xFF, tint and 0xFF, (110 * dim).toInt().coerceIn(0, 255)
        )
        g.draw(screen)

        g.transform = saved
        g.composite = AlphaComposite.SrcOver
    }
}
