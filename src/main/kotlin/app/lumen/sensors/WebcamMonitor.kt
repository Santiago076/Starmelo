package app.lumen.sensors

import java.awt.Dimension
import java.awt.image.BufferedImage

/**
 * Captura fotogramas de la cámara web a ~5 por segundo y se los pasa al [PresenceAnalyzer].
 * Usa la biblioteca webcam-capture mediante reflexión: si no está o no hay cámara, la función
 * simplemente se desactiva con un mensaje, sin romper la aplicación.
 */
class WebcamMonitor(private val analyzer: PresenceAnalyzer) {
    @Volatile private var running = false
    private var thread: Thread? = null
    @Volatile var lastError: String? = null
        private set

    val isRunning: Boolean get() = running

    fun start(): Boolean {
        if (running) return true
        lastError = null
        val cls = try {
            Class.forName("com.github.sarxos.webcam.Webcam")
        } catch (e: Throwable) {
            lastError = "Falta la biblioteca de cámara web."
            return false
        }
        val cam = try {
            cls.getMethod("getDefault").invoke(null)
        } catch (e: Throwable) {
            null
        }
        if (cam == null) {
            lastError = "No se encontró ninguna cámara web."
            return false
        }
        try {
            try {
                cls.getMethod("setViewSize", Dimension::class.java).invoke(cam, Dimension(320, 240))
            } catch (_: Throwable) {
            }
            cls.getMethod("open").invoke(cam)
        } catch (e: Throwable) {
            lastError = "No se pudo abrir la cámara (¿está en uso o bloqueada por la privacidad de Windows?)."
            return false
        }
        val getImage = cls.getMethod("getImage")
        val close = cls.getMethod("close")
        running = true
        thread = Thread({
            try {
                while (running) {
                    val img = getImage.invoke(cam) as? BufferedImage
                    if (img != null) analyzer.onImage(img, System.nanoTime() / 1e9f)
                    Thread.sleep(200)
                }
            } catch (_: Throwable) {
            } finally {
                try { close.invoke(cam) } catch (_: Throwable) {}
                running = false
            }
        }, "lumen-webcam").also { it.isDaemon = true; it.start() }
        return true
    }

    fun stop() {
        running = false
        thread = null
        analyzer.reset()
    }
}
