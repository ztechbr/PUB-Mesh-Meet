package app.meshtalk.core.crypto

import app.meshtalk.core.model.DisplayName
import app.meshtalk.core.model.MessageText
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CryptoTest {
    private val alice = IdentityKeys.generate()
    private val bob = IdentityKeys.generate()

    @Test
    fun `ed25519 sign and verify`() {
        val data = "hello".toByteArray()
        val sig = alice.sign(data)
        assertTrue(Signatures.verify(alice.signingPublicKey, sig, data))
        assertFalse(Signatures.verify(bob.signingPublicKey, sig, data))
        assertFalse(Signatures.verify(alice.signingPublicKey, sig, "hellO".toByteArray()))
    }

    @Test
    fun `sealed box opens only for recipient and with same AAD`() {
        val aad = "header".toByteArray()
        val sealed = SealedBox.seal(bob.agreementPublicKey, "secret".toByteArray(), aad)

        val opened = SealedBox.open(bob.agreementPrivateKey, bob.agreementPublicKey, sealed.encapsulatedKey, sealed.ciphertext, aad)
        assertArrayEquals("secret".toByteArray(), opened)

        assertNull(SealedBox.open(alice.agreementPrivateKey, alice.agreementPublicKey, sealed.encapsulatedKey, sealed.ciphertext, aad))
        assertNull(SealedBox.open(bob.agreementPrivateKey, bob.agreementPublicKey, sealed.encapsulatedKey, sealed.ciphertext, "other".toByteArray()))
    }

    @Test
    fun `tampered ciphertext is rejected`() {
        val aad = ByteArray(0)
        val sealed = SealedBox.seal(bob.agreementPublicKey, "secret".toByteArray(), aad)
        val tampered = sealed.ciphertext.copyOf().also { it[it.size - 1] = (it[it.size - 1] + 1).toByte() }
        assertNull(SealedBox.open(bob.agreementPrivateKey, bob.agreementPublicKey, sealed.encapsulatedKey, tampered, aad))
    }

    @Test
    fun `ciphertext does not contain the plaintext`() {
        val sealed = SealedBox.seal(bob.agreementPublicKey, "hello hello hello".toByteArray(), ByteArray(0))
        assertFalse(String(sealed.ciphertext, Charsets.ISO_8859_1).contains("hello"))
    }

    @Test
    fun `peer id is deterministic and short id is 4 upper-case hex`() {
        assertEquals(alice.peerId, IdentityKeys.derivePeerId(alice.signingPublicKey, alice.agreementPublicKey))
        assertNotEquals(alice.peerId, bob.peerId)
        assertTrue(Regex("[0-9A-F]{4}").matches(alice.peerId.shortId.value))
        assertEquals("#" + alice.peerId.hex.substring(0, 4).uppercase(), alice.peerId.shortId.toString())
    }

    @Test
    fun `identity survives serialization`() {
        val restored = IdentityKeys.fromBytes(alice.toBytes())
        assertEquals(alice.peerId, restored.peerId)
        assertTrue(Signatures.verify(alice.signingPublicKey, restored.sign(byteArrayOf(1)), byteArrayOf(1)))
    }

    @Test
    fun `verification code is identical for both people and 12 digits`() {
        val ab = VerificationCode.compute(alice.signingPublicKey, alice.agreementPublicKey, bob.signingPublicKey, bob.agreementPublicKey)
        val ba = VerificationCode.compute(bob.signingPublicKey, bob.agreementPublicKey, alice.signingPublicKey, alice.agreementPublicKey)
        assertEquals(ab, ba)
        assertTrue(Regex("\\d{4} \\d{4} \\d{4}").matches(ab))
        val carol = IdentityKeys.generate()
        assertNotEquals(ab, VerificationCode.compute(alice.signingPublicKey, alice.agreementPublicKey, carol.signingPublicKey, carol.agreementPublicKey))
    }

    @Test
    fun `display name and message text limits`() {
        assertEquals("Ana", DisplayName.validate("  Ana "))
        assertNull(DisplayName.validate("   "))
        assertNull(DisplayName.validate("x".repeat(33)))
        assertEquals("x".repeat(32), DisplayName.validate("x".repeat(32)))
        assertNull(DisplayName.validate("a\u0007b"))

        assertNull(MessageText.validate(""))
        assertNull(MessageText.validate("x".repeat(1001)))
        assertEquals(1000, MessageText.validate("x".repeat(1000))!!.length)
    }
}
