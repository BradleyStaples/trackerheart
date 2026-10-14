package com.trackerheart.data

import java.security.SecureRandom

/**
 * Generating, normalizing and displaying Game share codes (the "Invite Code"
 * in the UI). See "Share codes" in docs/data-model.md.
 */
object ShareCode {
    private const val ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ"
    private const val LENGTH = 6

    /** 256 isn't a multiple of 36, so bytes >= 252 are discarded to avoid bias. */
    private const val BYTE_LIMIT = 256 - (256 % 36) // 252

    /**
     * Returns a new code with each character drawn uniformly from 0-9 and A-Z,
     * using [SecureRandom].
     */
    fun generate(): String = generate { count ->
        ByteArray(count).also { SecureRandom().nextBytes(it) }
    }

    /**
     * Builds a code from the given random source. Tests use this to supply
     * known bytes.
     */
    internal fun generate(randomBytes: (Int) -> ByteArray): String {
        val code = StringBuilder()
        while (code.length < LENGTH) {
            val bytes = randomBytes(LENGTH * 2)
            for (byte in bytes) {
                val unsigned = byte.toInt() and 0xFF
                if (unsigned < BYTE_LIMIT && code.length < LENGTH) {
                    code.append(ALPHABET[unsigned % ALPHABET.length])
                }
            }
        }
        return code.toString()
    }

    /**
     * Strips all whitespace and uppercases the code a player entered. Returns
     * null if the result isn't a valid share code.
     */
    fun normalize(input: String): String? {
        val code = input.filter { !it.isWhitespace() }.uppercase()
        return if (isValid(code)) code else null
    }

    /** Whether the code matches `^[0-9A-Z]{6}$`. */
    private fun isValid(code: String): Boolean =
        code.length == LENGTH && code.all { it in '0'..'9' || it in 'A'..'Z' }

    /** The code with spaces between its characters (`A B C 1 2 3`). */
    fun formatted(code: String): String = code.toList().joinToString(" ")
}
