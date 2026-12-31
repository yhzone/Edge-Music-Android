package zone.yby.edgemusic;

import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;

/** MusicPage shared-axis order. Never retain old interactive views, settings or sign-in surfaces. */
final class PlayerMotion {
    static final PathInterpolator EASE = new PathInterpolator(MotionRules.X1, MotionRules.Y1, MotionRules.X2, MotionRules.Y2);
    private View snapshot;
    private ViewGroup overlayHost;
    private ValueAnimator axis;
    private ValueAnimator chrome;
    private int direction, detailOffset;
    private float scaleFrom = 1, rise;
    private boolean showingLayer, immersiveLeave;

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
        pane.animate().cancel(); pane.setAlpha(1); pane.setTranslationX(0); pane.setTranslationY(0);
        pane.setScaleX(1); pane.setScaleY(1); pane.setClipBounds(null);
        direction = detailOffset = 0; showingLayer = false; immersiveLeave = false;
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
        direction = detailOffset = 0; showingLayer = false; immersiveLeave = false;
        boolean changeSection = old != null && old.settings && next.settings
            && !rendered.equals(next.pane + ":" + section);
        if (!reduced && old != null && old.pane.equals(next.pane) && !changeSection) return;
        stop(pane);
        if (reduced || old == null || !pane.isShown()) return;
        if (changeSection) {
            // PageMotion.detailMotion enter only: do not snapshot or keep old account forms.
            if (next.settingsWide || !"settings".equals(next.pane)) detailOffset = next.settingsWide ? 10 : 24;
            return;
        }
        if (old.isImmersive && !next.isImmersive) {
            // Stage/clock leave with only the old pane's opacity, never a transform. The new page
            // renders immediately; a missing snapshot simply skips this short exit.
            capture(pane);
            immersiveLeave = snapshot != null;
            return;
        }
        if (next.isImmersive || (next.settings && !old.settings)) {
            showingLayer = true;
            scaleFrom = next.settings ? .995f : "stage".equals(next.pane) ? .98f : .99f;
            rise = next.settings ? 12 : 0;
            return;
        }
        direction = PlayerVisuals.direction(old.pane, next.pane, false);
        int w = pane.getWidth(), h = pane.getHeight();
        if (direction == 0 || w <= 0 || h <= 0 || !pane.isShown()) { direction = 0; return; }
        // Limit transient storage even on tablets. A software snapshot is optional on hardware-only content.
        capture(pane);
    }
    void after(ViewGroup pane) {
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
            pane.animate().alpha(1).translationX(0).setDuration(MotionRules.NORMAL).setInterpolator(EASE).start();
            return;
        }
        if (showingLayer) { enter(pane, rise, scaleFrom); return; }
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
        view.animate().translationY(0).scaleX(1).scaleY(1).alpha(1).setInterpolator(EASE).setDuration(MotionRules.NORMAL).start();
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
