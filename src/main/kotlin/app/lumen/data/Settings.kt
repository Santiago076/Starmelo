package app.lumen.data

import app.lumen.creature.Appearances
import app.lumen.creature.BodyMode
import app.lumen.creature.EyeColor
import app.lumen.creature.EyeStyle

enum class NightMode(val label: String) {
    AUTO("Automático (22:00 – 07:00)"),
    ALWAYS("Siempre de noche"),
    NEVER("Nunca (sin ciclo día/noche)")
}

/** Preferencias del usuario. Se guardan junto con la memoria de la criatura. */
class Settings {
    var eyeColor: String = "cyan"
    var eyeStyle: String = EyeStyle.SOFT.name
    /** Si es true, cada vez que se abre Lumen los ojos salen con un color y un estilo al azar. */
    var eyeRandom: Boolean = true
    var bodyMode: String = BodyMode.EYES.name

    // Contraseña para cambiar la apariencia (solo se guarda un hash con sal, nunca la contraseña)
    var lockSalt: String = ""
    var lockHash: String = ""

    // Clima (usa Internet solo para esto; apagado por defecto)
    var weatherOn: Boolean = false
    var weatherCity: String = "Armenia, Quindío"
    var weatherLat: Double = 4.5339
    var weatherLon: Double = -75.6811
    var hotC: Int = 27
    var coldC: Int = 20
    var weatherLastKind: String = ""
    var weatherLastDate: String = ""

    var micOn: Boolean = false
    var camOn: Boolean = false
    var peersOn: Boolean = false

    var windowSens: Float = 1f
    var soundSens: Float = 1f
    var cameraSens: Float = 1f

    var nightMode: String = NightMode.AUTO.name
    var ambientDim: Boolean = true
    var alwaysOnTop: Boolean = false
    var trayOnClose: Boolean = true
    var fullscreen: Boolean = false

    /** Modo flotante: solo se ve la figura, sin bordes ni fondo, encima de las demás ventanas. */
    var floating: Boolean = false
    var floatX: Int = Int.MIN_VALUE
    var floatY: Int = Int.MIN_VALUE
    var floatSize: Int = 320
    /** Fija la estrella en su sitio: arrastrar la acaricia en vez de moverla (Alt + arrastrar la mueve igualmente). */
    var floatLocked: Boolean = true

    var windowX: Int = -1
    var windowY: Int = -1
    var windowW: Int = 960
    var windowH: Int = 600

    fun color(): EyeColor = Appearances.colorById(eyeColor)
    fun style(): EyeStyle = Appearances.styleById(eyeStyle)
    fun body(): BodyMode = Appearances.bodyById(bodyMode)
    fun night(): NightMode = NightMode.entries.firstOrNull { it.name == nightMode } ?: NightMode.AUTO
}
