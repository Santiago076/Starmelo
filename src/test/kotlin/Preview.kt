import app.lumen.creature.*
import java.awt.Color
import java.awt.Font
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** Herramienta de desarrollo: genera una hoja con todas las emociones. */
fun main(args: Array<String>) {
    System.setProperty("java.awt.headless", "true")
    val out = File(args.getOrElse(0) { "emotions.png" })
    val r = EyeRenderer()
    val cols = 4
    val cw = 360
    val ch = 220
    val n = Emotion.entries.size
    val rows = (n + cols - 1) / cols
    val img = BufferedImage(cols * cw, rows * ch, BufferedImage.TYPE_INT_ARGB)
    val g = img.createGraphics()
    for ((i, e) in Emotion.entries.withIndex()) {
        val cell = BufferedImage(cw, ch, BufferedImage.TYPE_INT_ARGB)
        val cg = cell.createGraphics()
        r.draw(cg, cw.toFloat(), ch.toFloat(), EmotionEngine.poseFor(e), 1f, EyeStyle.SOFT, Appearances.colorById("cyan"),
            sleepAmt = if (e == Emotion.SLEEPY) 0f else 0f)
        cg.color = Color(255, 255, 255, 200)
        cg.font = Font(Font.SANS_SERIF, Font.PLAIN, 14)
        cg.drawString(e.label, 10, ch - 10)
        cg.dispose()
        g.drawImage(cell, (i % cols) * cw, (i / cols) * ch, null)
    }
    g.dispose()
    ImageIO.write(img, "png", out)
    println("ok ${out.absolutePath}")
}
