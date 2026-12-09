package app.lumen.creature

enum class Climate { COMFORT, COLD, HOT }

enum class Light { DARK, NORMAL, BRIGHT }

/** Todo lo que el mundo le puede "decir" a la criatura. Los sensores solo producen estos eventos. */
sealed interface PetEvent {
    // ── Tacto (coordenadas normalizadas: -1..1 respecto al centro de los ojos) ──
    data class FingerDown(val x: Float, val y: Float) : PetEvent
    data class FingerMove(val x: Float, val y: Float) : PetEvent
    data object FingerUp : PetEvent
    data class Tap(val onEyes: Boolean) : PetEvent
    data object DoubleTap : PetEvent
    data class LongPressStart(val onEyes: Boolean) : PetEvent
    data object LongPressEnd : PetEvent
    data class Caress(val strength: Float) : PetEvent
    data class Swipe(val dx: Float, val dy: Float, val speed: Float) : PetEvent

    // ── Movimiento ──
    data class Shake(val intensity: Float) : PetEvent
    data object Dizzy : PetEvent
    data class Spin(val intensity: Float) : PetEvent
    data class Tilt(val x: Float, val y: Float) : PetEvent
    data object FaceDown : PetEvent
    data object FaceUp : PetEvent
    data object OnSurface : PetEvent
    data object PickedUp : PetEvent

    // ── Sonido ──
    data class Loud(val intensity: Float) : PetEvent
    data object Noisy : PetEvent
    data object Quiet : PetEvent

    // ── Cámara ──
    data object FaceAppeared : PetEvent
    data class FaceSeen(val x: Float, val y: Float, val size: Float) : PetEvent
    data object FaceClose : PetEvent
    data object FaceLost : PetEvent
    data class MotionSeen(val level: Float, val x: Float, val y: Float) : PetEvent

    // ── Ambiente ──
    data class ClimateChanged(val climate: Climate) : PetEvent
    data class LightChanged(val light: Light) : PetEvent
    data object PhoneWarm : PetEvent
    data class NightChanged(val night: Boolean) : PetEvent

    // ── Otras criaturas (Bluetooth) ──
    data class PeerNear(val rssi: Int, val emotion: Emotion?, val appearance: Int) : PetEvent
    data object PeerGone : PetEvent

    // ── Ciclo de vida ──
    data class Resumed(val awaySeconds: Long, val hour: Int) : PetEvent

    // ── Trato (palabras amables / gritos) ──
    data object Praise : PetEvent
    data object Scold : PetEvent

    /** Aviso del clima, una sola vez: la criatura reacciona y no queda en estado permanente. */
    data class WeatherAlert(val kind: Climate, val tempC: Float) : PetEvent

    /** Reproduce una animación concreta (galería de animaciones). */
    data class PlayClip(val id: String) : PetEvent
}
