package com.campsite1191.cove.media.googlecommon.common.helpers

import com.campsite1191.cove.util.helpers.Helpers
import java.security.SecureRandom
import kotlin.random.Random

/**
 * Generates a random string from a predefined alphabet.
 */
object RandomStringFromAlphabetGenerator {
    private const val CONTENT_PLAYBACK_NONCE_ALPHABET =
        "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    private val secureRandom = SecureRandom()

    /**
     * @param length the length of the returned string (greater than 0)
     * @param secure use [SecureRandom] instead of the shared random generator
     */
    fun generate(length: Int, secure: Boolean = false): String {
        val random: Random = Helpers.getRandom()
        val stringBuilder = StringBuilder(length)

        repeat(length) {
            val index = if (secure) {
                secureRandom.nextInt(CONTENT_PLAYBACK_NONCE_ALPHABET.length)
            } else {
                random.nextInt(CONTENT_PLAYBACK_NONCE_ALPHABET.length)
            }
            stringBuilder.append(CONTENT_PLAYBACK_NONCE_ALPHABET[index])
        }

        return stringBuilder.toString()
    }
}
