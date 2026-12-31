package zone.yby.edgemusic;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.Space;

/** MusicPage.player: only the artwork has vertical weight. Never size controls from the art slot. */
final class PlayerColumn extends LinearLayout {
    private View timeline;

    PlayerColumn(Context context) {
        super(context);
        setOrientation(VERTICAL);
    }

    static void gap(LinearLayout row) {
        // View.onMeasure uses the full AT_MOST height for WRAP_CONTENT, even at width 0.
        // A horizontal spacer must have NO vertical extent, including on the first pass.
        row.addView(new Space(row.getContext()), new LayoutParams(0, 0, 1));
    }

    static void buttons(LinearLayout parent, View row, int maximum, int heightDp) {
        MaxWidthFrame frame = new MaxWidthFrame(parent.getContext(), maximum);
        frame.addView(row, new FrameLayout.LayoutParams(-1, -1));
        LayoutParams params = new LayoutParams(-1, Ui.dp(parent.getContext(), heightDp));
        params.gravity = Gravity.CENTER_HORIZONTAL;
        parent.addView(frame, params);
    }

    void addTimeline(View row, boolean slider) {
        timeline = slider ? row : null;
        addView(row, new LayoutParams(-1, -2));
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int gap = Ui.dp(getContext(), MeasureSpec.getSize(heightSpec) < Ui.dp(getContext(), 440) ? 4 : 12);
        // SSlider is 16vp with 10vp of touch extension above and below. The Android
        // touch area is part of the view, not extra content. Keep short layouts disjoint.
        int nearSlider = Math.max(0, gap - Ui.dp(getContext(), SliderRules.TOUCH_EXTRA));
        for (int i = 0; i < getChildCount(); i++) {
            View child = getChildAt(i);
            LayoutParams params = (LayoutParams)child.getLayoutParams();
            params.topMargin = i == 0 ? 0 : child == timeline || getChildAt(i - 1) == timeline ? nearSlider : gap;
        }
        super.onMeasure(widthSpec, heightSpec);
    }
}
