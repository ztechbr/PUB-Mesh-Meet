package app.meshtalk.core.crypto

import java.math.BigInteger
import java.security.MessageDigest

/**
 * FR-019: a 12-digit code (3 groups of 4) that both people see identically.
 * SHA-256 over both identities' public keys, sorted byte-wise so the order does not matter.
 */
object VerificationCode {
    fun compute(
        signingA: ByteArray, agreementA: ByteArray,
        signingB: ByteArray, agreementB: ByteArray,
    ): String {
        val a = signingA + agreementA
        val b = signingB + agreementB
        val (first, second) = if (compareUnsigned(a, b) <= 0) a to b else b to a
        val digest = MessageDigest.getInstance("SHA-256").digest(first + second)
        val digits = BigInteger(1, digest).mod(BigInteger.TEN.pow(12)).toString().padStart(12, '0')
        return digits.chunked(4).joinToString(" ")
    }

    private fun compareUnsigned(a: ByteArray, b: ByteArray): Int {
        for (i in 0 until minOf(a.size, b.size)) {
            val c = (a[i].toInt() and 0xff) - (b[i].toInt() and 0xff)
            if (c != 0) return c
        }
        return a.size - b.size
    }
}
