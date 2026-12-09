import app.lumen.LumenApp
import app.lumen.creature.Emotion
import app.lumen.creature.PetEvent
import app.lumen.creature.StarBody
import app.lumen.data.Settings
import app.lumen.creature.Memory
import app.lumen.data.Store
import app.lumen.ui.MainWindow
import java.awt.GraphicsEnvironment
import java.awt.Robot
import java.awt.event.InputEvent
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import javax.swing.SwingUtilities
import kotlin.system.exitProcess

/** Prueba del modo flotante: transparencia, arrastre, esquinas y posición recordada. */
private var fails = 0
private fun check(name: String, ok: Boolean, detail: String = "") {
    if (ok) println("  ok    $name") else { fails++; println("  FALLO $name $detail") }
}
private fun <T> onEdt(f: () -> T): T {
    var r: Result<T>? = null
    SwingUtilities.invokeAndWait { r = runCatching(f) }
    return r!!.getOrThrow()
}

fun main(args: Array<String>) {
    val out = File(args[0]); out.mkdirs()
    val data = File.createTempFile("lumen-float", ".properties"); data.delete()
    val store = Store(data)
    // Primera sesión: se deja configurado el modo flotante con la estrella
    onEdt {
        val a = LumenApp(store)
        a.settings.floating = true; a.settings.bodyMode = "EYES"; a.settings.eyeRandom = false
        a.settings.floatLocked = false; a.settings.floatX = 300; a.settings.floatY = 200; a.settings.floatSize = 320
        a.saveNow(); a.shutdown()
    }
    lateinit var app: LumenApp
    lateinit var win: MainWindow
    onEdt { app = LumenApp(Store(data)); win = MainWindow(app) }
    val robot = Robot(); robot.autoDelay = 20
    Thread.sleep(1500)

    val frame = win.frameForTest()
    val panel = win.panelForTest()
    val translucent = GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice
        .isWindowTranslucencySupported(java.awt.GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT)
    println("— Modo flotante (translucidez soportada aquí: $translucent)")
    check("arranca en modo flotante guardado", onEdt { frame.isUndecorated })
    check("sin barra de título ni bordes", onEdt { frame.isUndecorated })
    check("siempre encima de otras ventanas", onEdt { frame.isAlwaysOnTop })
    check("abre en la posición guardada (300,200)", onEdt { frame.x == 300 && frame.y == 200 }, "(${frame.x},${frame.y})")
    check("tamaño guardado 320", onEdt { frame.width == 320 && frame.height == 320 })
    check("fondo del panel transparente", !translucent || onEdt { panel.transparentBg })
    check("fondo de la ventana con alfa 0", !translucent || onEdt { frame.background.alpha == 0 })

    // Render RGBA real: esquinas con alfa 0, centro opaco
    Thread.sleep(600)
    val img = onEdt {
        val im = BufferedImage(panel.width, panel.height, BufferedImage.TYPE_INT_ARGB)
        val g = im.createGraphics(); panel.paint(g); g.dispose(); im
    }
    ImageIO.write(img, "png", File(out, "float-rgba.png"))
    val corners = listOf(0 to 0, img.width - 1 to 0, 0 to img.height - 1, img.width - 1 to img.height - 1)
    check("esquinas del PNG con transparencia total (alfa 0)", corners.all { (x, y) -> (img.getRGB(x, y) ushr 24) == 0 })
    check("el centro (ojos/estrella) es opaco", (img.getRGB(img.width / 2, img.height / 2) ushr 24) == 255)
    var transparentPx = 0; var opaquePx = 0
    for (y in 0 until img.height) for (x in 0 until img.width) { val a = img.getRGB(x, y) ushr 24; if (a == 0) transparentPx++ else if (a > 200) opaquePx++ }
    check("hay mucho fondo transparente y figura opaca ($transparentPx / $opaquePx)", transparentPx > 8000 && opaquePx > 20000)
    // Pantalla circular: el punto de la esquina del cuadrado de la pantalla NO es negro puro de pantalla
    val lay = StarBody().layout(panel.width.toFloat(), panel.height.toFloat())
    val r = lay.screenSize / 2f
    val dCorner = (r * 0.93f).toInt()
    val inCircle = img.getRGB((lay.screenCx - dCorner * 0.5f).toInt(), (lay.screenCy + dCorner * 0.5f).toInt())
    val outCircle = img.getRGB((lay.screenCx - r * 0.97f).toInt(), (lay.screenCy + r * 0.97f).toInt())
    check("la esquina del antiguo cuadrado queda fuera del círculo (es cuerpo, no pantalla)", outCircle != 0xFF000000.toInt(), "%08X".format(outCircle))

    // Arrastre con el ratón
    val loc = onEdt { panel.locationOnScreen }
    val sx = loc.x + panel.width / 2; val sy = loc.y + panel.height / 2
    val startX = onEdt { frame.x }; val startY = onEdt { frame.y }
    robot.mouseMove(sx, sy); Thread.sleep(100)
    robot.mousePress(InputEvent.BUTTON1_DOWN_MASK); Thread.sleep(80)
    for (i in 1..20) { robot.mouseMove(sx + i * 15, sy - i * 5); Thread.sleep(25) }
    robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK); Thread.sleep(300)
    val mx = onEdt { frame.x }; val my = onEdt { frame.y }
    check("mantener y arrastrar mueve la figura (de $startX,$startY a $mx,$my)", mx - startX in 250..310 && startY - my in 70..110)
    check("la posición se guarda en los ajustes", onEdt { app.settings.floatX == mx && app.settings.floatY == my })

    // Un clic sin arrastrar sigue siendo un toque
    val taps = onEdt { app.memory.taps }
    val loc2 = onEdt { panel.locationOnScreen }
    robot.mouseMove(loc2.x + panel.width / 2, loc2.y + panel.height / 2); Thread.sleep(100)
    robot.mousePress(InputEvent.BUTTON1_DOWN_MASK); Thread.sleep(60); robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK); Thread.sleep(300)
    check("un clic sin arrastrar sigue contando como toque", onEdt { app.memory.taps } == taps + 1)
    check("y no mueve la ventana", onEdt { frame.x == mx && frame.y == my })

    // Mareo al moverla de verdad
    var dizzySeen = false
    onEdt { app.brain.event(PetEvent.Tap(false)) }
    for (k in 0 until 90) {
        onEdt { app.onWindowMoved(500 + (if (k % 2 == 0) 0 else 60), 300 + k % 3); dizzySeen = dizzySeen || app.brain.player.isPlaying("dizzy_spin") }
        Thread.sleep(16)
    }
    check("moverla mucho y rápido la marea (animación de mareo)", dizzySeen)

    // Esquinas: arrastrar mucho hacia arriba-izquierda y abajo-derecha
    fun dragBy(dx: Int, dy: Int) {
        val l = onEdt { panel.locationOnScreen }
        val px = l.x + panel.width / 2; val py = l.y + panel.height / 2
        robot.mouseMove(px, py); Thread.sleep(80)
        robot.mousePress(InputEvent.BUTTON1_DOWN_MASK); Thread.sleep(80)
        val steps = 30
        for (i in 1..steps) { robot.mouseMove(px + dx * i / steps, py + dy * i / steps); Thread.sleep(15) }
        robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK); Thread.sleep(250)
    }
    val scr = onEdt { GraphicsEnvironment.getLocalGraphicsEnvironment().defaultScreenDevice.defaultConfiguration.bounds }
    dragBy(-1500, -1500)
    check("llega a la esquina superior izquierda", onEdt { frame.x == scr.x && frame.y == scr.y }, "(${frame.x},${frame.y})")
    dragBy(3000, 3000)
    check("llega a la esquina inferior derecha", onEdt { frame.x + frame.width == scr.x + scr.width && frame.y + frame.height == scr.y + scr.height }, "(${frame.x},${frame.y})")

    // Rueda: cambia el tamaño
    val loc3 = onEdt { panel.locationOnScreen }
    robot.mouseMove(loc3.x + panel.width / 2, loc3.y + panel.height / 2); Thread.sleep(100)
    val w0 = onEdt { frame.width }
    robot.mouseWheel(-3); Thread.sleep(300)
    check("la rueda agranda la figura ($w0 → ${frame.width})", onEdt { frame.width } > w0)

    // Estrella fijada: arrastrar acaricia y NO mueve; Alt + arrastrar sí mueve
    onEdt { app.settings.floatLocked = true; panel.windowLocked = true }
    val pets0 = onEdt { app.memory.pets }; val ax = onEdt { frame.x }; val ay = onEdt { frame.y }
    val lc = onEdt { panel.locationOnScreen }
    val cxp = lc.x + panel.width / 2; val cyp = lc.y + panel.height / 2
    robot.mouseMove(cxp - 60, cyp); Thread.sleep(80)
    robot.mousePress(InputEvent.BUTTON1_DOWN_MASK); Thread.sleep(80)
    for (r in 0 until 6) { for (i in 0..20) { robot.mouseMove(cxp - 60 + i * 6, cyp); Thread.sleep(22) }; for (i in 20 downTo 0) { robot.mouseMove(cxp - 60 + i * 6, cyp); Thread.sleep(22) } }
    robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK); Thread.sleep(300)
    check("fija: arrastrar NO mueve la ventana", onEdt { frame.x == ax && frame.y == ay })
    check("fija: arrastrar la acaricia (mimos ${onEdt { app.memory.pets }} > $pets0)", onEdt { app.memory.pets } > pets0)
    check("al acariciarla se pone cariñosa/feliz", onEdt { app.brain.emotions.level(Emotion.AFFECTIONATE) > 0.15f })
    robot.keyPress(java.awt.event.KeyEvent.VK_ALT); Thread.sleep(50)
    robot.mouseMove(cxp, cyp); Thread.sleep(60)
    robot.mousePress(InputEvent.BUTTON1_DOWN_MASK); Thread.sleep(60)
    for (i in 1..15) { robot.mouseMove(cxp - i * 6, cyp + i * 3); Thread.sleep(25) }
    robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK); robot.keyRelease(java.awt.event.KeyEvent.VK_ALT); Thread.sleep(300)
    check("fija: Alt + arrastrar sí la mueve", onEdt { frame.x != ax || frame.y != ay }, "(${frame.x},${frame.y})")

    // Tamaño: reducir con la rueda, con el menú/ajustes y con el teclado
    onEdt { app.settings.floatLocked = false; panel.windowLocked = false }
    val loc4 = onEdt { panel.locationOnScreen }
    robot.mouseMove(loc4.x + panel.width / 2, loc4.y + panel.height / 2); Thread.sleep(100)
    val w1 = onEdt { frame.width }
    robot.mouseWheel(3); Thread.sleep(300)
    check("la rueda hacia abajo reduce la figura ($w1 → ${frame.width})", onEdt { frame.width } < w1)
    val w2 = onEdt { frame.width }
    onEdt { app.floatResizer?.invoke(200) }; Thread.sleep(200)
    check("el control de tamaño de Ajustes la deja en 200 px (era $w2)", onEdt { frame.width == 200 && app.settings.floatSize == 200 })
    robot.mouseMove(loc4.x + 5, loc4.y + 5); onEdt { panel.requestFocusInWindow() }; Thread.sleep(200)
    val w3 = onEdt { frame.width }
    robot.keyPress(java.awt.event.KeyEvent.VK_EQUALS); robot.keyRelease(java.awt.event.KeyEvent.VK_EQUALS); Thread.sleep(250)
    check("la tecla + agranda ($w3 → ${frame.width})", onEdt { frame.width } > w3)
    onEdt { app.floatResizer?.invoke(5000) }; Thread.sleep(150)
    check("el tamaño máximo está limitado (800)", onEdt { frame.width == 800 })
    onEdt { app.floatResizer?.invoke(10) }; Thread.sleep(150)
    check("el tamaño mínimo está limitado (160)", onEdt { frame.width == 160 })
    onEdt { app.floatResizer?.invoke(320) }; Thread.sleep(150)

    // Se guarda y se recuerda al reabrir
    val fx = onEdt { frame.x }; val fy = onEdt { frame.y }; val fs = onEdt { frame.width }
    onEdt { app.saveNow(); app.shutdown() }
    val m2 = Memory(); val s2 = Settings(); Store(data).load(m2, s2)
    check("al reabrir se recuerda la posición ($fx,$fy)", s2.floatX == fx && s2.floatY == fy, "(${s2.floatX},${s2.floatY})")
    check("y el tamaño y el modo flotante", s2.floatSize == fs && s2.floating)
    // Posición fuera de pantalla → vuelve a una visible
    onEdt { s2.floatX = 99999; s2.floatY = 99999; Store(data).save(m2, s2) }
    lateinit var win2: MainWindow
    onEdt { win.frameForTest().dispose(); win2 = MainWindow(LumenApp(Store(data))) }
    Thread.sleep(800)
    val f2 = onEdt { win2.frameForTest() }
    check("si la posición guardada ya no existe, aparece dentro de la pantalla", onEdt { f2.x in scr.x..scr.x + scr.width && f2.y in scr.y..scr.y + scr.height }, "(${f2.x},${f2.y})")

    println(if (fails == 0) "FLOAT: todo correcto" else "FLOAT: $fails fallos")
    exitProcess(if (fails == 0) 0 else 1)
}
