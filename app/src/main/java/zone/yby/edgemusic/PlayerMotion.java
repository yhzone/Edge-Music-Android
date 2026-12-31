package zone.yby.edgemusic;

import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.text.InputType;
import android.text.method.PasswordTransformationMethod;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.EditText;

import java.util.ArrayList;
import java.util.List;

/** MusicPage shared-axis order. Never retain old interactive views, settings or sign-in surfaces. */
final class PlayerMotion {
    static final PathInterpolator EASE = new PathInterpolator(MotionRules.X1, MotionRules.Y1, MotionRules.X2, MotionRules.Y2);
    // Index.ets preferences root: pageMotion('tabs', 12, 0.995); MusicPage detailMotion.
    static final int SETTINGS_RISE = 12;
    static final float SETTINGS_SCALE = .995f;
    static final float MINI_SCALE = .97f;
    static int enterDuration() { return MotionRules.NORMAL; }
    static int leaveDuration() { return MotionRules.FAST; }
    static int detailEnterX(boolean wide) { return wide ? 10 : 24; }
    static int detailLeaveX(boolean wide) { return wide ? -6 : 12; }

    private View snapshot;
    private ViewGroup overlayHost;
    private ValueAnimator axis;
    private ValueAnimator chrome;
    private int direction, detailOffset;
    private float scaleFrom = 1, rise;
    private boolean showingLayer, immersiveLeave, settingsEnter;
    private View enterHeader, enterMenu;
    private final List<Fade> pending = new ArrayList<>();
    private final List<Fade> active = new ArrayList<>();
    private final List<View> layerViews = new ArrayList<>();
    private Fade miniFade;

    /** A non-interactive visual copy of an outgoing region, removed when its short fade ends. */
    private static final class Fade {
        final View view;
        final ViewGroup host;
        final ValueAnimator animator;
        Fade(View view, ViewGroup host, ValueAnimator animator) {
            this.view = view; this.host = host; this.animator = animator;
        }
    }

    static void press(View button, boolean square, boolean reduced) {
        if (reduced) return;
        android.animation.StateListAnimator states = new android.animation.StateListAnimator();
        for (boolean pressed : new boolean[]{true, false}) {
            float scale = pressed ? PlayerEffectRules.pressScale(square) : 1;
            android.animation.ObjectAnimator animator = android.animation.ObjectAnimator.ofPropertyValuesHolder(button,
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, scale),
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, scale));
            animator.setInterpolator(EASE); animator.setDuration(PlayerEffectRules.pressDuration(reduced));
            states.addState(pressed ? new int[]{android.R.attr.state_enabled, android.R.attr.state_pressed} : new int[0], animator);
        }
        button.setStateListAnimator(states);
    }

    private void clearSnapshot() {
        if (snapshot != null) {
            if (overlayHost != null) overlayHost.getOverlay().remove(snapshot);
            snapshot.setBackground(null);
            snapshot = null; overlayHost = null;
        }
    }
    private void clearFades() {
        for (Fade fade : new ArrayList<>(pending)) cancelFade(fade);
        for (Fade fade : new ArrayList<>(active)) cancelFade(fade);
        pending.clear(); active.clear(); miniFade = null;
    }
    private void cancelFade(Fade fade) {
        fade.animator.removeAllListeners();
        fade.animator.removeAllUpdateListeners();
        fade.animator.cancel();
        releaseFade(fade);
    }
    private void releaseFade(Fade fade) {
        try { fade.host.getOverlay().remove(fade.view); } catch (RuntimeException unsupported) { }
        active.remove(fade); pending.remove(fade);
        if (miniFade == fade) miniFade = null;
    }
    private void startFade(Fade fade) {
        pending.remove(fade);
        if (active.contains(fade)) return;
        try { fade.host.getOverlay().add(fade.view); }
        catch (RuntimeException unsupported) { releaseFade(fade); return; }
        active.add(fade);
        fade.animator.start();
    }
    // Credentials must never be painted into a retained bitmap. The OMSP token field uses a
    // password transformation; when any such field exists this region simply skips its exit.
    static boolean containsCredentialInput(View root) {
        if (root instanceof EditText) {
            EditText field = (EditText)root;
            int input = field.getInputType(), kind = input & InputType.TYPE_MASK_CLASS;
            int variation = input & InputType.TYPE_MASK_VARIATION;
            boolean password = (kind == InputType.TYPE_CLASS_TEXT
                    && (variation == InputType.TYPE_TEXT_VARIATION_PASSWORD
                    || variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    || variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD))
                || (kind == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
                || field.getTransformationMethod() instanceof PasswordTransformationMethod;
            if (password) return true;
        }
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup)root;
            for (int i = 0; i < group.getChildCount(); i++)
                if (containsCredentialInput(group.getChildAt(i))) return true;
        }
        return false;
    }
    private Fade captureFade(View source, float endAlpha, int duration, float endXDp) {
        if (source == null || !source.isShown() || containsCredentialInput(source)) return null;
        int w = source.getWidth(), h = source.getHeight();
        if (w <= 0 || h <= 0) return null;
        ViewGroup host = source.getParent() instanceof ViewGroup ? (ViewGroup)source.getParent() : null;
        if (host == null) return null;
        try {
            float scale = Math.min(1f, 880f / Math.max(w, h));
            Bitmap image = Bitmap.createBitmap(Math.max(1, Math.round(w * scale)), Math.max(1, Math.round(h * scale)), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(image); c.scale(scale, scale); source.draw(c);
            final View copy = new View(source.getContext());
            copy.layout(source.getLeft(), source.getTop(), source.getRight(), source.getBottom());
            copy.setBackground(new BitmapDrawable(source.getResources(), image));
            copy.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            copy.setClickable(false); copy.setFocusable(false);
            copy.setScaleX(source.getScaleX()); copy.setScaleY(source.getScaleY());
            copy.setTranslationY(source.getTranslationY());
            float startX = source.getTranslationX(), endX = Ui.dp(source.getContext(), endXDp);
            copy.setTranslationX(startX);
            copy.setAlpha(source.getAlpha());
            if (copy.getAlpha() <= 0f && endAlpha <= 0f) return null;
            final ValueAnimator animator = ValueAnimator.ofFloat(copy.getAlpha(), endAlpha);
            animator.setDuration(duration); animator.setInterpolator(EASE);
            animator.addUpdateListener(a -> {
                copy.setAlpha((float)a.getAnimatedValue());
                copy.setTranslationX(startX + (endX - startX) * a.getAnimatedFraction());
            });
            final Fade fade = new Fade(copy, host, animator);
            animator.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator a) { releaseFade(fade); }
            });
            return fade;
        } catch (RuntimeException | OutOfMemoryError unsupported) { return null; }
    }
    private void queueFade(View source, float endAlpha, int duration, float endXDp) {
        Fade fade = captureFade(source, endAlpha, duration, endXDp);
        if (fade != null) pending.add(fade);
    }
    private static void reset(View view) {
        if (view == null) return;
        view.animate().cancel();
        view.setAlpha(1); view.setTranslationX(0); view.setTranslationY(0);
        view.setScaleX(1); view.setScaleY(1);
    }
    private void rememberLayer(View view) {
        if (view != null && !layerViews.contains(view)) layerViews.add(view);
    }
    // A software snapshot is optional on hardware-only content. The caller only records the
    // non-editable outgoing pane, never a form that could keep stale input interactive.
    private void capture(ViewGroup pane) {
        snapshot = null; overlayHost = null;
        int w = pane.getWidth(), h = pane.getHeight();
        if (w <= 0 || h <= 0 || !pane.isShown()) return;
        try {
            float scale = Math.min(1f, 880f / Math.max(w, h));
            Bitmap image = Bitmap.createBitmap(Math.max(1, Math.round(w * scale)), Math.max(1, Math.round(h * scale)), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(image); c.scale(scale, scale); pane.draw(c);
            overlayHost = (ViewGroup)pane.getParent();
            snapshot = new View(pane.getContext()); snapshot.layout(pane.getLeft(), pane.getTop(), pane.getRight(), pane.getBottom());
            snapshot.setBackground(new BitmapDrawable(pane.getResources(), image));
        } catch (RuntimeException | OutOfMemoryError unsupported) { snapshot = null; overlayHost = null; }
    }
    void stop(ViewGroup pane) {
        if (chrome != null) chrome.cancel();
        if (axis != null) { axis.cancel(); axis = null; }
        clearSnapshot();
        clearFades();
        reset(pane); pane.setClipBounds(null);
        for (View view : new ArrayList<>(layerViews)) reset(view);
        layerViews.clear();
        direction = detailOffset = 0; showingLayer = false; immersiveLeave = false;
        settingsEnter = false; enterHeader = null; enterMenu = null;
    }
    /** Outgoing mini cover, keyed by URL in Core. Only a short non-interactive opacity fade remains. */
    void leaveMini(View mini) {
        clearMiniFade();
        Fade fade = captureFade(mini, 0, leaveDuration(), 0);
        if (fade == null) return;
        miniFade = fade;
        startFade(fade);
    }
    void clearMiniFade() {
        Fade fade = miniFade;
        miniFade = null;
        if (fade != null) cancelFade(fade);
    }
    // PageMotion's asymmetric leave for the two bottom bars. Only these non-editable
    // controls are recorded; the underlying pane can immediately use its new dimensions.
    void leaveBars(ViewGroup root, View mini, View tabs) {
        if ((mini == null && tabs == null) || root.getWidth() == 0) return;
        int top = Math.min(mini == null ? root.getHeight() : mini.getTop(), tabs == null ? root.getHeight() : tabs.getTop());
        int h = root.getHeight() - top;
        if (h <= 0 || top < 0) return;
        BitmapDrawable bars;
        try {
            float ratio = Math.min(1f, 880f / Math.max(root.getWidth(), h));
            Bitmap b = Bitmap.createBitmap(Math.max(1, Math.round(root.getWidth()*ratio)), Math.max(1, Math.round(h*ratio)), Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(b); c.scale(ratio, ratio);
            for (View v : new View[]{mini, tabs}) if (v != null && v.isShown()) {
                c.save(); c.translate(v.getLeft(), v.getTop() - top); v.draw(c); c.restore();
            }
            bars = new BitmapDrawable(root.getResources(), b);
        } catch (RuntimeException | OutOfMemoryError unavailable) { return; }
        bars.setBounds(0, top, root.getWidth(), root.getHeight());
        root.getOverlay().add(bars);
        chrome = ValueAnimator.ofInt(255, 0);
        chrome.setDuration(MotionRules.FAST); chrome.setInterpolator(EASE);
        chrome.addUpdateListener(a -> bars.setAlpha((int)a.getAnimatedValue()));
        chrome.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) { root.getOverlay().remove(bars); chrome = null; }
        });
        chrome.start();
    }
    void before(ViewGroup pane, ShellPresentation old, ShellPresentation next, boolean reduced, String rendered, String section) {
        before(pane, null, null, old, next, reduced, rendered, section);
    }
    void before(ViewGroup pane, View header, View menu, ShellPresentation old, ShellPresentation next, boolean reduced, String rendered, String section) {
        direction = detailOffset = 0; showingLayer = false; immersiveLeave = false;
        settingsEnter = false; enterHeader = null; enterMenu = null;
        boolean changeSection = old != null && old.settings && next.settings
            && !rendered.equals(next.pane + ":" + section);
        if (!reduced && old != null && old.pane.equals(next.pane) && !changeSection) return;
        stop(pane);
        if (reduced || old == null || !pane.isShown()) return;
        if (changeSection) {
            // detailMotion leave alpha + x (-6 wide / 12 narrow) for 150ms, then enter x=10/24.
            queueFade(pane, 0, leaveDuration(), detailLeaveX(next.settingsWide));
            if (next.settingsWide || !"settings".equals(next.pane)) detailOffset = detailEnterX(next.settingsWide);
            return;
        }
        if (old.isImmersive && !next.isImmersive) {
            // Stage/clock leave with only the old pane's opacity, never a transform. The new page
            // renders immediately; a missing snapshot simply skips this short exit.
            capture(pane);
            immersiveLeave = snapshot != null;
            return;
        }
        if (old.settings && !next.settings) {
            // Index.ets preferences root leaves with pageMotion's asymmetric fast opacity only.
            // The new page is already painted underneath; these copies cannot receive input.
            queueFade(header, 0, leaveDuration(), 0);
            if (old.settingsWide) queueFade(menu, 0, leaveDuration(), 0);
            queueFade(pane, 0, leaveDuration(), 0);
        }
        if (next.isImmersive || (next.settings && !old.settings)) {
            showingLayer = true;
            settingsEnter = next.settings;
            if (settingsEnter) { enterHeader = header; enterMenu = menu; }
            scaleFrom = next.settings ? SETTINGS_SCALE : "stage".equals(next.pane) ? .98f : .99f;
            rise = next.settings ? SETTINGS_RISE : 0;
            return;
        }
        direction = PlayerVisuals.direction(old.pane, next.pane, false);
        int w = pane.getWidth(), h = pane.getHeight();
        if (direction == 0 || w <= 0 || h <= 0 || !pane.isShown()) { direction = 0; return; }
        // Limit transient storage even on tablets. A software snapshot is optional on hardware-only content.
        capture(pane);
    }
    void after(ViewGroup pane) {
        if (!pending.isEmpty()) for (Fade fade : new ArrayList<>(pending)) startFade(fade);
        if (immersiveLeave) {
            immersiveLeave = false;
            if (snapshot == null || overlayHost == null) { clearSnapshot(); return; }
            try { overlayHost.getOverlay().add(snapshot); }
            catch (RuntimeException unsupported) { clearSnapshot(); return; }
            snapshot.setAlpha(1);
            axis = ValueAnimator.ofFloat(1, 0);
            axis.setDuration(MotionRules.FAST);
            axis.setInterpolator(EASE);
            axis.addUpdateListener(a -> snapshot.setAlpha((float)a.getAnimatedValue()));
            axis.addListener(new android.animation.AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(android.animation.Animator a) {
                    if (a != axis) return;
                    clearSnapshot(); axis = null;
                }
            });
            axis.start();
            return;
        }
        if (detailOffset != 0) {
            pane.setTranslationX(Ui.dp(pane.getContext(), detailOffset)); pane.setAlpha(0);
            pane.animate().alpha(1).translationX(0).setDuration(enterDuration()).setInterpolator(EASE).start();
            return;
        }
        if (showingLayer) {
            enter(pane, rise, scaleFrom);
            if (settingsEnter) {
                if (enterHeader != null) { rememberLayer(enterHeader); enter(enterHeader, rise, scaleFrom); }
                if (enterMenu != null && enterMenu.isShown()) {
                    rememberLayer(enterMenu); enter(enterMenu, rise, scaleFrom);
                }
            }
            return;
        }
        if (direction == 0) return;
        int shift = Ui.dp(pane.getContext(), MotionRules.AXIS_DP) * direction;
        boolean fading = snapshot != null && overlayHost != null;
        if (fading) overlayHost.getOverlay().add(snapshot);
        pane.setTranslationX(shift); pane.setAlpha(0);
        axis = ValueAnimator.ofFloat(0, 1);
        axis.setInterpolator(new android.view.animation.LinearInterpolator());
        axis.setDuration(MotionRules.NORMAL);
        android.graphics.Rect clip = new android.graphics.Rect();
        axis.addUpdateListener(a -> {
            float t = a.getAnimatedFraction(), travel = EASE.getInterpolation(t);
            slide(pane, shift * (1 - travel), clip);
            pane.setAlpha(EASE.getInterpolation(PlayerEffectRules.axisEnterAlpha(t)));
            if (snapshot != null) {
                slide(snapshot, -shift * travel, clip);
                snapshot.setAlpha(1 - EASE.getInterpolation(MotionRules.segment(t, false)));
            }
        });
        axis.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) {
                if (a != axis) return;
                clearSnapshot(); pane.setAlpha(1); pane.setTranslationX(0); pane.setClipBounds(null); axis = null;
            }
        });
        axis.start();
    }
    private static void slide(View target, float dx, android.graphics.Rect clip) {
        target.setTranslationX(dx);
        int x = Math.round(dx);
        clip.set(Math.max(0, -x), 0, Math.max(0, target.getWidth() - Math.max(x, 0)), target.getHeight());
        target.setClipBounds(clip);
    }
    static void enter(View view, float riseDp, float scale) {
        view.animate().cancel();
        view.setAlpha(0); view.setTranslationY(Ui.dp(view.getContext(), riseDp));
        view.setScaleX(scale); view.setScaleY(scale);
        view.animate().translationY(0).scaleX(1).scaleY(1).alpha(1).setInterpolator(EASE).setDuration(enterDuration()).start();
    }
    static void burst(ViewGroup root, View heart, int color, int count, int sizeDp) {
        int[] a = new int[2], b = new int[2]; heart.getLocationInWindow(a); root.getLocationInWindow(b);
        int x = a[0] - b[0] + heart.getWidth()/2, y = a[1] - b[1] + heart.getHeight()/2;
        int d = Ui.dp(root.getContext(), sizeDp);
        ValueAnimator animator = ValueAnimator.ofFloat(0, 1);
        animator.setInterpolator(new android.view.animation.LinearInterpolator());
        MotionRules.Dot[] dots = new MotionRules.Dot[Math.max(0, Math.min(count, 240))];
        java.util.Random rng = new java.util.Random();
        for (int i = 0; i < dots.length; i++) dots[i] = new MotionRules.Dot(rng);
        View particles = new View(root.getContext()) {
            final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            final android.graphics.Path mask = new android.graphics.Path();
            @Override protected void onDraw(Canvas canvas) {
                float t = animator.getAnimatedFraction();
                float r = d * .5f;
                if (mask.isEmpty()) mask.addCircle(r, r, r, android.graphics.Path.Direction.CW);
                canvas.save(); canvas.clipPath(mask); paint.setColor(color);
                for (MotionRules.Dot dot : dots) if (dot.at(t)) {
                    float px = (float)(r + dot.x*r), py = (float)(r + dot.y*r), radius = (float)(dot.size*r);
                    paint.setAlpha((int)(255 * dot.alpha * .18)); canvas.drawCircle(px, py, radius * 2.1f, paint);
                    paint.setAlpha((int)(255 * dot.alpha)); canvas.drawCircle(px, py, radius, paint);
                }
                canvas.restore();
            }
        };
        particles.layout(x - d/2, y - d/2, x - d/2 + d, y - d/2 + d);
        root.getOverlay().add(particles);
        animator.addUpdateListener(a1 -> particles.invalidate());
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a1) { root.getOverlay().remove(particles); }
        });
        animator.setDuration(MotionRules.BURST_MS); animator.start();
    }
}
