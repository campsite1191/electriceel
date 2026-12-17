package com.liskovsoft.mediaserviceinterfaces

import com.liskovsoft.mediaserviceinterfaces.data.Command
import io.reactivex.Observable

@JvmSuppressWildcards
interface RemoteControlService {
    fun getPairingCode(): String?

    /**
     * Pairs a sender that made its own pairing code (a DIAL launch) with this screen
     *
     * @return true when the code was accepted
     */
    fun registerPairingCode(pairingCode: String?): Boolean

    // RxJava interfaces
    fun getPairingCodeObserve(): Observable<String?>
    fun getCommandObserve(): Observable<Command>
    fun postStartPlayingObserve(videoId: String?, positionMs: Long, durationMs: Long, state: Int): Observable<Void>
    fun postStateChangeObserve(positionMs: Long, durationMs: Long, state: Int): Observable<Void>
    fun postVolumeChangeObserve(volume: Int): Observable<Void>
    fun postSubtitleChangeObserve(vssId: String?, languageCodee: String?): Observable<Void>
    fun resetDataObserve(): Observable<Void>

    companion object {
        const val STATE_PLAYING = 1
        const val STATE_PAUSED = 2
        const val STATE_IDLE = 3
    }
}
