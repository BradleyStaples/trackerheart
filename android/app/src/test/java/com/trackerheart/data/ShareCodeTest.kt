package com.trackerheart.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareCodeTest {

    // -- Generation --

    @Test
    fun generatedCodes_areSixCharactersFromTheAlphabet() {
        val alphabet = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ".toSet()
        repeat(1_000) {
            val code = ShareCode.generate()
            assertEquals(6, code.length)
            assertTrue(code.all { it in alphabet })
        }
    }

    @Test
    fun everyAlphabetCharacterAppears() {
        val seen = mutableSetOf<Char>()
        repeat(10_000) {
            seen.addAll(ShareCode.generate().toList())
        }
        val alphabet = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ".toSet()
        assertEquals(alphabet, seen)
    }

    @Test
    fun bytesMapToTheAlphabetModulo36() {
        val code = ShareCode.generate { _ ->
            byteArrayOf(0, 9, 10, 35, 36, 251.toByte())
        }
        // 0%36=0 -> '0', 9%36=9 -> '9', 10%36=10 -> 'A', 35%36=35 -> 'Z',
        // 36%36=0 -> '0', 251%36=35 -> 'Z'
        assertEquals("09AZ0Z", code)
    }

    @Test
    fun bytesOf252OrMoreAreDiscarded() {
        val code = ShareCode.generate { _ ->
            byteArrayOf(252.toByte(), 1, 253.toByte(), 2, 254.toByte(), 3,
                255.toByte(), 4, 5, 6, 7, 8)
        }
        assertEquals("123456", code)
    }

    @Test
    fun requestsMoreBytesUntilTheCodeIsComplete() {
        val batches = mutableListOf(
            byteArrayOf(255.toByte(), 255.toByte(), 255.toByte(), 255.toByte(),
                255.toByte(), 255.toByte(), 255.toByte(), 255.toByte(),
                255.toByte(), 255.toByte(), 1, 2),
            byteArrayOf(255.toByte(), 3, 255.toByte(), 4, 5, 6, 7, 8, 9, 10, 11, 12),
        )
        val requestedCounts = mutableListOf<Int>()
        val code = ShareCode.generate { count ->
            requestedCounts.add(count)
            batches.removeFirst()
        }
        assertEquals("123456", code)
        assertEquals(listOf(12, 12), requestedCounts)
    }

    @Test
    fun byteLimitIs252() {
        // 256 - (256 % 36) = 256 - 4 = 252
        val limit = 256 - (256 % 36)
        assertEquals(252, limit)
    }

    // -- Normalization --

    @Test
    fun normalize_uppercases() {
        assertEquals("ABC123", ShareCode.normalize("abc123"))
    }

    @Test
    fun normalize_stripsAllWhitespace() {
        assertEquals("ABC123", ShareCode.normalize(" A B C 1 2 3 "))
        assertEquals("ABC123", ShareCode.normalize("\tab\nc1\r\n23\u00A0"))
    }

    @Test
    fun normalize_acceptsTheFormattedCode() {
        assertEquals("XY7Q2K", ShareCode.normalize(ShareCode.formatted("XY7Q2K")))
    }

    @Test
    fun normalize_rejectsEmptyString() {
        assertNull(ShareCode.normalize(""))
    }

    @Test
    fun normalize_rejectsOnlyWhitespace() {
        assertNull(ShareCode.normalize("     "))
    }

    @Test
    fun normalize_rejectsTooShort() {
        assertNull(ShareCode.normalize("ABC12"))
    }

    @Test
    fun normalize_rejectsTooLong() {
        assertNull(ShareCode.normalize("ABC1234"))
    }

    @Test
    fun normalize_rejectsSpecialCharacters() {
        assertNull(ShareCode.normalize("ABC-12"))
        assertNull(ShareCode.normalize("ABC_12"))
        assertNull(ShareCode.normalize("ABC12!"))
    }

    @Test
    fun normalize_rejectsNonAsciiLetters() {
        assertNull(ShareCode.normalize("\u00C4BC123")) // ÄBC123
    }

    // -- Display --

    @Test
    fun formatted_putsSpacesBetweenCharacters() {
        assertEquals("A B C 1 2 3", ShareCode.formatted("ABC123"))
    }
}
