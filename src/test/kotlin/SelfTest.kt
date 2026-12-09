import app.lumen.creature.*
import app.lumen.LumenApp
import app.lumen.data.Lock
import app.lumen.data.Settings
import app.lumen.net.Weather
import java.time.LocalDate
import app.lumen.data.Store
import app.lumen.net.PeerLink
import app.lumen.sensors.AudioAnalyzer
import app.lumen.sensors.PresenceAnalyzer
import java.io.File
import kotlin.random.Random
import kotlin.system.exitProcess

/**
 * Pruebas sin dependencias externas (no hace falta JUnit). Ejecutar:
 *   gradlew selfTest
 */
private var failures = 0
private var passed = 0

private fun check(name: String, ok: Boolean, detail: String = "") {
    if (ok) { passed++; println("  ok    $name") }
    else { failures++; println("  FALLO $name $detail") }
}

private fun newBrain(a: Archetype = Archetype.CURIOUS, seed: Int = 1, bond: Float = 0f): Brain {
    val m = Memory()
    m.resetPersonality(a)
    m.bond = bond
    return Brain(m, Random(seed))
}

private fun run(b: Brain, seconds: Float) {
    var t = 0f
    while (t < seconds) { b.update(1f / 60f); t += 1f / 60f }
}

fun main() {
    println("— Animaciones")
    val clips = ClipLibrary.all
    check("hay al menos 50 animaciones (hay ${clips.size})", clips.size >= 50)
    check("ids únicos", clips.map { it.id }.toSet().size == clips.size)
    check("todas empiezan y terminan en pose neutra", clips.all {
        it.sample(0f) == Pose.NEUTRAL && it.sample(1f) == Pose.NEUTRAL
    })
    check("duraciones válidas", clips.all { it.duration in 0.1f..5f })
    check("todos los tipos están representados", Kind.entries.all { k -> clips.any { it.kind == k } })
    check("hay animaciones de las 4 rarezas", Rarity.entries.all { r -> clips.any { it.rarity == r } })

    println("— Emociones")
    val e = EmotionEngine()
    e.impulse(Emotion.SCARED, 0.9f)
    e.update(1f / 60f)
    check("el susto domina", e.dominant == Emotion.SCARED)
    check("el susto inhibe la felicidad", e.level(Emotion.HAPPY) < 0.2f)
    repeat(60 * 30) { e.update(1f / 60f) }
    check("el susto se pasa con el tiempo", e.level(Emotion.SCARED) < 0.15f, "nivel=${e.level(Emotion.SCARED)}")
    val shy = EmotionEngine().also { it.traits = Traits(shy = 1f) }
    val bold = EmotionEngine().also { it.traits = Traits(shy = 0f) }
    shy.impulse(Emotion.SCARED, 0.4f); bold.impulse(Emotion.SCARED, 0.4f)
    check("la tímida se asusta más que la atrevida", shy.level(Emotion.SCARED) > bold.level(Emotion.SCARED))
    check("cada emoción tiene una pose distinta",
        Emotion.entries.map { EmotionEngine.poseFor(it) }.toSet().size == Emotion.entries.size)

    println("— Comportamiento autónomo")
    val counts = HashMap<String, Int>()
    val b = newBrain()
    b.onClipPlayed = { counts.merge(it, 1, Int::plus) }
    var openSum = 0f; var awake = 0
    repeat(60 * 120) {
        b.update(1f / 60f)
        if (!b.asleep) { openSum += b.frame.pose.open; awake++ }
    }
    check("actúa sola: ≥ 12 animaciones distintas en 2 min (${counts.size})", counts.size >= 12)
    check("parpadea", counts.keys.any { it.startsWith("blink") })
    check("mira a los lados", counts.keys.any { it.startsWith("look") || it.startsWith("scan") || it == "glance_back" })
    val top = counts.maxOf { it.value }
    val totalPlays = counts.values.sum()
    check("ninguna animación acapara más del 40 % (máx ${100 * top / totalPlays} %)", top * 100 / totalPlays <= 40)
    check("ojos abiertos la mayor parte del tiempo", awake == 0 || openSum / awake > 0.7f, "media=${openSum / awake}")

    println("— Sueño y despertar")
    val s = newBrain(seed = 3)
    s.event(PetEvent.NightChanged(true))
    run(s, 200f)
    check("se duerme tras mucho rato sin interacción", s.asleep)
    run(s, 4f)
    check("con los ojos casi cerrados durmiendo", s.frame.pose.open < 0.15f, "open=${s.frame.pose.open}")
    s.event(PetEvent.Tap(true))
    check("el toque la despierta", !s.asleep)
    val f = newBrain(seed = 4)
    f.event(PetEvent.FaceDown); run(f, 3f)
    check("boca abajo: duerme", f.asleep)
    f.event(PetEvent.Tap(false)); check("bloqueada mientras está boca abajo", f.asleep)
    f.event(PetEvent.FaceUp); check("boca arriba: despierta", !f.asleep)

    println("— Reacciones a eventos")
    val sh = newBrain(Archetype.SHY, 5); sh.event(PetEvent.Shake(1f)); run(sh, 0.3f)
    check("sacudida: se asusta/estresa", sh.emotions.level(Emotion.SCARED) + sh.emotions.level(Emotion.STRESSED) > 0.3f)
    val ld = newBrain(Archetype.SHY, 6); ld.event(PetEvent.Loud(1f))
    check("ruido fuerte: se asusta", ld.emotions.level(Emotion.SCARED) > 0.3f)
    val nz = newBrain(seed = 7); nz.event(PetEvent.Noisy); run(nz, 5f)
    check("ambiente ruidoso: estrés sostenido", nz.emotions.level(Emotion.STRESSED) > 0.25f)
    val qt = newBrain(Archetype.CALM, 8); qt.event(PetEvent.Quiet); run(qt, 5f)
    check("silencio: se relaja", qt.emotions.level(Emotion.RELAXED) > 0.4f)
    val fc = newBrain(Archetype.PLAYFUL, 9); fc.event(PetEvent.FaceAppeared); run(fc, 2f)
    check("te ve: se alegra", fc.emotions.level(Emotion.HAPPY) > 0.2f)
    val dz = newBrain(seed = 10); dz.event(PetEvent.Dizzy)
    check("mareo: reproduce la animación", dz.player.isPlaying("dizzy_spin"))
    val lk = newBrain(seed = 11); lk.event(PetEvent.FingerMove(0.9f, 0f)); run(lk, 0.6f)
    check("mira hacia el cursor", lk.frame.pose.lookX > 0.4f, "lookX=${lk.frame.pose.lookX}")
    val lp = newBrain(seed = 12); lp.event(PetEvent.LongPressStart(true)); run(lp, 0.5f)
    check("mantener sobre los ojos: se cierran", lp.frame.pose.open < 0.15f, "open=${lp.frame.pose.open}")
    lp.event(PetEvent.LongPressEnd); run(lp, 1f)
    check("al soltar, se abren de nuevo", lp.frame.pose.open > 0.4f)
    val cold = newBrain(seed = 13); cold.event(PetEvent.ClimateChanged(Climate.COLD)); run(cold, 1f)
    check("frío: tiembla", cold.frame.pose.shake > 0.01f || cold.player.isPlaying("shiver_cold"))

    println("— Personalidad y memoria")
    val p = newBrain(Archetype.SHY, 14)
    val before = p.memory.traits.shy
    repeat(120) { p.event(PetEvent.Caress(1f)); run(p, 4.2f) }
    check("acariciar mucho reduce la timidez (${before} → ${p.memory.traits.shy})", p.memory.traits.shy < before - 0.1f)
    check("el vínculo aumenta", p.memory.bond > 5f)
    val r = newBrain(Archetype.CALM, 15)
    repeat(30) { r.event(PetEvent.Tap(true)); r.event(PetEvent.Tap(true)); run(r, 0.2f) }
    check("molestarla la vuelve más rebelde", r.memory.traits.rebel > Archetype.CALM.traits.rebel)
    val lockedBrain = newBrain(bond = 0f)
    check("las animaciones raras están bloqueadas al inicio", !lockedBrain.isUnlocked(ClipLibrary.get("heartbeat")!!))
    check("... y se desbloquean con vínculo", newBrain(bond = 250f).isUnlocked(ClipLibrary.get("heartbeat")!!))
    check("los 5 arquetipos son distintos", Archetype.entries.map { it.traits }.toSet().size == 5)

    println("— Persistencia")
    val file = File.createTempFile("lumen-test", ".properties")
    file.delete()
    val store = Store(file)
    val mem = Memory(); mem.resetPersonality(Archetype.REBEL); mem.bond = 42.5f; mem.taps = 7; mem.peers = 3
    mem.bumpHour(10); mem.bumpHour(10); mem.lastSeen = 12345L
    val st = Settings(); st.eyeColor = "coral"; st.soundSens = 1.5f; st.micOn = true; st.nightMode = "ALWAYS"
    store.save(mem, st)
    val m2 = Memory(); val s2 = Settings()
    check("carga lo guardado", store.load(m2, s2))
    check("rasgos", m2.traits == mem.traits && m2.archetype == "REBEL")
    check("vínculo y contadores", m2.bond == 42.5f && m2.taps == 7 && m2.peers == 3 && m2.lastSeen == 12345L)
    check("horas", m2.hours[10] == 2)
    check("ajustes", s2.eyeColor == "coral" && s2.soundSens == 1.5f && s2.micOn && s2.nightMode == "ALWAYS")
    file.writeText("basura sin formato \u0000 ñ")
    check("archivo corrupto no rompe", runCatching { Store(file).load(Memory(), Settings()) }.isSuccess)
    file.delete()

    println("— Micrófono (analizador)")
    val aEvents = ArrayList<PetEvent>()
    val audio = AudioAnalyzer(1f) { aEvents.add(it) }
    var t = 0f
    repeat(100) { audio.onLevel(-50f, t, 0.125f); t += 0.125f }
    check("ambiente estable no genera ruido", aEvents.none { it is PetEvent.Loud || it is PetEvent.Noisy })
    audio.onLevel(-10f, t, 0.125f); t += 0.125f
    check("golpe de sonido → Loud", aEvents.any { it is PetEvent.Loud })
    aEvents.clear()
    val audio2 = AudioAnalyzer(1f) { aEvents.add(it) }
    repeat(120) { audio2.onLevel(-18f, t, 0.125f); t += 0.125f }
    check("ruido sostenido → Noisy", aEvents.any { it is PetEvent.Noisy })
    aEvents.clear()
    val audio3 = AudioAnalyzer(1f) { aEvents.add(it) }
    repeat(120) { audio3.onLevel(-70f, t, 0.125f); t += 0.125f }
    check("silencio sostenido → Quiet", aEvents.any { it is PetEvent.Quiet })
    val buf = ShortArray(2000) { (if (it % 2 == 0) 20000 else -20000).toShort() }
    val a4 = AudioAnalyzer(1f) { }
    a4.onSamples(buf, buf.size, 1f, 0.1f)
    check("onSamples calcula nivel en dB", a4.currentDb > -60f)

    println("— Cámara (analizador de presencia)")
    val pe = ArrayList<PetEvent>()
    val pa = PresenceAnalyzer(1f) { pe.add(it) }
    val W = PresenceAnalyzer.W; val H = PresenceAnalyzer.H
    val wall = IntArray(W * H) { 0x203040 }
    val skin = 0xE0AC8C
    fun withFace(cx: Int, size: Int): IntArray {
        val px = wall.copyOf()
        for (y in H / 2 - size until H / 2 + size) for (x in cx - size until cx + size) if (x in 0 until W && y in 0 until H) px[y * W + x] = skin
        return px
    }
    repeat(5) { pa.onPixels(wall, it * 0.2f) }
    check("pared vacía: nadie", pe.none { it is PetEvent.FaceAppeared })
    repeat(5) { pa.onPixels(withFace(W / 2, 5), 1f + it * 0.2f) }
    check("aparece una persona → FaceAppeared", pe.any { it is PetEvent.FaceAppeared })
    check("la sigue con la mirada (FaceSeen)", pe.any { it is PetEvent.FaceSeen })
    repeat(5) { pa.onPixels(withFace(W / 2, 11), 2f + it * 0.2f) }
    check("muy cerca → FaceClose", pe.any { it is PetEvent.FaceClose })
    repeat(12) { pa.onPixels(wall, 3f + it * 0.2f) }
    check("se va → FaceLost", pe.any { it is PetEvent.FaceLost })
    val pe2 = ArrayList<PetEvent>()
    val pb = PresenceAnalyzer(1f) { pe2.add(it) }
    val bright = IntArray(W * H) { 0x203040 }
    pb.onPixels(bright, 0f)
    val moved = bright.copyOf(); for (y in 5 until 15) for (x in 5 until 15) moved[y * W + x] = 0xFFFFFF
    pb.onPixels(moved, 0.5f)
    check("movimiento sin piel → MotionSeen", pe2.any { it is PetEvent.MotionSeen })

    println("— Otras criaturas (red local)")
    val port = 47000 + Random.nextInt(900)
    val seenA = ArrayList<Peer2>(); val seenB = ArrayList<Peer2>()
    val a = PeerLink(port, "AAAA1111", "127.255.255.255", { seenA.add(Peer2(it.id, it.emotion)) }, { })
    val bLink = PeerLink(port, "BBBB2222", "127.255.255.255", { seenB.add(Peer2(it.id, it.emotion)) }, { })
    a.emotion = Emotion.HAPPY; bLink.emotion = Emotion.SLEEPY
    val okA = a.start(); val okB = bLink.start()
    check("abren el puerto", okA && okB, "A=${a.lastError} B=${bLink.lastError}")
    var waited = 0
    while ((seenA.isEmpty() || seenB.isEmpty()) && waited < 80) { Thread.sleep(100); waited++ }
    check("A detecta a B con su emoción", seenA.any { it.id == "BBBB2222" && it.emotion == Emotion.SLEEPY }, "visto=$seenA")
    check("B detecta a A con su emoción", seenB.any { it.id == "AAAA1111" && it.emotion == Emotion.HAPPY }, "visto=$seenB")
    check("no se detecta a sí misma", seenA.none { it.id == "AAAA1111" })
    val peersBefore = a.peerCount()
    a.handle("BASURA"); a.handle("LUMEN1|x|99|abc"); a.handle("LUMEN1|CCCC3333|99|0"); a.handle("LUMEN1|CCCC3333|2|9999")
    a.handle("LUMEN1|" + "Z".repeat(500) + "|2|0"); a.handle("OTRO|CCCC3333|2|0")
    check("ignora paquetes malformados", a.peerCount() == peersBefore)
    a.handle("LUMEN1|CCCC3333|2|1")
    check("acepta un paquete válido", a.peerCount() == peersBefore + 1)
    a.stop(); bLink.stop()

    println("— Dibujo")
    System.setProperty("java.awt.headless", "true")
    val img = java.awt.image.BufferedImage(480, 300, java.awt.image.BufferedImage.TYPE_INT_ARGB)
    val g = img.createGraphics()
    val rr = EyeRenderer()
    var drawOk = true
    try {
        for (clip in clips) for (st2 in EyeStyle.entries) for (k in listOf(0f, 0.25f, 0.5f, 0.75f, 1f)) {
            rr.draw(g, 480f, 300f, EmotionEngine.poseFor(Emotion.HAPPY).combine(clip.sample(k)), k, st2, Appearances.colors[(k * 4).toInt()], sleepAmt = k)
        }
    } catch (ex: Throwable) { drawOk = false; println(ex) }
    check("todas las animaciones × estilos se dibujan sin error", drawOk)
    rr.draw(g, 480f, 300f, Pose(), 0f, EyeStyle.SOFT, Appearances.colorById("cyan"))
    val centerLit = (0 until 480).any { x -> (img.getRGB(x, 140) and 0xFFFFFF) != 0 }
    check("los ojos iluminan píxeles", centerLit)
    g.dispose()

    println("— Contraseña de apariencia")
    val ls = Settings()
    check("al inicio no hay contraseña", !Lock.isSet(ls))
    check("rechaza contraseñas cortas", runCatching { Lock.setPassword(ls, "ab".toCharArray()) }.isFailure)
    Lock.setPassword(ls, "clave-de-prueba".toCharArray())
    check("queda establecida", Lock.isSet(ls))
    check("acepta la correcta", Lock.verify(ls, "clave-de-prueba".toCharArray()))
    check("rechaza la incorrecta", !Lock.verify(ls, "otra-clave".toCharArray()))
    check("rechaza vacía", !Lock.verify(ls, CharArray(0)))
    check("no guarda la contraseña en claro", !ls.lockHash.contains("clave") && !ls.lockSalt.contains("clave"))
    val ls2 = Settings(); Lock.setPassword(ls2, "clave-de-prueba".toCharArray())
    check("misma contraseña, distinta sal → distinto hash", ls.lockHash != ls2.lockHash)
    val lf = File.createTempFile("lumen-lock", ".properties"); lf.delete()
    Store(lf).save(Memory(), ls)
    val ls3 = Settings(); Store(lf).load(Memory(), ls3)
    check("la contraseña sobrevive al guardar y cargar", Lock.verify(ls3, "clave-de-prueba".toCharArray()))
    check("el archivo no contiene la contraseña", !lf.readText().contains("clave-de-prueba"))
    lf.delete()
    Lock.clear(ls)
    check("borrar el bloqueo funciona", !Lock.isSet(ls))

    println("— Ojos aleatorios")
    val looks = HashSet<String>()
    for (seed in 1..40) {
        val tmp = File.createTempFile("lumen-rnd", ".properties"); tmp.delete()
        val a = LumenApp(Store(tmp), Random(seed))
        looks.add(a.settings.eyeColor + "/" + a.settings.eyeStyle)
        check("color elegido está desbloqueado (seed $seed)", a.settings.color().unlocked(a.memory.bond, a.memory.peers)).takeIf { false }
        if (!a.settings.color().unlocked(a.memory.bond, a.memory.peers)) check("color desbloqueado", false, a.settings.eyeColor)
        a.shutdown(); tmp.delete()
    }
    check("salen combinaciones distintas (${looks.size})", looks.size >= 6)
    val fixed = File.createTempFile("lumen-fix", ".properties"); fixed.delete()
    val fs = Settings(); fs.eyeRandom = false; fs.eyeColor = "amber"; fs.eyeStyle = "RING"
    Store(fixed).save(Memory(), fs)
    val fa = LumenApp(Store(fixed), Random(1))
    check("con aleatorio apagado se respeta lo elegido", fa.settings.eyeColor == "amber" && fa.settings.eyeStyle == "RING")
    fa.shutdown(); fixed.delete()

    println("— Clima")
    val sample = """{"latitude":4.5,"longitude":-75.7,"current_units":{"time":"iso8601","temperature_2m":"°C"},"current":{"time":"2026-12-07T12:00","interval":900,"temperature_2m":29.4}}"""
    check("lee la temperatura", Weather.parseTemperature(sample) == 29.4f)
    check("temperatura negativa", Weather.parseTemperature("""{"current":{"temperature_2m":-3.5}}""") == -3.5f)
    check("sin datos → null", Weather.parseTemperature("""{"error":true}""") == null)
    val geo = """{"results":[{"id":3689452,"name":"Armenia","latitude":4.53389,"longitude":-75.68111,"country":"Colombia","admin1":"Quindío"},{"id":1,"name":"Armenia","latitude":40.0,"longitude":45.0,"country":"Armenia"}]}"""
    val places = Weather.parsePlaces(geo)
    check("lee las ciudades", places.size == 2 && places[0].label() == "Armenia, Quindío, Colombia" && places[0].lat == 4.53389)
    val ws = Settings()
    val d1 = LocalDate.of(2026, 12, 7)
    check("28 °C: avisa calor", Weather.decide(ws, 28f, d1) == Climate.HOT)
    check("sigue el calor el mismo día: NO repite", Weather.decide(ws, 30f, d1) == null)
    check("al día siguiente vuelve a avisar", Weather.decide(ws, 29f, d1.plusDays(1)) == Climate.HOT)
    check("27 °C exactos no es calor", Weather.decide(Settings(), 27f, d1) == null)
    check("19 °C: avisa frío", Weather.decide(Settings(), 19f, d1) == Climate.COLD)
    check("20 °C exactos no es frío", Weather.decide(Settings(), 20f, d1) == null)
    check("24 °C: nada", Weather.decide(Settings(), 24f, d1) == null)
    val hb = newBrain(seed = 20); hb.event(PetEvent.WeatherAlert(Climate.HOT, 30f))
    val coldClip = app.lumen.creature.ClipLibrary.all.first { it.id == "shiver_cold" }
    val hotClip = app.lumen.creature.ClipLibrary.all.first { it.id == "hot_pant" }
    check("frío y calor se ven distintos (temp ${coldClip.sample(0.5f).temp} / ${hotClip.sample(0.5f).temp})", coldClip.sample(0.5f).temp < -0.8f && hotClip.sample(0.5f).temp > 0.8f)
    check("frío: temblor fuerte; calor: sin temblor", coldClip.sample(0.5f).shake > 0.4f && hotClip.sample(0.5f).shake < 0.1f)
    check("calor: ojos pesados mirando abajo; frío: no", hotClip.sample(0.5f).lookY > 0.3f && coldClip.sample(0.5f).lookY < 0.1f)
    check("calor: la criatura reacciona una vez", hb.player.isPlaying("hot_pant"))
    var maxSweat = 0f; var maxTearHot = 0f
    for (i in 0 until 300) { hb.update(0.016f); maxSweat = maxOf(maxSweat, hb.frame.pose.sweat); maxTearHot = maxOf(maxTearHot, hb.frame.pose.tear) }
    check("calor: aparecen gotas de sudor (sweat=$maxSweat) y no llora", maxSweat > 0.5f && maxTearHot < 0.05f)
    run(hb, 4f)
    check("... y luego no queda 'con calor' para siempre", !hb.player.isPlaying("hot_pant") && hb.emotions.dominant != Emotion.SCARED)
    val cb = newBrain(seed = 21); cb.event(PetEvent.WeatherAlert(Climate.COLD, 15f))
    check("frío: tiembla", cb.player.isPlaying("shiver_cold"))
    var maxTearCold = 0f
    for (i in 0 until 400) { cb.update(0.016f); maxTearCold = maxOf(maxTearCold, cb.frame.pose.tear) }
    check("frío: NO llora ni se entristece (tear=$maxTearCold, sad=${cb.emotions.level(Emotion.SAD)})", maxTearCold < 0.05f && cb.emotions.level(Emotion.SAD) < 0.1f)
    val cb2 = newBrain(seed = 31); cb2.event(PetEvent.ClimateChanged(Climate.COLD))
    var maxTearCold2 = 0f
    for (i in 0 until 2000) { cb2.update(0.016f); maxTearCold2 = maxOf(maxTearCold2, cb2.frame.pose.tear) }
    check("frío sostenido 30 s: sigue sin llorar", maxTearCold2 < 0.05f)
    val hh = newBrain(seed = 32); hh.event(PetEvent.ClimateChanged(Climate.HOT))
    var sweatSeen = 0f
    for (i in 0 until 2000) { hh.update(0.016f); sweatSeen = maxOf(sweatSeen, hh.frame.pose.sweat) }
    check("calor sostenido: se ve el sudor", sweatSeen > 0.5f)

    println("— Corazones y tristeza")
    val praiseBrain = newBrain(seed = 22); praiseBrain.event(PetEvent.Praise); run(praiseBrain, 1f)
    check("palabra amable: ojos de corazón", praiseBrain.player.isPlaying("heart_eyes") && praiseBrain.frame.pose.heart > 0.5f, "heart=${praiseBrain.frame.pose.heart}")
    check("... y se pone cariñosa", praiseBrain.emotions.level(Emotion.AFFECTIONATE) > 0.3f)
    val sc = newBrain(seed = 23); sc.event(PetEvent.Scold); run(sc, 1f)
    check("trato feo: ojos llorosos", sc.player.isPlaying("teary_eyes"))
    check("... y se entristece", sc.emotions.level(Emotion.SAD) > 0.3f)
    val yl = newBrain(Archetype.CALM, 24)
    for (i in 0 until 3) { yl.event(PetEvent.Loud(0.9f)); run(yl, 1f) }
    check("tres ruidos fuertes aún no son gritos (hablar fuerte no hace llorar)", !yl.player.isPlaying("teary_eyes"))
    yl.event(PetEvent.Loud(0.9f)); run(yl, 1f)
    yl.event(PetEvent.Loud(0.9f)); run(yl, 0.5f)
    check("gritos muy repetidos → ojos llorosos", yl.player.isPlaying("teary_eyes"))
    for (i in 0 until 6) { yl.event(PetEvent.Loud(0.9f)); run(yl, 1f) }
    run(yl, 1f)
    check("tras llorar, no vuelve a llorar enseguida (máx. 1/min)", yl.emotions.level(Emotion.SAD) < 0.5f)
    val caressB = newBrain(seed = 33); caressB.event(PetEvent.Scold); run(caressB, 1f)
    val sadBefore = caressB.emotions.level(Emotion.SAD)
    for (i in 0 until 6) { caressB.event(PetEvent.Caress(1f)); run(caressB, 0.5f) }
    check("los mimos consuelan (SAD ${sadBefore} → ${caressB.emotions.level(Emotion.SAD)})", caressB.emotions.level(Emotion.SAD) < sadBefore - 0.1f && caressB.emotions.level(Emotion.AFFECTIONATE) > 0.3f)
    val lively = newBrain(Archetype.PLAYFUL, 34); val seen = HashSet<String>()
    for (i in 0 until 6000) { lively.update(0.016f); lively.player.currentIds().forEach { seen.add(it) } }
    check("en 100 s usa muchas animaciones distintas (${seen.size})", seen.size >= 14, seen.joinToString())
    check("hay 71 animaciones o más (hay ${ClipLibrary.all.size})", ClipLibrary.all.size >= 71)

    println("— Estrella")
    val starBody = StarBody()
    val sImg = java.awt.image.BufferedImage(420, 400, java.awt.image.BufferedImage.TYPE_INT_ARGB)
    val sg = sImg.createGraphics()
    var starOk = true
    try {
        for (clip in ClipLibrary.all) for (k in listOf(0f, 0.3f, 0.6f, 1f))
            starBody.draw(sg, 420f, 400f, EmotionEngine.poseFor(Emotion.HAPPY).combine(clip.sample(k)), k, EyeStyle.entries[(k * 3).toInt()], Appearances.colors[(k * 9).toInt()], sleepAmt = k)
    } catch (ex: Throwable) { starOk = false; println(ex) }
    check("la estrella se dibuja con todas las animaciones", starOk)
    val lay = starBody.layout(960f, 600f)
    check("la pantalla cabe dentro de la ventana", lay.screenX > 0f && lay.screenY > 0f && lay.screenX + lay.screenSize < 960f && lay.screenY + lay.screenSize < 600f)
    val fitOk = listOf(380f to 240f, 960f to 600f, 300f to 900f, 1920f to 1080f, 500f to 500f).all { (w, h) ->
        val im = java.awt.image.BufferedImage(w.toInt(), h.toInt(), java.awt.image.BufferedImage.TYPE_INT_ARGB)
        val gg = im.createGraphics()
        StarBody().draw(gg, w, h, Pose(), 0f, EyeStyle.SOFT, Appearances.colorById("cyan"))
        gg.dispose()
        val iw = im.width; val ih = im.height
        val touchesSide = (0 until ih).any { y -> (im.getRGB(0, y) ushr 24) > 40 || (im.getRGB(iw - 1, y) ushr 24) > 40 }
        val touchesTop = (0 until iw).any { x -> (im.getRGB(x, 0) ushr 24) > 40 }
        !touchesSide && !touchesTop
    }
    check("la estrella cabe sin cortarse en cualquier tamaño de ventana", fitOk)
    sg.dispose()


    println()
    println("Resultado: $passed correctas, $failures fallidas")
    if (failures > 0) exitProcess(1)
}

private data class Peer2(val id: String, val emotion: Emotion?)
