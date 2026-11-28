package app.meshtalk.core.crypto

import com.google.crypto.tink.subtle.Hkdf
import com.google.crypto.tink.subtle.X25519
import java.security.GeneralSecurityException
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Seals a private message so only the recipient can read it (FR-010).
 *
 * HPKE base-mode construction (research.md R4), built from Tink's X25519/HKDF primitives so it
 * works with raw keys on API 26: a fresh ephemeral X25519 key per message, shared secret →
 * HKDF-SHA256 → AES-256-GCM. The packet header is bound in as associated data.
 */
object SealedBox {
    private const val INFO = "MeshTalk v1 direct"
    private const val NONCE_SIZE = 12
    private const val TAG_BITS = 128
    private val random = SecureRandom()

    class Sealed(val encapsulatedKey: ByteArray, val ciphertext: ByteArray)

    fun seal(recipientAgreementPublicKey: ByteArray, plaintext: ByteArray, associatedData: ByteArray): Sealed {
        val ephemeralPrivate = X25519.generatePrivateKey()
        val ephemeralPublic = X25519.publicFromPrivate(ephemeralPrivate)
        val key = deriveKey(
            shared = X25519.computeSharedSecret(ephemeralPrivate, recipientAgreementPublicKey),
            ephemeralPublic = ephemeralPublic,
            recipientPublic = recipientAgreementPublicKey,
        )
        val nonce = ByteArray(NONCE_SIZE).also(random::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
        cipher.updateAAD(associatedData)
        return Sealed(ephemeralPublic, nonce + cipher.doFinal(plaintext))
    }

    /** Returns null when the message is not for this key or was tampered with. */
    fun open(
        recipientAgreementPrivateKey: ByteArray,
        recipientAgreementPublicKey: ByteArray,
        encapsulatedKey: ByteArray,
        ciphertext: ByteArray,
        associatedData: ByteArray,
    ): ByteArray? {
        if (encapsulatedKey.size != IdentityKeys.KEY_SIZE || ciphertext.size < NONCE_SIZE + TAG_BITS / 8) return null
        return try {
            val key = deriveKey(
                shared = X25519.computeSharedSecret(recipientAgreementPrivateKey, encapsulatedKey),
                ephemeralPublic = encapsulatedKey,
                recipientPublic = recipientAgreementPublicKey,
            )
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                SecretKeySpec(key, "AES"),
                GCMParameterSpec(TAG_BITS, ciphertext, 0, NONCE_SIZE),
            )
            cipher.updateAAD(associatedData)
            cipher.doFinal(ciphertext, NONCE_SIZE, ciphertext.size - NONCE_SIZE)
        } catch (e: GeneralSecurityException) {
            null
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    private fun deriveKey(shared: ByteArray, ephemeralPublic: ByteArray, recipientPublic: ByteArray): ByteArray =
        Hkdf.computeHkdf("HMACSHA256", shared, ephemeralPublic + recipientPublic, INFO.toByteArray(), 32)
}
