package zone.yby.edgemusic;

import android.content.Context;
import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.view.View;

/** Index.stageBackdrop, painted behind the full foreground rather than inside the player card. */
final class PlayerBackdrop extends View {
    private final Paint shade = new Paint(), paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF destination = new RectF();
    private int accent, canvas, opacity, base, targetBase;
    private boolean stage, expanded, previousStage;
    private Bitmap picture, previous;
    private float previousAlpha, mix = 1, gradientAlpha, startGradient;
    private ValueAnimator fade, color;
    PlayerBackdrop(Context context) {
        super(context); setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void display(Palette colors, boolean expanded, boolean stage, boolean immersive, Bitmap image, int opacity, boolean reduced) {
        int background = immersive ? 0xff050506 : colors.canvas;
        if (base == 0 || reduced || targetBase != background) {
            if (color != null) color.cancel();
            targetBase = background;
            if (reduced || base == 0 || base == background) base = targetBase;
            else {
                color = ValueAnimator.ofArgb(base, targetBase);
                color.setInterpolator(PlayerMotion.EASE); color.setDuration(MotionRules.NORMAL);
                color.addUpdateListener(v -> { base = (int)v.getAnimatedValue(); invalidate(); });
                color.start();
            }
        }
        if (!expanded && !stage) image = null;
        int desired = stage ? 28 : opacity;
        boolean change = this.expanded != expanded || picture != image || this.stage != stage || this.opacity != desired;
        if (accent != colors.accent || canvas != colors.canvas) {
            accent = colors.accent; canvas = colors.canvas; gradient(getHeight());
        }
        if (!change && !reduced) { invalidate(); return; }
        if (fade != null) fade.cancel();
        // Keep at most one outgoing blurred layer. A selection clears the session immediately,
        // but a new image arriving during its fade must not flash the bare canvas in between.
        float visible = picture == null ? 0 : this.opacity * mix;
        previousAlpha *= 1 - mix;
        if (visible >= previousAlpha) { previous = picture; previousStage = this.stage; previousAlpha = visible; }
        startGradient = gradientAlpha;
        this.stage = stage; this.expanded = expanded; picture = image; this.opacity = desired;
        if (reduced || !isAttachedToWindow()) { settle(); return; }
        mix = 0;
        fade = ValueAnimator.ofFloat(0, 1);
        fade.setDuration(stage ? MotionRules.NORMAL : expanded ? MotionRules.SLOW : MotionRules.FAST);
        fade.setInterpolator(PlayerMotion.EASE);
        fade.addUpdateListener(a -> {
            mix = a.getAnimatedFraction();
            gradientAlpha = startGradient + ((this.expanded ? 1 : 0) - startGradient) * mix;
            if (mix >= 1) { previous = null; previousAlpha = 0; }
            invalidate();
        });
        fade.start();
    }
    void settle() {
        if (fade != null) { fade.cancel(); fade = null; }
        if (color != null) { color.cancel(); color = null; }
        base = targetBase; previous = null; previousAlpha = 0;
        gradientAlpha = expanded ? 1 : 0; mix = 1; invalidate();
    }
    @Override protected void onDetachedFromWindow() { settle(); super.onDetachedFromWindow(); }
    @Override protected void onDraw(Canvas c) {
        c.drawColor(base);
        if (gradientAlpha > 0) {
            shade.setAlpha(Math.round(36 * gradientAlpha)); c.drawRect(0, 0, getWidth(), getHeight(), shade);
        }
        drawLayer(c, previous, previousStage, previousAlpha * (1 - mix));
        drawLayer(c, picture, stage, opacity * mix);
    }
    private void gradient(int h) {
        if (h > 0) shade.setShader(new LinearGradient(0, 0, 0, h * .85f, accent, canvas, Shader.TileMode.CLAMP));
        shade.setAlpha(36);
    }
    @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) { gradient(h); }
    private void drawLayer(Canvas c, Bitmap picture, boolean stage, float opacity) {
        if (picture == null || opacity <= 0) return;
        float side = Math.max(getWidth(), getHeight()) * (stage ? 1.2f : 1.16f);
        float x = (getWidth() - side) / 2, y = (getHeight() - side) / 2;
        destination.set(x, y, x + side, y + side);
        paint.setAlpha(Math.round(255 * opacity / 100f));
        c.drawBitmap(picture, null, destination, paint);
    }
    static final class Frames {
        final Bitmap preview, session, backdrop, stage;
        final String source;
        final int sample;
        Frames(String source, Bitmap bitmap, int blur) {
            this.source = source; preview = bitmap;
            int size = Math.min(bitmap.getWidth(), bitmap.getHeight());
            Bitmap square = Bitmap.createBitmap(bitmap, (bitmap.getWidth() - size) / 2, (bitmap.getHeight() - size) / 2, size, size);
            session = Bitmap.createScaledBitmap(square, 480, 480, true);
            int[] pixels = new int[64 * 64];
            Bitmap.createScaledBitmap(session, 64, 64, true).getPixels(pixels, 0, 64, 0, 0, 64, 64);
            sample = PlayerVisuals.sample(pixels);
            backdrop = soften(session, 256, blur);
            stage = soften(session, 320, 72);
        }
        private static Bitmap soften(Bitmap src, int side, int blur) {
            Bitmap small = Bitmap.createScaledBitmap(src, side, side, true);
            if (blur <= 0) return small;
            int[] pixels = new int[side * side];
            small.getPixels(pixels, 0, side, 0, 0, side, side);
            PlayerVisuals.soften(pixels, side, Math.max(1, Math.round(blur * side / 720f)));
            return Bitmap.createBitmap(pixels, side, side, Bitmap.Config.ARGB_8888);
        }
    }
}
