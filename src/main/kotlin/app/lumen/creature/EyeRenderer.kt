package app.lumen.creature

import java.awt.AlphaComposite
import java.awt.BasicStroke
import java.awt.Color
import java.awt.Font
import java.awt.GradientPaint
import java.awt.Graphics2D
import java.awt.RadialGradientPaint
import java.awt.RenderingHints
import java.awt.geom.Area
import java.awt.geom.Ellipse2D
import java.awt.geom.Path2D
import java.awt.geom.Rectangle2D
import java.awt.geom.RoundRectangle2D
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Dibuja los ojos con Java2D (sin imágenes). Todo el aspecto sale de una [Pose], así que
 * cualquier animación nueva se ve sin tocar nada aquí.
 */
class EyeRenderer {

    /**
     * @param dim 0..1 atenúa todo (modo reposo)
     * @param driftX/driftY desplazamiento lento en píxeles para evitar quemado de pantalla
     */
    fun draw(
        g: Graphics2D,
        w: Float,
        h: Float,
        pose: Pose,
        time: Float,
        style: EyeStyle,
        color: EyeColor,
        sleepAmt: Float = 0f,
        dim: Float = 1f,
        driftX: Float = 0f,
        driftY: Float = 0f,
        fillBackground: Boolean = true
    ) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON)
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE)
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY)
        if (fillBackground) {
            g.color = Color.BLACK
            g.fillRect(0, 0, w.toInt() + 1, h.toInt() + 1)
        }

        val own = if (color.argb == 0) aurora(time) else color.argb
        // Temperatura: el frío vuelve los ojos azul hielo y el calor los vuelve naranja
        val tt = pose.temp.coerceIn(-1f, 1f)
        val baseColor = if (kotlin.math.abs(tt) < 0.02f) own
            else mix(own, if (tt < 0f) 0xFFBFE9FF.toInt() else 0xFFFF5A1A.toInt(), kotlin.math.abs(tt) * 0.93f)
        val col = scaleColor(baseColor, dim)

        val cx = w / 2f + driftX
        val cy = h * 0.46f + driftY
        val oldT = g.transform
        g.rotate(Math.toRadians(pose.roll.toDouble()), cx.toDouble(), cy.toDouble())

        val sx = pose.sizeX.coerceIn(0.5f, 1.8f)
        val sy = pose.sizeY.coerceIn(0.5f, 1.8f)
        val eyeW = min(w * 0.22f, h * 0.30f) * sx
        val baseH = min(w * 0.22f, h * 0.30f) * 1.35f
        val sep = min(w * 0.17f, h * 0.24f) + pose.gap * w * 0.2f
        val lookDx = pose.lookX.coerceIn(-1.2f, 1.2f) * eyeW * 0.35f
        val lookDy = pose.lookY.coerceIn(-1.2f, 1.2f) * baseH * 0.16f
        val shakeDx = pose.shake * w * 0.03f * (sin(time * 71f) + 0.5f * sin(time * 113f))
        val bounceDy = -pose.bounce * baseH * 0.25f

        for (side in 0..1) {
            val dir = if (side == 0) -1f else 1f
            val parallax = 1f + 0.05f * pose.lookX.coerceIn(-1f, 1f) * dir
            val ex = cx + dir * sep + lookDx + shakeDx
            val ey = cy + lookDy + bounceDy
            val sideOpen = if (side == 0) pose.openL else pose.openR
            val open = (pose.open * sideOpen).coerceIn(0f, 1.6f)
            val ew = eyeW * parallax
            val fullH = baseH * sy * parallax
            drawEye(g, side, ex, ey, ew, fullH * open, fullH, pose, style, col, dim)
        }
        g.transform = oldT

        if (sleepAmt > 0.5f) drawZs(g, w, h, cx, cy, eyeW, sep, col, time, sleepAmt)
    }

    private fun drawEye(
        g: Graphics2D, side: Int, ex: Float, ey: Float, ew: Float, eh: Float, fullH: Float,
        pose: Pose, style: EyeStyle, col: Int, dim: Float
    ) {
        val hv = pose.heart.coerceIn(0f, 1f)
        if (hv < 0.98f) {
            val old = g.composite
            if (hv > 0.02f) g.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 1f - hv)
            drawEyeShape(g, side, ex, ey, ew, eh, fullH, pose, style, col, dim)
            g.composite = old
        }
        if (hv > 0.02f) drawHeart(g, ex, ey, ew, (eh / fullH).coerceIn(0.08f, 1.2f), hv, pose.glow, col, dim)
        if (pose.tear > 0.02f) drawTear(g, side, ex, ey, ew, eh, pose.tear, col, dim)
        if (pose.sweat > 0.02f) drawSweat(g, side, ex, ey, ew, eh, pose.sweat, dim)
    }

    /** Ojo de corazón: se funde con el ojo normal según [amount]. */
    private fun drawHeart(
        g: Graphics2D, ex: Float, ey: Float, ew: Float, openRatio: Float,
        amount: Float, glow: Float, col: Int, dim: Float
    ) {
        val pink = scaleColor(0xFFFF5C8A.toInt(), dim)
        val c = mix(col, pink, 0.75f)
        val old = g.composite
        g.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, amount)
        val w = ew * 1.15f
        val h = ew * 1.05f * openRatio
        val haloR = w * 1.1f
        g.paint = RadialGradientPaint(
            ex, ey, haloR, floatArrayOf(0f, 1f),
            arrayOf(awt(withAlpha(c, (0.30f * glow).coerceAtMost(0.65f))), awt(withAlpha(c, 0f)))
        )
        g.fill(Ellipse2D.Float(ex - haloR, ey - haloR, haloR * 2, haloR * 2))
        val p = Path2D.Float()
        fun x(v: Float) = ex + v * w / 2f
        fun y(v: Float) = ey + v * h / 2f
        p.moveTo(x(0f), y(0.95f))
        p.curveTo(x(-0.15f), y(0.8f), x(-1f), y(0.2f), x(-1f), y(-0.35f))
        p.curveTo(x(-1f), y(-0.85f), x(-0.45f), y(-1f), x(0f), y(-0.55f))
        p.curveTo(x(0.45f), y(-1f), x(1f), y(-0.85f), x(1f), y(-0.35f))
        p.curveTo(x(1f), y(0.2f), x(0.15f), y(0.8f), x(0f), y(0.95f))
        p.closePath()
        g.paint = GradientPaint(0f, ey - h / 2f, awt(lighten(c, 0.5f)), 0f, ey + h / 2f, awt(c))
        g.fill(p)
        g.paint = awt(withAlpha(0xFFFFFFFF.toInt(), 0.85f * dim))
        g.fill(Ellipse2D.Float(x(-0.62f) - w * 0.07f, y(-0.5f) - h * 0.09f, w * 0.14f, h * 0.18f))
        g.composite = old
    }

    /** Gota de sudor (calor): nace en la sien, arriba y por fuera del ojo, y resbala. Siempre azul claro. */
    private fun drawSweat(
        g: Graphics2D, side: Int, ex: Float, ey: Float, ew: Float, eh: Float, t: Float, dim: Float
    ) {
        val dir = if (side == 0) -1f else 1f
        val alpha = (4f * t * (1f - t)).coerceIn(0f, 1f)
        if (alpha <= 0.02f) return
        val tx = ex + dir * ew * 0.66f
        val ty = ey - eh * 0.55f + t * eh * 1.0f
        val dw = ew * 0.26f
        val dh = ew * 0.44f
        val old = g.composite
        g.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha * 0.95f)
        val drop = Path2D.Float()
        drop.moveTo(tx.toDouble(), (ty - dh * 0.7f).toDouble())
        drop.curveTo((tx + dw * 0.2f).toDouble(), (ty - dh * 0.3f).toDouble(), (tx + dw).toDouble(), ty.toDouble(), tx.toDouble(), (ty + dh * 0.55f).toDouble())
        drop.curveTo((tx - dw).toDouble(), ty.toDouble(), (tx - dw * 0.2f).toDouble(), (ty - dh * 0.3f).toDouble(), tx.toDouble(), (ty - dh * 0.7f).toDouble())
        g.paint = awt(withAlpha(scaleColor(0xFFE6F7FF.toInt(), dim), 1f))
        g.fill(drop)
        g.paint = awt(withAlpha(scaleColor(0xFF2E7FC0.toInt(), dim), 1f))
        g.stroke = BasicStroke(ew * 0.03f)
        g.draw(drop)
        g.paint = awt(withAlpha(0xFFFFFFFF.toInt(), 0.85f))
        g.fill(Ellipse2D.Float(tx - dw * 0.5f, ty - dh * 0.15f, dw * 0.35f, dh * 0.3f))
        g.composite = old
    }

    /** Lágrima que cae por el lado exterior del ojo; [t] es el progreso 0..1. */
    private fun drawTear(
        g: Graphics2D, side: Int, ex: Float, ey: Float, ew: Float, eh: Float, t: Float, col: Int, dim: Float
    ) {
        val dir = if (side == 0) -1f else 1f
        val alpha = (4f * t * (1f - t)).coerceIn(0f, 1f)
        if (alpha <= 0.02f) return
        val tx = ex + dir * ew * 0.26f
        val ty = ey + eh * 0.30f + t * eh * 0.75f
        val dw = ew * 0.17f
        val dh = ew * 0.28f
        val old = g.composite
        g.composite = AlphaComposite.getInstance(AlphaComposite.SRC_OVER, alpha * 0.9f)
        val drop = Path2D.Float()
        drop.moveTo(tx.toDouble(), (ty - dh * 0.7f).toDouble())
        drop.curveTo((tx + dw * 0.2f).toDouble(), (ty - dh * 0.3f).toDouble(), (tx + dw).toDouble(), ty.toDouble(), tx.toDouble(), (ty + dh * 0.55f).toDouble())
        drop.curveTo((tx - dw).toDouble(), ty.toDouble(), (tx - dw * 0.2f).toDouble(), (ty - dh * 0.3f).toDouble(), tx.toDouble(), (ty - dh * 0.7f).toDouble())
        g.paint = awt(withAlpha(lighten(scaleColor(col, dim), 0.55f), 1f))
        g.fill(drop)
        g.paint = awt(withAlpha(0xFFFFFFFF.toInt(), 0.8f))
        g.fill(Ellipse2D.Float(tx - dw * 0.5f, ty - dh * 0.15f, dw * 0.35f, dh * 0.3f))
        g.composite = old
    }

    private fun drawEyeShape(
        g: Graphics2D, side: Int, ex: Float, ey: Float, ew: Float, eh: Float, fullH: Float,
        pose: Pose, style: EyeStyle, col: Int, dim: Float
    ) {
        val glow = pose.glow.coerceIn(0.3f, 2.5f)

        // Ojo cerrado: arco suave
        if (eh < fullH * 0.07f) {
            g.color = awt(withAlpha(col, 0.9f))
            g.stroke = BasicStroke(ew * 0.07f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
            val p = Path2D.Float()
            p.moveTo((ex - ew * 0.42f).toDouble(), ey.toDouble())
            p.quadTo(ex.toDouble(), (ey + ew * 0.32f).toDouble(), (ex + ew * 0.42f).toDouble(), ey.toDouble())
            g.draw(p)
            return
        }

        // Halo
        val haloR = ew * 1.35f
        g.paint = RadialGradientPaint(
            ex, ey, haloR, floatArrayOf(0f, 1f),
            arrayOf(awt(withAlpha(col, (0.26f * glow).coerceAtMost(0.6f))), awt(withAlpha(col, 0f)))
        )
        g.fill(Ellipse2D.Float(ex - haloR, ey - haloR, haloR * 2, haloR * 2))

        // Forma base
        val left = ex - ew / 2f
        val right = ex + ew / 2f
        val top = ey - eh / 2f
        val bottom = ey + eh / 2f
        val minSide = min(ew, eh)
        val radius = when (style) {
            EyeStyle.SOFT -> minSide * 0.42f
            EyeStyle.PILL -> minSide * 0.5f
            EyeStyle.PIXEL -> minSide * 0.1f
            EyeStyle.RING -> minSide * 0.42f
        }
        val eye = Area(RoundRectangle2D.Float(left, top, ew, eh, radius * 2, radius * 2))

        // Párpados: se restan de la forma (bordes limpios)
        if (abs(pose.tilt) > 0.02f) {
            val k = eh * 0.6f
            val innerY = top + max(pose.tilt, 0f) * k
            val outerY = top + max(-pose.tilt, 0f) * k
            val leftY = if (side == 0) outerY else innerY
            val rightY = if (side == 0) innerY else outerY
            val cut = Path2D.Float()
            cut.moveTo((left - 2f).toDouble(), (top - eh).toDouble())
            cut.lineTo((right + 2f).toDouble(), (top - eh).toDouble())
            cut.lineTo((right + 2f).toDouble(), rightY.toDouble())
            cut.lineTo((left - 2f).toDouble(), leftY.toDouble())
            cut.closePath()
            eye.subtract(Area(cut))
        }
        if (pose.lidTop > 0.02f) {
            val lid = top + pose.lidTop.coerceAtMost(0.9f) * eh
            eye.subtract(Area(Rectangle2D.Float(left - 2f, top - eh, ew + 4f, lid - (top - eh))))
        }
        if (pose.lowerLid > 0.02f) {
            val domeTop = bottom - pose.lowerLid.coerceAtMost(1.2f) * eh * 0.55f
            eye.subtract(Area(Ellipse2D.Float(left - ew * 0.25f, domeTop, ew * 1.5f, bottom + eh * 0.9f - domeTop)))
        }
        if (eye.isEmpty) return

        // Relleno
        if (style == EyeStyle.RING) {
            g.paint = awt(withAlpha(col, 0.10f))
            g.fill(eye)
            g.paint = awt(col)
            g.stroke = BasicStroke(ew * 0.09f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND)
            g.draw(eye)
        } else {
            g.paint = GradientPaint(0f, top, awt(lighten(col, 0.45f)), 0f, bottom, awt(col))
            g.fill(eye)
        }

        // Iris luminoso y reflejos (recortados a la forma del ojo)
        val oldClip = g.clip
        g.clip(eye)
        val lx = pose.lookX.coerceIn(-1f, 1f)
        val ly = pose.lookY.coerceIn(-1f, 1f)
        val irisX = ex + lx * ew * 0.18f
        val irisY = ey + ly * eh * 0.12f
        val irisR = ew * 0.6f
        g.paint = RadialGradientPaint(
            irisX, irisY, irisR, floatArrayOf(0f, 1f),
            arrayOf(awt(withAlpha(0xFFFFFFFF.toInt(), 0.30f * min(glow, 1.5f) * dim)), awt(withAlpha(0xFFFFFFFF.toInt(), 0f)))
        )
        g.fill(Ellipse2D.Float(irisX - irisR, irisY - irisR, irisR * 2, irisR * 2))

        g.paint = awt(withAlpha(0xFFFFFFFF.toInt(), min(0.9f * glow, 1f) * dim))
        val hx = ex - ew * 0.18f + lx * ew * 0.08f
        val hy = ey - eh * 0.22f + ly * eh * 0.05f
        g.fill(Ellipse2D.Float(hx - ew * 0.08f, hy - ew * 0.10f, ew * 0.16f, ew * 0.20f))
        g.paint = awt(withAlpha(0xFFFFFFFF.toInt(), 0.5f * dim))
        val h2x = ex + ew * 0.2f + lx * ew * 0.05f
        val h2y = ey + eh * 0.2f + ly * eh * 0.04f
        g.fill(Ellipse2D.Float(h2x - ew * 0.035f, h2y - ew * 0.035f, ew * 0.07f, ew * 0.07f))
        g.clip = oldClip
    }

    private fun drawZs(
        g: Graphics2D, w: Float, h: Float, cx: Float, cy: Float, eyeW: Float, sep: Float,
        col: Int, time: Float, sleepAmt: Float
    ) {
        for (i in 0 until 3) {
            val p = ((time * 0.22f) + i / 3f) % 1f
            val alpha = sin(p * Math.PI.toFloat()) * 0.55f * ((sleepAmt - 0.5f) * 2f).coerceIn(0f, 1f)
            if (alpha <= 0.01f) continue
            g.color = awt(withAlpha(col, alpha))
            g.font = Font(Font.SANS_SERIF, Font.BOLD, (eyeW * (0.2f + 0.1f * p)).toInt().coerceAtLeast(8))
            val x = cx + sep + eyeW * 0.55f + p * eyeW * 0.5f
            val y = cy - eyeW * 0.55f - p * h * 0.09f
            g.drawString("z", x, y)
        }
    }

    companion object {
        fun awt(argb: Int) = Color(argb, true)

        private fun a(c: Int) = (c ushr 24) and 0xFF
        private fun r(c: Int) = (c shr 16) and 0xFF
        private fun gg(c: Int) = (c shr 8) and 0xFF
        private fun b(c: Int) = c and 0xFF
        private fun argb(a: Int, r: Int, g: Int, b: Int) = (a shl 24) or (r shl 16) or (g shl 8) or b

        fun withAlpha(color: Int, alpha: Float): Int =
            argb((a(color) * alpha.coerceIn(0f, 1f)).toInt(), r(color), gg(color), b(color))

        fun scaleColor(color: Int, k: Float): Int {
            val kk = k.coerceIn(0f, 1.2f)
            return argb(
                a(color),
                (r(color) * kk).toInt().coerceIn(0, 255),
                (gg(color) * kk).toInt().coerceIn(0, 255),
                (b(color) * kk).toInt().coerceIn(0, 255)
            )
        }

        fun mix(c1: Int, c2: Int, k: Float): Int {
            fun m(x: Int, y: Int) = (x + (y - x) * k).toInt().coerceIn(0, 255)
            return argb(m(a(c1), a(c2)), m(r(c1), r(c2)), m(gg(c1), gg(c2)), m(b(c1), b(c2)))
        }

        fun lighten(color: Int, amount: Float): Int {
            fun l(v: Int) = (v + (255 - v) * amount).toInt().coerceIn(0, 255)
            return argb(a(color), l(r(color)), l(gg(color)), l(b(color)))
        }

        fun aurora(time: Float): Int {
            val rgb = Color.HSBtoRGB(((time * 18f) % 360f) / 360f, 0.55f, 1f)
            return rgb or (0xFF shl 24)
        }
    }
}
