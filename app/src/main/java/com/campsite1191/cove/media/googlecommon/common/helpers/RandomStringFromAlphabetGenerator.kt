package com.campsite1191.cove.media.googlecommon.common.helpers

import java.security.SecureRandom
import kotlin.random.Random

/**
 * Generates a random string from a predefined alphabet.
 */
internal object RandomStringFromAlphabetGenerator {
    private const val CONTENT_PLAYBACK_NONCE_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    private val secureRandom = SecureRandom()

    /**
     * @param length the length of the string to generate (greater than 0)
     * @param secure use [SecureRandom] instead of the default random generator
     */
    fun generate(length: Int, secure: Boolean = false): String = buildString(length) {
        repeat(length) {
            val index = if (secure) {
                secureRandom.nextInt(CONTENT_PLAYBACK_NONCE_ALPHABET.length)
            } else {
                Random.nextInt(CONTENT_PLAYBACK_NONCE_ALPHABET.length)
            }
            append(CONTENT_PLAYBACK_NONCE_ALPHABET[index])
        }
    }
}
