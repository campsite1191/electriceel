package com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.Nullable;

import com.liskovsoft.mediaserviceinterfaces.data.MediaItem;
import com.liskovsoft.smartyoutubetv2.common.app.models.playback.controllers.VideoLoaderController;
import com.liskovsoft.smartyoutubetv2.common.misc.ScreensaverManager;
import com.liskovsoft.smartyoutubetv2.common.misc.Skins;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.prefs.AiSListFilterData;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.presenter.VideoCardPresenter;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernColorScheme;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernIcons;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTheme;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTiles;
import com.liskovsoft.smartyoutubetv2.tv.ui.widgets.embedplayer.EmbedPlayerView;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

/**
 * Tile of a video, a playlist, a channel or a tab of a channel's page.<br/>
 * Rounded thumbnail (circle for channels) with duration badge and resume bar, title and two metadata lines.
 * A tab is YouTube's tile: its icon and its name in it, nothing below.
 * The focus ring and the playlist stack are drawn outside of the thumbnail bounds.
 */
public class ModernVideoCard extends LinearLayout implements ScreensaverManager.DimListener {
    public static final int KIND_VIDEO = 0;
    public static final int KIND_PLAYLIST = 1;
    public static final int KIND_CHANNEL = 2;
    public static final int KIND_TAB = 3;
    private static final long PREVIEW_START_DELAY_MS = 2_000;
    private static final long PREVIEW_STOP_DELAY_MS = 500;
    private final Paint mRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mStackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF mRect = new RectF();
    private final Path mStackPath = new Path();
    private float mRingInset;
    private float mRingRadius;
    private float mThumbRadius;
    private float mRingAlpha;
    private ValueAnimator mRingAnimator;
    private FrameLayout mThumbFrame;
    private ImageView mThumb;
    private View mDurationBox;
    private ImageView mDurationIcon;
    private TextView mDuration;
    private View mResume;
    private View mResumeProgress;
    private final Rect mTitleClip = new Rect();
    private TextView mTitle;
    private TextView mLine1;
    private LinearLayout mLine2Container;
    private TextView mLabel;
    private TextView mLine2;
    private View mTab;
    private ImageView mTabIcon;
    private TextView mTabTitle;
    private int mPrimaryColor;
    private int mSecondaryColor;
    private int mTitleBottom;
    private CardMetadata mMeta;
    private float mProgress;
    private int mKind = KIND_VIDEO;
    private int mChannelSize;
    private int mTabWidth;
    private int mTabHeight;
    private Video mVideo;
    private int mPreviewType = MainUIData.CARD_PREVIEW_DISABLED;
    private boolean mMultilineTitle = true;
    private boolean mTitleAutoScroll;
    private EmbedPlayerView mPreviewPlayer;
    private final Runnable mStartPreview = this::startPreview;
    private final Runnable mPrefetch = this::prefetch;
    private OnThumbSizeChangedListener mThumbSizeListener;

    /**
     * The host sizes the card (see ModernRowsView/ModernGridView): its image is to be loaded at the new size, e.g. the bigger
     * one of a shelf that takes the focus.
     */
    public interface OnThumbSizeChangedListener {
        void onThumbSizeChanged();
    }

    public ModernVideoCard(Context context) {
        super(context);
    }

    public ModernVideoCard(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public ModernVideoCard(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
    }

    public static int kindOf(Video video) {
        // A channel too, which opens a tab of its page: no avatar of its own
        if (video.channelTab != MediaItem.CHANNEL_TAB_NONE) {
            return KIND_TAB;
        }

        // Channels section with the old look: the channels are items of the uploads group.
        // Blocked channels section: also a channel blocked by its name alone, without the id (the same round tile as the others).
        if (video.isChannel() || !video.hasVideo() && (video.belongsToChannelUploads() || video.belongsToBlockedChannels())) {
            return KIND_CHANNEL;
        }

        if (!video.hasVideo() && (video.hasPlaylist() || video.isPlaylistAsChannel() || video.isMix())) {
            return KIND_PLAYLIST;
        }

        return KIND_VIDEO;
    }

    @Override
    protected void onFinishInflate() {
        super.onFinishInflate();

        setWillNotDraw(false);

        mThumbFrame = findViewById(R.id.modern_card_thumb_frame);
        mThumb = findViewById(R.id.modern_card_thumb);
        mDurationBox = findViewById(R.id.modern_card_duration_box);
        mDurationIcon = findViewById(R.id.modern_card_duration_icon);
        mDuration = findViewById(R.id.modern_card_duration);
        mResume = findViewById(R.id.modern_card_resume);
        mResumeProgress = findViewById(R.id.modern_card_resume_progress);
        mResumeProgress.setBackgroundColor(ModernColorScheme.accent(getContext()));
        mTitle = findViewById(R.id.modern_card_title);
        mLine1 = findViewById(R.id.modern_card_line1);
        mLine2Container = findViewById(R.id.modern_card_line2_container);
        mLabel = findViewById(R.id.modern_card_label);
        mLine2 = findViewById(R.id.modern_card_line2);
        mTab = findViewById(R.id.modern_card_tab);
        mTabIcon = findViewById(R.id.modern_card_tab_icon);
        mTabTitle = findViewById(R.id.modern_card_tab_title);

        mPrimaryColor = ModernColorScheme.textPrimary(getContext());
        mSecondaryColor = ModernColorScheme.textSecondary(getContext());
        mTitleBottom = getResources().getDimensionPixelSize(R.dimen.modern_tile_title_bottom);

        mRingPaint.setStyle(Paint.Style.STROKE);
        mRingPaint.setStrokeWidth(getResources().getDimension(R.dimen.modern_focus_ring_width));
        mRingPaint.setColor(ModernColorScheme.focusRing(getContext()));
        mRingInset = getResources().getDimension(R.dimen.modern_focus_ring_inset);
        mRingRadius = getResources().getDimension(R.dimen.modern_focus_ring_radius);
        mThumbRadius = getResources().getDimension(R.dimen.modern_tile_thumb_radius);
        mChannelSize = ModernTiles.size(getContext(), R.dimen.modern_channel_tile_size);
        mTabWidth = ModernTiles.size(getContext(), R.dimen.modern_tab_tile_width);
        mTabHeight = ModernTiles.size(getContext(), R.dimen.modern_tab_tile_height);
        mStackPaint.setColor(ModernColorScheme.surface20(getContext()));

        // The marquee view adds its own vertical padding: keep the measured title layout
        mTitle.setPadding(0, 0, 0, mTitleBottom);

        applyLineHeight(mTitle, getResources().getDimensionPixelSize(R.dimen.modern_tile_title_line_height));
        clipThumbnail();
    }

    public ImageView getThumbView() {
        return mThumb;
    }

    public int getKind() {
        return mKind;
    }

    /**
     * Inline preview of the focused video (SmartTube "card preview" setting).
     */
    public void setPreviewType(int previewType) {
        mPreviewType = previewType;
    }

    /**
     * Card text settings: title on two lines (like the reference) or one,
     * a one line title that doesn't fit scrolls while the card has the focus (at the card text scroll speed).
     */
    public void setTitleOptions(boolean multiline, boolean autoScroll, float scrollSpeed) {
        mMultilineTitle = multiline;
        mTitleAutoScroll = autoScroll;
        ViewUtil.setTextScrollSpeed(mTitle, scrollSpeed); // card text scroll speed setting
    }

    /**
     * UI tweak setting: square thumbnails (and focus ring) when rounded corners are off.
     */
    public void setRoundedCorners(boolean rounded) {
        float thumbRadius = rounded ? getResources().getDimension(R.dimen.modern_tile_thumb_radius) : 0;
        float ringRadius = rounded ? getResources().getDimension(R.dimen.modern_focus_ring_radius) : getResources().getDimension(R.dimen.modern_focus_ring_width);

        if (thumbRadius != mThumbRadius) {
            mThumbRadius = thumbRadius;
            mRingRadius = ringRadius;
            invalidateThumbOutline();
            invalidate();
        }
    }

    public void bind(Video video) {
        stopPreview(true);
        mVideo = video;
        mKind = kindOf(video);
        // As the classic channel cards: the "AI" marker before the name of a listed channel
        mTitle.setText(mKind == KIND_CHANNEL && video.aiMarkList != -1 ? VideoCardPresenter.addMark(getContext(), video.getTitle(),
                R.string.aislist_mark, AiSListFilterData.instance(getContext()).getMarkColor(video.aiMarkList), false) : video.getTitle());

        // As the classic cards: the second title shortened for a short, the markers of Hide or mark content before it
        CardMetadata meta = CardMetadata.parse(VideoCardPresenter.getSecondTitle(video));
        mMeta = meta;
        setTextOrHide(mLabel, meta.label);
        setTextOrHide(mLine2, meta.line2);
        mLine2Container.setVisibility(meta.label == null && meta.line2 == null ? View.GONE : View.VISIBLE);
        applyTextPadding();
        // The first line with the markers
        applyTextState(true);

        // The badges of the classic cards: new content, live, else the duration. No "SHORTS" one: a short is known by its shape
        mDuration.setText(video.isShorts && !video.hasNewContent && !video.isLive ? video.badge
                : VideoCardPresenter.getBadgeText(getContext(), video));

        if (VideoCardPresenter.isBadgeHighlighted(video)) {
            mDurationBox.setBackground(ModernColorScheme.liveBackground(getContext()));
        } else {
            mDurationBox.setBackgroundResource(R.drawable.modern_duration_bg);
        }
        mDurationIcon.setVisibility(mKind == KIND_PLAYLIST ? View.VISIBLE : View.GONE);
        mDurationBox.setVisibility(mKind == KIND_CHANNEL || TextUtils.isEmpty(mDuration.getText()) ? View.GONE : View.VISIBLE);

        // Count progress that very close to zero. E.g. when user closed video immediately.
        mProgress = video.percentWatched <= 0 ? 0 : Math.max(video.percentWatched, 1) / 100f;
        mResume.setVisibility(mProgress > 0 && mKind == KIND_VIDEO ? View.VISIBLE : View.GONE);

        int gravity = mKind == KIND_CHANNEL ? Gravity.CENTER_HORIZONTAL : Gravity.START;
        mTitle.setGravity(gravity);
        mLine1.setGravity(gravity | Gravity.CENTER_VERTICAL);
        mLine2Container.setGravity(gravity | Gravity.CENTER_VERTICAL);
        // The text at the start of the card whatever its own direction (the right in a right-to-left language), as on the
        // classic cards: a gravity alone aligns an English title to the left in Arabic
        int alignment = mKind == KIND_CHANNEL ? View.TEXT_ALIGNMENT_CENTER : View.TEXT_ALIGNMENT_VIEW_START;
        mTitle.setTextAlignment(alignment);
        mLine1.setTextAlignment(alignment);
        setTitleScrolling(false);
        bindTab(video);

        mStackPaint.setColor(ModernColorScheme.surface20(getContext()));
        invalidateThumbOutline();
        updateResumeProgress();
        invalidate();
    }

    /**
     * A tab of a channel's page: its icon and its name in the tile, no text below (a recycled card of another kind has it again).
     */
    private void bindTab(Video video) {
        boolean isTab = mKind == KIND_TAB;
        mTab.setVisibility(isTab ? View.VISIBLE : View.GONE);
        mTitle.setVisibility(isTab ? View.GONE : View.VISIBLE);

        if (!isTab) {
            return;
        }

        mLine1.setVisibility(View.GONE);
        mLine2Container.setVisibility(View.GONE);
        mTabIcon.setImageResource(ModernIcons.forChannelTab(video.channelTab));
        mTabTitle.setText(video.getTitle());
    }

    /**
     * Playlist stack color (derived from the thumbnail).
     */
    public void setStackColor(int color) {
        mStackPaint.setColor(color);
        invalidate();
    }

    /**
     * Card size depends on the focus state of its shelf. Channels and tabs keep a fixed size.
     */
    public void setThumbSize(int width, int height) {
        if (mKind == KIND_CHANNEL) {
            width = mChannelSize;
            height = mChannelSize;
        } else if (mKind == KIND_TAB) {
            width = mTabWidth;
            height = mTabHeight;
        }

        boolean changed = mThumbFrame.getLayoutParams().width != width ||
                mThumbFrame.getLayoutParams().height != height;

        setSize(mThumbFrame, width, height);
        setSize(mTitle, width, -1);
        setSize(mLine1, width, -1);
        setSize(mLine2Container, width, -1);
        updateResumeProgress();

        if (changed && mThumbSizeListener != null) {
            mThumbSizeListener.onThumbSizeChanged();
        }
    }

    public void setOnThumbSizeChangedListener(OnThumbSizeChangedListener listener) {
        mThumbSizeListener = listener;
    }

    public Video getVideo() {
        return mVideo;
    }

    private int titleLines() {
        return mKind == KIND_CHANNEL || !mMultilineTitle ? 1 : 2;
    }

    /**
     * A one line title scrolls while the card has the focus (card text auto scroll setting).
     * Not under the dim of an idle screen (see onDimChanged).
     */
    private void setTitleScrolling(boolean scroll) {
        boolean marquee = scroll && mTitleAutoScroll && titleLines() == 1;

        if (marquee) {
            mTitle.setSingleLine(true);
            mTitle.setEllipsize(TextUtils.TruncateAt.MARQUEE);
            mTitle.setMarqueeRepeatLimit(-1);
            mTitle.setSelected(true);
        } else {
            mTitle.setSelected(false);
            mTitle.setSingleLine(false);
            mTitle.setMaxLines(titleLines());
            // A one-line title keeps the two-line height: the metadata of every card sits on the same baseline
            mTitle.setMinLines(titleLines());
            mTitle.setEllipsize(TextUtils.TruncateAt.END);
        }
    }

    public int getThumbWidth() {
        return mThumbFrame.getLayoutParams().width;
    }

    public int getThumbHeight() {
        return mThumbFrame.getLayoutParams().height;
    }

    @Override
    protected void onFocusChanged(boolean gainFocus, int direction, @Nullable android.graphics.Rect previouslyFocusedRect) {
        super.onFocusChanged(gainFocus, direction, previouslyFocusedRect);

        applyTextState(false);
        invalidate(); // the text area
        animateRing(gainFocus ? 1 : 0);
        // A tab has its name in the tile, the title below is hidden
        setTitleScrolling(gainFocus && mKind != KIND_TAB && !ScreensaverManager.isDimmed());

        if (gainFocus) {
            if (mKind == KIND_VIDEO && mVideo != null && mVideo.videoId != null) {
                if (mPreviewType != MainUIData.CARD_PREVIEW_DISABLED) {
                    Utils.postDelayed(mStartPreview, PREVIEW_START_DELAY_MS);
                } else {
                    // The inline preview loads the video itself
                    Utils.postDelayed(mPrefetch, VideoLoaderController.FOCUS_PREFETCH_DWELL_MS);
                }
            }
        } else {
            Utils.removeCallbacks(mPrefetch);
            VideoLoaderController.onFocusLeft(mVideo);
            stopPreview(false);
        }
    }

    /**
     * Under the dim of an idle screen the title of the focused card is the still one of the other cards (#203): its scrolling
     * would stop wherever it was, on one line in the hybrid skin. It scrolls again from its first letter once the dim is gone.
     * Only the title changes: the card keeps its focused look.
     */
    @Override
    public void onDimChanged(boolean isDimmed) {
        // Only the focused card's title scrolls
        if (isFocused()) {
            setTitleScrolling(!isDimmed && mKind != KIND_TAB);
        }
    }

    @Override
    public boolean performClick() {
        Utils.removeCallbacks(mPrefetch);
        stopPreview(true);
        return super.performClick();
    }

    @Override
    protected void onDetachedFromWindow() {
        Utils.removeCallbacks(mPrefetch);
        stopPreview(true);
        super.onDetachedFromWindow();
    }

    /**
     * As the classic cards (see ComplexImageView): Home, a dialog or another app stops the preview. The card keeps its focus
     * then, and the preview doesn't start again when the window gets it back.
     */
    @Override
    public void onWindowFocusChanged(boolean hasWindowFocus) {
        super.onWindowFocusChanged(hasWindowFocus);

        if (!hasWindowFocus) {
            stopPreview(false);
        }
    }

    /**
     * The focus rests on the video: its formats are fetched ahead, so it opens without waiting for them (see
     * VideoLoaderController#prefetchFocused)
     */
    private void prefetch() {
        if (mVideo != null && (hasFocus() || isFocused()) && Skins.getTraits().prefetchesFocusedVideo()) {
            VideoLoaderController.prefetchFocused(mVideo);
        }
    }

    private void startPreview() {
        // The card keeps its focus on Home: the window's is needed too.
        // In the player the fullscreen video plays: no preview, the thumbnail stays (not a black player).
        if (mVideo == null || !hasFocus() && !isFocused() || !hasWindowFocus() || !EmbedPlayerView.canOpen(getContext())) {
            return;
        }

        if (mPreviewPlayer == null) {
            mPreviewPlayer = new EmbedPlayerView(getContext());
            mPreviewPlayer.setQuality(EmbedPlayerView.QUALITY_NORMAL);
            mPreviewPlayer.setUseController(false);
            mPreviewPlayer.setMute(mPreviewType == MainUIData.CARD_PREVIEW_MUTED);
            mPreviewPlayer.setBackgroundColor(Color.BLACK);
            // Fades in once its video shows, over the thumbnail till then
            mPreviewPlayer.setFadeIn(ModernTheme.ANIM_PREVIEW_FADE_MS, ModernTheme.previewFadeInterpolator());
            // Below the duration badge and the resume bar
            mThumbFrame.addView(mPreviewPlayer, 1, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        }

        mPreviewPlayer.openVideo(mVideo);
    }

    private void stopPreview(boolean immediately) {
        Utils.removeCallbacks(mStartPreview);

        if (mPreviewPlayer == null) {
            return;
        }

        EmbedPlayerView player = mPreviewPlayer;
        mPreviewPlayer = null;

        if (immediately) {
            player.finish();
            mThumbFrame.removeView(player);
        } else {
            player.setMute(true);
            player.fadeOut(ModernTheme.ANIM_FAST_MS);
            Utils.postDelayed(() -> {
                player.finish();
                mThumbFrame.removeView(player);
            }, PREVIEW_STOP_DELAY_MS);
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        super.onLayout(changed, l, t, r, b);

        // A scrolling title draws its text moved: never past its text area (the card doesn't clip its children), so in the
        // box it stays off the edges by the padding
        int left = mTitle.getPaddingLeft();
        int right = mTitle.getWidth() - mTitle.getPaddingRight();

        if (mTitleClip.left != left || mTitleClip.right != right || mTitleClip.height() != mTitle.getHeight()) {
            mTitleClip.set(left, 0, right, mTitle.getHeight());
            mTitle.setClipBounds(mTitleClip);
        }
    }

    private void applyTextPadding() {
        mTitle.setPadding(0, 0, 0, mTitleBottom);
        mLine1.setPadding(0, 0, 0, 0);
        mLine2Container.setPadding(0, 0, 0, 0);
    }

    /**
     * The titles keep the primary color without the focus: only the ring and the row growth show it. The metadata stays
     * secondary. The markers have one shade: set once.
     */
    private void applyTextState(boolean bound) {
        mTitle.setTextColor(mPrimaryColor);
        mLine1.setTextColor(mSecondaryColor);
        mLine2.setTextColor(mSecondaryColor);
        mLabel.setTextColor(mSecondaryColor);
        mLabel.setBackgroundResource(R.drawable.modern_badge_bg);
        // A tab: its name and its icon as the title of the other tiles
        int tabColor = mPrimaryColor;
        mTabTitle.setTextColor(tabColor);
        mTabIcon.setImageTintList(ColorStateList.valueOf(tabColor));

        if (mVideo != null && mMeta != null && bound) {
            CharSequence marks = VideoCardPresenter.getMarks(getContext(), mVideo, false);
            setTextOrHide(mLine1, withMarks(marks, mMeta.line1));
        }
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);

        float left = mThumbFrame.getLeft();
        float top = mThumbFrame.getTop();
        float right = mThumbFrame.getRight();
        // Around the whole card: the thumbnail and its text area
        float bottom = mThumbFrame.getBottom();

        if (mKind == KIND_PLAYLIST) {
            drawStack(canvas, left, top, right);
        }

        if (mRingAlpha <= 0) {
            return;
        }

        float halfStroke = mRingPaint.getStrokeWidth() / 2;
        mRect.set(left - mRingInset + halfStroke, top - mRingInset + halfStroke,
                right + mRingInset - halfStroke, bottom + mRingInset - halfStroke);
        mRingPaint.setAlpha(Math.round(mRingAlpha * 255));
        float radius = mKind == KIND_CHANNEL ? mRect.width() / 2 : mRingRadius - halfStroke;
        canvas.drawRoundRect(mRect, radius, radius, mRingPaint);
    }

    private void drawStack(Canvas canvas, float left, float top, float right) {
        float inset = getResources().getDimension(R.dimen.modern_stack_inset);
        float height = getResources().getDimension(R.dimen.modern_stack_height);
        float gap = getResources().getDimension(R.dimen.modern_stack_gap);
        float radius = getResources().getDimension(R.dimen.modern_stack_radius);
        float stackBottom = top - gap;
        float stackTop = stackBottom - height;

        // Rounded only at the top
        mStackPath.reset();
        mRect.set(left + inset, stackTop, right - inset, stackTop + radius * 2);
        mStackPath.addRoundRect(mRect, new float[] {radius, radius, radius, radius, 0, 0, 0, 0}, Path.Direction.CW);
        canvas.save();
        canvas.clipRect(left + inset, stackTop, right - inset, stackBottom);
        canvas.drawPath(mStackPath, mStackPaint);
        canvas.restore();
    }

    private void animateRing(float target) {
        if (mRingAnimator != null) {
            mRingAnimator.cancel();
        }

        mRingAnimator = ValueAnimator.ofFloat(mRingAlpha, target);
        mRingAnimator.setDuration(ModernTheme.ANIM_FAST_MS);
        mRingAnimator.setInterpolator(ModernTheme.fastInterpolator());
        mRingAnimator.addUpdateListener(animation -> {
            mRingAlpha = (float) animation.getAnimatedValue();
            invalidate();
        });
        mRingAnimator.start();
    }

    private void updateResumeProgress() {
        int width = mThumbFrame.getLayoutParams() != null ? mThumbFrame.getLayoutParams().width : 0;
        ViewGroup.LayoutParams params = mResumeProgress.getLayoutParams();
        params.width = Math.round(width * Math.min(mProgress, 1f));
        mResumeProgress.setLayoutParams(params);
    }

    /**
     * Rounded (or round) thumbnail from Android 5.0, square before.
     */
    private void clipThumbnail() {
        mThumbFrame.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                if (mKind == KIND_CHANNEL) {
                    outline.setOval(0, 0, view.getWidth(), view.getHeight());
                } else {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), mThumbRadius);
                }
            }
        });
        mThumbFrame.setClipToOutline(true);
    }

    private void invalidateThumbOutline() {
        mThumbFrame.invalidateOutline();
    }

    private static void applyLineHeight(TextView view, int lineHeightPx) {
        int fontHeight = view.getPaint().getFontMetricsInt(null);
        view.setLineSpacing(lineHeightPx - fontHeight, 1f);
    }

    private static CharSequence withMarks(@Nullable CharSequence marks, @Nullable CharSequence line) {
        if (TextUtils.isEmpty(marks)) {
            return line;
        }

        return TextUtils.isEmpty(line) ? marks : TextUtils.concat(marks, " " + Video.TERTIARY_TEXT_DELIM + " ", line);
    }

    private static void setTextOrHide(TextView view, CharSequence text) {
        view.setText(text);
        view.setVisibility(TextUtils.isEmpty(text) ? View.GONE : View.VISIBLE);
    }

    private static void setSize(View view, int width, int height) {
        ViewGroup.LayoutParams params = view.getLayoutParams();
        params.width = width;
        if (height > 0) {
            params.height = height;
        }
        view.setLayoutParams(params);
    }
}
