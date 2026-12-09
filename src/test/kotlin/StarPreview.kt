import app.lumen.creature.*
import java.awt.Color
import java.awt.Font
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/** Herramienta de desarrollo: hoja con la estrella en varias expresiones. */
fun main(args: Array<String>) {
    System.setProperty("java.awt.headless", "true")
    val star = StarBody()
    val cells = listOf(
        "Normal" to EmotionEngine.poseFor(Emotion.RELAXED),
        "Feliz" to EmotionEngine.poseFor(Emotion.HAPPY),
        "Corazones" to Pose(heart = 1f, glow = 1.4f),
        "Lágrimas" to ClipLibrary.get("teary_eyes")!!.sample(0.4f),
        "Enojo" to EmotionEngine.poseFor(Emotion.ANGRY),
        "Sorpresa" to EmotionEngine.poseFor(Emotion.SURPRISED)
    )
    val cw = 420; val ch = 400; val cols = 3
    val rows = (cells.size + cols - 1) / cols
    val img = BufferedImage(cols * cw, rows * ch, BufferedImage.TYPE_INT_ARGB)
    val g = img.createGraphics()
    g.color = Color.BLACK; g.fillRect(0, 0, img.width, img.height)
    for ((i, c) in cells.withIndex()) {
        val cell = BufferedImage(cw, ch, BufferedImage.TYPE_INT_ARGB)
        val cg = cell.createGraphics()
        cg.color = Color.BLACK; cg.fillRect(0, 0, cw, ch)
        val col = if (i == 3) Appearances.colorById("violet") else Appearances.colors[i % 3]
        star.draw(cg, cw.toFloat(), ch.toFloat(), c.second, 1f + i, EyeStyle.SOFT, col, sleepAmt = 0f)
        cg.color = Color(255, 255, 255, 200); cg.font = Font(Font.SANS_SERIF, Font.PLAIN, 14)
        cg.drawString(c.first, 10, ch - 10); cg.dispose()
        g.drawImage(cell, (i % cols) * cw, (i / cols) * ch, null)
    }
    g.dispose()
    ImageIO.write(img, "png", File(args[0]))
    println("ok")
}
