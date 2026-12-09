import app.lumen.creature.*
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.File
import javax.imageio.ImageIO

/** Genera un .ico (PNG de 256 px incrustado) con los ojos de Lumen para el instalador. */
fun main(args: Array<String>) {
    val size = 256
    val img = BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB)
    val g = img.createGraphics()
    EyeRenderer().draw(g, size.toFloat(), size.toFloat() * 0.78f, EmotionEngine.poseFor(Emotion.HAPPY), 1f,
        EyeStyle.SOFT, Appearances.colorById("cyan"))
    g.dispose()
    val png = ByteArrayOutputStream().also { ImageIO.write(img, "png", it) }.toByteArray()
    val out = ByteArrayOutputStream()
    fun le16(v: Int) { out.write(v and 0xFF); out.write((v shr 8) and 0xFF) }
    fun le32(v: Int) { le16(v and 0xFFFF); le16((v shr 16) and 0xFFFF) }
    le16(0); le16(1); le16(1)                 // cabecera ICONDIR: 1 imagen
    out.write(0); out.write(0)                // 256×256 se codifica como 0
    out.write(0); out.write(0)
    le16(1); le16(32)                         // planos, bits por píxel
    le32(png.size); le32(22)                  // tamaño y desplazamiento de los datos
    out.write(png)
    val f = File(args[0]); f.parentFile?.mkdirs(); f.writeBytes(out.toByteArray())
    println("icono: ${f.absolutePath} (${out.size()} bytes)")
}
