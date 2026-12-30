package app.bdstudios.videogenerator.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey as JceKey
import javax.crypto.spec.GCMParameterSpec

/** The secret a person typed. Its text never appears in a log line or a crash report. */
class SecretKey private constructor(private val value: String) {
    fun reveal(): String = value

    /** The last four characters, the only part ever shown. */
    val hint: String get() = if (value.length >= 4) value.takeLast(4) else ""

    override fun toString(): String = "SecretKey(***)"

    companion object {
        fun of(value: String) = SecretKey(value.trim())
    }
}

/** AES-256-GCM behind an interface so the vault can be tested without a phone's Keystore. */
interface SecretCipher {
    fun encrypt(plain: ByteArray): ByteArray
    fun decrypt(stored: ByteArray): ByteArray
}

/** The cipher Android Keystore holds: the AES key is generated inside it and never leaves. */
class KeystoreCipher(private val alias: String = "bd_video_generator_keys") : SecretCipher {
    private val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }

    private fun key(): JceKey {
        (keyStore.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    override fun encrypt(plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        return cipher.iv + cipher.doFinal(plain)
    }

    override fun decrypt(stored: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val iv = stored.copyOfRange(0, 12)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv))
        return cipher.doFinal(stored, 12, stored.size - 12)
    }
}

/**
 * Keys at rest. What is stored is "v1:" + base64(iv + ciphertext); the key
 * itself only exists in memory while a request needs it.
 */
class KeyVault(private val cipher: SecretCipher) {
    fun seal(secret: SecretKey): String {
        val bytes = cipher.encrypt(secret.reveal().toByteArray(Charsets.UTF_8))
        return "v1:" + java.util.Base64.getEncoder().encodeToString(bytes)
    }

    fun open(stored: String): SecretKey? {
        if (!stored.startsWith("v1:")) return null
        return try {
            val bytes = java.util.Base64.getDecoder().decode(stored.removePrefix("v1:"))
            SecretKey.of(String(cipher.decrypt(bytes), Charsets.UTF_8))
        } catch (error: Exception) {
            // A key from another install (the Keystore key is gone) opens nothing.
            null
        }
    }
}
