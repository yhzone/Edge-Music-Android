package zone.yby.edgemusic;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.lang.ref.WeakReference;
import java.util.concurrent.Executors;

/** Small Android equivalent of the SparkUI primitives used by the 3.5 screens. */
public final class Ui {
    public static Palette colors = new Palette(true, "blue");
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final CoverDecoder DECODER = new CoverDecoder();
    private static final CoverRequests.Bindings<ImageView> BINDINGS = new CoverRequests.Bindings<>();
    // Session (480) and player (800) may load together. Keep the same four-worker ceiling.
    private static final CoverRequests<Bitmap> COVERS = new CoverRequests<>(DECODER,
            (int)Math.min(24L * 1024 * 1024, Runtime.getRuntime().maxMemory() / 6),
            Executors.newFixedThreadPool(2), Executors.newFixedThreadPool(2), MAIN::post);

    public static int dp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()));
    }
    public static int sp(Context c, float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, c.getResources().getDisplayMetrics()));
    }
    public static LinearLayout column(Context c) {
        LinearLayout v = new LinearLayout(c); v.setOrientation(LinearLayout.VERTICAL); return v;
    }
    public static LinearLayout row(Context c) {
        LinearLayout v = new LinearLayout(c); v.setOrientation(LinearLayout.HORIZONTAL);
        v.setGravity(Gravity.CENTER_VERTICAL); return v;
    }
    public static GradientDrawable round(int color, float radius, Context c) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(c, radius)); return d;
    }
    public static GradientDrawable outline(int fill, int stroke, float radius, Context c) {
        GradientDrawable d = round(fill, radius, c); d.setStroke(dp(c, 1), stroke); return d;
    }
    public static GradientDrawable gradient(int[] colors, float radius, Context c, boolean horizontal) {
        GradientDrawable d = new GradientDrawable();
        d.setOrientation(horizontal ? GradientDrawable.Orientation.LEFT_RIGHT : GradientDrawable.Orientation.TOP_BOTTOM);
        d.setColors(colors); d.setCornerRadius(dp(c, radius)); return d;
    }
    public static TextView text(Context c, String value, float size, int color, boolean bold) {
        TextView t = new TextView(c); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        t.setLineSpacing(0, 1.12f); return t;
    }
    public static TextView title(Context c, String value, float size) {
        return text(c, value, size, colors.ink, true);
    }
    public static TextView muted(Context c, String value, float size) {
        return text(c, value, size, colors.muted, false);
    }
    public static TextView button(Context c, String label, boolean primary, View.OnClickListener click) {
        TextView b = text(c, label, 13, primary ? colors.primaryForeground : colors.ink, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(c, 16), dp(c, 10), dp(c, 16), dp(c, 10));
        b.setBackground(primary ? round(colors.accent, 14, c) : round(colors.surface, 14, c));
        b.setOnClickListener(click);
        b.setClickable(true);
        return b;
    }
    public static TextView ghost(Context c, String label, View.OnClickListener click) {
        TextView b = text(c, label, 14, colors.accent, false);
        b.setGravity(Gravity.CENTER); b.setPadding(dp(c, 10), dp(c, 8), dp(c, 10), dp(c, 8));
        b.setBackground(round(colors.accentSoft, 14, c));
        b.setOnClickListener(click); b.setClickable(true); return b;
    }
    public static TextView label(Context c, String value) {
        TextView t = text(c, value, 13, colors.muted, true);
        t.setPadding(dp(c, 6), dp(c, 8), dp(c, 6), dp(c, 6)); return t;
    }
    public static LinearLayout card(Context c, float radius) {
        LinearLayout v = column(c);
        v.setBackground(round(colors.surface, radius, c));
        v.setPadding(dp(c, 16), dp(c, 14), dp(c, 16), dp(c, 14));
        return v;
    }
    public static LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }
    public static LinearLayout.LayoutParams weight() { return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1); }
    public static View spacer(Context c, int h) { View v = new View(c); v.setLayoutParams(new LinearLayout.LayoutParams(1, dp(c, h))); return v; }
    public static FrameLayout art(Context c, String url, int size, int radius) {
        return art(c, url, size, radius, size <= 48 ? 160 : 400);
    }
    public static FrameLayout art(Context c, String url, int size, int radius, int sizePx) {
        FrameLayout f = new FrameLayout(c);
        f.setLayoutParams(new LinearLayout.LayoutParams(dp(c, size), dp(c, size)));
        f.setBackground(round(colors.coverMuted, radius, c));
        f.setClipToOutline(true);
        f.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        TextView glyph = text(c, "♫", Math.max(12, size / 3f), colors.accent, true);
        glyph.setGravity(Gravity.CENTER);
        f.addView(glyph, new FrameLayout.LayoutParams(-1, -1));
        if (url != null && !url.isEmpty()) {
            // MusicPage uses 160px for list rows and 400px for cards. Avoid undersampling high DPI.
            int pixels = Math.max(sizePx, dp(c, size));
            CoverView image = new CoverView(c);
            image.source = url;
            image.pixels = pixels;
            f.addView(image, new FrameLayout.LayoutParams(-1, -1));
        }
        return f;
    }

    /** Defer long, non-virtualized list loads until the row is actually drawn. */
    private static final class CoverView extends ImageView implements android.view.ViewTreeObserver.OnScrollChangedListener {
        String source;
        boolean requested;
        int pixels;
        CoverView(Context context) { super(context); setScaleType(ScaleType.CENTER_CROP); }
        @Override protected void onDraw(Canvas canvas) {
            if (!requested && source != null && isAttachedToWindow()) {
                requested = true;
                getViewTreeObserver().addOnScrollChangedListener(this);
                loadCover(source, pixels, this);
            }
            super.onDraw(canvas);
        }
        @Override public void onScrollChanged() {
            // The host also uses non-recycling ScrollViews. A visited row must not pin its
            // full bitmap forever after the LRU evicts it. Only drawn rows observe scroll.
            if (!getGlobalVisibleRect(visible)) releaseCover();
        }
        private final android.graphics.Rect visible = new android.graphics.Rect();
        void releaseCover() {
            if (!requested) return;
            requested = false;
            getViewTreeObserver().removeOnScrollChangedListener(this);
            BINDINGS.bind(this);
            setImageDrawable(null);
            invalidate();
        }
        @Override protected void onDetachedFromWindow() {
            releaseCover();
            super.onDetachedFromWindow();
        }
    }

    public static String cover(Entry entry) { return CoverSource.entry(entry); }
    public static void initCovers(Context context) { DECODER.init(context); }
    public interface CoverCallback { void loaded(Bitmap bitmap); }

    /** Always asynchronous on the main looper, even on cache hit or invalid URL. Do not recycle. */
    public static void requestCover(String url, int sizePx, CoverCallback callback) {
        COVERS.request(url, sizePx, callback::loaded);
    }

    /** Call on the UI thread. Rebinding, including to an empty URL, invalidates delayed results. */
    public static void loadCover(String url, int sizePx, ImageView target) {
        initCovers(target.getContext());
        WeakReference<ImageView> ticket = BINDINGS.bind(target);
        target.setImageDrawable(null);
        if (url == null || url.isEmpty()) return;
        requestCover(url, sizePx, bitmap -> {
            ImageView current = ticket.get();
            if (current != null && bitmap != null) current.setImageBitmap(bitmap);
        });
    }

    public static void loadImage(Context c, FrameLayout holder, String url) {
        CoverView image = null;
        for (int i = 0; i < holder.getChildCount(); i++) {
            if (holder.getChildAt(i) instanceof CoverView) { image = (CoverView)holder.getChildAt(i); break; }
        }
        if (image == null) {
            image = new CoverView(c);
            holder.addView(image, new FrameLayout.LayoutParams(-1, -1));
        }
        image.releaseCover();
        image.source = null;
        int width = holder.getWidth();
        if (width <= 0 && holder.getLayoutParams() != null) width = holder.getLayoutParams().width;
        loadCover(url, width > 0 ? Math.max(160, width) : 800, image);
    }
    public static void trim(TextView t, int maxLines) {
        t.setSingleLine(maxLines == 1);
        if (maxLines > 1) t.setMaxLines(maxLines);
        t.setEllipsize(TextUtils.TruncateAt.END);
    }
}
