package com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod.surface

import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.SurfaceView
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.leanback.app.PlaybackSupportFragment
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.AspectRatioFrameLayout.ResizeMode
import androidx.media3.ui.SubtitleView
import com.liskovsoft.sharedutils.helpers.Helpers
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerEngine
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData
import com.liskovsoft.smartyoutubetv2.tv.R
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil

/**
 * Subclass of [PlaybackSupportFragment] that is responsible for providing a [SurfaceView]
 * and rendering video.
 */
open class SurfacePlaybackFragment : PlaybackSupportFragment() {
    private var videoSurfaceWrapper: SurfaceWrapper? = null
    private var videoSurfaceRoot: AspectRatioFrameLayout? = null

    /**
     * The video zoom in percents, 100 for none: Media3's AspectRatioFrameLayout is final and has no zoom, so the zoom is the
     * surface root's scale instead (its center is the pivot).
     */
    private var zoomPercents = 100
    private var leanbackSubtitles: SubtitleView? = null
    private var subtitlesPadding = 0
    private var backgroundResId = 0
    private var aspectRatio = 0f
    private var pixelRatio = 1.0f
    private var videoAspectRatio = 0f

    /**
     * HDR/Dolby Vision playback stays on the direct SurfaceView path: no TextureView (see #setHdrPlayback).
     */
    private var hdrPlayback = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
    ): View {
        val root = super.onCreateView(inflater, container, savedInstanceState) as ViewGroup?
            ?: throw IllegalStateException("Can't create root of SurfacePlaybackFragment")
        videoSurfaceRoot = root.findViewById(R.id.surface_root)

        if (isComposeSurface()) {
            // The skin's surface is a Compose PlayerSurface: it owns the SurfaceView/TextureView and attaches it
            onComposeSurfaceCreated(videoSurfaceRoot!!)
        } else {
            videoSurfaceWrapper =
                if (!hdrPlayback && PlayerTweaksData.instance(context).isTextureViewEnabled()) {
                    TextureViewWrapper(requireContext(), root)
                } else {
                    SurfaceViewWrapper(requireContext(), root)
                }
            videoSurfaceRoot!!.addView(videoSurfaceWrapper!!.getSurfaceView(), 0)
        }

        videoSurfaceRoot!!.setAspectRatioListener { _, _, _ -> scaleIfNeeded() }
        leanbackSubtitles = root.findViewById(R.id.leanback_subtitles)
        subtitlesPadding = leanbackSubtitles!!.paddingLeft
        setBackgroundType(BG_LIGHT)
        return root
    }

    override fun onVideoSizeChanged(width: Int, height: Int) {
        videoAspectRatio = width.toFloat() / height
        videoSurfaceRoot!!.setAspectRatio(calculateAspectRatio())
    }

    /**
     * Whether the surface is a Compose PlayerSurface (see ModernVideoSurface), hosted by the skin:
     * the fragment no longer creates or swaps the SurfaceView/TextureView itself then.
     */
    protected open fun isComposeSurface(): Boolean {
        return false
    }

    /**
     * Adds the Compose surface to the surface root (see SurfacePlaybackFragment#isComposeSurface).
     */
    protected open fun onComposeSurfaceCreated(surfaceRoot: ViewGroup) {
    }

    /**
     * The surface type the Compose surface should use changed: HDR, rotation or flip.
     */
    protected open fun onComposeSurfaceTypeChanged() {
    }

    /**
     * HDR/Dolby Vision playback: the direct SurfaceView path is in use (see #setHdrPlayback).
     */
    protected open fun isHdrPlayback(): Boolean {
        return hdrPlayback
    }

    /**
     * The aspect ratio frame the surface (and its rotation, zoom and flip) lives in.
     */
    protected open fun getSurfaceRootView(): View? {
        return videoSurfaceRoot
    }

    /**
     * Returns the surface view.
     */
    open fun getSurfaceView(): View? {
        return videoSurfaceWrapper?.getSurfaceView()
    }

    /**
     * Hidden with no video track (audio only, see PlayerData#setVideoOff): a surface keeps its last frame on the screen otherwise, a
     * still picture for as long as the audio plays
     */
    protected open fun setSurfaceVisible(visible: Boolean) {
        videoSurfaceWrapper?.getSurfaceView()?.visibility = if (visible) View.VISIBLE else View.INVISIBLE
    }

    override fun onDestroyView() {
        videoSurfaceWrapper = null
        videoSurfaceRoot = null
        super.onDestroyView()
    }

    /**
     * HDR and Dolby Vision playback: keep the video on the direct SurfaceView path (no TextureView), which passes HDR/DV to the
     * display as it is. If the view was made on a TextureView (see PlayerTweaksData#isTextureViewEnabled, rotation), the surface is
     * swapped and the engine restarted once, after the current player callback returns.
     */
    open fun setHdrPlayback(hdr: Boolean) {
        hdrPlayback = hdr

        if (isComposeSurface()) {
            // The Compose surface just switches its surface type: HDR stays on the direct SurfaceView path
            onComposeSurfaceTypeChanged()
            return
        }

        if (!hdr || videoSurfaceRoot == null || view == null || videoSurfaceWrapper !is TextureViewWrapper) {
            return
        }

        videoSurfaceRoot!!.post { switchToSurfaceView() }
    }

    private fun switchToSurfaceView() {
        val surfaceRoot = videoSurfaceRoot
        if (!hdrPlayback || surfaceRoot == null || view == null
            || videoSurfaceWrapper !is TextureViewWrapper
        ) {
            return
        }

        surfaceRoot.removeView(videoSurfaceWrapper!!.getSurfaceView())
        videoSurfaceWrapper = SurfaceViewWrapper(requireContext(), view as ViewGroup)
        surfaceRoot.addView(videoSurfaceWrapper!!.getSurfaceView(), 0)
        // The TextureView's transforms don't apply to the direct SurfaceView path
        surfaceRoot.rotation = 0f
        surfaceRoot.scaleX = 1f
        surfaceRoot.scaleY = 1f

        (this as PlayerEngine).restartEngine()
    }

    /** Returns the [ResizeMode]. */
    protected open fun getResize(): @ResizeMode Int {
        return videoSurfaceRoot!!.resizeMode
    }

    /**
     * Sets the [ResizeMode].
     *
     * @param resizeMode The [ResizeMode].
     */
    protected open fun setResize(resizeMode: @ResizeMode Int) {
        videoSurfaceRoot!!.resizeMode = resizeMode
    }

    protected open fun setZoom(percents: Int) {
        zoomPercents = percents
        val scale = if (percents > 0) percents / 100f else 1f
        videoSurfaceRoot!!.scaleX = scale
        videoSurfaceRoot!!.scaleY = scale
    }

    protected open fun setAspect(aspectRatio: Float) {
        this.aspectRatio = aspectRatio
        videoSurfaceRoot!!.setAspectRatio(calculateAspectRatio())
    }

    protected open fun setRotation(angle: Int) {
        val surfaceRoot = videoSurfaceRoot!!
        if (Helpers.floatEquals(surfaceRoot.rotation, angle.toFloat()) || (videoSurfaceWrapper == null && !isComposeSurface())) {
            return
        }

        if (isComposeSurface()) {
            // The surface type follows the rotation (TextureView), unless HDR keeps the direct path
            surfaceRoot.rotation = angle.toFloat()
            onComposeSurfaceTypeChanged()
            return
        }

        if (videoSurfaceWrapper is TextureViewWrapper || hdrPlayback) {
            // HDR/DV stays on the direct SurfaceView path: don't replace it with a TextureView
            surfaceRoot.rotation = angle.toFloat()
        } else {
            surfaceRoot.removeView(videoSurfaceWrapper!!.getSurfaceView())
            videoSurfaceWrapper = TextureViewWrapper(requireContext(), view as ViewGroup)
            surfaceRoot.addView(videoSurfaceWrapper!!.getSurfaceView(), 0)
            surfaceRoot.rotation = angle.toFloat()

            (this as PlayerEngine).restartEngine()
        }
    }

    protected open fun setFlipEnabled(enabled: Boolean) {
        val scaleX = if (enabled) -1f else 1f
        val surfaceRoot = videoSurfaceRoot!!

        if (Helpers.floatEquals(surfaceRoot.scaleX, scaleX) || (videoSurfaceWrapper == null && !isComposeSurface())) {
            return
        }

        if (isComposeSurface()) {
            // The surface type follows the flip (TextureView), unless HDR keeps the direct path
            surfaceRoot.scaleX = scaleX
            onComposeSurfaceTypeChanged()
            return
        }

        if (videoSurfaceWrapper is TextureViewWrapper || hdrPlayback) {
            // HDR/DV stays on the direct SurfaceView path: don't replace it with a TextureView
            surfaceRoot.scaleX = scaleX
        } else {
            surfaceRoot.removeView(videoSurfaceWrapper!!.getSurfaceView())
            videoSurfaceWrapper = TextureViewWrapper(requireContext(), view as ViewGroup)
            surfaceRoot.addView(videoSurfaceWrapper!!.getSurfaceView(), 0)
            surfaceRoot.scaleX = scaleX

            (this as PlayerEngine).restartEngine()
        }
    }

    private fun scaleIfNeeded() {
        val wrapper = videoSurfaceWrapper
        if (wrapper !is TextureViewWrapper) {
            return
        }

        val surfaceRoot = videoSurfaceRoot!!

        if (surfaceRoot.width == 0 || surfaceRoot.height == 0) {
            return
        }

        val angle = surfaceRoot.rotation

        val width: Int
        val height: Int

        if (Helpers.floatEquals(angle, 90f) || Helpers.floatEquals(angle, 270f)) {
            val ratio = surfaceRoot.width / surfaceRoot.height.toFloat()

            width = surfaceRoot.height
            height = (surfaceRoot.height / ratio).toInt()
        } else {
            width = surfaceRoot.width
            height = surfaceRoot.height
        }

        // https://stackoverflow.com/questions/52196362/how-resize-textureview-to-fullscreen-when-rotation-90
        val textureView = wrapper.getSurfaceView()
        val params = textureView.layoutParams as FrameLayout.LayoutParams
        params.width = width
        params.height = height
        params.gravity = Gravity.CENTER
        textureView.layoutParams = params
    }

    protected open fun setPixelRatio(pixelRatio: Float) {
        this.pixelRatio = pixelRatio
    }

    /**
     * Setup player's background used when controls are showed.
     * @param resId background
     */
    protected open fun setBackgroundResource(resId: Int) {
        if (resId <= 0 || backgroundResId == resId) {
            return
        }

        val backgroundView = Helpers.getField(this, "mBackgroundView") as View?

        if (backgroundView != null) {
            backgroundView.setBackgroundResource(resId)
            backgroundResId = resId
        }
    }

    protected open fun setGravity(gravity: Int) {
        ViewUtil.setGravity(videoSurfaceRoot, gravity)

        scaleSubtitles(gravity)
    }

    private fun scaleSubtitles(gravity: Int) {
        if ((gravity and Gravity.START) == Gravity.START) {
            scaleSubtitles(scaleSubsWidth(), scaleSubsPadding(), Gravity.START)
        } else if ((gravity and Gravity.END) == Gravity.END) {
            scaleSubtitles(scaleSubsWidth(), scaleSubsPadding(), Gravity.END)
        } else if ((gravity and Gravity.CENTER) == Gravity.CENTER) {
            scaleSubtitles(ViewGroup.LayoutParams.MATCH_PARENT, subtitlesPadding, Gravity.CENTER)
        }
    }

    private fun scaleSubtitles(width: Int, padding: Int, gravity: Int) {
        ViewUtil.setWidth(leanbackSubtitles, width)
        ViewUtil.setPadding(leanbackSubtitles, padding)
        ViewUtil.setGravity(leanbackSubtitles, gravity)
    }

    private fun scaleSubsWidth(): Int {
        val parent = leanbackSubtitles!!.parent as View
        return parent.width / 100 * calculateZoom()
    }

    private fun scaleSubsPadding(): Int {
        return subtitlesPadding / 100 * calculateZoom()
    }

    private fun calculateZoom(): Int {
        val parent = leanbackSubtitles!!.parent as View
        val widthRatio = videoSurfaceRoot!!.width * 100 / parent.width
        return zoomPercents * widthRatio / 100
    }

    private fun calculateAspectRatio(): Float {
        return (if (aspectRatio == 0f) videoAspectRatio else aspectRatio) * pixelRatio
    }
}
