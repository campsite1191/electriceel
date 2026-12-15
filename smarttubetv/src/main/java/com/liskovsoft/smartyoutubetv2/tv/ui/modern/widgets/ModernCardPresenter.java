package com.liskovsoft.smartyoutubetv2.tv.ui.modern.widgets;

import android.app.Activity;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.util.Pair;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.Nullable;

import com.bumptech.glide.Glide;
import com.bumptech.glide.RequestBuilder;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.Transformation;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.load.resource.bitmap.CenterCrop;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.liskovsoft.smartyoutubetv2.common.app.models.data.Video;
import com.liskovsoft.smartyoutubetv2.common.prefs.MainUIData;
import com.liskovsoft.smartyoutubetv2.common.utils.ClickbaitRemover;
import com.liskovsoft.smartyoutubetv2.common.utils.ImageRefresh;
import com.liskovsoft.smartyoutubetv2.common.utils.Utils;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.liskovsoft.smartyoutubetv2.tv.ui.modern.common.ModernTheme;
import com.liskovsoft.smartyoutubetv2.tv.presenter.CardHold;
import com.liskovsoft.smartyoutubetv2.tv.presenter.VideoCardPresenter;
import com.liskovsoft.smartyoutubetv2.tv.presenter.base.LongClickPresenter;
import com.liskovsoft.smartyoutubetv2.tv.util.ViewUtil;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

/**
 * Binds {@link Video} items to {@link ModernVideoCard}.<br/>
 * Clicks are handled by the host, long press by {@link LongClickPresenter}.
 */
public class ModernCardPresenter extends LongClickPresenter {
    private final int mWidthResId;
    private final int mThumbHeightResId;
    private int mThumbQuality = -1;
    private int mPreviewType;
    private boolean mMultilineTitle;
    private float mTitleScrollSpeed;
    private boolean mTitleAutoScroll;
    private boolean mRoundedCorners;
    private CardHold mHold;
    // The image a card shows: the url asked for, and the one it came from (the original, when that one failed)
    private final Map<View, Pair<String, String>> mShownImages = new WeakHashMap<>();
    // The load a card is still waiting on once its host has sized it (see onBindViewHolder): token identity, so a load superseded
    // by a second bind of the same url doesn't run too
    private final Map<View, Object> mPendingImages = new WeakHashMap<>();
    // The size the image a card shows was loaded at: the host may grow the card after the load (see OnThumbSizeChangedListener)
    private final Map<View, int[]> mShownSizes = new WeakHashMap<>();

    public ModernCardPresenter() {
        this(0, 0);
    }

    /**
     * Fixed tile size, for hosts that don't size the cards themselves.
     */
    public ModernCardPresenter(int widthResId, int thumbHeightResId) {
        mWidthResId = widthResId;
        mThumbHeightResId = thumbHeightResId;
    }

    /**
     * As the classic cards (see VideoCardPresenter): a new card shows when its image is in, together with the others bound with it
     */
    public void enableImageHold(CardHold hold) {
        mHold = hold;
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent) {
        Context context = parent.getContext();

        if (mThumbQuality == -1) {
            mThumbQuality = MainUIData.instance(context).getThumbQuality();
            mPreviewType = MainUIData.instance(context).getCardPreviewType();
            mMultilineTitle = MainUIData.instance(context).isCardMultilineTitleEnabled();
            mTitleAutoScroll = MainUIData.instance(context).isCardTextAutoScrollEnabled();
            mTitleScrollSpeed = MainUIData.instance(context).getCardTextScrollSpeed();
            mRoundedCorners = MainUIData.instance(context).isUiTweakEnabled(MainUIData.UI_TWEAK_ROUNDED_CORNERS);
        }

        ModernVideoCard card = (ModernVideoCard) LayoutInflater.from(context).inflate(R.layout.modern_video_card, parent, false);

        if (mWidthResId != 0) {
            card.setThumbSize(context.getResources().getDimensionPixelSize(mWidthResId),
                    context.getResources().getDimensionPixelSize(mThumbHeightResId));
        }

        // A shelf that takes the focus grows its cards: the image is loaded again at the bigger size (see onThumbSizeChanged)
        card.setOnThumbSizeChangedListener(() -> onThumbSizeChanged(card));

        return new ViewHolder(card);
    }

    @Override
    public void onBindViewHolder(ViewHolder viewHolder, Object item) {
        super.onBindViewHolder(viewHolder, item);

        ModernVideoCard card = (ModernVideoCard) viewHolder.view;
        Video video = (Video) item;
        Context context = card.getContext();

        card.setPreviewType(mPreviewType);
        card.setTitleOptions(mMultilineTitle, mTitleAutoScroll, mTitleScrollSpeed);
        card.setRoundedCorners(mRoundedCorners);
        card.bind(video);

        // A tab of a channel's page has its icon, no image (none comes with it): it shows at once, even bound again in place of a held card
        if (card.getKind() == ModernVideoCard.KIND_TAB) {
            if (mHold != null) {
                mHold.drop(card);
            }

            mShownImages.remove(card);
            mPendingImages.remove(card);
            mShownSizes.remove(card);
            Glide.with(context.getApplicationContext()).clear(card.getThumbView());
            return;
        }

        Activity activity = Utils.findActivity(context);

        if (activity != null && activity.isDestroyed()) {
            return;
        }

        String imageUrl = ClickbaitRemover.updateThumbnail(video, mThumbQuality);

        // Bound again in place (e.g. synced, DeArrow): the image it shows stays, rather than blinking while it's loaded again
        if (isImageShown(card, imageUrl)) {
            return;
        }

        loadImage(card, video, imageUrl, false);
    }

    /**
     * Its image changed at its url (see ImageRefresh): the new one, in place of the one it shows, which stays till it's in
     */
    private void refreshImage(ModernVideoCard card, Video video, String imageUrl) {
        Activity activity = Utils.findActivity(card.getContext());

        // Not a card recycled for another video, nor one of a closed screen
        if (!isImageShown(card, imageUrl) || (activity != null && activity.isDestroyed())) {
            return;
        }

        loadImage(card, video, imageUrl, true);
    }

    /**
     * @param keepShown the image the card shows stays till the new one is in
     */
    private void loadImage(ModernVideoCard card, Video video, String imageUrl, boolean keepShown) {
        mShownImages.remove(card);
        mShownSizes.remove(card);

        // A new or recycled card has no image (see onUnbindViewHolder). One bound again in place has it, so it isn't hidden.
        boolean isHeld = mHold != null && card.getThumbView().getDrawable() == null;

        if (isHeld) {
            mHold.hold(card);
        }

        Drawable shownImage = keepShown && !isHeld ? ViewUtil.copyOfImage(card.getThumbView()) : null;

        // The host sizes the card right after this bind (see ModernRowsView/ModernGridView.applyCardSize): loading now would crop
        // a recycled card's image to the size of the shelf it came from (e.g. a short's portrait tile) and decode it at the smaller
        // size of a shelf that takes the focus.
        Object pending = new Object();
        mPendingImages.put(card, pending);
        Runnable load = () -> {
            if (mPendingImages.get(card) != pending || card.getVideo() != video) {
                return;
            }

            mPendingImages.remove(card);
            loadImageNow(card, video, imageUrl, shownImage, isHeld);
        };

        if (!card.post(load)) {
            load.run();
        }
    }

    private void loadImageNow(ModernVideoCard card, Video video, String imageUrl, @Nullable Drawable shownImage, boolean isHeld) {
        Context context = card.getContext();
        Activity activity = Utils.findActivity(context);

        if (activity != null && activity.isDestroyed()) {
            if (isHeld) {
                mHold.drop(card);
            }
            return;
        }

        // The card clips the thumbnail with its outline (API 21+): no costly bitmap rounding per image
        // Electric Eel's min SDK is 24: the outline is always there
        Transformation<Bitmap> shape = new CenterCrop();
        int[] size = bucketSize(card.getThumbWidth(), card.getThumbHeight());
        int width = size[0];
        int height = size[1];

        // As the classic cards: each failed url falls back to the next one (a dead one is skipped from then on), the last to none
        List<String> urls = VideoCardPresenter.getImageUrls().get(imageUrl, video.cardImageUrl, video.videoId);
        // Network loads fade in, memory cache hits show at once. A held card shows complete, with the others (see CardHold): a fade
        // would still be running when they show.
        DrawableTransitionOptions transition = isHeld ? new DrawableTransitionOptions().dontTransition() :
                DrawableTransitionOptions.withCrossFade(ModernTheme.ANIM_FAST_MS);
        RequestBuilder<Drawable> request = null;

        for (int i = urls.size() - 1; i >= 0; i--) {
            String url = urls.get(i);
            // Its version: one that changed at its url is downloaded again (see ImageRefresh)
            long version = ImageRefresh.getVersion(context, url);
            RequestBuilder<Drawable> fallback = request;

            request = Glide.with(context)
                    .load(url)
                    .placeholder(shownImage)
                    // Decode at a bucket size (see bucketSize): maxres sources are 1280px wide for ~500px cards
                    .override(width, height)
                    .transform(shape)
                    .transition(transition)
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .signature(ImageRefresh.getSignature(version))
                    .listener(new ImageListener(card, video, imageUrl, version, width, height, isHeld, fallback == null));

            if (card.getKind() == ModernVideoCard.KIND_PLAYLIST) {
                request = request.addListener(new StackColorListener(card));
            }

            if (fallback != null) {
                request = request.error(fallback);
            }
        }

        request.into(card.getThumbView());
    }

    // The widths thumbnails are decoded at, rounded up to: one cached copy per image instead of one per card size
    private static final int[] SIZE_BUCKETS = {360, 720, 1080, 1440, 1920, 2560};

    /**
     * The size a thumbnail is decoded at: the card's size rounded up to a bucket (its shape kept), so a shelf
     * growing on focus (528px to 720px) reuses the shown image instead of writing a second cached copy
     * of it to flash. Wider than the largest bucket: the card's own size.
     */
    private static int[] bucketSize(int width, int height) {
        if (width <= 0 || height <= 0) {
            return new int[]{Target.SIZE_ORIGINAL, Target.SIZE_ORIGINAL};
        }

        for (int bucket : SIZE_BUCKETS) {
            if (width <= bucket) {
                return new int[]{bucket, Math.max(1, Math.round(bucket * (float) height / width))};
            }
        }

        return new int[]{width, height};
    }

    /**
     * The host resized the card: a shelf that takes the focus grows its cards, a recycled card takes the shape of another kind
     * (e.g. a short's portrait tile for a video). The image is loaded again when the one shown is too small or of another shape.
     */
    private void onThumbSizeChanged(ModernVideoCard card) {
        Pair<String, String> shown = mShownImages.get(card);
        int[] size = mShownSizes.get(card);

        if (shown == null || size == null || !needsReload(card, size[0], size[1])) {
            return;
        }

        card.post(() -> {
            // Not a card recycled for another video meanwhile
            if (shown.equals(mShownImages.get(card))) {
                loadImage(card, card.getVideo(), shown.first, true);
            }
        });
    }

    private static boolean needsReload(ModernVideoCard card, int width, int height) {
        int cardWidth = card.getThumbWidth();
        int cardHeight = card.getThumbHeight();

        if (cardWidth <= 0 || cardHeight <= 0 || width <= 0 || height <= 0) {
            return false;
        }

        // Bigger than the image: it would blur. Another shape: it would crop it. The shapes are compared with a tolerance for the
        // rounding of a size to pixels.
        return cardWidth > width || cardHeight > height ||
                Math.abs((double) cardWidth / cardHeight - (double) width / height) > 0.01;
    }

    private boolean isImageShown(ModernVideoCard card, String imageUrl) {
        Pair<String, String> shown = mShownImages.get(card);

        return imageUrl != null && shown != null && card.getThumbView().getDrawable() != null &&
                (imageUrl.equals(shown.first) || imageUrl.equals(shown.second));
    }

    /**
     * Notes the image the card shows, and shows the held card when it's in. Only the failure of the last url counts. The image shown
     * is checked (see ImageRefresh).
     */
    private final class ImageListener implements RequestListener<Drawable> {
        private final ModernVideoCard mCard;
        private final Video mVideo;
        private final String mImageUrl;
        private final long mVersion;
        private final int mWidth;
        private final int mHeight;
        private final boolean mIsHeld;
        private final boolean mIsLast;

        ImageListener(ModernVideoCard card, Video video, String imageUrl, long version, int width, int height,
                      boolean isHeld, boolean isLast) {
            mCard = card;
            mVideo = video;
            mImageUrl = imageUrl;
            mVersion = version;
            mWidth = width;
            mHeight = height;
            mIsHeld = isHeld;
            mIsLast = isLast;
        }

        @Override
        public boolean onLoadFailed(@Nullable GlideException e, Object model, Target<Drawable> target, boolean isFirstResource) {
            if (model instanceof String && VideoCardPresenter.isNotFound(e)) {
                VideoCardPresenter.getImageUrls().setMissing((String) model);
            }

            if (mIsLast && mIsHeld) {
                mHold.ready(mCard);
            }

            return false;
        }

        @Override
        public boolean onResourceReady(Drawable resource, Object model, Target<Drawable> target, DataSource dataSource, boolean isFirstResource) {
            mShownImages.put(mCard, new Pair<>(mImageUrl, model instanceof String ? (String) model : null));
            mShownSizes.put(mCard, new int[]{mWidth, mHeight});

            if (mIsHeld) {
                mHold.ready(mCard);
            }

            ImageRefresh.onShown(mCard.getContext(), model, mVersion, dataSource, () -> refreshImage(mCard, mVideo, mImageUrl));

            // The host resized the card while the image was loading (e.g. its shelf took the focus): load it again at that size
            if (needsReload(mCard, mWidth, mHeight)) {
                mCard.post(() -> {
                    Pair<String, String> shown = mShownImages.get(mCard);

                    if (shown != null && Objects.equals(mImageUrl, shown.first)) {
                        loadImage(mCard, mVideo, mImageUrl, true);
                    }
                });
            }

            return false;
        }
    }

    /**
     * Playlist stack takes the darkened average color of the thumbnail.
     */
    private static final class StackColorListener implements RequestListener<Drawable> {
        private final ModernVideoCard mCard;

        StackColorListener(ModernVideoCard card) {
            mCard = card;
        }

        @Override
        public boolean onLoadFailed(@Nullable GlideException e, Object model, Target<Drawable> target, boolean isFirstResource) {
            return false;
        }

        @Override
        public boolean onResourceReady(Drawable resource, Object model, Target<Drawable> target, DataSource dataSource, boolean isFirstResource) {
            if (resource instanceof BitmapDrawable) {
                Bitmap bitmap = ((BitmapDrawable) resource).getBitmap();
                if (bitmap != null && !bitmap.isRecycled()) {
                    Bitmap pixel = Bitmap.createScaledBitmap(bitmap, 1, 1, true);
                    int color = pixel.getPixel(0, 0);
                    float darken = 0.6f;
                    mCard.setStackColor(Color.rgb(Math.round(Color.red(color) * darken),
                            Math.round(Color.green(color) * darken), Math.round(Color.blue(color) * darken)));
                }
            }
            return false;
        }
    }

    @Override
    public void onUnbindViewHolder(ViewHolder viewHolder) {
        super.onUnbindViewHolder(viewHolder);

        ModernVideoCard card = (ModernVideoCard) viewHolder.view;

        if (mHold != null) {
            mHold.drop(card);
        }

        mShownImages.remove(card);
        mPendingImages.remove(card);
        mShownSizes.remove(card);
        Glide.with(card.getContext().getApplicationContext()).clear(card.getThumbView());
        card.getThumbView().setImageDrawable(null);
    }
}
