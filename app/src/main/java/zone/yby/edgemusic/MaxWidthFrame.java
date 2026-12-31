package zone.yby.edgemusic;

import android.content.Context;
import android.widget.FrameLayout;

/** Constraint container. The parent owns safe-area sizing and horizontal centering. */
final class MaxWidthFrame extends FrameLayout {
    private int maxWidthDp;

    MaxWidthFrame(Context context, int maxWidthDp) {
        super(context);
        this.maxWidthDp = maxWidthDp;
    }

    void setMaximumWidth(int value) {
        if (maxWidthDp == value) return;
        maxWidthDp = value;
        requestLayout();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        if (maxWidthDp > 0) {
            int maximum = Ui.dp(getContext(), maxWidthDp);
            int mode = MeasureSpec.getMode(widthSpec);
            int available = MeasureSpec.getSize(widthSpec);
            if (mode == MeasureSpec.UNSPECIFIED || available > maximum) {
                widthSpec = MeasureSpec.makeMeasureSpec(maximum, MeasureSpec.EXACTLY);
            }
        }
        super.onMeasure(widthSpec, heightSpec);
    }
}
