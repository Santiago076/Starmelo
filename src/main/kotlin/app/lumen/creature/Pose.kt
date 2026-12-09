package app.lumen.creature

/**
 * Descripción completa del aspecto de los ojos en un instante.
 *
 * Los campos multiplicativos valen 1 en reposo y los aditivos valen 0.
 * Así, varias animaciones se pueden combinar a la vez (parpadeo + mirada + emoción).
 */
data class Pose(
    val open: Float = 1f,       // x  apertura de ambos ojos (0 = cerrados)
    val openL: Float = 1f,      // x  apertura extra del ojo izquierdo (guiños)
    val openR: Float = 1f,      // x  apertura extra del ojo derecho
    val lookX: Float = 0f,      // +  mirada: -1 izquierda, +1 derecha
    val lookY: Float = 0f,      // +  mirada: -1 arriba, +1 abajo
    val tilt: Float = 0f,       // +  párpado: + enojo (borde interior abajo), - tristeza
    val lidTop: Float = 0f,     // +  párpado superior caído (aburrimiento, sueño)
    val lowerLid: Float = 0f,   // +  párpado inferior subido (sonrisa en los ojos)
    val sizeX: Float = 1f,      // x  ancho
    val sizeY: Float = 1f,      // x  alto
    val gap: Float = 0f,        // +  separación entre ojos
    val bounce: Float = 0f,     // +  salto vertical (positivo = arriba)
    val shake: Float = 0f,      // +  temblor horizontal
    val glow: Float = 1f,       // x  intensidad del brillo
    val roll: Float = 0f,       // +  inclinación de la cabeza en grados
    val heart: Float = 0f,      // +  0..1 el ojo se convierte en corazón
    val tear: Float = 0f,       // +  0..1 progreso de una lágrima que cae
    val sweat: Float = 0f,      // +  0..1 progreso de una gota de sudor (calor)
    val temp: Float = 0f        // +  -1 = frío (ojos azul hielo) .. +1 = calor (ojos naranja)
) {
    fun combine(o: Pose) = Pose(
        open * o.open, openL * o.openL, openR * o.openR,
        lookX + o.lookX, lookY + o.lookY,
        tilt + o.tilt, lidTop + o.lidTop, lowerLid + o.lowerLid,
        sizeX * o.sizeX, sizeY * o.sizeY,
        gap + o.gap, bounce + o.bounce, shake + o.shake,
        glow * o.glow, roll + o.roll,
        heart + o.heart, tear + o.tear, sweat + o.sweat, temp + o.temp
    )

    companion object {
        val NEUTRAL = Pose()

        private fun l(a: Float, b: Float, k: Float) = a + (b - a) * k

        fun lerp(a: Pose, b: Pose, k: Float): Pose = Pose(
            l(a.open, b.open, k), l(a.openL, b.openL, k), l(a.openR, b.openR, k),
            l(a.lookX, b.lookX, k), l(a.lookY, b.lookY, k),
            l(a.tilt, b.tilt, k), l(a.lidTop, b.lidTop, k), l(a.lowerLid, b.lowerLid, k),
            l(a.sizeX, b.sizeX, k), l(a.sizeY, b.sizeY, k),
            l(a.gap, b.gap, k), l(a.bounce, b.bounce, k), l(a.shake, b.shake, k),
            l(a.glow, b.glow, k), l(a.roll, b.roll, k),
            l(a.heart, b.heart, k), l(a.tear, b.tear, k), l(a.sweat, b.sweat, k), l(a.temp, b.temp, k)
        )
    }
}
