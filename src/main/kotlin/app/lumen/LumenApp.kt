package app.lumen

import app.lumen.creature.Appearances
import app.lumen.creature.Archetype
import app.lumen.creature.Climate
import app.lumen.creature.EyeStyle
import app.lumen.creature.Brain
import app.lumen.creature.Memory
import app.lumen.creature.PetEvent
import app.lumen.data.NightMode
import app.lumen.data.Settings
import app.lumen.data.Store
import app.lumen.net.PeerLink
import app.lumen.net.Weather
import app.lumen.sensors.AudioAnalyzer
import app.lumen.sensors.MicMonitor
import app.lumen.sensors.PresenceAnalyzer
import app.lumen.sensors.WebcamMonitor
import java.time.LocalDate
import java.time.LocalTime
import javax.swing.SwingUtilities
import kotlin.math.hypot
import kotlin.random.Random

/**
 * Une todas las piezas: cerebro, persistencia y sensores. Toda la lógica de la criatura corre
 * en el hilo de Swing (EDT); los hilos de los sensores solo publican eventos con [post].
 */
class LumenApp(val store: Store = Store(), rng: Random = Random.Default) {

    val memory = Memory()
    val settings = Settings()
    val firstRun: Boolean
    val brain: Brain

    private val audio = AudioAnalyzer(1f) { post(it) }
    private val mic = MicMonitor(audio)
    private val presence = PresenceAnalyzer(1f) { post(it) }
    private val webcam = WebcamMonitor(presence)
    private var peerLink: PeerLink? = null
    private var weatherThread: Thread? = null
    private val rng2 = rng

    /** Última temperatura leída (°C), o null si aún no hay. */
    @Volatile var lastTempC: Float? = null
        private set
    @Volatile var weatherError: String? = null
        private set

    /** Cambia el tamaño de la estrella flotante (lo conecta la ventana principal). */
    var floatResizer: ((Int) -> Unit)? = null

    /** Mensajes que la interfaz debe mostrar (errores de permisos, avisos). */
    var notify: ((String) -> Unit)? = null

    /** En segundo plano (minimizada o en la bandeja): se dibuja con menos fotogramas. */
    @Volatile var background = false

    private var lastSave = System.nanoTime()
    private var lastNightCheck = -100f
    private var clock = 0f
    private var lastWinX = Int.MIN_VALUE
    private var lastWinY = 0
    private var lastWinT = 0L
    private var dizziness = 0f
    private var lastDizzy = 0L

    init {
        val loaded = store.load(memory, settings)
        firstRun = !loaded
        if (firstRun) {
            // Cada usuario empieza con una personalidad distinta.
            val a = Archetype.entries[rng.nextInt(Archetype.entries.size)]
            memory.resetPersonality(a, jitter = 0.12f, random = rng)
            memory.birth = System.currentTimeMillis()
        }
        if (settings.eyeRandom) randomizeLook()
        brain = Brain(memory, rng)
        brain.hourOfDay = LocalTime.now().hour
        brain.onCaption = { msg -> notify?.invoke(msg) }

        val now = System.currentTimeMillis()
        val away = if (memory.lastSeen > 0) ((now - memory.lastSeen) / 1000L).coerceAtLeast(0) else 0L
        refreshNight(force = true)
        countDay()
        brain.event(PetEvent.Resumed(away, LocalTime.now().hour))
        applySettings()
    }

    // ───────────────────────── apariencia aleatoria ─────────────────────────

    /** Elige un color (entre los desbloqueados) y un estilo de ojos al azar. */
    fun randomizeLook() {
        val colors = app.lumen.creature.Appearances.colors.filter { it.unlocked(memory.bond, memory.peers) }
        if (colors.isNotEmpty()) settings.eyeColor = colors[rng2.nextInt(colors.size)].id
        settings.eyeStyle = EyeStyle.entries[rng2.nextInt(EyeStyle.entries.size)].name
    }

    // ───────────────────────── clima ─────────────────────────

    private fun weatherLoop() {
        while (!Thread.currentThread().isInterrupted && settings.weatherOn) {
            checkWeatherOnce(announce = true)
            try { Thread.sleep(30L * 60L * 1000L) } catch (_: InterruptedException) { return }
        }
    }

    /** Consulta la temperatura. Con [announce] avisa a la criatura (una vez por tipo y por día). */
    fun checkWeatherOnce(announce: Boolean): Result<Float> {
        val r = Weather.fetchTemperature(settings.weatherLat, settings.weatherLon)
        r.onSuccess { t ->
            lastTempC = t; weatherError = null
            if (announce) {
                val kind = Weather.decide(settings, t)
                if (kind != null) {
                    val city = settings.weatherCity.substringBefore(",")
                    val msg = if (kind == Climate.HOT) "Hace calor en $city (${t.toInt()} °C)" else "Hace frío en $city (${t.toInt()} °C)"
                    SwingUtilities.invokeLater {
                        brain.event(PetEvent.WeatherAlert(kind, t))
                        notify?.invoke(msg)
                        store.save(memory, settings)
                    }
                }
            }
        }.onFailure { weatherError = "Sin conexión o servicio no disponible." }
        return r
    }

    fun weatherStatus(): String = when {
        !settings.weatherOn -> "apagado"
        lastTempC != null -> "${settings.weatherCity}: ${"%.1f".format(lastTempC)} °C"
        weatherError != null -> weatherError!!
        else -> "consultando…"
    }

    // ───────────────────────── ciclo ─────────────────────────

    /** Avanza la criatura. Debe llamarse desde el hilo de Swing. */
    fun tick(dt: Float) {
        clock += dt
        brain.update(dt)
        if (clock - lastNightCheck > 30f) refreshNight(false)
        if (System.nanoTime() - lastSave > 30_000_000_000L) saveNow()
        peerLink?.let {
            it.emotion = brain.frame.emotion
        }
    }

    fun post(e: PetEvent) {
        SwingUtilities.invokeLater { brain.event(e) }
    }

    fun saveNow() {
        memory.lastSeen = System.currentTimeMillis()
        lastSave = System.nanoTime()
        store.save(memory, settings)
    }

    fun shutdown() {
        mic.stop(); webcam.stop(); peerLink?.stop(); weatherThread?.interrupt()
        saveNow()
    }

    /** La ventana volvió a estar activa tras un tiempo (calcula cuánto estuvo "sola"). */
    fun onActivated(awaySeconds: Long) {
        brain.event(PetEvent.Resumed(awaySeconds, LocalTime.now().hour))
    }

    // ───────────────────────── día y noche ─────────────────────────

    @Suppress("UNUSED_PARAMETER")
    private fun refreshNight(force: Boolean) {
        lastNightCheck = clock
        val h = LocalTime.now().hour
        brain.hourOfDay = h
        val night = when (settings.night()) {
            NightMode.ALWAYS -> true
            NightMode.NEVER -> false
            NightMode.AUTO -> h >= 22 || h < 7
        }
        if (night != brain.night) brain.event(PetEvent.NightChanged(night))
    }

    private fun countDay() {
        val today = LocalDate.now().toEpochDay()
        if (memory.lastDay != today) {
            if (memory.lastDay != 0L) memory.bond += 1f   // volver cada día fortalece el vínculo
            memory.days++
            memory.lastDay = today
        }
    }

    // ───────────────────────── ventana → movimiento ─────────────────────────

    /** Arrastrar la ventana bruscamente equivale a "sacudir" a la criatura. */
    fun onWindowMoved(x: Int, y: Int) {
        val now = System.nanoTime()
        if (lastWinX != Int.MIN_VALUE) {
            val dtMs = (now - lastWinT) / 1_000_000L
            if (dtMs in 1..200) {
                val dist = hypot((x - lastWinX).toDouble(), (y - lastWinY).toDouble())
                val speed = dist / dtMs * 1000.0
                val k = settings.windowSens.coerceIn(0.2f, 2f)
                // Mareo: moverla rápido y mucho rato la maree (se enfría si se queda quieta)
                dizziness = (dizziness - dtMs / 1000f * 0.4f).coerceAtLeast(0f)
                if (speed > 350.0) dizziness += (dist / (1800.0 / k)).toFloat()
                if (dizziness >= 1f && now - lastDizzy > 6_000_000_000L) {
                    dizziness = 0f; lastDizzy = now
                    brain.event(PetEvent.Dizzy)
                }
                val threshold = 2600.0 / k
                if (speed > threshold) {
                    val intensity = ((speed - threshold) / 3500.0 + 0.35).toFloat().coerceIn(0.3f, 1f)
                    brain.event(PetEvent.Shake(intensity))
                }
            }
        }
        lastWinX = x; lastWinY = y; lastWinT = now
    }

    // ───────────────────────── ajustes ─────────────────────────

    /** Aplica los ajustes actuales: arranca o detiene sensores y actualiza sensibilidades. */
    fun applySettings() {
        audio.sensitivity = settings.soundSens
        presence.sensitivity = settings.cameraSens
        refreshNight(false)

        if (settings.micOn) {
            if (!mic.isRunning && !mic.start()) {
                settings.micOn = false
                notify?.invoke(mic.lastError ?: "No se pudo activar el micrófono.")
            }
        } else mic.stop()

        if (settings.camOn) {
            if (!webcam.isRunning && !webcam.start()) {
                settings.camOn = false
                notify?.invoke(webcam.lastError ?: "No se pudo activar la cámara.")
            }
        } else webcam.stop()

        if (settings.weatherOn) {
            if (weatherThread?.isAlive != true) {
                weatherThread = Thread(::weatherLoop, "lumen-weather").also { it.isDaemon = true; it.start() }
            }
        } else {
            weatherThread?.interrupt(); weatherThread = null
        }

        if (settings.peersOn) {
            if (peerLink == null) {
                peerLink = PeerLink(
                    onPeerUp = { p ->
                        post(PetEvent.PeerNear(-50, p.emotion, p.appearance))
                    },
                    onPeerDown = { post(PetEvent.PeerGone) }
                ).also {
                    it.appearance = Appearances.indexOf(settings.eyeColor)
                    if (!it.start()) {
                        notify?.invoke(it.lastError ?: "No se pudo activar la detección de otras criaturas.")
                        settings.peersOn = false
                        peerLink = null
                    }
                }
            } else peerLink?.appearance = Appearances.indexOf(settings.eyeColor)
        } else {
            peerLink?.stop(); peerLink = null
        }
    }

    fun micStatus(): String = if (mic.isRunning) "escuchando el nivel de sonido" else (mic.lastError ?: "apagado")
    fun camStatus(): String = if (webcam.isRunning) "activa" else (webcam.lastError ?: "apagada")
    fun peerStatus(): String = peerLink?.let { "buscando… ${it.peerCount()} cerca" } ?: "apagado"

    /** Reinicia personalidad y recuerdos (conserva los ajustes visuales). */
    fun resetPersonality(a: Archetype) {
        memory.resetPersonality(a, jitter = 0.08f)
        memory.bond = 0f
        memory.announcedTier = 0
        memory.days = 0
        memory.lastDay = 0
        memory.peers = 0
        countDay()
        // Si el color elegido ya no está desbloqueado, vuelve al de serie.
        if (!settings.color().unlocked(memory.bond, memory.peers)) settings.eyeColor = "cyan"
        saveNow()
    }
}
