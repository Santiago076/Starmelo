package app.lumen.ui

import app.lumen.LumenApp
import app.lumen.creature.Appearances
import app.lumen.creature.EyeRenderer
import app.lumen.creature.EyeStyle
import java.awt.Color
import java.awt.Dimension
import java.awt.GraphicsEnvironment
import java.awt.MenuItem
import java.awt.PopupMenu
import java.awt.SystemTray
import java.awt.TrayIcon
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import java.awt.event.KeyEvent
import java.awt.event.MouseEvent
import java.awt.event.WindowAdapter
import java.awt.event.WindowEvent
import java.awt.image.BufferedImage
import javax.swing.JCheckBoxMenuItem
import javax.swing.JComponent
import javax.swing.JFrame
import javax.swing.JMenuItem
import javax.swing.JPopupMenu
import javax.swing.KeyStroke
import javax.swing.WindowConstants

enum class Mode { NORMAL, COMPACT, FULLSCREEN }

private const val MIN_FLOAT = 160
private const val MAX_FLOAT = 800

/** Ventana principal: normal, flotante sin bordes o pantalla completa; bandeja del sistema. */
class MainWindow(private val app: LumenApp) {

    private var frame = JFrame("Lumen")
    private val panel = CreaturePanel(app) { showMenu(it) }
    private var mode = Mode.NORMAL
    private var settingsDialog: SettingsDialog? = null
    private var tray: TrayIcon? = null
    private var deactivatedAt = 0L

    init {
        app.floatResizer = { setFloatSize(it) }
        installTray()
        build(when {
            app.settings.floating -> Mode.COMPACT
            app.settings.fullscreen -> Mode.FULLSCREEN
            else -> Mode.NORMAL
        })
        if (app.firstRun) panel.showCaption("Clic derecho para ajustes · Pasa el cursor y te seguirá con la mirada")
    }

    // ───────────────────────── ventana ─────────────────────────

    private fun build(newMode: Mode) {
        val old = frame
        val bounds = old.bounds
        val wasVisible = old.isVisible
        val device = GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice
        if (mode == Mode.FULLSCREEN) device.fullScreenWindow = null
        old.isVisible = false
        old.dispose()

        val f = JFrame("Lumen")
        frame = f
        mode = newMode
        f.defaultCloseOperation = WindowConstants.DO_NOTHING_ON_CLOSE
        f.iconImage = trayImage(64)
        f.isUndecorated = newMode != Mode.NORMAL
        panel.hideCursorIdle = newMode == Mode.FULLSCREEN

        // Modo flotante: sin bordes ni barra de título y con fondo transparente (RGBA real).
        // Si el sistema no admite ventanas translúcidas, se usa un fondo negro como alternativa.
        var transparent = false
        if (newMode == Mode.COMPACT && translucencySupported()) {
            try {
                f.background = Color(0, 0, 0, 0)
                transparent = true
            } catch (_: Exception) { transparent = false }
        }
        if (!transparent) f.background = Color.BLACK
        f.contentPane.background = if (transparent) Color(0, 0, 0, 0) else Color.BLACK
        (f.contentPane as JComponent).isOpaque = !transparent
        panel.transparentBg = transparent
        panel.windowLocked = app.settings.floatLocked
        panel.dragWindow = if (newMode == Mode.COMPACT) { dx, dy -> moveFloating(dx, dy) } else null
        panel.onDragEnd = if (newMode == Mode.COMPACT) { { saveFloatPosition() } } else null
        panel.onResizeStep = if (newMode == Mode.COMPACT) { step -> resizeFloating(step) } else null
        f.contentPane.add(panel)

        when (newMode) {
            Mode.NORMAL -> {
                val s = app.settings
                f.size = if (wasVisible && old.width > 0 && mode != Mode.NORMAL) Dimension(s.windowW, s.windowH) else Dimension(s.windowW, s.windowH)
                if (s.windowX >= 0 && s.windowY >= 0) f.setLocation(s.windowX, s.windowY) else f.setLocationRelativeTo(null)
            }
            Mode.COMPACT -> {
                val size = app.settings.floatSize.coerceIn(MIN_FLOAT, MAX_FLOAT)
                f.size = Dimension(size, size)
                val saved = app.settings
                if (saved.floatX != Int.MIN_VALUE && isVisibleOnScreens(saved.floatX, saved.floatY, size)) {
                    f.setLocation(saved.floatX, saved.floatY)
                } else {
                    // Primera vez (o el monitor ya no está): esquina inferior derecha del escritorio.
                    val gc = device.defaultConfiguration
                    val b = gc.bounds
                    val ins = java.awt.Toolkit.getDefaultToolkit().getScreenInsets(gc)
                    f.setLocation(b.x + b.width - ins.right - size - 40, b.y + b.height - ins.bottom - size - 40)
                }
            }
            Mode.FULLSCREEN -> f.bounds = device.defaultConfiguration.bounds
        }
        f.isAlwaysOnTop = app.settings.alwaysOnTop || newMode == Mode.COMPACT

        bindKeys(f.rootPane)
        f.addWindowListener(object : WindowAdapter() {
            override fun windowClosing(e: WindowEvent) = onCloseRequested()
            override fun windowActivated(e: WindowEvent) {
                app.background = false
                if (deactivatedAt > 0) {
                    val away = (System.currentTimeMillis() - deactivatedAt) / 1000L
                    if (away > 20) app.onActivated(away)
                }
                deactivatedAt = 0
            }
            override fun windowDeactivated(e: WindowEvent) {
                deactivatedAt = System.currentTimeMillis()
                app.saveNow()
            }
            override fun windowIconified(e: WindowEvent) { app.background = true }
            override fun windowDeiconified(e: WindowEvent) { app.background = false }
        })
        f.addComponentListener(object : ComponentAdapter() {
            override fun componentMoved(e: ComponentEvent) {
                if (!f.isShowing) return
                app.onWindowMoved(f.x, f.y)
                if (mode == Mode.NORMAL) { app.settings.windowX = f.x; app.settings.windowY = f.y }
                if (mode == Mode.COMPACT) { app.settings.floatX = f.x; app.settings.floatY = f.y }
            }
            override fun componentResized(e: ComponentEvent) {
                if (mode == Mode.NORMAL && f.isShowing && f.extendedState == JFrame.NORMAL) {
                    app.settings.windowW = f.width; app.settings.windowH = f.height
                }
            }
        })

        f.isVisible = true
        if (newMode == Mode.FULLSCREEN) device.fullScreenWindow = f
        app.settings.fullscreen = newMode == Mode.FULLSCREEN
        app.settings.floating = newMode == Mode.COMPACT
        if (newMode == Mode.COMPACT) { app.settings.floatX = f.x; app.settings.floatY = f.y }
        panel.requestFocusInWindow()
    }

    private fun bindKeys(root: javax.swing.JRootPane) {
        val im = root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
        val am = root.actionMap
        fun bind(key: Int, name: String, action: () -> Unit) {
            im.put(KeyStroke.getKeyStroke(key, 0), name)
            am.put(name, object : javax.swing.AbstractAction() {
                override fun actionPerformed(e: java.awt.event.ActionEvent) = action()
            })
        }
        bind(KeyEvent.VK_F11, "fs") { toggleFullscreen() }
        bind(KeyEvent.VK_F2, "settings") { openSettings() }
        for ((k, n) in listOf(KeyEvent.VK_ADD to "bigA", KeyEvent.VK_PLUS to "bigB", KeyEvent.VK_EQUALS to "bigC")) {
            bind(k, n) { if (mode == Mode.COMPACT) resizeFloating(1) }
        }
        for ((k, n) in listOf(KeyEvent.VK_SUBTRACT to "smallA", KeyEvent.VK_MINUS to "smallB")) {
            bind(k, n) { if (mode == Mode.COMPACT) resizeFloating(-1) }
        }
        bind(KeyEvent.VK_ESCAPE, "esc") { if (mode != Mode.NORMAL) build(Mode.NORMAL) }
    }

    // ───────────────────────── modo flotante ─────────────────────────

    private fun translucencySupported(): Boolean = try {
        GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice
            .isWindowTranslucencySupported(java.awt.GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT)
    } catch (_: Exception) { false }

    /** Rectángulo que cubre todos los monitores. */
    private fun desktopBounds(): java.awt.Rectangle {
        var r: java.awt.Rectangle? = null
        for (d in GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices) {
            val b = d.defaultConfiguration.bounds
            r = r?.union(b) ?: java.awt.Rectangle(b)
        }
        return r ?: java.awt.Rectangle(0, 0, 1920, 1080)
    }

    /** ¿Queda una parte razonable de la ventana sobre algún monitor? */
    private fun isVisibleOnScreens(x: Int, y: Int, size: Int): Boolean {
        val win = java.awt.Rectangle(x, y, size, size)
        val need = (size / 3).coerceAtLeast(60)
        return GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.any {
            val i = win.intersection(it.defaultConfiguration.bounds)
            i.width >= need && i.height >= need
        }
    }

    /** Mueve la figura flotante; puede llegar hasta las esquinas del escritorio. */
    private fun moveFloating(dx: Int, dy: Int) {
        val d = desktopBounds()
        val nx = (frame.x + dx).coerceIn(d.x, (d.x + d.width - frame.width).coerceAtLeast(d.x))
        val ny = (frame.y + dy).coerceIn(d.y, (d.y + d.height - frame.height).coerceAtLeast(d.y))
        frame.setLocation(nx, ny)
    }

    private fun saveFloatPosition() {
        app.settings.floatX = frame.x; app.settings.floatY = frame.y
        app.saveNow()
    }

    /** Rueda, teclas +/- o menú: agranda o reduce la figura un 10 % por paso, manteniendo su centro. */
    private fun resizeFloating(step: Int) {
        val old = frame.width
        val delta = (old * 0.10f).toInt().coerceAtLeast(16)
        setFloatSize(old + step * delta)
    }

    /** Pone la figura flotante a un tamaño concreto (160–800 px), manteniendo su centro. */
    fun setFloatSize(requested: Int) {
        if (mode != Mode.COMPACT) { app.settings.floatSize = requested.coerceIn(MIN_FLOAT, MAX_FLOAT); return }
        val old = frame.width
        val size = requested.coerceIn(MIN_FLOAT, MAX_FLOAT)
        app.settings.floatSize = size
        if (size == old) return
        val cx = frame.x + old / 2
        val cy = frame.y + old / 2
        val d = desktopBounds()
        val nx = (cx - size / 2).coerceIn(d.x, (d.x + d.width - size).coerceAtLeast(d.x))
        val ny = (cy - size / 2).coerceIn(d.y, (d.y + d.height - size).coerceAtLeast(d.y))
        frame.setBounds(nx, ny, size, size)
        saveFloatPosition()
    }

    fun toggleFullscreen() = build(if (mode == Mode.FULLSCREEN) Mode.NORMAL else Mode.FULLSCREEN)
    fun toggleCompact() = build(if (mode == Mode.COMPACT) Mode.NORMAL else Mode.COMPACT)

    private fun onCloseRequested() {
        if (app.settings.trayOnClose && tray != null) {
            frame.isVisible = false
            app.background = true
            app.saveNow()
        } else quit()
    }

    fun quit() {
        if (mode == Mode.COMPACT) { app.settings.floatX = frame.x; app.settings.floatY = frame.y }
        panel.stop()
        app.shutdown()
        tray?.let { SystemTray.getSystemTray().remove(it) }
        frame.dispose()
        System.exit(0)
    }

    fun showWindow() {
        frame.isVisible = true
        frame.extendedState = JFrame.NORMAL
        frame.toFront()
        app.background = false
    }

    // ───────────────────────── menús ─────────────────────────

    private fun showMenu(e: MouseEvent) {
        val m = JPopupMenu()
        m.add(JMenuItem("Ajustes…  (F2)").also { it.addActionListener { openSettings() } })
        m.add(JMenuItem(if (mode == Mode.FULLSCREEN) "Salir de pantalla completa  (F11)" else "Pantalla completa  (F11)")
            .also { it.addActionListener { toggleFullscreen() } })
        m.add(JMenuItem(if (mode == Mode.COMPACT) "Volver a ventana normal" else "Estrella flotante (arrastrable)")
            .also { it.addActionListener { toggleCompact() } })
        if (mode == Mode.COMPACT) {
            val lockItem = JCheckBoxMenuItem("Fijar la estrella (para acariciarla)", app.settings.floatLocked)
            lockItem.addActionListener {
                app.settings.floatLocked = lockItem.isSelected
                panel.windowLocked = lockItem.isSelected
                app.notify?.invoke(if (lockItem.isSelected) "Estrella fija: arrástrala para acariciarla (Alt + arrastrar la mueve)" else "Estrella suelta: arrástrala para moverla")
                app.saveNow()
            }
            m.add(lockItem)
        }
        if (mode == Mode.COMPACT) {
            val sizeMenu = javax.swing.JMenu("Tamaño de la estrella")
            sizeMenu.add(JMenuItem("Más grande   (+  o rueda hacia arriba)").also { it.addActionListener { resizeFloating(1) } })
            sizeMenu.add(JMenuItem("Más pequeña  (−  o rueda hacia abajo)").also { it.addActionListener { resizeFloating(-1) } })
            sizeMenu.addSeparator()
            for ((label, px) in listOf("Pequeña" to 200, "Mediana" to 320, "Grande" to 480, "Enorme" to 700)) {
                sizeMenu.add(JMenuItem("$label ($px px)").also { it.addActionListener { setFloatSize(px) } })
            }
            m.add(sizeMenu)
        }
        val topItem = JCheckBoxMenuItem("Siempre encima", app.settings.alwaysOnTop)
        topItem.addActionListener {
            app.settings.alwaysOnTop = topItem.isSelected
            frame.isAlwaysOnTop = topItem.isSelected || mode == Mode.COMPACT
            app.saveNow()
        }
        m.add(topItem)
        m.addSeparator()
        m.add(JMenuItem("Salir").also { it.addActionListener { quit() } })
        m.show(e.component, e.x, e.y)
    }

    fun openSettings() {
        val existing = settingsDialog
        if (existing != null && existing.isDisplayable) { existing.toFront(); return }
        val d = SettingsDialog(frame, app) { frame.repaint() }
        settingsDialog = d
        d.isVisible = true
    }

    // ───────────────────────── bandeja ─────────────────────────

    private fun trayImage(size: Int): BufferedImage {
        val img = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
        val g = img.createGraphics()
        EyeRenderer().draw(g, size.toFloat(), size.toFloat() * 0.7f, app.brain.frame.pose, 1f, EyeStyle.SOFT,
            Appearances.colorById("cyan"))
        g.dispose()
        return img
    }

    private fun installTray() {
        if (GraphicsEnvironment.isHeadless() || !SystemTray.isSupported()) return
        try {
            val menu = PopupMenu()
            menu.add(MenuItem("Mostrar a Lumen").also { it.addActionListener { showWindow() } })
            menu.add(MenuItem("Ajustes").also { it.addActionListener { showWindow(); openSettings() } })
            menu.addSeparator()
            menu.add(MenuItem("Salir").also { it.addActionListener { quit() } })
            val icon = TrayIcon(trayImage(16), "Lumen", menu)
            icon.isImageAutoSize = true
            icon.addActionListener { showWindow() }
            SystemTray.getSystemTray().add(icon)
            tray = icon
        } catch (_: Exception) {
            tray = null
        }
    }

    /** Devuelve el panel (para capturas de prueba). */
    fun panelForTest(): CreaturePanel = panel
    fun frameForTest(): JFrame = frame
}
