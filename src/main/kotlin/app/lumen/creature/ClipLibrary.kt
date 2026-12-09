package app.lumen.creature

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Catálogo de animaciones. Para añadir una nueva basta con declarar otro `clip(...)`
 * en la lista de abajo: el cerebro y la galería la recogen automáticamente.
 */
object ClipLibrary {

    private fun clip(
        id: String,
        name: String,
        duration: Float,
        kind: Kind,
        rarity: Rarity = Rarity.COMMON,
        build: ClipBuilder.() -> Unit
    ): Clip {
        val b = ClipBuilder()
        b.build()
        return b.finish(id, name, duration, kind, rarity)
    }

    val all: List<Clip> = listOf(
        // ───────────── PARPADEOS ─────────────
        clip("blink_soft", "Parpadeo suave", 0.24f, Kind.BLINK) {
            at(0.5f, Pose(open = 0.02f))
        },
        clip("blink_quick", "Parpadeo rápido", 0.14f, Kind.BLINK) {
            at(0.5f, Pose(open = 0f))
        },
        clip("blink_slow", "Parpadeo lento", 0.6f, Kind.BLINK) {
            at(0.35f, Pose(open = 0.02f))
            at(0.65f, Pose(open = 0.02f))
        },
        clip("blink_double", "Doble parpadeo", 0.55f, Kind.BLINK) {
            at(0.14f, Pose(open = 0f))
            at(0.3f, Pose())
            at(0.55f, Pose(open = 0f))
            at(0.75f, Pose())
        },
        clip("blink_heavy", "Parpadeo pesado", 0.95f, Kind.BLINK) {
            at(0.3f, Pose(open = 0.35f))
            at(0.5f, Pose(open = 0.02f))
            at(0.62f, Pose(open = 0.02f))
            at(0.82f, Pose(open = 0.45f))
        },
        clip("blink_flutter", "Aleteo de pestañas", 0.7f, Kind.BLINK, Rarity.UNCOMMON) {
            at(0.1f, Pose(open = 0f))
            at(0.2f, Pose())
            at(0.35f, Pose(open = 0f))
            at(0.45f, Pose())
            at(0.6f, Pose(open = 0f))
            at(0.72f, Pose())
        },
        clip("wink_left", "Guiño izquierdo", 0.45f, Kind.BLINK, Rarity.UNCOMMON) {
            at(0.4f, Pose(openL = 0.02f, lowerLid = 0.1f))
            at(0.6f, Pose(openL = 0.02f, lowerLid = 0.1f))
        },
        clip("wink_right", "Guiño derecho", 0.45f, Kind.BLINK, Rarity.UNCOMMON) {
            at(0.4f, Pose(openR = 0.02f, lowerLid = 0.1f))
            at(0.6f, Pose(openR = 0.02f, lowerLid = 0.1f))
        },

        // ───────────── MIRADAS ─────────────
        clip("look_left", "Mirar a la izquierda", 1.0f, Kind.GAZE) {
            at(0.25f, Pose(lookX = -0.85f)); at(0.7f, Pose(lookX = -0.85f))
        },
        clip("look_right", "Mirar a la derecha", 1.0f, Kind.GAZE) {
            at(0.25f, Pose(lookX = 0.85f)); at(0.7f, Pose(lookX = 0.85f))
        },
        clip("look_up", "Mirar arriba", 1.0f, Kind.GAZE) {
            at(0.25f, Pose(lookY = -0.8f)); at(0.7f, Pose(lookY = -0.8f))
        },
        clip("look_down", "Mirar abajo", 1.0f, Kind.GAZE) {
            at(0.25f, Pose(lookY = 0.8f)); at(0.7f, Pose(lookY = 0.8f))
        },
        clip("look_up_left", "Mirar arriba-izquierda", 1.0f, Kind.GAZE) {
            at(0.25f, Pose(lookX = -0.75f, lookY = -0.7f)); at(0.7f, Pose(lookX = -0.75f, lookY = -0.7f))
        },
        clip("look_up_right", "Mirar arriba-derecha", 1.0f, Kind.GAZE) {
            at(0.25f, Pose(lookX = 0.75f, lookY = -0.7f)); at(0.7f, Pose(lookX = 0.75f, lookY = -0.7f))
        },
        clip("look_down_left", "Mirar abajo-izquierda", 1.0f, Kind.GAZE) {
            at(0.25f, Pose(lookX = -0.75f, lookY = 0.7f)); at(0.7f, Pose(lookX = -0.75f, lookY = 0.7f))
        },
        clip("look_down_right", "Mirar abajo-derecha", 1.0f, Kind.GAZE) {
            at(0.25f, Pose(lookX = 0.75f, lookY = 0.7f)); at(0.7f, Pose(lookX = 0.75f, lookY = 0.7f))
        },
        clip("look_around", "Mirar alrededor", 2.0f, Kind.GAZE) {
            at(0.2f, Pose(lookX = -0.85f)); at(0.4f, Pose(lookX = -0.85f))
            at(0.65f, Pose(lookX = 0.85f)); at(0.8f, Pose(lookX = 0.85f))
        },
        clip("scan_slow", "Barrido lento", 2.8f, Kind.GAZE) {
            at(0.15f, Pose(lookX = -0.8f)); at(0.45f, Pose(lookX = 0.8f))
            at(0.75f, Pose(lookY = -0.7f))
        },
        clip("glance_back", "Vistazo atrás", 0.9f, Kind.GAZE) {
            at(0.2f, Pose(lookX = 0.9f, open = 1.1f)); at(0.4f, Pose(lookX = 0.9f, open = 1.1f))
            at(0.6f, Pose(lookX = -0.3f))
        },
        clip("eye_roll", "Girar los ojos", 1.5f, Kind.GAZE, Rarity.UNCOMMON) {
            val steps = 10
            for (i in 0..steps) {
                val a = (2.0 * PI * i / steps).toFloat()
                at(0.1f + 0.8f * i / steps, Pose(lookX = 0.7f * cos(a), lookY = 0.7f * sin(a), lidTop = 0.15f))
            }
        },

        // ───────────── EXPRESIONES ─────────────
        clip("surprise_pop", "Sorpresa", 1.0f, Kind.EXPRESSION) {
            at(0.12f, Pose(open = 1.45f, sizeY = 1.2f, sizeX = 1.1f, bounce = 0.3f))
            at(0.6f, Pose(open = 1.3f, sizeY = 1.15f, sizeX = 1.05f))
        },
        clip("wide_open", "Ojos muy abiertos", 1.1f, Kind.EXPRESSION) {
            at(0.2f, Pose(open = 1.4f, glow = 1.2f)); at(0.8f, Pose(open = 1.35f, glow = 1.2f))
        },
        clip("squint_suspicious", "Mirada sospechosa", 1.4f, Kind.EXPRESSION) {
            at(0.25f, Pose(open = 0.5f, tilt = 0.5f, lookX = 0.5f)); at(0.8f, Pose(open = 0.5f, tilt = 0.5f, lookX = 0.5f))
        },
        clip("half_lid_bored", "Párpados caídos", 1.8f, Kind.EXPRESSION) {
            at(0.25f, Pose(lidTop = 0.42f, open = 0.85f, lookY = -0.2f, glow = 0.8f))
            at(0.8f, Pose(lidTop = 0.42f, open = 0.85f, lookY = -0.2f, glow = 0.8f))
        },
        clip("happy_squeeze", "Ojos sonrientes", 1.2f, Kind.EXPRESSION) {
            at(0.25f, Pose(lowerLid = 0.75f, open = 0.92f, glow = 1.3f)); at(0.7f, Pose(lowerLid = 0.75f, open = 0.92f, glow = 1.3f))
        },
        clip("joy_bounce", "Salto de alegría", 0.9f, Kind.EXPRESSION) {
            at(0.15f, Pose(bounce = 1f, lowerLid = 0.5f, sizeY = 1.1f))
            at(0.35f, Pose(bounce = 0f, sizeY = 0.9f, lowerLid = 0.5f))
            at(0.55f, Pose(bounce = 0.6f, lowerLid = 0.5f))
            at(0.8f, Pose(bounce = 0f, lowerLid = 0.3f))
        },
        clip("love_pulse", "Pulso de cariño", 2.0f, Kind.EXPRESSION) {
            at(0.2f, Pose(glow = 1.5f, lowerLid = 0.5f, sizeX = 1.05f))
            at(0.4f, Pose(glow = 1.0f, lowerLid = 0.5f))
            at(0.6f, Pose(glow = 1.6f, lowerLid = 0.55f, sizeX = 1.06f))
            at(0.85f, Pose(glow = 1.1f, lowerLid = 0.4f))
        },
        clip("angry_glare", "Mirada furiosa", 1.5f, Kind.EXPRESSION) {
            at(0.2f, Pose(tilt = 0.9f, open = 0.6f, glow = 1.3f, shake = 0.05f))
            at(0.85f, Pose(tilt = 0.9f, open = 0.6f, glow = 1.3f, shake = 0.05f))
        },
        clip("angry_twitch", "Tic de enojo", 0.6f, Kind.EXPRESSION) {
            at(0.2f, Pose(tilt = 0.9f, shake = 0.35f, open = 0.6f))
            at(0.5f, Pose(tilt = 0.6f, shake = 0.2f, open = 0.7f))
        },
        clip("sad_droop", "Tristeza", 2.2f, Kind.EXPRESSION) {
            at(0.3f, Pose(tilt = -0.8f, lookY = 0.6f, open = 0.7f, glow = 0.6f))
            at(0.8f, Pose(tilt = -0.8f, lookY = 0.6f, open = 0.7f, glow = 0.6f))
        },
        clip("sad_sigh", "Suspiro triste", 2.0f, Kind.EXPRESSION) {
            at(0.3f, Pose(lookY = 0.5f, tilt = -0.5f, open = 0.7f, sizeY = 0.95f))
            at(0.55f, Pose(lookY = 0.55f, tilt = -0.55f, open = 0.65f, sizeY = 1.04f))
            at(0.85f, Pose(lookY = 0.5f, tilt = -0.5f, open = 0.7f, sizeY = 0.95f))
        },
        clip("curious_tilt", "Cabeza ladeada", 1.5f, Kind.EXPRESSION) {
            at(0.25f, Pose(roll = 9f, openL = 1.15f, openR = 0.88f, lookX = 0.25f))
            at(0.75f, Pose(roll = 9f, openL = 1.15f, openR = 0.88f, lookX = 0.25f))
        },
        clip("curious_lean", "Acercarse con curiosidad", 1.3f, Kind.EXPRESSION) {
            at(0.3f, Pose(sizeX = 1.08f, sizeY = 1.08f, lookY = -0.15f, gap = -0.05f))
            at(0.7f, Pose(sizeX = 1.08f, sizeY = 1.08f, lookY = -0.15f, gap = -0.05f))
        },
        clip("proud_up", "Orgullo", 1.3f, Kind.EXPRESSION, Rarity.UNCOMMON) {
            at(0.3f, Pose(lookY = -0.4f, open = 1.1f, glow = 1.2f, bounce = 0.2f))
            at(0.75f, Pose(lookY = -0.4f, open = 1.1f, glow = 1.2f, bounce = 0.2f))
        },
        clip("shy_look_away", "Apartar la mirada", 1.5f, Kind.EXPRESSION) {
            at(0.25f, Pose(tilt = -0.3f, lookX = -0.7f, lookY = 0.4f, open = 0.8f))
            at(0.75f, Pose(tilt = -0.3f, lookX = -0.7f, lookY = 0.4f, open = 0.8f))
        },
        clip("smug_grin", "Sonrisa pícara", 1.3f, Kind.EXPRESSION, Rarity.UNCOMMON) {
            at(0.3f, Pose(lidTop = 0.25f, lowerLid = 0.35f, tilt = 0.2f, lookX = 0.4f))
            at(0.75f, Pose(lidTop = 0.25f, lowerLid = 0.35f, tilt = 0.2f, lookX = 0.4f))
        },
        clip("deep_focus", "Concentración", 1.7f, Kind.EXPRESSION, Rarity.UNCOMMON) {
            at(0.25f, Pose(open = 0.75f, glow = 1.35f, sizeX = 0.97f))
            at(0.8f, Pose(open = 0.75f, glow = 1.35f, sizeX = 0.97f))
        },

        // ───────────── SUEÑO ─────────────
        clip("yawn", "Bostezo", 2.4f, Kind.SLEEP) {
            at(0.3f, Pose(open = 0.15f, tilt = -0.15f, sizeY = 0.95f, bounce = 0.15f))
            at(0.65f, Pose(open = 0.12f, tilt = -0.15f, sizeY = 0.95f, bounce = 0.12f))
            at(0.85f, Pose(open = 0.7f))
        },
        clip("sleepy_nod", "Cabeceo de sueño", 2.0f, Kind.SLEEP) {
            at(0.3f, Pose(bounce = -0.45f, open = 0.3f))
            at(0.45f, Pose(bounce = -0.05f, open = 1.0f))
            at(0.7f, Pose(bounce = -0.4f, open = 0.25f))
        },
        clip("fall_asleep", "Quedarse dormida", 3.0f, Kind.SLEEP) {
            at(0.4f, Pose(open = 0.35f, lookY = 0.2f))
            at(0.55f, Pose(open = 0.5f))
            at(0.8f, Pose(open = 0.05f, bounce = -0.3f))
        },
        clip("wake_up", "Despertar", 1.7f, Kind.SLEEP) {
            at(0.2f, Pose(open = 0.05f))
            at(0.45f, Pose(open = 0.6f, sizeY = 1.1f))
            at(0.65f, Pose(open = 0.35f))
            at(0.85f, Pose(open = 1.1f))
        },
        clip("dream_flutter", "Soñando", 1.8f, Kind.SLEEP) {
            at(0.3f, Pose(lookX = 0.3f, shake = 0.06f))
            at(0.6f, Pose(lookX = -0.3f, shake = 0.08f, lookY = 0.1f))
        },
        clip("snore_pulse", "Respiración profunda", 2.6f, Kind.SLEEP) {
            at(0.4f, Pose(sizeY = 1.08f, sizeX = 1.04f, glow = 1.2f))
            at(0.55f, Pose(sizeY = 1.08f, sizeX = 1.04f, glow = 1.2f))
            at(0.85f, Pose(sizeY = 0.96f))
        },
        clip("stretch", "Estirarse", 1.8f, Kind.SLEEP) {
            at(0.3f, Pose(sizeY = 1.3f, sizeX = 0.9f, bounce = 0.3f, open = 0.5f))
            at(0.6f, Pose(sizeY = 1.35f, sizeX = 0.88f, bounce = 0.35f, open = 0.45f))
            at(0.85f, Pose(sizeY = 0.95f))
        },

        // ───────────── REACCIONES ─────────────
        clip("shake_nervous", "Temblor nervioso", 1.5f, Kind.REACTION) {
            at(0.15f, Pose(shake = 0.25f, open = 1.15f, sizeX = 0.95f))
            at(0.85f, Pose(shake = 0.25f, open = 1.15f, sizeX = 0.95f))
        },
        clip("shiver_cold", "Escalofrío", 3.0f, Kind.REACTION) {
            // FRÍO: ojos azul hielo, pequeños y apretados, con un temblor rápido; sin lágrimas
            val n = 30
            for (i in 0..n) {
                val f = i.toFloat() / n
                val s = if (i % 2 == 0) 1f else -1f
                at(
                    0.05f + 0.88f * f,
                    Pose(
                        temp = -1f, shake = 0.55f, roll = 3.5f * s, open = 0.72f, lowerLid = 0.32f,
                        sizeX = 0.9f, sizeY = 0.86f, glow = 0.9f, bounce = -0.04f * s, gap = -0.03f
                    )
                )
            }
        },
        clip("hot_pant", "Calor", 4.4f, Kind.REACTION) {
            // CALOR: ojos naranja, párpados pesados que miran hacia abajo, jadeo lento y gotas de sudor
            at(0.08f, Pose(temp = 1f, open = 0.62f, lidTop = 0.3f, lookY = 0.45f, glow = 1.35f, sizeY = 0.92f, tilt = 0.12f))
            at(0.20f, Pose(temp = 1f, open = 0.66f, lidTop = 0.3f, lookY = 0.45f, glow = 1.4f, sizeY = 1.1f, sizeX = 1.04f, tilt = 0.12f, sweat = 0.1f))
            at(0.30f, Pose(temp = 1f, open = 0.62f, lidTop = 0.32f, lookY = 0.5f, glow = 1.3f, sizeY = 0.92f, tilt = 0.12f, sweat = 0.7f))
            at(0.42f, Pose(temp = 1f, open = 0.66f, lidTop = 0.3f, lookY = 0.45f, glow = 1.4f, sizeY = 1.1f, sizeX = 1.04f, tilt = 0.12f, sweat = 1f))
            at(0.52f, Pose(temp = 1f, open = 0.62f, lidTop = 0.32f, lookY = 0.5f, glow = 1.3f, sizeY = 0.92f, tilt = 0.12f, sweat = 0.05f))
            at(0.64f, Pose(temp = 1f, open = 0.66f, lidTop = 0.3f, lookY = 0.45f, glow = 1.4f, sizeY = 1.1f, sizeX = 1.04f, tilt = 0.12f, sweat = 0.4f))
            at(0.76f, Pose(temp = 1f, open = 0.62f, lidTop = 0.32f, lookY = 0.5f, glow = 1.3f, sizeY = 0.92f, tilt = 0.12f, sweat = 0.9f))
            at(0.88f, Pose(temp = 1f, open = 0.66f, lidTop = 0.3f, lookY = 0.45f, glow = 1.35f, sizeY = 1.08f, tilt = 0.12f, sweat = 0.2f))
        },
        clip("dizzy_spin", "Mareo", 3.8f, Kind.REACTION) {
            // Los ojos giran en espiral, la cabeza se bambolea y los ojos se vuelven desiguales
            val steps = 24
            for (i in 0..steps) {
                val f = i.toFloat() / steps
                val a = (2.0 * PI * 2.4 * f).toFloat()
                val fade = 1f - 0.35f * f
                at(
                    0.06f + 0.88f * f,
                    Pose(
                        lookX = 0.7f * cos(a) * fade, lookY = 0.6f * sin(a) * fade,
                        roll = 12f * sin(a) * fade, open = 0.78f + 0.12f * sin(a * 0.5f),
                        openL = 1f + 0.18f * sin(a), openR = 1f - 0.18f * sin(a),
                        tilt = -0.2f, lowerLid = 0.15f, glow = 0.9f, shake = 0.04f
                    )
                )
            }
        },
        clip("startle_jump", "Sobresalto", 1.0f, Kind.REACTION) {
            at(0.1f, Pose(bounce = 1.0f, open = 1.5f, sizeY = 1.25f, shake = 0.1f))
            at(0.4f, Pose(bounce = 0.2f, open = 1.3f))
            at(0.7f, Pose(open = 1.15f))
        },
        clip("flinch", "Encogerse", 0.7f, Kind.REACTION) {
            at(0.15f, Pose(open = 0.15f, bounce = -0.2f, roll = -6f, shake = 0.2f))
            at(0.5f, Pose(open = 0.6f, roll = -3f))
        },
        clip("giggle", "Risita", 1.3f, Kind.REACTION) {
            at(0.1f, Pose(bounce = 0.35f, lowerLid = 0.5f)); at(0.25f, Pose(bounce = 0f, lowerLid = 0.5f))
            at(0.4f, Pose(bounce = 0.35f, lowerLid = 0.5f)); at(0.55f, Pose(bounce = 0f, lowerLid = 0.5f))
            at(0.7f, Pose(bounce = 0.3f, lowerLid = 0.4f)); at(0.85f, Pose(bounce = 0f, lowerLid = 0.3f))
        },
        clip("purr_glow", "Ronroneo de luz", 2.4f, Kind.REACTION) {
            at(0.15f, Pose(glow = 1.4f, lowerLid = 0.5f, open = 0.65f))
            at(0.35f, Pose(glow = 0.9f, lowerLid = 0.5f, open = 0.65f))
            at(0.55f, Pose(glow = 1.45f, lowerLid = 0.5f, open = 0.65f))
            at(0.75f, Pose(glow = 0.95f, lowerLid = 0.5f, open = 0.65f))
        },
        clip("achoo", "Estornudo", 1.1f, Kind.REACTION, Rarity.RARE) {
            at(0.35f, Pose(open = 0.1f, sizeY = 0.85f))
            at(0.5f, Pose(open = 1.4f, bounce = 0.8f, shake = 0.3f))
            at(0.8f, Pose(open = 0.8f))
        },
        clip("hiccup", "Hipo", 0.5f, Kind.REACTION) {
            at(0.2f, Pose(bounce = 0.45f, sizeY = 1.08f))
        },
        clip("nuzzle", "Arrumaco", 1.6f, Kind.REACTION, Rarity.UNCOMMON) {
            at(0.25f, Pose(roll = -8f, lowerLid = 0.5f, open = 0.7f, lookX = -0.3f))
            at(0.6f, Pose(roll = 8f, lowerLid = 0.5f, open = 0.7f, lookX = 0.3f))
            at(0.85f, Pose(roll = 0f, lowerLid = 0.4f, open = 0.8f))
        },
        clip("pet_melt", "Derretirse con la caricia", 2.2f, Kind.REACTION) {
            at(0.25f, Pose(lowerLid = 0.6f, open = 0.55f, lookY = 0.15f, glow = 1.2f, roll = 4f))
            at(0.8f, Pose(lowerLid = 0.6f, open = 0.55f, lookY = 0.15f, glow = 1.2f, roll = 4f))
        },
        clip("poke_react", "Toque", 0.7f, Kind.REACTION) {
            at(0.2f, Pose(open = 0.5f, sizeY = 0.8f, bounce = -0.15f))
            at(0.45f, Pose(open = 1.2f))
        },
        clip("tired_sigh", "Suspiro de cansancio", 2.0f, Kind.REACTION) {
            at(0.3f, Pose(lookY = 0.4f, open = 0.6f, sizeY = 0.95f))
            at(0.75f, Pose(lookY = 0.4f, open = 0.6f, sizeY = 0.95f))
        },
        clip("look_at_user_delight", "Alegría al verte", 1.8f, Kind.REACTION) {
            at(0.2f, Pose(open = 1.2f, lowerLid = 0.3f, glow = 1.4f, bounce = 0.4f, sizeY = 1.1f))
            at(0.6f, Pose(open = 1.1f, lowerLid = 0.4f, glow = 1.35f))
        },
        clip("double_take", "Doble mirada", 1.5f, Kind.REACTION, Rarity.UNCOMMON) {
            at(0.15f, Pose(lookX = -0.8f)); at(0.35f, Pose(lookX = 0f))
            at(0.55f, Pose(lookX = -0.8f)); at(0.75f, Pose(lookX = -0.8f, open = 1.35f))
        },

        // ───────────── SOCIALES (otra criatura cerca) ─────────────
        clip("peer_wave", "Saludo a otra criatura", 1.6f, Kind.SOCIAL) {
            at(0.2f, Pose(lookX = 0.7f, lowerLid = 0.4f, bounce = 0.3f))
            at(0.5f, Pose(lookX = 0.7f, lowerLid = 0.4f, bounce = 0f))
            at(0.7f, Pose(lookX = 0.7f, lowerLid = 0.4f, bounce = 0.3f))
        },
        clip("peer_shy", "Timidez ante otra criatura", 1.8f, Kind.SOCIAL) {
            at(0.25f, Pose(lookX = -0.6f, lookY = 0.4f, tilt = -0.4f, open = 0.8f))
            at(0.75f, Pose(lookX = -0.6f, lookY = 0.4f, tilt = -0.4f, open = 0.8f))
        },
        clip("peer_mirror", "Imitar a otra criatura", 1.4f, Kind.SOCIAL) {
            at(0.3f, Pose(sizeX = 1.05f, roll = 5f, open = 1.1f))
            at(0.7f, Pose(sizeX = 1.05f, roll = -5f, open = 1.1f))
        },

        // ───────────── CORAZONES Y LÁGRIMAS ─────────────
        clip("heart_eyes", "Ojos de corazón", 3.2f, Kind.EXPRESSION) {
            at(0.12f, Pose(heart = 1f, glow = 1.4f, sizeX = 1.05f))
            at(0.28f, Pose(heart = 1f, glow = 1.1f))
            at(0.40f, Pose(heart = 1f, glow = 1.6f, sizeX = 1.1f, sizeY = 1.1f))
            at(0.55f, Pose(heart = 1f, glow = 1.1f))
            at(0.68f, Pose(heart = 1f, glow = 1.6f, sizeX = 1.1f, sizeY = 1.1f))
            at(0.85f, Pose(heart = 0.9f, glow = 1.2f))
        },
        clip("teary_eyes", "Ojos llorosos", 4.2f, Kind.EXPRESSION) {
            at(0.12f, Pose(tilt = -0.75f, open = 0.78f, lookY = 0.5f, glow = 0.7f, lowerLid = 0.15f))
            at(0.20f, Pose(tilt = -0.8f, open = 0.75f, lookY = 0.5f, glow = 0.7f, lowerLid = 0.2f, tear = 0f))
            at(0.48f, Pose(tilt = -0.8f, open = 0.75f, lookY = 0.55f, glow = 0.7f, lowerLid = 0.2f, tear = 1f))
            at(0.50f, Pose(tilt = -0.8f, open = 0.75f, lookY = 0.55f, glow = 0.7f, lowerLid = 0.2f, tear = 0f))
            at(0.58f, Pose(tilt = -0.8f, open = 0.72f, lookY = 0.55f, glow = 0.65f, lowerLid = 0.2f, tear = 0f))
            at(0.84f, Pose(tilt = -0.8f, open = 0.72f, lookY = 0.55f, glow = 0.65f, lowerLid = 0.2f, tear = 1f))
            at(0.86f, Pose(tilt = -0.7f, open = 0.78f, lookY = 0.5f, glow = 0.7f, lowerLid = 0.15f, tear = 0f))
        },

        // ───────────── ESPECIALES / RARAS ─────────────
        clip("scan_pulse", "Escaneo", 2.2f, Kind.QUIRK, Rarity.UNCOMMON) {
            at(0.1f, Pose(lookX = -0.85f, glow = 1.5f)); at(0.5f, Pose(lookX = 0.85f, glow = 1.5f))
            at(0.8f, Pose(lookX = 0f, glow = 1.2f))
        },
        clip("star_gaze", "Mirar las estrellas", 2.2f, Kind.QUIRK, Rarity.UNCOMMON) {
            at(0.25f, Pose(lookY = -0.75f, glow = 1.4f, open = 1.2f, lowerLid = 0.2f))
            at(0.75f, Pose(lookY = -0.75f, glow = 1.4f, open = 1.2f, lowerLid = 0.2f))
        },
        clip("glitch_flicker", "Interferencia", 1.0f, Kind.QUIRK, Rarity.RARE) {
            at(0.1f, Pose(shake = 0.4f, open = 0.2f, sizeX = 1.2f))
            at(0.2f, Pose(shake = 0.1f, open = 1.2f, sizeX = 0.8f))
            at(0.3f, Pose(shake = 0.45f, open = 0.6f, sizeY = 1.2f, glow = 1.6f))
            at(0.45f, Pose(shake = 0f, open = 1f))
            at(0.6f, Pose(shake = 0.3f, open = 0.1f))
            at(0.7f, Pose())
        },
        clip("hologram_wobble", "Holograma", 2.0f, Kind.QUIRK, Rarity.RARE) {
            at(0.2f, Pose(roll = 3f, sizeX = 1.05f, glow = 0.9f))
            at(0.4f, Pose(roll = -3f, sizeX = 0.96f, glow = 1.25f))
            at(0.6f, Pose(roll = 2f, sizeX = 1.04f, glow = 0.85f))
            at(0.8f, Pose(roll = -1f, glow = 1.15f))
        },
        clip("sparkle_eyes", "Ojos centelleantes", 1.8f, Kind.QUIRK, Rarity.RARE) {
            at(0.15f, Pose(glow = 1.7f, sizeX = 1.03f, sizeY = 1.03f))
            at(0.3f, Pose(glow = 0.8f))
            at(0.5f, Pose(glow = 1.9f, sizeX = 1.04f, sizeY = 1.04f))
            at(0.7f, Pose(glow = 0.9f))
            at(0.85f, Pose(glow = 1.5f))
        },
        clip("heartbeat", "Latido", 1.7f, Kind.QUIRK, Rarity.EPIC) {
            at(0.1f, Pose(sizeX = 1.12f, sizeY = 1.12f, glow = 1.5f, lowerLid = 0.4f))
            at(0.2f, Pose(sizeX = 1.0f, sizeY = 1.0f, lowerLid = 0.4f))
            at(0.32f, Pose(sizeX = 1.14f, sizeY = 1.14f, glow = 1.6f, lowerLid = 0.4f))
            at(0.45f, Pose(lowerLid = 0.3f))
            at(0.6f, Pose(sizeX = 1.12f, sizeY = 1.12f, glow = 1.5f, lowerLid = 0.4f))
            at(0.7f, Pose(lowerLid = 0.3f))
        },
        clip("supernova_pop", "Supernova", 1.5f, Kind.QUIRK, Rarity.EPIC) {
            at(0.3f, Pose(sizeX = 1.5f, sizeY = 1.5f, glow = 2.3f, open = 1.3f))
            at(0.5f, Pose(sizeX = 1.35f, sizeY = 1.35f, glow = 2.0f, open = 1.2f))
        }
    )

    val byId: Map<String, Clip> = all.associateBy { it.id }

    fun get(id: String): Clip? = byId[id]

    fun byKind(kind: Kind): List<Clip> = all.filter { it.kind == kind }
}
