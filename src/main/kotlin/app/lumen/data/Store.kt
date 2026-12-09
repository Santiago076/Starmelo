package app.lumen.data

import app.lumen.creature.Archetype
import app.lumen.creature.Emotion
import app.lumen.creature.Memory
import app.lumen.creature.Traits
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Properties

/**
 * Guarda la memoria de la criatura y los ajustes en un único archivo de texto local
 * (en Windows: %APPDATA%\Lumen\lumen.properties). No hay red ni nube.
 */
class Store(val file: File = defaultFile()) {

    /** @return true si había datos guardados; false si es la primera vez. */
    fun load(memory: Memory, settings: Settings): Boolean {
        if (!file.exists()) return false
        val p = Properties()
        try {
            FileInputStream(file).use { p.load(it.reader(Charsets.UTF_8)) }
        } catch (e: Exception) {
            return false
        }
        fun f(k: String, d: Float) = p.getProperty(k)?.toFloatOrNull() ?: d
        fun i(k: String, d: Int) = p.getProperty(k)?.toIntOrNull() ?: d
        fun l(k: String, d: Long) = p.getProperty(k)?.toLongOrNull() ?: d
        fun b(k: String, d: Boolean) = p.getProperty(k)?.toBooleanStrictOrNull() ?: d

        memory.traits = Traits(
            f("t.shy", 0.3f), f("t.curious", 0.5f), f("t.playful", 0.5f), f("t.calm", 0.5f), f("t.rebel", 0.2f)
        ).clamped()
        memory.archetype = p.getProperty("archetype") ?: Archetype.CURIOUS.name
        memory.bond = f("bond", 0f).coerceAtLeast(0f)
        memory.taps = i("taps", 0)
        memory.pets = i("pets", 0)
        memory.shakes = i("shakes", 0)
        memory.loud = i("loud", 0)
        memory.faces = i("faces", 0)
        memory.peers = i("peers", 0)
        memory.days = i("days", 0)
        memory.lastDay = l("lastDay", 0)
        memory.lastSeen = l("lastSeen", 0)
        memory.birth = l("birth", System.currentTimeMillis())
        memory.announcedTier = i("announcedTier", 0)
        memory.hoursFromString(p.getProperty("hours") ?: "")
        memory.lastEmotion = Emotion.entries.firstOrNull { it.name == p.getProperty("lastEmotion") } ?: Emotion.RELAXED

        settings.eyeColor = p.getProperty("s.eyeColor") ?: settings.eyeColor
        settings.eyeStyle = p.getProperty("s.eyeStyle") ?: settings.eyeStyle
        settings.eyeRandom = b("s.eyeRandom", true)
        settings.bodyMode = p.getProperty("s.bodyMode") ?: settings.bodyMode
        settings.lockSalt = p.getProperty("s.lockSalt") ?: ""
        settings.lockHash = p.getProperty("s.lockHash") ?: ""
        settings.weatherOn = b("s.weatherOn", false)
        settings.weatherCity = p.getProperty("s.weatherCity") ?: settings.weatherCity
        settings.weatherLat = p.getProperty("s.weatherLat")?.toDoubleOrNull() ?: settings.weatherLat
        settings.weatherLon = p.getProperty("s.weatherLon")?.toDoubleOrNull() ?: settings.weatherLon
        settings.hotC = i("s.hotC", 27).coerceIn(15, 45)
        settings.coldC = i("s.coldC", 20).coerceIn(-5, 30)
        settings.weatherLastKind = p.getProperty("s.weatherLastKind") ?: ""
        settings.weatherLastDate = p.getProperty("s.weatherLastDate") ?: ""
        settings.micOn = b("s.micOn", false)
        settings.camOn = b("s.camOn", false)
        settings.peersOn = b("s.peersOn", false)
        settings.windowSens = f("s.windowSens", 1f).coerceIn(0.2f, 2f)
        settings.soundSens = f("s.soundSens", 1f).coerceIn(0.2f, 2f)
        settings.cameraSens = f("s.cameraSens", 1f).coerceIn(0.2f, 2f)
        settings.nightMode = p.getProperty("s.nightMode") ?: settings.nightMode
        settings.ambientDim = b("s.ambientDim", true)
        settings.alwaysOnTop = b("s.alwaysOnTop", false)
        settings.trayOnClose = b("s.trayOnClose", true)
        settings.fullscreen = b("s.fullscreen", false)
        // Si el archivo es de una versión anterior (sin esta clave), Lumen se abre flotando.
        settings.floating = b("s.floating", true)
        settings.floatX = i("s.floatX", Int.MIN_VALUE); settings.floatY = i("s.floatY", Int.MIN_VALUE)
        settings.floatSize = i("s.floatSize", 320).coerceIn(160, 800)
        settings.floatLocked = b("s.floatLocked", true)
        settings.windowX = i("s.windowX", -1)
        settings.windowY = i("s.windowY", -1)
        settings.windowW = i("s.windowW", 960).coerceAtLeast(240)
        settings.windowH = i("s.windowH", 600).coerceAtLeast(160)
        return true
    }

    fun save(memory: Memory, settings: Settings) {
        val p = Properties()
        val t = memory.traits
        p["t.shy"] = t.shy.toString(); p["t.curious"] = t.curious.toString()
        p["t.playful"] = t.playful.toString(); p["t.calm"] = t.calm.toString()
        p["t.rebel"] = t.rebel.toString()
        p["archetype"] = memory.archetype
        p["bond"] = memory.bond.toString()
        p["taps"] = memory.taps.toString(); p["pets"] = memory.pets.toString()
        p["shakes"] = memory.shakes.toString(); p["loud"] = memory.loud.toString()
        p["faces"] = memory.faces.toString(); p["peers"] = memory.peers.toString()
        p["days"] = memory.days.toString(); p["lastDay"] = memory.lastDay.toString()
        p["lastSeen"] = memory.lastSeen.toString(); p["birth"] = memory.birth.toString()
        p["announcedTier"] = memory.announcedTier.toString()
        p["hours"] = memory.hoursToString()
        p["lastEmotion"] = memory.lastEmotion.name

        p["s.eyeColor"] = settings.eyeColor; p["s.eyeStyle"] = settings.eyeStyle
        p["s.eyeRandom"] = settings.eyeRandom.toString(); p["s.bodyMode"] = settings.bodyMode
        p["s.lockSalt"] = settings.lockSalt; p["s.lockHash"] = settings.lockHash
        p["s.weatherOn"] = settings.weatherOn.toString(); p["s.weatherCity"] = settings.weatherCity
        p["s.weatherLat"] = settings.weatherLat.toString(); p["s.weatherLon"] = settings.weatherLon.toString()
        p["s.hotC"] = settings.hotC.toString(); p["s.coldC"] = settings.coldC.toString()
        p["s.weatherLastKind"] = settings.weatherLastKind; p["s.weatherLastDate"] = settings.weatherLastDate
        p["s.micOn"] = settings.micOn.toString(); p["s.camOn"] = settings.camOn.toString()
        p["s.peersOn"] = settings.peersOn.toString()
        p["s.windowSens"] = settings.windowSens.toString()
        p["s.soundSens"] = settings.soundSens.toString()
        p["s.cameraSens"] = settings.cameraSens.toString()
        p["s.nightMode"] = settings.nightMode
        p["s.ambientDim"] = settings.ambientDim.toString()
        p["s.alwaysOnTop"] = settings.alwaysOnTop.toString()
        p["s.trayOnClose"] = settings.trayOnClose.toString()
        p["s.fullscreen"] = settings.fullscreen.toString()
        p["s.floating"] = settings.floating.toString()
        p["s.floatX"] = settings.floatX.toString(); p["s.floatY"] = settings.floatY.toString()
        p["s.floatSize"] = settings.floatSize.toString()
        p["s.floatLocked"] = settings.floatLocked.toString()
        p["s.windowX"] = settings.windowX.toString(); p["s.windowY"] = settings.windowY.toString()
        p["s.windowW"] = settings.windowW.toString(); p["s.windowH"] = settings.windowH.toString()

        try {
            file.parentFile?.mkdirs()
            // Escritura atómica: primero a un temporal y luego se renombra, para no corromper el archivo.
            val tmp = File(file.parentFile, file.name + ".tmp")
            FileOutputStream(tmp).use { p.store(it.writer(Charsets.UTF_8), "Lumen") }
            if (!tmp.renameTo(file)) {
                file.delete()
                tmp.renameTo(file)
            }
        } catch (_: Exception) {
            // Si el disco no está disponible, la app sigue funcionando sin guardar.
        }
    }

    companion object {
        fun defaultFile(): File {
            val appData = System.getenv("APPDATA")
            val dir = if (!appData.isNullOrBlank()) File(appData, "Lumen")
            else File(System.getProperty("user.home"), ".lumen")
            return File(dir, "lumen.properties")
        }
    }
}
