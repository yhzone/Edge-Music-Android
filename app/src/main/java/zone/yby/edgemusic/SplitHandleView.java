package zone.yby.edgemusic;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;

/** MusicPage.divider: 24dp hit region; 4x56 / dragging 6x90 handle. */
final class SplitHandleView extends View {
    interface Actions {
        void start();
        void move(double offsetDp);
        void finish(boolean cancelled);
        void reset();
    }

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Actions actions;
    private float downX;
    private boolean dragging;
    private boolean reduced;
    private float expansion;
    private android.animation.ValueAnimator resize;
    private int muted;
    private int accent;

    SplitHandleView(Context context, Actions actions) {
        super(context);
        this.actions = actions;
        setClickable(true);
        setFocusable(true);
        setContentDescription(context.getString(R.string.core_split_reset));
    }

    void setColors(int muted, int accent, boolean reduced) {
        this.muted = muted;
        this.accent = accent;
        this.reduced = reduced;
        if (reduced) { if (resize != null) resize.cancel(); expansion = dragging ? 1 : 0; }
        invalidate();
    }

    private void drag(boolean value) {
        dragging = value;
        if (resize != null) resize.cancel();
        if (reduced) { expansion = dragging ? 1 : 0; invalidate(); return; }
        resize = android.animation.ValueAnimator.ofFloat(expansion, dragging ? 1 : 0);
        resize.setDuration(MotionRules.FAST); resize.setInterpolator(PlayerMotion.EASE);
        resize.addUpdateListener(a -> { expansion = (float)a.getAnimatedValue(); invalidate(); });
        resize.start();
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float width = Ui.dp(getContext(), 4 + 2 * expansion);
        float height = Ui.dp(getContext(), 56 + 34 * expansion);
        paint.setColor(PlayerVisuals.blend(muted, accent, expansion));
        paint.setAlpha(Math.round(255 * (.38f + .62f * expansion)));
        canvas.drawRoundRect((getWidth() - width) / 2, (getHeight() - height) / 2,
            (getWidth() + width) / 2, (getHeight() + height) / 2,
            Ui.dp(getContext(), 4), Ui.dp(getContext(), 4), paint);
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = event.getRawX();
                return true;
            case MotionEvent.ACTION_MOVE:
                float delta = event.getRawX() - downX;
                if (!dragging && Math.abs(delta) >= Ui.dp(getContext(), 4)) {
                    drag(true);
                    getParent().requestDisallowInterceptTouchEvent(true);
                    actions.start();
                    invalidate();
                }
                if (dragging) actions.move(delta / getResources().getDisplayMetrics().density);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                boolean cancelled = event.getActionMasked() == MotionEvent.ACTION_CANCEL;
                if (dragging) {
                    drag(false);
                    actions.finish(cancelled);
                    getParent().requestDisallowInterceptTouchEvent(false);
                    invalidate();
                } else if (!cancelled) performClick();
                return true;
            default:
                return super.onTouchEvent(event);
        }
    }

    @Override public boolean performClick() {
        super.performClick();
        actions.reset();
        return true;
    }
}
