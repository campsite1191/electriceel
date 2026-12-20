package com.campsite1191.cove.smartyoutubetv2.sabr.parser.exceptions

import com.campsite1191.cove.smartyoutubetv2.sabr.parser.parts.PoTokenStatusSabrPart.PoTokenStatus

/**
 * The server won't send media past its grace period (about a minute) with this poToken. It requires attestation
 * (StreamProtectionStatus ATTESTATION_REQUIRED): the one sent is invalid, or none was sent. Or the attestation is still pending
 * (ATTESTATION_PENDING) and it stopped sending media (see SabrStream#onResponseEnd).
 */
open class PoTokenError(
    /**
     * INVALID when a poToken was sent, MISSING when none was. PENDING and PENDING_MISSING likewise, its attestation pending.
     */
    @JvmField val status: PoTokenStatus
) : SabrStreamError(getMessage(status)) {
    companion object {
        private fun getMessage(status: PoTokenStatus): String {
            return if (status == PoTokenStatus.INVALID) {
                "SABR server rejected the poToken"
            } else if (status == PoTokenStatus.PENDING || status == PoTokenStatus.PENDING_MISSING) {
                "SABR server stopped sending media pending the poToken's attestation"
            } else {
                "SABR server requires a poToken"
            }
        }
    }
}
