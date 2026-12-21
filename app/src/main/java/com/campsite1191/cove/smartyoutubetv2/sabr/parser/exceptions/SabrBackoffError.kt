package com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions

/**
 * The server told us to back off, honor it instead of re-requesting
 * immediately - otherwise we burn exactly the waiting period the server asked for.
 */
open class SabrBackoffError(
    @JvmField val backoffMs: Int
) : SabrStreamError(String.format("Server asked to back off for %s ms", backoffMs))
