package app.lumen.data

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Contraseña para cambiar la apariencia. Solo se guarda un hash PBKDF2 con sal aleatoria en el
 * archivo de ajustes; la contraseña en sí no se guarda en ningún sitio.
 *
 * Es un freno contra cambios casuales (otra persona jugando con tu PC), no seguridad fuerte:
 * quien pueda editar el archivo de ajustes puede borrar el bloqueo.
 */
object Lock {
    private const val ITERATIONS = 120_000
    const val MIN_LENGTH = 4

    fun isSet(s: Settings): Boolean = s.lockHash.isNotEmpty() && s.lockSalt.isNotEmpty()

    fun setPassword(s: Settings, password: CharArray) {
        require(password.size >= MIN_LENGTH) { "La contraseña debe tener al menos $MIN_LENGTH caracteres." }
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        s.lockSalt = Base64.getEncoder().encodeToString(salt)
        s.lockHash = Base64.getEncoder().encodeToString(hash(password, salt))
    }

    fun verify(s: Settings, password: CharArray): Boolean {
        if (!isSet(s)) return false
        return try {
            val salt = Base64.getDecoder().decode(s.lockSalt)
            val expected = Base64.getDecoder().decode(s.lockHash)
            MessageDigest.isEqual(hash(password, salt), expected)
        } catch (_: IllegalArgumentException) {
            false
        }
    }

    fun clear(s: Settings) {
        s.lockSalt = ""; s.lockHash = ""
    }

    private fun hash(password: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password, salt, ITERATIONS, 256)
        try {
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
