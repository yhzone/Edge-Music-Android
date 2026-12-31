package zone.yby.edgemusic;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffXfermode;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewTreeObserver;
import android.view.animation.LinearInterpolator;
import android.view.animation.PathInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;

import java.lang.ref.WeakReference;

/** MusicPage.sleeve and its two neighbors. Keep this instance across player shell rebuilds. */
public final class PlayerArtwork extends FrameLayout {
    public interface Actions {
        void step(int delta);
        void lyrics();
        void inspect();
        void swipe(double xDp, double yDp);
    }

    // SparkUI 1.3.0 SparkMotion.easeStandard, used by both player/slow transitions.
    private static final PathInterpolator SLOW = new PathInterpolator(.2f, 0f, 0f, 1f);
    // Loading safeguards, not animation tokens. A stalled connection must not pin a previous song.
    private static final long OLD_IMAGE_LIMIT_MS = 1000L, RETRY_DELAY_MS = 1000L;
    private final ArtworkRules.Binding binding = new ArtworkRules.Binding();
    private final Actions actions;
    private final Sleeve sleeve;
    private final FrameLayout label;
    private final ImageView picture, outgoing;
    private final Neighbor previousButton, nextButton;
    private final float density;
    private final Rect visibleRect = new Rect();
    private final ViewTreeObserver.OnScrollChangedListener scrollListener = this::syncMotion;
    private final ValueAnimator entrance = slowAnimator(), resize = slowAnimator();
    private final Runnable retry = this::requestPicture;
    private final Runnable expireOutgoing = this::finishEntrance;
    private Palette palette;
    private String source = "";
    private Bitmap currentImage;
    private CoreIconView fallback;
    private int radiusDp, fallbackColor;
    private boolean neighbors, record, paused, reduced, requestedRunning, attached;
    private boolean enterPending, scalePending, retried;
    private float angle;
    private ValueAnimator motor;

    public PlayerArtwork(Context context, Palette palette, Entry track, Entry previous, Entry next,
                         boolean neighbors, boolean record, int radius, boolean paused, Actions actions) {
        super(context);
        if (actions == null) throw new IllegalArgumentException("Actions required");
        this.actions = actions;
        density = getResources().getDisplayMetrics().density;
        setClipChildren(false);
        setClipToPadding(false);
        previousButton = new Neighbor(-1);
        nextButton = new Neighbor(1);
        addView(previousButton); addView(nextButton);
        sleeve = new Sleeve(context);
        sleeve.setFocusable(true);
        sleeve.setOnClickListener(v -> actions.lyrics());
        sleeve.setOnLongClickListener(v -> { actions.inspect(); return true; });
        bindSwipe(sleeve);
        addView(sleeve);
        outgoing = image(context);
        outgoing.setVisibility(INVISIBLE);
        outgoing.setClipToOutline(true);
        sleeve.addView(outgoing, new LayoutParams(-1, -1));
        label = new FrameLayout(context);
        label.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        label.setClipToOutline(true);
        picture = image(context);
        label.addView(picture, new LayoutParams(-1, -1));
        sleeve.addView(label, new LayoutParams(-1, -1, Gravity.CENTER));
        entrance.addUpdateListener(a -> {
            float t = a.getAnimatedFraction();
            transform(label, t);
            if (outgoing.getVisibility() == VISIBLE) {
                if (t >= 1f) clearOutgoing(); else transform(outgoing, 1f - t);
            }
        });
        resize.addUpdateListener(a -> applyScale(sleeve, (Float) a.getAnimatedValue()));
        bind(palette, track, previous, next, neighbors, record, radius, paused, false);
    }

    private static ValueAnimator slowAnimator() {
        ValueAnimator animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(ArtworkRules.SLOW_MS);
        animator.setInterpolator(SLOW);
        return animator;
    }

    private static ImageView image(Context context) {
        ImageView view = new ImageView(context);
        view.setScaleType(ImageView.ScaleType.CENTER_CROP);
        view.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        return view;
    }

    /** The owner supplies the actual paused phase, not simply !isPlaying (loading is full size). */
    public void bind(Palette colors, Entry track, Entry previous, Entry next, boolean showNeighbors,
                     boolean disc, int radius, boolean isPaused, boolean reduceMotion) {
        if (colors == null) throw new IllegalArgumentException("Palette required");
        boolean first = palette == null;
        boolean oldDisc = record;
        boolean pauseChanged = paused != isPaused;
        palette = colors;
        record = disc;
        paused = isPaused;
        reduced = reduceMotion;
        radiusDp = radius >= 0 && radius <= 64 ? radius : 24;
        neighbors = showNeighbors;
        previousButton.bind(track == null ? null : previous);
        nextButton.bind(track == null ? null : next);
        sleeve.setContentDescription(track == null ? "" : track.title);
        if (fallback == null || fallbackColor != colors.accent) {
            if (fallback != null) label.removeView(fallback);
            fallbackColor = colors.accent;
            fallback = new CoreIconView(getContext(), "list-music", fallbackColor, 64);
            fallback.setVisibility(currentImage == null ? VISIBLE : INVISIBLE);
            label.addView(fallback, 0, new LayoutParams(dp(64), dp(64), Gravity.CENTER));
        }
        GradientDrawable background = Ui.round(colors.coverMuted, radiusDp, getContext());
        if (record) background.setShape(GradientDrawable.OVAL);
        label.setBackground(background);
        outgoing.setBackground(Ui.round(colors.coverMuted, radiusDp, getContext()));
        boolean animate = motionEnabled();
        source = Ui.cover(track);
        boolean newSource = !binding.matches(source);
        if (binding.bind(source, record)) {
            removeCallbacks(retry);
            retried = false;
            stopMotor();
            if (newSource) angle = 0;
            label.setRotation(record ? angle : 0);
            // Only a visible square can become the outgoing layer. Never promote an
            // intermediate, not-yet-drawn cover when multiple skips arrive together.
            Bitmap old = newSource && !source.isEmpty() && !record && !oldDisc && animate && isShown()
                    && label.getAlpha() >= .5f ? currentImage : null;
            finishEntrance();
            if (newSource) {
                currentImage = null;
                picture.setImageDrawable(null);
                fallback.setVisibility(VISIBLE);
            }
            if (old != null) {
                // ImageView may reuse its own BitmapDrawable. Do not share that drawable.
                outgoing.setImageBitmap(old);
                outgoing.setVisibility(VISIBLE);
                label.setAlpha(0f);
                postDelayed(expireOutgoing, OLD_IMAGE_LIMIT_MS);
            }
            sleeve.requestLayout();
        }
        requestPicture();
        if (first || pauseChanged) {
            resize.cancel();
            scalePending = !first && animate;
            if (!scalePending) applyScale(sleeve, ArtworkRules.pausedScale(paused));
        }
        sleeve.invalidate();
        requestLayout();
        syncMotion();
    }

    private void requestPicture() {
        long ticket = binding.request();
        if (ticket == 0) return;
        removeCallbacks(retry);
        WeakReference<PlayerArtwork> target = new WeakReference<>(this);
        Ui.requestCover(source, ArtworkRules.COVER_PIXELS, bitmap -> {
            PlayerArtwork active = target.get();
            if (active != null) active.loaded(ticket, bitmap);
        });
    }

    private void loaded(long ticket, Bitmap bitmap) {
        boolean valid = bitmap != null && !bitmap.isRecycled();
        if (!binding.complete(ticket, valid)) return;
        if (valid) {
            // A failed 800 request can itself resolve through a smaller cached thumbnail.
            if (currentImage == null || bitmap.getWidth() >= currentImage.getWidth()) showPicture(bitmap);
        } else {
            if (currentImage == null) finishEntrance(); // failure must not leave the old song on screen
            if (!retried && attached && isShown()) {
                retried = true;
                postDelayed(retry, RETRY_DELAY_MS);
            }
        }
    }

    /** A preview or the previous track's outgoing layer never counts as a full image. */
    public boolean hasFullImage(String source) {
        return binding.hasFullImage(source) && currentImage != null && !currentImage.isRecycled();
    }

    /** Optional main-thread backdrop image. A matching 800px result always wins. */
    public void preview(String source, Bitmap bitmap) {
        if (bitmap == null || bitmap.isRecycled() || !binding.matches(source) || source.isEmpty()) return;
        if (!binding.allowsPreview(source) && currentImage != null && currentImage.getWidth() >= 480) return;
        if (currentImage == null || Math.min(bitmap.getWidth(), bitmap.getHeight()) >
                Math.min(currentImage.getWidth(), currentImage.getHeight())) showPicture(bitmap);
    }

    private void showPicture(Bitmap bitmap) {
        boolean first = currentImage == null;
        currentImage = bitmap;
        picture.setImageBitmap(bitmap);
        fallback.setVisibility(INVISIBLE);
        // A higher-resolution replacement changes pixels only, never the animation phase.
        if (!first) return;
        removeCallbacks(expireOutgoing);
        if (!record && motionEnabled()) {
            enterPending = true;
            transform(label, 0);
        } else finishEntrance();
        syncMotion();
    }

    private boolean motionEnabled() {
        return !reduced && (Build.VERSION.SDK_INT < 26 || ValueAnimator.areAnimatorsEnabled());
    }

    private static void applyScale(View view, float scale) {
        view.setScaleX(scale); view.setScaleY(scale);
    }

    private void transform(View layer, float visibility) {
        layer.setAlpha(visibility);
        applyScale(layer, 1f - (1f - ArtworkRules.ENTER_SCALE) * (1f - visibility));
        layer.setTranslationY(density * ArtworkRules.ENTER_Y_DP * (1f - visibility));
    }

    private void finishEntrance() {
        removeCallbacks(expireOutgoing);
        enterPending = false;
        entrance.cancel();
        transform(label, 1f);
        clearOutgoing();
    }

    private void clearOutgoing() {
        outgoing.setVisibility(INVISIBLE);
        transform(outgoing, 1f);
        outgoing.setImageDrawable(null);
    }

    private void runTransitions() {
        if (scalePending) {
            scalePending = false;
            resize.setFloatValues(sleeve.getScaleX(), ArtworkRules.pausedScale(paused));
            resize.start();
        } else if (resize.isStarted() && resize.isPaused()) resize.resume();
        if (enterPending) {
            enterPending = false;
            entrance.start();
        } else if (entrance.isStarted() && entrance.isPaused()) entrance.resume();
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec), h = MeasureSpec.getSize(heightSpec);
        setMeasuredDimension(w, h);
        int side = ArtworkRules.artPixels(w, h, density, neighbors);
        sleeve.measure(exact(side), exact(side));
        int width = exact(dp(ArtworkRules.NEIGHBOR_WIDTH_DP));
        int height = exact(dp(ArtworkRules.NEIGHBOR_HEIGHT_DP));
        previousButton.measure(width, height);
        nextButton.measure(width, height);
    }

    private static int exact(int px) { return MeasureSpec.makeMeasureSpec(px, MeasureSpec.EXACTLY); }

    @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        int w = right - left, h = bottom - top, side = sleeve.getMeasuredWidth();
        int x = (w - side) / 2, y = (h - side) / 2;
        sleeve.layout(x, y, x + side, y + side);
        sleeve.prepareShadow();
        boolean show = ArtworkRules.showNeighbors(w / density, h / density, neighbors);
        int inset = dp(ArtworkRules.neighborInset(w / density));
        previousButton.position(show, inset, h);
        nextButton.position(show, w - inset - nextButton.getMeasuredWidth(), h);
        syncMotion();
    }

    private final class Neighbor extends FrameLayout {
        private final ImageView thumb;
        private final ArtworkRules.Binding thumbnail = new ArtworkRules.Binding();
        private String source = "";
        private boolean rebound;
        Neighbor(int delta) {
            super(PlayerArtwork.this.getContext());
            thumb = image(getContext());
            thumb.setAlpha(ArtworkRules.THUMB_ALPHA);
            thumb.setBackground(Ui.round(Color.TRANSPARENT, ArtworkRules.THUMB_RADIUS_DP, getContext()));
            thumb.setClipToOutline(true);
            int size = dp(ArtworkRules.THUMB_SIZE_DP);
            addView(thumb, new LayoutParams(size, size, Gravity.CENTER));
            setOnClickListener(v -> actions.step(delta));
        }
        void bind(Entry item) {
            source = Ui.cover(item);
            rebound = true;
            setEnabled(item != null); setFocusable(item != null); setClickable(item != null);
            setContentDescription(item == null ? "" : item.title);
        }
        void position(boolean show, int x, int h) {
            int y = (h - getMeasuredHeight()) / 2;
            layout(x, y, x + getMeasuredWidth(), y + getMeasuredHeight());
            boolean visible = show && isEnabled();
            setVisibility(visible ? VISIBLE : INVISIBLE);
            String wanted = visible ? source : "";
            boolean changed = thumbnail.bind(wanted, false);
            if (changed) thumb.setImageDrawable(null);
            if (!changed && !rebound) return;
            rebound = false;
            long ticket = thumbnail.request();
            if (ticket == 0) return;
            WeakReference<ImageView> target = new WeakReference<>(thumb);
            ArtworkRules.Binding slot = thumbnail;
            Ui.requestCover(wanted, ArtworkRules.THUMB_PIXELS, bitmap -> {
                ImageView active = target.get();
                if (active != null && slot.complete(ticket, bitmap != null) && bitmap != null) active.setImageBitmap(bitmap);
            });
        }
    }

    /** The same pan recognizer is used on the sleeve, the title column and the compact bar. */
    public void bindSwipe(View view) { bindSwipe(view, actions); }
    public static void bindSwipe(View view, Actions actions) {
        view.setOnTouchListener(new Pan(view, actions));
    }

    private static final class Pan implements OnTouchListener, OnAttachStateChangeListener {
        private final Actions actions;
        private final View view;
        private final int slop;
        private final float density;
        private final Runnable hold;
        private float x, y;
        private boolean tracking, moved, held;
        Pan(View view, Actions actions) {
            this.view = view;
            this.actions = actions;
            slop = ViewConfiguration.get(view.getContext()).getScaledTouchSlop();
            density = view.getResources().getDisplayMetrics().density;
            hold = () -> {
                if (tracking && !moved && view.isShown()) held = view.performLongClick();
            };
            if (view.isLongClickable()) view.addOnAttachStateChangeListener(this);
        }
        @Override public void onViewAttachedToWindow(View v) { }
        @Override public void onViewDetachedFromWindow(View v) {
            tracking = false;
            v.removeCallbacks(hold);
        }
        @Override public boolean onTouch(View target, MotionEvent event) {
            int action = event.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN) {
                // Screen coordinates keep 32/55/64vp thresholds invariant under the paused transform.
                x = event.getRawX(); y = event.getRawY();
                tracking = true; moved = false; held = false;
                view.removeCallbacks(hold);
                if (view.isLongClickable()) view.postDelayed(hold, ViewConfiguration.getLongPressTimeout());
                if (view.getParent() != null) view.getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            }
            if (!tracking) return true;
            float dx = event.getRawX() - x, dy = event.getRawY() - y;
            if (Math.hypot(dx, dy) > slop) { moved = true; view.removeCallbacks(hold); }
            if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_DOWN
                    || action == MotionEvent.ACTION_UP) {
                tracking = false;
                view.removeCallbacks(hold);
                if (view.getParent() != null) view.getParent().requestDisallowInterceptTouchEvent(false);
                if (action == MotionEvent.ACTION_UP && !held) {
                    if (ArtworkRules.recognizedPan(dx / density, dy / density)) actions.swipe(dx / density, dy / density);
                    else if (!moved && view.isClickable()) view.performClick();
                }
            }
            return true;
        }
    }

    public void setRunning(boolean enabled) { requestedRunning = enabled; syncMotion(); }
    public float angle() { return angle; }
    public void setAngle(float degrees) {
        stopMotor();
        angle = ArtworkRules.normalizeAngle(degrees);
        label.setRotation(record ? angle : 0);
        syncMotion();
    }

    private void stopMotor() {
        if (motor != null) { motor.cancel(); motor = null; }
    }

    private void syncMotion() {
        View viewport = record ? label : sleeve;
        boolean visible = attached && isShown() && getWindowVisibility() == VISIBLE
                && viewport.getWidth() > 0 && viewport.getGlobalVisibleRect(visibleRect);
        boolean enabled = motionEnabled();
        if (!enabled) {
            finishEntrance();
            resize.cancel();
            scalePending = false;
            applyScale(sleeve, ArtworkRules.pausedScale(paused));
        } else if (visible) {
            runTransitions();
        } else {
            entrance.pause();
            resize.pause();
        }
        if (!ArtworkRules.spin(record, requestedRunning, paused, visible, !enabled)) {
            if (motor != null) motor.pause();
            return;
        }
        if (motor != null && motor.isStarted()) {
            if (motor.isPaused()) motor.resume();
            return;
        }
        motor = ValueAnimator.ofFloat(angle, angle + 360f);
        motor.setDuration(ArtworkRules.ROTATION_PERIOD_MS);
        motor.setInterpolator(new LinearInterpolator());
        motor.setRepeatCount(ValueAnimator.INFINITE);
        motor.addUpdateListener(a -> {
            angle = ArtworkRules.normalizeAngle((Float) a.getAnimatedValue());
            label.setRotation(angle);
        });
        motor.start();
    }

    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached = true;
        getViewTreeObserver().addOnScrollChangedListener(scrollListener);
        requestPicture();
        syncMotion();
    }
    @Override protected void onDetachedFromWindow() {
        attached = false;
        getViewTreeObserver().removeOnScrollChangedListener(scrollListener);
        removeCallbacks(retry);
        // Remove posted callbacks while this View still owns the old window's Handler.
        // A real transition, unlike a waiting placeholder, will resume on reattachment.
        if (currentImage == null) finishEntrance();
        syncMotion();
        super.onDetachedFromWindow();
    }
    @Override protected void onVisibilityChanged(View v, int visibility) {
        super.onVisibilityChanged(v, visibility);
        if (attached) syncMotion();
    }
    @Override protected void onWindowVisibilityChanged(int visibility) {
        super.onWindowVisibilityChanged(visibility);
        if (attached) syncMotion();
    }

    private int dp(float value) { return Ui.dp(getContext(), value); }

    /** Static grooves and center pin; only the clipped 65% label rotates. */
    private final class Sleeve extends FrameLayout {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        private final RectF bounds = new RectF();
        private Bitmap shadow;
        private int shadowRadius = -1, shadowSide;
        Sleeve(Context context) {
            super(context);
            setWillNotDraw(false);
            setClipChildren(false); // Each layer clips its own corners, including during slideY.
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int side = MeasureSpec.getSize(widthSpec);
            setMeasuredDimension(side, side);
            // Keep both layers measured even when no outgoing picture is currently visible.
            // Switching record style must not rely on changing a cached LayoutParams in place.
            int size = exact(ArtworkRules.labelPixels(side, record));
            label.measure(size, size);
            outgoing.measure(exact(side), exact(side));
        }

        @Override protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
            int side = right - left, inner = label.getMeasuredWidth();
            int inset = (side - inner) / 2;
            outgoing.layout(0, 0, side, side);
            label.layout(inset, inset, inset + inner, inset + inner);
        }

        void prepareShadow() {
            if (getWidth() == 0) return;
            int logical = Math.max(1, Math.round(getWidth() / density));
            int corner = record ? -1 : radiusDp;
            if (shadow == null || shadowRadius != corner || shadowSide != logical) {
                shadowRadius = corner;
                shadowSide = logical;
                shadow = makeShadow(logical, record ? logical / 2f : Math.min(logical / 2f, radiusDp));
                invalidate();
            }
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float side = getWidth(), c = side / 2f;
            if (side <= 0 || shadow == null) return;
            float pad = (shadow.getWidth() - shadowSide) * side / (2 * shadowSide);
            bounds.set(-pad, -pad, side + pad, side + pad);
            paint.setAlpha(255);
            canvas.drawBitmap(shadow, null, bounds, paint);
            if (!record) return;
            paint.setStyle(Paint.Style.FILL); paint.setColor(palette.vinyl);
            canvas.drawCircle(c, c, c, paint);
            paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(density);
            paint.setColor(Palette.withAlpha(palette.accent, Math.round(255 * .26f)));
            for (int i = 0; i < ArtworkRules.RING_COUNT; i++) {
                float r = (ArtworkRules.ringDiameter(side, i) - density) / 2f;
                if (r > 0) canvas.drawCircle(c, c, r, paint);
            }
        }

        // Cache just the low-frequency shadow at logical resolution. No software layer for rotation.
        private Bitmap makeShadow(int size, float radius) {
            int pad = Math.round(ArtworkRules.SHADOW_RADIUS_DP * 2 + ArtworkRules.SHADOW_OFFSET_DP);
            Bitmap layer = Bitmap.createBitmap(size + pad * 2, size + pad * 2, Bitmap.Config.ARGB_8888);
            Canvas mask = new Canvas(layer);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setShadowLayer(ArtworkRules.SHADOW_RADIUS_DP, 0, ArtworkRules.SHADOW_OFFSET_DP, ArtworkRules.SHADOW_COLOR);
            mask.drawRoundRect(pad, pad, pad + size, pad + size, radius, radius, p);
            p.clearShadowLayer();
            p.setXfermode(new PorterDuffXfermode(PorterDuff.Mode.CLEAR));
            mask.drawRoundRect(pad, pad, pad + size, pad + size, radius, radius, p);
            return layer;
        }

        @Override protected void dispatchDraw(Canvas canvas) {
            super.dispatchDraw(canvas);
            if (!record) return;
            float c = getWidth() / 2f, outer = Math.min(c, density * ArtworkRules.CENTER_HOLE_DP / 2f);
            paint.setStyle(Paint.Style.FILL); paint.setColor(palette.vinyl);
            canvas.drawCircle(c, c, outer, paint);
            paint.setColor(palette.surface);
            canvas.drawCircle(c, c, Math.max(0, outer - density * ArtworkRules.CENTER_HOLE_BORDER_DP), paint);
        }
    }
}
