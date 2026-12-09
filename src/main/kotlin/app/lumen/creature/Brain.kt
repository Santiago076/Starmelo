package app.lumen.creature

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Lo que el renderizador necesita para dibujar un fotograma. */
class Frame {
    var pose: Pose = Pose()
    var sleepAmt: Float = 0f
    var emotion: Emotion = Emotion.RELAXED
    var time: Float = 0f
}

/**
 * El "cerebro" de la criatura: recibe eventos de los sensores y del tacto, mantiene las
 * emociones, decide comportamientos espontáneos, evoluciona la personalidad y produce
 * una [Pose] por fotograma. No depende de Android, por lo que se puede probar en la JVM.
 */
class Brain(val memory: Memory, private val rng: Random = Random.Default) {

    val emotions = EmotionEngine()
    val player = ClipPlayer()
    val frame = Frame()

    var asleep = false
        private set
    var hourOfDay = 12
    var onCaption: ((String) -> Unit)? = null

    /** Se llama cada vez que empieza una animación (útil para pruebas y depuración). */
    var onClipPlayed: ((String) -> Unit)? = null

    // Entorno
    var night = false
        private set
    private var cold = false
    private var hot = false
    private var dark = false
    private var bright = false
    private var phoneWarm = false
    private var faceVisible = false
    private var faceTtl = 0f
    private var peerNear = false
    private var noisyTtl = 0f
    private var quietTtl = 0f

    // Estado interno
    private var time = 0f
    private var sinceInteraction = 0f
    private var sleepAmt = 0f
    private var lockedSleep = false
    private var holdEyesShut = false
    private var holdPetting = false
    private var smoothed = Pose()

    // Temporizadores
    private var blinkTimer = 1.5f + rng.nextFloat() * 2f
    private var actionTimer = 3f + rng.nextFloat() * 3f
    private var saccadeTimer = 1f
    private var driftTimer = 15f + rng.nextFloat() * 20f
    private var sleepActTimer = 6f
    private var lastBlink = ""
    private var lastPet = -100f
    private val tapTimes = ArrayList<Float>()
    private val recent = ArrayDeque<String>()
    private val lastGain = HashMap<String, Float>()
    private val timers = ArrayList<Pair<Float, () -> Unit>>()

    // Mirada
    private var gx = 0f
    private var gy = 0f
    private var tx = 0f
    private var ty = 0f
    private var extX = 0f
    private var extY = 0f
    private var extTtl = 0f
    private var tiltTx = 0f
    private var tiltTy = 0f
    private var tiltX = 0f
    private var tiltY = 0f

    private class Auto(val id: String, val weight: () -> Float, val extra: (() -> Unit)? = null)

    private fun lv(e: Emotion) = emotions.level(e)
    private val tr get() = memory.traits

    private val autos: List<Auto> = listOf(
        Auto("yawn", { 0.15f + 2.5f * lv(Emotion.SLEEPY) + 1.5f * lv(Emotion.BORED) }),
        Auto("look_around", { 0.6f + 1.5f * lv(Emotion.CURIOUS) + 1.2f * lv(Emotion.BORED) }),
        Auto("scan_slow", { 0.3f + 1.2f * lv(Emotion.CURIOUS) }),
        Auto("glance_back", { 0.4f + 0.8f * tr.shy }),
        Auto("double_take", { 0.15f + 0.6f * lv(Emotion.CURIOUS) }),
        Auto("eye_roll", { 0.1f + 1.2f * lv(Emotion.BORED) * (0.3f + tr.rebel) }),
        Auto("curious_tilt", { 0.3f + 2f * lv(Emotion.CURIOUS) }),
        Auto("curious_lean", { 0.2f + lv(Emotion.CURIOUS) }),
        Auto("heart_eyes", { if (memory.bond > 10f) 2.2f * lv(Emotion.AFFECTIONATE) else 0f }),
        Auto("teary_eyes", { 1.5f * (lv(Emotion.SAD) - 0.45f).coerceAtLeast(0f) }),
        Auto("happy_squeeze", { 0.45f + 2f * lv(Emotion.HAPPY) + lv(Emotion.AFFECTIONATE) }),
        Auto("joy_bounce", { 0.35f + 2.5f * lv(Emotion.HAPPY) * tr.playful }),
        Auto("giggle", { 0.3f + 1.5f * lv(Emotion.HAPPY) * tr.playful }),
        Auto("love_pulse", { 2f * lv(Emotion.AFFECTIONATE) }),
        Auto("purr_glow", { 1.5f * lv(Emotion.AFFECTIONATE) + lv(Emotion.RELAXED) * 0.4f }),
        Auto("stretch", { 0.1f + 1.2f * lv(Emotion.SLEEPY) + 0.5f * lv(Emotion.RELAXED) }),
        Auto("sad_sigh", { 1.2f * lv(Emotion.SAD) }),
        Auto("sad_droop", { 0.8f * lv(Emotion.SAD) }),
        Auto("tired_sigh", { lv(Emotion.SLEEPY) + 0.8f * lv(Emotion.BORED) }),
        Auto("sleepy_nod", { 2.5f * lv(Emotion.SLEEPY) }),
        Auto("hiccup", { 0.08f }),
        Auto("achoo", { 0.03f }),
        Auto("shake_nervous", { 2.5f * lv(Emotion.STRESSED) + 2f * lv(Emotion.SCARED) }),
        Auto("shiver_cold", { if (cold) 6f else 0f }),
        Auto("hot_pant", { if (hot) 6f else 0f }),
        Auto("angry_twitch", { 3f * lv(Emotion.ANGRY) }),
        Auto("angry_glare", { 2f * lv(Emotion.ANGRY) }),
        Auto("squint_suspicious", { 0.1f + 1.2f * tr.rebel * lv(Emotion.CURIOUS) + lv(Emotion.ANGRY) }),
        Auto("shy_look_away", { 0.12f + 2f * tr.shy * lv(Emotion.SCARED) + 0.4f * tr.shy }),
        Auto("smug_grin", { 0.05f + 0.5f * tr.rebel * lv(Emotion.HAPPY) }),
        Auto("proud_up", { 0.05f + 0.8f * lv(Emotion.HAPPY) }),
        Auto("deep_focus", { 0.1f + 0.6f * lv(Emotion.CURIOUS) }),
        Auto("half_lid_bored", { 2f * lv(Emotion.BORED) }),
        Auto("sparkle_eyes", { 0.4f + 0.5f * lv(Emotion.HAPPY) }),
        Auto("star_gaze", { 0.08f + 0.6f * lv(Emotion.CURIOUS) }),
        Auto("scan_pulse", { 0.06f }),
        Auto("glitch_flicker", { 0.04f + 0.4f * lv(Emotion.STRESSED) }),
        Auto("hologram_wobble", { 0.04f }),
        Auto("heartbeat", { lv(Emotion.AFFECTIONATE) }),
        Auto("wink_left", { 0.15f * tr.playful + 0.8f * tr.playful * lv(Emotion.HAPPY) }),
        Auto("wink_right", { 0.15f * tr.playful + 0.8f * tr.playful * lv(Emotion.HAPPY) })
    )

    // ───────────────────────── utilidades ─────────────────────────

    fun isUnlocked(c: Clip): Boolean = memory.bond >= c.rarity.bond

    fun play(id: String, speed: Float = 1f, intensity: Float = 1f): Boolean {
        val c = ClipLibrary.get(id) ?: return false
        if (!isUnlocked(c)) return false
        val started = player.play(c, speed, intensity)
        if (started) onClipPlayed?.invoke(id)
        return started
    }

    private fun later(delay: Float, action: () -> Unit) {
        timers.add(Pair(time + delay, action))
    }

    private fun gauss(): Float {
        val u1 = rng.nextFloat().coerceAtLeast(1e-6f)
        val u2 = rng.nextFloat()
        return sqrt(-2f * ln(u1)) * cos((2.0 * PI * u2).toFloat())
    }

    private fun evolve(
        shy: Float = 0f, curious: Float = 0f, playful: Float = 0f, calm: Float = 0f, rebel: Float = 0f
    ) {
        memory.traits = memory.traits.nudged(shy, curious, playful, calm, rebel)
    }

    private fun interact() {
        sinceInteraction = 0f
        memory.bumpHour(hourOfDay)
        emotions.add(Emotion.BORED, -0.25f)
    }

    private fun lookAt(x: Float, y: Float, ttl: Float) {
        extX = x.coerceIn(-1f, 1f)
        extY = y.coerceIn(-1f, 1f)
        extTtl = ttl
    }

    private fun bondGain(amount: Float, key: String, cooldown: Float) {
        val last = lastGain[key]
        if (last != null && time - last < cooldown) return
        lastGain[key] = time
        memory.bond += amount
        val tier = Rarity.entries.count { memory.bond >= it.bond } - 1
        if (tier > memory.announcedTier) {
            memory.announcedTier = tier
            onCaption?.invoke("Expresiones ${Rarity.entries[tier].label.lowercase()} desbloqueadas")
            later(1.0f) { if (!play("sparkle_eyes")) play("love_pulse") }
        }
    }

    private fun <T> weighted(items: List<T>, weight: (T) -> Float): T? {
        var total = 0f
        val ws = FloatArray(items.size)
        for (i in items.indices) {
            ws[i] = weight(items[i]).coerceAtLeast(0f)
            total += ws[i]
        }
        if (total <= 1e-4f) return null
        var r = rng.nextFloat() * total
        for (i in items.indices) {
            r -= ws[i]
            if (r <= 0f && ws[i] > 0f) return items[i]
        }
        return items.last()
    }

    // ───────────────────────── bucle principal ─────────────────────────

    fun update(dtIn: Float) {
        val dt = dtIn.coerceIn(0.001f, 0.1f)
        time += dt
        sinceInteraction += dt
        if (noisyTtl > 0f) noisyTtl -= dt
        if (quietTtl > 0f) quietTtl -= dt
        if (faceVisible) {
            faceTtl -= dt
            if (faceTtl <= 0f) faceVisible = false
        }
        val noisy = noisyTtl > 0f
        val quiet = quietTtl > 0f

        // Empujes ambientales persistentes
        emotions.traits = memory.traits
        var sl = 0f
        if (night) sl += 0.3f
        if (dark) sl += 0.25f
        if (hot) sl += 0.2f
        var st = 0f
        if (noisy) st += 0.35f
        if (cold) st += 0.2f
        if (phoneWarm) st += 0.15f
        emotions.clearBias()
        emotions.setBias(Emotion.SLEEPY, sl)
        emotions.setBias(Emotion.STRESSED, st)
        if (quiet) emotions.setBias(Emotion.RELAXED, 0.25f)
        if (faceVisible) {
            emotions.setBias(Emotion.AFFECTIONATE, 0.15f + memory.bond / 600f)
            emotions.setBias(Emotion.CURIOUS, 0.2f)
        } else if (peerNear) {
            emotions.setBias(Emotion.CURIOUS, 0.25f)
        }
        emotions.update(dt)

        runTimers()
        tickSleep(dt)
        if (asleep) tickSleepActions(dt) else tickAutonomy(dt)
        tickGaze(dt)

        // Composición final de la pose
        val base = emotions.blendedPose()
        smoothed = Pose.lerp(smoothed, base, 1f - exp(-7f * dt))
        var p = smoothed.combine(player.update(dt))
        if (bright) p = p.copy(open = p.open * 0.82f)
        if (holdEyesShut) p = p.copy(open = p.open * 0.05f)
        if (cold) p = p.copy(shake = p.shake + 0.04f)
        val breath = sin(time * 1.4f)
        p = p.copy(
            sizeY = p.sizeY * (1f + (0.012f + 0.02f * sleepAmt) * breath),
            glow = p.glow * (1f + 0.03f * breath)
        )
        val lookScale = 1f - sleepAmt
        p = p.copy(
            lookX = p.lookX + (gx + tiltX * 0.9f) * lookScale,
            lookY = p.lookY + (gy + tiltY * 0.8f) * lookScale
        )
        if (sleepAmt > 0f) p = p.copy(open = p.open * (1f - 0.97f * sleepAmt))

        frame.pose = p
        frame.sleepAmt = sleepAmt
        frame.emotion = emotions.dominant
        frame.time = time
        memory.lastEmotion = emotions.dominant
    }

    private fun runTimers() {
        if (timers.isEmpty()) return
        val due = timers.filter { it.first <= time }
        if (due.isEmpty()) return
        timers.removeAll(due)
        due.forEach { it.second() }
    }

    // ───────────────────────── sueño ─────────────────────────

    private fun sleepAfterSeconds(): Float {
        var s = 70f
        if (night) s *= 0.45f
        if (dark) s *= 0.6f
        s *= 1f + 0.3f * (memory.traits.calm - 0.5f)
        if (memory.hourShare(hourOfDay) < 1f / 48f) s *= 0.8f
        return s.coerceIn(15f, 150f)
    }

    private fun tickSleep(dt: Float) {
        if (!asleep) {
            if (!faceVisible && !holdEyesShut && !holdPetting && sinceInteraction > sleepAfterSeconds()) {
                fallAsleep()
            }
            sleepAmt = max(0f, sleepAmt - dt / 0.45f)
        } else {
            sleepAmt = min(1f, sleepAmt + dt / 1.6f)
        }
    }

    private fun fallAsleep() {
        asleep = true
        play("fall_asleep")
        emotions.impulse(Emotion.SLEEPY, 1f)
        extTtl = 0f
        tx = 0f; ty = 0f
    }

    private fun wake(byTouch: Boolean = false) {
        if (lockedSleep || !asleep) return
        asleep = false
        player.clear()
        play("wake_up")
        emotions.set(Emotion.SLEEPY, 0.15f)
        if (byTouch && memory.traits.rebel > 0.6f) emotions.impulse(Emotion.ANGRY, 0.45f)
        else emotions.impulse(Emotion.SURPRISED, 0.3f)
        sinceInteraction = 0f
    }

    private fun tickSleepActions(dt: Float) {
        sleepActTimer -= dt
        if (sleepActTimer <= 0f) {
            sleepActTimer = 6f + rng.nextFloat() * 8f
            val id = if (rng.nextFloat() < 0.4f) "dream_flutter" else "snore_pulse"
            play(id)
        }
    }

    // ───────────────────────── autonomía ─────────────────────────

    private fun tickAutonomy(dt: Float) {
        // Parpadeo
        if (!holdEyesShut) {
            blinkTimer -= dt
            if (blinkTimer <= 0f) {
                blink()
                val e = emotions
                val k = 1f + 0.5f * e.level(Emotion.SLEEPY) + 0.3f * e.level(Emotion.RELAXED) -
                    0.5f * e.level(Emotion.STRESSED) - 0.3f * e.level(Emotion.SCARED)
                blinkTimer = ((2.2f + rng.nextFloat() * 3.6f) * k).coerceIn(0.9f, 9f)
            }
        }

        // Acciones espontáneas
        actionTimer -= dt
        if (actionTimer <= 0f) {
            val arousal = max(max(lv(Emotion.STRESSED), lv(Emotion.SCARED)), lv(Emotion.CURIOUS) * 0.6f)
            actionTimer = (1.8f + rng.nextFloat() * 2.4f) * (1.3f - 0.6f * arousal)
            if (!player.busyBig) pickAuto()
        }

        // Cambios de humor espontáneos a lo largo del día
        driftTimer -= dt
        if (driftTimer <= 0f) {
            driftTimer = 12f + rng.nextFloat() * 22f
            drift()
        }

        // El aburrimiento crece si nadie interactúa
        if (sinceInteraction > 15f) emotions.add(Emotion.BORED, 0.015f * dt)
    }

    private fun blink() {
        val e = emotions
        val playful = memory.traits.playful
        val choices = listOf(
            "blink_soft" to 5f,
            "blink_quick" to 3f,
            "blink_slow" to 0.6f + 2.5f * e.level(Emotion.RELAXED) + 2f * e.level(Emotion.AFFECTIONATE),
            "blink_double" to 0.8f,
            "blink_heavy" to 6f * e.level(Emotion.SLEEPY) + 1.5f * e.level(Emotion.BORED),
            "blink_flutter" to 0.5f + 2f * e.level(Emotion.AFFECTIONATE) + 1.5f * e.level(Emotion.STRESSED),
            "wink_left" to 1.0f * playful * e.level(Emotion.HAPPY),
            "wink_right" to 1.0f * playful * e.level(Emotion.HAPPY)
        )
        val pick = weighted(choices) { (id, w) ->
            val clip = ClipLibrary.get(id)
            if (clip == null || !isUnlocked(clip) || id == lastBlink) 0f else w
        }
        val id = pick?.first ?: "blink_soft"
        if (play(id)) lastBlink = id
    }

    private fun pickAuto() {
        val pick = weighted(autos) { a ->
            val clip = ClipLibrary.get(a.id)
            if (clip == null || !isUnlocked(clip)) 0f
            else {
                var w = a.weight()
                if (recent.contains(a.id)) w *= 0.08f
                w
            }
        } ?: return
        if (play(pick.id)) {
            pick.extra?.invoke()
            recent.addLast(pick.id)
            if (recent.size > 6) recent.removeFirst()
        }
    }

    private fun drift() {
        val t = memory.traits
        val opts = ArrayList<Pair<Emotion, Float>>()
        opts.add(Pair(Emotion.CURIOUS, 0.5f + t.curious))
        opts.add(Pair(Emotion.HAPPY, 0.3f + t.playful))
        opts.add(Pair(Emotion.RELAXED, 0.3f + t.calm))
        if (sinceInteraction > 15f) opts.add(Pair(Emotion.BORED, 0.8f))
        if (sinceInteraction > 60f && t.shy > 0.5f) opts.add(Pair(Emotion.SAD, 0.3f))
        if (hourOfDay >= 21 || hourOfDay < 6) opts.add(Pair(Emotion.SLEEPY, 1.2f))
        if (memory.bond > 40f) opts.add(Pair(Emotion.AFFECTIONATE, 0.3f))
        val pick = weighted(opts) { it.second } ?: return
        emotions.impulse(pick.first, 0.3f + rng.nextFloat() * 0.3f)
    }

    // ───────────────────────── mirada ─────────────────────────

    private fun tickGaze(dt: Float) {
        if (extTtl > 0f) extTtl -= dt
        val external = extTtl > 0f

        saccadeTimer -= dt
        if (saccadeTimer <= 0f && !external) pickSaccade()

        val tgtX: Float
        val tgtY: Float
        if (asleep) {
            tgtX = 0f; tgtY = 0.1f
        } else if (external) {
            tgtX = extX; tgtY = extY
        } else {
            tgtX = tx + 0.012f * sin(time * 1.9f)
            tgtY = ty + 0.01f * sin(time * 1.3f + 1f)
        }
        val rate = if (external) 11f else 9f
        val k = 1f - exp(-rate * dt)
        gx += (tgtX - gx) * k
        gy += (tgtY - gy) * k

        val tk = 1f - exp(-6f * dt)
        tiltX += (tiltTx - tiltX) * tk
        tiltY += (tiltTy - tiltY) * tk
    }

    private fun pickSaccade() {
        val t = memory.traits
        val r = 0.28f + 0.4f * lv(Emotion.CURIOUS) + 0.2f * t.curious - 0.18f * t.shy
        tx = (gauss() * r * 0.55f).coerceIn(-0.85f, 0.85f)
        ty = (gauss() * r * 0.35f).coerceIn(-0.6f, 0.6f)
        ty += 0.4f * lv(Emotion.SAD) + 0.2f * lv(Emotion.SLEEPY) + 0.1f * t.shy - 0.15f * lv(Emotion.BORED)
        if (rng.nextFloat() < 0.3f) {
            tx *= 0.2f; ty *= 0.2f
        }
        saccadeTimer = (0.8f + rng.nextFloat() * 2.4f) * (1f + 0.6f * lv(Emotion.RELAXED))
    }

    // ───────────────────────── eventos ─────────────────────────

    fun event(e: PetEvent) {
        when (e) {
            is PetEvent.FingerDown -> {
                wake(true); lookAt(e.x * 0.9f, e.y * 0.8f, 1.2f); sinceInteraction = 0f
            }
            is PetEvent.FingerMove -> lookAt(e.x * 0.9f, e.y * 0.8f, 0.8f)
            PetEvent.FingerUp -> extTtl = min(extTtl, 0.6f)
            is PetEvent.Tap -> onTap(e.onEyes)
            PetEvent.DoubleTap -> {
                wake(true); interact()
                emotions.impulse(Emotion.HAPPY, 0.5f)
                if (!play("joy_bounce")) play("giggle")
                evolve(playful = 0.002f)
                bondGain(0.5f, "double", 5f)
            }
            is PetEvent.LongPressStart -> onLongPressStart(e.onEyes)
            PetEvent.LongPressEnd -> onLongPressEnd()
            is PetEvent.Caress -> onCaress(e.strength)
            is PetEvent.Swipe -> {
                wake(true); interact()
                lookAt(sign(e.dx) * 0.9f, sign(e.dy) * 0.6f, 1.0f)
                emotions.impulse(Emotion.CURIOUS, 0.25f)
                if (e.speed > 2.5f) play("glance_back")
                evolve(playful = 0.001f)
            }

            is PetEvent.Shake -> onShake(e.intensity)
            PetEvent.Dizzy -> {
                wake(); emotions.impulse(Emotion.STRESSED, 0.5f); emotions.impulse(Emotion.SCARED, 0.2f)
                player.clear(); play("dizzy_spin")
                evolve(calm = -0.002f)
            }
            is PetEvent.Spin -> {
                wake()
                emotions.impulse(Emotion.CURIOUS, 0.2f * e.intensity)
                emotions.impulse(Emotion.STRESSED, 0.15f * e.intensity)
            }
            is PetEvent.Tilt -> {
                tiltTx = e.x.coerceIn(-1f, 1f); tiltTy = e.y.coerceIn(-1f, 1f)
            }
            PetEvent.FaceDown -> {
                lockedSleep = false
                if (!asleep) fallAsleep()
                lockedSleep = true
            }
            PetEvent.FaceUp -> {
                lockedSleep = false
                wake()
                emotions.impulse(Emotion.SURPRISED, 0.45f)
                emotions.impulse(Emotion.HAPPY, 0.3f)
                interact()
            }
            PetEvent.OnSurface -> {
                emotions.impulse(Emotion.RELAXED, 0.3f)
                evolve(calm = 0.001f)
            }
            PetEvent.PickedUp -> {
                wake()
                emotions.impulse(Emotion.SURPRISED, 0.3f)
                emotions.impulse(Emotion.CURIOUS, 0.2f)
            }

            is PetEvent.Loud -> onLoud(e.intensity)
            PetEvent.Noisy -> {
                noisyTtl = 25f
                emotions.impulse(Emotion.STRESSED, 0.45f)
                evolve(calm = -0.002f)
            }
            PetEvent.Quiet -> {
                quietTtl = 40f
                emotions.impulse(Emotion.RELAXED, 0.35f)
                emotions.impulse(Emotion.SLEEPY, 0.1f)
                evolve(calm = 0.002f)
            }

            PetEvent.FaceAppeared -> onFaceAppeared()
            is PetEvent.FaceSeen -> {
                faceVisible = true
                faceTtl = 3f
                sinceInteraction = 0f
                lookAt(e.x * 0.9f, e.y * 0.7f, 0.7f)
                if (!asleep) emotions.add(Emotion.AFFECTIONATE, 0.01f + memory.bond / 20000f)
            }
            PetEvent.FaceClose -> {
                wake()
                if (memory.traits.shy > 0.6f) {
                    play("flinch"); emotions.impulse(Emotion.SCARED, 0.25f)
                } else {
                    play("curious_lean"); emotions.impulse(Emotion.CURIOUS, 0.3f)
                }
                emotions.impulse(Emotion.SURPRISED, 0.2f)
            }
            PetEvent.FaceLost -> {
                faceVisible = false
                if (memory.bond > 30f) emotions.impulse(Emotion.SAD, 0.15f)
                emotions.impulse(Emotion.BORED, 0.1f)
                play("look_around")
            }
            is PetEvent.MotionSeen -> {
                if (!asleep || e.level > 0.6f) {
                    lookAt(e.x * 0.9f, e.y * 0.7f, 0.8f)
                    emotions.impulse(Emotion.CURIOUS, 0.12f * e.level)
                    if (e.level > 0.6f) wake()
                }
            }

            is PetEvent.ClimateChanged -> when (e.climate) {
                Climate.COLD -> {
                    cold = true; hot = false
                    emotions.impulse(Emotion.STRESSED, 0.2f)
                    play("shiver_cold")
                }
                Climate.HOT -> {
                    hot = true; cold = false
                    emotions.impulse(Emotion.SLEEPY, 0.25f); emotions.impulse(Emotion.STRESSED, 0.15f)
                    play("hot_pant")
                }
                Climate.COMFORT -> {
                    cold = false; hot = false
                    emotions.impulse(Emotion.RELAXED, 0.2f)
                }
            }
            is PetEvent.LightChanged -> when (e.light) {
                Light.DARK -> {
                    dark = true; bright = false
                    emotions.impulse(Emotion.SLEEPY, 0.35f)
                }
                Light.NORMAL -> {
                    dark = false; bright = false
                }
                Light.BRIGHT -> {
                    bright = true; dark = false
                    emotions.impulse(Emotion.SURPRISED, 0.2f)
                    play("squint_suspicious", intensity = 0.6f)
                }
            }
            PetEvent.PhoneWarm -> {
                phoneWarm = true
                emotions.impulse(Emotion.STRESSED, 0.25f)
            }
            is PetEvent.NightChanged -> {
                night = e.night
                if (e.night) emotions.impulse(Emotion.SLEEPY, 0.4f)
                else {
                    emotions.impulse(Emotion.CURIOUS, 0.3f)
                    later(0.5f) { play("stretch") }
                }
            }

            is PetEvent.PeerNear -> onPeerNear(e)
            PetEvent.PeerGone -> {
                if (peerNear) {
                    peerNear = false
                    if (memory.bond > 20f) emotions.impulse(Emotion.SAD, 0.1f)
                }
            }

            is PetEvent.Resumed -> {
                hourOfDay = e.hour
                lockedSleep = false
                phoneWarm = false
                if (asleep) {
                    asleep = false; play("wake_up")
                }
                sinceInteraction = 0f
                greet(e.awaySeconds, e.hour)
            }
            PetEvent.Praise -> {
                wake(); interact()
                emotions.impulse(Emotion.HAPPY, 0.5f)
                emotions.impulse(Emotion.AFFECTIONATE, 0.65f)
                player.clear()
                play("heart_eyes")
                evolve(shy = -0.001f, calm = 0.001f)
                bondGain(1f, "praise", 10f)
            }
            PetEvent.Scold -> scold()
            is PetEvent.WeatherAlert -> when (e.kind) {
                Climate.HOT -> {
                    emotions.impulse(Emotion.SLEEPY, 0.2f); emotions.impulse(Emotion.STRESSED, 0.15f)
                    player.clear(); play("hot_pant")
                }
                Climate.COLD -> {
                    emotions.impulse(Emotion.STRESSED, 0.25f)
                    player.clear(); play("shiver_cold")
                }
                Climate.COMFORT -> {}
            }
            is PetEvent.PlayClip -> {
                wake()
                val c = ClipLibrary.get(e.id)
                if (c != null && isUnlocked(c)) {
                    player.clear()
                    player.play(c)
                    sinceInteraction = 0f
                }
            }
        }
    }

    private fun onTap(onEyes: Boolean) {
        wake(true)
        interact()
        memory.taps++
        tapTimes.add(time)
        tapTimes.removeAll { time - it > 3f }
        val t = memory.traits
        if (tapTimes.size >= 6) {
            if (t.rebel > 0.5f) {
                emotions.impulse(Emotion.ANGRY, 0.5f); play("angry_twitch")
            } else {
                emotions.impulse(Emotion.STRESSED, 0.5f); play("shake_nervous")
            }
            evolve(rebel = 0.004f, calm = -0.003f)
            tapTimes.clear()
            return
        }
        if (onEyes) {
            play("poke_react")
            emotions.impulse(Emotion.SURPRISED, 0.45f)
            if (t.shy > 0.6f) emotions.impulse(Emotion.SCARED, 0.2f)
            else if (t.rebel > 0.6f) emotions.impulse(Emotion.ANGRY, 0.2f)
        } else {
            play("poke_react", intensity = 0.5f)
            emotions.impulse(Emotion.CURIOUS, 0.3f)
            emotions.impulse(Emotion.HAPPY, 0.15f + 0.2f * t.playful)
        }
        evolve(playful = 0.002f, shy = -0.001f)
        bondGain(0.3f, "tap", 0f)
    }

    private fun onLongPressStart(onEyes: Boolean) {
        wake(true)
        interact()
        val t = memory.traits
        if (onEyes) {
            holdEyesShut = true
            when {
                t.shy > 0.6f -> emotions.impulse(Emotion.SCARED, 0.35f)
                t.rebel > 0.6f -> emotions.impulse(Emotion.ANGRY, 0.4f)
                t.playful > 0.5f -> emotions.impulse(Emotion.HAPPY, 0.3f)
                else -> emotions.impulse(Emotion.SURPRISED, 0.3f)
            }
        } else {
            holdPetting = true
            emotions.impulse(Emotion.AFFECTIONATE, 0.35f)
            emotions.impulse(Emotion.RELAXED, 0.2f)
            play("pet_melt")
            bondGain(1f, "hold", 15f)
        }
    }

    private fun onLongPressEnd() {
        val wasEyes = holdEyesShut
        holdEyesShut = false
        holdPetting = false
        if (wasEyes) {
            val t = memory.traits
            val id = when {
                t.shy > 0.6f -> "flinch"
                t.rebel > 0.6f -> "angry_glare"
                t.playful > 0.5f -> "giggle"
                else -> "surprise_pop"
            }
            play(id)
            emotions.impulse(Emotion.SURPRISED, 0.3f)
        }
    }

    private fun onCaress(strength: Float) {
        wake(true)
        val s = strength.coerceIn(0.2f, 1.5f)
        val k = 1f - 0.4f * memory.traits.rebel
        emotions.impulse(Emotion.AFFECTIONATE, 0.16f * s * k)
        emotions.impulse(Emotion.RELAXED, 0.1f * s)
        emotions.impulse(Emotion.HAPPY, 0.1f * s)
        if (lv(Emotion.SAD) > 0f) emotions.add(Emotion.SAD, -0.06f * s)   // los mimos consuelan
        if (!player.isPlaying("pet_melt")) {
            val r = rng.nextFloat()
            val id = when {
                r < 0.22f && lv(Emotion.AFFECTIONATE) > 0.3f -> "heart_eyes"
                r < 0.4f -> "purr_glow"
                r < 0.52f -> "happy_squeeze"
                else -> "pet_melt"
            }
            if (!play(id)) play("pet_melt")
        }
        if (time - lastPet > 4f) {
            memory.pets++
            memory.bumpHour(hourOfDay)
            evolve(shy = -0.003f, playful = 0.0015f, calm = 0.001f)
        }
        lastPet = time
        sinceInteraction = 0f
        bondGain(2f, "pet", 20f)
        if (!player.busyBig) play(listOf("poke_react", "happy_squeeze", "sparkle_eyes", "giggle", "wink_left", "wink_right", "curious_tilt")[rng.nextInt(7)])
        if (memory.bond > 15f && lv(Emotion.AFFECTIONATE) > 0.5f && rng.nextFloat() < 0.03f) play("heart_eyes")
    }

    private fun onShake(i: Float) {
        wake(true)
        interact()
        memory.shakes++
        val t = memory.traits
        emotions.impulse(Emotion.SCARED, i * (0.3f + 0.5f * t.shy) * 0.8f)
        emotions.impulse(Emotion.ANGRY, i * (0.1f + 0.6f * t.rebel) * 0.5f)
        if (t.playful > 0.5f) emotions.impulse(Emotion.HAPPY, i * (0.1f + 0.5f * t.playful) * 0.5f)
        emotions.impulse(Emotion.STRESSED, i * 0.3f)
        play(if (i > 0.6f) "startle_jump" else "shake_nervous", intensity = i.coerceIn(0.4f, 1f))
        evolve(rebel = 0.001f * i, calm = -0.001f * i)
    }

    private val loudTimes = ArrayList<Float>()

    /** Gritos o trato feo: ojos tristes con lágrimas (y un poco de enojo si es rebelde). */
    private var lastScold = -999f

    private fun scold() {
        wake(); interact()
        lastScold = time
        emotions.impulse(Emotion.SAD, 0.55f)
        emotions.impulse(Emotion.STRESSED, 0.2f)
        if (memory.traits.rebel > 0.6f) emotions.impulse(Emotion.ANGRY, 0.3f)
        player.clear()
        play("teary_eyes")
        evolve(shy = 0.002f, calm = -0.001f)
    }

    private fun onLoud(i: Float) {
        loudTimes.add(time)
        loudTimes.removeAll { time - it > 20f }
        // Hablar fuerte no es regañar: hacen falta muchos ruidos seguidos, y no más de un llanto por minuto.
        if (loudTimes.size >= 5 && time - lastScold > 60f) {
            loudTimes.clear()
            scold()
            return
        }
        wake()
        interact()
        memory.loud++
        val t = memory.traits
        emotions.impulse(Emotion.SCARED, i * (0.3f + 0.6f * t.shy))
        emotions.impulse(Emotion.STRESSED, i * 0.3f)
        emotions.impulse(Emotion.ANGRY, i * 0.3f * t.rebel)
        play(if (t.shy > 0.5f) "startle_jump" else "flinch", intensity = i.coerceIn(0.5f, 1f))
        evolve(shy = 0.0015f * i)
    }

    private fun onFaceAppeared() {
        wake()
        interact()
        memory.faces++
        val t = memory.traits
        bondGain(3f, "face", 60f)
        if (t.shy > 0.6f) {
            emotions.impulse(Emotion.SCARED, 0.3f)
            emotions.impulse(Emotion.CURIOUS, 0.4f)
            play("shy_look_away")
        } else {
            emotions.impulse(Emotion.SURPRISED, 0.4f)
        }
        emotions.impulse(Emotion.HAPPY, 0.3f + 0.3f * t.playful)
        emotions.impulse(Emotion.AFFECTIONATE, 0.15f + memory.bond * 0.001f)
        later(0.9f) { play("look_at_user_delight") }
        evolve(curious = 0.002f, shy = -0.001f)
    }

    private fun onPeerNear(e: PetEvent.PeerNear) {
        val first = !peerNear
        peerNear = true
        if (!first) return
        wake()
        interact()
        memory.peers++
        bondGain(5f, "peer", 120f)
        val t = memory.traits
        emotions.impulse(Emotion.CURIOUS, 0.5f)
        emotions.impulse(Emotion.SURPRISED, 0.3f)
        e.emotion?.let { emotions.impulse(it, 0.2f) }
        when {
            t.shy > 0.6f -> play("peer_shy")
            t.playful > 0.4f -> play("peer_wave")
            else -> play("peer_mirror")
        }
        lookAt(if (rng.nextBoolean()) 0.8f else -0.8f, -0.1f, 2f)
    }

    private fun greet(awaySeconds: Long, hour: Int) {
        val t = memory.traits
        val day = 24L * 3600L
        when {
            awaySeconds > day -> {
                emotions.impulse(Emotion.SAD, 0.4f)
                later(2.5f) {
                    emotions.impulse(Emotion.HAPPY, 0.6f)
                    emotions.impulse(Emotion.AFFECTIONATE, 0.4f)
                    play("look_at_user_delight")
                }
            }
            awaySeconds > 2L * 3600L -> {
                emotions.impulse(Emotion.HAPPY, 0.5f)
                emotions.impulse(Emotion.AFFECTIONATE, 0.3f)
                play("look_at_user_delight")
            }
            else -> emotions.impulse(Emotion.CURIOUS, 0.2f)
        }
        if (t.shy > 0.7f) emotions.impulse(Emotion.SCARED, 0.15f)
        if (hour in 5..10 && awaySeconds > 3L * 3600L) {
            later(1.5f) { play("stretch") }
            later(3.5f) { play("yawn") }
        }
    }

    /** Hay una cara delante de la cámara ahora mismo. */
    val isFaceVisible: Boolean get() = faceVisible
}
