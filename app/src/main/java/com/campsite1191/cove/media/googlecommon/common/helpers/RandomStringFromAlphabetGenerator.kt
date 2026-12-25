package com.campsite1191.cove.media.googlecommon.common.helpers

import java.security.SecureRandom
import java.util.function.IntUnaryOperator
import org.apache.commons.text.RandomStringGenerator

/**
 * Generates a random string from a predefined alphabet.
 */
internal object RandomStringFromAlphabetGenerator {
    private const val CONTENT_PLAYBACK_NONCE_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    private val secureRandom = SecureRandom()

    private val normal = RandomStringGenerator.builder()
        .selectFrom(*CONTENT_PLAYBACK_NONCE_ALPHABET.toCharArray())
        .build()
    private val secure = RandomStringGenerator.builder()
        .selectFrom(*CONTENT_PLAYBACK_NONCE_ALPHABET.toCharArray())
        .usingRandom(IntUnaryOperator(secureRandom::nextInt))
        .build()

    /**
     * @param length the length of the string to generate (greater than 0)
     * @param secure use [SecureRandom] instead of the default random generator
     */
    fun generate(length: Int, secure: Boolean = false): String = if (secure) this.secure.generate(length) else normal.generate(length)
}
