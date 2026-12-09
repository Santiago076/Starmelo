package app.lumen.ui

import app.lumen.LumenApp
import app.lumen.creature.BodyMode
import app.lumen.creature.EyeRenderer
import app.lumen.creature.StarBody
import app.lumen.creature.PetEvent
import java.awt.Color
import java.awt.Dimension
import java.awt.Font
import java.awt.Graphics
import java.awt.Graphics2D
import java.awt.RenderingHints
import java.awt.event.MouseAdapter
import java.awt.event.MouseEvent
import javax.swing.JPanel
import javax.swing.Timer
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

/**
 * La criatura a pantalla completa: dibuja los ojos y traduce el ratón a eventos.
 * No tiene botones: el clic derecho abre el menú.
 */
class CreaturePanel(private val app: LumenApp, private val onContextMenu: (MouseEvent) -> Unit) : JPanel() {

    private val renderer = EyeRenderer()
    private val star = StarBody()
    private var last = System.nanoTime()
    private var clockSec = 0f
    private val timer: Timer

    // Mensaje temporal inferior (desbloqueos, avisos)
    private var caption: String? = null
    private var captionLeft = 0f

    // Gestos del ratón
    private var downX = 0
    private var downY = 0
    private var lastX = 0
    private var lastY = 0
    private var path = 0f
    private var longFired = false
    private var pressed = false
    private var caressDist = 0f
    private val samples = ArrayDeque<Triple<Long, Int, Int>>()
    private var lastMoveEvent = 0L
    private var lastMouseActivity = System.nanoTime()
    private var cursorHidden = false

    private val longPress = Timer(550) {
        if (pressed && path < 12f) {
            longFired = true
            app.brain.event(PetEvent.LongPressStart(overEyes(downX, downY)))
        }
    }.also { it.isRepeats = false }

    /** Quién arrastra la ventana en modo flotante (Alt + arrastrar). */
    var dragWindow: ((dx: Int, dy: Int) -> Unit)? = null
    /** Se avisa al terminar de arrastrar la ventana (para guardar su posición). */
    var onDragEnd: (() -> Unit)? = null
    /** Rueda del ratón en modo flotante: cambia el tamaño de la figura (+1 / -1). */
    var onResizeStep: ((Int) -> Unit)? = null
    var hideCursorIdle = false
    /** Con true no se pinta fondo: la ventana es transparente y solo se ve la figura. */
    var transparentBg = false
        set(v) { field = v; isOpaque = !v; repaint() }
    /** Estrella fijada: arrastrar acaricia; solo Alt + arrastrar la mueve. */
    var windowLocked = false
    private var winDragging = false
    private var moveGesture = false
    private var pressScreenX = 0
    private var pressScreenY = 0

    init {
        background = Color.BLACK
        isOpaque = true
        preferredSize = Dimension(960, 600)
        isFocusable = true
        app.notify = { showCaption(it) }

        val mouse = object : MouseAdapter() {
            override fun mousePressed(e: MouseEvent) {
                requestFocusInWindow()
                touchActivity()
                if (e.isPopupTrigger) { onContextMenu(e); return }
                if (e.button != MouseEvent.BUTTON1) return
                winDragging = false
                moveGesture = dragWindow != null && (!windowLocked || e.isAltDown)
                pressScreenX = e.xOnScreen; pressScreenY = e.yOnScreen
                pressed = true; longFired = false; path = 0f; caressDist = 0f
                downX = e.x; downY = e.y; lastX = e.x; lastY = e.y
                samples.clear(); samples.addLast(Triple(System.nanoTime(), e.x, e.y))
                app.brain.event(PetEvent.FingerDown(nx(e.x), ny(e.y)))
                longPress.restart()
            }

            override fun mouseDragged(e: MouseEvent) {
                touchActivity()
                if (!pressed) return
                val mover = dragWindow
                if (mover != null && moveGesture) {
                    // Modo flotante: mantener pulsado y arrastrar mueve la figura por todo el escritorio.
                    // Se usan coordenadas de pantalla, porque la ventana se mueve bajo el cursor.
                    if (!winDragging) {
                        if (hypot((e.xOnScreen - pressScreenX).toFloat(), (e.yOnScreen - pressScreenY).toFloat()) < 6f) return
                        winDragging = true
                        longPress.stop()
                        path = 99f
                        pressScreenX = e.xOnScreen; pressScreenY = e.yOnScreen
                        return
                    }
                    mover(e.xOnScreen - pressScreenX, e.yOnScreen - pressScreenY)
                    pressScreenX = e.xOnScreen; pressScreenY = e.yOnScreen
                    return
                }
                val d = hypot((e.x - lastX).toFloat(), (e.y - lastY).toFloat())
                path += d
                lastX = e.x; lastY = e.y
                val now = System.nanoTime()
                samples.addLast(Triple(now, e.x, e.y))
                while (samples.size > 2 && now - samples.first().first > 120_000_000L) samples.removeFirst()
                app.brain.event(PetEvent.FingerMove(nx(e.x), ny(e.y)))
                if (path > 12f && !longFired) {
                    longPress.stop()
                    if ((overEyes(e.x, e.y) || overBody(e.x, e.y)) && speedPxPerSec() < 900f) {
                        caressDist += d
                        if (caressDist > 70f) {
                            caressDist = 0f
                            app.brain.event(PetEvent.Caress((0.5f + speedPxPerSec() / 900f).coerceIn(0.4f, 1.2f)))
                        }
                    }
                }
            }

            override fun mouseReleased(e: MouseEvent) {
                if (e.isPopupTrigger) { onContextMenu(e); return }
                longPress.stop()
                if (!pressed) return
                pressed = false
                if (winDragging) {
                    winDragging = false
                    if (longFired) app.brain.event(PetEvent.LongPressEnd)
                    onDragEnd?.invoke()
                } else if (longFired) {
                    app.brain.event(PetEvent.LongPressEnd)
                } else if (path < 12f) {
                    if (e.clickCount >= 2) app.brain.event(PetEvent.DoubleTap)
                    else app.brain.event(PetEvent.Tap(overEyes(e.x, e.y)))
                } else {
                    val sp = speedPxPerSec()
                    if (sp > 1400f) {
                        val a = samples.first()
                        val b = samples.last()
                        val dx = (b.second - a.second).toFloat()
                        val dy = (b.third - a.third).toFloat()
                        val len = hypot(dx, dy).coerceAtLeast(1f)
                        app.brain.event(PetEvent.Swipe(dx / len, dy / len, sp / 1000f))
                    }
                }
                app.brain.event(PetEvent.FingerUp)
            }

            override fun mouseMoved(e: MouseEvent) {
                touchActivity()
                val now = System.nanoTime()
                if (now - lastMoveEvent > 33_000_000L) {
                    lastMoveEvent = now
                    app.brain.event(PetEvent.FingerMove(nx(e.x), ny(e.y)))
                }
            }
        }
        addMouseListener(mouse)
        addMouseMotionListener(mouse)
        addMouseWheelListener { e ->
            // preciseWheelRotation también cubre ruedas suaves y touchpads (wheelRotation sería 0)
            val r = e.preciseWheelRotation
            if (r != 0.0) onResizeStep?.invoke(if (r < 0.0) 1 else -1)
        }

        timer = Timer(8) { tick() }
        timer.isCoalesce = true
        timer.start()
    }

    fun showCaption(text: String) {
        caption = text
        captionLeft = 4.5f
    }

    fun stop() = timer.stop()

    // ───────────────────────── bucle ─────────────────────────

    private fun tick() {
        val now = System.nanoTime()
        val elapsed = (now - last) / 1e9f
        val asleep = app.brain.asleep
        val minInterval = when {
            app.background -> 0.066f      // ~15 fps en segundo plano
            asleep -> 0.033f              // ~30 fps durmiendo
            else -> 0.0125f               // hasta ~80 Hz (el límite real lo pone el monitor)
        }
        if (elapsed < minInterval) return
        last = now
        clockSec += elapsed
        app.tick(elapsed)
        if (captionLeft > 0f) captionLeft -= elapsed

        if (hideCursorIdle && !cursorHidden && now - lastMouseActivity > 3_000_000_000L) {
            cursor = java.awt.Toolkit.getDefaultToolkit().createCustomCursor(
                java.awt.image.BufferedImage(1, 1, java.awt.image.BufferedImage.TYPE_INT_ARGB),
                java.awt.Point(0, 0), "none"
            )
            cursorHidden = true
        }
        repaint()
    }

    private fun touchActivity() {
        lastMouseActivity = System.nanoTime()
        if (cursorHidden) {
            cursor = java.awt.Cursor.getDefaultCursor()
            cursorHidden = false
        }
    }

    // ───────────────────────── dibujo ─────────────────────────

    override fun paintComponent(g0: Graphics) {
        val g = g0 as Graphics2D
        val f = app.brain.frame
        val s = app.settings
        val dim = if (s.ambientDim) 1f - 0.5f * f.sleepAmt else 1f
        // Deriva lenta de la imagen mientras duerme, para no quemar pantallas OLED
        val drift = f.sleepAmt * 14f
        val dx = drift * sin(f.time / 37f)
        val dy = drift * sin(f.time / 53f + 1f)
        if (transparentBg) {
            // Ventana con transparencia real (RGBA): se borra a alfa 0 y solo se dibuja la figura.
            val oc = g.composite
            g.composite = java.awt.AlphaComposite.Clear
            g.fillRect(0, 0, width, height)
            g.composite = oc
        }
        if (isStar()) {
            if (!transparentBg) {
                g.color = Color.BLACK
                g.fillRect(0, 0, width, height)
            }
            star.draw(
                g, width.toFloat(), height.toFloat(), f.pose, f.time, s.style(), s.color(),
                sleepAmt = f.sleepAmt, dim = dim, driftX = dx * 0.5f, driftY = dy * 0.5f,
                floorShadow = !transparentBg
            )
        } else {
            renderer.draw(
                g, width.toFloat(), height.toFloat(), f.pose, f.time, s.style(), s.color(),
                sleepAmt = f.sleepAmt, dim = dim, driftX = dx, driftY = dy,
                fillBackground = !transparentBg
            )
        }
        drawCaption(g)
    }

    private fun drawCaption(g: Graphics2D) {
        val text = caption ?: return
        if (captionLeft <= 0f) return
        val alpha = min(1f, captionLeft / 0.8f) * min(1f, (4.5f - captionLeft) / 0.4f + 0.01f)
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON)
        var size = (height * 0.032f).toInt().coerceIn(12, 28)
        g.font = Font(Font.SANS_SERIF, Font.PLAIN, size)
        var fm = g.fontMetrics
        while (fm.stringWidth(text) > width - 16 && size > 9) {
            size--; g.font = Font(Font.SANS_SERIF, Font.PLAIN, size); fm = g.fontMetrics
        }
        val col = s(app.settings)
        val a = alpha.coerceIn(0f, 1f)
        val tw = fm.stringWidth(text)
        val tx = ((width - tw) / 2).coerceAtLeast(2)
        val ty = (height * 0.92f).toInt()
        if (transparentBg) {
            // Sobre fondo transparente se necesita una pastilla oscura para que el texto se lea.
            g.color = Color(0, 0, 0, (170 * a).toInt())
            g.fillRoundRect(tx - 8, ty - fm.ascent - 3, tw + 16, fm.height + 6, 14, 14)
        }
        g.color = Color(col.red, col.green, col.blue, (230 * a).toInt())
        g.drawString(text, tx, ty)
    }

    private fun s(settings: app.lumen.data.Settings): Color {
        val c = settings.color()
        return if (c.argb == 0) Color.WHITE else Color(c.argb, true)
    }

    // ───────────────────────── geometría ─────────────────────────

    /** La figura flotante siempre es la estrella; la opción «solo ojos» aplica a la ventana normal. */
    private fun isStar() = transparentBg || app.settings.body() == BodyMode.STAR

    private fun eyeCenterX() = if (isStar()) star.layout(width.toFloat(), height.toFloat()).screenCx else width / 2f
    private fun eyeCenterY() = if (isStar()) star.layout(width.toFloat(), height.toFloat()).screenCy else height * 0.46f

    private fun refX() = if (isStar()) star.layout(width.toFloat(), height.toFloat()).screenSize * 0.6f else width * 0.3f
    private fun refY() = if (isStar()) star.layout(width.toFloat(), height.toFloat()).screenSize * 0.6f else height * 0.3f

    private fun nx(x: Int) = ((x - eyeCenterX()) / refX()).coerceIn(-1f, 1f)
    private fun ny(y: Int) = ((y - eyeCenterY()) / refY()).coerceIn(-1f, 1f)

    private fun overEyes(x: Int, y: Int): Boolean {
        if (isStar()) {
            val l = star.layout(width.toFloat(), height.toFloat())
            return hypot(x - l.screenCx, y - l.screenCy) < l.screenSize / 2f
        }
        val eyeW = min(width * 0.22f, height * 0.30f)
        val sep = min(width * 0.17f, height * 0.24f)
        val halfW = sep + eyeW * 0.65f
        val halfH = eyeW * 1.35f * 0.65f
        return abs(x - eyeCenterX()) < halfW && abs(y - eyeCenterY()) < halfH
    }

    /** En modo estrella, el cuerpo entero se puede acariciar (no solo la pantalla). */
    private fun overBody(x: Int, y: Int): Boolean {
        if (!isStar()) return false
        val l = star.layout(width.toFloat(), height.toFloat())
        return hypot(x - l.cx, y - l.cy) < l.outer * 1.05f
    }

    private fun speedPxPerSec(): Float {
        if (samples.size < 2) return 0f
        val a = samples.first()
        val b = samples.last()
        val dt = (b.first - a.first) / 1e9f
        if (dt <= 0.001f) return 0f
        return hypot((b.second - a.second).toFloat(), (b.third - a.third).toFloat()) / dt
    }
}
