package com.campsite1191.cove.ui.common.keyhandler;

import android.content.Context;

import com.campsite1191.cove.sharedutils.helpers.MessageHelpers;
import com.campsite1191.cove.R;

public class DoubleBackManager2 {
    private static final String TAG = DoubleBackManager2.class.getSimpleName();
    private static final int DEFAULT_REPEAT_COUNT = 2;
    private final Context mContext;
    private int mRepeatCount;
    private long mMsgShownTimeMs;

    public DoubleBackManager2(Context ctx) {
        mContext = ctx;
    }

    public void enableDoubleBackExit(Runnable onDoubleBack) {
        // Reset if the user didn't do second press within interval
        if (System.currentTimeMillis() - mMsgShownTimeMs > 5_000) {
            resetBackPressed();
        }

        mRepeatCount++;

        // same event fires multiple times
        boolean isDoubleBackPressed = mRepeatCount >= DEFAULT_REPEAT_COUNT;

        showMsg();

        if (isDoubleBackPressed) {
            onDoubleBack.run();
        }
    }

    private void showMsg() {
        if (mRepeatCount == (DEFAULT_REPEAT_COUNT - 1)) {
            MessageHelpers.showMessage(mContext, com.campsite1191.cove.smartyoutubetv2.common.R.string.msg_press_again_to_exit);
            mMsgShownTimeMs = System.currentTimeMillis();
        }
    }

    private void resetBackPressed() {
        mRepeatCount = 0;
    }
}
