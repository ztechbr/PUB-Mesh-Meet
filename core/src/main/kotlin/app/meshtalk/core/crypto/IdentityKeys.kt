package app.meshtalk.core.crypto

import app.meshtalk.core.model.PeerId
import com.google.crypto.tink.subtle.Ed25519Sign
import com.google.crypto.tink.subtle.Ed25519Verify
import com.google.crypto.tink.subtle.X25519
import java.security.GeneralSecurityException
import java.security.MessageDigest

/**
 * The device identity (research.md R4): an Ed25519 signing pair plus an X25519 agreement pair.
 * Covers data-model.md `LocalIdentity.peerId`, `LocalIdentity.signingPublicKey` and
 * `LocalIdentity.agreementPublicKey`.
 */
class IdentityKeys(
    val signingPrivateKey: ByteArray,
    val signingPublicKey: ByteArray,
    val agreementPrivateKey: ByteArray,
    val agreementPublicKey: ByteArray,
) {
    init {
        require(signingPrivateKey.size == KEY_SIZE && signingPublicKey.size == KEY_SIZE)
        require(agreementPrivateKey.size == KEY_SIZE && agreementPublicKey.size == KEY_SIZE)
    }

    val peerId: PeerId = derivePeerId(signingPublicKey, agreementPublicKey)

    fun sign(data: ByteArray): ByteArray = Ed25519Sign(signingPrivateKey).sign(data)

    /** Private material for encrypted storage on the device. */
    fun toBytes(): ByteArray = signingPrivateKey + signingPublicKey + agreementPrivateKey + agreementPublicKey

    companion object {
        const val KEY_SIZE = 32
        const val SIGNATURE_SIZE = 64

        fun generate(): IdentityKeys {
            val signing = Ed25519Sign.KeyPair.newKeyPair()
            val agreementPrivate = X25519.generatePrivateKey()
            return IdentityKeys(
                signingPrivateKey = signing.privateKey,
                signingPublicKey = signing.publicKey,
                agreementPrivateKey = agreementPrivate,
                agreementPublicKey = X25519.publicFromPrivate(agreementPrivate),
            )
        }

        fun fromBytes(bytes: ByteArray): IdentityKeys {
            require(bytes.size == KEY_SIZE * 4) { "Bad identity blob" }
            fun part(i: Int) = bytes.copyOfRange(i * KEY_SIZE, (i + 1) * KEY_SIZE)
            return IdentityKeys(part(0), part(1), part(2), part(3))
        }

        /** peerId = first 16 bytes of SHA-256(signingPub ‖ agreementPub). */
        fun derivePeerId(signingPublicKey: ByteArray, agreementPublicKey: ByteArray): PeerId {
            val digest = MessageDigest.getInstance("SHA-256").digest(signingPublicKey + agreementPublicKey)
            return PeerId.of(digest.copyOf(PeerId.SIZE))
        }
    }
}

object Signatures {
    fun verify(signingPublicKey: ByteArray, signature: ByteArray, data: ByteArray): Boolean {
        if (signingPublicKey.size != IdentityKeys.KEY_SIZE || signature.size != IdentityKeys.SIGNATURE_SIZE) return false
        return try {
            Ed25519Verify(signingPublicKey).verify(signature, data)
            true
        } catch (e: GeneralSecurityException) {
            false
        }
    }
}
