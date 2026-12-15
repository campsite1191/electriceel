package com.liskovsoft.smartyoutubetv2.tv.ui.modern.playback;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;
import android.widget.FrameLayout;

import com.liskovsoft.smartyoutubetv2.tv.R;

/**
 * Root of the modern controls row: the title and metadata card (top start) spans the row between the row's margins, so the
 * title and the metadata line each fit on one line.
 */
public class ModernTransportRowLayout extends FrameLayout {
    public ModernTransportRowLayout(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        super.onMeasure(widthMeasureSpec, heightMeasureSpec);

        View card = findViewById(R.id.controls_card);

        if (card == null || card.getVisibility() == View.GONE || !(card.getLayoutParams() instanceof MarginLayoutParams)) {
            return;
        }

        MarginLayoutParams cardParams = (MarginLayoutParams) card.getLayoutParams();
        int cardMargin = cardParams.getMarginStart();
        int width = Math.max(0, getMeasuredWidth() - getPaddingLeft() - getPaddingRight() - cardMargin * 2);
        int heightSpec = getChildMeasureSpec(heightMeasureSpec,
                getPaddingTop() + getPaddingBottom() + cardParams.topMargin + cardParams.bottomMargin, cardParams.height);
        card.measure(MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY), heightSpec);
    }
}
