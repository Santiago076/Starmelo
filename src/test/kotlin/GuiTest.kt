import app.lumen.LumenApp
import app.lumen.creature.Emotion
import app.lumen.creature.PetEvent
import app.lumen.data.Lock
import java.awt.Component
import java.awt.Container
import javax.swing.JButton
import javax.swing.JComboBox
import javax.swing.JPasswordField
import app.lumen.data.Store
import app.lumen.ui.MainWindow
import app.lumen.ui.SettingsDialog
import java.awt.Robot
import java.awt.Rectangle
import java.awt.event.InputEvent
import java.io.File
import javax.imageio.ImageIO
import javax.swing.JTabbedPane
import javax.swing.SwingUtilities
import kotlin.system.exitProcess

/** Prueba de interfaz real con ratón simulado. Requiere un escritorio (en Linux: xvfb-run). */
private var fails = 0
private fun check(name: String, ok: Boolean, detail: String = "") {
    if (ok) println("  ok    $name") else { fails++; println("  FALLO $name $detail") }
}
private fun <T> onEdt(f: () -> T): T {
    var r: Result<T>? = null
    SwingUtilities.invokeAndWait { r = runCatching(f) }
    return r!!.getOrThrow()
}


private fun allComponents(c: Container): List<Component> {
    val out = ArrayList<Component>()
    fun walk(x: Component) { out.add(x); if (x is Container) x.components.forEach { walk(it) } }
    walk(c); return out
}

private inline fun <reified T : Component> findAll(c: Container): List<T> = allComponents(c).filterIsInstance<T>()

fun main(args: Array<String>) {
    val out = File(args[0]); out.mkdirs()
    val data = File.createTempFile("lumen-gui", ".properties"); data.delete()
    lateinit var app: LumenApp
    lateinit var win: MainWindow
    onEdt { app = LumenApp(Store(data)); win = MainWindow(app) }
    val robot = Robot()
    robot.autoDelay = 20
    Thread.sleep(1500)

    val panel = win.panelForTest()
    val loc = onEdt { panel.locationOnScreen }
    val w = panel.width; val h = panel.height
    val cx = loc.x + w / 2; val cy = loc.y + (h * 0.46).toInt()

    println("— Ratón sobre la ventana real (${w}x${h})")
    robot.mouseMove(loc.x + w - 40, cy)
    robot.mouseMove(loc.x + w - 30, cy)
    Thread.sleep(700)
    val lookR = onEdt { app.brain.frame.pose.lookX }
    check("el cursor a la derecha → mira a la derecha (lookX=$lookR)", lookR > 0.3f)
    robot.mouseMove(loc.x + 30, cy); robot.mouseMove(loc.x + 40, cy)
    Thread.sleep(700)
    val lookL = onEdt { app.brain.frame.pose.lookX }
    check("el cursor a la izquierda → mira a la izquierda (lookX=$lookL)", lookL < -0.3f)

    val tapsBefore = onEdt { app.memory.taps }
    robot.mouseMove(cx - 60, cy); Thread.sleep(100)
    robot.mousePress(InputEvent.BUTTON1_DOWN_MASK); Thread.sleep(60); robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK)
    Thread.sleep(300)
    check("un clic sobre los ojos cuenta como toque", onEdt { app.memory.taps } == tapsBefore + 1)
    val surprised = onEdt { app.brain.emotions.level(Emotion.SURPRISED) }
    check("el clic sobre los ojos la sorprende ($surprised)", surprised > 0.1f)

    Thread.sleep(1500)
    robot.mousePress(InputEvent.BUTTON1_DOWN_MASK)
    Thread.sleep(1000)
    val openHeld = onEdt { app.brain.frame.pose.open }
    check("mantener pulsado sobre los ojos los cierra (open=$openHeld)", openHeld < 0.2f)
    robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK)
    Thread.sleep(1200)
    val openAfter = onEdt { app.brain.frame.pose.open }
    check("al soltar se abren (open=$openAfter)", openAfter > 0.4f)

    val petsBefore = onEdt { app.memory.bond }
    robot.mouseMove(cx - 90, cy); robot.mousePress(InputEvent.BUTTON1_DOWN_MASK)
    for (rep in 0 until 6) { for (i in 0..40) { robot.mouseMove(cx - 90 + i * 4, cy + (i % 3)); Thread.sleep(12) }
        for (i in 40 downTo 0) { robot.mouseMove(cx - 90 + i * 4, cy + (i % 3)); Thread.sleep(12) } }
    robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK); Thread.sleep(300)
    check("acariciar con el ratón aumenta el vínculo", onEdt { app.memory.bond } > petsBefore, "pets=${onEdt { app.memory.pets }}")

    println("— Menú y ajustes")
    robot.mouseMove(cx, cy + 100)
    robot.mousePress(InputEvent.BUTTON3_DOWN_MASK); robot.mouseRelease(InputEvent.BUTTON3_DOWN_MASK)
    Thread.sleep(600)
    val shot = robot.createScreenCapture(Rectangle(loc.x, loc.y, w, h))
    ImageIO.write(shot, "png", File(out, "menu.png"))
    robot.keyPress(java.awt.event.KeyEvent.VK_ESCAPE); robot.keyRelease(java.awt.event.KeyEvent.VK_ESCAPE)
    Thread.sleep(300)

    var dlg: SettingsDialog? = null
    onEdt { dlg = SettingsDialog(win.frameForTest(), app) { }; dlg!!.isVisible = true }
    Thread.sleep(800)
    val tabs = onEdt { dlg!!.contentPane.components.filterIsInstance<JTabbedPane>().first() }
    for (i in 0 until onEdt { tabs.tabCount }) {
        onEdt { tabs.selectedIndex = i }
        Thread.sleep(400)
        val bounds = onEdt { Rectangle(dlg!!.locationOnScreen.x, dlg!!.locationOnScreen.y, dlg!!.width, dlg!!.height) }
        ImageIO.write(robot.createScreenCapture(bounds), "png", File(out, "tab$i.png"))
    }
    check("el diálogo de ajustes tiene 7 pestañas", onEdt { tabs.tabCount } == 7)

    println("— Ajustes aplicados al cerebro")
    onEdt { app.settings.eyeColor = "mint"; app.settings.nightMode = "ALWAYS"; app.applySettings() }
    check("noche forzada duerme a la criatura (night=${onEdt { app.brain.night }})", onEdt { app.brain.night })
    onEdt { app.settings.micOn = true; app.applySettings() }
    println("  info  micrófono en este equipo: ${app.micStatus()} (sin dispositivo de audio en el servidor de pruebas es lo esperado)")
    onEdt { app.settings.camOn = true; app.applySettings() }
    println("  info  cámara en este equipo: ${app.camStatus()}")
    check("sin micrófono/cámara el ajuste se apaga solo, sin romper", !onEdt { app.settings.camOn })


    println("— Contraseña y estrella en la ventana real")
    onEdt { app.settings.eyeRandom = true; Lock.clear(app.settings) }
    var d2: SettingsDialog? = null
    onEdt { d2 = SettingsDialog(win.frameForTest(), app) { }; d2!!.isVisible = true }
    Thread.sleep(500)
    val pwFields = onEdt { findAll<JPasswordField>(d2!!.contentPane) }
    check("sin contraseña, la pestaña pide crear una (2 campos)", pwFields.size == 2, "campos=${pwFields.size}")
    onEdt { pwFields[0].text = "abcd1234"; pwFields[1].text = "distinta" }
    onEdt { findAll<JButton>(d2!!.contentPane).first { it.text.startsWith("Guardar contraseña") }.doClick() }
    check("contraseñas que no coinciden: NO se guarda", !onEdt { Lock.isSet(app.settings) })
    val pwFields2 = onEdt { findAll<JPasswordField>(d2!!.contentPane) }
    onEdt { pwFields2[0].text = "abcd1234"; pwFields2[1].text = "abcd1234" }
    onEdt { findAll<JButton>(d2!!.contentPane).first { it.text.startsWith("Guardar contraseña") }.doClick() }
    check("contraseñas iguales: se guarda", onEdt { Lock.isSet(app.settings) })
    check("al crearla queda desbloqueado (aparece el selector de figura)",
        onEdt { findAll<JComboBox<*>>(d2!!.contentPane).any { c -> (0 until c.itemCount).any { c.getItemAt(it).toString().contains("Estrella") } } })
    onEdt { d2!!.dispose() }

    onEdt { d2 = SettingsDialog(win.frameForTest(), app) { }; d2!!.isVisible = true }
    Thread.sleep(500)
    check("al reabrir está BLOQUEADO (sin selector de figura)",
        !onEdt { findAll<JComboBox<*>>(d2!!.contentPane).any { c -> (0 until c.itemCount).any { c.getItemAt(it).toString().contains("Estrella") } } })
    val lockedShot = onEdt { Rectangle(d2!!.locationOnScreen.x, d2!!.locationOnScreen.y, d2!!.width, d2!!.height) }
    ImageIO.write(robot.createScreenCapture(lockedShot), "png", File(out, "locked.png"))
    onEdt { findAll<JPasswordField>(d2!!.contentPane)[0].text = "incorrecta" }
    onEdt { findAll<JButton>(d2!!.contentPane).first { it.text == "Desbloquear" }.doClick() }
    check("contraseña incorrecta: sigue bloqueado",
        !onEdt { findAll<JComboBox<*>>(d2!!.contentPane).any { c -> (0 until c.itemCount).any { c.getItemAt(it).toString().contains("Estrella") } } })
    onEdt { findAll<JPasswordField>(d2!!.contentPane)[0].text = "abcd1234" }
    onEdt { findAll<JButton>(d2!!.contentPane).first { it.text == "Desbloquear" }.doClick() }
    check("contraseña correcta: se desbloquea",
        onEdt { findAll<JComboBox<*>>(d2!!.contentPane).any { c -> (0 until c.itemCount).any { c.getItemAt(it).toString().contains("Estrella") } } })
    val figura = onEdt { findAll<JComboBox<*>>(d2!!.contentPane).first { c -> (0 until c.itemCount).any { c.getItemAt(it).toString().contains("Estrella") } } }
    onEdt { figura.selectedIndex = 1 }
    Thread.sleep(300)
    check("elegir «Estrella con ojos» cambia el modo", onEdt { app.settings.bodyMode } == "STAR")
    Thread.sleep(1500)
    val starShot = onEdt { val loc2 = panel.locationOnScreen; Rectangle(loc2.x, loc2.y, panel.width, panel.height) }
    ImageIO.write(robot.createScreenCapture(starShot), "png", File(out, "star-window.png"))
    onEdt { d2!!.dispose() }

    onEdt { dlg?.dispose() }
    Thread.sleep(800)
    val before = onEdt { app.memory.taps }
    val starLoc = onEdt { panel.locationOnScreen }
    robot.mouseMove(starLoc.x + panel.width / 2, starLoc.y + (panel.height * 0.52).toInt()); Thread.sleep(100)
    robot.mousePress(InputEvent.BUTTON1_DOWN_MASK); Thread.sleep(60); robot.mouseRelease(InputEvent.BUTTON1_DOWN_MASK)
    Thread.sleep(300)
    check("clic sobre la pantalla de la estrella cuenta como toque en los ojos", onEdt { app.memory.taps } == before + 1)
    onEdt { app.brain.event(PetEvent.Praise) }
    Thread.sleep(900)
    ImageIO.write(robot.createScreenCapture(starShot), "png", File(out, "star-hearts.png"))
    check("tras un elogio salen corazones en la estrella", onEdt { app.brain.frame.pose.heart } > 0.5f)

    onEdt { dlg!!.dispose() }
    onEdt { app.shutdown() }
    check("guarda la memoria al salir", data.exists() && data.readText().contains("s.eyeColor=mint"))
    data.delete()
    println(if (fails == 0) "GUI: todo correcto" else "GUI: $fails fallos")
    exitProcess(if (fails == 0) 0 else 1)
}
