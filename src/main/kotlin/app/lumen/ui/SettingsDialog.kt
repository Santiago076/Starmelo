package app.lumen.ui

import app.lumen.LumenApp
import app.lumen.creature.Appearances
import app.lumen.creature.Archetype
import app.lumen.creature.ClipLibrary
import app.lumen.creature.BodyMode
import app.lumen.creature.Climate
import app.lumen.creature.EyeStyle
import app.lumen.data.Lock
import app.lumen.net.Place
import app.lumen.net.Weather
import app.lumen.creature.PetEvent
import app.lumen.data.NightMode
import java.awt.BorderLayout
import java.awt.Dimension
import java.awt.FlowLayout
import java.awt.Frame
import java.awt.GridBagConstraints
import java.awt.GridBagLayout
import java.awt.Insets
import javax.swing.BorderFactory
import javax.swing.DefaultListModel
import javax.swing.JButton
import javax.swing.JCheckBox
import javax.swing.JComboBox
import javax.swing.JDialog
import javax.swing.JLabel
import javax.swing.JList
import javax.swing.JOptionPane
import javax.swing.JPanel
import javax.swing.JPasswordField
import javax.swing.JSpinner
import javax.swing.JTextField
import javax.swing.SpinnerNumberModel
import javax.swing.SwingUtilities
import javax.swing.JProgressBar
import javax.swing.JScrollPane
import javax.swing.JSlider
import javax.swing.JTabbedPane
import javax.swing.JTextArea
import javax.swing.SwingConstants

/** Ajustes: apariencia, personalidad, sensores, ventana y galería de animaciones. */
class SettingsDialog(owner: Frame?, private val app: LumenApp, private val onChanged: () -> Unit) :
    JDialog(owner, "Lumen · Ajustes", false) {

    private val s = app.settings
    private var loading = true

    // Estado del bloqueo: dura solo mientras este diálogo está abierto.
    private var unlocked = false
    private var failedAttempts = 0
    private var lockedUntil = 0L

    private var rebuildHook: () -> Unit = {}

    private fun changed() {
        if (loading) return
        app.applySettings()
        app.saveNow()
        onChanged()
    }

    init {
        defaultCloseOperation = DISPOSE_ON_CLOSE
        val tabs = JTabbedPane()
        tabs.addTab("Apariencia", appearanceTab())
        tabs.addTab("Personalidad", personalityTab())
        tabs.addTab("Sensores", sensorsTab())
        tabs.addTab("Clima", weatherTab())
        tabs.addTab("Ventana", windowTab())
        tabs.addTab("Animaciones", animationsTab())
        tabs.addTab("Privacidad", privacyTab())
        contentPane.add(tabs, BorderLayout.CENTER)
        size = Dimension(560, 520)
        setLocationRelativeTo(owner)
        loading = false
    }

    // ───────────────────────── utilidades ─────────────────────────

    private fun form(): Pair<JPanel, (String, java.awt.Component) -> Unit> {
        val p = JPanel(GridBagLayout())
        p.border = BorderFactory.createEmptyBorder(14, 14, 14, 14)
        var row = 0
        val add: (String, java.awt.Component) -> Unit = { label, comp ->
            val c = GridBagConstraints()
            c.gridy = row; c.insets = Insets(6, 4, 6, 8); c.anchor = GridBagConstraints.WEST
            c.gridx = 0
            p.add(JLabel(label), c)
            c.gridx = 1; c.weightx = 1.0; c.fill = GridBagConstraints.HORIZONTAL
            p.add(comp, c)
            row++
            Unit
        }
        return Pair(p, add)
    }

    private fun note(text: String): JTextArea = JTextArea(text).apply {
        isEditable = false; lineWrap = true; wrapStyleWord = true; isOpaque = false
        border = BorderFactory.createEmptyBorder(2, 2, 2, 2)
    }

    private fun slider(value: Float, onChange: (Float) -> Unit): JSlider {
        val sl = JSlider(20, 200, (value * 100).toInt())
        sl.majorTickSpacing = 90; sl.paintTicks = true
        sl.addChangeListener { if (!sl.valueIsAdjusting) { onChange(sl.value / 100f); changed() } }
        return sl
    }

    // ───────────────────────── pestañas ─────────────────────────

    private fun appearanceTab(): JPanel {
        val holder = JPanel(BorderLayout())
        fun rebuild() {
            holder.removeAll()
            holder.add(buildAppearance(::rebuildLater), BorderLayout.CENTER)
            holder.revalidate(); holder.repaint()
        }
        rebuildHook = { rebuild() }
        rebuild()
        return holder
    }

    private fun rebuildLater() = rebuildHook()

    private fun buildAppearance(rebuild: () -> Unit): JPanel {
        val (p, add) = form()
        val bond = JLabel("Vínculo actual: ${app.memory.bond.toInt()}")

        // ── Sin contraseña todavía: hay que crearla antes de poder cambiar nada ──
        if (!Lock.isSet(s)) {
            add("", note("Los ojos salen con un color y un estilo AL AZAR cada vez que abres Lumen. " +
                "Para poder cambiarlos a mano, primero crea una contraseña. Pídele a quien quieras que no la sepa."))
            val p1 = JPasswordField(); val p2 = JPasswordField()
            add("Contraseña nueva", p1); add("Repetir contraseña", p2)
            val msg = JLabel(" ")
            val save = JButton("Guardar contraseña")
            save.addActionListener {
                val a = p1.password; val b = p2.password
                when {
                    a.size < Lock.MIN_LENGTH -> msg.text = "Mínimo ${Lock.MIN_LENGTH} caracteres."
                    !a.contentEquals(b) -> msg.text = "No coinciden."
                    else -> {
                        Lock.setPassword(s, a); unlocked = true
                        app.saveNow(); rebuild()
                    }
                }
                java.util.Arrays.fill(a, ' '); java.util.Arrays.fill(b, ' ')
            }
            add("", save); add("", msg)
            add("", bond)
            return p
        }

        // ── Con contraseña, pero bloqueado ──
        if (!unlocked) {
            add("", note("🔒 Apariencia bloqueada. Escribe la contraseña para cambiar los ojos o la figura."))
            val pw = JPasswordField()
            add("Contraseña", pw)
            val msg = JLabel(" ")
            val ok = JButton("Desbloquear")
            val tryUnlock = {
                val now = System.currentTimeMillis()
                if (now < lockedUntil) {
                    msg.text = "Espera ${((lockedUntil - now) / 1000L) + 1} s antes de intentar otra vez."
                } else {
                    val typed = pw.password
                    val good = Lock.verify(s, typed)
                    java.util.Arrays.fill(typed, ' ')
                    if (good) { unlocked = true; failedAttempts = 0; rebuild() }
                    else {
                        failedAttempts++
                        if (failedAttempts >= 3) lockedUntil = now + 10_000L * failedAttempts
                        msg.text = "Contraseña incorrecta."
                        pw.text = ""
                    }
                }
            }
            ok.addActionListener { tryUnlock() }
            pw.addActionListener { tryUnlock() }
            add("", ok); add("", msg)
            add("", note("Si olvidaste la contraseña: cierra Lumen, abre el archivo de ajustes (${app.store.file.name}) " +
                "con el Bloc de notas y borra las líneas que empiezan por s.lockHash y s.lockSalt."))
            add("", bond)
            return p
        }

        // ── Desbloqueado ──
        val colors = Appearances.colors
        val random = JCheckBox("Ojos aleatorios cada vez que abro Lumen", s.eyeRandom)
        val colorBox = JComboBox<String>()
        for (c in colors) {
            val ok = c.unlocked(app.memory.bond, app.memory.peers)
            colorBox.addItem(if (ok) "${c.name}  ·  ${c.rarity.label}" else "🔒 ${c.name}  ·  ${c.rarity.label} (${c.requirement()})")
        }
        colorBox.selectedIndex = Appearances.indexOf(s.eyeColor)
        val styleBox = JComboBox(EyeStyle.entries.map { it.label }.toTypedArray())
        styleBox.selectedIndex = s.style().ordinal
        val bodyBox = JComboBox(BodyMode.entries.map { it.label }.toTypedArray())
        bodyBox.selectedIndex = s.body().ordinal

        fun syncEnabled() { colorBox.isEnabled = !random.isSelected; styleBox.isEnabled = !random.isSelected }
        syncEnabled()
        random.addActionListener {
            if (loading) return@addActionListener
            s.eyeRandom = random.isSelected
            if (s.eyeRandom) app.randomizeLook()
            syncEnabled(); colorBox.selectedIndex = Appearances.indexOf(s.eyeColor); styleBox.selectedIndex = s.style().ordinal
            changed()
        }
        colorBox.addActionListener {
            if (loading) return@addActionListener
            val i = colorBox.selectedIndex
            if (i < 0) return@addActionListener
            val c = colors[i]
            if (!c.unlocked(app.memory.bond, app.memory.peers)) {
                JOptionPane.showMessageDialog(this, "Aún bloqueado. Se desbloquea con ${c.requirement()}.")
                loading = true; colorBox.selectedIndex = Appearances.indexOf(s.eyeColor); loading = false
            } else { s.eyeColor = c.id; changed() }
        }
        styleBox.addActionListener {
            if (!loading) { s.eyeStyle = EyeStyle.entries[styleBox.selectedIndex].name; changed() }
        }
        bodyBox.addActionListener {
            if (!loading) { s.bodyMode = BodyMode.entries[bodyBox.selectedIndex].name; changed() }
        }
        add("", random)
        add("Color de los ojos", colorBox)
        add("Estilo de los ojos", styleBox)
        add("Figura", bodyBox)
        add("", note("«Estrella con ojos» muestra a Lumen como un muñeco de estrella con los ojos en su pantalla. " +
            "«Solo ojos» ocupa toda la ventana."))
        val change = JButton("Cambiar contraseña…")
        change.addActionListener {
            val a = JPasswordField(); val b = JPasswordField()
            val r = JOptionPane.showConfirmDialog(
                this, arrayOf<Any>("Contraseña nueva:", a, "Repetir:", b), "Cambiar contraseña", JOptionPane.OK_CANCEL_OPTION
            )
            if (r == JOptionPane.OK_OPTION) {
                if (a.password.size >= Lock.MIN_LENGTH && a.password.contentEquals(b.password)) {
                    Lock.setPassword(s, a.password); app.saveNow()
                    JOptionPane.showMessageDialog(this, "Contraseña cambiada.")
                } else JOptionPane.showMessageDialog(this, "Deben coincidir y tener al menos ${Lock.MIN_LENGTH} caracteres.")
            }
        }
        val relock = JButton("🔒 Bloquear de nuevo")
        relock.addActionListener { unlocked = false; rebuild() }
        val row = JPanel(FlowLayout(FlowLayout.LEFT, 0, 0)); row.add(change); row.add(javax.swing.Box.createHorizontalStrut(8)); row.add(relock)
        add("", row)
        add("", bond)
        return p
    }

    private fun weatherTab(): JPanel {
        val (p, add) = form()
        val on = JCheckBox("Avisar según el clima de mi ciudad (usa Internet)", s.weatherOn)
        val status = JLabel(" ")
        val city = JTextField(s.weatherCity)
        val results = JComboBox<String>()
        var found: List<Place> = emptyList()
        val search = JButton("Buscar ciudad")
        val hot = JSpinner(SpinnerNumberModel(s.hotC, 15, 45, 1))
        val cold = JSpinner(SpinnerNumberModel(s.coldC, -5, 30, 1))
        val test = JButton("Consultar temperatura ahora")
        val testHot = JButton("Probar animación de calor")
        val testCold = JButton("Probar animación de frío")
        testHot.addActionListener { app.brain.event(PetEvent.WeatherAlert(Climate.HOT, 32f)) }
        testCold.addActionListener { app.brain.event(PetEvent.WeatherAlert(Climate.COLD, 15f)) }

        on.addActionListener { s.weatherOn = on.isSelected; changed(); status.text = app.weatherStatus() }
        status.text = app.weatherStatus()

        search.addActionListener {
            search.isEnabled = false; status.text = "Buscando…"
            Thread {
                val r = Weather.searchPlaces(city.text)
                SwingUtilities.invokeLater {
                    search.isEnabled = true
                    r.onSuccess { list ->
                        found = list
                        results.removeAllItems()
                        list.forEach { results.addItem(it.label()) }
                        status.text = if (list.isEmpty()) "No encontré esa ciudad." else "Elige tu ciudad en la lista."
                    }.onFailure { status.text = "No hay conexión a Internet." }
                }
            }.also { it.isDaemon = true }.start()
        }
        results.addActionListener {
            val i = results.selectedIndex
            if (i in found.indices) {
                val pl = found[i]
                s.weatherCity = pl.label(); s.weatherLat = pl.lat; s.weatherLon = pl.lon
                s.weatherLastKind = ""; s.weatherLastDate = ""
                city.text = pl.label()
                changed(); status.text = "Ciudad guardada: ${pl.label()}"
            }
        }
        hot.addChangeListener { s.hotC = hot.value as Int; changed() }
        cold.addChangeListener { s.coldC = cold.value as Int; changed() }
        test.addActionListener {
            test.isEnabled = false; status.text = "Consultando…"
            Thread {
                val r = app.checkWeatherOnce(announce = false)
                SwingUtilities.invokeLater {
                    test.isEnabled = true
                    status.text = r.fold({ "${s.weatherCity}: ${"%.1f".format(it)} °C" }, { "No hay conexión a Internet." })
                }
            }.also { it.isDaemon = true }.start()
        }

        add("", on)
        add("Ciudad", city); add("", search); add("Resultados", results)
        add("Calor a partir de (°C)", hot); add("Frío por debajo de (°C)", cold)
        add("", test); add("", testHot); add("", testCold); add("", status)
        add("", note("Lumen consulta la temperatura cada 30 minutos (servicio gratuito Open-Meteo, solo se envían las " +
            "coordenadas de la ciudad). Avisa UNA sola vez por tipo y por día: si hace más calor que el límite, se acalora; " +
            "si hace menos frío que el límite, tiembla. Si lo apagas, no usa Internet para nada."))
        return p
    }

    private fun personalityTab(): JPanel {
        val (p, add) = form()
        val m = app.memory
        fun bar(v: Float) = JProgressBar(0, 100).apply { value = (v * 100).toInt(); isStringPainted = true; string = "${(v * 100).toInt()} %" }
        val t = m.traits
        add("Tímida", bar(t.shy)); add("Curiosa", bar(t.curious)); add("Juguetona", bar(t.playful))
        add("Tranquila", bar(t.calm)); add("Rebelde", bar(t.rebel))
        add("", note("Estos rasgos cambian solos con el uso: si la acaricias se vuelve menos tímida y más cariñosa; " +
            "si la molestas o el entorno es ruidoso, se vuelve más rebelde y nerviosa."))
        add("Estadísticas", note(
            "Días juntos: ${m.days}\nToques: ${m.taps}   Caricias: ${m.pets}   Sacudidas: ${m.shakes}\n" +
                "Ruidos fuertes: ${m.loud}   Veces que te ha visto: ${m.faces}   Otras criaturas: ${m.peers}"
        ))
        val box = JComboBox(Archetype.entries.map { it.label }.toTypedArray())
        box.selectedIndex = Archetype.entries.indexOfFirst { it.name == m.archetype }.coerceAtLeast(0)
        add("Personalidad inicial", box)
        val reset = JButton("Reiniciar personalidad y recuerdos")
        reset.addActionListener {
            val ok = JOptionPane.showConfirmDialog(
                this, "Se borrarán los recuerdos y el vínculo, y empezará con la personalidad elegida.\n¿Continuar?",
                "Reiniciar", JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE
            )
            if (ok == JOptionPane.OK_OPTION) {
                app.resetPersonality(Archetype.entries[box.selectedIndex])
                onChanged()
                dispose()
            }
        }
        add("", reset)
        return p
    }

    private fun sensorsTab(): JPanel {
        val (p, add) = form()
        val mic = JCheckBox("Escuchar el nivel de ruido del ambiente", s.micOn)
        val micState = JLabel(" ")
        mic.addActionListener {
            s.micOn = mic.isSelected; changed()
            mic.isSelected = s.micOn; micState.text = app.micStatus()
        }
        add("Micrófono", mic); add("", micState)
        micState.text = app.micStatus()

        val cam = JCheckBox("Detectar si estás delante (cámara web)", s.camOn)
        val camState = JLabel(" ")
        cam.addActionListener {
            s.camOn = cam.isSelected; changed()
            cam.isSelected = s.camOn; camState.text = app.camStatus()
        }
        add("Cámara", cam); add("", camState)
        camState.text = app.camStatus()

        val peers = JCheckBox("Detectar otras criaturas Lumen en mi red local", s.peersOn)
        val peerState = JLabel(" ")
        peers.addActionListener {
            s.peersOn = peers.isSelected; changed()
            peers.isSelected = s.peersOn; peerState.text = app.peerStatus()
        }
        add("Otras criaturas", peers); add("", peerState)
        peerState.text = app.peerStatus()

        add("Sensibilidad: ventana", slider(s.windowSens) { s.windowSens = it })
        add("Sensibilidad: sonido", slider(s.soundSens) { s.soundSens = it })
        add("Sensibilidad: cámara", slider(s.cameraSens) { s.cameraSens = it })

        val night = JComboBox(NightMode.entries.map { it.label }.toTypedArray())
        night.selectedIndex = s.night().ordinal
        night.addActionListener { if (!loading) { s.nightMode = NightMode.entries[night.selectedIndex].name; changed() } }
        add("Comportamiento nocturno", night)

        add("", note("Un PC no tiene acelerómetro, giroscopio ni sensor de temperatura. En su lugar, la criatura " +
            "se marea si arrastras la ventana bruscamente, y sigue tu cursor con la mirada."))
        return p
    }

    private fun windowTab(): JPanel {
        val (p, add) = form()
        val top = JCheckBox("Mantener siempre encima de otras ventanas", s.alwaysOnTop)
        top.addActionListener { s.alwaysOnTop = top.isSelected; changed() }
        add("", top)
        val tray = JCheckBox("Al cerrar, seguir viva en la bandeja del sistema", s.trayOnClose)
        tray.addActionListener { s.trayOnClose = tray.isSelected; changed() }
        add("", tray)
        val dim = JCheckBox("Atenuar la pantalla cuando duerme (modo reposo)", s.ambientDim)
        dim.addActionListener { s.ambientDim = dim.isSelected; changed() }
        add("", dim)
        val size = javax.swing.JSlider(160, 800, s.floatSize.coerceIn(160, 800))
        size.addChangeListener { if (!size.valueIsAdjusting) { s.floatSize = size.value; app.floatResizer?.invoke(size.value); changed() } }
        add("Tamaño de la estrella flotante", size)
        add("", note("Atajos: F11 pantalla completa · F2 ajustes · clic derecho para el menú. " +
            "En el modo flotante (clic derecho → Modo flotante) arrastra la figura con el ratón donde quieras, y usa la rueda para cambiar su tamaño. Lumen recuerda dónde la dejaste."))
        return p
    }

    private fun animationsTab(): JPanel {
        val p = JPanel(BorderLayout(8, 8))
        p.border = BorderFactory.createEmptyBorder(12, 12, 12, 12)
        val model = DefaultListModel<String>()
        val clips = ClipLibrary.all
        val unlocked = clips.count { app.brain.isUnlocked(it) }
        for (c in clips) {
            val ok = app.brain.isUnlocked(c)
            model.addElement(if (ok) "${c.name}  ·  ${c.rarity.label}" else "🔒 ${c.name}  ·  ${c.rarity.label} (vínculo ${c.rarity.bond})")
        }
        val list = JList(model)
        p.add(JLabel("${clips.size} animaciones · $unlocked desbloqueadas", SwingConstants.LEFT), BorderLayout.NORTH)
        p.add(JScrollPane(list), BorderLayout.CENTER)
        val play = JButton("Reproducir")
        play.addActionListener {
            val i = list.selectedIndex
            if (i >= 0) {
                val c = clips[i]
                if (app.brain.isUnlocked(c)) app.brain.event(PetEvent.PlayClip(c.id))
                else JOptionPane.showMessageDialog(this, "Todavía bloqueada: necesita vínculo ${c.rarity.bond}.")
            }
        }
        val south = JPanel(FlowLayout(FlowLayout.RIGHT))
        south.add(play)
        p.add(south, BorderLayout.SOUTH)
        return p
    }

    private fun privacyTab(): JPanel {
        val p = JPanel(BorderLayout())
        p.border = BorderFactory.createEmptyBorder(14, 14, 14, 14)
        p.add(note(
            "• Todo ocurre en tu PC. Lumen solo usa Internet si activas el clima (pestaña Clima), y solo para consultar la temperatura de tu ciudad.\n\n" +
                "• Micrófono: solo se mide el volumen. No se graba, no se guarda y no se entiende lo que dices.\n\n" +
                "• Cámara: cada imagen se reduce a 40×30 píxeles, se analiza y se descarta. No se guarda ninguna foto. " +
                "Es detección de presencia (color de piel y movimiento), no reconocimiento facial.\n\n" +
                "• Otras criaturas: solo se envía por tu red local un código aleatorio, la emoción y el color. " +
                "No sale de tu red.\n\n" +
                "• La memoria de tu criatura es un archivo de texto en:\n   ${app.store.file.absolutePath}"
        ), BorderLayout.CENTER)
        return p
    }
}
