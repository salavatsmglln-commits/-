package ru.promtechsnab.pts.util

import org.bouncycastle.crypto.generators.SCrypt
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Совместимость с werkzeug.security (generate_password_hash / check_password_hash).
 * Новые пароли: pbkdf2:sha256:600000$соль$hex.
 * Проверка поддерживает pbkdf2 (любая sha-семейство) и scrypt из werkzeug —
 * база workshop_pro.db, созданная Python-версией, открывается без сброса паролей.
 */
object Passwords {
    private const val ITERATIONS = 600_000
    private val random = SecureRandom()

    fun generate(password: String): String {
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val saltHex = salt.joinToString("") { "%02x".format(it) }
        val dk = pbkdf2(password, saltHex.toByteArray(Charsets.UTF_8), ITERATIONS, "SHA256", 256)
        return "pbkdf2:sha256:$ITERATIONS$$saltHex$${dk.joinToString("") { "%02x".format(it) }}"
    }

    fun check(stored: String?, password: String): Boolean {
        if (stored.isNullOrEmpty()) return false
        return try {
            when {
                stored.startsWith("pbkdf2:") -> checkPbkdf2(stored, password)
                stored.startsWith("scrypt:") -> checkScrypt(stored, password)
                else -> false
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun checkPbkdf2(stored: String, password: String): Boolean {
        // pbkdf2:sha256:600000$salt$hash
        val parts = stored.split("$")
        if (parts.size != 3) return false
        val method = parts[0].split(":")
        if (method.size < 2) return false
        val hashName = method[1].uppercase()
        val iterations = if (method.size >= 3) method[2].toIntOrNull() ?: ITERATIONS else ITERATIONS
        val bits = when (hashName) {
            "SHA1" -> 160
            "SHA224" -> 224
            "SHA256" -> 256
            "SHA384" -> 384
            "SHA512" -> 512
            else -> return false
        }
        val expected = hexToBytes(parts[2])
        val dk = pbkdf2(password, parts[1].toByteArray(Charsets.UTF_8), iterations, hashName, bits)
        return MessageDigest.isEqual(dk, expected)
    }

    private fun checkScrypt(stored: String, password: String): Boolean {
        // scrypt:32768:8:1$salt$hash  (werkzeug: n:r:p)
        val parts = stored.split("$")
        if (parts.size != 3) return false
        val params = parts[0].split(":")
        if (params.size != 4) return false
        val n = params[1].toIntOrNull() ?: return false
        val r = params[2].toIntOrNull() ?: return false
        val p = params[3].toIntOrNull() ?: return false
        val expected = hexToBytes(parts[2])
        val dk = SCrypt.generate(
            password.toByteArray(Charsets.UTF_8),
            parts[1].toByteArray(Charsets.UTF_8),
            n, r, p, expected.size,
        )
        return MessageDigest.isEqual(dk, expected)
    }

    private fun pbkdf2(password: String, salt: ByteArray, iterations: Int, sha: String, bits: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, bits)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmac$sha")
        return factory.generateSecret(spec).encoded
    }

    private fun hexToBytes(hex: String): ByteArray {
        val clean = hex.trim()
        val out = ByteArray(clean.length / 2)
        for (i in out.indices) {
            out[i] = ((Character.digit(clean[i * 2], 16) shl 4) + Character.digit(clean[i * 2 + 1], 16)).toByte()
        }
        return out
    }
}
