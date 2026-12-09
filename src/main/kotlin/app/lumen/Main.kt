package app.lumen

import app.lumen.ui.MainWindow
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import javax.swing.SwingUtilities
import javax.swing.UIManager

fun main(args: Array<String>) {
    System.setProperty("awt.useSystemAAFontSettings", "on")
    System.setProperty("swing.aatext", "true")
    try {
        UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName())
    } catch (_: Exception) {
    }

    // Opción de desarrollo: --snapshot <archivo.png> guarda una captura tras unos segundos y sale.
    val snapIdx = args.indexOf("--snapshot")
    val snapFile = if (snapIdx >= 0) args.getOrNull(snapIdx + 1) else null
    val dataIdx = args.indexOf("--data")
    val store = if (dataIdx >= 0 && args.getOrNull(dataIdx + 1) != null)
        app.lumen.data.Store(File(args[dataIdx + 1])) else app.lumen.data.Store()

    SwingUtilities.invokeLater {
        val app = LumenApp(store)
        val window = MainWindow(app)
        Runtime.getRuntime().addShutdownHook(Thread { app.saveNow() })

        if (snapFile != null) {
            javax.swing.Timer(3500) {
                val p = window.panelForTest()
                val img = BufferedImage(p.width, p.height, BufferedImage.TYPE_INT_ARGB)
                val g = img.createGraphics()
                p.paint(g)
                g.dispose()
                ImageIO.write(img, "png", File(snapFile))
                println("snapshot ${p.width}x${p.height} emotion=${app.brain.frame.emotion} asleep=${app.brain.asleep}")
                window.quit()
            }.also { it.isRepeats = false }.start()
        }
    }
}
