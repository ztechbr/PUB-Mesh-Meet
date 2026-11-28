package app.meshtalk.core.model

import java.security.SecureRandom

/** Lower-case hex helpers shared by every id type. */
object Hex {
    private const val DIGITS = "0123456789abcdef"

    fun encode(bytes: ByteArray): String {
        val out = CharArray(bytes.size * 2)
        bytes.forEachIndexed { i, b ->
            val v = b.toInt() and 0xff
            out[i * 2] = DIGITS[v ushr 4]
            out[i * 2 + 1] = DIGITS[v and 0x0f]
        }
        return String(out)
    }

    fun decode(hex: String): ByteArray {
        require(hex.length % 2 == 0) { "odd hex length" }
        return ByteArray(hex.length / 2) { i ->
            ((Character.digit(hex[i * 2], 16) shl 4) or Character.digit(hex[i * 2 + 1], 16)).toByte()
        }
    }

    fun isHex(s: String, bytes: Int) = s.length == bytes * 2 && s.all { it in '0'..'9' || it in 'a'..'f' }
}

/** data-model.md `LocalIdentity.peerId` / `Peer.peerId`: 16 bytes, shown as 32 lower-case hex chars. */
@JvmInline
value class PeerId(val hex: String) {
    init {
        require(Hex.isHex(hex, SIZE)) { "PeerId must be $SIZE bytes of lower-case hex" }
    }

    val bytes: ByteArray get() = Hex.decode(hex)

    /** FR-006: first 4 hex chars, upper-case, e.g. `#A3F9`. */
    val shortId: ShortId get() = ShortId(hex.substring(0, 4).uppercase())

    override fun toString() = hex

    companion object {
        const val SIZE = 16
        fun of(bytes: ByteArray): PeerId {
            require(bytes.size == SIZE) { "PeerId must be $SIZE bytes" }
            return PeerId(Hex.encode(bytes))
        }
    }
}

/** data-model.md `Message.messageId`: 128-bit random id, used for de-duplication (FR-016). */
@JvmInline
value class MessageId(val hex: String) {
    init {
        require(Hex.isHex(hex, SIZE)) { "MessageId must be $SIZE bytes of lower-case hex" }
    }

    val bytes: ByteArray get() = Hex.decode(hex)

    override fun toString() = hex

    companion object {
        const val SIZE = 16
        private val defaultRandom = SecureRandom()

        fun of(bytes: ByteArray): MessageId {
            require(bytes.size == SIZE) { "MessageId must be $SIZE bytes" }
            return MessageId(Hex.encode(bytes))
        }

        fun random(random: SecureRandom = defaultRandom): MessageId =
            of(ByteArray(SIZE).also(random::nextBytes))
    }
}

@JvmInline
value class ShortId(val value: String) {
    override fun toString() = "#$value"
}

/** data-model.md `LocalIdentity.displayName` / `Peer.displayName`: 1–32 chars after trimming, no control chars. */
object DisplayName {
    const val MAX_LENGTH = 32

    fun validate(raw: String): String? {
        val trimmed = raw.trim()
        val length = trimmed.codePointCount(0, trimmed.length)
        if (length !in 1..MAX_LENGTH) return null
        if (trimmed.any { it.isISOControl() }) return null
        return trimmed
    }
}

/** data-model.md `Message.text`: 1–1000 chars after trimming (FR-009). */
object MessageText {
    const val MAX_LENGTH = 1000

    fun length(raw: String): Int {
        val trimmed = raw.trim()
        return trimmed.codePointCount(0, trimmed.length)
    }

    fun validate(raw: String): String? {
        val trimmed = raw.trim()
        return if (length(trimmed) in 1..MAX_LENGTH) trimmed else null
    }
}
