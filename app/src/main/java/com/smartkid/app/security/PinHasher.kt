package com.smartkid.app.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * PIN orang tua tidak pernah disimpan sebagai teks biasa.
 * Disimpan sebagai: PBKDF2-HMAC-SHA256(PIN, salt acak 16 byte, 60.000 iterasi).
 */
object PinHasher {
    private const val ITERATIONS = 60_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    data class Hashed(val saltB64: String, val hashB64: String, val iterations: Int)

    fun isValidFormat(pin: String): Boolean = pin.length in 4..8 && pin.all { it.isDigit() }

    fun hash(pin: String, salt: ByteArray = newSalt(), iterations: Int = ITERATIONS): Hashed {
        val hash = derive(pin, salt, iterations)
        val enc = Base64.getEncoder()
        return Hashed(enc.encodeToString(salt), enc.encodeToString(hash), iterations)
    }

    fun verify(pin: String, stored: Hashed): Boolean {
        val dec = Base64.getDecoder()
        val salt = dec.decode(stored.saltB64)
        val expected = dec.decode(stored.hashB64)
        val actual = derive(pin, salt, stored.iterations)
        return MessageDigest.isEqual(expected, actual) // perbandingan waktu-konstan
    }

    private fun newSalt(): ByteArray = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }

    private fun derive(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}
