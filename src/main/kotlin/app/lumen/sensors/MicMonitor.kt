package app.lumen.sensors

import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.DataLine
import javax.sound.sampled.TargetDataLine

/**
 * Lee el micrófono por defecto y entrega SOLO el volumen al [AudioAnalyzer].
 * Cada buffer se mide y se descarta al instante: no se guarda audio, no sale del programa
 * y no se reconoce voz.
 */
class MicMonitor(private val analyzer: AudioAnalyzer) {
    @Volatile private var running = false
    private var thread: Thread? = null
    @Volatile var lastError: String? = null
        private set

    val isRunning: Boolean get() = running

    fun start(): Boolean {
        if (running) return true
        lastError = null
        val format = AudioFormat(16000f, 16, 1, true, false)
        val info = DataLine.Info(TargetDataLine::class.java, format)
        if (!AudioSystem.isLineSupported(info)) {
            lastError = "No se encontró ningún micrófono."
            return false
        }
        val line = try {
            (AudioSystem.getLine(info) as TargetDataLine).also { it.open(format, 8192) }
        } catch (e: Exception) {
            lastError = "No se pudo abrir el micrófono (¿permiso de privacidad de Windows desactivado?)."
            return false
        }
        running = true
        thread = Thread({
            val bytes = ByteArray(16000 / 8 * 2)       // ~125 ms
            val samples = ShortArray(bytes.size / 2)
            var last = System.nanoTime()
            try {
                line.start()
                while (running) {
                    val n = line.read(bytes, 0, bytes.size)
                    if (n <= 0) continue
                    val count = n / 2
                    for (i in 0 until count) {
                        samples[i] = ((bytes[2 * i + 1].toInt() shl 8) or (bytes[2 * i].toInt() and 0xFF)).toShort()
                    }
                    val now = System.nanoTime()
                    analyzer.onSamples(samples, count, now / 1e9f, (now - last) / 1e9f)
                    last = now
                }
            } catch (_: Exception) {
            } finally {
                try { line.stop(); line.close() } catch (_: Exception) {}
                running = false
            }
        }, "lumen-mic-level").also { it.isDaemon = true; it.start() }
        return true
    }

    fun stop() {
        running = false
        thread = null
    }
}
