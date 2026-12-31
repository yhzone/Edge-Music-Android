package zone.yby.edgemusic;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.Build;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.SeekBar;

/** Horizontal SSlider from SparkUI 1.3.0 (MIT; see assets/licenses/SparkUI.txt).
 * Retain SeekBar's range, accessibility actions and progress events, not its themed artwork. */
final class PlaybackSlider extends SeekBar {
    static final int HEIGHT_DP = SliderRules.THUMB + 2 * SliderRules.TOUCH_EXTRA;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final ValueAnimator motion = new ValueAnimator();
    private final Palette colors;
    private final boolean reduced;
    private final float dp;
    private final int scrollSlop;
    private float fraction, destination;
    private OnSeekBarChangeListener listener;
    private int pointer = MotionEvent.INVALID_POINTER_ID;
    private float downX, downY;
    private int beforeDrag;
    private boolean dragging, userUpdate, cancelled;

    PlaybackSlider(Context context, Palette colors, boolean reduced) {
        super(context);
        this.colors = colors;
        this.reduced = reduced;
        dp = getResources().getDisplayMetrics().density;
        scrollSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        setBackground(null);
        setThumb(null);
        setProgressDrawable(null);
        setPadding(0, 0, 0, 0);
        setMinimumHeight(Math.round(HEIGHT_DP * dp));
        setFocusable(true);
        if (Build.VERSION.SDK_INT >= 26) setDefaultFocusHighlightEnabled(false);
        if (Build.VERSION.SDK_INT < 28) setLayerType(LAYER_TYPE_SOFTWARE, null); // shape shadow
        fraction = destination = (float) SliderRules.ratio(getProgress(), getMax());
        motion.setDuration(MotionRules.FAST);
        motion.setInterpolator(PlayerMotion.EASE);
        motion.addUpdateListener(a -> { fraction = (float) a.getAnimatedValue(); invalidate(); });

        super.setOnSeekBarChangeListener(new OnSeekBarChangeListener() {
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
            @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                boolean user = userUpdate || fromUser;
                userUpdate = false;
                syncPosition();
                OnSeekBarChangeListener target = listener;
                if (target == null) return;
                // Native accessibility actions change progress without a touch lifecycle.
                boolean single = fromUser && !dragging;
                if (single) target.onStartTrackingTouch(bar);
                target.onProgressChanged(bar, value, user);
                if (single) target.onStopTrackingTouch(bar);
            }
        });
    }

    @Override public void setOnSeekBarChangeListener(OnSeekBarChangeListener listener) {
        this.listener = listener;
    }

    @Override public void setMax(int max) {
        super.setMax(max);
        setKeyProgressIncrement(1);
        if (motion != null) syncPosition(); // SeekBar's constructor also calls setMax.
    }

    private void syncPosition() {
        float next = (float) SliderRules.ratio(getProgress(), getMax());
        if (dragging || reduced || !isEnabled() || !isLaidOut() || !isShown()
                || (Build.VERSION.SDK_INT >= 26 && !ValueAnimator.areAnimatorsEnabled())) {
            motion.cancel();
            fraction = destination = next;
            invalidate();
        } else if (next != destination) {
            motion.cancel();
            destination = next;
            motion.setFloatValues(fraction, next);
            motion.start();
        }
    }

    @Override protected void onDraw(Canvas canvas) {
        float w = getWidth(), y = getHeight() / 2f;
        float x = (float) SliderRules.center(fraction, w / dp) * dp;
        float r = SliderRules.THUMB * dp / 2, halfTrack = SliderRules.TRACK * dp / 2;
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(colors.coverMuted);
        canvas.drawRoundRect(0, y - halfTrack, w, y + halfTrack, halfTrack, halfTrack, paint);
        canvas.save();
        canvas.clipRect(0, 0, x, getHeight());
        paint.setColor(colors.accent);
        canvas.drawRoundRect(0, y - halfTrack, w, y + halfTrack, halfTrack, halfTrack, paint);
        canvas.restore();

        paint.setColor(colors.background);
        paint.setShadowLayer(3 * dp, 0, dp, 0x1A000000);
        canvas.drawCircle(x, y, r, paint);
        paint.clearShadowLayer();
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp);
        paint.setColor(colors.accent);
        canvas.drawCircle(x, y, r - dp / 2, paint);
        paint.setColor(Palette.withAlpha(colors.ring, 128));
        if (isEnabled() && (dragging || isHovered())) {
            paint.setStrokeWidth(4 * dp);
            canvas.drawCircle(x, y, r + 2 * dp, paint);
        }
        if (isEnabled() && isFocused() && !isInTouchMode()) {
            paint.setStrokeWidth(3 * dp);
            canvas.drawRect(1.5f * dp, y - r, w - 1.5f * dp, y + r, paint);
        }
    }

    @Override public boolean onHoverEvent(MotionEvent event) {
        // SeekBar need not be clickable, so View's default hover handler may skip it.
        boolean handled = super.onHoverEvent(event);
        boolean hovered = isEnabled() && event.getActionMasked() != MotionEvent.ACTION_HOVER_EXIT;
        if (isHovered() != hovered) setHovered(hovered);
        if (event.getActionMasked() != MotionEvent.ACTION_HOVER_MOVE) invalidate();
        return handled || isEnabled();
    }

    // setProgress is synchronous on the UI thread. Mark just this change, not callbacks'
    // subsequent programmatic updates, as originating from a finger or arrow key.
    private void userValue(int value) {
        userUpdate = true;
        try { super.setProgress(value); } finally { userUpdate = false; }
    }

    private void commit(int value) {
        OnSeekBarChangeListener target = listener;
        if (target != null) target.onStartTrackingTouch(this);
        userValue(value);
        if (target != null) target.onStopTrackingTouch(this);
    }

    @Override public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (!isEnabled()) return false;
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_DPAD_UP:
                commit(SliderRules.nudge(getProgress(), getMax(), 1));
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_DPAD_DOWN:
                commit(SliderRules.nudge(getProgress(), getMax(), -1));
                return true;
            default: return super.onKeyDown(keyCode, event);
        }
    }

    @Override public boolean onTouchEvent(MotionEvent event) {
        if (!isEnabled()) return true; // SparkTapBlocker: don't click an ancestor instead.
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            pointer = event.getPointerId(0);
            downX = event.getX(); downY = event.getY();
            return true;
        }
        if (pointer == MotionEvent.INVALID_POINTER_ID) return true;
        int index = event.findPointerIndex(pointer);
        if (index < 0 || action == MotionEvent.ACTION_CANCEL
                || (action == MotionEvent.ACTION_POINTER_UP && index == event.getActionIndex())) {
            finish(true);
            return true;
        }
        if (action != MotionEvent.ACTION_MOVE && action != MotionEvent.ACTION_UP) return true;
        float x = event.getX(index), dx = x - downX, dy = event.getY(index) - downY;
        int value = SliderRules.valueAt(x / (double) dp, getWidth() / (double) dp, getMax());
        if (!dragging && SliderRules.horizontalPan(dx / dp, dy / dp)) {
            beforeDrag = getProgress();
            dragging = true;
            setPressed(true);
            if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
            syncPosition();
            if (listener != null) listener.onStartTrackingTouch(this);
        } else if (!dragging && Math.abs(dy) > scrollSlop) {
            finish(true); // leave vertical scrolling to the parent
            return true;
        }
        if (dragging) {
            userValue(value);
            if (action == MotionEvent.ACTION_UP) finish(false);
        } else if (action == MotionEvent.ACTION_UP) {
            pointer = MotionEvent.INVALID_POINTER_ID;
            commit(value);
            performClick();
        }
        return true;
    }

    @Override public boolean performClick() {
        super.performClick();
        return true;
    }

    /** A cancelled drag still balances onStart, but must not seek or persist settings. */
    static boolean cancelled(SeekBar bar) {
        return bar instanceof PlaybackSlider && ((PlaybackSlider) bar).cancelled;
    }

    private void finish(boolean cancel) {
        pointer = MotionEvent.INVALID_POINTER_ID;
        if (!dragging) return;
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
        setPressed(false);
        cancelled = cancel;
        try {
            if (cancel) userValue(beforeDrag);
            dragging = false;
            invalidate();
            if (listener != null) listener.onStopTrackingTouch(this);
        } finally {
            cancelled = false;
        }
    }

    @Override public void setEnabled(boolean enabled) {
        if (isEnabled() == enabled) return;
        if (!enabled) {
            finish(true);
            setHovered(false);
        }
        super.setEnabled(enabled);
        setFocusable(enabled);
        setAlpha(enabled ? 1f : .5f);
        if (motion != null) syncPosition();
    }

    @Override protected void onDetachedFromWindow() {
        finish(true);
        motion.cancel();
        fraction = destination;
        super.onDetachedFromWindow();
    }
}
