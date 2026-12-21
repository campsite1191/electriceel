package com.campsite1191.cove.ui.common

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Handler
import android.util.DisplayMetrics
import android.util.Log
import android.view.View
import androidx.core.content.ContextCompat
import androidx.leanback.app.BackgroundManager
import com.bumptech.glide.Glide
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.request.target.SimpleTarget
import com.bumptech.glide.request.transition.Transition
import com.campsite1191.cove.R
import com.campsite1191.cove.sharedutils.helpers.Helpers
import com.campsite1191.cove.smartyoutubetv2.common.app.models.data.Video
import com.campsite1191.cove.ui.modern.common.ModernGradientDrawable
import com.campsite1191.cove.util.ViewUtil

class UriBackgroundManager(private val activity: Activity) {
    private var backgroundURI: Uri? = null
    private var defaultBackground: Drawable? = null
    private val metrics = DisplayMetrics()
    private lateinit var backgroundTask: Runnable
    private var backgroundManager: BackgroundManager? = null
    private val handler = Handler()
    private var backgroundColor = -1
    /**
     * The last background's load (see #showBackground), stopped when the activity goes (see #onDestroy)
     */
    private var backgroundTarget: SimpleTarget<Bitmap>? = null

    init {
        prepareBackgroundManager()
        setDefaultBackground()
    }

    private fun prepareBackgroundManager() {
        // Read before the background manager takes the window over
        defaultBackground = windowGradient()
        backgroundManager = BackgroundManager.getInstance(activity)
        backgroundManager!!.attach(activity.window)

        if (defaultBackground == null) {
            defaultBackground = ContextCompat.getDrawable(activity, Helpers.getThemeAttr(activity, R.attr.shelfBackground))
        }
        backgroundTask = UpdateBackgroundTask()
        activity.windowManager.defaultDisplay.getMetrics(metrics)
    }

    /**
     * A gradient color scheme of the modern and hybrid skins: the gradient the window was given, as it is (see
     * ModernColorScheme.apply). Not one made again: a screen only the classic look has takes it dark, its text being the
     * classic one (see ModernColorScheme.applyToClassicScreen). Null for the other schemes and skins.
     */
    private fun windowGradient(): Drawable? {
        val window = activity.window.decorView.background

        if (window !is ModernGradientDrawable || window.constantState == null) {
            return null
        }

        return window.constantState!!.newDrawable()
    }

    private fun startBackgroundTimer(backgroundURI: Uri) {
        this.backgroundURI = backgroundURI
        handler.removeCallbacks(backgroundTask)
        handler.postDelayed(backgroundTask, BACKGROUND_UPDATE_DELAY_MS)
    }

    fun startBackgroundTimer(bgImageUrl: String?) {
        if (bgImageUrl != null) {
            startBackgroundTimer(Uri.parse(bgImageUrl))
        }
    }

    fun setBackgroundFrom(item: Video?) {
        // Selectively change background picture
    }

    fun onStart() {
        if (backgroundURI != null) {
            showBackground(backgroundURI.toString())
        } else if (backgroundColor != -1) {
            setBackgroundColor(backgroundColor)
        } else {
            setDefaultBackground()
        }
    }

    fun onStop() {
        backgroundManager!!.release()
    }

    fun onDestroy() {
        handler.removeCallbacks(backgroundTask)
        backgroundManager = null

        val target = backgroundTarget
        if (target != null) {
            // Not the activity's Glide: it throws once the activity is destroyed. The application's finds the load wherever it is.
            Glide.with(activity.applicationContext).clear(target)
            backgroundTarget = null
        }
    }

    fun removeBackground() {
        backgroundManager!!.setDrawable(null)
    }

    fun setDefaultBackground() {
        backgroundManager!!.setDrawable(defaultBackground)
    }

    fun setBackgroundColor(color: Int) {
        backgroundColor = color
        backgroundManager!!.setColor(color)
    }

    private inner class UpdateBackgroundTask : Runnable {
        override fun run() {
            val uri = backgroundURI
            if (uri != null) {
                showBackground(uri.toString())
            }
        }
    }

    fun getBackgroundManager(): BackgroundManager? {
        return backgroundManager
    }

    fun showBackground(uri: String?) {
        // Destroyed (see #onDestroy): nothing to show it on, and the activity's Glide would throw
        if (backgroundManager == null) {
            return
        }

        val videoView: View? = activity.findViewById(R.id.video_surface)

        if (videoView != null) {
            videoView.visibility = if (uri == null) View.VISIBLE else View.INVISIBLE
        }

        if (uri == null) {
            // The video plays: its surface shows, still covered till its first frame (see #uncoverSurface)
            removeBackground()
            return
        }

        // The image shows where the video was: the surface is hidden, its cover goes with it
        setSurfaceCovered(false, 0)

        // Capped (see MAX_BACKGROUND_WIDTH), the aspect kept: up to 1080p's width the size is the window's, as before
        val width = Math.min(metrics.widthPixels, MAX_BACKGROUND_WIDTH)
        val height = Math.max(1, Math.round(width * metrics.heightPixels.toFloat() / metrics.widthPixels))

        val options: RequestOptions = ViewUtil.glideOptions()
            .centerCrop()
            .error(defaultBackground)

        backgroundTarget = Glide.with(activity)
            .asBitmap()
            .load(uri)
            .apply(options)
            .into(object : SimpleTarget<Bitmap>(width, height) {
                override fun onResourceReady(resource: Bitmap, transition: Transition<in Bitmap>?) {
                    // The bitmap may come after the activity went: its callback was already on its way (CX17FXZW #20, 0.8 s after
                    // a video that couldn't play closed the player)
                    val manager = backgroundManager
                    if (manager != null) {
                        manager.setBitmap(resource)
                    }
                }
            })
    }

    fun showBackgroundColor(colorResId: Int) {
        try {
            showBackgroundColorInternal(colorResId)
        } catch (e: NullPointerException) {
            // Likely caused by OOM in View.setVisibility
            Log.w(TAG, "showBackgroundColor: NPE swallowed", e)
        }
    }

    private fun showBackgroundColorInternal(colorResId: Int) {
        val videoView: View? = activity.findViewById(R.id.video_surface)

        if (colorResId == -1) {
            if (videoView != null) {
                videoView.visibility = View.VISIBLE
            }

            setSurfaceCovered(false, 0)
            removeBackground()
            return
        }

        val color = ContextCompat.getColor(activity, colorResId)

        // The surface shown (a video's): covered in the color, not hidden. A hidden surface is destroyed, and the player's decoder with
        // it, which a stop keeps for the next video (see ExoPlayerController#resetPlayerState): every next video made its video decoder
        // anew. One hidden already (no video track, a background image) stays so.
        if (videoView != null && videoView.visibility == View.VISIBLE && !setSurfaceCovered(true, color)) {
            videoView.visibility = View.INVISIBLE
        }

        backgroundManager?.setColor(color)
    }

    /**
     * The video's first frame is shown: the last frame of the one before isn't under its cover any more (see #showBackgroundColor)
     */
    fun uncoverSurface() {
        setSurfaceCovered(false, 0)
    }

    /**
     * @return whether the player's layout has the cover (see lb_playback_fragment)
     */
    private fun setSurfaceCovered(covered: Boolean, color: Int): Boolean {
        val cover: View? = activity.findViewById(R.id.video_surface_cover)

        if (cover == null) {
            return false
        }

        if (covered) {
            cover.setBackgroundColor(color)
        }

        cover.visibility = if (covered) View.VISIBLE else View.GONE

        return true
    }

    private companion object {
        private val TAG = UriBackgroundManager::class.java.simpleName
        private const val BACKGROUND_UPDATE_DELAY_MS = 300L

        /**
         * The widest the background is decoded at. Its source is a thumbnail, so on a 4K screen it is only upscaled anyway,
         * at four times the memory of a full panel bitmap (33 MB against 8 MB).
         */
        private const val MAX_BACKGROUND_WIDTH = 1920
    }
}
