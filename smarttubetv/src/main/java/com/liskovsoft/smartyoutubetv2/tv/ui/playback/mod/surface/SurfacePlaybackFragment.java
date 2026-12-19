package com.liskovsoft.smartyoutubetv2.tv.ui.playback.mod.surface;

import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import androidx.leanback.app.PlaybackSupportFragment;
import androidx.media3.ui.AspectRatioFrameLayout;
import androidx.media3.ui.AspectRatioFrameLayout.ResizeMode;
import androidx.media3.ui.SubtitleView;
import com.liskovsoft.sharedutils.helpers.Helpers;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.manager.PlayerEngine;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerData;
import com.liskovsoft.smartyoutubetv2.common.prefs.PlayerTweaksData;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

/**
 * Subclass of {@link PlaybackSupportFragment} that is responsible for providing a {@link SurfaceView}
 * and rendering video.
 */
public class SurfacePlaybackFragment extends PlaybackSupportFragment {
    private SurfaceWrapper mVideoSurfaceWrapper;
    private AspectRatioFrameLayout mVideoSurfaceRoot;
    /**
     * The video zoom in percents, 100 for none: Media3's AspectRatioFrameLayout is final and has no zoom, so the zoom is the
     * surface root's scale instead (its center is the pivot).
     */
    private int mZoomPercents = 100;
    private SubtitleView mLeanbackSubtitles;
    private int mSubtitlesPadding;
    private int mBackgroundResId;
    private float mAspectRatio;
    private float mPixelRatio = 1.0f;
    private float mVideoAspectRatio;
    /**
     * HDR/Dolby Vision playback stays on the direct SurfaceView path: no TextureView (see #setHdrPlayback).
     */
    private boolean mIsHdrPlayback;

    @Override
    public View onCreateView(
            LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        ViewGroup root = (ViewGroup) super.onCreateView(inflater, container, savedInstanceState);
        if (root == null) {
            throw new IllegalStateException("Can't create root of SurfacePlaybackFragment");
        }
        mVideoSurfaceRoot = root.findViewById(com.liskovsoft.smartyoutubetv2.tv.R.id.surface_root);

        if (isComposeSurface()) {
            // The skin's surface is a Compose PlayerSurface: it owns the SurfaceView/TextureView and attaches it
            onComposeSurfaceCreated(mVideoSurfaceRoot);
        } else {
            mVideoSurfaceWrapper = (!mIsHdrPlayback && PlayerTweaksData.instance(getContext()).isTextureViewEnabled()) ?
                    new TextureViewWrapper(getContext(), root) : new SurfaceViewWrapper(getContext(), root);
            mVideoSurfaceRoot.addView(mVideoSurfaceWrapper.getSurfaceView(), 0);
        }

        mVideoSurfaceRoot.setAspectRatioListener((targetAspectRatio, naturalAspectRatio, aspectRatioMismatch) -> scaleIfNeeded());
        mLeanbackSubtitles = root.findViewById(com.liskovsoft.smartyoutubetv2.tv.R.id.leanback_subtitles);
        mSubtitlesPadding = mLeanbackSubtitles.getPaddingLeft();
        setBackgroundType(PlaybackSupportFragment.BG_LIGHT);
        return root;
    }

    @Override
    protected void onVideoSizeChanged(int width, int height) {
        mVideoAspectRatio = ((float) width) / height;
        mVideoSurfaceRoot.setAspectRatio(calculateAspectRatio());
    }

    /**
     * Whether the surface is a Compose PlayerSurface (see ModernVideoSurface), hosted by the skin:
     * the fragment no longer creates or swaps the SurfaceView/TextureView itself then.
     */
    protected boolean isComposeSurface() {
        return false;
    }

    /**
     * Adds the Compose surface to the surface root (see SurfacePlaybackFragment#isComposeSurface).
     */
    protected void onComposeSurfaceCreated(ViewGroup surfaceRoot) {
    }

    /**
     * The surface type the Compose surface should use changed: HDR, rotation or flip.
     */
    protected void onComposeSurfaceTypeChanged() {
    }

    /**
     * HDR/Dolby Vision playback: the direct SurfaceView path is in use (see #setHdrPlayback).
     */
    protected boolean isHdrPlayback() {
        return mIsHdrPlayback;
    }

    /**
     * The aspect ratio frame the surface (and its rotation, zoom and flip) lives in.
     */
    protected View getSurfaceRootView() {
        return mVideoSurfaceRoot;
    }

    /**
     * Returns the surface view.
     */
    public View getSurfaceView() {
        return mVideoSurfaceWrapper != null ? mVideoSurfaceWrapper.getSurfaceView() : null;
    }

    /**
     * Hidden with no video track (audio only, see PlayerData#setVideoOff): a surface keeps its last frame on the screen otherwise, a
     * still picture for as long as the audio plays
     */
    protected void setSurfaceVisible(boolean visible) {
        if (mVideoSurfaceWrapper != null) {
            mVideoSurfaceWrapper.getSurfaceView().setVisibility(visible ? View.VISIBLE : View.INVISIBLE);
        }
    }

    @Override
    public void onDestroyView() {
        mVideoSurfaceWrapper = null;
        mVideoSurfaceRoot = null;
        super.onDestroyView();
    }

    /**
     * HDR and Dolby Vision playback: keep the video on the direct SurfaceView path (no TextureView), which passes HDR/DV to the
     * display as it is. If the view was made on a TextureView (see PlayerTweaksData#isTextureViewEnabled, rotation), the surface is
     * swapped and the engine restarted once, after the current player callback returns.
     */
    protected void setHdrPlayback(boolean hdr) {
        mIsHdrPlayback = hdr;

        if (isComposeSurface()) {
            // The Compose surface just switches its surface type: HDR stays on the direct SurfaceView path
            onComposeSurfaceTypeChanged();
            return;
        }

        if (!hdr || mVideoSurfaceRoot == null || getView() == null || !(mVideoSurfaceWrapper instanceof TextureViewWrapper)) {
            return;
        }

        mVideoSurfaceRoot.post(this::switchToSurfaceView);
    }

    private void switchToSurfaceView() {
        if (!mIsHdrPlayback || mVideoSurfaceRoot == null || getView() == null
                || !(mVideoSurfaceWrapper instanceof TextureViewWrapper)) {
            return;
        }

        mVideoSurfaceRoot.removeView(mVideoSurfaceWrapper.getSurfaceView());
        mVideoSurfaceWrapper = new SurfaceViewWrapper(getContext(), (ViewGroup) getView());
        mVideoSurfaceRoot.addView(mVideoSurfaceWrapper.getSurfaceView(), 0);
        // The TextureView's transforms don't apply to the direct SurfaceView path
        mVideoSurfaceRoot.setRotation(0f);
        mVideoSurfaceRoot.setScaleX(1f);
        mVideoSurfaceRoot.setScaleY(1f);

        ((PlayerEngine) this).restartEngine();
    }

    /** Returns the {@link ResizeMode}. */
    protected @ResizeMode int getResize() {
        return mVideoSurfaceRoot.getResizeMode();
    }

    /**
     * Sets the {@link ResizeMode}.
     *
     * @param resizeMode The {@link ResizeMode}.
     */
    protected void setResize(@ResizeMode int resizeMode) {
        mVideoSurfaceRoot.setResizeMode(resizeMode);
    }

    protected void setZoom(int percents) {
        mZoomPercents = percents;
        float scale = percents > 0 ? percents / 100f : 1f;
        mVideoSurfaceRoot.setScaleX(scale);
        mVideoSurfaceRoot.setScaleY(scale);
    }

    protected void setAspect(float aspectRatio) {
        mAspectRatio = aspectRatio;
        mVideoSurfaceRoot.setAspectRatio(calculateAspectRatio());
    }

    protected void setRotation(int angle) {
        if (Helpers.floatEquals(mVideoSurfaceRoot.getRotation(), angle) || (mVideoSurfaceWrapper == null && !isComposeSurface())) {
            return;
        }

        if (isComposeSurface()) {
            // The surface type follows the rotation (TextureView), unless HDR keeps the direct path
            mVideoSurfaceRoot.setRotation(angle);
            onComposeSurfaceTypeChanged();
            return;
        }

        if (mVideoSurfaceWrapper instanceof TextureViewWrapper || mIsHdrPlayback) {
            // HDR/DV stays on the direct SurfaceView path: don't replace it with a TextureView
            mVideoSurfaceRoot.setRotation(angle);
        } else {
            mVideoSurfaceRoot.removeView(mVideoSurfaceWrapper.getSurfaceView());
            mVideoSurfaceWrapper = new TextureViewWrapper(getContext(), (ViewGroup) getView());
            mVideoSurfaceRoot.addView(mVideoSurfaceWrapper.getSurfaceView(), 0);
            mVideoSurfaceRoot.setRotation(angle);

            ((PlayerEngine) this).restartEngine();
        }
    }

    protected void setFlipEnabled(boolean enabled) {
        float scaleX = enabled ? -1f : 1f;

        if (Helpers.floatEquals(mVideoSurfaceRoot.getScaleX(), scaleX) || (mVideoSurfaceWrapper == null && !isComposeSurface())) {
            return;
        }

        if (isComposeSurface()) {
            // The surface type follows the flip (TextureView), unless HDR keeps the direct path
            mVideoSurfaceRoot.setScaleX(scaleX);
            onComposeSurfaceTypeChanged();
            return;
        }

        if (mVideoSurfaceWrapper instanceof TextureViewWrapper || mIsHdrPlayback) {
            // HDR/DV stays on the direct SurfaceView path: don't replace it with a TextureView
            mVideoSurfaceRoot.setScaleX(scaleX);
        } else {
            mVideoSurfaceRoot.removeView(mVideoSurfaceWrapper.getSurfaceView());
            mVideoSurfaceWrapper = new TextureViewWrapper(getContext(), (ViewGroup) getView());
            mVideoSurfaceRoot.addView(mVideoSurfaceWrapper.getSurfaceView(), 0);
            mVideoSurfaceRoot.setScaleX(scaleX);

            ((PlayerEngine) this).restartEngine();
        }
    }

    private void scaleIfNeeded() {
        if (!(mVideoSurfaceWrapper instanceof TextureViewWrapper)) {
            return;
        }

        if (mVideoSurfaceRoot.getWidth() == 0 || mVideoSurfaceRoot.getHeight() == 0) {
            return;
        }

        float angle = mVideoSurfaceRoot.getRotation();

        int width, height;

        if (Helpers.floatEquals(angle, 90) || Helpers.floatEquals(angle, 270)) {
            float ratio = mVideoSurfaceRoot.getWidth() / ((float) mVideoSurfaceRoot.getHeight());

            width = mVideoSurfaceRoot.getHeight();
            height = (int) (mVideoSurfaceRoot.getHeight() / ratio);
        } else {
            width = mVideoSurfaceRoot.getWidth();
            height = mVideoSurfaceRoot.getHeight();
        }

        // https://stackoverflow.com/questions/52196362/how-resize-textureview-to-fullscreen-when-rotation-90
        View textureView = mVideoSurfaceWrapper.getSurfaceView();
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) textureView.getLayoutParams();
        params.width = width;
        params.height = height;
        params.gravity = Gravity.CENTER;
        textureView.setLayoutParams(params);
    }

    protected void setPixelRatio(float pixelRatio) {
        mPixelRatio = pixelRatio;
    }

    /**
     * Setup player's background used when controls are showed.
     * @param resId background
     */
    protected void setBackgroundResource(int resId) {
        if (resId <= 0 || mBackgroundResId == resId) {
            return;
        }

        View backgroundView = (View) Helpers.getField(this, "mBackgroundView");

        if (backgroundView != null) {
            backgroundView.setBackgroundResource(resId);
            mBackgroundResId = resId;
        }
    }

    protected void setGravity(int gravity) {
        ViewUtil.setGravity(mVideoSurfaceRoot, gravity);

        scaleSubtitles(gravity);
    }

    private void scaleSubtitles(int gravity) {
        if ((gravity & Gravity.START) == Gravity.START) {
            scaleSubtitles(scaleSubsWidth(), scaleSubsPadding(), Gravity.START);
        } else if ((gravity & Gravity.END) == Gravity.END) {
            scaleSubtitles(scaleSubsWidth(), scaleSubsPadding(), Gravity.END);
        } else if ((gravity & Gravity.CENTER) == Gravity.CENTER) {
            scaleSubtitles(ViewGroup.LayoutParams.MATCH_PARENT, mSubtitlesPadding, Gravity.CENTER);
        }
    }

    private void scaleSubtitles(int width, int padding, int gravity) {
        ViewUtil.setWidth(mLeanbackSubtitles, width);
        ViewUtil.setPadding(mLeanbackSubtitles, padding);
        ViewUtil.setGravity(mLeanbackSubtitles, gravity);
    }

    private int scaleSubsWidth() {
        View parent = (View) mLeanbackSubtitles.getParent();
        return parent.getWidth() / 100 * calculateZoom();
    }

    private int scaleSubsPadding() {
        return mSubtitlesPadding / 100 * calculateZoom();
    }

    private int calculateZoom() {
        View parent = (View) mLeanbackSubtitles.getParent();
        int widthRatio = mVideoSurfaceRoot.getWidth() * 100 / parent.getWidth();
        return mZoomPercents * widthRatio / 100;
    }

    private float calculateAspectRatio() {
        return (mAspectRatio == 0 ? mVideoAspectRatio : mAspectRatio) * mPixelRatio;
    }
}
